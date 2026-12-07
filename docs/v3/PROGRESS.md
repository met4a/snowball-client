# Snowball 3.0 progress

Read this first in any new session, then `PLAN.md`. Branch: `claude/v3-audit-5b5569` (a git
worktree under `.claude/worktrees/v3-audit-5b5569`), merged into `main` and released as 2.2.0.

## Released: Snowball Client 2.2.0 (2026-12-07)

**Released with the user's go-ahead:** asked "launch the update", they chose "Release as 2.2.0".
- **Version:** `a522251` bumps the client and launcher to 2.2.0 and turns "Unreleased" into 2.2.0 in
  `CHANGELOG.md`. `main` was fast-forwarded to it and tagged `2.2.0`.
- **Windows:** built on this PC with `npm run dist`: typecheck, 222 launcher tests, and every game
  test on 1.21.11 and 26.2. The installer carries the 2.2.0 jars for 1.8.9, 1.21.11 and 26.2.
- **macOS:** the tag's workflow built the app ("package" passed). Its smoke launch failed on
  1.21.11 because `scripts/smoke-launch.mjs` had no `launchSession` (the script is not shipped).
  Fixed in `0c9b7fb`, checked on Windows, then rerun: 1.21.11 starts on both Macs. 1.8.9 on Apple
  Silicon ("Could not create pixel format") and 26.2 on Intel fail as they did for 2.1.0.
- **Published** as the latest release on met4a/snowball-website, with `latest.yml`,
  `latest-mac.yml`, both checksum files and every installer. The `latest.yml` the updater reads
  says 2.2.0, so installed launchers update themselves.
- **Website:** the downloads, checksums and macOS beta point at 2.2.0 (`57c4530` here, `a51b20f`
  on snowball-website, live on snowball.krakensmp.xyz), asked for after the release.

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
- Milestone checks, run after the commit: `build buildAndCollect`, `-p legacy build`,
  `:26.2:runClientGameTest` (8m 1s) and `:1.21.11:runClientGameTest` (7m 53s), all passing, with
  no network-synchronizer flake. No screens changed, so there are no new screenshots.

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

## P1: Spotify

### What changed

- **`NowPlaying`** (shared with 1.8.9):
  - `Status`: NOT_RUNNING, IDLE, PLAYING, PAUSED or UNAVAILABLE, with `problem()` (the reason in
    words) and `answered()`.
  - Windows watcher health. A dead watcher is noticed in `tick` and started again after 2 s, then
    4 s, and so on up to 60 s. Three stops within 10 s without a line set the PowerShell problem
    (and it keeps trying). A watcher that speaks resets the wait. A failed start backs off too:
    2.1.0 retried every tick.
  - Lines are read only from the current watcher (`process == watcher`).
  - **Commands on Windows go to the watcher's stdin** (P/N/B). The script reads them with a
    non-blocking `StreamReader.ReadLineAsync` and calls the Spotify session's
    `TryTogglePlayPauseAsync`, `TrySkipNextAsync` or `TrySkipPreviousAsync`. The media key is the
    fallback only when there's no Spotify session or no watcher. The loop waits in 100 ms steps, so
    a command is answered at once.
  - The script exits when its input closes (EOF). The game closes the input when it stops the
    watcher, and the pipe closes if the game dies. Its game-PID check is kept as well.
  - macOS: osascript's stderr is read on failure. `-1743` / "Not authorized to send Apple events"
    gives the Automation-permission problem; a missing osascript or `dbus-send` is a problem too.
  - `startFixed(...)`: a reader that always says the same thing, for game tests and the coming
    benchmark. It starts no process.
- **`SpotifyCard`** (shared):
  - `Model` (playback, status, problem, answered).
  - "artist · album" line, a playing mark (three moving bars) or a pause sign, and a row with the
    time played, the bar and the length.
  - With `buttons`: previous / play-pause / next in place of the time played.
  - A one-line card for closed and unreadable, which wraps to two lines so a reason is never cut
    off.
  - `Style` keeps its 3-argument constructor; the old `width`/`height`/`draw` signatures still
    work.
