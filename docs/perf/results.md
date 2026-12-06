# Snowball performance results

Measured on one PC (`machine.md`), using the method in `README.md`. Every number comes from a file
under `raw/`. The tables come from `node tools/perf/summarise.mjs frames docs/perf/raw/<version>`.

**How to read the tables:**
- Each cell is the median of the runs, with the lowest and highest run in brackets.
- A change smaller than that spread is "no measurable change".
- The window was 1920×1080 at render distance 12 with V-Sync off.
- At about 1,800 FPS a frame takes 0.55 ms. Small costs therefore show plainly here, but they're tiny
  next to a 60 FPS frame (16.7 ms) or a 144 FPS frame (6.9 ms). The "per frame" column says what a
  change costs or saves in time, which is what carries over to a slower computer.

## FPS: Minecraft 26.2

Three runs per configuration, December 6 and 7, 2026.

| Configuration | Runs | Avg FPS | 1% low FPS | p95 frame ms | p99 frame ms | Heap avg MB | Heap peak MB |
|---|---|---|---|---|---|---|---|
| default | 3 | 1813.2 (1777.3-1820.9) | 565.2 (503.8-572.8) | 0.74 (0.7-0.8) | 1.44 (1.4-1.7) | 1670.5 (1621.4-1721.7) | 2844.0 (2749.6-2859.8) |
| glass-lite | 3 | 1800.8 (1766.0-1821.4) | 553.7 (490.7-565.3) | 0.75 (0.7-0.8) | 1.46 (1.4-1.7) | 1611.4 (1564.7-1629.8) | 2766.0 (2759.5-2776.6) |
| glass-off | 3 | 1806.3 (1767.6-1821.6) | 573.7 (503.7-584.5) | 0.75 (0.7-0.8) | 1.43 (1.4-1.6) | 1593.6 (1588.5-1648.6) | 2766.3 (2749.0-2774.0) |
| hud-off | 3 | 1838.9 (1777.6-1842.2) | 559.2 (499.5-586.7) | 0.74 (0.7-0.8) | 1.45 (1.4-1.6) | 1605.8 (1596.3-1638.0) | 2769.8 (2766.0-2778.0) |
| culling-off | 3 | 1792.8 (1775.4-1816.3) | 557.8 (504.8-565.9) | 0.75 (0.7-0.8) | 1.47 (1.4-1.6) | 1642.3 (1576.1-1644.9) | 2772.0 (2771.0-2775.0) |
| sky-on | 3 | 1843.2 (1826.4-1862.5) | 543.3 (515.6-566.1) | 0.74 (0.7-0.7) | 1.51 (1.4-1.6) | 1587.3 (1558.9-1612.7) | 2781.0 (2732.0-2784.8) |
| boost-balanced | 3 | 1798.7 (1777.1-1814.7) | 556.9 (525.5-577.4) | 0.75 (0.7-0.8) | 1.50 (1.4-1.6) | 1540.2 (1498.0-1601.0) | 2756.0 (2749.0-2777.0) |
| boost-max-fps | 3 | 2029.0 (2022.7-2049.7) | 699.6 (693.5-756.0) | 0.71 (0.7-0.7) | 1.01 (1.0-1.0) | 1535.6 (1508.6-1553.5) | 2735.0 (2714.9-2753.0) |

**Against the default** (Snowball's defaults: glass Full, Smart Culling on, Custom Sky off, HUD on,
no FPS BOOST preset):

| Change | Avg FPS | Per frame | Verdict |
|---|---|---|---|
| FPS BOOST: Maximum FPS | +11.9% | 0.059 ms faster | **Faster.** 1% low +24%, p99 frame time 1.44 → 1.01 ms. Ranges don't overlap. |
| Custom Sky on | +1.7% | 0.009 ms faster | **Slightly faster** than the vanilla sky. Ranges don't overlap. |
| Every Snowball HUD element off | +1.4% | 0.008 ms | No measurable change: ranges overlap. |
| Glass Lite | −0.7% | 0.004 ms | No measurable change. |
| Glass Off | −0.4% | 0.002 ms | No measurable change. |
| Smart Culling off | −1.1% | 0.006 ms | No measurable change in this scene. |
| FPS BOOST: Balanced | −0.8% | 0.004 ms | No measurable change. |

