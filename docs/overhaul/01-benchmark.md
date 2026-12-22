# Phase 1: how Snowball is measured

Every number in this overhaul comes from this protocol, on one PC, in this session. Nothing here is copied from another project.

## The harness

| Part | Where | What it does |
|---|---|---|
| Benchmark mod | `client/src/scenebench/` (own source set, own jar, never in the release jar) | Plays fixed scenes when `-Dsnowball.scenes=...` is set, writes one CSV per scene, closes the game |
| Runner | `tools/perf/scene_bench.py` | Starts release jars the way the launcher does (`-Dfabric.addMods`, plain Java, no Gradle), one fresh game folder and one fresh copy of the world per launch |
| Analysis | `tools/perf/analyse_scenes.py` | Turns the captures into tables; has a self-test on synthetic data; also reads PresentMon CSVs |

The mod uses only vanilla and Fabric calls, so the same harness jar measures any build, with or without Snowball.

## The world

Generated once, pre-generated with Chunky, zipped, and restored before every launch (`world.zip`, 104 MB, SHA-256 `41e5f88adca533c8be8769c6ae8b32b5f88391842fba83174f8664d86be2b5d7`, kept outside the repository). Time of day, weather, mob spawning, random ticks and mob AI are frozen.

## The scenes

| Scene | What it stresses | What happens |
|---|---|---|
| `menu` | Title screen | The title screen as a player sees it, with its frame cap |
| `menufree` | Title screen's cost | The same with the harness lifting the cap, because a GPU at 60 FPS lowers its clock and its timings stop being comparable |
| `terrain` | Chunk drawing | Generated terrain from y=150, the camera turning through one full circle |
| `entities` | Entity crowd | 400 mobs of ten kinds on a platform, AI off, still camera |
| `blockentities` | Signs, chests, banners | The same platform size with 900 block entities: written signs, chests and banners |
| `particles` | Particle storm | 240 particles of five kinds per tick from a fixed seed (about 11,500 alive) |
| `hud` | Snowball's HUD | Every HUD module on, full hotbar, effects, sidebar, a chat line every 2 s |
| `inventory` | Interface | The same with the inventory open |
| `flight` | New chunks | A straight flight at 33 blocks/s into chunks the client has not loaded |

## Conditions

| | |
|---|---|
| PC | Ryzen 7 5700X, RTX 4060 (driver 621.01), 32 GB RAM, 1920x1080 at 180 Hz (read from Windows on 2026-12-21; a Parsec virtual display is also attached), Windows 11 build 26300, power plan "Balanced" |
| Display | Exclusive fullscreen, VSync off, FPS unlimited |
| Java | Temurin 25 (the exact build is in each `run.json`), the launcher's flags: `-Xms1024M -Xmx7680M` |
| Video settings | Vanilla defaults except the ones above; render distance 12 or 32; simulation distance 8 |
| Packs, shaders, overlays, Dynamic FPS | None |
| Per scene | 60 s warm-up on the first scene, chunks settled, 10 s settle, 20 s measured |
| Runs | Five launches per configuration, interleaved (A B C D, D C B A, ...), nothing else running |

**Render distance 32 covers `terrain` and `flight` only.** The other scenes sit on small platforms whose cost does not depend on render distance.

## What is recorded

Per frame: frame time, CPU time (frame start to command submit, without waiting for a swapchain image), time spent waiting, GPU time (timestamp queries inside the game, on both OpenGL and Vulkan), and bytes allocated on the render thread. Per launch: the full command, options, mod files with SHA-1, GC log, game log, CPU load just before the start, whether anyone touched the PC, and whether the window ever lost focus. A launch with lost focus or user input is flagged and repeated.

