import { existsSync } from 'node:fs';
import { EventEmitter } from 'node:events';
import { cp, mkdir, readFile, readdir } from 'node:fs/promises';
import { join } from 'node:path';
import { arch, platform } from 'node:os';
import { AuthManager, type SecretCipher } from './auth/AuthManager.js';
import { DownloadManager, type DownloadProgress } from './download/DownloadManager.js';
import { VerifiedFiles } from './download/VerifiedFiles.js';
import { detectInstances, detectOfficialLauncher, inspectFolder, partsFor, sourceOf, type FoundInstance, type ImportOptions } from './import/LauncherImport.js';
import { InstanceManager, type CreateInstanceOptions, type InstanceConfig, type LoaderId, type PerformanceProfileId } from './instance/InstanceManager.js';
import { javaCpu, JavaManager, recommendMemory } from './java/JavaManager.js';
import { ActivityLog } from './logging/Activity.js';
import { getLogger, logSink, LogLevel } from './logging/Logger.js';
import { fabricApiFor, usesLegacyFabric } from './minecraft/fabricFamily.js';
import type { VersionJson } from './minecraft/types.js';
import { usesLwjgl2, VersionManager } from './minecraft/VersionManager.js';
import { ModLoaderRegistry } from './modloader/ModLoaderRegistry.js';
import { ModManager, type ModIssue } from './mods/ModManager.js';
import { ModrinthService } from './mods/Modrinth.js';
import { getProfile, installProfile, PERFORMANCE_PROFILES, removeRetiredMods, resolveProfile } from './performance/PerformanceProfiles.js';
import { scanJars, type ScanReport } from './security/ModScanner.js';
import { GameActivityInterpreter } from './process/GameOutput.js';
import { buildLaunchPlan } from './process/LaunchArguments.js';
import { LaunchTimer, readTitleLine } from './process/LaunchTimer.js';
import { ProcessManager, type GameExit, type GameRecordEvent } from './process/ProcessManager.js';
import { SettingsStore } from './settings/LauncherSettings.js';
import { SkinLibrary, type SkinDecoder } from './skins/SkinLibrary.js';
import { SkinService } from './skins/SkinService.js';
import { ClientBuildRegistry, SnowballCore, type CoreReport, type CoreTarget } from './snowball/SnowballCore.js';
import { createLauncherPaths, type LauncherPaths } from './util/paths.js';

const log = getLogger('launcher');

/** Progress stages that are not worth a line in the activity timeline. */
const QUIET_STAGES = new Set(['Preparing', 'Running']);
/** How often a stage's file count is sent to the window while it runs. */
const PROGRESS_EVERY_MS = 100;

export interface LaunchProgress {
  instanceId: string;
  stage: string;
  completed?: number;
  total?: number;
}

/**
 * Where a launch has got to. The launcher window only shows this; the launch itself runs here, in the
 * main process, so it carries on whether the window is focused, minimised or closed.
 *  preparing - checking and downloading files, signing in
 *  launching - Minecraft has been started and is opening its window
 *  running   - Minecraft's window is up
 */
export type LaunchPhase = 'preparing' | 'launching' | 'running';

export interface LaunchPhaseEvent {
  instanceId: string;
  phase: LaunchPhase | null;
}

/** Minecraft opens its window and starts its sound engine at the same moment. */
const WINDOW_UP = /^(Sound engine started|SoundSystem started)/;
/** If a version never says so, the game is taken to be running after this long. */
const RUNNING_FALLBACK_MS = 45_000;

export class LaunchBlockedError extends Error {
  constructor(readonly issues: string[]) {
    super(`This instance cannot start:\n${issues.map((i) => `- ${i}`).join('\n')}`);
    this.name = 'LaunchBlockedError';
  }
}

export interface LauncherOptions {
  root: string;
  cipher: SecretCipher;
  /** Folders holding the Snowball Client jars shipped with the launcher (missing folders are ignored). */
  clientBuildDirs: string[];
  launcherVersion: string;
  /** Discord application id from the build config; empty when the presence module is not set up. */
  discordAppId?: string;
  /** The Snowball backend, passed to the game so it can look up other players' ranks. */
  chatUrl?: string;
  consoleLogs?: boolean;
  /** Azure application (client) ID shipped with this build (app-config.json); Settings can override it. */
  defaultMicrosoftClientId?: string;
  /** Reads skin pixels to tell slim arms from classic ones; without it every added skin is classic. */
  skinDecoder?: SkinDecoder;
}

/**
 * Application facade wiring the launcher services together. The Electron main process (and the
 * headless end-to-end script) talk to this class only; it contains no UI code.
 */
