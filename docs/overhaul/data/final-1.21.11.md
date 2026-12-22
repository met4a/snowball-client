# Final measurement: 1.21.11

Runs from 2026-12-21, 14:36 to 18:22, five launches a setup. Setups in `configs-final-1.21.11.json`, raw files in `runs/final/1.21.11`, protocol in `../01-benchmark.md`, tables from `python tools/perf/analyse_scenes.py side|compare`. Render distance 12.

## OpenGL: average FPS, against plain Minecraft

Avg FPS, mean of the runs; change from plain-gl; (noise) where the runs overlap.

| Scene | RD | plain-gl | alone-old-gl | alone-new-gl | boost-old-gl | boost-new-gl | quality-old-gl | quality-new-gl |
|---|---|---|---|---|---|---|---|---|
| menu | - | 60 | 60 (-0%, noise) | 175 (+193%) | 60 (-0%, noise) | 175 (+193%) | 60 (-0%, noise) | 175 (+193%) |
| menufree | - | 1352 | 1197 (-12%, noise) | 1141 (-16%, noise) | 1030 (-24%) | 1018 (-25%) | 1093 (-19%) | 1077 (-20%, noise) |
| terrain | 12 | 738 | 710 (-4%, noise) | 831 (+13%, noise) | 890 (+20%) | 986 (+34%) | 907 (+23%) | 937 (+27%) |
| entities | 12 | 175 | 164 (-6%) | 212 (+21%) | 281 (+60%) | 298 (+70%) | 269 (+54%) | 275 (+58%) |
| blockentities | 12 | 174 | 163 (-6%, noise) | 187 (+7%, noise) | 246 (+41%) | 272 (+56%) | 210 (+21%) | 226 (+30%) |
| particles | 12 | 295 | 292 (-1%, noise) | 397 (+35%) | 344 (+16%) | 433 (+47%) | 258 (-13%) | 323 (+10%, noise) |
| hud | 12 | 563 | 417 (-26%) | 526 (-7%, noise) | 561 (-0%, noise) | 701 (+25%) | 578 (+3%, noise) | 686 (+22%) |
| inventory | 12 | 468 | 381 (-19%) | 489 (+5%, noise) | 493 (+5%, noise) | 598 (+28%) | 507 (+8%, noise) | 590 (+26%) |
| flight | 12 | 583 | 564 (-3%, noise) | 632 (+8%, noise) | 790 (+36%) | 832 (+43%) | 806 (+38%) | 803 (+38%) |

## OpenGL: 1% low, against plain Minecraft

1% low, mean of the runs; change from plain-gl; (noise) where the runs overlap.

| Scene | RD | plain-gl | alone-old-gl | alone-new-gl | boost-old-gl | boost-new-gl | quality-old-gl | quality-new-gl |
|---|---|---|---|---|---|---|---|---|
| menu | - | 57 | 56 (-1%, noise) | 146 (+159%) | 56 (-0%, noise) | 130 (+130%) | 56 (-1%, noise) | 140 (+148%) |
| menufree | - | 619 | 570 (-8%, noise) | 553 (-11%, noise) | 544 (-12%) | 536 (-13%, noise) | 442 (-29%) | 609 (-2%, noise) |
| terrain | 12 | 309 | 295 (-5%, noise) | 327 (+6%, noise) | 428 (+38%) | 460 (+49%) | 420 (+36%) | 432 (+40%) |
| entities | 12 | 93 | 86 (-7%, noise) | 104 (+12%, noise) | 121 (+30%) | 126 (+36%) | 119 (+29%) | 117 (+26%, noise) |
| blockentities | 12 | 99 | 84 (-15%, noise) | 105 (+6%, noise) | 125 (+26%) | 129 (+30%) | 111 (+12%) | 112 (+14%) |
| particles | 12 | 87 | 89 (+2%, noise) | 92 (+6%) | 121 (+40%) | 130 (+50%) | 87 (+0%, noise) | 91 (+4%, noise) |
| hud | 12 | 259 | 190 (-27%) | 201 (-23%) | 268 (+4%, noise) | 337 (+30%) | 270 (+4%, noise) | 334 (+29%) |
| inventory | 12 | 221 | 177 (-20%) | 221 (+0%, noise) | 251 (+14%) | 280 (+27%) | 247 (+12%) | 279 (+26%) |
| flight | 12 | 143 | 141 (-2%, noise) | 155 (+8%, noise) | 220 (+54%) | 225 (+57%) | 216 (+51%) | 206 (+44%) |

