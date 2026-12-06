# Snowball 3.0: audit and plan (Phase 0)

Status: **approved 2026-12-06 with the recommended answers to all ten questions (§6).** Branch:
`claude/v3-audit-5b5569` (a worktree, not pushed). Written 2026-12-06 against 2.1.0 (`4c03566`).
Progress is in `PROGRESS.md`.

Added after approval:
- §2.2.7 was corrected once P0.5 ran: the live path to the Sodium/Iris bug is the Mods page's
  update check, not the profiles.
- The user asked for "OneClient's FPS boost". It is a bundle of mods, not a setting. Snowball's
  profiles already have most of it. C2ME and Async Particles join MoreCulling as benchmark
  candidates in P2, and go into a profile only with numbers and your yes. Noxesium (Noxcrew's
  servers only) and OptiFine (its licence forbids redistribution) are left out. Nothing from
  OneClient's code or UI is copied.

Everything marked *verified* was checked in this session against the code, by running the build,
or from the sources listed. Everything marked *to measure* or *to test* has not been, and is
scheduled below. No number in this plan is a measurement unless it says so.

---

## 0. Starting point (verified)

| Check | Result |
|---|---|
| Version | 2.1.0 in `client/stonecutter.properties.toml`, `launcher/package.json` and `CHANGELOG.md` |
| `cd client; ./gradlew build` | passes: **272 unit tests per version (26.2 and 1.21.11), 0 failures, 1 skipped** (`SkinLibraryTest`, as in 2.0.0), 1m 31s |
| `./gradlew -p legacy build` (1.8.9) | passes (29s) |
| `cd launcher; npm test` | passes: **24 files, 196 tests** |
| `npm run typecheck` | passes |
| Game tests (`runClientGameTest`) | **not run in Phase 0**: they open game windows for ~6 minutes per version, and nothing has changed yet. They run at the end of every milestone. |

The main checkout's uncommitted screenshot changes under `docs/ui-revamp/screenshots` are not in
this worktree and are not touched.

---

## 1. Feature inventory

`M` = 26.2 and 1.21.11 (one Stonecutter source). `L` = 1.8.9 (Legacy Fabric). Verdicts:
**keep** (works, no named defect), **polish** (works, looks or reads worse than it should),
**fix** (a defect is named in §2), **extend** (missing a piece the brief asks for).
**Nothing is marked remove.**

### 1.1 Client (in game)

| Feature | Where | Versions | Verdict | Reason |
|---|---|---|---|---|
| Right Shift radial wheel menu | `gui/RadialMenuView`, `radial/*` | M, L | keep | Snowglass M4 restyled it; game tests cover it |
| Module settings pages, colour picker | `ModuleSettingsView`, `ColorPickerView` | M, L | keep | M3 controls; colour picker is still its own screen (known, unchanged) |
| HUD and HUD editor (snapping, guides, resize, toolbar) | `hud/*`, `gui/HudEditorView` | M, L | keep | M5 shipped it; 9-way anchors were deliberately not done (PROGRESS.md) |
| Modules in `ModuleRegistry` | `module/*` | M (74 registered), L (40) | keep | |
| Boost presets | `module/fps/FpsBoost` | M, L | keep | Frame cost and benefit never measured (§2.2) |
| Smart Culling | `module/fps/SmartCulling`, `perf/Occlusion`, `perf/CullCache` | M, L | keep | Unit-tested; FPS gain never measured |
| Background FPS Limit, Particle Limiter, Animation Optimization, Entity Distance | `module/fps/*` | M | keep | |
| Performance Advisor | `module/fps/PerformanceAdvisor` | M | keep | |
| Optimisation-mod rows (`mod-requests.json`) | `module/fps/ExternalModModule`, `perf/ModRequests` | M | keep | |
| Spotify HUD | `spotify/*`, `module/misc/SpotifyHud` | M, L | **fix + polish** | §2.1: watcher not restarted, controls can hit the wrong app, no error states, no controls on the card |
| Lyrics | `lyrics/*`, `module/misc/LyricsModule`, `platform/LyricsWorld` | M | keep, **extend?** | Works without the Spotify HUD in code (`LyricsModule.onTick` asks for the song itself); no test proves it. Not on 1.8.9 (Q5) |
| Custom Sky | `module/render/CustomSky`, `platform/SkyboxRenderer`, `sky/SkyPainter` | M | keep | Frame cost unmeasured |
| Hit Colour and effects | `module/render/HitColor`, `platform/HitEffectsWorld` | M | keep | Frame cost unmeasured; effects are capped at 160 and allocate only on a hit |
| Crystal Glow | `module/render/CrystalGlow`, `platform/CrystalEffectsWorld` | M | keep | |
| Cosmetics, Snowball+ capes, Cape Studio | `cosmetics/*` | M | keep | Rule 8: payments hands-off |
| Emotes | `emote/*` | M | keep | |
| Waypoints | `waypoint/*` | M, L | keep | |
| Config profiles, `schemaVersion` migrations, `.corrupt-<time>` backups | `config/*` | M, L | keep | `ConfigTest` covers corrupt files |
| Snowglass (glass Full/Lite/Off, Transparency 75) | `gui/snowglass/*`, `platform/SnowglassRenderer` | M (L draws Off) | keep | GPU cost never measured (PROGRESS.md "M7") |
| Anti-Crash, Nick Hider, Discord presence, Map Art, 3D Menus, Skins panel | various | mostly M, some L | keep | Out of this brief's scope |

