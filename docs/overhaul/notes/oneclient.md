# OneClient stack: research notes

Status: complete (sections 1 to 4 plus a hash appendix), read on 2026-12-20. Source reading only: nothing was built, run or measured.

Sources are GPL-3.0 (Polyfrost branding reserved). Snowball is MIT. Everything below is a
description in our own words. No upstream code is reproduced and none may be copied.

Citation form: `repo/path@commit:lines`.

| Repo | Cited commit | Head when read |
|---|---|---|
| OneLauncher | `acbdd2de` | `acbdd2de` (same; version 2.16.0, 2026-12-17) |
| polyplus | `0af9858c` | `7d02e3a6` |
| DataStorageV2 | `a69b013f` | `f35b47a0` |

## 1. OneLauncher launch policy

All JVM flag decisions sit in one function, called from the launch path.
OneLauncher/packages/oneclient_mc/src/arguments.rs@acbdd2de:18-155,
OneLauncher/packages/oneclient_core/src/game/launch.rs@acbdd2de:600-612

### 1.1 JVM flags

| Flag | When | Lines in arguments.rs |
|---|---|---|
| `-Xms` = min(max heap, 512 MB) | always | 102, 113 |
| `-Xmx` = chosen heap | always, placed before the user's own arguments so a user `-Xmx` wins | 85-86 |
| `-XX:+UseG1GC` | Java 8+, no collector chosen by the user, ZGC rule not met | 123, 144 |
| `-XX:+ParallelRefProcEnabled` | with G1 | 145 |
| `-XX:MaxGCPauseMillis=50` | with G1 | 146 |
| `-XX:+ExplicitGCInvokesConcurrent` | with G1, so `System.gc()` is not a full stop-the-world collection | 147 |
| `-XX:+UseZGC` | see rule below | 130-131 |
| `-XX:+ZGenerational` | with ZGC on Java 21 and 22 only; later versions are generational already | 132-134 |
| `-XX:SoftMaxHeapSize` = half of the max heap | with ZGC, unless the user set a heap limit | 135-142 |
| `-XX:+UseCompactObjectHeaders` | Java 24+, 64-bit, with any collector, including a user-chosen one | 93, 125, 150-152 |
| `-XX:+UnlockExperimentalVMOptions` | Java 24 only, needed there for compact headers | 126-128 |
| `--add-modules=jdk.incubator.vector` | Java 21+ | 81-83 |
| `-XX:ErrorFile=<crash-reports>/hs_err_pid%p.log` | always | launch.rs:632-638 |

ZGC is chosen only when **all** of these hold (arguments.rs:91-122):

- the user's arguments name no collector
- Java 21 or newer, 64-bit
- 12 or more logical CPUs (logical count, not physical cores:
  OneLauncher/packages/oneclient_common/src/cpu.rs@acbdd2de:1-8)
- max heap of 8192 MB or more
- system RAM of at least three times the heap (8 GB heap needs 24 GB of RAM or more)

Since the default heap tops out at 4 GB, a default install always gets G1. ZGC is reachable only
after the user raises memory to 8 GB or more.

Design points worth noting:

- No hand sizing of G1. There is no region size, no new-generation percentage, no
  `AlwaysPreTouch`, no Aikar-style set. A test pins this on purpose (arguments.rs:855-874).
- A user flag naming any collector, even to turn it off, removes every collector flag of theirs but
  keeps `-Xms` and compact headers (arguments.rs:115, 157-170).
- User flags this Java cannot parse are dropped with a warning, not passed on: compact headers below
  24, `ZGenerational` outside 21 to 25 (arguments.rs:63-70, 172-192).
- Their changelog dates the policy: 50 ms pause and concurrent explicit GC in 2.13.1, the 12 core
  rule in 2.14.0 to match Poly+. OneLauncher/CHANGELOG.md@acbdd2de:158-164

### 1.2 Heap sizing

Default max heap by total RAM. OneLauncher/packages/oneclient_common/src/memory.rs@acbdd2de:5-34

| Reported RAM | Default `-Xmx` |
|---|---|
| unknown (0) | 2048 MB |
| under 5 GB | 1536 MB |
| 5 to under 7 GB | 2048 MB |
| 7 to under 11 GB | 3072 MB |
| 11 GB and up | 4096 MB |

The bands sit below the nominal sizes because firmware and integrated GPUs reserve some RAM. The
settings UI offers fixed presets from 2 to 64 GB, cut off at half of the machine's RAM.
OneLauncher/packages/oneclient_app/src/utils.rs@acbdd2de:217-243

### 1.3 Java vendor and version

- Provider order is Microsoft, Zulu, Temurin, Corretto, Liberica, GraalVM, Mojang; the first one is
  the default vendor. Old macOS puts Mojang first.
  OneLauncher/packages/oneclient_java/src/vendors/mod.rs@acbdd2de:29-52
- Major version comes from Mojang's version manifest, unless a selected bundle overrides it.
  OneLauncher/packages/oneclient_core/src/clusters/prepare.rs@acbdd2de:174-181,
  OneLauncher/packages/oneclient_core/src/clusters/java_override.rs@acbdd2de:15-92
- Java 25 has a patch floor of 25.0.5. Older builds have G1 bugs that corrupt the heap and crash the
  game. OneLauncher/packages/oneclient_java/src/service.rs@acbdd2de:33, 868-878;
  OneLauncher/CHANGELOG.md@acbdd2de:136
- Ranking of installed runtimes: above the floor, then native architecture, then default vendor, then
  JDK over JRE, then newest. A fixed build from another vendor beats an old Microsoft one
  (service.rs:857-866).
- The floor is a preference. If no fixed build can be fetched the old one is kept with a warning
  (service.rs:263-279).
- A runtime the user pinned is only swapped for a fixed build from the same vendor
  (service.rs:291-370, 823-829).

### 1.4 GPU selection

- **Windows:** registry only. It writes a string value under
  `HKCU\Software\Microsoft\DirectX\UserGpuPreferences`, named after the full path of the Java
  executable, with data `GpuPreference=2;` for dedicated or `1;` for integrated. It covers both
  `java.exe` and `javaw.exe`, skips the write when the value is already right, calls `reg.exe` by
  absolute path, and has a matching removal for uninstalled runtimes.
  OneLauncher/packages/oneclient_java/src/platform.rs@acbdd2de:218-341
- Windows defaults to **dedicated** when the user has not chosen; other systems default to leaving it
  alone. OneLauncher/packages/oneclient_core/src/game/gpu/mod.rs@acbdd2de:10-20, launch.rs:663-665
- **Linux:** environment variables for a card the user picked by PCI address. NVIDIA gets the PRIME
  offload and GLX vendor variables; others get `DRI_PRIME`. The Vulkan loader is narrowed to the
  matching driver. OneLauncher/packages/oneclient_core/src/game/gpu/linux.rs@acbdd2de:48-65
- **Old Intel GPUs on Windows:** for nine first and second generation device IDs it launches a copy of
  the Java executable whose manifest no longer declares Windows 10 support, so the old OpenGL driver
  still works. platform.rs:349-478

### 1.5 GameMode and process priority

- GameMode is on by default on Linux, but only used when `gamemoderun` is on the PATH and is not
  already in the user's wrapper command. MangoHud is a separate toggle, off by default.
  launch.rs:1241-1300
- No process priority change on any platform. The only Windows creation flags on the game are detached
  process and new process group, so it outlives the launcher (launch.rs:860-868). A search of the
  packages for priority classes, `setpriority` and `renice` found nothing. The Performance bundle
  ships a mod for this on Windows instead (see 3.2).

### 1.6 How mods are downloaded

- Bundle metadata and archives come from `data-v2.polyfrost.org`, which serves DataStorageV2.
  OneLauncher/packages/oneclient_common/src/constants.rs@acbdd2de:16
- Each bundle entry is either *managed* (provider, project ID, version ID, SHA-1) or *external* (URL
  plus SHA-1). OneLauncher/packages/oneclient_content/src/bundles/types.rs@acbdd2de:121-134
- Managed entries are resolved through the Modrinth or CurseForge API and downloaded from there. If
  the stored version ID is not a Modrinth-style ID, the file is looked up by SHA-1.
  OneLauncher/packages/oneclient_content/src/bundles/install.rs@acbdd2de:403-434
- Every mod and bundle archive is checked against **SHA-1** only, because both providers index by it.
  OneLauncher/packages/oneclient_content/src/packages/store/download.rs@acbdd2de:101-131, 262-272;
  OneLauncher/packages/oneclient_content/src/bundles/manager.rs@acbdd2de:504-530
- The hash is computed while streaming to a temporary sibling file, which is renamed into place only
  on a match. Three attempts, retried only for transport errors, short bodies and hash mismatches.
  OneLauncher/packages/oneclient_net/src/download.rs@acbdd2de:21, 80-130, 255-311
- Files live in one shared cache and are symlinked into the instance, with a copy as the fallback
  (typical on Windows without developer mode).
  OneLauncher/packages/oneclient_content/src/packages/store/link.rs@acbdd2de:90-118

### 1.7 Graphics backend

The launcher exposes the game's own OpenGL or Vulkan preference from `options.txt`, for 26.2 and
later. It only rewrites a line the game has already saved, and refuses while the game is running.
OneLauncher/packages/oneclient_core/src/game/game_options.rs@acbdd2de:1-48,
OneLauncher/packages/oneclient_common/src/domain.rs@acbdd2de:194-210

## 2. Poly+ (polyplus)

All paths in this section are in `polyplus@0af9858c` unless stated. Short forms:

- `K/` = `src/main/kotlin/org/polyfrost/polyplus/client/`
- `J/` = `src/main/java/org/polyfrost/polyplus/mixin/`

### 2.1 Supported versions

- Fabric on 1.21.1, 1.21.11, 26.1 (covers 26.1 to 26.1.2), 26.2, 26.3 and 26.4, plus 1.8.9 through Ornithe. One source tree with Stonecutter version comments (`settings.gradle.kts`, `stonecutter.properties.toml`).
- Mod version 2.7.6 at the cited commit, 2.7.7 at head.
- Its 26.2 build compiles against Sodium 0.9.1, Iris 1.11.4 and Distant Horizons 3.3.3.
- It is a Compose UI mod on top of OneConfig, so every menu is drawn by a separate UI toolkit, not vanilla widgets.

