# Snowball launcher: launch, profiles, licences, release

Read-only recon of `launcher/` at version 2.1.0, 2026-12-20. Paths are relative to the repo root; `L/` means `launcher/src/core/`.

Nothing was built, launched or tested for this note. Facts marked **(live)** came from Mojang's, Modrinth's and Fabric's public APIs that day and will change.

## Main points

1. **On 26.2 the launcher drops Mojang's recommended JVM flags.** Mojang now ships them in `arguments.default-user-jvm` (ZGC, compact object headers, pre-touch, string deduplication). The launcher never reads that key, so 26.2 runs on the JVM's default collector.
2. **Performance profiles install nothing unless a setting is turned on.** It is off by default.
3. **Profile mods are "newest on Modrinth today", never pinned.** A benchmark must pin its own jars.
4. **Maximum FPS equals FPS Boost** on both supported modern versions, because ModernFix has no Fabric build for either **(live)**.
5. **A scripted launch already exists**: `launcher/scripts/smoke-launch.mjs`.
6. **No third-party mod jar is bundled.** The licence points are attribution gaps, plus EntityCulling's non-commercial terms alongside the paid Snowball+.

## 1. How a game is launched

Call chain: `Launcher.launch` (`L/Launcher.ts:574`) -> `prepare` (`:342`) -> `buildLaunchPlan` (`L/process/LaunchArguments.ts:64`) -> `ProcessManager.launch` (`L/process/ProcessManager.ts:72`).

### Command line, in order (`LaunchArguments.ts:106-125`)

1. `-Xms<minMb>M -Xmx<maxMb>M` (`:106`)
2. `arguments.jvm` from the version JSON, vanilla entries then loader entries (`:107-108`, merged at `L/minecraft/VersionManager.ts:55-59`). Versions without that block, such as 1.8.9, get `-Djava.library.path=<natives> -cp <classpath>` (`:110`).
3. Mojang's log4j config argument, when there is one (`:112-115`)
4. Launcher arguments (`L/Launcher.ts:614-624`):
   - `-Dfabric.addMods=<root>/client/<version>-<sha1 prefix>/snowball-client.jar` (only when a client build matches)
   - `-Dsnowball.discordAppId=...` and `-Dsnowball.chatUrl=...` (only when configured)
   - `-Dsnowball.rank=...`
   - `-Dsnowball.skinsDir=<root>/skins`
5. The instance's own `jvmArgs` (`:116`). They come last among the JVM arguments.
6. Main class, then game args: `arguments.game` or `minecraftArguments` (`:118-120`), `--width/--height` for old versions (`:121`), `--fullscreen` (`:122`), then the instance's `gameArgs` (`:123`)

### GC and -XX flags

The launcher's own code adds **no** `-XX` flag and selects no collector (no hits for `-XX`, `UseG1`, `ZGC` in `launcher/src`). The only `-XX` flags come from upstream JSON **(live)**:

| Source | Flags that reach the game |
|---|---|
| Mojang `jvm`, 1.21.11 and 26.2 on Windows | `-XX:HeapDumpPath=MojangTricksIntelDriversForPerformance_javaw.exe_minecraft.exe.heapdump` |
| Fabric Loader profile, 1.21.11 and 26.2 | `-XX:+UnlockDiagnosticVMOptions -XX:-UseBASE64Intrinsics` |
| 1.8.9 (Legacy Fabric) | none |

With no collector flag the JVM picks one itself, which is normally G1 on a desktop PC. Not measured here.

**What 26.2 loses.** Its version JSON also has `arguments.default-user-jvm` **(live)**:

- Always: `-Xms2G -Xmx4G -XX:+UseCompactObjectHeaders -XX:+AlwaysPreTouch -XX:+UseStringDeduplication`
- Windows 10.0.17134 and newer, macOS, Linux: `-XX:+UseZGC`
- Older Windows: a tuned G1 set

The launcher's type only knows `game` and `jvm` (`L/minecraft/types.ts:49`), and the merge copies only those two (`VersionManager.ts:55-59`). 1.21.11 and 1.8.9 have no such key. That the official launcher applies these by default is inferred from the key's name, not checked.