### 1.2 Launcher

| Feature | Where | Verdict | Reason |
|---|---|---|---|
| Pages: Home, Instances, Mods, Browse, Skins, Chat, Admin (staff only), Java, Settings | `renderer/app.ts` (3,552 lines) | **polish** | P3: one standard for spacing, type, states; tokens drift (§2.3) |
| One click to play for a returning player | `homeView`, `select()` remembers the instance | keep | Already true in code (Home opens on the last instance, Play is the main action). *To verify* on a real run |
| Instances, create/edit/duplicate/delete | `core/instance/*` | keep | |
| Fabric, Quilt, Forge, NeoForge | `core/modloader/*` | keep | |
| Java detection, Mojang runtimes, probe cache | `core/java/JavaManager` | keep, **test** | Paths with spaces and non-English folder names are untested (§2.6) |
| Verified downloads, `.part` staging, `VerifiedFiles` cache | `core/download/*` | **fix** | Leftover `.part` files are never swept (§2.4) |
| Launch: parallel prepare, cached session, natives only when changed | `core/Launcher.ts` | keep, **measure** | No timing in `launch()`; nothing to prove where the time goes (§2.2) |
| Mod manager: enable/disable by rename, conflicts, missing dependencies | `core/mods/ModManager` | **fix** | Enable/disable/remove/add don't check that the game is running (§2.4) |
| Modrinth browse, install, update, SHA-1 recognition | `core/mods/Modrinth` | **fix** | Update deletes the old jar before the new one is in; a failed multi-file install leaves half of it (§2.4) |
| Performance profiles | `core/performance/PerformanceProfiles` | **fix** | They install the newest build even when it's a beta, and on 26.2 today that gives a Sodium that refuses Iris (§2.2.7). Maximum FPS is the same as FPS Boost on both modern versions (§2.2.8) |
| Skins | `core/skins/*`, SKINS page | keep | |
| Microsoft sign-in | `core/auth/AuthManager` | keep | Rule 8 hands-off. But a damaged `accounts.json` is overwritten (§2.6) |
| Self-update and failed-update detection | `main/updates.ts` | keep | A failed update is already detected and reported (`pending-update.json`); rule 8 |
| Mod scanner, import from other launchers, Discord, chat | various | keep | Out of scope |

---

## 2. Gaps and bottlenecks found

### 2.1 Spotify (verified by reading the code)

1. **A dead watcher is never restarted.** `NowPlaying.tick` starts the PowerShell watcher only
   when `watcher == null` (`NowPlaying.java:128-130`). If PowerShell exits (blocked by policy,
   crashed, killed), `watcher` keeps pointing at the dead process, so nothing updates until the
   15-second idle stop happens to clear it, which never happens while the HUD is on.
2. **Play/pause and skip can control the wrong app on Windows.** They are sent as the keyboard's
   global media keys through `SendKeys` (`NowPlaying.java:426-431`). Windows routes those to
   whichever media session it considers current, so with a browser video or another player
   active, Play/Pause can pause that instead of Spotify. Each press also starts a new
   PowerShell process. The Spotify session the watcher already holds has
   `TryTogglePlayPauseAsync`, `TrySkipNextAsync` and `TrySkipPreviousAsync`, which target Spotify
   only.
3. **No clear states.** There is only `appOpen` plus `Playback.NOTHING`:
   - "Spotify not running" hides the card entirely (`SpotifyCard.title` returns `""`, width 0).
   - Errors look like "not running": PowerShell blocked, macOS refusing Automation permission,
     no D-Bus session on Linux (`NowPlaying.java:175-178`).
4. **The card shows the artist or the album, never both, and has no controls**
   (`SpotifyCard.subtitle`).
5. **Lines from a stopped watcher can still land.** `readWatcher` isn't tied to the current
   process, so buffered lines from a destroyed watcher can overwrite the state for a moment.
   Minor.
