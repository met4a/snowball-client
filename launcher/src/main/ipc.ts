import { app, BrowserWindow, dialog, ipcMain, shell } from 'electron';
import { join } from 'node:path';
import { LOADER_IDS, PERFORMANCE_PROFILES as PROFILE_IDS, type InstanceConfig, type InstanceSummary } from '../core/instance/InstanceManager.js';
import { recommendMemory } from '../core/java/JavaManager.js';
import type { Launcher } from '../core/Launcher.js';
import { getLogger, logSink } from '../core/logging/Logger.js';
import { modrinthLoaders, SEARCH_SORTS } from '../core/mods/Modrinth.js';
import { explainModError } from '../core/mods/modErrors.js';
import { PERFORMANCE_PROFILES } from '../core/performance/PerformanceProfiles.js';
import { splitArgs } from '../core/process/LaunchArguments.js';
import { SKIN_ID } from '../core/skins/SkinLibrary.js';
import { safeJoin } from '../core/util/paths.js';
import { loadChangelog, notesFor } from './releaseNotes.js';
import { backgroundDataUrl, clearBackground, pickBackground } from './appearance.js';
import { openMicrosoftLogin } from './microsoftLogin.js';
import type { ChatClient } from '../core/social/ChatClient.js';
import { DOWNLOAD_PAGE, type UpdateService } from './updates.js';
import type { LauncherPresence } from './presence.js';

const log = getLogger('ipc');
const MOD_LOADERS = ['fabric', 'legacy-fabric', 'quilt', 'forge', 'neoforge'];
const FOLDERS = new Set(['root', 'mods', 'config', 'resourcepacks', 'shaderpacks', 'saves', 'screenshots', 'logs', 'crash-reports']);

function str(value: unknown, name: string, max = 256): string {
  if (typeof value !== 'string' || value.length > max || /[\0\r\n]/.test(value)) throw new Error(`Invalid ${name}`);
  return value;
}

function joinArgs(args: string[]): string {
  return args.map((a) => (/\s/.test(a) ? `"${a}"` : a)).join(' ');
}

function toDto(summary: InstanceSummary, launcher: Launcher): Snowball.Instance {
  const c = summary.config;
  return {
    id: c.id,
    name: c.name,
    minecraftVersion: c.minecraftVersion,
    loader: c.loader,
    loaderName: c.loader === 'vanilla' ? 'Vanilla' : launcher.loaders.get(c.loader)?.nameFor(c.minecraftVersion) ?? c.loader,
    loaderVersion: c.loaderVersion,
    modLoaders: modrinthLoaders(c.loader, c.minecraftVersion),
    javaExecutable: c.java.executable,
    memory: c.memory,
    jvmArgs: joinArgs(c.jvmArgs),
    gameArgs: joinArgs(c.gameArgs),
    window: c.window,
    snowball: launcher.snowballSupport(c.minecraftVersion, c.loader),
    performanceProfile: c.performanceProfile,
    created: c.timestamps.created,
    lastPlayed: c.timestamps.lastPlayed,
    totalPlayMs: c.timestamps.totalPlayMs,
    running: launcher.processes.isRunning(c.id),
    launchPhase: launcher.launchPhase(c.id),
    error: summary.error,
  };
}