export class Launcher extends EventEmitter {
  /** Readable per-instance timeline, shown as the Activity view. */
  readonly activity = new ActivityLog();
  private readonly interpreters = new Map<string, GameActivityInterpreter>();
  /** When each running game's process started, until its title screen is reported. */
  private readonly launchTimes = new Map<string, { spawnedAt: number; launcherMs: number }>();
  private readonly discordAppId: string;
  /** The stages already written to the activity view during the current launch. */
  private readonly saidStages = new Map<string, Set<string>>();
  /** When each instance's stage last sent a file count, so counts go out a few times a second. */
  private readonly lastCount = new Map<string, number>();
  private readonly phases = new Map<string, LaunchPhase>();
  /** Cancels a launch that is still preparing, when Stop is pressed before the game has started. */
  private readonly preparing = new Map<string, AbortController>();
  private readonly runningFallback = new Map<string, NodeJS.Timeout>();

  private constructor(
    readonly paths: LauncherPaths,
    readonly settings: SettingsStore,
    readonly downloads: DownloadManager,
    readonly versions: VersionManager,
    readonly java: JavaManager,
    readonly instances: InstanceManager,
    readonly mods: ModManager,
    readonly modrinth: ModrinthService,
    readonly core: SnowballCore,
    readonly loaders: ModLoaderRegistry,
    readonly auth: AuthManager,
    readonly processes: ProcessManager,
    readonly skins: SkinService,
    private readonly options: LauncherOptions,
  ) {
    super();
    this.discordAppId = options.discordAppId?.trim() ?? "";
  }

  static async create(options: LauncherOptions): Promise<Launcher> {
    const paths = createLauncherPaths(options.root);
    for (const dir of [paths.root, paths.instances, paths.versions, paths.libraries, paths.assets, paths.runtimes, paths.cache, paths.logs, paths.client, paths.skins]) {
      await mkdir(dir, { recursive: true });
    }
    logSink.configure({ directory: paths.logs, console: options.consoleLogs ?? true });
    const settings = new SettingsStore(paths.settingsFile);
    const s = await settings.load();
    logSink.configure({ minLevel: s.logs.debug ? LogLevel.DEBUG : LogLevel.INFO, retainFiles: s.logs.retainDays });

    // Game files are hashed once and then trusted while they stay untouched, so pressing Play does not
    // re-checksum thousands of assets every time.
    const verified = new VerifiedFiles(join(paths.cache, 'verified-files.json'));
    await verified.load();
    const downloads = new DownloadManager({ concurrency: s.downloads.concurrency, retries: s.downloads.retries, userAgent: `SnowballClientLauncher/${options.launcherVersion}`, verified });
    const versions = new VersionManager(paths, downloads);
    const java = new JavaManager(paths.runtimes, downloads, undefined, join(paths.cache, 'java-probes.json'));
    const instances = new InstanceManager(paths.instances);
    const mods = new ModManager();
    const modrinth = new ModrinthService(downloads, mods);
    const core = new SnowballCore(
      await ClientBuildRegistry.discover(options.clientBuildDirs),
      { ensure: (gameDir, minecraftVersion, signal) => modrinth.ensureFabricApi(gameDir, minecraftVersion, signal) },
      paths.client,
    );
    const loaders = new ModLoaderRegistry(downloads);
    const auth = new AuthManager(paths.accountsFile, options.cipher, () => settings.get().accounts.microsoftClientId || options.defaultMicrosoftClientId || '');
    await auth.load();
    const processes = new ProcessManager();
    const skins = new SkinService(new SkinLibrary(paths.skins, options.skinDecoder), auth);

    const launcher = new Launcher(paths, settings, downloads, versions, java, instances, mods, modrinth, core, loaders, auth, processes, skins, options);
    processes.on('record', ({ instanceId, record }: GameRecordEvent) => {
      for (const line of launcher.interpreters.get(instanceId)?.interpret(record) ?? []) launcher.activity.add(instanceId, line.level, line.message);
      const title = readTitleLine(record.message);
      if (title) launcher.recordGameStart(instanceId, title);
      if (launcher.phases.get(instanceId) === 'launching' && WINDOW_UP.test(record.message)) launcher.setPhase(instanceId, 'running');
    });
    processes.on('exit', (exit: GameExit) => {
      instances.markPlayed(exit.instanceId, exit.durationMs).catch((err) => log.warn('Could not record play time', { error: String(err) }));
      launcher.interpreters.delete(exit.instanceId);
      launcher.launchTimes.delete(exit.instanceId);
      launcher.saidStages.delete(exit.instanceId);
      launcher.setPhase(exit.instanceId, null);
      void launcher.reportExit(exit);
    });
    log.info('Launcher started', { root: paths.root, version: options.launcherVersion });
    await launcher.repairMisreadImports().catch((err) => log.warn('Could not check imported instances', { error: String(err) }));
    await launcher.recoverInterruptedModChanges().catch((err) => log.warn('Could not check for interrupted mod changes', { error: String(err) }));
    return launcher;
  }

  /**
   * Imports from the official launcher used to take Fabric's version number for Minecraft's
   * ("0.19.5" instead of "1.21.11"), and those instances could never start. No Minecraft release
   * is numbered 0.x, so they are recognisable, and the folder they were copied from still says
   * which release that loader was installed for.
   */
  /**
   * A mod download or update the launcher was in the middle of when it last stopped is finished or
   * undone, in every instance, before anything else can touch the mods folders.
   */
  async recoverInterruptedModChanges(): Promise<void> {
    for (const summary of await this.instances.list()) {
      if (summary.error) continue;
      for (const line of await this.mods.recoverInterrupted(this.instances.gameDir(summary.config.id))) this.activity.add(summary.config.id, 'info', line);
    }
  }

