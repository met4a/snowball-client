# 1.8.9 after the review: text check, the guard that was dropped, and a machine that changed speed

Runs from 2026-12-21, 10:25 to 11:18, all with the bench at its quick settings (OpenGL, render distance 12, 30 s warm-up, 5 s settle, 12 s measured, launches interleaved). Raw files in `runs/` under the names below. `dev-1.8.9.jar` is the build being tested at each point; `prefix-1.8.9.jar` is commit `08e4f9e`, before the review's fixes.

## Text drawn from lists against the game (`runs/textcheck-1.8.9`)

`python tools/perf/scene_bench.py --minecraft 1.8.9 run --configs <setup> --out <folder> --runs 1 --scenes textcheck`. Eleven lines (bold or italic left on at the end of a line, colour codes before and after a reset, a dotted capital I, wrapped paragraphs), each drawn 16 times so Snowball records it, then drawn once from the lists and once by the game, into a 512-pixel-wide picture.

| Jar | Lines that differ | Pixels that differ | Widths that differ |
|---|---|---|---|
| before the fixes (`08e4f9e`) | 5 of 11 | 1,251 | 3 (38 vs 44, 112 vs 123, 133 vs 130) |
| after the fixes (`8c8a382`) | 0 | 0 | 0 |

The pictures are in `runs/textcheck-1.8.9/*/run1/pictures/`.

## A guard asked once per line, tried and dropped (`runs/text-guard-1.8.9`, `runs/text-four-way-1.8.9`)

The review suggested asking the driver before every replay whether another mod is recording a display list (`glGetInteger(GL_LIST_INDEX)`). Text-layout with that guard, against itself switched off (`-Dsnowball.disable=text-layout`), 3 launches a side, `--only all,no-text --scenes blockentities,hud,inventory`:

| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |
|---|---|---|---|---|---|---|---|---|---|---|---|
| blockentities | 12 | 3/3 | 202 → 139 | -31.3% | 147 → 94 | -36.1% | 130 → 78 | -39.8% | 3.469 → 7.069 | 3.250 → 5.254 | 303 → 312 |
| hud | 12 | 3/3 | 437 → 353 | -19.3% | 279 → 211 | -24.5% | 214 → 150 | -30.0% | 1.898 → 2.729 | 0.685 → 0.821 | 19 → 21 |
| inventory | 12 | 3/3 | 364 → 314 | -13.8% | 251 → 214 | -14.7% (noise) | 207 → 176 | -15.3% | 2.543 → 3.074 | 0.937 → 1.015 | 26 → 29 |

To tell the guard from everything else, the jar before the fixes and the fixed jar with the guard, each with text-layout on and off, 2 launches each:

Avg FPS, mean of the runs; change from pre-no-text; (noise) where the runs overlap.

| Scene | RD | pre-no-text | pre-all | fix-no-text | fix-all |
|---|---|---|---|---|---|
| blockentities | 12 | 205 | 193 (-6%) | 206 (+0%, noise) | 141 (-31%) |
| hud | 12 | 436 | 420 (-4%) | 437 (+0%, noise) | 355 (-19%) |

With the guard, the fixed jar runs the sign scene 27% slower than the jar before the fixes (`fix-all` 141 against `pre-all` 193). Besides the guard the fixes add only a style comparison per line, and in the slow state below the fixed jar without the guard runs at 146, so the guard is the cost: every `glGet` makes the game wait until the driver has done everything queued before it. It was removed; the question is still asked once, when a line is recorded. With it removed the text check above still finds no difference.

## The same jars ran at two speeds

Between 10:27 and 10:46 the sign scene ran at about 205 FPS with text-layout off; this morning (07:00 to 08:00, `ab-code-1.8.9.md`) and again from 10:52 the same setup ran at about 130 to 135. Same driver (NVIDIA 621.01), Java (21.0.12), jars and world; no input during any run; machine load before each launch 3 to 13%. In the fast state text-layout loses (-6% signs, -4% HUD, above); in the slow state it wins. The System event log holds one entry since 04:30, so no driver reset or update explains the change.

State check at 10:52 to 11:14 with the fixed jar (guard removed), 2 launches each: `--only old,none,all,no-text --scenes terrain,entities,blockentities,particles,hud,inventory`.

Avg FPS, mean of the runs; change from none; (noise) where the runs overlap.

| Scene | RD | none | old | no-text | all |
|---|---|---|---|---|---|
| terrain | 12 | 547 | 472 (-14%) | 461 (-16%) | 507 (-7%, noise) |
| entities | 12 | 145 | 135 (-7%, noise) | 132 (-9%) | 136 (-7%, noise) |
| blockentities | 12 | 121 | 123 (+1%) | 135 (+12%) | 146 (+20%) |
| particles | 12 | 277 | 294 (+6%) | 371 (+34%) | 366 (+32%) |
| hud | 12 | 376 | 390 (+4%) | 379 (+1%, noise) | 388 (+3%, noise) |
| inventory | 12 | 331 | 338 (+2%, noise) | 330 (-0%, noise) | 338 (+2%, noise) |

1% low, mean of the runs; change from none; (noise) where the runs overlap.

| Scene | RD | none | old | no-text | all |
|---|---|---|---|---|---|
| terrain | 12 | 258 | 216 (-16%) | 220 (-15%) | 243 (-6%, noise) |
| entities | 12 | 105 | 102 (-3%, noise) | 96 (-9%, noise) | 102 (-2%, noise) |
| blockentities | 12 | 84 | 85 (+1%, noise) | 104 (+24%) | 110 (+31%) |
| particles | 12 | 109 | 113 (+3%) | 108 (-1%, noise) | 111 (+2%, noise) |
| hud | 12 | 248 | 264 (+7%, noise) | 242 (-2%, noise) | 275 (+11%, noise) |
| inventory | 12 | 239 | 233 (-2%, noise) | 236 (-1%, noise) | 229 (-4%, noise) |

These match this morning's (`ab-code-1.8.9.md`): signs 120 / 130 / 140 then, 121 / 135 / 146 now. Text-layout is worth +8% on signs here (`no-text` 135 to `all` 146), sign-text +12%, particle-light +34%. Terrain varies by ±10% between batches on 1.8.9 (this morning `none` was the slowest, here the fastest); the final batch's five launches decide it.

26.2 at the same time, `--only release-none,release-all --scenes terrain,hud`, 2 launches each:

Avg FPS, mean of the runs; change from release-none; (noise) where the runs overlap.

| Scene | RD | release-none | release-all |
|---|---|---|---|
| terrain | 12 | 868 | 996 (+15%) |
| hud | 12 | 535 | 674 (+26%) |

This morning: terrain 832 to 967 (+16%), HUD 569 to 720 (+27%). 26.2 did not move.

## Which mode a run had (`runs/gl-query`)

From commit `9a079e8` every OpenGL run records `gl_query_ns`: the mean time of one state call followed by one query, 1,000 times at the title screen. At 11:17, in the slow state: 1.8.9 1,440 to 1,489 ns, 1.21.11 1,450 ns, 26.2 1,239 ns; Vulkan runs skip it. The final batch records it for every launch, so a change of mode shows up in the data instead of in the averages.