export function registerIpc(launcher: Launcher, win: BrowserWindow, updates?: UpdateService, chat?: ChatClient, presence?: LauncherPresence): void {
  const toRenderer = (event: string, payload: unknown) => {
    if (!win.isDestroyed()) win.webContents.send(`evt:${event}`, payload);
  };
  chat?.on('state', (state) => toRenderer('chat-state', state));
  chat?.on('rank', (rank: string) => {
    // Kept so the next launch can tell the game, and so the launcher can show the rank.
    void launcher.settings.update((s) => {
      s.accounts.rank = rank;
    });
  });
  chat?.on('lookup', (result) => toRenderer('chat-lookup', result));
  chat?.on('rank-set', (result) => toRenderer('chat-rank-set', result));
  chat?.on('rank-history', (result) => toRenderer('chat-history-ranks', result));
  chat?.on('message', (message) => toRenderer('chat-message', message));
  chat?.on('history', (messages) => toRenderer('chat-history', messages));
  chat?.on('people', (people) => toRenderer('chat-people', people));
  chat?.on('bugs', (bugs) => toRenderer('chat-bugs', bugs));
  chat?.on('capes', (capes) => toRenderer('chat-capes', capes));
  chat?.on('ranked', (people) => toRenderer('chat-ranked', people));
  chat?.on('admin-result', (result) => toRenderer('chat-admin-result', result));
  chat?.on('bug-filed', (id) => toRenderer('chat-bug-filed', id));
  ipcMain.handle('chat:state', () => chat?.current() ?? { configured: false, status: 'offline', online: 0, announcement: null, admin: false });
  ipcMain.handle('chat:connect', async () => {
    if (!chat) throw new Error('Global chat is not available in this build.');
    const accounts = launcher.auth.list();
    const accountId = launcher.settings.get().accounts.selectedAccountId ?? accounts[0]?.id;
    if (!accountId) throw new Error('Sign in with Microsoft before joining chat.');
    const account = accounts.find((a) => a.id === accountId);
    if (!account) throw new Error('Sign in with Microsoft before joining chat.');
    if (account.type !== 'msa') throw new Error('Global chat needs a Microsoft account, so that names cannot be faked.');
    const session = await launcher.auth.session(accountId);
    return chat.connect({ name: session.name, uuid: session.uuid, accessToken: session.accessToken, type: 'msa' });
  });
  ipcMain.handle('chat:disconnect', () => chat?.disconnect());
  ipcMain.handle('chat:send', (_e, text: unknown) => chat?.send(str(text, 'message', 400)) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:announce', (_e, text: unknown) => chat?.announce(text === null ? null : str(text, 'announcement', 300)) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:stats', () => chat?.stats() ?? null);
  ipcMain.handle('chat:report-bug', (_e, report: unknown) => {
    if (!chat) return { ok: false, reason: 'Chat is not available.' };
    const r = (report ?? {}) as Record<string, unknown>;
    const field = (key: string, max: number) => (typeof r[key] === 'string' ? String(r[key]).slice(0, max) : '');
    return chat.reportBug({
      title: field('title', 120),
      detail: field('detail', 4000),
      steps: field('steps', 1000),
      minecraft: field('minecraft', 40),
      snowball: field('snowball', 40),
      loader: field('loader', 40),
      logs: field('logs', 20000),
    });
  });
  ipcMain.handle('chat:admin', (_e, action: unknown, extra: unknown) =>
    chat?.admin(str(action, 'action', 20), (extra ?? {}) as Record<string, unknown>) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:set-plus', (_e, uuid: unknown, on: unknown) => chat?.setPlus(str(uuid, 'uuid', 40), on !== false) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:lookup', (_e, name: unknown) => chat?.lookup(str(name, 'name', 16)) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:resolve', (_e, name: unknown) => chat?.resolve(str(name, 'name', 16)) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:set-rank', (_e, uuid: unknown, rank: unknown) =>
    chat?.setRank(str(uuid, 'uuid', 40), str(rank, 'rank', 20) as never) ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('chat:moderate', (_e, action: unknown, uuid: unknown, minutes: unknown) =>
    chat?.moderateChat(str(action, 'action', 16) as 'mute' | 'unmute' | 'clear', uuid === undefined || uuid === null ? undefined : str(uuid, 'uuid', 40), typeof minutes === 'number' ? minutes : undefined)
      ?? { ok: false, reason: 'Chat is not available.' });
  ipcMain.handle('mods:scan', (_e, id: unknown) => launcher.scanMods(str(id, 'instance id')));
  ipcMain.handle('import:detect', () => launcher.findOtherLaunchers());
  // Folders are chosen here, in the main process, and remembered: an import only ever reads a
  // folder a launcher was found in or one the player picked in this dialog, never a path the page sent.
  const pickedImports = new Map<string, Awaited<ReturnType<Launcher['inspectImportFolder']>>>();
  ipcMain.handle('import:pick-folder', async () => {
    const result = await dialog.showOpenDialog(win, { title: 'Choose the folder to import', properties: ['openDirectory'] });
    if (result.canceled || !result.filePaths[0]) return null;
    const found = await launcher.inspectImportFolder(result.filePaths[0]);
    if (found) pickedImports.set(found.id, found);
    return found;
  });
  ipcMain.handle('import:run', async (_e, found: unknown, options: unknown, version: unknown) => {
    const f = found as { id?: unknown };
    let known = pickedImports.get(String(f?.id)) ?? (await launcher.findOtherLaunchers()).find((i) => i.id === f?.id);
    if (!known) throw new Error('That instance is no longer where it was; scan again.');
    // Only a folder that does not say its version takes one from the page, and only a release number.
    if (!known.minecraftVersion && typeof version === 'string' && /^\d+\.\d+(\.\d+)?$/.test(version)) known = { ...known, minecraftVersion: version };
    const o = (options ?? {}) as Record<string, unknown>;
    const pick = (key: string) => o[key] !== false;
    return launcher.importFromLauncher(known, {
      mods: pick('mods'),
      config: pick('config'),
      resourcePacks: pick('resourcePacks'),
      shaderPacks: pick('shaderPacks'),
      saves: pick('saves'),
      options: pick('options'),
    });
  });
  ipcMain.handle('app:version', () => app.getVersion());
  ipcMain.handle('appearance:pick-background', () => pickBackground(win, launcher.paths.root));
  ipcMain.handle('appearance:background', () => backgroundDataUrl(launcher.paths.root));
  ipcMain.handle('appearance:clear-background', () => clearBackground(launcher.paths.root));
  ipcMain.handle('updates:state', () => updates?.current() ?? { status: 'manual', version: app.getVersion(), message: 'Updates are not available in this build.' });
  ipcMain.handle('updates:check', () => updates?.check(true) ?? null);
  ipcMain.handle('updates:install', () => updates?.install());
  // Only ever the one fixed page: the renderer cannot ask for any other address to be opened.
  ipcMain.handle('updates:open-download', () => shell.openExternal(DOWNLOAD_PAGE));
  ipcMain.handle('app:release-notes', (_e, version: unknown) => {
    const notes = loadChangelog(join(app.getAppPath(), 'dist', 'CHANGELOG.md'));
    return typeof version === 'string' && version ? notesFor(notes, version) : notes.slice(0, 8);
  });
  // Today's log file, tail-first, as readable lines rather than the JSON they are stored as.
  // Everything on disk has already been through redaction, so this is safe to paste into a report.
  ipcMain.handle('logs:copy', async () => {
    const { readFile } = await import('node:fs/promises');
    const file = join(launcher.paths.logs, `launcher-${new Date().toISOString().slice(0, 10)}.log`);
    const text = await readFile(file, 'utf8').catch(() => '');
    if (!text) return 'No log entries have been written today.';
    const lines = text.trimEnd().split('\n').slice(-400).map((line) => {
      try {
        const r = JSON.parse(line) as { time: string; level: string; scope: string; message: string; data?: unknown };
        return `[${r.time}] ${r.level.padEnd(5)} ${r.scope}: ${r.message}${r.data ? ` ${JSON.stringify(r.data)}` : ''}`;
      } catch {
        return line;
      }
    });
    return lines.join('\n');
  });
  ipcMain.handle('updates:diagnostics', () => updates?.diagnostics() ?? 'No update service in this build.');
  const send = (event: string, payload: unknown) => {
    if (!win.isDestroyed()) win.webContents.send(`evt:${event}`, payload);
  };
  launcher.on('progress', (p) => send('progress', p));
  launcher.activity.on('activity', (e) => send('activity', e));
  launcher.processes.on('log', (l) => send('game-log', l));
  launcher.processes.on('started', () => send('state', null));
  launcher.on('phase', () => send('state', null));
  presence?.rpc.on('status', () => send('state', null));
  launcher.processes.on('exit', (e) => {
    send('game-exit', e);
    send('state', null);
  });
  logSink.subscribe((r) => send('launcher-log', { time: r.time, level: r.level, scope: r.scope, message: r.message }));

  const handle = (channel: string, fn: (...args: any[]) => unknown) => {
    ipcMain.handle(channel, async (event, ...args) => {
      if (event.sender !== win.webContents) throw new Error('Unauthorized sender');
      try {
        return await fn(...args);
      } catch (err) {
        log.warn(`${channel} failed`, { error: (err as Error).message });
        // Mod work talks to Modrinth: network trouble is said in plain words instead of "fetch failed".
        const plain = /^(browse|mods|perf):/.test(channel) ? explainModError(err) : null;
        throw new Error(plain ?? (err as Error).message);
      }
    });
  };

  const instanceId = async (value: unknown): Promise<string> => {
    const id = str(value, 'instance id', 64);
    if (!(await launcher.instances.list()).some((i) => i.config.id === id)) throw new Error('That instance no longer exists.');
    return id;
  };

  const dto = async (id: string) => {
    const summary = (await launcher.instances.list()).find((i) => i.config.id === id);
    if (!summary) throw new Error('Instance not found');
    return toDto(summary, launcher);
  };

  handle('state:get', async (): Promise<Snowball.AppState> => {
    const rec = recommendMemory();
    const instances = await launcher.instances.list();
    return {
      instances: instances.map((i) => toDto(i, launcher)),
      accounts: launcher.auth.list(),
      settings: launcher.settings.get(),
      memory: { totalMb: rec.totalMb, recommendedMaxMb: rec.recommendedMaxMb, safeUpperLimitMb: rec.safeUpperLimitMb },
      profiles: [{ id: 'none', name: 'None', description: 'No optimisation mods are managed by the launcher.', mods: [] }, ...PERFORMANCE_PROFILES.map((p) => ({ id: p.id, name: p.name, description: p.description, mods: p.mods.map((m) => m.name) }))],
      dataRoot: launcher.paths.root,
      snowballBuilds: launcher.core.registry.builds.map((b) => ({ version: b.version, minecraft: b.label })),
      canAddOffline: launcher.auth.canAddOffline(),
      discord: { configured: presence?.rpc.configured ?? false, status: presence?.rpc.status ?? 'off' },
      microsoftSignInConfigured: launcher.microsoftSignInConfigured,
      // From the app itself: the npm variable this used to read only exists in development, so every
      // installed copy said 1.5.1.
      launcherVersion: app.getVersion(),
    };
  });

  handle('versions:list', async (includeSnapshots: unknown) =>
    (await launcher.versions.listAvailable(includeSnapshots === true)).map((v) => ({ id: v.id, type: v.type, releaseTime: v.releaseTime })));

  handle('loaders:versions', async (loaderId: unknown, mc: unknown) => {
    const loader = launcher.loaders.get(str(loaderId, 'loader', 16) as InstanceConfig['loader']);
    return loader ? loader.listVersions(str(mc, 'Minecraft version', 64)) : [];
  });

  handle('instances:create', async (raw: Snowball.CreateInstance) => {
    const loader = LOADER_IDS.includes(raw?.loader) ? raw.loader : 'vanilla';
    const profile = PROFILE_IDS.includes(raw?.performanceProfile) ? raw.performanceProfile : 'none';
    const config = await launcher.createInstance({
      name: str(raw?.name, 'name', 64),
      minecraftVersion: str(raw?.minecraftVersion, 'Minecraft version', 64),
      loader,
      loaderVersion: raw?.loaderVersion ? str(raw.loaderVersion, 'loader version', 64) : null,
      performanceProfile: profile,
    });
    return dto(config.id);
  });

  handle('instances:update', async (id: unknown, patch: Snowball.InstancePatch) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before editing this instance.');
    await launcher.instances.update(iid, (c) => {
      if (typeof patch.name === 'string') c.name = str(patch.name, 'name', 64);
      if (typeof patch.minecraftVersion === 'string' && patch.minecraftVersion !== c.minecraftVersion) {
        c.minecraftVersion = str(patch.minecraftVersion, 'Minecraft version', 64);
        c.loaderVersion = null;
      }
      if (patch.loader && LOADER_IDS.includes(patch.loader) && patch.loader !== c.loader) {
        c.loader = patch.loader;
        c.loaderVersion = null;
        c.pendingFabricApi = patch.loader === 'fabric';
      }
      if (patch.loaderVersion !== undefined) c.loaderVersion = patch.loaderVersion ? str(patch.loaderVersion, 'loader version', 64) : null;
      if (patch.javaExecutable !== undefined) c.java.executable = patch.javaExecutable ? str(patch.javaExecutable, 'Java path', 1024) : null;
      if (patch.memory) c.memory = { minMb: Number(patch.memory.minMb), maxMb: Number(patch.memory.maxMb) };
      if (typeof patch.jvmArgs === 'string') c.jvmArgs = splitArgs(str(patch.jvmArgs, 'JVM arguments', 4096));
      if (typeof patch.gameArgs === 'string') c.gameArgs = splitArgs(str(patch.gameArgs, 'game arguments', 4096));
      if (patch.window) c.window = { width: Number(patch.window.width), height: Number(patch.window.height), fullscreen: patch.window.fullscreen === true };
    });
    return dto(iid);
  });

  handle('instances:delete', async (id: unknown) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before deleting this instance.');
    await launcher.instances.delete(iid);
  });

  handle('instances:clone', async (id: unknown, name: unknown) => {
    const copy = await launcher.instances.clone(await instanceId(id), str(name, 'name', 64));
    return dto(copy.id);
  });

  handle('instances:open-folder', async (id: unknown, folder: unknown) => {
    const iid = await instanceId(id);
    const f = str(folder, 'folder', 32);
    if (!FOLDERS.has(f)) throw new Error('Unknown folder');
    const path = f === 'root' ? launcher.instances.instanceDir(iid) : safeJoin(launcher.instances.gameDir(iid), f);
    await import('node:fs/promises').then((fs) => fs.mkdir(path, { recursive: true }));
    const error = await shell.openPath(path);
    if (error) throw new Error(error);
  });

  handle('mods:list', async (id: unknown) => {
    const iid = await instanceId(id);
    const config = await launcher.instances.load(iid);
    const gameDir = launcher.instances.gameDir(iid);
    const mods = await launcher.mods.list(gameDir);
    const managed = new Set(config.managedMods);
    return {
      mods: mods.map((m) => ({ fileName: m.fileName, enabled: m.enabled, name: m.name, id: m.id, version: m.version, loader: m.loader, size: m.size, managed: managed.has(m.fileName.replace(/\.disabled$/, '')), protection: m.protection ?? null, error: m.error })),
      issues: launcher.mods.analyze(mods, config.minecraftVersion, config.loader).map((i) => ({ severity: i.severity, message: i.message, files: i.files, dependency: i.dependency })),
    };
  });

  /** The mods folder is the game's while it runs: Windows locks loaded jars, and elsewhere a change would not reach the running game. */
  const assertStopped = (iid: string, doing: string) => {
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error(`Stop the game before ${doing}.`);
  };

  handle('mods:set-enabled', async (id: unknown, fileName: unknown, enabled: unknown) => {
    const iid = await instanceId(id);
    assertStopped(iid, 'turning mods on or off');
    const gameDir = launcher.instances.gameDir(iid);
    const name = str(fileName, 'file name');
    const mod = (await launcher.mods.list(gameDir)).find((m) => m.fileName === name);
    if (!mod) throw new Error('Mod not found');
    await launcher.mods.setEnabled(gameDir, name, enabled === true);
    if (mod.id) await launcher.mods.recordToggle(gameDir, mod.id, enabled === true);
  });

  handle('mods:remove', async (id: unknown, fileName: unknown) => {
    const iid = await instanceId(id);
    assertStopped(iid, 'removing mods');
    await launcher.mods.remove(launcher.instances.gameDir(iid), str(fileName, 'file name'));
  });

  handle('mods:add', async (id: unknown) => {
    const iid = await instanceId(id);
    assertStopped(iid, 'adding mods');
    const result = await dialog.showOpenDialog(win, { title: 'Add mods', properties: ['openFile', 'multiSelections'], filters: [{ name: 'Minecraft mods', extensions: ['jar'] }] });
    const errors: string[] = [];
    let added = 0;
    for (const file of result.canceled ? [] : result.filePaths) {
      try {
        await launcher.mods.install(launcher.instances.gameDir(iid), file);
        added++;
      } catch (err) {
        errors.push(`${join(file).split(/[\\/]/).pop()}: ${(err as Error).message}`);
      }
    }
    return { added, errors };
  });

  const modTarget = async (iid: string) => {
    const config = await launcher.instances.load(iid);
    return { gameDir: launcher.instances.gameDir(iid), minecraftVersion: config.minecraftVersion, loader: config.loader };
  };

  handle('browse:search', async (raw: Snowball.ModSearchOptions) => {
    const offset = Number.isInteger(raw?.offset) ? Math.min(Math.max(raw.offset, 0), 10_000) : 0;
    return launcher.modrinth.search({
      query: typeof raw?.query === 'string' ? str(raw.query, 'search text', 200) : '',
      loader: typeof raw?.loader === 'string' && MOD_LOADERS.includes(raw.loader) ? raw.loader : null,
      gameVersion: raw?.gameVersion ? str(raw.gameVersion, 'Minecraft version', 64) : null,
      sort: SEARCH_SORTS.includes(raw?.sort) ? raw.sort : 'relevance',
      offset,
      limit: 20,
    });
  });

  handle('browse:install', async (id: unknown, projectId: unknown) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before installing mods.');
    const project = str(projectId, 'project id', 64);
    if (!/^[A-Za-z0-9_.-]+$/.test(project)) throw new Error('Invalid project id');
    return launcher.modrinth.install(await modTarget(iid), project);
  });

  handle('mods:installed-projects', async (id: unknown) =>
    (await launcher.modrinth.installedProjects(launcher.instances.gameDir(await instanceId(id)))).map((p) => p.projectId));

  handle('mods:check-updates', async (id: unknown) => launcher.modrinth.checkUpdates(await modTarget(await instanceId(id))));

  handle('mods:update', async (id: unknown, fileName: unknown) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before updating mods.');
    return launcher.updateMod(iid, str(fileName, 'file name'));
  });

  handle('perf:apply', async (id: unknown, profile: unknown) => {
    const iid = await instanceId(id);
    if (!PROFILE_IDS.includes(profile as never)) throw new Error('Unknown performance profile');
    assertStopped(iid, 'changing the performance profile');
    return launcher.applyPerformanceProfile(iid, profile as InstanceConfig['performanceProfile']);
  });

  handle('java:detect', () => launcher.java.detect());
  handle('java:validate', (path: unknown, major: unknown) => launcher.java.validateFor(str(path, 'Java path', 1024), typeof major === 'number' ? major : undefined));
  handle('java:browse', async () => {
    const result = await dialog.showOpenDialog(win, { title: 'Select Java executable', properties: ['openFile'], filters: process.platform === 'win32' ? [{ name: 'Java', extensions: ['exe'] }] : [] });
    return result.canceled ? null : result.filePaths[0] ?? null;
  });

  handle('game:launch', async (id: unknown) => {
    const iid = await instanceId(id);
    // Runs in the background so the window never blocks on downloads or installers.
    launcher.launch(iid).catch((err: Error) => send('launch-error', { instanceId: iid, message: err.message }));
  });
  handle('game:stop', async (id: unknown) => launcher.stop(await instanceId(id)));
  handle('game:logs', async (id: unknown) => launcher.processes.recentLines(await instanceId(id)));
  handle('game:activity', async (id: unknown) => launcher.activity.recent(await instanceId(id)));

  handle('core:status', async (id: unknown) => launcher.inspectCore(await instanceId(id)));
  handle('core:repair', async (id: unknown) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before repairing Snowball Client.');
    return launcher.repairCore(iid);
  });
  handle('game:verify-files', async (id: unknown) => {
    const iid = await instanceId(id);
    if (launcher.processes.isRunning(iid) || launcher.launchPhase(iid)) throw new Error('Stop the game before checking its files.');
    return launcher.verifyGameFiles(iid);
  });

  handle('core:supports', async (mc: unknown, loader: unknown) =>
    launcher.snowballSupport(str(mc, 'Minecraft version', 64), LOADER_IDS.includes(loader as never) ? (loader as InstanceConfig['loader']) : 'vanilla'));

  handle('settings:update', async (patch: Partial<Snowball.Settings>) => {
    const updated = await launcher.settings.update((s) => {
      // performance was missing, so the "Install optimisation mods" switch never saved.
      for (const key of ['appearance', 'downloads', 'java', 'game', 'accounts', 'updates', 'performance', 'discord', 'logs'] as const) {
        if (patch && typeof patch[key] === 'object' && patch[key] !== null) Object.assign(s[key], patch[key]);
      }
      if (patch && 'selectedInstanceId' in patch) s.selectedInstanceId = typeof patch.selectedInstanceId === 'string' ? patch.selectedInstanceId : null;
    });
    logSink.configure({ minLevel: updated.logs.debug ? 10 : 20 });
    if (patch && typeof patch.discord === 'object') await presence?.setEnabled(updated.discord.enabled);
    return updated;
  });

  handle('accounts:add-offline', (name: unknown) => launcher.auth.addOffline(str(name, 'name', 16)));
  handle('accounts:remove', async (id: unknown) => {
    await launcher.auth.remove(str(id, 'account id', 64));
    if (launcher.settings.get().accounts.selectedAccountId === id) await launcher.settings.update((s) => (s.accounts.selectedAccountId = null));
  });
  handle('accounts:select', async (id: unknown) => {
    const aid = str(id, 'account id', 64);
    if (!launcher.auth.list().some((a) => a.id === aid)) throw new Error('Account not found');
    await launcher.settings.update((s) => (s.accounts.selectedAccountId = aid));
  });
  handle('accounts:sign-in-microsoft', async () => {
    const account = await launcher.auth.signInWithMicrosoft((request) => openMicrosoftLogin(win, request));
    await launcher.settings.update((s) => (s.accounts.selectedAccountId = account.id));
    return launcher.auth.list().find((a) => a.id === account.id);
  });

  // ---------- skins ----------
  /** The account whose skin is changed: the one chosen in Settings, picked as chat picks it. */
  const skinAccount = () => {
    const accounts = launcher.auth.list();
    const accountId = launcher.settings.get().accounts.selectedAccountId ?? accounts[0]?.id;
    return accounts.find((a) => a.id === accountId) ?? null;
  };
  const skinId = (value: unknown): string => {
    const id = str(value, 'skin id', 12);
    if (!SKIN_ID.test(id)) throw new Error('Invalid skin id');
    return id;
  };
  // Pictures go to the page as data URLs: its CSP allows data: images, never the filesystem.
  const skinLibrary = async (): Promise<Snowball.SkinLibrary> => {
    const account = skinAccount();
    const skins = await Promise.all((await launcher.skins.library.list()).map(async (skin) => {
      const png = await launcher.skins.library.png(skin.id).catch(() => null);
      return png ? { ...skin, image: `data:image/png;base64,${png.toString('base64')}` } : null;
    }));
    const worn = account ? launcher.skins.equippedFor(account.id) : null;
    return {
      skins: skins.filter((s): s is Snowball.Skin => s !== null),
      equipped: worn?.texture ?? null,
      equippedVariant: worn?.variant ?? null,
      account: account ? { name: account.name, canEquip: account.type === 'msa' } : null,
    };
  };
  const added = async (result: { skin: { id: string }; existed: boolean }): Promise<Snowball.SkinAdded> =>
    ({ library: await skinLibrary(), id: result.skin.id, existed: result.existed });

  handle('skins:list', () => skinLibrary());
  handle('skins:sync', async () => {
    const account = skinAccount();
    // Offline accounts have no skin at Mojang to ask about; the library still works without one.
    const result = account?.type === 'msa' ? await launcher.skins.sync(account.id) : null;
    return { library: await skinLibrary(), imported: result?.added?.id ?? null };
  });
  handle('skins:add-username', async (name: unknown) => {
    const wanted = str(name, 'name', 16).trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(wanted)) throw new Error('Minecraft names are 3 to 16 letters, numbers or underscores.');
    return added(await launcher.skins.addByUsername(wanted));
  });
  handle('skins:add-url', async (url: unknown) => {
    const link = str(url, 'link', 2048).trim();
    if (!/^https:\/\//i.test(link)) throw new Error('Only https:// links can be added.');
    return added(await launcher.skins.addByUrl(link));
  });
  // The file is chosen here, in the main process: the page never names a path.
  handle('skins:import-file', async () => {
    const result = await dialog.showOpenDialog(win, { title: 'Import a skin', properties: ['openFile'], filters: [{ name: 'Minecraft skins', extensions: ['png'] }] });
    if (result.canceled || !result.filePaths[0]) return null;
    return added({ skin: await launcher.skins.addFile(result.filePaths[0]), existed: false });
  });
  handle('skins:rename', async (id: unknown, name: unknown) => {
    const wanted = str(name, 'name', 32).trim();
    if (!wanted || /[\u0000-\u001f\u007f-\u009f]/.test(wanted)) throw new Error('Skin names are 1 to 32 characters.');
    await launcher.skins.library.update(skinId(id), { name: wanted });
    return skinLibrary();
  });
  handle('skins:set-favourite', async (id: unknown, favourite: unknown) => {
    if (typeof favourite !== 'boolean') throw new Error('Invalid favourite');
    await launcher.skins.library.update(skinId(id), { favourite });
    return skinLibrary();
  });
  handle('skins:set-variant', async (id: unknown, variant: unknown) => {
    if (variant !== 'classic' && variant !== 'slim') throw new Error('Invalid arm model');
    await launcher.skins.library.update(skinId(id), { variant });
    return skinLibrary();
  });
  handle('skins:delete', async (id: unknown) => {
    await launcher.skins.library.remove(skinId(id));
    return skinLibrary();
  });
  handle('skins:equip', async (id: unknown) => {
    const sid = skinId(id);
    await launcher.skins.equip(skinAccount()?.id ?? null, sid);
    return skinLibrary();
  });
  // Pictures dropped into this folder join the library the next time it is read.
  handle('skins:open-folder', async () => {
    const { mkdir } = await import('node:fs/promises');
    await mkdir(launcher.paths.skins, { recursive: true });
    const error = await shell.openPath(launcher.paths.skins);
    if (error) throw new Error(error);
  });

  handle('app:open-folder', async (folder: unknown) => {
    const path = folder === 'logs' ? launcher.paths.logs : launcher.paths.root;
    const error = await shell.openPath(path);
    if (error) throw new Error(error);
  });
}