On OpenGL each launch also records `gl_query_ns`: one state call and one query, timed 1,000 times at the title screen. A driver that runs OpenGL on its own thread answers queries slowly and takes immediate-mode drawing cheaply, and it can choose differently from one launch to the next. On 2026-12-21 1.8.9's sign scene ran at about 205 FPS for twenty minutes and at about 130 before and after, with the same jars and nothing else running (`data/review-fixes-1.8.9.md`); this records which mode each run had.

PresentMon is not used: it needs administrator rights on this PC, and in-game timestamps answer the same question (is the CPU or the GPU the limit).

## Definitions

- **Average FPS**: frames divided by total time.
- **1% and 0.1% low**: the average FPS over the slowest 1% and 0.1% of frames (not the percentile).
- **p50, p95, p99, p99.9**: frame times, nearest rank.
- **Stutter**: a frame longer than 2.5 times the average of the 60 frames before it, per minute. At very high FPS this also counts frames that run a game tick, 20 a second, so compare it between builds, not between scenes.
- **A difference counts only when the two configurations' runs do not overlap.** Anything else is reported as noise.

## Startup and reload

Process launch to the first title-screen frame, and a full resource reload from the title screen. Medians of five cold and five warm launches. "Cold" means the runner made Windows drop the game's files from its file cache first (opening each one unbuffered); without administrator rights that is the closest thing to a fresh boot. Checked on 2026-12-21 with the 104 MB world archive: read from the cache in 30 to 36 ms, after the drop in 56 to 59 ms, three times out of three, and from the cache again on the next read. The disk is a fast SSD, so cold and warm launches differ only by what reading from it costs.

## Commands

```bash
python tools/perf/scene_bench.py prepare --chunky tools/chunky/<jar>
```
```bash
python tools/perf/scene_bench.py run --configs docs/overhaul/data/configs-baseline.json --out <folder> --runs 5 --rd 12
```
```bash
python tools/perf/scene_bench.py run --configs docs/overhaul/data/configs-baseline.json --out <folder> --runs 5 --rd 32 --scenes terrain,flight
```
```bash
python tools/perf/scene_bench.py startup --configs docs/overhaul/data/configs-baseline.json --out <folder> --runs 5
```
```bash
python tools/perf/analyse_scenes.py table <folder>
```

## Results

The baseline (2.2.0) and this branch were measured together, interleaved, on 2026-12-21, so both saw the same machine.

| What | Table | Undisturbed launches a setup |
|---|---|---|
| 26.2, render distance 12, 16 setups | `data/final-26.2.md` | 3 or 4; 2 for 2.2.0 alone on OpenGL |
| 1.21.11, render distance 12, 8 setups | `data/final-1.21.11.md` | 3 or 4 |
| 1.8.9, render distance 12, 5 setups | `data/final-1.8.9.md` | 5 |
| Start-up and reload, all versions | `data/final-startup.md` | 5 cold, 5 warm |
| Each change against itself switched off | `data/ab-code-*.md`, `data/review-fixes-1.8.9.md` | 3 (quick settings) |

**What differs from the protocol above**

- **26.2 stopped early.** Five launches a setup were planned. The PC was powered off at 23:25 on 2026-12-21 in round 4, and the user chose to finish without the rest.
- **Render distance 32 was not measured** on any version.
- **Someone used the PC** during 11 launches on 1.21.11 and 5 on 26.2. The analysis leaves them out; their raw files are kept.
- **A background program** (Adobe Desktop Service) used about 5% of the machine from about 15:20. Launches are interleaved, so every setup carried it alike.

To finish 26.2, run the same command again; launches that exist are skipped:

```bash
python tools/perf/scene_bench.py run --configs docs/overhaul/data/configs-final.json --out <folder> --runs 5 --rd 12 --screenshots
```
```bash
python tools/perf/scene_bench.py run --configs docs/overhaul/data/configs-final.json --only plain-gl,alone-old-gl,alone-new-gl,boost-old-gl,boost-new-gl,boost-old-vk,boost-new-vk --out <folder> --runs 5 --rd 32 --scenes terrain,flight
```