  async repairMisreadImports(): Promise<void> {
    const misread = (await this.instances.list()).filter(
      (s) => !s.error && /^0\.\d+\.\d+$/.test(s.config.minecraftVersion) && (s.config.loader === 'fabric' || s.config.loader === 'quilt'),
    );
    if (!misread.length) return;
    const official = await detectOfficialLauncher();
    for (const { config } of misread) {
      const loaderVersion = config.minecraftVersion;
      if (!official || official.loaderVersion !== loaderVersion) {
        log.warn('An imported instance has a loader version where its Minecraft version should be', { instance: config.id, version: loaderVersion });
        continue;
      }
      await this.instances.update(config.id, (c) => {
        c.minecraftVersion = official.minecraftVersion;
        c.loaderVersion = loaderVersion;
      });
      log.info('Repaired the Minecraft version of an imported instance', { instance: config.id, from: loaderVersion, to: official.minecraftVersion });
    }
  }

  private progress(instanceId: string, stage: string, p?: DownloadProgress): void {
    // Checks and downloads count every file, thousands a launch. The window only needs a few of
    // those a second; sending each one kept the launcher busy redrawing instead of launching.
    // The first and last count of a stage always go through. Kept per stage, because steps that
    // run side by side (Java and the game files) take turns reporting.
    if (p && p.completed < p.total) {
      const key = `${instanceId}\n${stage}`;
      const now = Date.now();
      const last = this.lastCount.get(key);
      if (last !== undefined && now - last < PROGRESS_EVERY_MS) return;
      this.lastCount.set(key, now);
    }
    const event: LaunchProgress = { instanceId, stage, completed: p?.completed, total: p?.total };
    this.emit('progress', event);
    // A new stage is also a readable activity line, once per launch: steps that run side by side
    // take turns reporting, and comparing with the previous stage alone wrote them out again.
    const said = this.saidStages.get(instanceId) ?? new Set<string>();
    this.saidStages.set(instanceId, said);
    if (!QUIET_STAGES.has(stage) && !said.has(stage)) this.activity.add(instanceId, 'info', stage);
    said.add(stage);
  }

  /** True when an Azure client ID is available, so Microsoft sign-in can be offered. */
  get microsoftSignInConfigured(): boolean {
    return /^[0-9a-f-]{36}$/i.test(this.settings.get().accounts.microsoftClientId || this.options.defaultMicrosoftClientId || '');
  }

  /**
   * Whether this launcher has a Snowball Client build for a Minecraft version and loader, the API set up with
   * it, and whether performance profiles apply (their optimisation mods exist for Fabric and Quilt on 1.14+).
   */
  snowballSupport(minecraftVersion: string, loader: LoaderId): { supported: boolean; version: string | null; fabricApi: string; performanceProfiles: boolean } {
    const build = this.core.registry.find(minecraftVersion, loader);
    const fabricFamily = loader === 'fabric' || loader === 'quilt';
    return { supported: build !== null, version: build?.version ?? null, fabricApi: fabricApiFor(minecraftVersion).name, performanceProfiles: fabricFamily && !usesLegacyFabric(minecraftVersion) };
  }

  private coreTarget(instanceId: string, config: InstanceConfig): CoreTarget {
    return { gameDir: this.instances.gameDir(instanceId), minecraftVersion: config.minecraftVersion, loader: config.loader };
  }

  async inspectCore(instanceId: string): Promise<CoreReport> {
    return this.core.inspect(this.coreTarget(instanceId, await this.instances.load(instanceId)));
  }

  async repairCore(instanceId: string, signal?: AbortSignal): Promise<CoreReport> {
    return this.core.ensure(this.coreTarget(instanceId, await this.instances.load(instanceId)), this.activity.reporter(instanceId), signal);
  }

  /**
   * Checksums every Minecraft file of an instance again and downloads whatever is missing or damaged.
   * Launching trusts files it has already checked, so this is how a broken install is repaired.
   */
  async verifyGameFiles(instanceId: string, signal?: AbortSignal): Promise<{ verified: true }> {
    const say = this.activity.reporter(instanceId);
    say('info', 'Checking every game file...');
    await this.downloads.forgetVerifiedFiles();
    await this.prepare(instanceId, signal);
    say('success', 'Game files verified');
    return { verified: true };
  }