## OpenGL: 0.1% low, against plain Minecraft

0.1% low, mean of the runs; change from plain-gl; (noise) where the runs overlap.

| Scene | RD | plain-gl | alone-old-gl | alone-new-gl | boost-old-gl | boost-new-gl | quality-old-gl | quality-new-gl |
|---|---|---|---|---|---|---|---|---|
| menu | - | 56 | 55 (-2%, noise) | 129 (+129%) | 56 (-1%, noise) | 63 (+11%) | 56 (-1%, noise) | 103 (+84%) |
| menufree | - | 338 | 266 (-21%, noise) | 281 (-17%, noise) | 280 (-17%, noise) | 292 (-14%, noise) | 194 (-43%) | 347 (+3%, noise) |
| terrain | 12 | 166 | 154 (-7%) | 176 (+6%, noise) | 256 (+54%) | 281 (+69%) | 256 (+54%) | 260 (+57%) |
| entities | 12 | 74 | 70 (-5%, noise) | 79 (+8%, noise) | 76 (+3%, noise) | 82 (+11%, noise) | 79 (+7%, noise) | 81 (+10%, noise) |
| blockentities | 12 | 81 | 70 (-14%, noise) | 83 (+3%, noise) | 94 (+16%) | 84 (+3%, noise) | 82 (+1%, noise) | 77 (-6%, noise) |
| particles | 12 | 66 | 68 (+4%, noise) | 68 (+3%, noise) | 74 (+13%, noise) | 91 (+39%) | 67 (+2%, noise) | 67 (+3%, noise) |
| hud | 12 | 177 | 133 (-25%) | 128 (-28%) | 144 (-19%) | 222 (+26%) | 142 (-20%, noise) | 221 (+25%) |
| inventory | 12 | 143 | 121 (-15%, noise) | 145 (+1%, noise) | 152 (+6%, noise) | 167 (+17%) | 152 (+7%, noise) | 169 (+18%, noise) |
| flight | 12 | 58 | 55 (-5%, noise) | 62 (+7%, noise) | 87 (+49%) | 89 (+53%) | 83 (+42%) | 84 (+44%) |

## alone-old-gl → alone-new-gl

| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |
|---|---|---|---|---|---|---|---|---|---|---|---|
| menu | - | 4/4 | 60 → 175 | +192.8% | 56 → 146 | +161.1% | 55 → 129 | +134.5% | 0.548 → 0.454 | 1.546 → 0.957 | 106 → 86 |
| menufree | - | 4/4 | 1197 → 1141 | -4.6% (noise) | 570 → 553 | -2.9% (noise) | 266 → 281 | +5.6% (noise) | 0.605 → 0.658 | 0.516 → 0.558 | 86 → 80 |
| terrain | 12 | 4/4 | 710 → 831 | +17.0% (noise) | 295 → 327 | +10.9% (noise) | 154 → 176 | +13.8% (noise) | 1.049 → 0.859 | 0.696 → 0.592 | 157 → 158 |
| entities | 12 | 4/4 | 164 → 212 | +28.9% | 86 → 104 | +19.8% | 70 → 79 | +13.4% | 5.712 → 4.366 | 2.446 → 1.740 | 1814 → 1786 |
| blockentities | 12 | 4/4 | 163 → 187 | +14.7% (noise) | 84 → 105 | +24.1% (noise) | 70 → 83 | +19.6% (noise) | 5.791 → 4.973 | 2.224 → 1.858 | 3751 → 3104 |
| particles | 12 | 4/4 | 292 → 397 | +36.3% | 89 → 92 | +3.8% (noise) | 68 → 68 | -1.1% (noise) | 3.081 → 2.169 | 1.104 → 0.836 | 652 → 851 |
| hud | 12 | 4/4 | 417 → 526 | +26.2% (noise) | 190 → 201 | +5.4% (noise) | 133 → 128 | -3.5% (noise) | 1.997 → 1.468 | 1.435 → 0.990 | 689 → 412 |
| inventory | 12 | 4/4 | 381 → 489 | +28.4% | 177 → 221 | +25.4% | 121 → 145 | +19.2% (noise) | 2.226 → 1.638 | 1.727 → 1.150 | 932 → 623 |
| flight | 12 | 4/4 | 564 → 632 | +12.0% (noise) | 141 → 155 | +10.0% (noise) | 55 → 62 | +12.7% | 1.369 → 1.169 | 0.674 → 0.570 | 241 → 236 |