- **Spotify HUD** (26.2, 1.21.11):
  - New setting "When Spotify is closed" (`show_closed`, default on). It needs no migration:
    missing keys keep their defaults.
  - Buttons while chat is open, with hover.
  - Clicks go through a new left-click inject in `ChatScreenMixin` and `HudModule.localPoint`
    (the inverse of the HUD's move, turn and scale).
  - Hover position comes from `ScreenEvents.afterExtract` on the chat screen.
  - `ModuleRegistry.SPOTIFY`.
- **1.8.9 Spotify HUD:** the same states and setting. No buttons on the HUD, because 1.8.9 has no
  chat click hook here; they are on the settings page.
- **Spotify settings page** (`ModuleSettingsView`, shared): a now-playing strip at the top with
  the buttons. The page ticks the reader itself, so it works with the HUD off.
- **Game test** `SnowballSpotifyGameTest` (`-Ponly=spotify`): every card state from a fixed
  reader, chat buttons with a real click through `SpotifyHud.click`, and the settings strip.
  Screenshots go to `docs/v3/screenshots/<version>/` (new `snowball.v3screenshots` property).

### Verified

- Unit tests: 285 per version (26.2 and 1.21.11), 0 failures, 1 skipped (`SkinLibraryTest`).
  The existing `MediaSessionTest` (5) and `NowPlayingTest` (10) pass unchanged.
  - New `SpotifyReaderTest` (9) covers: restart with a growing wait and never two watchers; a
    working watcher clearing the problem; the idle stop and the game stop; commands to stdin with
    the media-key fallback only without a watcher; stale lines; status mapping; macOS permission
    and a missing program; the script's command reading; **Lyrics driving the reader with the
    Spotify HUD off**.
  - New `SpotifyCardTest` (4): states, wrapping, the album line, button positions.
- `-p legacy build`: passes.
- **The real watcher script** (extracted from the source) in Windows PowerShell 5.1 on this
  machine: it parses, prints `N:` each second with Spotify closed, ignores an unknown command, and
  exits 0 when its input closes.
- **Full game-test suites, 2026-12-06:** 26.2 passes (8m 22s) and 1.21.11 passes (8m 10s): every
  test, the new Spotify one included, with no network-synchronizer flake.
  - The first full run failed only in the Spotify test: the Custom Sky test leaves Client HUD (the
    switch for the whole HUD) off. The Spotify test now turns the HUD on and puts it back
    afterwards.
- **Independent review** (a subagent, of the screenshots):
  - Six of eight shots failed, because the test had put the card on top of Keystrokes. Fixed:
    Keystrokes is off while the card is photographed, and the card is at X 0, in line with the
    pills.
  - Design fixes from it, all done:
    - The paused mark is the bars standing still, not a pause sign (that looks like a button).
    - The subtitle is always quiet; it had a blue tint when paused or empty.
    - The small card is 14 tall like the pills, with the headline in the main colour and the
      reason on its own quieter line.
    - The settings strip lines up with the rows and is centred in its room.
    - The previous icon mirrors next.
- After the fixes, `-Ponly=spotify` passes on 26.2 and 1.21.11, and both versions' shots match. I
  looked at every shot in `docs/v3/screenshots/<version>/`. The full suites were not re-run after
  these drawing-only changes.
- **Found, not changed:** at their default positions, the Spotify card and Keystrokes overlap: the
  CPS tiles cover the card (`spotify_default_position_with_keystrokes.png`). Both defaults are from
  before this work; moving one is a default every new player sees, so it goes to the user.

### Not verified

- **With Spotify actually playing:** a track change, pause and resume, a song without a cover,
  closing and reopening Spotify, restarting the game, and that play/pause reaches Spotify through
  its session. Spotify is installed here but wasn't running; this waits for the user's OK to open
  it on their account.
- macOS and Linux: unit tests only (no machine).
- The click through the real mouse path. The game test calls `SpotifyHud.click` with GUI
  coordinates; the `ChatScreenMixin` inject itself is only exercised by compiling and loading.

## Committed: P4 and P6 launcher reliability (`2a28548`)

Mod update rollback, failed-install clean-up, interrupted-change recovery, running-game guards,
plain Modrinth errors, damaged-file copies, and the Java detection tests and case fix. On the
commit's own tree, exported and tested: 212 launcher tests pass and typecheck is clean.

## Committed: P2 measuring (`58eed9a`)

- **The FPS benchmark** is a development-only mod (`client/src/bench`), run by
  `tools/perf/run-bench.mjs`. The method is in `docs/perf/README.md`, and the results with every
  table in `docs/perf/results.md`. Raw files are under `docs/perf/raw/`, the frame files gzipped.
- **Results on this PC:**
  - **26.2:** FPS BOOST Maximum FPS +11.9% (1% low +24%), and Custom Sky +1.7%. Glass, HUD, Smart
    Culling and Balanced: no measurable change (each under 0.01 ms a frame).
  - **1.21.11:** no setting changes the frame rate measurably.
  - **Launch:** the launcher's part is 0.15–0.2 s and Snowball Client's start-up 0.08–0.16 s, of a
    12.6–15.6 s launch. The Maximum FPS profile's mods add 0.7–0.9 s.
  - **So nothing in Snowball changes for speed:** the numbers support no change.
- **Found and fixed while running it:**
  - **Both versions shared one game folder.** 1.21.11 then sat all night on the error screen for
    26.2's world. Each version now has its own folder, and a run that can't reach its world in 5
    minutes stops.
  - **The first runs of each session were much slower,** whatever the setting: 11 runs, likely
    window focus while someone was using the PC. They're kept apart in `docs/perf/raw/excluded/`
    with the reason. The benchmark now counts the frames drawn while its window isn't in front.
  - **The launch script waited forever** on Minecraft's first-launch accessibility screen. It now
    answers it in advance, and closes the game if it gives up.
- **Not measured:**
  - 1.8.9 (the benchmark mod needs the modern Fabric API).
  - The candidate mods and the profiles' own mods.
  - Cold launches and Java start-up flags.
  - 1.21.11's default, glass Lite, glass Off, HUD off and culling off have two clean runs
    each, not three.

## Committed: P3 launcher (`1050b04`)

- **Look:**
  - Status colours in the design tokens, checked by the drift test.
  - The Snowball scene behind the launcher (`appearance.scene`, default on).
  - Glass panels, buttons and fields.
- **States:** a dark band behind page titles, one empty-list style, spinners on busy buttons, and
  Enter on Home plays.
- **Pages:**
  - Wider instance cards; a broken instance explains itself.
  - An "Install optimisation mods" switch, and Settings split into cards.
- **Screenshots:** `docs/v3/screenshots/launcher/before` (2.1.0) and `after`, at 1280×720 and
  1920×1080.
- **Independent reviews of the after set:**
  - First review: 9 of 16 passed. Mostly the scene's sun as a grey square, and low contrast on
    the scene.
  - Second review: 14 of 16 passed.
    - **The two failures, now fixed:** Home at 1920, where the empty Output left the columns
      uneven, and Java at 1920, where the memory tiles were narrow.
    - **Its smaller points, also done:** glass fields, page titles at one height, Settings cards,
      and a warm sun. `scripts/make-scene.py` makes `scene.jpg`.
  - The fixes were re-photographed and checked by eye. There was no third review.

## Committed: P5 1.8.9 Lyrics bar (`4f267b7`)

- **What changed:**
  - The bar's drawing is shared (`lyrics/LyricsBar`).
  - 1.8.9 gets the Lyrics module, off by default, without the floating words or the title card.
- **Not run in game on 1.8.9:** there are no automated 1.8.9 game tests.
- **The rest of P5 wasn't done:** a review of the 2.1.0 features (Custom Sky, Hit Colour, Crystal
  Glow, HUD, the HUD editor).

