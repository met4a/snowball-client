# Snowball overhaul: report

Every speed below comes from benchmark runs made on 2026-12-21 on one PC, with raw files in `data/runs/` and the protocol in `01-benchmark.md`. The branch is `overhaul/perf-and-menu`: local, not pushed, not released.

## Outcome

**Snowball is faster on all three versions, and the new main menu is in.** Everything is built into Snowball's own jar.

- **With the launcher's FPS Boost mods**, on OpenGL, the new build runs 11 to 27% faster than 2.2.0 on 26.2 and 5 to 26% faster on 1.21.11, in every in-game scene. Against plain Minecraft that makes 26 to 103% more FPS on 26.2 and 25 to 70% on 1.21.11.
- **Snowball with no other mods** used to be level with plain Minecraft or slower. On 26.2 with OpenGL it is now 11 to 39% faster in the world and 7 to 8% slower with every HUD module on (2.2.0: 18 to 20% slower).
- **1.8.9**: sign-heavy views +19%, particle-heavy views +28% over 2.2.0; everything else is level.
- **26.2 now starts on Vulkan where Iris is not installed** (your decision of 2026-12-23). It ran 15 to 63% faster than OpenGL with the same mods, which makes 89 to 133% over plain Minecraft on its own default; Snowball alone gets 27 to 54%. It was measured on one NVIDIA card only, and falls back to OpenGL when it can't start.
- **No gain:** start-up and resource reloads are level, and 1.8.9 starts about 0.2 s slower from cold. The new menu costs 0.04 to 0.13 ms more per frame than the old one.
- **Measured less than planned:** the PC was powered off with 23 of the 80 launches on 26.2 still to go, and render distance 32 was never measured. Details under "Not verified".

## What changed

All of it is in Snowball's own jar, on every version it applies to. Sodium, Iris and the other mods stay unmodified downloads by the launcher.

| Change | Versions | What it does | Commit |
|---|---|---|---|
| Remember text (`text-layout`) | 26.2, 1.21.11, 1.8.9 | Text that did not change since the last frame keeps its laid-out glyphs (26.2, 1.21.11); on 1.8.9 a line drawn unchanged more than 8 times is recorded once as a display list | `be81fca`, `02322c9`, `8c8a382` |
| Particle light (`particle-light`) | all three | A particle's light is looked up once per tick, not once per frame | `e484020`, `08e4f9e` |
| Animated items (`item-refresh`) | 26.2, 1.21.11 | Enchanted and animated items in menus and the HUD are redrawn once per screen refresh | `ed4092c` |
| Cheaper clears (`framebuffers`) | 26.2, 1.21.11 | Whole-screen clears that change nothing are skipped | `9246235` |
| Fewer buffer switches (`pass-switches`) | 26.2, 1.21.11 | OpenGL passes stay on one framebuffer instead of switching back to the window's in between | `52eb9c3` |
| Sign text (`sign-text`) | 1.8.9 | A sign's lines are fitted to its width once, not every frame | `673b9ec`, `c51ad80` |
| Smart Culling steps aside | 26.2, 1.21.11 | When Entity Culling is installed, Snowball's own culler stops, so the two don't do the same job | `b072505` |
| Vulkan by default (`vulkan-default`) | 26.2 | Graphics API on Default starts on Vulkan. Not with Iris, not when Minecraft finds no card for it, not after a failed start; a player's own pick is kept | `67a8770` |
| New main menu | all three | Large 3D preview of the signed-in player's skin, turned with the mouse or keys; Snowball's look; every vanilla destination kept | `44c26b4`, `e20e280`, `68b107c` |
| Launcher: matching mod versions | launcher | Installs the exact Sodium that Iris was built for. 2.2.0's Visual Quality profile did not start on 26.2 (Sodium 0.9.4 with Iris 1.11.4) | `36d6f76` |
| Launcher: Mojang's Java settings | launcher, Minecraft 26.2 and newer | Passes the settings in Mojang's own version file (ZGC, compact object headers), which the launcher used to drop. Only with 4 GB of memory or more, and never when the player chose a garbage collector | `a064385` |

One gate decides every engine change (`perf/OptimizationPlugin`): the Minecraft version its hooks were written for, the mods that already do the same job (it stands down for Polydium, Iris, ImmediatelyFast and others, per change), the player's setting, and a JVM kill switch.

## Numbers