6. **One watcher, ends with the game: true in code, not tested.** `tick` and `stop` run on the
   client thread; `CLIENT_STOPPING` destroys the watcher, and the script exits by itself within
   about a second when the game's process is gone (`Get-Process -Id GAME_PID`). No test covers
   it.
7. **Lyrics without the Spotify HUD: true in code, not tested.** `LyricsModule.onTick` calls
   `NowPlaying.tick(true)` itself (`LyricsModule.java:56-60`).

**Volume and playback device (not faked, not added).** The media session can't read or set
either. The Spotify Web API could, but it can't be offered to every player:
- In development mode an app works only for users added to its allowlist; since February 2026
  that is five users per Client ID
  ([Spotify, Feb 2026](https://developer.spotify.com/blog/2026-02-06-update-on-developer-access-and-platform-security),
  [TechCrunch](https://techcrunch.com/2026/02/06/spotify-changes-developer-mode-api-to-require-premium-accounts-limits-test-users/)).
- Since 15 May 2025 extended quota (unlimited users) is only granted to organisations, for
  "established, scalable" apps
  ([Spotify, Apr 2025](https://developer.spotify.com/blog/2025-04-15-updating-the-criteria-for-web-api-extended-access),
  [quota modes](https://developer.spotify.com/documentation/web-api/concepts/quota-modes)).
- It would also need an OAuth sign-in, token storage, and Premium for playback control.

**Recommendation: don't add it** (Q1).

### 2.2 Performance and launch time

1. **There is no benchmark.** The game-test harness renders one frame per tick, so frame times
   there mean nothing (`docs/ui-revamp/PROGRESS.md`, M2). There are no GPU timers. No FPS gain
   of Boost, Smart Culling or the profiles, and no cost of glass, HUD, Custom Sky or Lyrics, has
   ever been measured.
2. **`Launcher.launch()` records no timings.** The 1.8.0 notes say preparing went from about
   0.75 s to 0.26 s on a warm start, but nothing in the repo can repeat that.
3. **What the launch path already does** (verified):
   - `prepare()` checks Java, mods and game files side by side (`Launcher.ts:376-378`).
   - The session is reused until it expires (`AuthManager.ts:293-299`).
   - Natives are only unpacked when they change (`VersionManager.ts:289-311`).
   - Checksums are cached (`VerifiedFiles.ts`).

   Still sequential after `prepare()`: `auth.session()`, then `prepareNatives()`, then
   `buildLaunchPlan` (`Launcher.ts:596-625`). The first two don't depend on `prepare()`'s mod
   and file work. Expected to be small; *to measure*.
4. **No JVM flags beyond `-Xms`/`-Xmx`** (`LaunchArguments.ts:106-116`). Candidates *to measure*:
   - class data sharing (`-XX:+AutoCreateSharedArchive -XX:SharedArchiveFile=…`, Java 19+)
   - Java 25's AOT cache (26.2 runs on Java 25)

   Expected gain is limited: Fabric's Knot class loader loads Minecraft and every mod, and these
   caches only cover the JDK and the plain classpath (LWJGL, Netty, Guava…).
5. **Snowball's own start-up cost is unknown.** `onInitializeClient` loads configs, registers 74
   modules, opens every disabled jar in `mods/` (`ModScanner.disabledMods`), loads custom capes,
   and starts Spotify and presence threads. *To measure* with a timer around it.
6. **The game's part of launch time is not measured at all**: JVM start to title screen.
7. **A live bug: a Sodium beta that stops Iris from starting on 26.2.** Since 2026-11-24 the
   newest Sodium for 26.2 is `0.9.4-beta.1`.
   - Its `fabric.mod.json` says `"breaks": {"iris": "<=1.11.4"}`, and the newest Iris for 26.2
     is `1.11.4`.
   - **Verified by running it** (after approval, P0.5): Fabric refuses to start with
     "Incompatible mods found!". With the release, Sodium `0.9.2`, the same Iris loads and the menu
     game test passes.
   - **The path players can actually hit is the Mods page's update check.**
     - It asks Modrinth's `version_files/update` with no release-channel filter.
     - For someone on Sodium 0.9.2 (which Browse installs, since it prefers releases), Modrinth
       answers `0.9.4-beta.1`, and the launcher offers it as an update. I checked this against the
       live API.
     - Updating gives a game that won't start.
   - **The profile installer has the same flaw**: it takes the first version Modrinth lists,
     betas included (`PerformanceProfiles.ts:92`). But it only downloads when
     `performance.installMods` is on.
     - That setting is off by default, and **the launcher has never had a switch for it** (git
       history of the renderer), so only a hand-edited `settings.json` reaches this path.
     - The website's FAQ tells players to turn on "Install optimisation mods" in Settings
       (`website/index.html:521`), which they can't do. That is handled in P3.
   - 1.21.11 is fine today: its Sodium beta only breaks Iris `<=1.10.7`.
8. **Maximum FPS installs exactly what FPS Boost does.** Its extra mod, ModernFix, has no Fabric
   build for 26.2 or 1.21.11; I checked the API, and the research found that its author has
   stopped Fabric support for new versions. The in-game Max FPS preset still differs through its
   video settings.

### 2.3 Launcher design

1. **The tokens are drifting.** `design/tokens.json` has 9 colours and the font.
   - `styles.css` adds `--surface-3`, `--accent-glow`, `--danger #ff6b6b`, `--warning #ffd166` and
     about 25 other hard-coded colours (greens `#7ce38b`, `#9be3b0`, `#4ec98a`…).
   - The client's `SnowglassTokens` has success `#5BE49B`, warning **`#FFC857`** and danger
     `#FF6B6B`. So the warning colour differs between the launcher and the game, and the
     launcher has no success token.
   - Radius, spacing and type scale aren't tokens; the drift test only checks colours and the
     font.
2. **`app.ts` is one 3,552-line closure** with nine page views. Splitting helps only where the
   redesign touches a page.
3. **No launcher screenshot tooling** exists, so "before and after at 1280×720 and 1920×1080"
   needs a script (§3, P3).

### 2.4 Mod management (verified by reading the code)

1. **An update can lose the mod.** `Modrinth.update` deletes the old jar, then renames the new
   one in (`Modrinth.ts:242-244`). If the launcher stops in between, or the rename fails, the mod
   is gone and a `*.part-update` file is left that nothing cleans up. There is no rollback.
2. **A failed install leaves half of it.** `doInstall` downloads the mod and its dependencies
   together; `downloadAll` collects failures and throws at the end, so the files that did
   download stay (`Modrinth.ts:356`). The result can be a dependency without its mod, or a mod
   without its dependency.
3. **Leftover `.part` files are never swept.** `DownloadManager` removes `.part` only in its
   `catch` (`DownloadManager.ts:186`). A launcher that is closed or killed mid-download leaves
   them in `mods/`, `libraries/` and `assets/`.
4. **Enable, disable, remove, add and applying a performance profile don't check whether the
   game is running** (`ipc.ts:317-346`, `384`), although install and update do (`ipc.ts:367`,
   `380`). On Windows the rename then fails on a locked jar with a raw error. On macOS and Linux
   it "works" while the running game keeps the old set.
5. **Messages:** the install refusals are already in plain words ("has no Fabric version for
   Minecraft…", "is incompatible with…"). *To test:* what a player sees when Modrinth can't be
   reached (offline, 429, 5xx).

### 2.5 Polish of the 2.1.0 features

1. **1.8.9 has none of Lyrics, Custom Sky, Hit Colour or Crystal Glow** (legacy
   `ModuleRegistry`).
   - `Lyrics` and `LyricsSource` have no Minecraft imports, so they already compile into the
     1.8.9 build; a 1.8.9 Lyrics **bar** is small.
   - The floating words, the sky, the hit effects and the crystal effects need 1.8.9 renderers.
     Crystal PvP isn't a 1.8.9 thing.
   - Recommendation (Q5): the Lyrics bar on 1.8.9; the others stay modern-only.
2. **Frame cost:** unmeasured for all four, and for HUD glass. The P2 benchmark measures them.
3. **Bugs:** none found in the reading so far. P5 is a dedicated pass with game-test screenshots
   (the sky has `SnowballSkyGameTest`; the others don't have one).

### 2.6 Reliability (verified by reading the code)

1. **A damaged `accounts.json` is replaced, not kept.** The launcher logs "starting with no
   accounts" (`AuthManager.ts:113`), and the next save overwrites the file. `settings.json` is
   the same (`LauncherSettings.ts:112`). The client already keeps a `.corrupt-<time>` copy; the
   launcher should too.
   - This changes no sign-in logic, only the file handling. Rule 8 still applies, so I flag it
     (Q8).
2. **A damaged `instance.json`** makes the instance show an error (`InstanceManager.ts:175`).
   *To test:* what the player can do next. Worlds must never be touched.
3. **Java detection** reads only ASCII properties from `java -XshowSettings:properties`, and takes
   the path from the candidate list, so spaces and non-English folder names should work.
   - Untested.
   - The real risk is the *game* starting from a data folder whose name falls outside the
     Windows ANSI code page (Java's `sun.jnu.encoding`): natives and the class path. *To test.*
4. **Interrupted launches:** cancel works before the process starts. A half-unpacked natives
   folder has no marker, so it is unpacked again. *To test* with a kill at each step.
5. **Offline:** the version manifest falls back to its cached copy, and the session is cached.
   *To test* end to end with the network stubbed out.
6. **A failed self-update** is already detected, and the old version keeps running
   (`updates.ts:155-180`, `updates.test.ts`). Keep, and don't change it (rule 8).

---

## 3. Proposed changes, in order

Each milestone ends with the full check from the brief (§5 of it):
- `./gradlew build buildAndCollect` and `-p legacy build`
- both `runClientGameTest`s (the 1.21.11 flake gets one retry and is reported)
- `npm test` and `npm run typecheck`
- screenshots of what changed
- one commit, and a `CHANGELOG.md` entry for players

`docs/v3/PROGRESS.md` is kept current.

### P0.5: the Sodium/Iris fix, first (small, separate commit)

- Profile mods resolve release-first, through the same `pickVersion` the mod browser uses, with a
  beta only when a mod has no release for that version. Today that picks Sodium 0.9.2 on 26.2 and
  0.8.14 on 1.21.11; the other profile mods' newest builds are already releases.
- The Mods page's update check asks for releases only for a mod installed as a release (Modrinth's
  `version_types` filter). A mod already on a beta is still offered newer betas.
- Before launch, the launcher checks the installed mods' `breaks` against each other. Today
  `ModManager.analyze` checks loader, version and known conflicts, but not `breaks`.
  - A clash gets a plain message naming both mods, instead of Fabric's error window.
  - When the clash is between files a performance profile installed, the profile is installed
    again (now release-first) before launch, so it repairs itself.
- Tests with the two Sodium version lists as fixtures.
- It is a fix to what 2.1.0 players can hit today through the update check. Whether it ships alone
  as 2.1.1 is your call (Q10).
- *Done; see PROGRESS.md.*

### P1: Spotify (no sign-in, kept)

- **Watcher health** (§2.1.1, .5, .6):
  - `tick` restarts a dead watcher, with a back-off of 2 s, 4 s, 8 s… up to 60 s.
  - A process that dies at once 3 times in a row puts the reader in an **error** state.
  - Lines are only read from the current process.
  - The process start goes through a small factory, so a test can count processes: start, kill,
    restart, idle stop and game stop never leave two.
- **Controls that target Spotify** (§2.1.2):
  - On Windows, commands go to the running watcher on its stdin, and it calls the Spotify
    session's own methods. No new process per press.
  - If there is no watcher yet, or no Spotify session, the old media-key path is the fallback.
  - macOS and Linux are unchanged: they already target Spotify.
- **States** (§2.1.3): a `Status` with `NOT_RUNNING`, `IDLE` (open, nothing playing), `PLAYING`,
  `PAUSED` and `UNAVAILABLE(reason)`, where the reason is "PowerShell is blocked",
  "macOS needs permission" or "No media session".
  - The macOS AppleScript error for a refused Automation permission (`-1743`) is detected.
- **Card** (`SpotifyCard`, shared with 1.8.9), in Snowglass:
  - cover (pulse while loading, note when there is none), title, then "artist · album" on one
    line, shortened at the end
  - the progress bar with elapsed and total times
  - a play/pause state icon
  - a quiet one-line card for "Spotify isn't running" and for the error reason. These replace
    today's hidden card; the "Show when Spotify is closed" setting, default on, can hide it
    again (Q6).
- **Controls you can click:**
  - Previous / Play-Pause / Next on the card, clickable wherever the mouse is free over the HUD:
    with chat open, and in the HUD editor (only its preview, not the click).
  - A now-playing strip at the top of the Spotify module's settings page in the wheel menu,
    with the same three buttons.
  - The existing keybinds stay.
  - No button is drawn where it can't be clicked: during play the card shows the state icon
    only.
- **Tests:**
  - the restart and back-off logic
  - the command protocol
  - state mapping for every platform's outputs, including the macOS permission error and an
    empty cover
  - "Lyrics drive the reader with the Spotify HUD off" (a `ModuleManager` test with only Lyrics
    on)
  - the card's layout in each state
  - The existing `MediaSessionTest` and `NowPlayingTest` keep passing unchanged.
- **By hand, on Windows** (the platform I have): a track change, pause and resume, a song with no
  cover (a local file), closing and reopening Spotify, restarting the game, and counting
  `powershell.exe` children with `Get-CimInstance Win32_Process` before, during and after.
  macOS and Linux get unit tests only, and the report says so.

### P2: Performance (measured first)

**1. Benchmark harness, before any change.**
- A dev-only **bench mod** (`client/src/bench/`, its own small jar, never bundled or shipped)
  with these fixed settings:
  - seed and spawn point, spectator mode, a scripted camera path (a straight flight, a circle
    over a village, a look-around)
  - 1920×1080 windowed, render distance 12, simulation distance 8, `-Xmx4G`
  - V-Sync off, frame limit unlimited, GUI scale 2
- **Run:**
  - 60 s warm-up, then a 120 s capture of every frame's time (`System.nanoTime` around the frame)
  - heap used sampled every second
  - JVM-start-to-title-screen from `RuntimeMXBean` uptime at the first title screen
- **Output:** a CSV of raw frame times plus a JSON summary (average FPS, 1% low, p95 and p99
  frame time, heap average and peak, time to title) in `docs/perf/raw/<date>/<version>/<config>/`.
  A small Node script (`tools/perf/summarise.mjs`) builds the tables.
- **Repeats:** each configuration runs 3 times; the tables give the median and the spread. A
  difference smaller than the spread is reported as "no measurable change".
- **Two ways to run it:**
  - in development: `./gradlew :26.2:runClient -Pbench=<config>`
  - in a real launcher instance with the production jars and the profile stacks, by dropping
    the bench jar into `mods/`. That is closer to what players run.
- **Versions:** 26.2 and 1.21.11. 1.8.9 is attempted with a legacy copy of the driver; if
  Legacy Fabric's hooks make the camera path impractical, it gets time-to-title and heap only,
  and the report says why.
- **Configurations:** vanilla settings; Boost Balanced and Max FPS; Smart Culling on/off; each
  launcher profile; glass Full, Lite and Off with the HUD on; Custom Sky on/off; Lyrics on with
  a fixed fake song (a bench-only `NowPlaying` source, so it needs no Spotify).

**2. Launch time, in two halves.**
- **Launcher:** `Launcher.launch()` gets a step timer:
  - `prepare` (split into Java, mods and files), `session`, `natives`, `buildLaunchPlan`,
    `spawn`
  - written to the structured log, and summed by the same script
- **Game:** spawn to the title screen, from the client's one log line at the first title screen
  (JVM uptime, plus Snowball's own `onInitializeClient` time). The launcher's
  `GameActivityInterpreter` already reads log lines.
- **Measured:** cold (after a reboot, or with the OS file cache flushed where possible) and warm,
  5 launches each, on 26.2 and 1.21.11, vanilla and with the Maximum FPS profile.

**3. Candidate changes, each shipped only if the numbers support it:**
- the session and natives run alongside `prepare()`
- class data sharing or the Java 25 AOT cache (Q4: a default every player sees)
- deferring parts of Snowball's own start-up, if they show up in the timer
- MoreCulling, the only candidate worth benchmarking (§4), as its release set with Cloth
  Config. It goes into a profile only with your yes (Q3), after its author is contacted (he asks
  clients to).

**4. Report:** before-and-after tables with raw numbers, the machine described (CPU, GPU, RAM,
driver; Q7), and what couldn't be measured.

### P3: Launcher redesign (Snowglass, evolved)

- **Tokens first.** `design/tokens.json` gains:
  - status colours: success, warning, danger (Q9: which warning)
  - `surface-3`
  - a radius scale (4 / 8 / 10 / 20, the Snowglass radii)
  - a spacing scale (4 / 8 / 12 / 16 / 24)
  - a type scale

  The drift test is extended to check them in the launcher's `:root`, the website's `:root`
  (only the ones it uses) and `SnowglassTokens.java`. The hard-coded hex colours in
  `styles.css` are replaced by tokens.
- **One standard for every page:**
  - buttons, inputs and selects in hover, focus-visible, disabled and loading states
  - empty and error states built from the existing `emptyState` and `errorPanel`, used
    everywhere
  - window controls and toasts brought to the same standard
- **Fastest path to playing:** already one click. Kept, with a test of it in the screenshot run
  (open the launcher, then Play is focused and enabled). Enter on Home starts the selected
  instance.
- **"Install optimisation mods" switch** in Settings, default off. The core has had this setting
  since 1.4.0 and the website tells players to use it, but the launcher never showed it (§2.2.7).
  It goes in only after P0.5's fix, since it is the door to the profile installer.
- **Navigation:** no change proposed. Any later proposal comes with before-and-after screenshots
  first.
- **`app.ts`:** pages move into `renderer/pages/*.ts` only as each page is reworked; shared
  helpers go to `renderer/ui.ts`. No framework.
- **Screenshots:**
  - `launcher/scripts/screenshot-pages.cjs` runs Electron with a stub API filled from fixtures
    (no network, no accounts, no real data)
  - it captures every page at 1280×720 and 1920×1080 into `docs/v3/screenshots/launcher/`
  - "before" shots are taken from the untouched 2.1.0 renderer first
- **Review:** an independent reviewer agent compares the before and after sets.

### P4: Mod management and Hotwire

- **Hotwire:** see `docs/research/hotwire.md` and Q2. Nothing is integrated without your yes.
- **Fixes, with tests** (§2.4):
  - **Update:** the old jar becomes `<name>.bak-update`, the new one is moved in, then the
    backup is deleted. On failure the backup is restored.
  - **Install:** a failed multi-file install removes exactly the files it added.
  - **Recovery** on instance load and before launch: leftover `*.part`, `*.part-update` and
    `*.bak-update` files are resolved. A backup without its replacement is put back; anything
    else is deleted.
  - **Running game:** enable, disable, remove, add and applying a profile refuse while the game
    runs, with the same message as install.
  - **Messages:** offline, rate-limited and server-error cases from Modrinth map to plain words.

### P5: The 2.1.0 features

- A review pass over Lyrics, Custom Sky, Hit Colour, Crystal Glow, the HUD modules and the HUD
  editor:
  - bugs
  - per-frame allocations
  - visual consistency with Snowglass (colours from tokens, the HUD inset, the font setting)
  - the frame cost from P2
- Game-test screenshots for the ones without a test.
- No behaviour changes. Each stays its own module.
- 1.8.9 Lyrics bar if Q5 is yes.

### P6: Reliability, with tests

- Keep a `.corrupt-<time>.json` copy of a damaged `accounts.json` or `settings.json` before
  defaults replace it (Q8).
- Java detection tests with spaces and non-ASCII paths, and a missing Java (the message offers
  the download).
- A launch from a non-ASCII data folder, tested on Windows by hand (a second Windows user isn't
  needed: `SNOWBALLCLIENT_LAUNCHER_HOME` points the data folder anywhere).
- Interrupted launches: kill tests at each step.
- Offline launches with the network stubbed.
- A damaged `instance.json` offers a way forward and never touches `saves/`.
- Failed self-update: existing behaviour, re-checked by its tests only.

---

## 4. Research (subagents)

- **Hotwire:** `docs/research/hotwire.md`. **Recommendation: leave it out, and don't build our
  own.**
  - **The licence forbids it.** It is PolyForm Strict 1.0.0 plus a clause that Minecraft
    clients "may not use Hotwire in any way": no shipping it, bundling it, adding it to their
    launcher, using its API, or studying it to make their own.
    - The clause names Lunar, Badlion, Feather and LabyMod as clients. Snowball, with its own
      client and its own launcher, fits the definition.
    - I read the clause myself in `LICENSE.md` on its `main` branch. This is a reading, not
      legal advice.
  - **It adds little for Snowball players.** It refuses to switch Sodium, Lithium, FerriteCore
    and ModernFix live, which are the core of every Snowball profile. It has no 1.8.9 build.
  - **It would fight the launcher** over `mod-requests.json`, Mod Profiles and the profile file
    list. That can end in two Sodium jars, which blocks launch.
  - **A clean-room hot-swapper isn't worth building.** Fabric can't unload mods, and Hotwire took
    about 1,500 commits and is still in beta, to save a restart of roughly 10–30 s.
  - The research subagent deliberately did not open Hotwire's source code, so nobody here has
    "studied" it.
- **Profile mods and candidates:** `docs/research/perf-mods.md`.
  - **The profile mods are current, because nothing is pinned, but they include betas.** On
    26.2 that breaks Visual Quality (§2.2.7).
  - Installed profile mods are never refreshed by the launcher; updates go through the mod
    browser. That is kept: silent mod updates on every launch would be a bigger change.
  - **ModernFix:** skip. It has no Fabric build for 26.2 or 1.21.11 (§2.2.8).
  - **MoreCulling:** worth benchmarking. Caveats:
    - It needs Cloth Config.
    - Its newest 26.2 beta needs the Sodium beta. The release set (Sodium 0.9.2, MoreCulling
      1.8.2, Iris 1.11.4) should work together, inferred from source history.
    - Its author asks clients to contact him first.
    - Overlap: Smart Culling skips block entities hidden by walls; MoreCulling culls block faces
      and leaves, which is different work.
  - **Enhanced Block Entities:** skip. No build for 26.2 or 1.21.11, and no release since
    January 2025.
  - **Dynamic FPS:** skip for now. In-game FPS is already covered by Background FPS Limit; what
    it adds is power and CPU use while unfocused, which this benchmark doesn't measure.
  - **1.8.9:** none of the profile mods has a Legacy Fabric build; the launcher already turns
    profiles off there.

---

## 5. Risks

1. **Auto-update ships to everyone.** Every milestone stays shippable, but nothing ships without
   you. The new defaults in Q4, Q6 and Q9 are asked first.
2. **1.8.9 compiles the shared code.** The `SpotifyCard` changes and any new state code must
   avoid modern-only APIs. `-p legacy build` runs at every milestone.
3. **Benchmark noise.** One machine, a desktop that does other things, and an OBS graphics hook
   seen in an earlier session (PROGRESS.md, M2). Mitigation:
   - 3 runs per configuration, medians and spread
   - background apps closed where I can
   - anything inside the noise reported as "no measurable change"
4. **The bench mod must never ship.** It is its own source set and jar; `buildAndCollect` and the
   launcher's `extraResources` never see it. A check in the build fails if it appears in
   `build/libs/launcher/`.
5. **PowerShell stdin protocol.** Windows PowerShell 5.1 reading stdin while looping is the
   least-tested part of P1. The fallback is today's media keys, so a failure there is no worse
   than 2.1.0.
6. **Concurrent folder writers.** Any Hotwire-like feature must not race the launcher on `mods/`
   (see the research).
7. **Launcher screenshots with a stub API** can differ from the real app wherever a page reads
   live data. One real-app screenshot per page is taken by hand as a cross-check.
8. **Game tests need the desktop** for about 12 minutes per milestone. The 1.21.11
   network-synchronizer flake is retried once and reported.

---

## 6. Questions for you

Each has my recommendation first.

1. **Spotify volume and device through the Web API?** **No.** Development mode is limited to
   five allowlisted users, extended access is for organisations only, and it would add an OAuth
   sign-in (§2.1).
2. **Hotwire:** **leave it out**, and don't build our own (§4: its licence bars clients like
   Snowball). If you want the convenience it offers, a later, separate task could add "apply and
   restart": the game saves its mod choices and quits, and the launcher applies them and starts
   it again. That is not in this plan.
3. **Profile mods:**
   - **MoreCulling** is benchmarked and proposed with numbers; it goes in only with your yes.
   - **Maximum FPS** has been identical to FPS Boost since ModernFix lost Fabric support. Keep
     the launcher profile and reword its description to say what it actually does? **Yes,
     reword.** Removing or merging it would remove a choice players see.
4. **JVM flags (class data sharing / AOT cache) as a default for every launch:** only if the
   launch-time numbers show a clear gain with no FPS or memory regression. I'll show you the
   numbers before turning it on.
5. **Lyrics bar on 1.8.9:** **yes**, the bar only. Floating words, Custom Sky, Hit Colour effects
   and Crystal Glow stay modern-only.
6. **Spotify card when Spotify is closed:** show a quiet one-line "Spotify isn't running" card by
   default (today the card disappears)? **Yes**, with a setting to hide it. This changes what
   every Spotify HUD user sees.
7. **Benchmark machine details** (CPU, GPU, RAM, driver version) recorded in `docs/perf/`, which
   is public? **Yes.** Results mean little without them.
8. **Damaged `accounts.json` / `settings.json`:** keep a `.corrupt-<time>` copy before defaults
   replace it? **Yes.** It touches only file handling, not sign-in or tokens, but it is next to
   rule 8, so I'm asking.
9. **One warning colour for launcher and game:** the launcher uses `#FFD166` and Snowglass in game
   `#FFC857`. **Use Snowglass's `#FFC857`, `#5BE49B` and `#FF6B6B` everywhere** (a small visible
   change in the launcher).
10. **The Sodium/Iris fix (P0.5):** do it first, as its own commit, so you can ship it as a 2.1.1
    on its own if you want? **Yes.** Releasing stays yours.

**Asked after approval (P6, found while testing offline mode):**

11. **Playing with no internet when the saved session has run out.**
    - A Microsoft account's Minecraft session lasts about a day. Once it has run out, Play has to
      refresh it with Microsoft (`AuthManager.session`).
    - With no internet that fails, and the launch stops, so even singleplayer is blocked.
    - Should the launcher start the game anyway in that one case? It would use the account's saved
      name and UUID, and say "No internet: singleplayer and LAN work, servers won't".
    - **Recommended: yes.** It changes sign-in behaviour (rule 8), so I haven't done it.

---

## 7. What I will not do

- Rewrite the launcher in Rust, Tauri or anything else (launch time is measured instead).
- Add a page or a setting without real behaviour, or draw a control that can't be used.
- Touch payments, the server, sign-in and tokens beyond Q8, code signing, or the update channel.
- Push, tag, publish or change the website.

