/**
 * Data shapes exchanged between the Electron main process and the renderer. Declared globally
 * (no imports/exports) so the renderer compiles to a plain script with no module loader.
 */
declare namespace Snowball {
  type LoaderId = 'vanilla' | 'fabric' | 'quilt' | 'forge' | 'neoforge';
  type PerformanceProfileId = 'none' | 'balanced' | 'fps-boost' | 'maximum-fps' | 'visual-quality';
  type FolderId = 'root' | 'mods' | 'config' | 'resourcepacks' | 'shaderpacks' | 'saves' | 'screenshots' | 'logs' | 'crash-reports';

  interface Instance {
    id: string;
    name: string;
    minecraftVersion: string;
    loader: LoaderId;
    /** Loader name for this instance's version ("Legacy Fabric" for Fabric on 1.13.2 and older). */
    loaderName: string;
    loaderVersion: string | null;
    /** Modrinth loader tags this instance can install mods for. */
    modLoaders: string[];
    javaExecutable: string | null;
    memory: { minMb: number; maxMb: number };
    jvmArgs: string;
    gameArgs: string;
    window: { width: number; height: number; fullscreen: boolean };
    /** Snowball Client build for this instance's version and loader; supported is false when none exists yet. */
    snowball: { supported: boolean; version: string | null };
    performanceProfile: PerformanceProfileId;
    created: string;
    lastPlayed: string | null;
    totalPlayMs: number;
    running: boolean;
    /** preparing: files and sign-in; launching: Minecraft is opening; running: its window is up. */
    launchPhase: 'preparing' | 'launching' | 'running' | null;
    error?: string;
  }

  interface InstancePatch {
    name?: string;
    minecraftVersion?: string;
    loader?: LoaderId;
    loaderVersion?: string | null;
    javaExecutable?: string | null;
    memory?: { minMb: number; maxMb: number };
    jvmArgs?: string;
    gameArgs?: string;
    window?: { width: number; height: number; fullscreen: boolean };
  }

  interface CreateInstance {
    name: string;
    minecraftVersion: string;
    loader: LoaderId;
    loaderVersion: string | null;
    performanceProfile: PerformanceProfileId;
  }

  interface Mod {
    fileName: string;
    enabled: boolean;
    name: string;
    id: string | null;
    version: string | null;
    loader: string;
    size: number;
    managed: boolean;
    /** The Fabric API a Snowball instance needs ("required") can be updated but not removed or turned off. */
    protection: 'required' | null;
    error?: string;
  }

  interface CoreReport {
    supported: boolean;
    build: { version: string; minecraft: string } | null;
    client: 'unsupported' | 'ok' | 'missing' | 'damaged';
    clientJar: string | null;
    fabricApi: 'ok' | 'missing' | 'disabled' | 'not-needed';
    problems: string[];
  }

  interface ActivityEvent {
    instanceId: string;
    time: number;
    level: 'info' | 'success' | 'warn' | 'error';
    message: string;
  }

  type ModSort = 'relevance' | 'downloads' | 'follows' | 'updated' | 'newest';

  interface ModSearchOptions {
    query: string;
    loader: string | null;
    gameVersion: string | null;
    sort: ModSort;
    offset: number;
  }

  interface ModSearchHit {
    projectId: string;
    slug: string;
    title: string;
    author: string;
    description: string;
    iconUrl: string | null;
    downloads: number;
    follows: number;
    updated: string;
    loaders: string[];
    gameVersions: string[];
    versionRange: string;
  }

  interface ModUpdate {
    fileName: string;
    projectId: string;
    currentVersion: string;
    newVersion: string;
  }

  interface ModIssue {
    severity: 'error' | 'warning';
    message: string;
    files: string[];
    /** Set when a mod needs another mod; slug is present when it can be installed straight from Modrinth. */
    dependency?: { id: string; name: string; slug: string | null };
  }

  interface Java {
    path: string;
    version: string;
    majorVersion: number;
    vendor: string;
    arch: string;
    is64Bit: boolean;
    source: 'managed' | 'system' | 'manual';
  }

  interface Account {
    id: string;
    type: 'msa' | 'offline';
    name: string;
    uuid: string;
    signedIn: boolean;
  }

