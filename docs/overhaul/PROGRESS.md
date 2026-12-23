# Overhaul progress

Branch `overhaul/perf-and-menu`, local only, never pushed. Based on released 2.2.0 (merged in `c076693`). Upstream clones are in `../upstream/`, benchmark files outside the repo in `../snowball-bench/`.

## Done
- **Phase 0**: `00-recon.md`, reading notes in `notes/`.
- **Phase 1**: scene benchmark (`client/src/scenebench/`, `tools/perf/scene_bench.py`, `analyse_scenes.py`), world, protocol in `01-benchmark.md`. Build and tests passed on the untouched tree plus harness: 289 tests each on 26.2 and 1.21.11, 222 launcher tests, 1.8.9 builds.
- **Phase 2**: `02-upstream.md`, `02-licences.md`, `THIRD_PARTY_NOTICES.md`, `mod-manifest.json`.
- **Phase 3**: `03-plan.md`, with the Vulkan decision.

## 2.3.0
The user asked on 2026-12-23 to settle the licences and release. Entity Culling is out of the profiles, the missing licence texts ship, version 2.3.0. Release steps are the ones 2.2.0 used (`../v3/PROGRESS.md`): Mac checks from a `ci/` branch first, then `main`, the tag, a local `npm run dist` and the release on met4a/snowball-website.

Checked before the release:
- Game tests: 26.2 on OpenGL and on Vulkan, 1.21.11 on OpenGL, all passed (in a copy of the repo, so `npm run dist` skipped its own run). On Vulkan they first crashed twice because of Fabric's test API (`52bf4d4`).
- Launcher: 228 tests. 26.2 and 1.8.9 started through the launcher's own code on Windows: 26.2 came up on Vulkan, and the Entity Culling copy an older profile had installed was removed.
- Macs: 1.21.11 starts on Intel. 26.2 closes on Intel right after "Backend library", as 2.1.0 and 2.2.0 did there. GitHub had no Apple Silicon machine free until the tag's run (`51254935710`): there 1.21.11 and 26.2 start, 26.2 on Vulkan (MoltenVK), and 1.8.9 fails with "Could not create pixel format" as it did for 2.2.0.

**Released on 2026-12-23** as the latest release on met4a/snowball-website, Windows first and the Mac app the same day:
- `main` was fast-forwarded to `f1d1391` and tagged `2.3.0`. GitHub's own Windows build of the tag passed.
- The installers were built on the user's PC with `npm run dist` at `51e743c`; only test code and notes changed after that. They are not signed, like every release so far.
- `latest.yml` in public says 2.3.0 and matches the installer, so installed Windows launchers update themselves. `latest-mac.yml` stayed on 2.2.0 until the Mac files were up, because without one Mac launchers show an update error.
- Website: Windows downloads and checksums on 2.3.0 (`252a9e9` here, `085b5bb` in the website repo), read back live. The Mac downloads followed after the Apple Silicon check.

## Finished 2026-12-23
The user chose to finish without the rest of the benchmark ("Finish without it"). `REPORT.md` has the outcome. Nothing is running.
- Build and tests at `a064385`: 26.2 and 1.21.11 321 tests each, 0 failures, 1 skipped; 1.8.9 builds; launcher 226 tests, 0 failures, typecheck clean.
- `68b107c` disclaimer back on the 1.8.9 menu. `a064385` launcher passes Mojang's Java settings on 26.2 and newer.
- **Java settings decided from the runs:** Mojang's set against the launcher's own, 4 launches a side: 0.1% lows +45% terrain, +43% HUD, +28% inventory, +120% flight (runs apart), average -6 to +1% (noise). Compact headers alone and shadows off: noise everywhere, so neither is used.
- **Vulkan decided by the user, 2026-12-23 ("Make Vulkan default"):** default on 26.2 where Iris is not installed. My advice had been to wait for other graphics cards. `vulkan-default`, how it works in `03-plan.md`. Build after it: 26.2 327 tests, 1.21.11 321, 0 failures, 1 skipped each; 1.21.11's jar has none of it. Started 26.2 to the menu eight times on an invisible desktop to check it (results in `REPORT.md`).
- **1.8.9 cold start:** `TitleArt.prepare` takes 229 to 252 ms the first time in a fresh Java 21 process and about 45 ms after that (timed outside the game, 1080p sizes). That is the size of the +0.2 s, but it was not confirmed in the game. Painting it on another thread during start-up would hide it; not done, because it can't be checked on a Mac here.
- Not done in the game after the last two commits: the 1.8.9 disclaimer line and the launcher's Java settings through the launcher itself. The user was using the PC, and game windows would have opened over theirs.
- Final tables in `data/final-*.md`, every raw run (disturbed ones too) in `data/runs/final/`.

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
- **The new 1.8.9 menu lost the "Not affiliated with Mojang or Microsoft" line** that 2.2.0's showed (seen in the batch's 720p pictures). The shared view drew it only as the Credits link, and 1.8.9 has no credits to open. Fixed in `TitleMenuView` (plain text when there are no credits; 26.2 and 1.21.11 unchanged) with a test; built and tested after the batch, since nothing may build while it runs. Not in the measured jars: one more line of text on the 1.8.9 menu.
- **Vulkan, what already exists**: vanilla 26.2 lists Graphics API in its own Video Settings (`VideoSettingsScreen`, `options.preferredGraphicsBackend()`), Sodium on its General page. Vanilla already falls back to the other backend when one fails to start, and after an unclean start resets a Vulkan choice to Default (OpenGL first). A launcher `--graphicsBackend` flag would lose that reset; Snowball's launcher passes none. So the option and the recovery path exist without new code; only the default is left, from the batch.