## FPS: Minecraft 1.21.11

Three runs per configuration, except where five were set aside (below). December 7, 2026.

| Configuration | Runs | Avg FPS | 1% low FPS | p95 frame ms | p99 frame ms | Heap avg MB | Heap peak MB |
|---|---|---|---|---|---|---|---|
| default | 2 | 1417.2 (1409.1-1425.3) | 553.1 (544.1-562.0) | 1.12 (1.1-1.1) | 1.52 (1.5-1.5) | 1710.1 (1706.0-1714.1) | 2849.0 (2846.0-2852.0) |
| glass-lite | 2 | 1438.5 (1421.2-1455.8) | 560.4 (556.4-564.4) | 1.11 (1.1-1.1) | 1.51 (1.5-1.5) | 1685.6 (1659.7-1711.4) | 2839.3 (2791.6-2887.0) |
| glass-off | 2 | 1519.4 (1429.5-1609.2) | 596.9 (558.2-635.6) | 1.05 (1.0-1.1) | 1.40 (1.3-1.5) | 1647.6 (1641.4-1653.8) | 2832.8 (2813.7-2851.9) |
| hud-off | 2 | 1439.8 (1272.3-1607.3) | 441.3 (255.7-626.8) | 1.17 (1.0-1.4) | 1.76 (1.3-2.2) | 1723.3 (1710.4-1736.3) | 2815.2 (2813.3-2817.2) |
| culling-off | 2 | 1447.2 (1441.6-1452.7) | 586.8 (549.1-624.5) | 1.04 (1.0-1.1) | 1.43 (1.4-1.5) | 1657.1 (1636.9-1677.2) | 2804.6 (2796.1-2813.0) |
| sky-on | 3 | 1446.8 (1443.9-1476.0) | 559.3 (558.2-567.7) | 1.11 (1.1-1.1) | 1.50 (1.5-1.5) | 1684.1 (1674.7-1702.1) | 2821.5 (2800.8-2862.9) |
| boost-balanced | 3 | 1432.0 (1426.7-1441.1) | 556.8 (534.7-558.6) | 1.12 (1.1-1.1) | 1.52 (1.5-1.5) | 1656.5 (1614.2-1682.5) | 2805.1 (2748.9-2832.6) |
| boost-max-fps | 3 | 1458.6 (1441.1-1530.0) | 443.7 (345.0-624.4) | 1.10 (1.0-1.1) | 1.49 (1.4-1.6) | 1666.1 (1557.2-1693.0) | 2761.3 (2749.9-2813.0) |

**Against the default:** no setting changes the frame rate measurably on 1.21.11.
- **The runs swung more than any setting did.** Two runs in a row came out near 1,608 FPS
  (glass-off and hud-off, round 3), and another at 1,272 (hud-off, round 2).
- **Maximum FPS** is the only change that's ahead in every run (+2.9% median), but that's within
  those swings. Its 1% low varied from 345 to 624 FPS.
- **The default has only two clean runs**, so it's the weakest number in this table.

**Why Maximum FPS gains 12% on 26.2 but only 3% on 1.21.11** wasn't investigated. The preset
changes video settings, and their cost differs between the two versions.

## Launch time

Warm launches: six of each, one right after another, from the launcher's own code with an offline
development profile (`README.md`).
- **Raw lines:** `raw/launch/launch-timing-2026-12-07.jsonl`.
- **Tables:** `node tools/perf/summarise.mjs launches docs/perf/raw/launch/launch-timing-2026-12-07.jsonl`.
- **Left out:** the first launch with the profile's mods, which downloaded them (rows 13 and 20).

Medians, with the lowest and highest in brackets, in milliseconds:

