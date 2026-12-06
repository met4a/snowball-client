# Snowball 3.0 progress

Read this first in any new session, then `PLAN.md`. Branch: `claude/v3-audit-5b5569` (a git
worktree under `.claude/worktrees/v3-audit-5b5569`, not pushed).

## Approved 2026-12-06

The user approved `PLAN.md` with the recommended answers to all ten questions (§6). In short:
- no Spotify Web API, and no Hotwire
- MoreCulling, C2ME and Async Particles are benchmarked, then proposed with numbers
- Maximum FPS is reworded, not removed
- JVM flags only with numbers
- the Lyrics bar on 1.8.9
- a "Spotify isn't running" card by default, with a setting to hide it
- machine details go in `docs/perf/`
- `.corrupt-<time>` copies of a damaged `accounts.json` or `settings.json`
- Snowglass status colours in the launcher
- P0.5 first

Asked mid-way, also 2026-12-06: "add OneClient's FPS boost and fix major bugs". OneClient's
boost is a bundle of mods (PLAN.md, top), handled as benchmark candidates. The major bugs are the
ones in PLAN.md §2.

## P0.5: the Sodium/Iris fix

### What changed (launcher only)

- `resolveProfile` picks versions with the mod browser's `pickVersion`: the newest release, or
  the newest beta when there is no release (`PerformanceProfiles.ts`).
- The Mods page's update check (`Modrinth.latestVersions`) sends `version_types: ["release"]` for
  mods installed as a release. Mods on a beta or alpha are asked without a filter.
  `InstalledProject` has a new `versionType`.
- `ModManager` reads each Fabric mod's `breaks` table. `analyze` reports an enabled mod whose
  `breaks` matches another enabled mod's version as an error (`code: 'breaks'`), on Fabric and
  Quilt instances.
  - Only versions that start with a digit are compared, so a version Fabric compares as plain
    text never blocks a launch here.
- `Launcher.prepare` repairs a `breaks` clash that involves files a performance profile
  installed: it installs the profile again (`repairProfileClash`). This only happens when
  `performance.installMods` is on.
- The Maximum FPS description says that ModernFix has no build for 1.21.11 or 26.2.

### Verified

- `npm test`: 25 files, 202 tests pass (6 new). `npm run typecheck`: passes.
- **The bug, in the real game:** `:26.2:runClientGameTest -PcompatMods.26.2=<Sodium
  0.9.4-beta.1 + Iris 1.11.4>`.
  - Fabric refused to start: "Incompatible mods found! … Sodium 0.9.4-beta.1+mc26.2 is
    incompatible with version 1.11.4 or earlier of mod 'Iris'".
  - The process then waited on Fabric's error window, so the run timed out after 10 minutes.
    Afterwards, only the Gradle daemon was left running.
- **The fixed pair:** Sodium 0.9.2 + Iris 1.11.4, same command with `-Ponly=menu`. All 57 mods
  load and the menu test passes.
- **The live API:** `version_files/update` for the Sodium 0.9.2 hash answers `0.9.4-beta.1`
  without a filter, and `0.9.2` with `version_types: ["release"]`.
- The jars came from Modrinth's CDN, SHA-1 checked, into the session scratchpad. They are not in
  the repo.
- Milestone builds and game tests: see the P0.5 commit message.

### Not done or not verified

- The pre-launch `breaks` message hasn't been seen in the launcher's window. It goes through the
  existing `LaunchBlockedError` path, which shows its messages.
- Other `breaks` forms: nested jar-in-jar mods and `provides` ids aren't checked, only top-level
  mod ids.

## Baseline, verified 2026-12-06 on `4c03566` (2.1.0)

- `cd client; ./gradlew build`: 272 unit tests per version (26.2, 1.21.11), 0 failures, 1 skipped
  (`SkinLibraryTest`).
- `./gradlew -p legacy build`: passes.
- `cd launcher; npm test`: 24 files, 196 tests pass. `npm run typecheck`: passes.

## Next

1. P1 Spotify (`PLAN.md` §3). The first step is the watcher's process factory and its tests, then
   the stdin command protocol.

## Hand-over (usage limit reached mid-P1 design, 2026-12-06)

- P0.5 is committed. Its full milestone run passed after the commit (2026-12-06): `build buildAndCollect`,
  `-p legacy build`, `:26.2:runClientGameTest` (8m 1s) and `:1.21.11:runClientGameTest` (7m 53s), all
  exit 0, no network-synchronizer flake. No screens changed, so no new screenshots.
- P1 has no code yet. Design decided while reading:
  - PowerShell 5.1 can read stdin without blocking: `New-Object IO.StreamReader([Console]::OpenStandardInput())`
    + `ReadLineAsync()`, checked with `IsCompleted` in the loop; EOF (`$null`) means the game closed
    the pipe, so exit. Tested on this machine.
  - Commands P/N/B call the Spotify session's `TryTogglePlayPauseAsync`/`TrySkipNextAsync`/
    `TrySkipPreviousAsync`, falling back to `SendKeys` media keys inside the watcher. Loop sleeps in
    100 ms steps so commands are answered at once; the session is still polled every second.
  - Java: a `Spawner` for the watcher (tests), `watcher` volatile, lines read only while
    `process == watcher`, restart with back-off 2 s doubling to 60 s, 3 deaths inside 10 s with no
    line heard sets `problem`. A failed start also backs off (today it retries every tick).
  - `Status` NOT_RUNNING/IDLE/PLAYING/PAUSED/UNAVAILABLE + `problem()`; macOS `-1743` from
    osascript's stderr means Automation permission; a missing `dbus-send` is UNAVAILABLE.
  - `SpotifyCard.Style` keeps its 3-argument constructor (the existing test uses it) and gains
    `showClosed` and `buttons`. Card: title + state icon, "artist · album", then
    [buttons or elapsed][bar][total].
  - HUD clicks while chat is open: a new left-click inject in the existing `ChatScreenMixin`, and a
    HUD-to-local point method on `HudModule` (inverse of its translate/rotate/scale).
  - Settings strip: `ModuleSettingsView` gets a taller header for module id `spotify`
    (`HEADER_H` → `headerH()`), drawing `SpotifyCard` with buttons; shared, so 1.8.9 gets it.
  - New `show_closed` setting needs no migration: missing keys load their defaults
    (`ModuleManager.loadState`); check that before relying on it.
- Spotify desktop is installed on this machine but was not running. Ask the user before opening
  it and playing music on their account for the by-hand checks.