Conditions: Ryzen 7 5700X, RTX 4060 (driver 621.01), 32 GB, Windows 11 build 26300, Balanced power plan, 1920×1080 window on a 180 Hz display, VSync off, frame limit off, render distance 12 unless stated. Java 25.0.4 for 26.2, 21.0.12 for 1.21.11 and 1.8.9, the launcher's heap settings (`-Xms1024M -Xmx7680M`). Interleaved launches, 60 s warm-up, 10 s settle, 20 s measured per scene. Undisturbed launches a setup: 3 or 4 on 26.2 (2 for 2.2.0 alone on OpenGL), 3 or 4 on 1.21.11, 5 on 1.8.9. A difference counts only when the setups' launches don't overlap; the rest is marked *noise*.

Setups: **plain** is Minecraft with Fabric Loader and Fabric API. **Snowball alone** adds Snowball. **With mods** is Snowball with the launcher's FPS Boost profile (Sodium, Lithium, FerriteCore, ImmediatelyFast, Entity Culling; on 26.2 and 1.21.11 Maximum FPS installs the same, as ModernFix has no build there). **Visual Quality** is the launcher's profile of that name (Sodium, Iris, FerriteCore, ImmediatelyFast), with no shader pack on. Exact versions in `mod-manifest.json`. **old** is released 2.2.0, **new** is this branch. Every setup also carries the benchmark's own small mod.

### 26.2, OpenGL: average FPS, change from plain Minecraft

| Scene | Plain | Snowball alone, 2.2.0 | Snowball alone, new | With mods, 2.2.0 | **With mods, new** | Visual Quality, 2.2.0 | Visual Quality, new |
|---|---|---|---|---|---|---|---|
| Terrain | 785 | 792 (*noise*) | 909 (+16%) | 1056 (+35%) | **1170 (+49%)** | 1032 (+32%) | 1044 (+33%) |
| 400 mobs | 166 | 161 (*noise*) | 231 (+39%) | 298 (+79%) | **338 (+103%)** | 303 (+82%) | 299 (+80%) |
| Signs, chests, banners | 178 | 189 (*noise*) | 197 (+11%) | 277 (+56%) | **336 (+89%)** | 275 (+54%) | 288 (+61%) |
| Particles | 298 | 293 (*noise*) | 397 (+33%) | 348 (+17%) | **443 (+48%)** | 320 (+7%) | 418 (+40%) |
| Every HUD module | 634 | 506 (−20%) | 592 (−7%) | 650 (*noise*) | **813 (+28%)** | 655 (*noise*) | 729 (+15%) |
| The same, inventory open | 548 | 451 (−18%) | 506 (−8%) | 572 (*noise*) | **689 (+26%)** | 561 (*noise*) | 635 (+16%) |
| Flying into new chunks | 660 | 663 (*noise*) | 743 (+12%) | 909 (+38%) | **1015 (+54%)** | 892 (+35%) | 893 (+35%) |

Snowball draws a dozen HUD widgets that plain Minecraft has none of, which is why the two HUD scenes start below it.

### 1.21.11, OpenGL: average FPS, change from plain Minecraft

| Scene | Plain | Snowball alone, 2.2.0 | Snowball alone, new | With mods, 2.2.0 | **With mods, new** | Visual Quality, 2.2.0 | Visual Quality, new |
|---|---|---|---|---|---|---|---|
| Terrain | 738 | 710 (*noise*) | 831 (*noise*) | 890 (+20%) | **986 (+34%)** | 907 (+23%) | 937 (+27%) |
| 400 mobs | 175 | 164 (−6%) | 212 (+21%) | 281 (+60%) | **298 (+70%)** | 269 (+54%) | 275 (+58%) |
| Signs, chests, banners | 174 | 163 (*noise*) | 187 (*noise*) | 246 (+41%) | **272 (+56%)** | 210 (+21%) | 226 (+30%) |
| Particles | 295 | 292 (*noise*) | 397 (+35%) | 344 (+16%) | **433 (+47%)** | 258 (−13%) | 323 (*noise*) |
| Every HUD module | 563 | 417 (−26%) | 526 (*noise*) | 561 (*noise*) | **701 (+25%)** | 578 (*noise*) | 686 (+22%) |
| The same, inventory open | 468 | 381 (−19%) | 489 (*noise*) | 493 (*noise*) | **598 (+28%)** | 507 (*noise*) | 590 (+26%) |
| Flying into new chunks | 583 | 564 (*noise*) | 632 (*noise*) | 790 (+36%) | **832 (+43%)** | 806 (+38%) | 803 (+38%) |

### New build against 2.2.0, both with mods