## boost-old-gl → boost-new-gl

| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |
|---|---|---|---|---|---|---|---|---|---|---|---|
| menu | - | 3/3 | 60 → 175 | +193.4% | 56 → 130 | +130.2% | 56 → 63 | +12.0% | 0.792 → 0.717 | 1.607 → 1.137 | 103 → 98 |
| menufree | - | 3/3 | 1030 → 1018 | -1.1% (noise) | 544 → 536 | -1.6% (noise) | 280 → 292 | +4.4% (noise) | 0.468 → 0.526 | 0.536 → 0.597 | 95 → 95 |
| terrain | 12 | 3/3 | 890 → 986 | +10.8% | 428 → 460 | +7.4% (noise) | 256 → 281 | +9.7% (noise) | 0.682 → 0.591 | 0.591 → 0.540 | 48 → 48 |
| entities | 12 | 3/3 | 281 → 298 | +6.1% | 121 → 126 | +4.3% (noise) | 76 → 82 | +8.0% (noise) | 3.146 → 2.946 | 1.235 → 1.146 | 1481 → 1529 |
| blockentities | 12 | 3/3 | 246 → 272 | +10.3% | 125 → 129 | +3.1% (noise) | 94 → 84 | -10.8% (noise) | 3.636 → 3.268 | 1.366 → 1.190 | 2340 → 1885 |
| particles | 12 | 3/3 | 344 → 433 | +26.1% | 121 → 130 | +7.1% | 74 → 91 | +22.3% | 2.486 → 1.846 | 0.892 → 0.715 | 551 → 605 |
| hud | 12 | 3/3 | 561 → 701 | +25.0% | 268 → 337 | +25.8% | 144 → 222 | +54.1% | 1.316 → 0.964 | 1.197 → 0.835 | 431 → 190 |
| inventory | 12 | 3/3 | 493 → 598 | +21.5% | 251 → 280 | +11.7% | 152 → 167 | +10.5% | 1.556 → 1.212 | 1.479 → 1.108 | 664 → 390 |
| flight | 12 | 3/3 | 790 → 832 | +5.2% | 220 → 225 | +2.3% (noise) | 87 → 89 | +2.2% (noise) | 0.784 → 0.702 | 0.545 → 0.505 | 77 → 76 |

## quality-old-gl → quality-new-gl

| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |
|---|---|---|---|---|---|---|---|---|---|---|---|
| menu | - | 4/4 | 60 → 175 | +193.6% | 56 → 140 | +149.3% | 56 → 103 | +85.4% | 0.768 → 0.750 | 1.756 → 1.171 | 107 → 104 |
| menufree | - | 4/4 | 1093 → 1077 | -1.4% (noise) | 442 → 609 | +37.9% (noise) | 194 → 347 | +79.3% | 0.464 → 0.534 | 0.535 → 0.609 | 98 → 100 |
| terrain | 12 | 4/4 | 907 → 937 | +3.4% (noise) | 420 → 432 | +2.9% (noise) | 256 → 260 | +1.5% (noise) | 0.708 → 0.688 | 0.593 → 0.583 | 53 → 53 |
| entities | 12 | 4/4 | 269 → 275 | +2.5% (noise) | 119 → 117 | -2.0% (noise) | 79 → 81 | +2.4% (noise) | 3.344 → 3.260 | 1.292 → 1.254 | 1468 → 1513 |
| blockentities | 12 | 4/4 | 210 → 226 | +7.3% (noise) | 111 → 112 | +1.7% (noise) | 82 → 77 | -6.3% (noise) | 4.378 → 4.053 | 1.662 → 1.494 | 3067 → 2544 |
| particles | 12 | 4/4 | 258 → 323 | +25.4% | 87 → 91 | +3.9% (noise) | 67 → 67 | +0.4% (noise) | 3.515 → 2.727 | 1.197 → 0.966 | 589 → 862 |
| hud | 12 | 4/4 | 578 → 686 | +18.8% | 270 → 334 | +23.8% | 142 → 221 | +55.5% | 1.305 → 1.040 | 1.179 → 0.874 | 442 → 198 |
| inventory | 12 | 4/4 | 507 → 590 | +16.4% (noise) | 247 → 279 | +12.7% | 152 → 169 | +10.6% (noise) | 1.555 → 1.284 | 1.463 → 1.141 | 678 → 402 |
| flight | 12 | 4/4 | 806 → 803 | -0.5% (noise) | 216 → 206 | -5.0% (noise) | 83 → 84 | +1.1% (noise) | 0.795 → 0.803 | 0.544 → 0.554 | 78 → 79 |

## alone-none-gl → alone-new-gl

| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |
|---|---|---|---|---|---|---|---|---|---|---|---|
| menu | - | 3/4 | 175 → 175 | -0.1% (noise) | 146 → 146 | +0.5% (noise) | 128 → 129 | +0.8% (noise) | 0.488 → 0.454 | 0.984 → 0.957 | 144 → 86 |
| menufree | - | 3/4 | 1024 → 1141 | +11.5% (noise) | 504 → 553 | +9.9% (noise) | 260 → 281 | +7.9% (noise) | 0.750 → 0.658 | 0.620 → 0.558 | 138 → 80 |
| terrain | 12 | 3/4 | 712 → 831 | +16.8% | 286 → 327 | +14.2% (noise) | 143 → 176 | +22.9% | 1.014 → 0.859 | 0.692 → 0.592 | 158 → 158 |
| entities | 12 | 3/4 | 166 → 212 | +27.3% | 89 → 104 | +16.0% (noise) | 70 → 79 | +13.1% | 5.601 → 4.366 | 2.435 → 1.740 | 1820 → 1786 |
| blockentities | 12 | 3/4 | 165 → 187 | +13.1% | 97 → 105 | +7.9% (noise) | 81 → 83 | +2.6% (noise) | 5.615 → 4.973 | 2.206 → 1.858 | 3761 → 3104 |
| particles | 12 | 3/4 | 290 → 397 | +37.0% | 86 → 92 | +6.8% | 65 → 68 | +4.5% (noise) | 3.055 → 2.169 | 1.123 → 0.836 | 651 → 851 |
| hud | 12 | 3/4 | 416 → 526 | +26.6% | 189 → 201 | +5.9% (noise) | 131 → 128 | -2.6% (noise) | 1.940 → 1.468 | 1.399 → 0.990 | 692 → 412 |
| inventory | 12 | 3/4 | 376 → 489 | +30.0% | 187 → 221 | +18.7% | 133 → 145 | +8.7% (noise) | 2.197 → 1.638 | 1.707 → 1.150 | 936 → 623 |
| flight | 12 | 3/4 | 541 → 632 | +16.7% | 140 → 155 | +10.4% | 54 → 62 | +15.1% | 1.390 → 1.169 | 0.679 → 0.570 | 243 → 236 |

## Left out

- alone-new-gl/run2: someone used the PC during the run
- alone-none-gl/run1: someone used the PC during the run
- alone-none-gl/run2: someone used the PC during the run
- alone-old-gl/run2: someone used the PC during the run
- boost-new-gl/run1: someone used the PC during the run
- boost-new-gl/run2: someone used the PC during the run
- boost-old-gl/run1: someone used the PC during the run
- boost-old-gl/run2: someone used the PC during the run
- plain-gl/run2: someone used the PC during the run
- quality-new-gl/run2: someone used the PC during the run
- quality-old-gl/run2: someone used the PC during the run
