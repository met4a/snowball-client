# Overhaul progress

Branch `overhaul/perf-and-menu`, local only, never pushed. Based on released 2.2.0 (merged in `c076693`). Upstream clones are in `../upstream/`, benchmark files outside the repo in `../snowball-bench/`.

## Done
- **Phase 0**: `00-recon.md`, reading notes in `notes/`.
- **Phase 1**: scene benchmark (`client/src/scenebench/`, `tools/perf/scene_bench.py`, `analyse_scenes.py`), world, protocol in `01-benchmark.md`. Build and tests passed on the untouched tree plus harness: 289 tests each on 26.2 and 1.21.11, 222 launcher tests, 1.8.9 builds.
- **Phase 2**: `02-upstream.md`, `02-licences.md`, `THIRD_PARTY_NOTICES.md`, `mod-manifest.json`.
- **Phase 3**: `03-plan.md`, except the Vulkan decision, which waits for the baseline.

## Running
- Baseline: 4 configurations x 5 runs at render distance 12 into `../snowball-bench/baseline-rd12`, then terrain and flight at 32 into `baseline-rd32`. Started 2026-12-20 23:51.

### Runs to repeat before any number is used
| Run | Why |
|---|---|
| `baseline-rd12/profile-gl/run1` | Contaminated by me: a whole-disk file search ran from about 00:04 to 00:06 on 21 December, during the run |
| `baseline-rd12/release-vk/run1` | The harness flagged user input |

Also repeat anything else flagged INPUT, UNFOCUSED or ERROR.

## Written, not yet compiled or measured
Phase 4 code, 26.2 first. Gate: `perf/Optimization`, `perf/OptimizationPlugin`, `snowballclient.perf.mixins.json`.
- `text-layout`: remembered text lines, layouts, widths; glyphs drawn in batches
- `particle-light`: light once per tick, last layer remembered
- `item-refresh`: animated interface items redrawn once per screen refresh
- `framebuffers`: fewer framebuffer switches, no double clear

Wired (`fabric.mod.json`, tick counter, `EngineTweaks` switches) with unit tests.

Phase 5 code: the new main menu. `gui/TitleMenuView`, `gui/title/*`, `ui/Target`, `ui/PlayerScene`, `platform/TitlePlayer`, `OwnSkin`, `RealmsNotices`, `TargetWidget`.

## Scope, as the user set it on 2026-12-21
**"I want these to be for all versions and built in."** So:
- The speed changes and the new menu go into 26.2, 1.21.11 and 1.8.9, not only 26.2. This replaces the earlier decisions to leave 1.8.9 out and to let it keep its old menu. One shared `gui/TitleMenuView` serves all three.
- All of it is in Snowball's own jar. Sodium, Entity Culling and the other mods stay unmodified downloads by the launcher (licences, and the brief's own rule).
- Each version gets its own profile and its own measurements. A change that does not exist there, or does not help there, is reported as such.
- The launcher's work is mod versions and Java settings. Its look stays out of scope.

## Decisions
- Order: 26.2, then 1.21.11, then 1.8.9.
- The render distance 32 baseline is not run on its own: old and new are measured together, interleaved, in the final round.
- Baseline is the released 2.2.0 jar, not a dev build.
- Clean room: the main thread never opens Polydium's source.
- Render distance 12 for all scenes, 32 for terrain and flight only.
- GPU time comes from the engine's own timestamps instead of PresentMon.
- JVM flags and first-run defaults are measured separately from code.
- New menu: recent servers are remembered from now on in `config/snowballclient/recent-servers.json`; until there are any, the saved server list is offered. Menu frame cap: the monitor's refresh rate, never above the player's own limit.
- The demo now gets Snowball's menu too (it used to fall back to Minecraft's).

## Traps
- `./gradlew :26.2:runClientGameTest` overwrites `docs/ui-revamp/screenshots/` and `docs/v3/screenshots/`. The user has about 106 uncommitted screenshots there. Run game tests in a separate worktree, never here. Stage by path only.
- While a benchmark runs: no Gradle, no tests, no agents, no searches outside the repo.
- Don't rebuild the harness jar while a benchmark runs: the runner picks the newest jar in `client/build/scenebench/`.

## Numbers
None final. From JFR profiles (not results): every scene is limited by the CPU, not the GPU.
