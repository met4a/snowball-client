# Overhaul progress

Branch `overhaul/perf-and-menu`, local only, never pushed. Based on released 2.2.0 (merged in `c076693`). Upstream clones are in `../upstream/`, benchmark files outside the repo in `../snowball-bench/`.

## Done
- **Phase 0**: `00-recon.md`, reading notes in `notes/`.
- **Phase 1**: scene benchmark (`client/src/scenebench/`, `tools/perf/scene_bench.py`, `analyse_scenes.py`), world, protocol in `01-benchmark.md`. Build and tests passed on the untouched tree plus harness: 289 tests each on 26.2 and 1.21.11, 222 launcher tests, 1.8.9 builds.
- **Phase 2**: `02-upstream.md`, `02-licences.md`, `THIRD_PARTY_NOTICES.md`, `mod-manifest.json`.
- **Phase 3**: `03-plan.md`, except the Vulkan decision, which waits for the baseline.

## Running
- Next: full build and tests, fresh jars into `../snowball-bench/client/`, then the final batch (`final.sh` in the scratchpad; setups `data/configs-final*.json`, `configs-menu-720p*.json`), at the protocol's 60 s warm-up, 10 s settle, 20 s measured, five interleaved launches. About 18 h, in this order: 720p menu shots; start-up and reload (5 cold, 5 warm); 1.8.9 with 5 setups (plain, old, new, all changes off, text-layout off); 1.21.11 with 8 (adds all changes off); 26.2 with 16 (adds all changes off); 26.2 at render distance 32.

## Committed
- `44c26b4` new main menu on all three versions. `36d6f76` launcher installs the Sodium that Iris was built for.
- `be81fca` to `b072505`: the 26.2 engine changes, one commit each, numbers in each message; their 1.21.11 ports are in the same commits.
- `02322c9`, `673b9ec`, `08e4f9e`: the three 1.8.9 changes. `e9adbc0` benchmark on 1.21.11 and 1.8.9.
- `1d59858`, `f95fefa`, `67fdaa8`: raw A/B data for 26.2, 1.8.9, 1.21.11.
- `8c8a382`, `c51ad80`, `e20e280`: the review's 1.8.9 fixes (text style and colour, sign text on font change, menu skin retry). `9a079e8`: bench text check, 1.8.9 start-up and reload, `gl_query_ns`, side-by-side tables.
- Every commit from `be81fca` to `08e4f9e` compiles on its own on all three versions (checked in a separate worktree). Full build and tests at `67fdaa8`: 26.2 320 tests, 1.21.11 320, 0 failures, 1 skipped each (as before); 1.8.9 builds.

## Results so far (quick A/B: 3 launches a side, 30 s warm-up, 12 s measured, OpenGL, render distance 12)
Every change is kept on every version it exists on. Tables in `data/ab-code-*.md`.

| Version | Change | Biggest gains |
|---|---|---|
| 26.2 | text-layout | hud +9.9%, inventory +10.3%, blockentities +12.0% |
| 26.2 | particle-light | particles +34.7%, entities +15.1% |
| 26.2 | item-refresh | hud +17.6%, inventory +14.4% |
| 26.2 | framebuffers | terrain +13.4%, every scene +7 to 13% |
| 26.2 | pass-switches | Snowball alone: hud +19.2%, flight +12.8%, terrain +11.6% |
| 26.2 | Smart Culling steps aside | entities +6.5%, blockentities +4.3% |
| 26.2 | all, Snowball alone | particles +39.9%, hud +26.6%, terrain +16.2%, flight +16.0% |
| 1.21.11 | text-layout | blockentities +9.5% (1% low +24%), hud +5.0% |
| 1.21.11 | particle-light | particles +21.8% |
| 1.21.11 | item-refresh | hud +13.0%, inventory +9.7% |
| 1.21.11 | framebuffers | terrain +8.1%; alone: terrain +7.4%, hud +7.2% |
| 1.21.11 | pass-switches | alone: hud +14.5%, terrain +11.1%, particles +11.2% |
| 1.21.11 | all, Snowball alone | particles +46.1%, hud +34.9%, terrain +15.0%, flight +12.4% |
| 1.8.9 | text-layout | blockentities +7.7%, inventory +2.8% |
| 1.8.9 | sign-text | blockentities +9.8%, 1% low +22.9%, garbage 2143 -> 291 KB a frame |
| 1.8.9 | particle-light | particles +31.5% |
| 1.8.9 | ~~error-checks~~ | dropped: uncapped menu +8.8%, signs -1.6%, the rest noise |
| 1.8.9 | all vs 2.2.0 | particles +26.0%, blockentities +15.0%, others level |