  interface Settings {
    appearance: {
      reduceMotion: boolean;
      /** The interface colour, as #rrggbb. Everything accented follows it. */
      accent: string;
      /** 'compact' tightens the spacing throughout, for smaller screens. */
      density: 'cosy' | 'compact';
      /** A picture behind the launcher. The file itself lives in the data folder. */
      background: { enabled: boolean; opacity: number; blur: number };
      /** Snowball's own scene behind the launcher when no picture of the player's is set. */
      scene: boolean;
    };
    downloads: { concurrency: number; retries: number };
    java: { autoDownloadRuntime: boolean; defaultMaxMemoryMb: number | null };
    game: { closeLauncherOnLaunch: boolean; minimizeOnLaunch: boolean; showLogsOnLaunch: boolean };
    accounts: { microsoftClientId: string; selectedAccountId: string | null; rank: string };
    updates: { channel: 'stable' | 'beta'; automatic: boolean };
    performance: { installMods: boolean };
    discord: { enabled: boolean };
    logs: { retainDays: number; debug: boolean };
    selectedInstanceId: string | null;
  }

  interface PerformanceProfile {
    id: PerformanceProfileId;
    name: string;
    description: string;
    mods: string[];
  }

  interface AppState {
    instances: Instance[];
    accounts: Account[];
    settings: Settings;
    memory: { totalMb: number; recommendedMaxMb: number; safeUpperLimitMb: number };
    profiles: PerformanceProfile[];
    dataRoot: string;
    /** Snowball Client builds shipped with this launcher, newest first. */
    snowballBuilds: Array<{ version: string; minecraft: string }>;
    canAddOffline: boolean;
    /** Discord Rich Presence: whether this build has an application, and how the connection is. */
    discord: { configured: boolean; status: 'off' | 'connecting' | 'connected' | 'unavailable' | 'rejected' };
    microsoftSignInConfigured: boolean;
    launcherVersion: string;
  }

  interface Progress {
    instanceId: string;
    stage: string;
    completed?: number;
    total?: number;
  }

  interface GameLog {
    instanceId: string;
    stream: 'stdout' | 'stderr';
    line: string;
    time: number;
    level?: string;
  }

  interface GameExit {
    instanceId: string;
    code: number | null;
    crashed: boolean;
    killedByUser: boolean;
    crashReport: string | null;
    durationMs: number;
  }

  interface LauncherLog {
    time: string;
    level: string;
    scope: string;
    message: string;
  }

  interface MinecraftVersion {
    id: string;
    type: string;
    releaseTime: string;
  }

  interface LoaderVersion {
    version: string;
    stable: boolean;
  }

  type ScanVerdict = 'known' | 'clean' | 'watch' | 'suspicious' | 'dangerous';

  interface KnownMod {
    source: 'Modrinth' | 'Snowball';
    project: string;
    version: string;
  }

  interface ScanReport {
    results: ScanResult[];
    /** False when fingerprints could not be looked up, so nothing was recognised. */
    recognised: boolean;
  }

  interface ScanFinding {
    title: string;
    detail: string;
    where: string;
    weight: number;
  }

  interface ScanResult {
    fileName: string;
    sha1: string;
    sizeBytes: number;
    verdict: ScanVerdict;
    score: number;
    findings: ScanFinding[];
    modId: string | null;
    scannedAt: string;
    known?: KnownMod;
    error?: string;
  }

  interface FoundInstance {
    id: string;
    launcher: string;
    name: string;
    /** Empty when the folder does not say; the player picks the version. */
    minecraftVersion: string;
    loader: LoaderId;
    loaderVersion: string | null;
    gameDir: string;
    mods: number;
    worlds: number;
    resourcePacks: number;
  }

  interface ImportOptions {
    mods: boolean;
    config: boolean;
    resourcePacks: boolean;
    shaderPacks: boolean;
    saves: boolean;
    options: boolean;
  }

  interface ChatMessage {
    id: string;
    name: string;
    uuid: string;
    text: string;
    at: string;
    staff?: boolean;
    system?: boolean;
    rank?: string;
    colour?: string;
  }

  interface RankLookup {
    found: boolean;
    name: string;
    uuid?: string;
    rank?: string;
    given?: { rank: string; at: number; by: string; byName: string } | null;
    history?: { rank: string; at: number; by: string; byName: string }[];
    seen?: { name: string; first: number; last: number; rank: string } | null;
  }

  interface SnowballStats {
    /** The banner everyone sees, served without needing a chat connection. */
    announcement?: string | null;
    online: number;
    today: number;
    week: number;
    total: number;
  }

  interface BugReport {
    id: string;
    title: string;
    detail: string;
    steps?: string;
    minecraft?: string;
    snowball?: string;
    loader?: string;
    by: string;
    uuid: string;
    at: string;
    status: 'open' | 'investigating' | 'fixed' | 'duplicate' | 'invalid';
  }

  /** A Snowball+ player's cape design waiting for staff: 10x16 colours as 960 hex digits. */
  interface CapeRequest {
    uuid: string;
    name: string;
    pixels: string;
    at: number;
    /** They already wear an approved design; this one would replace it. */
    replaces: boolean;
  }