## Final checks, December 7, 2026 (before the P2, P3 and P5 commits)

| Check | Result |
|---|---|
| `build buildAndCollect` | passes |
| `-p legacy build` | passes |
| `:26.2:runClientGameTest` | passes (8 m 17 s) |
| `:1.21.11:runClientGameTest` | passes (8 m 4 s) |
| Launcher, P2's own tree | 214 tests pass, typecheck clean |
| Launcher, P3's tree | 218 tests pass, typecheck clean |

## December 7, 2026, second round (asked for after the P2, P3 and P5 commits)

The user asked for: acting on the recommendations for the open questions, a slot-style Armor HUD
that can also run down the side, "Snowball Utils" from BactroMod turned on by default, a smoother
snowball on the loading screen, and a fix for the launcher's sidebar.

- **Armor HUD (all three versions):** a Layout setting, List (the default, unchanged), Slots
  vertical and Slots horizontal. Each slot is framed, with the durability bar under the item, Minecraft's
  own empty-slot outline where a piece is missing (1.8.9: an empty frame, as 1.8.9 has no sprite
  drawing in Snowball yet), and a red frame and !!! below "Warn below" (10% by default).
- **Snowball Utils (1.21.11 and 26.2), on by default:** written for Snowball from BactroMod's
  feature list (LGPL-3.0); none of its code is used, and the class credits it.
  - On: Map while rowing, Shield during Riptide, Steady night vision.
  - At the game's own values until changed: Shield height (100%), Held item size (100%).
  - Off: F3+F4 without operator. With it on, a non-operator pressing F3+F4 gets a switcher whose
    change the server refuses, where today they get a clear "no permission" line.
  - **Left out, as advantages:** BactroMod's removal of water, lava, powder snow, blindness and
    darkness fog, and of the carved pumpkin overlay. Also left out: its atmospheric and
    render-distance fog removal (not needed for the fixes), brightness boost (Fullbright exists),
    fire offset (Low Fire exists), and its settings button.
  - Not on 1.8.9: none of these exist there (no shields, Riptide or F3+F4 switcher).