**Trap if this is adopted:** those rules use `os.versionRange`, which `ruleMatches` ignores (`L/minecraft/rules.ts:16`, `:44-62`). On Windows both the ZGC and the G1 rule would match, and Java refuses to start with two collectors selected. The rule engine needs `versionRange` support first. The block's own `-Xms/-Xmx` would also compete with the instance's memory setting.

### Heap

- New instance: `-Xmx` = the Settings default if set, otherwise `recommendMemory()`; `-Xms` = min(1024, max) (`L/Launcher.ts:267-269`).
- `recommendMemory` (`L/java/JavaManager.ts:45-51`): a quarter of system RAM rounded down to 512 MB, floor 2048, cap 8192, never above 75% of RAM minus 1 GB. Windows usually reports slightly less than the installed RAM, so a 16 GB PC typically gets 3584 MB and a 32 GB PC 7680 MB.
- Fallback when `instance.json` has no valid memory: 1024/4096 MB (`L/instance/InstanceManager.ts:77`).

### Java runtime

`javaFor` (`L/Launcher.ts:414-442`):

- Required major = the higher of the version JSON's Java and the client jar's `java` dependency (`:418-420`).
- Order: the instance's explicit Java, then any Java already on the PC, and only then a Mojang runtime download (`:425-439`).
- `pickFor` (`JavaManager.ts:266-273`): exact major, 64-bit, first; above Java 8 it falls back to the lowest newer major.
- Detection covers managed runtimes, `JAVA_HOME`, `PATH` and vendor folders (`JavaManager.ts:166-199`).
- `java.exe` becomes `javaw.exe` on Windows (`:337-341`).

| Minecraft | Game asks for (live) | Client jar asks for | Java used |
|---|---|---|---|
| 26.2 | 25 (`java-runtime-epsilon`) | `>=25` | 25 |
| 1.21.11 | 21 (`java-runtime-delta`) | `>=21` | 21 |
| 1.8.9 | 8 (`jre-legacy`) | `>=21` | 21 |

So two players can run different JVM vendors and builds. A benchmark should set `java.executable` explicitly.

### Window

1280x720, not fullscreen, by default (`InstanceManager.ts:80`). Modern versions get the size through the `has_custom_resolution` feature (`LaunchArguments.ts:66-67`).

### Not present

- **Process priority:** `spawn` passes only cwd, windowsHide, stdio, shell and env (`ProcessManager.ts:75`).
- **Windows GPU preference:** no hits for `UserGpuPreferences` or `GpuPreference` in source, scripts or the installer script.
- **`--graphicsBackend`:** not in the launcher. Only Gradle's `runClientGameTest -Pbackend=vulkan` passes it (`client/build.gradle.kts`, the `runClientGameTest` block). Through the launcher it would go in the instance's game arguments.

## 2. Performance profiles

Defined in `L/performance/PerformanceProfiles.ts:27-41`, as Modrinth slugs.

| id | Name | Mods |
|---|---|---|
| `balanced` | Balanced | sodium, lithium, ferrite-core |
| `fps-boost` | FPS Boost | balanced + immediatelyfast, entityculling |
| `maximum-fps` | Maximum FPS | fps-boost + modernfix |
| `visual-quality` | Visual Quality | sodium, iris, ferrite-core, immediatelyfast |

`none` is the default for a new instance (`InstanceManager.ts:81`).

### Off by default

`performance.installMods` is `false` (`L/settings/LauncherSettings.ts:50`). While off, choosing a profile only records it and reports which of its mods are already present (`L/Launcher.ts:516-527`), and launching installs nothing (`:398-399`).

### How versions are chosen

`resolveProfile` (`PerformanceProfiles.ts:78-101`) asks `/v2/project/<slug>/version` for the exact game version and loader, then takes `versions[0]` (`:92`).

- Nothing is pinned, and `version_type` is not checked, so a beta could be picked. The mod browser and Fabric API use `pickVersion`, which prefers releases (`L/mods/Modrinth.ts:140-146`).
- A profile is installed once, not refreshed each launch: launch reinstalls only if the profile changed or `managedMods` is empty (`L/Launcher.ts:399-400`).
- Declared dependencies are not resolved. No gap today: EntityCulling needs Fabric API and Iris needs Sodium, and both are already covered.