  /**
   * Creates an instance ready to play: the loader version is chosen, Fabric API and Snowball Client are
   * installed and verified. Steps that need the internet and fail (e.g. offline) finish on the next Play.
   */
  async createInstance(options: CreateInstanceOptions): Promise<InstanceConfig> {
    const rec = recommendMemory();
    const maxMb = this.settings.get().java.defaultMaxMemoryMb ?? rec.recommendedMaxMb;
    let config = await this.instances.create({ memory: { minMb: Math.min(1024, maxMb), maxMb }, ...options });
    const id = config.id;
    const say = this.activity.reporter(id);
    say('info', `Created ${config.name} for Minecraft ${config.minecraftVersion}`);

    if (config.loader !== 'vanilla' && !config.loaderVersion) {
      try {
        config = await this.pinLoaderVersion(id, config);
      } catch (err) {
        say('warn', `Could not choose a loader version yet (${(err as Error).message}). The launcher will try again when you press Play.`);
      }
    }
    if (config.pendingFabricApi) await this.installPendingFabricApi(id);
    if (this.core.registry.find(config.minecraftVersion, config.loader)) {
      try {
        await this.core.ensure(this.coreTarget(id, config), say);
        say('success', `${config.name} is ready to play`);
      } catch (err) {
        say('warn', `Snowball Client setup will finish when you press Play (${(err as Error).message})`);
      }
    }
    return this.instances.load(id);
  }

  /** Stores the newest stable loader version for the instance's Minecraft version. */
  private async pinLoaderVersion(instanceId: string, config: InstanceConfig): Promise<InstanceConfig> {
    const loader = this.loaders.get(config.loader);
    if (!loader) throw new Error(`Unsupported mod loader: ${config.loader}`);
    const list = await loader.listVersions(config.minecraftVersion);
    const chosen = (list.find((v) => v.stable) ?? list[0])?.version;
    const name = loader.nameFor(config.minecraftVersion);
    if (!chosen) throw new Error(`${name} has no release for Minecraft ${config.minecraftVersion}.`);
    this.activity.add(instanceId, 'info', `Using ${name} ${chosen}`);
    return this.instances.update(instanceId, (c) => {
      c.loaderVersion = chosen;
    });
  }

  /**
   * Adds Fabric API once to a new Fabric instance. When it cannot be installed yet (offline, or no
   * build for this Minecraft version) it stays pending and is retried on the next launch.
   */
  private async installPendingFabricApi(instanceId: string, signal?: AbortSignal): Promise<void> {
    const config = await this.instances.load(instanceId);
    if (!config.pendingFabricApi) return;
    try {
      if (await this.modrinth.ensureFabricApi(this.instances.gameDir(instanceId), config.minecraftVersion, signal)) {
        this.activity.add(instanceId, 'success', `${fabricApiFor(config.minecraftVersion).name} installed`);
      }
      await this.instances.update(instanceId, (c) => {
        c.pendingFabricApi = false;
      });
    } catch (err) {
      if (signal?.aborted) throw err;
      log.warn('Fabric API could not be installed yet', { instanceId, error: (err as Error).message });
    }
  }

  /** Updates a Modrinth mod and keeps the performance profile's file list pointing at the new jar. */
  async updateMod(instanceId: string, fileName: string, signal?: AbortSignal): Promise<{ oldFile: string; newFile: string; version: string }> {
    const config = await this.instances.load(instanceId);
    const result = await this.modrinth.update({ gameDir: this.instances.gameDir(instanceId), minecraftVersion: config.minecraftVersion, loader: config.loader }, fileName, signal);
    const oldBase = result.oldFile.replace(/\.disabled$/i, '');
    if (config.managedMods.includes(oldBase)) {
      const newBase = result.newFile.replace(/\.disabled$/i, '');
      await this.instances.update(instanceId, (c) => {
        c.managedMods = c.managedMods.map((m) => (m === oldBase ? newBase : m));
      });
    }
    return result;
  }