| Minecraft | Mods | Launcher part (Play → process) | Game part (process → title) | Snowball Client start-up (part of the game part) | Play → title |
|---|---|---|---|---|---|
| 26.2 | Snowball only | 163 (154-198) | 12,486 (12,416-12,969) | 93 (84-104) | about 12.6 s |
| 26.2 | + Maximum FPS profile | 203 (192-215) | 13,216 (12,994-13,646) | 82 (71-91) | about 13.4 s |
| 1.21.11 | Snowball only | 151 (148-180) | 14,564 (14,447-14,987) | 155 (144-181) | about 14.7 s |
| 1.21.11 | + Maximum FPS profile | 197 (194-212) | 15,438 (15,311-15,770) | 95 (88-100) | about 15.6 s |

**Inside the launcher part** (26.2, Snowball only, typical launch):
- **Side by side:** checking the game's files (about 125 ms), the mods (about 63 ms) and Java (about
  48 ms).
- **Then in turn:** the mod check (14 ms), unpacking natives (8 ms), building the command line (1 ms)
  and starting the process (5 ms).

**What it shows:**
- **Almost all of a launch is Minecraft and Fabric loading.** That's 98–99% of the time from Play to
  the title screen.
- **The launcher's part is under a fifth of a second.** Snowball Client's own start-up is under a
  sixth.
- **The Maximum FPS profile's mods add about 0.7 s on 26.2 and 0.9 s on 1.21.11** to the game's
  loading.
- **A launch that first downloads the profile's mods** took 2.4–2.5 s in the launcher, then 16.5 s
  (26.2) and 21.1 s (1.21.11) to the title screen, as the new mods were set up for the first time.

**What this means:** making the launcher faster can't make launching noticeably faster. A different
launcher technology wouldn't either: the time is in the game.

## Runs set aside

The first runs after each benchmark session started came out far slower, whatever the setting, and
sped up run by run:
- **26.2:** the first six runs climbed from 552 to 1,199 FPS.
- **1.21.11:** the first five runs climbed from 535 to 1,118 FPS.

**What rules out the game and the settings:**
- The same settings ran at full speed later on.
- The 26.2 re-runs, which followed straight on from the 1.21.11 session, didn't climb at all.

**Likely cause: window focus.** Both times someone had just been using the computer. Windows doesn't
let a new window come to the front within a few minutes of typing in another program, so each run's
game started behind, where Windows runs it more slowly. This is a likely cause, not a proven one. The
benchmark now counts the frames drawn while its window isn't in front (`unfocusedFrames` in
`run-*.json`), and `summarise.mjs runs` lists them.

The set-aside files and their numbers are in `raw/excluded/`.

## What this means for Snowball

- **No change to Snowball's own features for speed.** On this PC, glass at any quality, the HUD,
  Custom Sky and Smart Culling each cost under 0.01 ms a frame, or nothing measurable. The numbers
  don't support changing any of them.
- **FPS BOOST: Maximum FPS** is the only setting with a clear gain, and only on 26.2. It stays as it
  is: a preset the player chooses.
- **No change to the launcher for start-up speed.** Its part is under 0.2 s of a 12–16 s launch.

## Not measured yet

- **Minecraft 1.8.9:** the benchmark mod uses the modern Fabric API (HUD element registry, tick
  events), which Legacy Fabric doesn't have. It would need its own version.
- **Candidate mods:** ModernFix, MoreCulling, Enhanced Block Entities,
  Dynamic FPS, C2ME and Async Particles.
  - **The method:** run them with `-PcompatMods.<version>=<folder of jars>`, against the same
    defaults.
  - **What's needed:** about 10 minutes per mod per version, with the computer left alone.
  - **Until then, the performance profiles stay as they are.**
- **The profiles' own mods** (Sodium and the rest of the Maximum FPS profile), measured the same
  way.
- **Startup flags for Java** (class-data sharing, ahead-of-time caches): not tried. They'd act on
  the game part, where the time is.
- **Cold launches** (the first after a reboot): not measured, as each one needs a restart.
- **Other computers:** this is one PC with a fast graphics card. On a weaker one, the glass blur, a
  graphics cost, could matter more, and frame time combines processor and graphics work with no way
  to split them here.