What it would pick now **(live)**; all are release builds:

| Mod | Project id | 26.2 | 1.21.11 |
|---|---|---|---|
| sodium | AANobbMI | 0.9.4 (`ptevCkYt`) | 0.8.15 (`YDluZZCl`) |
| lithium | gvQqBUqZ | 0.25.3 (`f7vZ0VWU`) | 0.21.4 (`Ow7wA0kG`) |
| ferrite-core | uXXizFIs | 9.0.0 (`d5ddUdiB`) | 8.2.0 (`Ii0gP3D8`) |
| immediatelyfast | 5ZwdcRci | 1.16.6 (`PzdmDwx6`) | 1.14.4 (`H6kGSQ5g`) |
| entityculling | NNAgCjsB | 1.12.3 (`Ninn8CgH`) | 1.12.3 (`TEVSrwME`) |
| iris | YL57xq9U | 1.11.4 (`gxZWWnKH`) | 1.10.8 (`ka9PDlsN`) |
| modernfix | nmDcB62a | none | none |

ModernFix's newest Fabric build on Modrinth is for 1.21.4.

### Hash checks

Modrinth's SHA-1 and size are passed on (`PerformanceProfiles.ts:98`, `:121`); the download manager rejects a mismatch and retries (`L/download/DownloadManager.ts:176-180`). URLs must be on `cdn.modrinth.com` (`:94`). If Modrinth returned no SHA-1, the profile path would still install the file, while `primaryFile` refuses it (`Modrinth.ts:130`). The hash comes from the same API as the URL, so it catches damage, not a compromised Modrinth.

### Removal

Only file names listed in the instance's `managedMods` are deleted, with or without `.disabled`; Fabric API is protected (`PerformanceProfiles.ts:111-119`). Profile `none` removes them all (`L/Launcher.ts:499-506`).

### Supported versions

Fabric or Quilt only, and not Minecraft 1.3 to 1.13.2 (`L/Launcher.ts:508-513`, `L/minecraft/fabricFamily.ts:5-8`), so 1.8.9 has no profiles. A mod with no build is reported as unavailable rather than failing.

### `config/snowballclient/mod-requests.json`

**Written by the game** (`client/src/main/java/dev/snowballclient/client/perf/ModRequests.java:77-91`): `disabledMods`, `performanceProfile`, `modProfiles`. The launcher does not read `modProfiles`.

The in-game Boost module sets the profile (`client/src/main/java/dev/snowballclient/client/module/fps/FpsBoost.java:197-215`):

| In-game preset | Launcher profile requested |
|---|---|
| Max FPS | `maximum-fps` |
| Balanced | `fps-boost` (not `balanced`) |
| Quality | `visual-quality` |

**Read by the launcher** before each Fabric or Quilt launch (`L/mods/ModManager.ts:328-345`, called at `L/Launcher.ts:394`):

- Mods in `disabledMods` are renamed to `.jar.disabled`.
- **Every other disabled mod is re-enabled**, including one disabled by hand outside Snowball (`:336-338`).
- `snowballclient`, `fabric-api`, `legacy-fabric-api` and `fabricloader` are skipped (`:335`).
- `performanceProfile` is applied only when `installMods` is on and the version is not Legacy Fabric (`L/Launcher.ts:398-404`).

The launcher writes back through `recordPerformanceProfile` (`:348`) and `recordToggle` (`:358`).

## 3. Third-party code and licences

### What ships

| Artifact | Third-party content | Notice included |
|---|---|---|
| Client jars (all three) | Inter Regular, Medium, SemiBold | Yes, `assets/snowballclient/fonts/OFL.txt` |
| Launcher | Monocraft font | Yes, `OFL-Monocraft.txt` beside it |
| Launcher `app.asar` | `electron-updater` and 15 other npm package folders | Each keeps its licence file, except `lazy-val` |
| Launcher folder | Electron, Chromium, ffmpeg | Yes, `LICENSE.electron.txt`, `LICENSES.chromium.html` |
| Launcher `resources/` | `elevate.exe`, added by electron-builder | None seen; origin not checked |
| Website | Monocraft font | Yes |