  /** Installs/validates everything an instance needs and returns what to launch with. */
  async prepare(instanceId: string, signal?: AbortSignal, timer?: LaunchTimer): Promise<{ config: InstanceConfig; version: VersionJson; javaPath: string; clientJar: string | null }> {
    const timed = <T>(step: string, work: Promise<T>): Promise<T> => (timer ? timer.time(step, work) : work);
    let config = await this.instances.load(instanceId);
    await this.instances.ensureLayout(instanceId);
    const gameDir = this.instances.gameDir(instanceId);
    const mc = config.minecraftVersion;
    const stage = (name: string) => this.progress(instanceId, name);
    const downloadStage = (name: string, p?: DownloadProgress) => this.progress(instanceId, name, p);

    let versionId = mc;
    // Checked alongside Java and the mods below when the game is already installed: none of the
    // three depends on the others, and one after another they added up.
    let filesChecked: Promise<unknown> = Promise.resolve();
    if (config.loader === 'vanilla') {
      stage('Checking Minecraft files');
      await timed('prepare.files', this.versions.installVanilla(mc, signal, downloadStage));
    } else {
      const loader = this.loaders.get(config.loader);
      if (!loader) throw new Error(`Unsupported mod loader: ${config.loader}`);
      if (!config.loaderVersion) {
        stage(`Finding ${loader.nameFor(mc)} version`);
        config = await this.pinLoaderVersion(instanceId, config);
      }
      const loaderVersion = config.loaderVersion!;
      const installed = await loader.findInstalled(mc, loaderVersion, { versions: this.versions });
      if (installed) {
        stage('Checking game files');
        filesChecked = timed('prepare.files', this.versions.resolve(installed).then((v) => this.versions.installFiles(v, signal, downloadStage)));
        versionId = installed;
      } else {
        const installerJava = loader.id === 'forge' || loader.id === 'neoforge' ? (await this.java.pickFor(21))?.path : undefined;
        versionId = await timed('prepare.loader-install', loader.install(mc, loaderVersion, { versions: this.versions, downloads: this.downloads, paths: this.paths, javaPath: installerJava, signal, onProgress: stage }));
      }
    }
    const version = await this.versions.resolve(versionId);
    const javaFound = timed('prepare.java', this.javaFor(config, version, signal, stage, downloadStage));
    const modsReady = timed('prepare.mods', this.prepareMods(instanceId, config, gameDir, signal, stage));
    const [javaPath, core] = await Promise.all([javaFound, modsReady, filesChecked]);

    let issues = (await timed('prepare.mod-check', this.mods.list(gameDir).then((list) => this.mods.analyze(list, mc, config.loader)))).filter((i) => i.severity === 'error');
    if (await this.repairProfileClash(instanceId, issues, signal)) {
      issues = this.mods.analyze(await this.mods.list(gameDir), mc, config.loader).filter((i) => i.severity === 'error');
    }
    if (issues.length) throw new LaunchBlockedError(issues.map((i) => i.message));
    return { config: await this.instances.load(instanceId), version, javaPath, clientJar: core.clientJar };
  }

  /**
   * Mods a performance profile installed that refuse each other (Sodium 0.9.4-beta.1 refuses Iris
   * 1.11.4 on 26.2) are repaired by installing the profile again, which picks releases. Only the
   * launcher's own files are replaced, and only when the player lets profiles download mods.
   * Returns true when the profile was installed again.
   */
  private async repairProfileClash(instanceId: string, issues: ModIssue[], signal?: AbortSignal): Promise<boolean> {
    const clashes = issues.filter((i) => i.code === 'breaks');
    if (!clashes.length) return false;
    const config = await this.instances.load(instanceId);
    if (config.performanceProfile === 'none' || !this.settings.get().performance.installMods) return false;
    const managed = new Set(config.managedMods);
    if (!clashes.every((i) => i.files.some((f) => managed.has(f.replace(/\.disabled$/i, ''))))) return false;
    this.progress(instanceId, 'Applying performance profile');
    this.activity.add(instanceId, 'info', 'Two optimisation mods of the performance profile refuse each other; installing the profile again');
    try {
      await this.applyPerformanceProfile(instanceId, config.performanceProfile, signal);
      return true;
    } catch (err) {
      if (signal?.aborted) throw err;
      log.warn('Could not repair the performance profile', { instanceId, error: (err as Error).message });
      return false;
    }
  }

  /** Fabric API, the client's mod requests, a performance profile, then Snowball Client itself. */
  private async prepareMods(instanceId: string, config: InstanceConfig, gameDir: string, signal: AbortSignal | undefined, stage: (name: string) => void) {
    const mc = config.minecraftVersion;
    if (config.loader !== 'vanilla') stage('Checking mods');
    for (const line of await this.mods.recoverInterrupted(gameDir)) this.activity.add(instanceId, 'info', line);
    if (config.loader === 'fabric' || config.loader === 'quilt') {
      if (config.pendingFabricApi) {
        stage(`Installing ${fabricApiFor(mc).name}`);
        await this.installPendingFabricApi(instanceId, signal);
      }
      const left = await removeRetiredMods(gameDir, config.managedMods);
      if (left.length !== config.managedMods.length) {
        config = await this.instances.update(instanceId, (c) => {
          c.managedMods = left;
        });
        this.activity.add(instanceId, 'info', "Removed Entity Culling: performance profiles no longer install it. Snowball's Smart Culling takes over");
      }
      const requests = await this.mods.applyClientRequests(gameDir);
      // A profile chosen at creation (or in-game) is installed on the first launch that needs it. Its optimisation
      // mods don't exist for Legacy Fabric versions, so none is applied there.
      // Profiles only install mods when the player asked for that in Settings; otherwise they use what is there.
      const mayInstall = this.settings.get().performance.installMods;
      const wanted = usesLegacyFabric(mc) || !mayInstall ? null : requests.performanceProfile ?? (config.performanceProfile !== 'none' && config.managedMods.length === 0 ? config.performanceProfile : null);
      const needsInstall = wanted !== null && (wanted !== config.performanceProfile || config.managedMods.length === 0);
      if (needsInstall && PERFORMANCE_PROFILES.some((p) => p.id === wanted)) {
        stage('Applying performance profile');
        await this.applyPerformanceProfile(instanceId, wanted as PerformanceProfileId, signal);
      }
    }

    // Snowball Client is verified and repaired before every launch; on versions without a build, a
    // stray copy is set aside so it cannot stop the game from starting.
    if (this.core.registry.find(mc, config.loader)) stage('Checking core files');
    return this.core.ensure(this.coreTarget(instanceId, config), this.activity.reporter(instanceId), signal);
  }