## Final batch results
- **1.8.9** (5 launches a setup, `../snowball-bench/final/1.8.9`; `gl_query_ns` 1,170 to 1,680 on every launch but one, so no mode change): against 2.2.0, signs 118 to 141 (+18.7%, 1% low +26.7%, garbage 2,180 to 297 KB a frame), particles 271 to 348 (+28.3%); terrain, entities, HUD and inventory level on average, terrain 1% low -3.9% and 0.1% low -4.9% (runs apart; against the same jar with every change off, noise). Text-layout on its own: signs +7.6% (131 to 141), HUD +2%, so it stays on. Against plain Minecraft: signs +15%, particles +25%, terrain and entities -2 to -3%, HUD -30% and inventory -27%, because Snowball draws about a dozen HUD widgets plain Minecraft has none of (same in 2.2.0). Menu uncapped: 2.2.0 873, new 785 (-10%): 0.93 ms CPU and 0.58 ms GPU a frame against 0.85 and 0.44; capped, 30 to 180 FPS (the cap, not speed).
- **Start-up and reload** (medians of 5 cold and 5 warm launches, 20 reloads): no change made start-up faster, and none was aimed at it. 26.2: plain 14.24 s cold, Snowball alone 14.33 (2.2.0) and 14.38 (new), with mods 14.99 and 14.80 (ranges overlap); reload about 1.03 to 1.05 s everywhere. 1.21.11: about 21 s for all, reload level. 1.8.9: cold 8.51 plain, 8.57 2.2.0, **8.78 new (+0.2 s, ranges apart)**, warm level, reload level (0.56 to 0.58 s). Java settings on 26.2 with mods: Mojang's flags 15.07 s cold, G1 with compact headers 14.94, the launcher's own 14.80: neither helps start-up.
- **Logs** (every run keeps its `latest.log.gz`): no mixin warnings or conflicts on any version. Errors per launch: 2.2.0 two, new build three, plain Minecraft three. The third is "Couldn't connect to realms": the new menu has a Realms entry and asks Realms what vanilla's title screen asks; the offline bench account can't reach it, as with plain Minecraft. Warnings are the same in old, new and plain (1.8.9: the sound library's author lines; with mods: Entity Culling's refmap and Sodium's driver notice). The gate's line shows it working: with ImmediatelyFast, `pass-switches` is left out.
- **Sodium turns NVIDIA's threaded optimisation off for its own process** (`NVIDIA_THREADED_OPTIMIZATIONS_BROKEN` workaround in every log with Sodium). Setups with Sodium therefore run without it, the others with the driver's default (Auto). This fits the 1.8.9 mode change seen earlier.
- **Disturbed launches.** From 15:00 to 16:08 someone used the PC: 11 of the 1.21.11 launches are flagged for input, three of them ran at 10 FPS (Minecraft's limit for a minimised window). On 26.2, `plain-vk` and `alone-old-gl` run1 are flagged. `analyse_scenes.py` now leaves out any launch flagged for input, as the protocol says; the missing launches are run again after the batch (1.21.11: two more launches of every setup). Since about 15:20 **Adobe Desktop Service** (Creative Cloud) has used about 5% of the machine all the time, so load before each launch is 10 to 19% instead of 3 to 8%. Launches are interleaved, so every setup carries it alike.
- **1.21.11, first look** (3 or 4 undisturbed launches a setup; final after the top-up), average FPS against plain Minecraft: Snowball alone new terrain +13%, entities +21%, particles +35%, HUD -7% (2.2.0 alone: -4%, -6%, -1%, -26%); with mods new terrain +34%, entities +70%, signs +56%, particles +47%, HUD +25%, flight +43% (2.2.0 with mods +20%, +60%, +41%, +16%, 0%, +36%); Visual Quality new terrain +27%, HUD +22%. New against 2.2.0 with mods: terrain +10.8%, particles +26.1%, HUD +25.0% (1% low +25.8%), inventory +21.5%, flight +5.2%; alone: entities +28.9%, particles +36.3%, inventory +28.4%, the rest noise so far.
- **The batch stopped at 23:25 on 2026-12-21: the PC was powered off** (System log, event 1074), in round 4 of 5 on 26.2. Finished there: rounds 1 to 3 of all 16 setups, round 4 of 9. Flagged for input and left out: `plain-vk` run1, `alone-old-gl` run1, `alone-new-vk` run2, `alone-old-vk` run2, `boost-old-gl` run4. Render distance 32 has not run at all.
- **26.2 so far** (2 to 4 undisturbed launches a setup, not final), average FPS against plain Minecraft on OpenGL:

  | Scene | plain | 2.2.0 alone | new alone | 2.2.0 mods | new mods | new Visual Quality | plain Vulkan | new mods Vulkan |
  |---|---|---|---|---|---|---|---|---|
  | terrain | 785 | +1% (noise) | +16% | +35% | +49% | +33% | +53% | +100% |
  | entities | 166 | -3% (noise) | +39% | +79% | +103% | +80% | +45% | +133% |
  | signs | 178 | +6% (noise) | +11% | +56% | +89% | +61% | +18% | +119% |
  | particles | 298 | -2% (noise) | +33% | +17% | +48% | +40% | +24% | +89% |
  | hud | 634 | -20% | -7% | +3% (noise) | +28% | +15% | +60% | +107% |
  | inventory | 548 | -18% | -8% | +4% (noise) | +26% | +16% | +58% | +105% |
  | flight | 660 | 0% (noise) | +12% | +38% | +54% | +35% | +51% | +133% |

  New against 2.2.0 with mods, OpenGL: +10.8% (terrain) to +27.2% (particles). On Vulkan our gains are signs, particles, HUD and inventory (+16 to 28%); terrain and flight level. Vulkan against OpenGL, new with mods: +14.5% (entities) to +62.6% (inventory), 1% lows level or better. The new menu uncapped is 11% slower than 2.2.0's on OpenGL, 14% on Vulkan. Java settings and shadows not read yet.

## To measure the rest, if wanted
1. The PC must be free for about 5 hours, not shut down, with no game open, and the power plan back on Balanced (Razer Cortex switches it while a game runs; it was on "Razer Cortex Power Plan" at 23:30 on 2026-12-22). Adobe Creative Cloud was quit on 2026-12-22 with the user's yes; it comes back after a restart.
2. Finished runs are skipped, so the last two 26.2 lines of the batch script can be run again as they are:
   - `python -B tools/perf/scene_bench.py run --configs docs/overhaul/data/configs-final.json --out ../snowball-bench/final/26.2 --runs 5 --rd 12 --warmup 60 --settle 10 --measure 20 --screenshots`
   - the same with `--only plain-gl,alone-old-gl,alone-new-gl,boost-old-gl,boost-new-gl,boost-old-vk,boost-new-vk --out ../snowball-bench/final/26.2-rd32 --rd 32 --scenes terrain,flight`, without `--screenshots`
   - 1.21.11 top-up: `--minecraft 1.21.11 run --configs docs/overhaul/data/configs-final-1.21.11.json --out ../snowball-bench/final/1.21.11 --first 6 --runs 2` with the same timing options.
   Round 4 of 26.2 would then mix two days; add a whole round (`--first 6 --runs 1`) and say so in the report.

## Open questions
- The 1.21.11 and 26.2 HUD scenes show recipe and advancement toasts; same in every configuration, so comparisons stand.
- The benchmark uses Fabric Loader 0.19.5 for 1.8.9 too (Snowball's 1.8.9 build asks for 0.19.3 or newer).

## Next
Nothing is open. Possible follow-ups: try Vulkan, now the default, on an AMD card, an integrated GPU and a Mac before a release; render distance 32; look at the 1.8.9 menu once in the game.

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
Quick A/B numbers above. Final numbers: `REPORT.md` and `data/final-*.md`. From JFR profiles: every scene is limited by the CPU, not the GPU.