- No client jar contains a nested jar, and no mod jar is tracked in git. The only tracked jar is the Gradle wrapper.
- Mods are fetched from Modrinth to the player's PC at run time.
- npm licences: MIT and ISC, plus `argparse` (Python-2.0) and `sax` (BlueOak-1.0.0).
- Badge and cape images have generator scripts in `client/tools/`. The PNGs in `client/tools/source-logos/` and the main logo have no written statement of origin.

### Notices

- `LICENSE` (MIT), `launcher/package.json:6` and every `fabric.mod.json` agree on MIT.
- **There is no THIRD_PARTY_NOTICES or NOTICE file anywhere in the repo.**

### Points to look at (report only, not legal advice)

1. **EntityCulling and Snowball+.** EntityCulling's "tr7zw Protective License" **(live)** says the software may not be used for commercial advantage or monetary compensation. Snowball sells Snowball+ by subscription (`server/chat-worker/src/worker.js:47`). FPS Boost and Maximum FPS offer to install the mod. Downloading it for the player is not bundling, but this is worth asking the author about.
2. **Sodium is PolyForm Shield 1.0.0 (live).** It allows use and redistribution with notice, but not to provide a competing product, even a free one. It is not bundled, so there is no breach in what ships. It matters for the overhaul: do not copy Sodium code into the client, and do not bundle it without advice.
3. **Lithium, ImmediatelyFast, ModernFix and Iris are LGPL-3.0; FerriteCore is MIT (live).** Fine as downloads. Bundling would add obligations.
4. **`README.md:230-234` credits Monocraft but not Inter.** The licence text is in the jar, so this is a documentation gap.
5. **The 1.8.9 client jar has no Snowball `LICENSE` file**; the other two have `LICENSE_snowball-client`. `client/legacy/build.gradle.kts` lacks that step.
6. **`lazy-val` (MIT)** is published without a licence file, so its notice does not ship.

Source provenance was checked only by searching for attribution words; none were found. That does not prove nothing was copied.

## 4. Default game options

**None.** The launcher writes no `options.txt`. Its only mentions are in the importer, which copies `options.txt`, `optionsof.txt` and `servers.dat` from another launcher (`L/import/LauncherImport.ts:11`, `:344-346`, `:554`). New instances start on Minecraft's own defaults.

The game client can change video settings once running: the Boost module sets render distance, vsync, frame cap, clouds, particles and more (`FpsBoost.java`, `apply()`). A benchmark should write its own `options.txt` and fix the Boost state.

## 5. Creating and launching from a script

**Yes, a benchmark can launch a real launcher-built instance.** There is no command-line interface in the app, but `Launcher` has no UI code and `launcher/scripts/smoke-launch.mjs` drives it from plain Node: create, launch, wait for the window, run 20 seconds, stop.

```bash
npm run build && node scripts/smoke-launch.mjs 1.21.11 fabric
```

CI runs it on macOS for 1.21.11, 26.2 and 1.8.9 (`.github/workflows/macos.yml:73-83`). No workflow runs it on Windows, and I did not run it.

| Variable | Effect |
|---|---|
| `SMOKE_ROOT` | Data folder. Without it every run downloads into a new temp folder (`smoke-launch.mjs:19`) |
| `SMOKE_TIMEOUT_MS` | Wait for the window, default 15 minutes (`:18`) |
| `SNOWBALLCLIENT_LAUNCHER_HOME` | Data folder for the Electron app only (`L/util/paths.ts:67`); scripts pass `root` directly |

It uses an offline stand-in account (`:30-35`) and reads client jars from `client/build/libs/launcher` (`:25`), so those must be built first.

### For a benchmark script