  /** Somebody holding a rank above plain Snowball, for the Ranks overview. */
  interface RankedPerson {
    uuid: string;
    name: string;
    rank: string;
    at: number;
    byName: string;
  }

  /** The server's answer to an admin action: done, or refused with the reason. */
  interface AdminResult {
    action: string;
    ok: boolean;
    message: string;
  }

  interface SnowballPerson {
    uuid: string;
    name: string;
    rank: string;
    first: number;
    last: number;
    muted: boolean;
  }

  interface ChatState {
    configured: boolean;
    status: 'offline' | 'connecting' | 'online' | 'error';
    online: number;
    announcement: string | null;
    admin: boolean;
    rank: string;
    permissions: string[];
    flags: Record<string, boolean>;
    message?: string;
  }

  interface ReleaseNote {
    version: string;
    sections: Array<{ heading: string; items: string[] }>;
  }

  type UpdateStatus = 'idle' | 'checking' | 'up-to-date' | 'downloading' | 'verifying' | 'ready' | 'installing' | 'manual' | 'error';

  interface UpdateState {
    status: UpdateStatus;
    /** The version running right now. */
    version: string;
    newVersion?: string;
    percent?: number;
    transferred?: number;
    total?: number;
    bytesPerSecond?: number;
    checkedAt?: string;
    /** Set once after an update lands, so the launcher can say what changed. */
    justUpdatedFrom?: string;
    /** Where to get the build by hand, for the portable copy that cannot replace itself. */
    downloadUrl?: string;
    /** A failure in plain language, with the raw text kept separately for bug reports. */
    title?: string;
    message?: string;
    hints?: string[];
    detail?: string;
    canRetry?: boolean;
  }

  type SkinVariant = 'classic' | 'slim';

  /** A skin in the library the launcher and the game share (design/skins.md). */
  interface Skin {
    id: string;
    name: string;
    /** classic: 4-pixel arms (Minecraft's "wide"); slim: 3-pixel arms. */
    variant: SkinVariant;
    favourite: boolean;
    added: number;
    source: string;
    /** Mojang's hash for this skin, when known; the skin is equipped when it matches SkinLibrary.equipped. */
    texture: string | null;
    /** The PNG as a data URL: the page may show data: images, never files. */
    image: string;
  }

  interface SkinLibrary {
    /** Favourites first, then newest. */
    skins: Skin[];
    /** The hash of the skin the account wears, once Mojang has been asked; null until then. */
    equipped: string | null;
    /** The arms that skin is worn with, so a skin switched to the other arm model can be equipped again. */
    equippedVariant: SkinVariant | null;
    /** The account skins are changed for. Offline accounts cannot equip (canEquip false). */
    account: { name: string; canEquip: boolean } | null;
  }

  interface SkinAdded {
    library: SkinLibrary;
    id: string;
    /** The skin was already in the library, so nothing was added. */
    existed: boolean;
  }

  type EventName = 'progress' | 'game-log' | 'game-exit' | 'launch-error' | 'launcher-log' | 'state' | 'activity' | 'update' | 'chat-state' | 'chat-message' | 'chat-history' | 'chat-people' | 'chat-bugs' | 'chat-bug-filed' | 'chat-lookup' | 'chat-rank-set' | 'chat-history-ranks' | 'chat-capes' | 'chat-ranked' | 'chat-admin-result';