| Scene | 26.2 average | 26.2 1% low | 26.2 average, Vulkan | 1.21.11 average | 1.21.11 1% low |
|---|---|---|---|---|---|
| Terrain | +10.8% | *noise* | *noise* | +10.8% | *noise* |
| 400 mobs | +13.4% | +11.4% | *noise* | +6.1% | *noise* |
| Signs, chests, banners | +21.2% | +26.0% | +17.4% | +10.3% | *noise* |
| Particles | +27.2% | *noise* | +28.0% | +26.1% | +7.1% |
| Every HUD module | +25.2% | +21.6% | +17.7% | +25.0% | +25.8% |
| The same, inventory open | +20.4% | +13.9% | +16.3% | +21.5% | +11.7% |
| Flying into new chunks | +11.6% | +10.7% | *noise* | +5.2% | *noise* |

On Vulkan the OpenGL-only changes have nothing to do, so terrain and flying stay level.

### 1.8.9 (no mods exist for it)

| Scene | Plain | 2.2.0 | New | New against 2.2.0 | 1% low |
|---|---|---|---|---|---|
| Terrain | 450 | 450 | 441 | *noise* | −3.9% |
| Mobs | 135 | 129 | 131 | *noise* | *noise* |
| Signs, chests | 122 | 118 | 141 | **+18.7%** | +26.7% |
| Particles | 279 | 271 | 348 | **+28.3%** | *noise* |
| Every HUD module | 540 | 372 | 379 | *noise* | *noise* |
| The same, inventory open | 444 | 321 | 326 | *noise* | *noise* |

### 26.2: Vulkan against OpenGL, new build with mods

| Scene | OpenGL | Vulkan | Change | 1% low | Vulkan against plain Minecraft on OpenGL |
|---|---|---|---|---|---|
| Terrain | 1170 | 1569 | +34% | +44% | +100% |
| 400 mobs | 338 | 387 | +15% | *noise* | +133% |
| Signs, chests, banners | 336 | 390 | +16% | *noise* | +119% |
| Particles | 443 | 562 | +27% | +11% | +89% |
| Every HUD module | 813 | 1310 | +61% | +59% | +107% |
| The same, inventory open | 689 | 1121 | +63% | +54% | +105% |
| Flying into new chunks | 1015 | 1536 | +51% | +46% | +133% |

Most of this is Minecraft's and Sodium's own work: plain Minecraft gains 18 to 60% from Vulkan too.

What a player gets on 26.2 without Iris, now that Vulkan is the default (average FPS, change from plain Minecraft on its own default, OpenGL):

| Scene | Plain, OpenGL | Plain, Vulkan | Snowball alone, Vulkan | With mods, Vulkan |
|---|---|---|---|---|
| Terrain | 785 | 1202 (+53%) | 1189 (+51%) | **1569 (+100%)** |
| 400 mobs | 166 | 240 (+45%) | 238 (+43%) | **387 (+133%)** |
| Signs, chests, banners | 178 | 210 (+18%) | 227 (+27%) | **390 (+119%)** |
| Particles | 298 | 370 (+24%) | 460 (+54%) | **562 (+89%)** |
| Every HUD module | 634 | 1011 (+60%) | 944 (+49%) | **1310 (+107%)** |
| The same, inventory open | 548 | 866 (+58%) | 822 (+50%) | **1121 (+105%)** |
| Flying into new chunks | 660 | 998 (+51%) | 981 (+49%) | **1536 (+133%)** |

These runs chose Vulkan with a launch argument, before it was the default. The renderer is the same either way.

### Which change gave what

Each change against itself switched off (3 launches a side, quick settings; full tables in `data/ab-code-*.md`):

| Change | 26.2 | 1.21.11 | 1.8.9 |
|---|---|---|---|
| `text-layout` | signs +12.0%, inventory +10.3%, HUD +9.9% | signs +9.5%, HUD +5.0% | signs +7.2% (final runs) |
| `particle-light` | particles +34.7%, mobs +15.1% | particles +21.8% | particles +31.5% |
| `item-refresh` | HUD +17.6%, inventory +14.4% | HUD +13.0%, inventory +9.7% | – |
| `framebuffers` | terrain +13.4%, others +7 to 13% | terrain +8.1% | – |
| `pass-switches` (Snowball alone) | HUD +19.2%, flying +12.8%, terrain +11.6% | HUD +14.5%, particles +11.2%, terrain +11.1% | – |
| `sign-text` | – | – | signs +9.8%, 1% low +22.9% |
| Smart Culling steps aside | mobs +6.5%, signs +4.3% | same code, not measured alone | – |

### Java settings (26.2, new build with mods, launcher's settings against Mojang's)