  /** The Java this launch runs on: the instance's own choice, one already installed, or Mojang's. */
  private async javaFor(config: InstanceConfig, version: VersionJson, signal: AbortSignal | undefined, stage: (name: string) => void, downloadStage: (name: string, p?: DownloadProgress) => void): Promise<string> {
    const mc = config.minecraftVersion;
    // Snowball Client builds can need a newer Java than the game itself: Minecraft 1.8.9 asks for Java 8,
    // and the client for that version is built for Java 21, which 1.8.9 runs on happily.
    const gameJava = version.javaVersion?.majorVersion ?? 8;
    const clientJava = this.core.registry.find(mc, config.loader)?.javaMajor ?? 0;
    const required = Math.max(gameJava, clientJava);
    // LWJGL 2 (Minecraft 1.12.2 and older) ships only Intel libraries for macOS, so on Apple Silicon
    // those versions run on an Intel Java, which macOS runs through Rosetta 2.
    const cpu = platform() === 'darwin' && arch() === 'arm64' && usesLwjgl2(version) ? 'x64' as const : undefined;
    let javaPath: string | null = null;
    if (config.java.executable) {
      const check = await this.java.validateFor(config.java.executable, required);
      if (!check.ok || !check.java) throw new Error(check.message ?? 'The selected Java is not usable.');
      if (cpu && javaCpu(check.java.arch) !== cpu) throw new Error(`Minecraft ${mc} needs an Intel (x64) Java on Apple Silicon Macs; the selected Java is ${check.java.arch}. Clear the Java setting to let Snowball download one.`);
      javaPath = check.java.path;
    } else {
      javaPath = (await this.java.pickFor(required, cpu))?.path ?? null;
      if (!javaPath && this.settings.get().java.autoDownloadRuntime) {
        const component = required === gameJava && !cpu ? version.javaVersion?.component ?? null : await this.java.componentForMajor(required, signal, cpu);
        if (component) {
          stage(`Downloading Java ${required}`);
          javaPath = (await this.java.installMojangRuntime(component, signal, (p) => downloadStage(`Downloading Java ${required}`, p), cpu)).path;
        }
      }
      if (!javaPath) throw new Error(`Java ${required} is required. Install it or enable automatic Java downloads in Settings.`);
    }
    return javaPath;
  }

  /**
   * Checks every mod of an instance for the things stealers and loaders do. Files Modrinth
   * published unchanged are recognised by fingerprint (only the SHA-1 is sent); everything else
   * is read here, on this computer. It is not a virus scanner, and no file is uploaded.
   */
  async scanMods(instanceId: string): Promise<ScanReport> {
    const modsDir = join(this.instances.gameDir(instanceId), 'mods');
    if (!existsSync(modsDir)) return { results: [], recognised: true };
    const files = (await readdir(modsDir)).filter((f) => /\.jar(\.disabled)?$/i.test(f));
    const trusted = new Set(this.core.registry.builds.map((b) => b.sha1));
    return scanJars(files.map((f) => join(modsDir, f)), { trusted, recognise: (hashes) => this.modrinth.recognise(hashes) });
  }

  /** Instances of other launchers found on this computer. */
  async findOtherLaunchers(): Promise<FoundInstance[]> {
    return detectInstances();
  }

  /** A folder the player chose by hand: an instance of a launcher Snowball does not list, or a game folder. */
  async inspectImportFolder(dir: string): Promise<FoundInstance | null> {
    return inspectFolder(dir);
  }

  /**
   * Copies an instance out of another launcher: a new Snowball instance with the same Minecraft
   * version and loader, and the files the player asked to bring across. Nothing is moved or deleted,
   * so the other launcher keeps working exactly as before.
   */
  async importFromLauncher(found: FoundInstance, options: ImportOptions, signal?: AbortSignal): Promise<InstanceConfig> {
    if (!found.minecraftVersion) throw new Error('Choose the Minecraft version to import this folder as.');
    const config = await this.createInstance({
      name: found.name,
      minecraftVersion: found.minecraftVersion,
      loader: found.loader,
      loaderVersion: found.loaderVersion ?? undefined,
    });
    const say = this.activity.reporter(config.id);
    const target = this.instances.gameDir(config.id);
    await mkdir(target, { recursive: true });
    // Each part comes from wherever that launcher keeps it: PvP clients split mods and worlds.
    for (const part of partsFor(options)) {
      const from = sourceOf(found, part);
      if (!from || !existsSync(from)) continue;
      if (!part.includes('.')) say('info', `Copying ${part} from ${found.launcher}`);
      await cp(from, join(target, part), { recursive: true, force: true, errorOnExist: false });
      signal?.throwIfAborted();
    }
    say('success', `Imported ${found.name} from ${found.launcher}`);
    return this.instances.load(config.id);
  }