## Findings this session
- **Review (10:00, read-only, whole diff since `c076693`)**: six findings, all in 1.8.9, none in 26.2 or 1.21.11. Fixed in `8c8a382`, `c51ad80`, `e20e280`; data in `data/review-fixes-1.8.9.md`:
  1. Recorded text started each layer with no style, but the game resets bold and italic once per call, so a style left on by the shadow pass carries into the main pass, and the last colour code carries into the next wrapped line. Lines are now kept apart by their starting style and leave the game's style and colour behind. A new bench scene, `textcheck`, draws 11 test lines from lists and then by the game and counts differing pixels: pre-fix jar 1,251 pixels in 5 lines (widths 38 vs 44, 112 vs 123, 133 vs 130), fixed jar 0.
  2. Sign text relied on text-layout's hooks to notice a font change; it has its own now (`FontChangeMixin`, part of sign-text).
  3. Colour codes after a dotted capital I: read the way the game reads them (lower-cased in English), covered by the text check.
  4. The menu skin retry found the failed download still registered and called it ready; a retry now forgets downloads that never answered (`TextureManagerAccessor`).
  5. Skin results now reach the menu through the render thread; an answer to an earlier attempt is dropped.
  6. A per-line `glGetInteger(GL_LIST_INDEX)` guard was tried and **removed**: it cost 31% in the sign scene (fixed jar 141 FPS against 193 without it). Every `glGet` waits for the driver to catch up. The check stays where a line is recorded (once per line). Risk left: a mod that records text into its own display list would keep a call to ours; documented, and the kill switch covers it.
- **1.8.9 runs much faster now than in this morning's A/B**, with the same driver (621.01), Java and jars, no input, the same machine load before each launch and the same start-up time. Signs with text-layout off: 130 FPS at 07:00, 205 at 10:40; HUD 370 then, 436 now. In this state text-layout *loses* (pre-fix jar: signs -6%, HUD -4%, 2 launches a side, no overlap), where in the morning it gained 8%. The System event log has one entry since 04:30, so no driver reset or update explains it. From 10:52 on, 1.8.9 was back to the morning's speeds (signs 121 / 135 / 146 for all off / text-layout off / all on, against 120 / 130 / 140 then), and 26.2 matched its morning numbers (terrain 868 to 996, HUD 535 to 674). So the fast state came and went; it fits a driver that switches OpenGL onto its own thread (cheap immediate mode, slow queries). Every run now records `gl_query_ns`, and the final batch measures 1.8.9 with all changes off and with text-layout off, so text-layout is decided from the same runs as everything else.
- The harness's cold start works: an unbuffered open drops a file from the Windows file cache (104 MB: 30 to 36 ms cached, 56 to 59 ms after the drop).
- 1.21.11 game tests, all: pass (9 min 32 s), menu toggle and every menu target included.
- **The menu's one slow frame is a garbage collection, not menu code.** JFR: G1's first young collection after start-up (gcId 16, about 26 ms; it copies block shapes, codecs and glyphs from start-up to the old generation) lands 8.1 s after the title screen, exactly on the slow frame. The new menu allocates as much per frame as 2.2.0's (94 to 103 KB against 89 to 116 KB, nearly all of it vanilla's GUI pipeline, which makes an object per draw call), but draws 177 frames a second instead of 60, so the collection comes sooner and inside the 15 s menu window. Java settings (ZGC) are measured in the final batch; the menu is not reworked for it.
- **Vulkan check** (26.2, Snowball alone, one launch a side, 8 s): menu and every scene draw correctly with all changes on; screenshots match the changes off except moving particles. The first quick look (entities 152 vs 237) was taken while the per-commit build check ran, and is void; the clean check had all changes on at entities 318, off 238. The final batch measures Vulkan properly.
- **Real skin**: launched offline as a public Mojang account with a cape; the menu shows the fetched skin with its outer layer and cape, wide arms, at 1920x1080 and 854x480. Screenshots kept out of the repository (someone else's skin).
- **Entities** is now the slowest 26.2 scene: Sodium building models (34%) and vanilla copying vertices to the GPU (`StagedVertexBuffer`, 19%) are where the time goes. No cheap win left there that our own code can take.
- The monitor runs at 180 Hz (Windows reports it), not 60 Hz: fixed in `00-recon.md` and `01-benchmark.md`.
- 1.8.9 benchmark now times start-up and reloads too (`LegacyRun`).

## Open questions
- The 1.21.11 and 26.2 HUD scenes show recipe and advancement toasts; same in every configuration, so comparisons stand.
- The benchmark uses Fabric Loader 0.19.5 for 1.8.9 too (Snowball's 1.8.9 build asks for 0.19.3 or newer).

## Next
1. Full build and tests; commit docs and data.
2. Copy the fresh jars into `../snowball-bench/client/` and start the final batch.
3. During it: `REPORT.md` skeleton, results sections of `01-benchmark.md`, Vulkan decision in `03-plan.md`.
4. After it: analysis; launcher Java settings if the numbers favour them; `REPORT.md` with the numbers.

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
Quick A/B numbers above. Final numbers come from the final batch. From JFR profiles: every scene is limited by the CPU, not the GPU.