- **Loading screen:** the snowball and its dimples are drawn in screen pixels with soft edges
  (`GuiDraw.smoothCircle`), instead of rows of whole GUI units.
- **Launcher sidebar:** 88 px instead of 76, labels at 0.04em letter spacing, so INSTANCES fits
  inside its highlight.
- **Q11, offline play (approved now):** `AuthManager.launchSession`. When renewing an expired
  Microsoft session fails with a network error, the launch goes on as the account's saved name and
  UUID with no token, and the activity log says singleplayer and LAN work, servers won't. A refused
  sign-in still stops the launch. The saved sign-in is kept. Skins and anything else that needs a
  real session still use `session()`.
- **Q2, Spotify and Keystrokes:** Spotify's default moved from (0, 0.62) to (0, 0.83). Saved
  positions don't change, as every setting is saved. The Spotify game test now fails if the two
  overlap at their defaults.

### Verified

- `./gradlew build`: 289 unit tests per version, 0 failures (`GuiDrawTest` new).
- `./gradlew -p legacy build`: passes.
- Launcher: 222 tests pass (4 new in `session.test.ts`), typecheck clean.
- `:26.2:runClientGameTest -Ponly=utils,menu,spotify`: passes. The new `SnowballUtilsGameTest`
  checks:
  - **Slot layouts:** the column is a column, the row is a row, and the warning shows only when on
    (855 red pixels against 9).
  - **Night vision:** stays at 1.0 in its last seconds, against a low of 0.41 without the setting.
  - **Map while rowing:** the map hand stays at height 1.0 while rowing, against 0.0 without the
    setting.
  - **Shield height, item size and Riptide:** each changes the picture well beyond the noise.
  - **F3+F4 without operator:** refused by default, opens with the option, and the server kept
    the player in survival.
- I looked at every new shot (`docs/v3/screenshots/26.2/armor_hud_*`, `utils_*`), the loading
  screen and the launcher sidebar.
- **Full game test runs, both versions:** every test before the new one passed (1.21.11 in 8 m 49 s,
  26.2 in 8 m 53 s). The new one then failed its Armor HUD part: the Sky test leaves Snowball's HUD
  switched off, so nothing was drawn. It now switches the HUD on for its pictures and puts it back.
  After that fix, `-Ponly=sky,utils` passes on both, with Sky first. The full suites weren't run
  again.

### Not verified

- **1.8.9's slot layouts in game:** there are no automated 1.8.9 game tests.
- **The loading screen at full opacity:** the test's shot is taken during a reload's fade-in, at
  about 40% opacity.
- **The offline launch with a real Microsoft account and the network actually off.** It's tested
  with a stubbed network.

## Open questions for the user

1. ~~**Q11, offline play**~~ Done in the second round.
2. ~~**Spotify and Keystrokes overlap**~~ Done in the second round.
3. **The Snowball scene is on by default** for every player. Recommended and kept: on.
4. **Candidate mods:** benchmark ModernFix, MoreCulling, EBE, Dynamic FPS, C2ME and Async
   Particles? That's about 10 minutes per mod per version, with the PC left alone, and they'd
   download from Modrinth.
5. **Re-run 1.21.11's five two-run configurations** for a third clean run each? About 17 minutes.
6. **Does P0.5 ship as 2.1.1?** Recommended: yes. Releasing is the user's; nothing is tagged.