0.1% lows: terrain +45%, HUD +43%, inventory +28%, flying +120%, and flying's 1% low +21%. Average FPS moved by −6 to +1%, all within noise, though six of the seven scenes leaned down. So this buys steadiness, not average speed. Compact object headers alone changed nothing.

### New main menu

Old and new at 1920×1080 and 1280×720 for each version: `screenshots/menu/`. Cost of a frame with no frame cap, Snowball alone:

| Version | 2.2.0 | New | CPU | GPU |
|---|---|---|---|---|
| 26.2 | 0.67 ms | 0.76 ms | 0.49 → 0.46 ms | 0.25 → 0.20 ms |
| 1.21.11 | 0.84 ms | 0.88 ms (*noise*) | 0.61 → 0.66 ms | 0.52 → 0.56 ms |
| 1.8.9 | 1.15 ms | 1.27 ms | 0.85 → 0.93 ms | 0.44 → 0.58 ms |

The menu is now capped at the monitor's refresh rate instead of Minecraft's 60 FPS (30 on 1.8.9). That makes the model turn smoothly; it is a cap, not a speed gain, and the graphics card does more work on the menu than before.

### Start-up (median of 5 cold launches; ranges in `data/final-startup.md`)

| Version | Plain | Snowball alone, 2.2.0 → new | With mods, 2.2.0 → new |
|---|---|---|---|
| 26.2 | 14.2 s | 14.3 → 14.4 s | 15.0 → 14.8 s |
| 1.21.11 | 20.9 s | 21.1 → 21.0 s | 21.9 → 21.9 s |
| 1.8.9 | 8.5 s | 8.57 → **8.78 s** | – |

Only 1.8.9's difference is outside the noise. Resource reloads are level (about 1.0 s; 0.6 s on 1.8.9).

## What was checked

- **Build and tests:** all three versions build. Before the Vulkan default, 26.2 and 1.21.11 had 321 tests each, 0 failures, 1 skipped as before; its own results are below. Launcher: 226 tests, 0 failures. 1.8.9 has no unit tests of its own.
- **In the game:** the game tests on 26.2 and 1.21.11 passed: singleplayer world, menu switch, every screen the menu links to. 1.8.9's menu was checked by launching it and looking at screenshots. They ran again for 2.3.0: 26.2 on OpenGL and on Vulkan, 1.21.11 on OpenGL, all passed.
- **Logs:** every benchmark launch ended cleanly, with no mixin conflicts and the same warnings as 2.2.0. The new menu adds one log error for an account that can't reach Realms ("Couldn't connect to realms"), the same one plain Minecraft logs.
- **Vulkan and OpenGL:** every scene drew correctly on both with all changes on. The window was also resized 30 times in a row on Vulkan, without an error. The game tests first crashed there (`VK_ERROR_DEVICE_LOST`) because of a fault in Fabric's test API, which players don't have; the test mod now guards against it (`52bf4d4`).
- **The Vulkan default:** 26.2 was started to the main menu eight times on 2026-12-23, windowed. Default gives Vulkan, alone and with the FPS Boost mods. OpenGL is used with Iris, with "Prefer OpenGL" picked, with the Engine Tweaks switch off, with no Vulkan driver (no failed attempt, no error), and after a start that never reached the menu, whether the setting was Default or Vulkan. No new warnings or mixin trouble. After this change 26.2 passes 327 tests and 1.21.11 321, 0 failures, 1 skipped each; 1.21.11's jar contains none of it.
- **Skin:** a real skin with outer layer and cape was shown correctly, using a public account.
- **Review:** a fresh read-only review of the whole diff found six faults, all on 1.8.9, all fixed (`data/review-fixes-1.8.9.md`).

## Tried and dropped

| What | Version | Result | Data |
|---|---|---|---|
| `glGetError` once per tick instead of twice per frame | 1.8.9 | Uncapped menu +8.8%, signs −1.6%, every other scene within noise: not worth a mixin | `data/ab-code-1.8.9.md` |
| Asking the driver before every replayed text line whether another mod is recording | 1.8.9 | Signs −31%, HUD −19%: each query waits for the driver. The check stays where a line is recorded | `data/review-fixes-1.8.9.md` |
| Entity shadows off as a default | 26.2 | Within noise in every scene, and it changes how the game looks | `data/final-26.2.md` |
| Compact object headers without ZGC | 26.2 | Within noise in every scene | `data/final-26.2.md` |
| Polydium, Tekst | 26.2 | Not used: PolyForm Shield forbids use in a competing product | `02-licences.md` |
| Occlusion culler, indirect terrain draws, deferred sky, OpenGL state filtering and others | 26.2 | Not built: no scene is GPU-bound, or they need Sodium's internals | `03-plan.md`, "Rejected" |