  /** Installs (or removes, with 'none') the optimisation stack of a performance profile. */
  async applyPerformanceProfile(instanceId: string, profileId: PerformanceProfileId, signal?: AbortSignal): Promise<{ installed: string[]; unavailable: string[] }> {
    const config = await this.instances.load(instanceId);
    const gameDir = this.instances.gameDir(instanceId);
    if (profileId === 'none') {
      await installProfile(gameDir, config.managedMods, [], this.downloads, signal);
      await this.instances.update(instanceId, (c) => {
        c.performanceProfile = 'none';
        c.managedMods = [];
      });
      await this.mods.recordPerformanceProfile(gameDir, 'none');
      return { installed: [], unavailable: [] };
    }
    if (config.loader !== 'fabric' && config.loader !== 'quilt') {
      throw new Error('Performance profiles install Fabric optimisation mods. Switch this instance to Fabric or Quilt first.');
    }
    if (usesLegacyFabric(config.minecraftVersion)) {
      throw new Error(`Performance profiles need Minecraft 1.14 or newer; their optimisation mods don't exist for ${config.minecraftVersion}.`);
    }
    const profile = getProfile(profileId);
    if (!profile) throw new Error(`Unknown performance profile: ${profileId}`);
    if (!this.settings.get().performance.installMods) {
      // Nothing is downloaded: the profile runs with whichever of its mods the instance already has.
      const present = new Set((await this.mods.list(gameDir)).filter((m) => m.enabled).map((m) => (m.id ?? '').toLowerCase()));
      await this.instances.update(instanceId, (c) => {
        c.performanceProfile = profileId;
      });
      await this.mods.recordPerformanceProfile(gameDir, profileId);
      return {
        installed: profile.mods.filter((m) => present.has(m.modId)).map((m) => m.name),
        unavailable: profile.mods.filter((m) => !present.has(m.modId)).map((m) => m.name),
      };
    }
    const resolved = await resolveProfile(profile, config.minecraftVersion, config.loader, this.downloads);
    const managed = await installProfile(gameDir, config.managedMods, resolved.files, this.downloads, signal);
    await this.instances.update(instanceId, (c) => {
      c.performanceProfile = profileId;
      c.managedMods = managed;
    });
    await this.mods.recordPerformanceProfile(gameDir, profileId);
    return { installed: resolved.files.map((f) => f.mod.name), unavailable: resolved.unavailable.map((m) => m.name) };
  }

  /**
   * The game's half of a launch: from its process starting to its title screen, as the launcher saw
   * it, with the JVM's uptime and Snowball Client's own start-up as the client reported them.
   */
  private recordGameStart(instanceId: string, title: { jvmUptimeMs: number; snowballInitMs: number }): void {
    const launched = this.launchTimes.get(instanceId);
    if (!launched) return;
    this.launchTimes.delete(instanceId);
    log.info('Launch timing: game', { instanceId, spawnToTitleMs: Date.now() - launched.spawnedAt, launcherMs: launched.launcherMs, ...title });
  }

  /** The launch phase of an instance, or null when it is not starting or running. */
  launchPhase(instanceId: string): LaunchPhase | null {
    return this.phases.get(instanceId) ?? null;
  }

  private setPhase(instanceId: string, phase: LaunchPhase | null): void {
    if ((this.phases.get(instanceId) ?? null) === phase) return;
    if (phase) this.phases.set(instanceId, phase);
    else this.phases.delete(instanceId);
    const fallback = this.runningFallback.get(instanceId);
    if (fallback) {
      clearTimeout(fallback);
      this.runningFallback.delete(instanceId);
    }
    if (phase === 'launching') {
      this.runningFallback.set(instanceId, setTimeout(() => {
        if (this.phases.get(instanceId) === 'launching') this.setPhase(instanceId, 'running');
      }, RUNNING_FALLBACK_MS).unref());
    }
    this.emit('phase', { instanceId, phase } satisfies LaunchPhaseEvent);
  }

  /**
   * Stops an instance: cancels it while it is still preparing, or ends the game once it has started.
   * Returns false when there was nothing to stop.
   */
  stop(instanceId: string): boolean {
    const pending = this.preparing.get(instanceId);
    if (pending) {
      pending.abort(new Error('Stopped before Minecraft started.'));
      return true;
    }
    return this.processes.kill(instanceId);
  }