### 2.2 First-run defaults

Source: `K/features/DefaultSettings.kt`. A list of named tasks (lines 112-267) is checked every 20 ticks. Each task runs once and its ID is saved.

| Setting | Value | Only when |
|---|---|---|
| VSync | off | always (386-399) |
| Max framerate | unlimited | always (386-399) |
| Entity shadows | off | always (386-399) |
| Reduce FPS when | minimised only | MC 1.21.4+, and the option is still on "AFK" (468-476) |
| Texture filtering | none | MC 1.21.11+, and the option is still on RGSS (478-486) |
| GUI scale | round(min(width/640, height/360)), at least 1 | onboarding not finished, scale still "auto", no GUI-scale mod present (145-153, 415-427) |
| Keys of some bundled mods (Iris, Presence Footsteps, Zoomify's second zoom and others) | unbound | the mod is present (44-61) |

- The first three rows overwrite whatever the user had. The next three only change a value that still has the setting named in the last column.
- "Unlimited" is not a fixed 260. The code probes the option for the highest value it accepts, between 260 and 10000 (`K/utils/ClientPlatform.kt:54-86`), so a mod that raises the limit is respected. A second task lifts an existing 260 to that value (DefaultSettings 401-413).
- VSync is also forced off very early, right after options load and before the window exists, so the first frames do not run with VSync (`J/client/MixinMinecraft.java:23-27`, DefaultSettings 300-307).
- It also sets defaults in other mods' config files (178-267, 536-606): Better Screens, Confirm Disconnect, Controlify, Bobby's multi-world option, Mod Menu's count, Custom Block Highlight, ItemPhysic Lite, LootBeams. None of these is a Sodium option.

**Recording:** a comma-separated list of finished task IDs in the Poly+ config file (`K/PolyPlusConfig.kt:43-47`, DefaultSettings 291-359). An older single yes/no flag is migrated (316-329). A failed task produces one notification (367-384).

**Undo:** there is no undo button, and the old values are not saved. A user can change the normal Minecraft options back, and the change sticks because no task runs twice.

### 2.3 Menu FPS cap

- Three modes (`K/PolyPlusMainMenuConfig.kt:21-24, 120-138, 240-256`): Vanilla (60), **Smart (the default: refresh rate + 60)**, and Custom (15 to 260, step 5, default 260).
- Refresh rate comes from the window's active video mode on 26.3+, and from the window's refresh-rate getter on older versions (`K/utils/ClientPlatform.kt:88-93`). If it is unknown, 60 is assumed, so Smart gives 120.
- Hook: changes the return value of the frame-limit tracker on 1.21.4+, and of the matching Minecraft method on 1.21.1 and 1.8.9 (`J/client/MixinFramerateLimitTracker.java:20-39`).
- It applies only while a Poly+ menu (lobby or v1 menu) is the open screen (`K/gui/MainMenuReplacement.kt:40-41`). Other title-level screens keep the vanilla limit.
- It **replaces** the user's limit instead of taking the lower of the two. A user with a 60 FPS limit on a 144 Hz screen gets 204 in the menu.
- A minimised window outside a world is limited to 10 FPS (`ClientPlatform.kt:58, 114-115`; `J/client/MixinMinecraft.java:60-71`).
- The cap is lifted for about 6 seconds (1 s warm-up, 5 s sample) while the menu FPS is measured to pick motion-blur defaults (`K/features/AdaptiveBlurDefaults.kt:20-113`).

### 2.4 Title screen replacement

**Choices:** Lobby (default), OneClient v1, Vanilla (`K/PolyPlusMainMenuConfig.kt:40-46`).

**Hooks, on every supported version:**

1. a wrapper around the title screen's init method (`J/client/MixinTitleScreen.java:10-20`, 1.8.9 at 38-61)
2. a wrapper around the set-screen call. It sits on `Gui` from 26.2, on `Minecraft` before that, and on `openScreen` in 1.8.9 (`J/client/MixinGui.java:40-91`)

- The vanilla world-select and multiplayer screens are redirected to lobby pages (`K/gui/MainMenuReplacement.kt:111-154`).
- If the lobby cannot start, the vanilla title screen is used until the next launch (85-97). This is a useful safety pattern.
- With Vanilla chosen, a 20 px button in the top-right corner switches back (`K/gui/VanillaMenuButton.kt:20-63`).

**Lobby contents** (`K/gui/PolyPlusLobbyScreen.kt`, `K/gui/lobbyshell/LobbyShell.kt:60-527`, `K/gui/lobbyshell/LobbyChrome.kt:330-456`):

- Backdrop: a real Minecraft level built from a saved scene, with the player and friends as avatars.
- Top bar: page tabs, service status (only when something is down), Discord, notifications, Mod Menu, mods, Minecraft settings, a "more" menu, profile, fullscreen, quit (`LobbyChrome.kt:503-576`).
- Home: one large play button with a chosen target (server, world, realm or replay), chat dock, widgets, player bar.
- Other pages: Wardrobe, Multiplayer, Singleplayer, Replays, Marketplace, Social, Events, Stats, News, Settings (`LobbyShell.kt`, page enum).
- Quit asks for confirmation by default, with options for "no question" and "click twice" (`LobbyChrome.kt:689-725`).
- Config switches hide quick play, account manager, social, wardrobe, realms, host world, mod buttons and the footer (`PolyPlusMainMenuConfig.kt:48-118`).

**How vanilla title-screen features are kept:**

| Vanilla feature | In Poly+ |
|---|---|
| Realms button | Opens the vanilla Realms screen. Shown only if the account allows Realms and the user is signed in (`PolyPlusMainMenuConfig.kt:232-238`, `K/gui/lobbyshell/LobbyRealms.kt:142-147`) |
| Realms notifications | Its own fetch of realms plus the pending invite count, cached 60 s, with a back-off of 30 s when busy and 10 s after a failure (`LobbyRealms.kt:111-268`). Invites show as a number on the Realms button (`LobbyMultiplayerPage.kt:489-490`). News and free-trial state appear only inside its Realms screen (`K/gui/screens/realms/RealmsBody.kt:186-234`), not on the main menu |
| Multiplayer-disabled reason (ban or parental setting) | **Not found.** The only uses of the "multiplayer allowed" check are on the disconnect screen (`K/gui/screens/connection/DisconnectedShellScreen.kt:103-115`). The menu shows no disabled state and no reason |
| Demo mode | **Not found** for the menu. The demo check is used only in settings and world options |
| Language and accessibility buttons | No title-screen buttons. They are reached through settings (`K/gui/screens/settings/SettingsPlatform.kt:238-239`) and through a first-launch card that replaces vanilla's accessibility prompt, with narrator, sound, accessibility, language and reduced motion (`K/gui/lobbyshell/StartupAccessibility.kt:53-106`) |
| Credits | The copyright line opens the vanilla credits screen (`K/gui/MenuWidgets.kt:270-292`, `LobbyChrome.kt:485-500`) |
| Mod Menu | Button with Mod Menu's own icon. Its screen class is opened by name, so there is no hard dependency (`K/gui/ModIntegrationButtons.kt:33-100`, `LobbyChrome.kt:635-650`) |
| Other mods' title buttons | A fixed list of known mods goes into the "more" menu (`LobbyChrome.kt:809-826`). Buttons that unknown mods add to the vanilla title screen are not shown |

"Not found" means a text search of `src` at this commit found no use. It was not tested in game.

### 2.5 Player preview

Files: `K/gui/preview/PlayerPreview.kt`, `PlayerPreviewOffscreen.kt`, `PlayerPreviewRenderer.kt`.

- **Two modes.** Live draws the player to an off-screen texture every frame, up to 1024 px. Bitmap draws at up to 512 px on 1.21.8+ and reads it back without blocking, for small or static uses.
- **Renderer:** vanilla's own entity render dispatcher with a player render state. It gets its own colour and depth target, an orthographic camera, full-bright light and the UI entity lighting (`PlayerPreviewRenderer.kt:429-698`).
- **No world needed:** in a world it uses a stand-in remote player. On the menu it fills in the render state by hand, with no level (602-698, 765-774).
- **Drag:** 0.5 degrees per pixel on both axes. Pitch is clamped to plus or minus 45 degrees. Controller panning is scaled by 0.25 (`PlayerPreview.kt:331-342`).
- **Pitch has no visible effect.** The dragged pitch is passed down, but the renderer never uses it to turn the model (only in signatures and pass-through calls, such as lines 279, 291, 446-453 and 1284). Only a separate fixed camera tilt changes the view.
- **Zoom:** none in this component. Model scale is a fixed parameter (default 0.5). The wardrobe scene fits its camera distance automatically, between 4.6 and 11 blocks (`K/lobby/LobbyWardrobe.kt`).
- **Auto-spin:** 37.5 degrees per second live (`PlayerPreviewOffscreen.kt:60-61, 123-126`), or 0.6 degrees per 16 ms step for the bitmap mode. It pauses while dragging.
- **Cost control:** no drawing after 250 ms without a request, and the texture is freed after 1 s (`PlayerPreviewOffscreen.kt:63-115`).

**Skin loading without blocking** (`K/cosmetics/LocalAccountSkin.kt:25-153`):

- If the game profile already carries skin textures, they are used directly.
- Otherwise the profile is fetched on a background thread, with retries after 5 s, 30 s, 2 min and 10 min. The caller gets a bare profile meanwhile.
- The skin lookup returns the default skin until the real one is ready. The last fallback is the default player skin (`PlayerPreviewRenderer.kt:735-737`).

### 2.6 Account switcher (high level)

- A panel with the account list, "add Microsoft account", "add offline account" and Discord linking, with a live player preview beside it (`K/gui/AccountSwitcher.kt:205-291`).
- It reads and writes the launcher's own account file, found by walking up to five folders above the game directory and then checking the launcher's known data folders (`K/launcher/LauncherAccountStore.kt:80-129`). Writes go to a temporary file first, then replace the original (49-64).
- **This means the game process reads refresh tokens** from the launcher's file. Snowball should decide on purpose whether it wants that.
- Switching happens without a restart. It replaces the session user, profile, user API service, chat signing keys, social and report services, and, outside a world, telemetry and the friends service (`K/launcher/AccountSwitch.kt:66-132`).
- Network work runs off the main thread, and only the final swap runs on it. Sign-in opens the system browser and waits for the result (`K/gui/AccountActions.kt:107-137`).

### 2.7 Pause screen (high level)

- Five styles: Full (default), Spotlight, Compact, Classic, Vanilla (`K/PolyPlusPauseConfig.kt:35-42`). A separate style can be set for when the game pauses because the window lost focus (44-51).
- The swap happens in the same set-screen wrapper as the title screen. It skips the F3+Esc pause without a menu and replay playback (`K/gui/pausescreen/OneClientPauseScreen.kt:369-386`).
- **It keeps the vanilla pause screen alive behind it** and mirrors its buttons. Each vanilla or mod button becomes a row that calls the original, keeping label, tooltip and disabled state. Unknown ones go to a "more" group (`K/gui/pausescreen/PauseCapture.kt:43-200`). Buttons that other mods add therefore keep working. This is the best compatibility idea in the repo.
- Widgets: recording, scene capture, and performance (FPS, frame time, TPS, MSPT, CPU). The performance widget needs the spark mod (`K/gui/pausescreen/PausePerformance.kt:101-155`).

### 2.8 JvmAdvisor

Source: `K/features/JvmAdvisor.kt:26-395`. It gives advice only and never changes JVM flags.

- Samples five minutes of focused, in-world frames after a 120-frame warm-up. A spike is a frame that takes more than twice the average. It counts how many spikes line up with garbage collection.
- Rules, in order:
  1. Computer short of memory: advise a smaller heap if heap plus other JVM memory is above RAM minus 2 GB, otherwise advise closing programs.
  2. Fewer than half of the spikes line up with garbage collection: say nothing.
  3. Data that survives collection is above 70% of the heap: advise 2 GB more, or closing programs if under 4 GB is free.
  4. Surviving data is under 35% of the heap and the heap is over half of RAM: advise 1 GB less, but never below three times the surviving data or 2 GB.
  5. ZGC with fewer than 12 cores or under 8 GB heap: advise G1.
- Memory pressure is read from Windows memory load (90% and 95%, or swap 60% and 85% once load is above 70%), Linux pressure statistics, or macOS system values.
- Shown at most once every two days, with a how-to guide and a switch to turn it off (`K/PolyPlusConfig.kt:88-99`).

### 2.9 Changes from 0af9858c to 7d02e3a6

Four commits: a boots and leg-strip fix (#680), 3D player heads in menus (#736), release 2.7.7, and a wardrobe camera that stays still while the model turns (#768). None of the 24 changed files is DefaultSettings, the menu cap, JvmAdvisor, MainMenuReplacement or the preview package, so the facts above still hold at head.

## 3. DataStorageV2: the OneClient bundles

Base folder: `data/oneclient/bundles/.mrpacks/<version>-fabric/<bundle>/` in `DataStorageV2@a69b013f` (2026-12-19). Head is `f35b47a0` (2026-12-20).

### 3.1 How a bundle is stored

- Each bundle is a packwiz pack: one small file per mod in `mods/`, plus `pack.toml` and `index.toml`. A generator turns each one into an `.mrpack` that the launcher downloads.
- Each mod file has the project ID, version ID, file name, download URL, a **SHA-512** hash (the launcher itself checks SHA-1, see 1.6), side, on/off default, a "hidden" flag and a type (normal or advanced). "Advanced" mods sit in a collapsed group in the launcher's mod list (OneLauncher/packages/oneclient_app/src/view/app/cluster/package_manager/mod.rs@acbdd2de:230-231, 817-825).
- The 26.2 entries come from Modrinth, except one (AutoText, QoL), which comes from a GitHub release with a SHA-256 hash. No bundle entry of any version has a CurseForge ID; `data/oneclient/bundles/.curseforge.json` only maps versions for publishing the pack there.
- All seven versions pin **Fabric Loader 0.20.1** and override Java to **25** (each `Performance/pack.toml`). So even 1.21.11 runs on Java 25, which is why the launcher's compact-header flag applies to it.
- Bundles per version: Performance, QoL, Utility and HUD. 26.2 and 26.3 also have SkyBlock.

Column notes for the tables below:

- **Side** is the value in the bundle file. "Server" here means it only does work in the integrated (singleplayer or hosted) server.
- **Kind** is my own grouping: A = client frame time, OS = one operating system only, M = memory, loading or disk, N = network, S = mostly or only the integrated server, F = fix, look or feature with no performance gain of its own.
- **What it is for** and **Licence** come from each project's public Modrinth page (read 2026-12-20). The purpose follows the author's description; remarks such as "integrated server only" or "little effect alone" are my reading of it. None of the gains was measured.
- The full SHA-512 values for both bundles are in the appendix.

### 3.2 Performance bundle, 26.2 Fabric

48 entries: 37 mods and the rest libraries. **Every entry is on by default.**

| Mod (slug) | File | Project ID | Version ID | Side | Default | Kind | What it is for | Licence |
|---|---|---|---|---|---|---|---|---|
| asynclogger | `asynclogger-2.2.3+26.1.2-fabric.jar` | `zvNzKfGF` | `3Klv7aWV` | client | on | A | Writes logs from another thread | LGPL-3.0 |
| cull-fewer-leaves | `cull-fewer-leaves-1.1.3+26.1-fabric.jar` | `alhWWxax` | `i9qer0In` | client | on | A | Hides inner leaf faces while keeping the look | LGPL-3.0 |
| entityculling | `entityculling-fabric-1.12.3-mc26.2.jar` | `NNAgCjsB` | `Ninn8CgH` | client | on | A | Skips drawing entities and block entities that are hidden | tr7zw Protective |
| faster-shadow-mapper | `fastershadowmapper+26.2-1.0.2.jar` | `OsnvQwPM` | `PQ6EJxIc` | client | on | A | Faster shader shadows. Only helps with Iris shaders on | MIT |
| gnetum | `Gnetum-4.7.0+26.2-fabric.jar` | `7MoE34WK` | `TfKYm6vt` | client | on | A | Spreads HUD updates over several frames | LGPL-3.0 |
| immediatelyfast | `ImmediatelyFast-Fabric-1.16.6+26.2.jar` | `5ZwdcRci` | `PzdmDwx6` | client | on | A | Faster immediate-mode drawing (HUD, text, items, entities) | LGPL-3.0+ |
| ixeris | `Ixeris-4.7.1+26.2-fabric.jar` | `p8RJPJIC` | `FjHHi7Ya` | client | on | A | Moves input polling to another thread. Fewer stalls with fast mice | LGPL-3.0 |
| obe | `obe+26.2-1.3.1.jar` | `AtOSAunf` | `CrrBxhAs` | client | on | A | Optimized Block Entities: faster chests, signs and similar | LGPL-3.0+ |
| particle-core | `particle_core-0.3.3+fix1+26.2.jar` | `RSeLon5O` | `NPLw1nMG` | client | on | A | Particle culling and spawn limits | MIT |
| polydium | `polydium-1.4.46+26.2.jar` | `hbSfT032` | `RjL3uWSM` | client | on | A | Polyfrost's own client optimisation mod, with an optional Vulkan backend | Polyform Shield |
| sodium | `sodium-fabric-0.9.2+mc26.2.jar` | `AANobbMI` | `xJZxADzI` | client | on | A | Replaces the world renderer. Main FPS gain | Polyform Shield |
| tekst | `tekst-2.4.0+26.2.jar` | `FpA7WWnj` | `uD9vBrd5` | client | on | A | Faster text drawing | GPL-3.0 |
| gla | `gla-1.2.0.jar` | `I8Eiesvj` | `3y0lo8dU` | client | on | OS | macOS: adds missing OpenGL features | All rights reserved |
| macos-input-fixes | `macos-input-fixes-1.17.jar` | `x9BrsVME` | `wW5NeSuJ` | client | on | OS | macOS: input bug fixes | BSD-3-Clause |
| slipstream | `slipstream-26.3-fabric-0.2.0.jar` | `XDGYMuZ6` | `lO79NMOH` | client | on | OS | macOS: faster frame presentation | MIT |
| windows-priority-boost | `WindowsPriorityBoost-1.0.0.jar` | `7ZoK90Xo` | `ZKOItDNB` | client | on | OS | Windows: registers the game with the system as a game, for scheduling priority | MIT |
| ferrite-core | `ferritecore-9.0.0-fabric.jar` | `uXXizFIs` | `d5ddUdiB` | both | on | M | Lower memory use | MIT |
| language-reload | `language-reload-1.7.8+26.2.jar` | `uLbm7CG6` | `doGx6rSt` | client | on | M | Faster language changes and resource loads | MIT |
| log-cleaner | `logcleaner-1.0.0.jar` | `hwRo6mwQ` | `wrFyE1h4` | both | on | M | Deletes old log files. Disk space only | GPL-3.0 |
| modernfix-mvus | `modernfix-5.27.21-build.1.jar` | `TjSm1wrD` | `L57PZeYe` | both | on | M | Faster start-up, lower memory use, bug fixes (fork of ModernFix) | LGPL-3.0 |
| quick-pack | `quick-pack-fabric-1.5.2+26.2.jar` | `pSISfJ4O` | `fBl1pT4R` | both | on | M | Faster loading of zipped resource and data packs | MIT |
| fastserverpings | `FastServerPings-1.1.5+26.4.jar` | `5eVpQJSP` | `ULVx1pVA` | client | on | N | Faster server list pings | MIT |
| c2me-fabric | `c2me-fabric-mc26.2-0.4.2-alpha.0.73.jar` | `VSNURh3q` | `LUiKaxGQ` | both | on | S | Parallel chunk generation and loading. Integrated server | LGPL-3.0 |
| lithium | `lithium-fabric-0.25.3+mc26.2.jar` | `gvQqBUqZ` | `f7vZ0VWU` | both | on | S | Faster game logic. Mostly the integrated server, some client ticking | LGPL-3.0 |
| scalablelux | `ScalableLux-0.2.1+fabric.2b08348-all.jar` | `Ps1zyz6x` | `FuGn0NlI` | both | on | S | Faster light updates, on both sides | LGPL-3.0 |
| servercore | `servercore-fabric-1.5.19+26.2.jar` | `4WWQxlQP` | `edrtnY9v` | server | on | S | Server tick tweaks. Integrated server only | MIT |
| structure-layout-optimizer | `structure_layout_optimizer-1.1.4+26.1-fabric.jar` | `ayPU0OHc` | `JwbecFqq` | server | on | S | Faster structure generation. Integrated server only | MIT |
| vmp-fabric | `vmp-fabric-mc26.2-0.2.0+beta.7.237-all.jar` | `wnEe9KBa` | `HvWbv5xG` | both | on | S | Aimed at servers with many players. Little effect alone | MIT |
| zfastnoise | `zfastnoise-1.1.1+26.2.jar` | `OnlVIpq5` | `WWl1RXk0` | both | on | S | Faster terrain noise. Integrated server only | MPL-2.0 |
| zfastsurface | `zfastsurface-1.0.0+26.2.jar` | `FRSaEVFk` | `j79zOW02` | server | on | S | Faster surface building. Integrated server only | MPL-2.0 |
| zmaterial-rule-compiler | `zmatcomp-1.1.2+26.2.jar` | `vnpqfrJN` | `ePMO1aVX` | server | on | S | Faster surface material rules. Integrated server only | MPL-2.0 |
| debugify | `debugify-26.2.0.1.jar` | `QwxR6Gcd` | `p9lCmVmH` | both | on | F | Vanilla bug fixes | LGPL-3.0 |
| iris | `iris-fabric-1.11.4+mc26.2.jar` | `YL57xq9U` | `gxZWWnKH` | client | on | F | Shader loader. No gain by itself | LGPL-3.0 |
| polyplus | `polyplus-2.7.6+26.2.jar` | `Iw9mZi4a` | `T54yKBaT` | client | on | F | Menus, social, first-run defaults | GPL-3.0 |
| sciophobia | `sciophobia-2.0.2+26.3-fabric.jar` | `UlfKEvQE` | `NPhooHoA` | client | on | F | Text shadow options. Shadows off means less text to draw | LGPL-3.0 |
| sodium-extra | `sodium-extra-fabric-0.9.5+mc26.2.jar` | `PtjYWJkn` | `GJjGKm2A` | client | on | F | Extra options for Sodium, such as turning off animations or particles | LGPL-3.0 |
| sodium-shadowy-path-blocks | `sodium-shadowy-path-blocks-fabric-7.0.1.jar` | `EIa1eiMm` | `RuObFGbA` | client | on | F | Restores vanilla smooth lighting on path blocks. A look fix | LGPL-3.0 |

Libraries in the same bundle (all on, hidden from the user): cloth-config `cloth-config-26.2.171.jar` (`9s6osm5g`/`22sdCgYy`), collective `collective-26.2.0-8.67.jar` (`e0M1UDsY`/`RlwQ4RGd`), fabric-api `fabric-api-0.161.2+26.2.jar` (`P7dR8mSH`/`DObWGuFb`), fabric-language-kotlin `fabric-language-kotlin-1.14.4+kotlin.2.5.0.jar` (`Ha28R6CL`/`5gm6MHc3`), fzzy-config `fzzy_config-0.7.7+26.2.jar` (`hYykXjDp`/`tZ4vc79R`), modmenu `modmenu-20.0.5.jar` (`mOgUt4GM`/`tYTaNv6M`), oneconfig `OneConfig-26.2-fabric-1.12.1.jar` (`AibBIVmj`/`g8yErvzM`), polycompose `polycompose-26.2-fabric-3.2.1.jar` (`eHe8QhtD`/`tcGSwP0x`), resourceful-config `ResourcefulConfig-5.0.1.jar` (`M1953qlQ`/`WcCx1Mqe`), yacl `yet_another_config_lib_v3-3.9.12+26.2-fabric.jar` (`1eAoo2KR`/`xfGPVxlw`), zconfig `zconfig-1.0.0+26.x.jar` (`4qmvXRB9`/`tsgt79sG`).

Things to notice:

- Several files are built for another version and are assumed to work on 26.2: asynclogger (26.1.2), cull-fewer-leaves and structure-layout-optimizer (26.1), sciophobia and slipstream (26.3), fastserverpings (26.4).
- Nine of the mods help only or mostly the integrated server: c2me, lithium, scalablelux, servercore, structure-layout-optimizer, vmp, zfastnoise, zfastsurface, zmaterial-rule-compiler. On a multiplayer server they do little, except for the parts of lithium and scalablelux that also run on the client.
- `windows-priority-boost` is how OneClient raises priority on Windows. The launcher itself does not (see 1.5). Going by the project's repository name, it uses the Windows multimedia scheduler.
- **Licences matter for a launcher that ships a list.** Sodium and Polydium are under Polyform Shield, EntityCulling has its own protective licence, and GLA is all rights reserved. Polydium is also Polyfrost's own product. Snowball should download from Modrinth as it does now and not re-host these files.

### 3.3 Performance bundle, 1.21.11 Fabric

49 entries: 38 mods and the rest libraries. **Every entry is on by default.**

| Mod (slug) | File | Project ID | Version ID | Side | Default | Kind | What it is for | Licence |
|---|---|---|---|---|---|---|---|---|
| asynclogger | `asynclogger-2.2.3+1.21.11-fabric.jar` | `zvNzKfGF` | `P5wu4rZ2` | client | on | A | Writes logs from another thread | LGPL-3.0 |
| cull-fewer-leaves | `cull-fewer-leaves-1.1.2+1.21.11-fabric.jar` | `alhWWxax` | `wV9V8Iww` | client | on | A | Hides inner leaf faces while keeping the look | LGPL-3.0 |
| entityculling | `entityculling-fabric-1.12.3-mc1.21.11.jar` | `NNAgCjsB` | `TEVSrwME` | client | on | A | Skips drawing entities and block entities that are hidden | tr7zw Protective |
| faster-shadow-mapper | `fastershadowmapper+1.21.11-1.0.2.jar` | `OsnvQwPM` | `EwqmcYgR` | client | on | A | Faster shader shadows. Only helps with Iris shaders on | MIT |
| gnetum | `Gnetum-4.7.0+1.21.11-fabric.jar` | `7MoE34WK` | `I21KasUl` | client | on | A | Spreads HUD updates over several frames | LGPL-3.0 |
| immediatelyfast | `ImmediatelyFast-Fabric-1.14.4+1.21.11.jar` | `5ZwdcRci` | `H6kGSQ5g` | client | on | A | Faster immediate-mode drawing (HUD, text, items, entities) | LGPL-3.0+ |
| ixeris | `Ixeris-4.7.1+1.21.11-fabric.jar` | `p8RJPJIC` | `MP0R3Y33` | client | on | A | Moves input polling to another thread. Fewer stalls with fast mice | LGPL-3.0 |
| obe | `obe+1.21.11-1.3.1.jar` | `AtOSAunf` | `fUUi9aLZ` | client | on | A | Optimized Block Entities: faster chests, signs and similar | LGPL-3.0+ |
| optipainting-updated | `OptiPainting-1.1.0+1.21.10.jar` | `CrZpD5qF` | `ngL4DlnN` | client | on | A | Faster painting drawing | LGPL-3.0+ |
| particle-core | `particle_core-0.3.2+1.21.11.jar` | `RSeLon5O` | `kIlv5noY` | client | on | A | Particle culling and spawn limits | MIT |
| polydium | `polydium-1.4.46+1.21.11.jar` | `hbSfT032` | `CsF3Mbd4` | client | on | A | Polyfrost's own client optimisation mod, with an optional Vulkan backend | Polyform Shield |
| sodium | `sodium-fabric-0.8.15+mc1.21.11.jar` | `AANobbMI` | `YDluZZCl` | client | on | A | Replaces the world renderer. Main FPS gain | Polyform Shield |
| tekst | `tekst-2.4.0+1.21.11.jar` | `FpA7WWnj` | `9HcF2FqT` | client | on | A | Faster text drawing | GPL-3.0 |
| fix-keyboard-on-linux | `fix-keyboard-on-linux-1.0.2.jar` | `siXFh9dn` | `hoSPSRQf` | client | on | OS | Linux: keyboard bug fixes | MIT |
| gla | `gla-1.2.0.jar` | `I8Eiesvj` | `3y0lo8dU` | client | on | OS | macOS: adds missing OpenGL features | All rights reserved |
| macos-input-fixes | `macos-input-fixes-1.17.jar` | `x9BrsVME` | `wW5NeSuJ` | client | on | OS | macOS: input bug fixes | BSD-3-Clause |
| slipstream | `slipstream-1.21.11-fabric-0.2.0.jar` | `XDGYMuZ6` | `o9u5V6ii` | client | on | OS | macOS: faster frame presentation | MIT |
| windows-priority-boost | `WindowsPriorityBoost-1.0.0.jar` | `7ZoK90Xo` | `ZKOItDNB` | client | on | OS | Windows: registers the game with the system as a game, for scheduling priority | MIT |
| fastquit | `fastquit-3.1.3+mc1.21.11.jar` | `x1hIzbuY` | `ip2tVKLp` | client | on | M | Back to the title while the world saves in the background | MIT |
| ferrite-core | `ferritecore-8.2.0-fabric.jar` | `uXXizFIs` | `Ii0gP3D8` | both | on | M | Lower memory use | MIT |
| language-reload | `language-reload-1.7.7+1.21.11.jar` | `uLbm7CG6` | `rJRsdV10` | client | on | M | Faster language changes and resource loads | MIT |
| log-cleaner | `logcleaner-1.0.0.jar` | `hwRo6mwQ` | `wrFyE1h4` | both | on | M | Deletes old log files. Disk space only | GPL-3.0 |
| modernfix-mvus | `modernfix-5.26.3-build.2.jar` | `TjSm1wrD` | `QrRIY2rV` | both | on | M | Faster start-up, lower memory use, bug fixes (fork of ModernFix) | LGPL-3.0 |
| quick-pack | `quick-pack-fabric-1.5.2+1.21.11.jar` | `pSISfJ4O` | `rsWhQwLl` | both | on | M | Faster loading of zipped resource and data packs | MIT |
| fastserverpings | `FastServerPings-1.1.4+1.21.11.jar` | `5eVpQJSP` | `2BvcoPHo` | client | on | N | Faster server list pings | MIT |
| c2me-fabric | `c2me-fabric-mc1.21.11-0.4.0-alpha.0.28.jar` | `VSNURh3q` | `j1RWyU0M` | both | on | S | Parallel chunk generation and loading. Integrated server | LGPL-3.0 |
| lithium | `lithium-fabric-0.21.4+mc1.21.11.jar` | `gvQqBUqZ` | `Ow7wA0kG` | both | on | S | Faster game logic. Mostly the integrated server, some client ticking | LGPL-3.0 |
| scalablelux | `ScalableLux-0.1.6+fabric.c25518a-all.jar` | `Ps1zyz6x` | `PV9KcrYQ` | both | on | S | Faster light updates, on both sides | LGPL-3.0 |
| servercore | `servercore-fabric-1.5.15+1.21.11.jar` | `4WWQxlQP` | `zg8VIycZ` | server | on | S | Server tick tweaks. Integrated server only | MIT |
| structure-layout-optimizer | `structure_layout_optimizer-1.1.5+1.21.11-fabric.jar` | `ayPU0OHc` | `Q5j99dio` | server | on | S | Faster structure generation. Integrated server only | MIT |
| vmp-fabric | `vmp-fabric-mc1.21.11-0.2.0+beta.7.228-all.jar` | `wnEe9KBa` | `UewvbtTL` | both | on | S | Aimed at servers with many players. Little effect alone | MIT |
| zfastnoise | `zfastnoise-1.1.2+1.21.11.jar` | `OnlVIpq5` | `XNgzYjFl` | server | on | S | Faster terrain noise. Integrated server only | MPL-2.0 |
| debugify | `debugify-1.21.11+1.2.jar` | `QwxR6Gcd` | `eY6cliLn` | both | on | F | Vanilla bug fixes | LGPL-3.0 |
| iris | `iris-fabric-1.10.8+mc1.21.11.jar` | `YL57xq9U` | `ka9PDlsN` | client | on | F | Shader loader. No gain by itself | LGPL-3.0 |
| polyplus | `polyplus-2.7.6+1.21.11.jar` | `Iw9mZi4a` | `ATElxxyF` | client | on | F | Menus, social, first-run defaults | GPL-3.0 |
| sciophobia | `sciophobia-1.2.5+1.21.11-fabric.jar` | `UlfKEvQE` | `kYotWaB4` | client | on | F | Text shadow options. Shadows off means less text to draw | LGPL-3.0 |
| sodium-extra | `sodium-extra-fabric-0.9.6+mc1.21.11.jar` | `PtjYWJkn` | `FHJKuXxl` | client | on | F | Extra options for Sodium, such as turning off animations or particles | LGPL-3.0 |
| sodium-shadowy-path-blocks | `sodium-shadowy-path-blocks-fabric-6.0.1.jar` | `EIa1eiMm` | `1Zp2r6zw` | client | on | F | Restores vanilla smooth lighting on path blocks. A look fix | LGPL-3.0 |

Libraries in the same bundle (all on, hidden from the user): cloth-config `cloth-config-21.11.169-fabric.jar` (`9s6osm5g`/`H5PKdRcX`), collective `collective-1.21.11-8.32.jar` (`e0M1UDsY`/`e4SDY5SX`), fabric-api `fabric-api-0.141.7+1.21.11.jar` (`P7dR8mSH`/`aBAd8A8F`), fabric-language-kotlin `fabric-language-kotlin-1.14.4+kotlin.2.5.0.jar` (`Ha28R6CL`/`5gm6MHc3`), fzzy-config `fzzy_config-0.7.7+1.21.11.jar` (`hYykXjDp`/`5SSZmpdx`), modmenu `modmenu-17.0.1.jar` (`mOgUt4GM`/`cLkYaVuL`), oneconfig `OneConfig-1.21.11-fabric-1.12.1.jar` (`AibBIVmj`/`PMvxjaqv`), polycompose `polycompose-1.21.11-fabric-3.2.1.jar` (`eHe8QhtD`/`xRe0Q5TK`), resourceful-config `ResourcefulConfig-fabric-1.21.11-3.11.3.jar` (`M1953qlQ`/`8bR7M6K7`), yacl `yet_another_config_lib_v3-3.8.2+1.21.11-fabric.jar` (`1eAoo2KR`/`pHWDw3Vc`), zconfig `zconfig-1.0.0+1.21.x.jar` (`4qmvXRB9`/`yD19P1nG`).

Compared with 26.2: adds fastquit, fix-keyboard-on-linux and optipainting. Lacks zfastsurface and zmaterial-rule-compiler.

### 3.4 What exists for 26.4.1

- HUD, Performance, QoL and Utility bundles exist on main. There is no SkyBlock bundle. The `feat/26.4.1` branch only holds the earlier move from 26.4 to 26.4.1.
- The Performance bundle has 43 entries. Main ones: sodium `sodium-fabric-0.9.4+mc26.4.jar` (`Q5eO2uNw`), polydium `polydium-1.4.46+26.4.jar` (`feHv9X64`), lithium `lithium-fabric-0.27.1+mc26.4.jar` (`8yeb3Imo`), entityculling `entityculling-fabric-1.12.3-mc26.4.jar` (`kPeEL9g4`), immediatelyfast `ImmediatelyFast-Fabric-1.18.0+26.4.jar` (`VMPIPJjH`), ferrite-core `ferritecore-9.0.0-fabric.jar` (`d5ddUdiB`), modernfix-mvus `modernfix-5.27.21-build.3.jar` (`TUEDNfZl`), c2me-fabric `c2me-fabric-mc26.4.1-0.4.2-alpha.0.170.jar` (`1FcXloUB`), gnetum `Gnetum-4.7.0+26.4-fabric.jar` (`XGWkpMpg`), obe `obe+26.4-1.3.1.jar` (`EwMVzwGM`), iris `iris-fabric-1.12.5+mc26.4.1.jar` (`nBF8yX1c`, **off**), servercore `servercore-fabric-1.6.0+26.4.jar` (`2ZZwxbRN`), scalablelux `ScalableLux-fabric-mc26.4-0.3.0-alpha.0.10-all.jar` (`819FoL1q`).
- **Iris is present but off by default**, still so at head. The changelog says it was taken out for a crash and then added back once a working build existed (`data/oneclient/MODPACK_CHANGELOG.md:49, 70`).
- Missing compared with 26.2: language-reload, log-cleaner, zfastnoise, zfastsurface and zmaterial-rule-compiler (plus the zconfig library).
- Its loader override file lifts the Minecraft version check for 12 mods, among them debugify, sodium-extra and voicechat. Those builds were not declared for 26.4.1 by their authors.

### 3.5 Performance-related mods in the other bundles

| Mod | Bundle | Default | Note |
|---|---|---|---|
| rsls `rsls-1.3.1.jar` (`SKW62Pht`/`e0gAp54t`) | Utility, 26.2 | on | Sound engine speed and a higher sound limit |
| spark `spark-1.10.199-fabric.jar` (`l6YH9Als`/`9no1HuPN`) | Utility, 26.2 | on, hidden | Profiler. Feeds Poly+'s pause widget and AFK profile |
| bobby `bobby-5.2.15+mc26.2.jar` (`M08ruV16`/`KLiFVFju`) | Utility, 26.2 | **off** | Shows far chunks from a cache. Costs memory |

- 1.21.11 has spark 1.10.170 (`gonLOAU1`) and bobby 5.2.11.1 (`ZwOXWoVI`, off) in Utility.
- No bundle for any version contains Dynamic FPS, Nvidium, Krypton, BadOptimizations, Voxy or Distant Horizons. MoreCulling, Exordium and Noisium are on the "bad mods" list instead.
- The QoL bundle adds rendering work by default: 3D skin layers, wavey capes, dynamic lights, better grass, connected textures, entity texture and model features, motion blur, weather and particle mods. The bundles as a whole are not tuned only for FPS.

### 3.6 Config overrides

- The only config file any bundle ships is `config/fabric_loader_dependencies.json`. It is shared by the bundles of one version.
- It adds "these two break each other" rules and, in a few cases, removes a Minecraft or Java version check. Performance-related rules on 26.2: gnetum against exordium, ixeris against raw input buffer, quick-pack against caxton, vmp against voxy world gen v3, zfastnoise against noisium.
- **No Sodium, Iris, ModernFix, C2ME or `options.txt` settings are shipped.** The "default config" that OneClient speaks of is the Poly+ code described in 2.2.

### 3.7 Disable-warning texts (paraphrased)

`data/oneclient/bundles/disable-warnings.json` links three mods to a text that is shown when the user tries to turn one off.

| Mod | What the text claims | Support given |
|---|---|---|
| Sodium | Most of the FPS comes from Sodium, on both OpenGL and Vulkan. Vulkan does not replace it, and Polydium is made to run with it | none, no numbers |
| Polydium | Turning it off removes their FPS boost, including Vulkan support that works with Sodium and most mods on 1.21.11 and 26.1.2 | none, no numbers |
| Poly+ | You lose the branding, menu, hosting and social features, and also the default config. Behaviour may be unexpected | not a performance claim |

The "bad mods" texts (`data/oneclient/bad_mods_mds/`) also make performance claims, again without numbers:

- MoreCulling does not raise FPS and mostly causes conflicts.
- Better Block Entities gives lower FPS than Optimized Block Entities.
- Exordium causes flicker, and Gnetum is the better HUD cache.
- Noisium is discontinued and crashes next to Fast Noise.
- Fast IP Ping makes pings slower when Fast Server Pings is present.
- Remove Reloading Screen crashes with Polydium, which already covers the same feature.
- VulkanMod conflicts with many bundled mods.

### 3.8 Changes from a69b013f to f35b47a0

Eight commits. In the Performance bundles:

| Version | Mod | From | To |
|---|---|---|---|
| 26.2 | obe | 1.3.1 | 1.3.2 (`vSWQspQu`) |
| 26.2 | polydium | 1.4.46 | 1.4.48 (`VQzXLnkx`) |
| 26.2 | polycompose (library) | 3.2.1 | 3.2.2 (`9Y73ZzHw`) |
| 1.21.11 | obe | 1.3.1 | 1.3.2 (`jeDQm3sL`) |
| 1.21.11 | polydium | 1.4.46 | 1.4.48 (`ZfHws4Ix`) |
| 1.21.11 | polycompose (library) | 3.2.1 | 3.2.2 (`FGlzmysW`) |
| 1.21.11 | structure-layout-optimizer | 1.1.5 | 1.1.7 (`puQYaCvX`) |
| 26.4.1 | obe, polydium, structure-layout-optimizer, collective | 1.3.1, 1.4.46, 1.1.6, 9.3 | 1.3.2, 1.4.48, 1.1.7, 9.5 |

No mod was added to or removed from a Performance bundle for these three versions, and no on/off default changed. 26.4.1 gained Cubes Without Borders (QoL) and AppleSkin (HUD).

## 4. Other performance-relevant items

All in `polyplus@0af9858c`, with `K/` as in section 2.

### 4.1 Lobby rendering cost

- The lobby draws a real level with terrain, entities, particles, sky and post-processing, at a view distance of 8 chunks (`K/lobby/LobbyScene.kt:265`). With a 144 Hz screen that runs at up to 204 FPS by default, so the menu can load the GPU as much as a game session.
- Both the lobby's Compose screens and the pause screen redraw every frame (continuous mode) instead of only on change (`K/gui/PolyPlusMainMenuScreen.kt:134-135`, `K/gui/pausescreen/OneClientPauseScreen.kt:61`).
- A setting controls the effects: Auto, Full, Reduced, Off. Auto picks Reduced when the GPU name matches a list of weak ones: Intel except Arc-class parts, software renderers and mobile chips (`K/lobby/LobbySky.kt:114-129`). Older NVIDIA and AMD parts are not covered.
- Off removes blur, glow and depth of field but still draws the scene (`K/gui/lobbyshell/LobbyCustomize.kt:262-265`).
- The v1 menu is cheaper: the vanilla panorama, one blur pass and a few gradients (`K/gui/MenuPanorama.kt:131-147`, `K/gui/MenuBackgroundPass.kt:71-104`).

### 4.2 Work done during play

- **Scene capture** saves lobby scenes while the user plays. It runs only when calm: at least 20 FPS, not below 60% of the recent average, no damage for 10 s, and no more than 10 blocks moved in the last second. Steps are at least 25 ms apart (`K/lobby/LobbyCaptureGate.kt:8-56`). It is on at "Normal" by default (`K/PolyPlusLobbyConfig.kt:160-164`).
- **Cosmetics have a frame budget** of 1.5 ms. The average is smoothed. After 15 frames over budget the detail drops one step, and it recovers after 120 frames under 60% of the budget. Full detail is for the 32 nearest players within 24 blocks, and beyond 64 blocks only the minimum is drawn (`K/cosmetics/render/DetailBudget.kt:19-69`, `K/PolyPlusCosmeticsConfig.kt:90-110`). This is a good pattern for any HUD or cosmetic system.

### 4.3 Runtime option changes

- The AFK profile (4.4) switches off "pause when focus is lost" and Dynamic FPS for its duration, then restores them.
- The lobby changes the render distance while it attaches its scene, then restores it (`K/lobby/LobbyScene.kt:840-854`).
- Motion-blur defaults are picked from measured menu FPS, once (see 2.3).
- Poly+ adds a view-bobbing switch to Sodium's options page. It does not change any Sodium default (`J/compat/sodium/MixinSodiumConfigBuilder.java`).

### 4.4 Telemetry and profiling

- **Performance stats are on by default** (`K/PolyPlusConfig.kt:101-106`), but nothing is sent until the user has accepted online services. A report covers five minutes of focused play with no screen open, after a 15 s warm-up: average, median, 1% and 0.1% low FPS, collection count and time, server, shaders on or off, hardware, video settings and the list of installed mods (`K/features/PerfTelemetry.kt:40-298, 349-419`).
- The histogram design is cheap: fixed buckets, 10 microseconds wide below 2 ms, 50 microseconds up to 50 ms, and 1 ms above that (43-51, 137-159). Percentiles need no stored frame list.
- **AFK profile:** after three minutes without moving, it takes a 60 s spark profile and uploads it, up to 8 MB. To do so it closes the pause screen and brings the window to the front (`K/features/AfkProfiler.kt:45-147`). Taking focus from an AFK user is intrusive and not something to copy.
- An optional notice, off by default, shows the time from JVM start to the first usable menu (`K/features/StartupTimeNotice.kt:14-40`).

### 4.5 Not verified

- Nothing was built or run. No FPS, memory or start-up number here was measured.
- The purposes in 3.2 and 3.3 are the mod authors' own descriptions, and the kinds are my grouping.
- The Realms, ban-reason and demo findings in 2.4 come from a text search of the source.

## Appendix: SHA-512 values at a69b013f

### Performance, 26.2 Fabric

```text
b35428bb1c687d2884d92e5a69b6e29653a1ade8bbe91e709a06083214e7c90d6ce49ed6a980a1a98f5673f358eeed252f62137d7d7eef879a1c729392df8bc7  asynclogger-2.2.3+26.1.2-fabric.jar
69b3b5cc0cc451f968e6c7cf157a4cdd29a0f79b54d1a706368b709ff949e359691979958d3e98ea26eb431a0473ca94bec0a869e203bdcdbcda475d90759d37  c2me-fabric-mc26.2-0.4.2-alpha.0.73.jar
b6c9b7dcf5775887d8416c7741372967a48bbad526ededd147e1814153893f8d9265d451023f543540719b6768a8c9d5ffba57abaccffb6fa12832a9bc5f9eb3  cloth-config-26.2.171.jar
933fdf01efed0b2652dcd69d2606201909f349ffae9b05b4df9cec1fae3ed4009f1811d666acc71a3626bd7ea2908cd5be8735b65616940d6ddb64dab554e53a  collective-26.2.0-8.67.jar
0d6ad02b7d8e4a6a6c9eff0a1fe9987f14c1fe85c29da61d9ea03ae6f1d36d4d907686ee6055543e6bd296d649c4f5155f0cd88d4147262c4eb37da038e2a610  cull-fewer-leaves-1.1.3+26.1-fabric.jar
83ab90cdabee7e9994a8ef80be9ede971a8508157f176a61b5e13b34cb38d68f8d3f245946822bffcd32c064257da59ced8a438ed5f681ec9721255b7f4f434d  debugify-26.2.0.1.jar
38c8648762062722f510ff7c61cba6e5c03dbaa601566d9752611eb699964a21637de6ffb910337cc173cf35cb28f8ecf6be34394e27b6722a00175b77335f44  entityculling-fabric-1.12.3-mc26.2.jar
65591eb493e3061a1b1a626ccd97af6f40cf7d5884eea1a7ec98200b026028090ab9b922ad1f4287a1e4ada213979f928467dc474ad70e655c1a48ef462f8271  fabric-api-0.161.2+26.2.jar
abba59557a24f1a8d01d5d34106bea4ab3af5e20a3329ca09ec838247105eacdcadf8c6bbf8c94a7849623df6b28efab17dd6fbe3729a57c83af982db6e9aac7  fabric-language-kotlin-1.14.4+kotlin.2.5.0.jar
9d10001cfa29b31b1f62abbc59ec6a67d55ce01f4ee7bfb9a305f72f14877fb742dc4eeea2b9412dda19e92f9296b0bae667f7b1db62abca3415a5dbe633a648  fastershadowmapper+26.2-1.0.2.jar
0281c57eb13e1031d8a6ca7d423a8f2f054304ff5d4e74ccfcb6ab3bde5e129b08087c2baa79d6b081e915216f1d2760ef8d9e4814599e8c245d424aad2d005f  FastServerPings-1.1.5+26.4.jar
d81fa97e11784c19d42f89c2f433831d007603dd7193cee45fa177e4a6a9c52b384b198586e04a0f7f63cd996fed713322578bde9a8db57e1188854ae5cbe584  ferritecore-9.0.0-fabric.jar
fb8f7f838eaf469e5e545132f264a9f6cdc36bb99a4a7e1ce77f9915a2aa7b7e630692103169a64f55dbe5e5c9a224e0b026a98a027c6c13a819727ef2dde57e  fzzy_config-0.7.7+26.2.jar
d13573c33a5aad2d1c8d6bf81cd70c4ecbe1be0e3d7488a284dcd49ec745850c1164e9220550115748b844ff9ce3c2f982d95e564383087de06112f0127e7e75  gla-1.2.0.jar
4a2461d720d45d09c97ec8ce35c35fa1727af15baf3f6838109aa542523b6262f4fd0a3d7a3425d767e4bdbe14075420613643a79c5cf794ae6a279e46596de4  Gnetum-4.7.0+26.2-fabric.jar
dc7950874ae3451af60e279292d60d87050744cfb730155dfa66e161b8fc3365351d99139d39f27606394f218616a6c3a26dd968725a00cc44f1b8ca3f54ea44  ImmediatelyFast-Fabric-1.16.6+26.2.jar
dee955580976aebc92373f5c2d88398ad1019b043c6254a41fe7ab8a6ca3a5ff29d58df2b22ec43a31198beb769e814658eef06fbf980066a2e2c216eeafd32a  iris-fabric-1.11.4+mc26.2.jar
613dd29d899e216d891bbb30baa35bb502716a833224a9d2cee9a20c86cd7cde709fd2870f2dcf23020f587a69060783691d4f4ff73f88b5c92e70c1554902b0  Ixeris-4.7.1+26.2-fabric.jar
a52f0276f737bec32374a9db82677411483854ccb700502db8b9d8d9074d47408a8c3cbb44dc858b1192f58d5a59aa98031416876cc91d5ad5ae18fc03f33468  language-reload-1.7.8+26.2.jar
148b638f3c6229fbaf487120a2344a0af5e411a5aa6533d5db9d75da0a8c0d8304f63eb4cca13f4d03b2c9b4c23d559dd74c1d832422ef8a3087bd005e62a8bd  lithium-fabric-0.25.3+mc26.2.jar
15fb0be504ba6ff727688fec8e4b654b23d69d515a600512b4549f604bb3ec4550fa17e9bf14a98f9d39de57f3441313e774027e892def2e87287601f16ab1fb  logcleaner-1.0.0.jar
e17fb0d63f6f2a1574207670bc09f0a53e54b21db881f83ff5aec59a28c5fc2ad0136a39495a00ce5ea195806e5c70f2398b195054b7fe43af12d4b6ec71283a  macos-input-fixes-1.17.jar
29748d1008fc6d5483cf66b3180bcce761207b3978a8ee76cbf85a0cc96c2ae149da14b107a5d897dafbcb2ebff831894fcad27c9648f1f979e3ee4f5bd0e7fd  modernfix-5.27.21-build.1.jar
2b33d7977575428211a9ed9c9a26da68e862475d2e3ba6439758557cd9579c48672549a721b4978e953b5ab420cc1fc9de84642f71ef5e4bbd2d97b56fa72a5f  modmenu-20.0.5.jar
35d203fe4563ec62199569dec59f0657b7f715e9ad08f9f76fbe1f71e7a9124e6487cecb7daf44f60348c78d06990bfd099b10d6f3d7e0706d3d5a48f2f1ccef  obe+26.2-1.3.1.jar
715f9c25ac31cb241bad8e8a2a4740744a1880745e536353da64c97c4fc346cd88988eb8c884af7c28450fb1880a033dafe2853d624dc385888a846b99d68ad3  OneConfig-26.2-fabric-1.12.1.jar
7818227221913c2be92f7ef2882abfa85629e126fdd86c5715772df27334c1774aa30a87e88cd373d7d65cebdde2576592b10767ac62fcb5de2cf54d41a8bca5  particle_core-0.3.3+fix1+26.2.jar
e461e63d43b3d789c2b1bff4145ca7023ec1de473103c2f19180c230bbc259228d249cc12593282004408b3dabbfe637cfc5e5e667dc178a53f1d42a898d2d08  polycompose-26.2-fabric-3.2.1.jar
101c86a6af9492db635ccdb667ed00de34a7afeec3148b9916e1ef2c9e8427faee55c8307afca7e2be7999122be0a9676d3ac585e7f563b33eff65d0150bd61b  polydium-1.4.46+26.2.jar
fea1817d28fa0af2f3018ba1e8061084a938819897f9ff9c0213d0a1de77ffe6e26f0becc08c346edf724bb331ece429bc0d73f5c3b45e990a6d33153426f331  polyplus-2.7.6+26.2.jar
efd4ca5f9645a3042b76a94e08d691ba04784d50a92f74b8cf89f36e02873d74ca295c23f909487d142b61cd52abff03f7678823324771a87e3c9c8c31f43f46  quick-pack-fabric-1.5.2+26.2.jar
0654d6a4acda3889602067495775875f4974ae83f19b499b008be58ab39111410560b383e62b8392672ce0e8b066ae338bc5a79e8f475727687323488f19e69a  ResourcefulConfig-5.0.1.jar
46cc3df58ad2723fb7f925da0e380e22481e15ceb0e61fbd7947f48d2902e7a67ae4d2d22df4faab4e3140ccf79aa9f59d91ec9959bd6e2afbf0fb90970a02fc  ScalableLux-0.2.1+fabric.2b08348-all.jar
dd9380b3486f5084c6f9ac1cc7eedf0c2ecbe56cbf7c77964cbcfd0e4fc616a09e6b4d655ffb2af95442a39152dfe0465bbec4a47b77bf8c8dce1e300d2ad958  sciophobia-2.0.2+26.3-fabric.jar
aa4cfc93f8e02172910302444330e37713dfcf2047d28e55eb7323a3cd5d51493374a0959aa3e626ec2bf43fc707a755508b83454bb34b6d57d65c069929074b  servercore-fabric-1.5.19+26.2.jar
1b091cb4d171fd5878ec4c2868c6e6185c8fd83d7db310c8167a538b7ec668cba8c817443cf988b1829c74b575c958fed6e1c64c6196d5b876f523c71eb8e565  slipstream-26.3-fabric-0.2.0.jar
9b7a7aade8824543ce2a804fddfd04e37f57d1f91c00574e7dc87e554eb1835d888313ee6f715a7599bd729840cf01fd74e02aeae87b4e5a3c10c34a016e407c  sodium-fabric-0.9.2+mc26.2.jar
bba7dbd8aeae0c6ae9b2f94f2899b2a6bd05be498c90959727f8e4fc515f85946ebcc9704ae0c29fa34c56ad755a66fd7815e8d27779eddb4decccc1723c7eae  sodium-extra-fabric-0.9.5+mc26.2.jar
613d3f18fcbeb1ca37daa98c1f1afe0d8a72eb73d3211e5d02280a138d7c6d24188d3a3e4716b3b8fdd78b12a8824799add0b2d5fc449f54bfda77a256defa77  sodium-shadowy-path-blocks-fabric-7.0.1.jar
d0a443e5a71dc6a40f6345b49b73aee5290d5726f68a5b05d3b31b9ff71262dd2986518df8a560f2097e7584b944ff462d621499f5dede10afa624a34359e8cc  structure_layout_optimizer-1.1.4+26.1-fabric.jar
17553f829df46129120b9c0e5fb3ef8b361b67811751292a708a808e93bb5d569ea1d2204235b4ecc57fcb6305ed6c9e5e4853308f4826d67ca2c2cc0582c6ac  tekst-2.4.0+26.2.jar
091c42ca2892db173d92d866ffa2e421f527cf952bee9e5bbfa5c3c4c375638691073c2b37c48006b7f0ecc83bba21bc0dbfb39027e45197bd34bb6126a2ddb4  vmp-fabric-mc26.2-0.2.0+beta.7.237-all.jar
ff6d522295a0d80ead6dbce4d7d4823aa07c6e81110b4835e44f884849665d49f675e5a88f08e23b966e76bbd34cc56f5e54d2a66a2fd8fcdd512c880fa5d2d5  WindowsPriorityBoost-1.0.0.jar
9c6681d945cd64d6f6c9e11ddaf30d7b9dfa767f4cc567bc4c11111513eadd984a27cffb490d3eaf40ca4ab51097a983c397b4fb91b8cdaedb3b926a62396032  yet_another_config_lib_v3-3.9.12+26.2-fabric.jar
baf87ac023fd0297f531897f0dcdcac3b0b35960683090adb3350a2281a211c5134a5373730a10628300caf5711b912705f16b33a1d1a73a3a86f346bcd7c6f5  zconfig-1.0.0+26.x.jar
7e0726688438cd69e9169ad47bbb5334d89fbf74f08d0c883fb2f023c03123db6d78f5181909b19fad034089e87dbb79155da784749709745593e19f79e29f23  zfastnoise-1.1.1+26.2.jar
90c098dcc5b286694ab5ebb05643135f0307e60318d6fe84208f71dee42ae56a4689cd84d9a09693904660f48bf3adcd49a4574837c4efc6d3606475dd4cdfd5  zfastsurface-1.0.0+26.2.jar
067d3a9ad78ad04e2e8ddacf7808ebbc44ad652f262690a5e3923b11ae2756d17c2d5746b97391b906bbbe0b6caf567d155f13ad253a99200ef286eec4463799  zmatcomp-1.1.2+26.2.jar
```

### Performance, 1.21.11 Fabric

```text
c85dca36e9f58981bac003f33e20c5d7dae425cbcb0a3f8af691cfd32f94e11905d50bae631a3d04c77a473dc22f489c6b4920394eb7c556e28996685a28cbf7  asynclogger-2.2.3+1.21.11-fabric.jar
035f1722ea7b23e8a78d28f159d57cae89222f64e611230f452095f4f9d023ebdacd0fb89f03ebd04581642f134ed284e4d82f376706e8835711771bb27f9e3e  c2me-fabric-mc1.21.11-0.4.0-alpha.0.28.jar
c3be6c1c8a94c69a888b5694e88dfece1e4512944bc32b7ca03f9ff0dbff056c52794598348b661064e68443e973647db76536431c11322a9d66875105ae4d0d  cloth-config-21.11.169-fabric.jar
25fceab7df75a0ff8ce8c3f998a9d86e279b0da8d971ac539d135052bfb7d651ad159af23892c250ebdd3064489aea47db677d3c2be6e4df20ac5e25551f5909  collective-1.21.11-8.32.jar
e49739f3615b38b69b4d6e21842c095a10d9e64e314515e881f25cef1d47470733588277a8fdb565db059229c6234eb40970d77e8a50fe33864aa73c513fb8e7  cull-fewer-leaves-1.1.2+1.21.11-fabric.jar
763d64b7ae392e19384fbc5d70cfd48f6444d49ef38a43174c98406e741b305eff0bbe35652364b68a4ae489dfb376f919e9c963117633261bcd18a7f214ff74  debugify-1.21.11+1.2.jar
9a69ae25c533997be328954819393c58ec33682f9d3d0eae5fe006753542e1708e8146298a800170a27c128444d434479e5d97963be66fee30131ed47e04dbdf  entityculling-fabric-1.12.3-mc1.21.11.jar
23758d496268e905b228311dd61fe1c5409323f5ae703d618bce47f50553d1bd882aec218a831079ebf98702646a5f1e12a2c50746a6a1e04c0ddccd8f267487  fabric-api-0.141.7+1.21.11.jar
abba59557a24f1a8d01d5d34106bea4ab3af5e20a3329ca09ec838247105eacdcadf8c6bbf8c94a7849623df6b28efab17dd6fbe3729a57c83af982db6e9aac7  fabric-language-kotlin-1.14.4+kotlin.2.5.0.jar
d09c11e490409786029a47410fe85e94692dd2353b7644afb1c2142db2f3801b8a1a1ae845fd496c3c352e5f34a0f994e97eea946c6d5f8a84909fc1c26b5508  fastershadowmapper+1.21.11-1.0.2.jar
29f080e82b58833cc2bb6af677c7b49825dbfeee8340d6952aadacbf83a3f5cdb71e2d1145b0e60f7454274577930c3600f3fe8a6f95cb5a423fa6f80d409a01  fastquit-3.1.3+mc1.21.11.jar
4ae7ba3069b301cfeecb301ab7403569c8dcfe20fc3668783e2b14da0695fa414e70b76519eda3b1b8dc142ca30097e20ea7283365981d72f3bb6dba0be3a9de  FastServerPings-1.1.4+1.21.11.jar
3210926a82eb32efd9bcebabe2f6c053daf5c4337eebc6d5bacba96d283510afbde646e7e195751de795ec70a2ea44fef77cb54bf22c8e57bb832d6217418869  ferritecore-8.2.0-fabric.jar
7f4c00bd555cc26f4152ee8ed99d3ec2813a6e1b8a6462cc4572645a8f259cad89e25eacb96f10e8769cb9e7ddaeecd7728f1bea547d7955b9f9901e3b061a4b  fix-keyboard-on-linux-1.0.2.jar
4831d81b938eb379fffc355af19e24316cb8eb883daed7abedcdfa7d5a9392ca931b6b930b493fc9b4e4c4b16610b8079a53b561f15070312c697611743ef5b4  fzzy_config-0.7.7+1.21.11.jar
d13573c33a5aad2d1c8d6bf81cd70c4ecbe1be0e3d7488a284dcd49ec745850c1164e9220550115748b844ff9ce3c2f982d95e564383087de06112f0127e7e75  gla-1.2.0.jar
c15fa5c4cec3328aa7fadd026e57b83631440f2e33090fd1a7c79f5f9ba8f017144a24a10d92a466c5a45096f304b5468c49f614be776c9b039f5cb0ef262036  Gnetum-4.7.0+1.21.11-fabric.jar
d8e22ec825a94e10aed6d2b3da258eed2517b86f67c8ef1f5a8cb014ca96227c6d52223c33e39dafefc0ecd3223d87fd13348a9ea8286c1271d3de952586cf27  ImmediatelyFast-Fabric-1.14.4+1.21.11.jar
f0cad4b6af593b6fc25738c4ef5a2b346125f9693d25a0d486858e54798d2ea87b24d1497e1bb4391729d7d9e490f42771f7fb468d4e1420e372d8643f9e2055  iris-fabric-1.10.8+mc1.21.11.jar
b7f6282ff05aad44b2f6d20c0c1bc24f31ba679239463d0b77864667c85f0d115ffaaa2acd7d7e770c0f04f20e5fbd9f8814583b1de29a89b0220bef192cf793  Ixeris-4.7.1+1.21.11-fabric.jar
9524eac303b875382fabba4ae15e70408c668daa3ed9ffbee2a538b57c55e890a178d36899cfc369c20c8f19a7aaa6b07b8f5dd83f346ed5e78122bcb3b20198  language-reload-1.7.7+1.21.11.jar
f14a5c3d2fad786347ca25083f902139694f618b7c103947f2fd067a7c5ee88a63e1ef8926f7d693ea79ed7d00f57317bae77ef9c2d630bf5ed01ac97a752b94  lithium-fabric-0.21.4+mc1.21.11.jar
15fb0be504ba6ff727688fec8e4b654b23d69d515a600512b4549f604bb3ec4550fa17e9bf14a98f9d39de57f3441313e774027e892def2e87287601f16ab1fb  logcleaner-1.0.0.jar
e17fb0d63f6f2a1574207670bc09f0a53e54b21db881f83ff5aec59a28c5fc2ad0136a39495a00ce5ea195806e5c70f2398b195054b7fe43af12d4b6ec71283a  macos-input-fixes-1.17.jar
81c991b1ab4e13a68cf79c25cd39cd3073348907ec002745c030d6a5d26fe5abd6eab1d35325e66acccdada2b78786c742581bd92e4e8ad9f3a424a0e98fe006  modernfix-5.26.3-build.2.jar
cb68cc39c8da66d05a1d2054a0e7b62144881e0cdb5fd681bc4f337b1313fafac394246f4e0aa0c4b6343db9e9750250a00c1bb72689b762da685ce1ccfee51f  modmenu-17.0.1.jar
9490883e4a620047a6566b78c4d7ff14ccc52edd4417644d647093150c7ea97a6730b0b349fbf5776c9936f78702e51048e42b8f70e5b5ff6492c8081d0647de  obe+1.21.11-1.3.1.jar
e5142754821d71819afbc368fcf05a9cf93d77b60d43bbd13a0c4da0aca5cf8f56d5c07e0f9129cf6efcc7421edd5ba0e8a73c5613ae42f19cb8181dd12dbe4b  OneConfig-1.21.11-fabric-1.12.1.jar
18e603ae88ff0b5f1b25c56a44526e29cd8b833aaaadd81afb668301fb2a3a6d745665f3e0ab2cc422a61cac52b50fef2dba0a8629b2dca43faf4733b7032d53  OptiPainting-1.1.0+1.21.10.jar
a31cfc8cdf8be7f4a7a6351b3c8e48c6576334436c7bcd07db998fd84ca8aa65c061bd4480884fa866d9c4705890a20d7d007cbdc034361fc8c0fd83a3ff944e  particle_core-0.3.2+1.21.11.jar
1e51bc37813cb70dd04a009550e04e0ceabaf376bd4ac191b012870ac0e501f7030b2a0d60f78fe2d529af8b1a148771b60ec58586977ef48e981654d17c4bfe  polycompose-1.21.11-fabric-3.2.1.jar
e5d08399f59243982454d1fb7681da52e31ad58c6cc78d73dcb95c958bebf1fb8bc5afd30f9146e8c7a1eb3ef7d03f092baf4a4ce147de031db107cbfad789f1  polydium-1.4.46+1.21.11.jar
2f3c59ee518eff0c29684074ccb144ae52e4c97bb82ab348415e8b93ab1176ac4d159c24f0389cb39d38f29226ccbbcba6fd01bb76665abbb46506d80518776e  polyplus-2.7.6+1.21.11.jar
d97c4d3ed4b64220afa93e3a74005c022c4042adeb2e60b867e1c026e01c12c6a28f59f401ee15c86afcca71f6034dca1b285e8502a59b67d55b68958f0b5f35  quick-pack-fabric-1.5.2+1.21.11.jar
c09556d4673f91953a14d719c5522380ec0756177f3f79cdbcabf2d5dda18eb400d22bed09aef784f15fbd3953f2be69ce6e1b65ac99ac36c461cbd2e50ca67d  ResourcefulConfig-fabric-1.21.11-3.11.3.jar
729515c1e75cf8d9cd704f12b3487ddb9664cf9928e7b85b12289c8fbbc7ed82d0211e1851375cbd5b385820b4fedbc3f617038fff5e30b302047b0937042ae7  ScalableLux-0.1.6+fabric.c25518a-all.jar
e6da8fa5c4ba29c88ff9c5cd1fdeda8201eb628574ad438853170b665ac3ad5b18dfb9ad2479955007189bf486e23b7da0b969f2220156d8a398d85054dc4943  sciophobia-1.2.5+1.21.11-fabric.jar
964392769e53f9764466e26044552f60e91137f487b49d98a85bd4dc03ab8e965f0c69bc1a43e96ef5737cd8f1a9bb75cc0a0c09dd30bab6786d8ab4bbea6e01  servercore-fabric-1.5.15+1.21.11.jar
fe9a84457f75285590292ca3defd90b8a586c019a8110d45cd3ffda3bf2bc188d0986098203a6491b822cb3f96e3f708825b62072532e9c20854224c707e5c94  slipstream-1.21.11-fabric-0.2.0.jar
3b1b7f8616e65abeff433f7f104b58aa23ae8dc600452bbf44fc31fa384732a5d006df332dfb9784cf2a2eac220fc48ebc7547c023ad564f404a034b4b20fdb5  sodium-fabric-0.8.15+mc1.21.11.jar
71ab2ff88c5dfcd1908cdda802f4e84c9e5c82187a14c3fc3f8a9841eea80053a68e4e10d142144780198c3c0cfce8872bd64de295ad3d5dde08e068661b6ae3  sodium-extra-fabric-0.9.6+mc1.21.11.jar
67505afd3994e13bcf7580f2165b84d8a658328214704035a6d7def6ea16aa01f0269acdf382f63e47a7289ad02f0b16b61f792e01545bcd220a3def92f16e0e  sodium-shadowy-path-blocks-fabric-6.0.1.jar
c01c05250a29418b795929ac977176b694716c41db4237ecc964e396f17f982b9998b81659eee1067fbbe2da7e2b5f50509aa3ea479a65b55120a6bd1eb0ac00  structure_layout_optimizer-1.1.5+1.21.11-fabric.jar
70a448c725bca571dfed1607ca16bf041a2eddef7500f23524ab6216ab62af50d11070b19d785f122b536464ae64f6942c82915eabcb0f759dbb548c5dcc312c  tekst-2.4.0+1.21.11.jar
0bc09f353bcadd6810f8fd50cd59cfcd3d76e37fc9a75909f65ef6689336395f3b852b598a754fc5ddca4fa4feda59cde38624d2a6de322f0f104eaa68e28620  vmp-fabric-mc1.21.11-0.2.0+beta.7.228-all.jar
ff6d522295a0d80ead6dbce4d7d4823aa07c6e81110b4835e44f884849665d49f675e5a88f08e23b966e76bbd34cc56f5e54d2a66a2fd8fcdd512c880fa5d2d5  WindowsPriorityBoost-1.0.0.jar
392db7d471030cca27483ecf58c626a14cd73d71a18afe6d4173c6b030948b8a925b36e708d4cc2c897dfa3f20a7f23b999fc18aa6d36c156da29037601153ac  yet_another_config_lib_v3-3.8.2+1.21.11-fabric.jar
706819e56672a79a814a6b04a96cf5be585679c093a3027f5a2652ca60678c9bd24d5596fa7e373447e582a1360ab4c8540b023ca744ebabca1be426166d0b84  zconfig-1.0.0+1.21.x.jar
d118e3cc36290eb12de9b88eef51bd4bf6eb0b64b7d6a0131ca924bfcb61ee51002abbcbbb59f06196feecb8e880cce8981b97531f5094a3d48dd775746f65c2  zfastnoise-1.1.2+1.21.11.jar
```