  interface Api {
    getState(): Promise<AppState>;
    listMinecraftVersions(includeSnapshots: boolean): Promise<MinecraftVersion[]>;
    listLoaderVersions(loader: LoaderId, minecraftVersion: string): Promise<LoaderVersion[]>;
    createInstance(options: CreateInstance): Promise<Instance>;
    updateInstance(id: string, patch: InstancePatch): Promise<Instance>;
    deleteInstance(id: string): Promise<void>;
    cloneInstance(id: string, name: string): Promise<Instance>;
    openInstanceFolder(id: string, folder: FolderId): Promise<void>;
    listMods(id: string): Promise<{ mods: Mod[]; issues: ModIssue[] }>;
    setModEnabled(id: string, fileName: string, enabled: boolean): Promise<void>;
    removeMod(id: string, fileName: string): Promise<void>;
    addMods(id: string): Promise<{ added: number; errors: string[] }>;
    searchMods(options: ModSearchOptions): Promise<{ hits: ModSearchHit[]; total: number; offset: number }>;
    installMod(id: string, projectId: string): Promise<{ installed: string[] }>;
    installedModProjects(id: string): Promise<string[]>;
    checkModUpdates(id: string): Promise<ModUpdate[]>;
    updateMod(id: string, fileName: string): Promise<{ oldFile: string; newFile: string; version: string }>;
    applyPerformanceProfile(id: string, profile: PerformanceProfileId): Promise<{ installed: string[]; unavailable: string[] }>;
    detectJava(): Promise<Java[]>;
    validateJava(path: string, requiredMajor: number | null): Promise<{ ok: boolean; message?: string; java?: Java }>;
    browseJava(): Promise<string | null>;
    launch(id: string): Promise<void>;
    stop(id: string): Promise<boolean>;
    gameLogs(id: string): Promise<GameLog[]>;
    gameActivity(id: string): Promise<ActivityEvent[]>;
    coreStatus(id: string): Promise<CoreReport>;
    repairCore(id: string): Promise<CoreReport>;
    /** Re-checks every Minecraft file of an instance and downloads anything missing or damaged. */
    verifyGameFiles(id: string): Promise<{ verified: true }>;
    snowballSupport(minecraftVersion: string, loader: LoaderId): Promise<{ supported: boolean; version: string | null; fabricApi: string; performanceProfiles: boolean }>;
    updateSettings(patch: Partial<Settings>): Promise<Settings>;
    addOfflineAccount(name: string): Promise<Account>;
    removeAccount(id: string): Promise<void>;
    selectAccount(id: string): Promise<void>;
    signInMicrosoft(): Promise<Account>;
    openLauncherFolder(folder: 'root' | 'logs'): Promise<void>;
    scanMods(instanceId: string): Promise<ScanReport>;
    findOtherLaunchers(): Promise<FoundInstance[]>;
    /** version: only used when the folder does not say which Minecraft it is for. */
    importFromLauncher(instance: FoundInstance, options: Partial<ImportOptions>, version?: string): Promise<Instance>;
    pickImportFolder(): Promise<FoundInstance | null>;
    chatState(): Promise<ChatState>;
    joinChat(): Promise<ChatState>;
    leaveChat(): Promise<void>;
    sendChat(text: string): Promise<{ ok: boolean; reason?: string }>;
    announce(text: string | null): Promise<{ ok: boolean; reason?: string }>;
    moderateChat(action: 'mute' | 'unmute' | 'clear', uuid?: string, minutes?: number): Promise<{ ok: boolean; reason?: string }>;
    setSnowballPlus(uuid: string, on: boolean): Promise<{ ok: boolean; reason?: string }>;
    setRank(uuid: string, rank: string): Promise<{ ok: boolean; reason?: string }>;
    lookupPlayer(name: string): Promise<{ ok: boolean; reason?: string }>;
    /** A Minecraft name's account id, from Mojang. */
    resolvePlayer(name: string): Promise<{ ok: boolean; uuid?: string; name?: string; reason?: string }>;
    snowballStats(): Promise<SnowballStats | null>;
    reportBug(report: Record<string, string>): Promise<{ ok: boolean; reason?: string }>;
    chatAdmin(action: string, extra?: Record<string, unknown>): Promise<{ ok: boolean; reason?: string }>;
    appVersion(): Promise<string>;
    /** Tells the launcher the first real frame is on screen, for its start-up timings. */
    interfaceReady(): Promise<void>;
    updateState(): Promise<UpdateState>;
    checkForUpdates(): Promise<UpdateState | null>;
    installUpdate(): Promise<void>;
    /** Opens the website's download page, for builds that cannot update themselves. */
    openDownloadPage(): Promise<void>;
    updateDiagnostics(): Promise<string>;
    releaseNotes(version?: string): Promise<ReleaseNote | ReleaseNote[] | null>;
    copyLogs(): Promise<string>;
    openLogFolder(): Promise<void>;
    pickBackground(): Promise<{ ok: boolean; dataUrl?: string; reason?: string }>;
    getBackground(): Promise<string | null>;
    clearBackground(): Promise<void>;
    listSkins(): Promise<SkinLibrary>;
    /** Asks Mojang which skin is worn, adding it to the library when it is not there yet. */
    syncSkins(): Promise<{ library: SkinLibrary; imported: string | null }>;
    addSkinByUsername(name: string): Promise<SkinAdded>;
    /** https links only. */
    addSkinByUrl(url: string): Promise<SkinAdded>;
    /** Shows a file dialog; null when nothing was chosen. */
    importSkinFile(): Promise<SkinAdded | null>;
    renameSkin(id: string, name: string): Promise<SkinLibrary>;
    setSkinFavourite(id: string, favourite: boolean): Promise<SkinLibrary>;
    setSkinVariant(id: string, variant: SkinVariant): Promise<SkinLibrary>;
    deleteSkin(id: string): Promise<SkinLibrary>;
    /** Makes the skin the account's real skin at Mojang. */
    equipSkin(id: string): Promise<SkinLibrary>;
    openSkinsFolder(): Promise<void>;
    on(event: EventName, listener: (payload: any) => void): () => void;
  }
}

interface Window {
  snowball: Snowball.Api;
}