  /** Prepares the instance, signs in the selected account and starts the game process. */
  async launch(instanceId: string, signal?: AbortSignal): Promise<void> {
    const say = this.activity.reporter(instanceId);
    // One launch per instance. Play pressed twice - or on the home page and the instance card - used
    // to prepare the instance twice at once and open Minecraft twice.
    if (this.phases.has(instanceId) || this.processes.isRunning(instanceId)) {
      throw new Error('This instance is already starting or running.');
    }
    const cancel = new AbortController();
    const onOuterAbort = () => cancel.abort(signal?.reason);
    signal?.addEventListener('abort', onOuterAbort, { once: true });
    this.preparing.set(instanceId, cancel);
    this.setPhase(instanceId, 'preparing');
    const timer = new LaunchTimer();
    try {
      const accounts = this.auth.list();
      const accountId = this.settings.get().accounts.selectedAccountId ?? accounts[0]?.id;
      if (!accountId || !accounts.some((a) => a.id === accountId)) throw new Error('Add an account in Settings before playing.');

      this.saidStages.delete(instanceId);
      this.progress(instanceId, 'Preparing');
      say('info', `Preparing ${(await this.instances.load(instanceId)).name}`);
      // Stop can arrive before preparation has begun; it must not be missed.
      cancel.signal.throwIfAborted();
      const prep = await timer.time('prepare', this.prepare(instanceId, cancel.signal, timer));
      this.progress(instanceId, 'Checking account');
      const { session, noInternet } = await timer.time('session', this.auth.launchSession(accountId));
      cancel.signal.throwIfAborted();
      if (noInternet) say('warn', `No internet, so your Microsoft session could not be renewed. Starting as ${session.name}: singleplayer and LAN work, servers won't.`);
      else say('info', `Signed in as ${session.name}`);
      const nativesDir = join(this.instances.instanceDir(instanceId), 'natives');
      await timer.time('natives', this.versions.prepareNatives(prep.version, nativesDir));

      const plan = timer.measure('buildLaunchPlan', () => buildLaunchPlan({
        instance: prep.config,
        gameDir: this.instances.gameDir(instanceId),
        version: prep.version,
        paths: this.paths,
        account: session,
        nativesDir,
        launcherName: 'snowball-client-launcher',
        launcherVersion: this.options.launcherVersion,
        // Snowball Client is loaded straight from the launcher's folder, so it is never a file in the instance.
        extraJvmArgs: [
          ...(prep.clientJar ? [`-Dfabric.addMods=${prep.clientJar}`] : []),
          // The client's Discord presence needs an application id; without one the module stays off.
          ...(this.discordAppId ? [`-Dsnowball.discordAppId=${this.discordAppId}`] : []),
          // The rank the backend granted this account; the client only reads it, never sets it.
          `-Dsnowball.rank=${this.settings.get().accounts.rank}`,
          // So the client can ask which of the players around you are on Snowball.
          ...(this.options.chatUrl ? [`-Dsnowball.chatUrl=${this.options.chatUrl}`] : []),
          // The skin library the Skins page keeps, so the game's Skins panel shows the same skins.
          `-Dsnowball.skinsDir=${this.paths.skins}`,
        ],
      }));
      cancel.signal.throwIfAborted();
      this.progress(instanceId, 'Starting Minecraft');
      this.interpreters.set(instanceId, new GameActivityInterpreter({ minecraftVersion: prep.config.minecraftVersion, loader: prep.config.loader }));
      this.preparing.delete(instanceId);
      this.setPhase(instanceId, 'launching');
      timer.measure('spawn', () => this.processes.launch(instanceId, JavaManager.windowless(prep.javaPath), plan.args, this.instances.gameDir(instanceId)));
      const launcherPart = timer.summary();
      this.launchTimes.set(instanceId, { spawnedAt: Date.now(), launcherMs: launcherPart.totalMs });
      log.info('Launch timing: launcher', { instanceId, minecraftVersion: prep.config.minecraftVersion, loader: prep.config.loader, ...launcherPart });
      this.progress(instanceId, 'Running');
    } catch (err) {
      this.setPhase(instanceId, null);
      if (cancel.signal.aborted) {
        say('info', 'Launch cancelled');
        return;
      }
      say('error', `Could not start: ${(err as Error).message}`);
      throw err;
    } finally {
      this.preparing.delete(instanceId);
      signal?.removeEventListener('abort', onOuterAbort);
    }
  }

  private async reportExit(exit: GameExit): Promise<void> {
    const duration = formatDuration(exit.durationMs);
    if (exit.killedByUser) {
      this.activity.add(exit.instanceId, 'info', 'Minecraft was stopped');
    } else if (exit.crashed) {
      const reason = exit.crashReport ? await crashDescription(exit.crashReport) : null;
      this.activity.add(exit.instanceId, 'error', `Minecraft crashed after ${duration}${reason ? `: ${reason}` : ''}`);
    } else {
      this.activity.add(exit.instanceId, 'success', `Minecraft closed after ${duration}`);
    }
  }
}

function formatDuration(ms: number): string {
  const seconds = Math.max(0, Math.round(ms / 1000));
  if (seconds < 60) return `${seconds}s`;
  const minutes = Math.floor(seconds / 60);
  return minutes < 60 ? `${minutes}m` : `${Math.floor(minutes / 60)}h ${minutes % 60}m`;
}

/** The "Description:" line of a crash report, e.g. "Rendering overlay". */
async function crashDescription(path: string): Promise<string | null> {
  try {
    return /^Description: (.+)$/m.exec(await readFile(path, 'utf8'))?.[1].trim().slice(0, 200) ?? null;
  } catch (err) {
    log.warn('Could not read crash report', { path, error: (err as Error).message });
    return null;
  }
}