## Not verified

- **FPS with mods without Entity Culling.** Every "with mods" number was measured with Entity Culling 1.12.3, which the profile no longer installs since 2.3.0. Snowball's Smart Culling does that job now; the difference was not measured. "Snowball alone" and Visual Quality are not affected.
- **Render distance 32**: not measured on any version.
- **26.2 has fewer launches than the five planned.** 2.2.0 alone on OpenGL has only two, so "alone, 2.2.0 against new" on 26.2 is the weakest comparison here.
- **Other hardware**: one PC, one NVIDIA card. No AMD, Intel or integrated graphics and no slower processor. On Macs only that the game starts was checked, on GitHub's machines: 26.2 does on Apple Silicon, on Vulkan, and closes on Intel, as it did with 2.2.0. This matters most for the Vulkan default.
- **Java settings**: measured with a 7.5 GB heap and 16 processor threads. ZGC works alongside the game, so a 4-thread PC may lose average FPS.
- **The disclaimer line on 1.8.9** passes its test but has not been seen in the game. The 1.8.9 menu pictures predate it.
- **1.8.9's extra 0.2 s**: the likely cause is painting the new menu's background, which takes 0.23 to 0.25 s the first time in a fresh Java process. Not confirmed in the game.
- **Multiplayer**: joining a server from the new menu was not tried. Your own signed-in skin was not tested either.
- **OneClient** was not run as a reference.
- **Mod Menu's entry** was checked on 1.21.11 only.

## Risks

- **1.8.9 text from display lists.** A mod that records the game's text into a display list of its own keeps a call to one of Snowball's lists, which Snowball may later delete or re-record. No such mod is known; the kill switch covers it.
- **1.8.9 speed depends on the driver's mode.** For twenty minutes on 2026-12-21 the same jars ran 1.8.9's sign scene at 205 FPS instead of about 130, and in that mode text-layout cost 6% instead of gaining 8% (`data/review-fixes-1.8.9.md`). Every final run records `gl_query_ns` to show which mode it had, and all but one of the 25 final 1.8.9 launches were in the usual one.
- **Hooks are written for one game version each.** The gate checks the exact version and stands a change down on any other, so a game update turns the changes off rather than breaking them.
- **Vulkan on 26.2 is experimental**, by Sodium's own description, and Snowball now starts on it. If it can't start, the player gets OpenGL in the same start; if the game dies before the menu, OpenGL from the next start on. A crash later, in a world, does not switch back by itself: the player has to pick "Prefer OpenGL".
- **Other mods on Vulkan.** A mod that calls OpenGL directly can crash there. None of the launcher's profile mods does, apart from Sodium, which supports both, and Iris, which keeps the game on OpenGL.
- **Exclusive fullscreen on Vulkan** was listed by Mojang as not working in the 26.2 snapshots (MC-307383); whether the release fixed it was not checked.
- **Mojang's Java settings** use more processor time in the background in exchange for shorter pauses.

## Licences

Nothing Snowball ships needs a permission: no third-party code is bundled or copied. Settled in 2.3.0 (`02-licences.md`):

1. **Entity Culling** is out of the launcher profiles, and the launcher removes the copy a profile installed earlier. Smart Culling does the job.
2. The **1.8.9 client jar** carries Snowball's `LICENSE`, like the other two.
3. **`lazy-val`**'s licence text ships with the launcher, in `THIRD_PARTY_NOTICES.md`.

## How to switch each change off

- **In the game:** Snowball menu → FPS Boost → Engine Tweaks lists every change on this version, each with its own switch, applied at once (Vulkan by default: at the next start). Turning the module off turns them all off.
- **At launch:** `-Dsnowball.disable=<id>[,<id>…]` with the ids in the first table, or `-Dsnowball.disable=all`. The game log names what is on.
- **Smart Culling stepping aside:** remove Entity Culling, or turn Smart Culling off.
- **New main menu:** Snowball menu → Menu & Accessibility → "Snowball main menu" off shows Minecraft's title screen.
- **Launcher versions:** the profile's mod list; a mod with no matching version is installed as before.
- **Java settings:** put `-XX:+UseG1GC` in the instance's JVM arguments, and the launcher adds none of Mojang's.

## Switching back to OpenGL on 26.2

- **One player:** Options → Video Settings → Graphics API → "Prefer OpenGL", then restart.
- **Everyone:** take `VULKAN_DEFAULT` out of `perf/Optimizations.ALL`, and `DefaultBackendTest` with it. "Default" is then Minecraft's own again.