- Set `memory`, `jvmArgs`, `gameArgs`, `window` and `java.executable` with `launcher.instances.update(id, fn)`.
- Pass `loaderVersion` to `createInstance`. Otherwise it takes the newest stable loader (`L/Launcher.ts:294-305`), which was 0.20.1 **(live)** while the client builds against 0.19.5.
- Fabric API is also the newest build (`Modrinth.ts:254-267`). Replace it with a fixed jar after creation.
- To test profiles, turn on `performance.installMods` first. For repeatable runs, put fixed jars in `mods/` instead, using the version ids above.
- `launcher.stop` uses `taskkill /T /F` on Windows (`ProcessManager.ts:139`). Nothing is flushed, so results must be saved before stopping.
- Each run creates another instance. Reuse an instance id with a fixed `SMOKE_ROOT`.

### Compared with Gradle `runClient`

| | Launcher instance | Gradle `runClient` |
|---|---|---|
| Client jar | The release jar, through `fabric.addMods` | Development classes |
| JVM arguments | As in section 1 | Loom's; the build script sets no heap or GC |
| Mods | `mods/` folder | `-PcompatMods.<version>=<folder>` |

Use the launcher path for numbers meant to reflect what players get, and Gradle for quick comparisons.

## 6. Release pipeline

- `npm run dist` = `build:client`, `build`, then `electron-builder --win --publish never` (`launcher/package.json:8-18`).
- `build:client` (`launcher/scripts/build-client.mjs`):
  1. empties `client/build/libs/launcher` (`:17`)
  2. runs Gradle `build buildAndCollect` for the modern versions, then for `legacy` (`:26-27`)
  3. runs `client/tools/check-generated.mjs` (`:36`)
  4. starts 1.21.11 and 26.2 with `runClientGameTest` (`:50-57`). `SNOWBALL_SKIP_GAMETEST=1` skips this. 1.8.9 is never started here.
- Windows targets: NSIS setup, portable exe and zip, x64. macOS: dmg and zip, arm64 and x64. A Store package comes from `dist:store`.

### `resources/client`

`extraResources` copies every jar from `client/build/libs/launcher` (`launcher/package.json:31-39`). The local 2.1.0 build holds:

- `snowball-client-2.1.0+26.2.jar` (accepts `~26.2`)
- `snowball-client-2.1.0+1.21.11.jar`
- `snowball-client-2.1.0+1.8.9.jar`

Builds are found from their own `fabric.mod.json`, so a new version needs only a new jar (`L/snowball/SnowballCore.ts:49-76`). Each is copied to a store folder and SHA-1 checked before every launch (`:204-226`). The client loads on Fabric only, not Quilt (`:81`).

The launcher offers every Mojang release; versions without a Snowball jar run without the client.

### Workflows

- `build.yml`: tags and manual, Windows. Tests, `dist` with the game test skipped, Store package, optional SignPath signing, checksums. It uploads a workflow artifact and does not publish a release.
- `macos.yml`: smoke launches on Apple Silicon and Intel, then the Mac app.
- Publishing is done by hand: the 2.0.0 notes describe a local `npm run dist` published to `met4a/snowball-website` with `latest.yml` (`docs/ui-revamp/PROGRESS.md:11-12`). Installed launchers update from there. Builds are not code-signed yet.

## 7. Launcher tests

```bash
cd launcher
npm test
```

Vitest, 24 suites in `launcher/test/`. Type checks are separate (`npm run typecheck`). Not run for this note.

| Area | Suites |
|---|---|
| Launch and processes | `launch`, `launchphase`, `gameoutput`, `progress`, `javacache` |
| Instances, paths, Java, profiles | `core` |
| Loaders and mods | `loaders`, `mods`, `modrinth`, `modcheck` |
| Client jar handling | `snowball` |
| Accounts and skins | `session`, `skins`, `skinsipc`, `figure` |
| Import, settings, updates | `import`, `settings`, `updates`, `autoupdater`, `releasenotes` |
| Social and design | `chatclient`, `discord`, `permissions`, `design` |

Gaps that matter for the overhaul:

- Profiles have two tests in `core.test.ts:324-341` and one removal check in `snowball.test.ts:189`. None covers choosing a release over a beta.
- No test mentions `default-user-jvm`. `launch.test.ts:36-46` checks that a player's own `-XX:+UseZGC` is passed through after the launcher's arguments.
- Real launches are covered only by the smoke script.
