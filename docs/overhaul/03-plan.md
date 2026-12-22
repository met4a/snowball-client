# Phase 3: what we do, and what we don't

Target: all three versions, in this order: **26.2**, **1.21.11**, **1.8.9**. The tables below were decided from 26.2; what carries over to the others, and what each needs of its own, is at the end. Numbers quoted as "profile" come from Java Flight Recorder on the benchmark scenes (`profile-gl`: Snowball 2.2.0 with the FPS Boost mods) and say where time goes, not how fast anything is. Speeds are in `01-benchmark.md` and, per change, in `data/`.

## What the profile says

**Every scene is limited by the CPU, not the GPU**, on this PC (Ryzen 7 5700X, RTX 4060). So the work goes into the render thread's time and garbage, and the occlusion culler, which saves GPU time, has no case here.

| Scene | Where the render thread's time or garbage goes |
|---|---|
| terrain, menu | Binding framebuffers about 18%, clears about 11% |
| hud, inventory, menu | Text direction (bidi) 25 to 27% of all garbage; redrawing animated item icons about 12% of `hud`, with ImmediatelyFast installed |
| particles | Light lookups 20%, finding the particle's layer 11% |
| blockentities | Laying out sign text 27% of time, 34% of garbage; text width 5% |
| entities | Minecraft's own feature preparation 51%; new render states 41% of garbage |
| flight | Sodium's section lists 19% |

## Rules for every change

- One commit each, one switch each (`Engine Tweaks` in the menu), one shared gate (`perf/Optimization`): which game versions it exists for, stands down when another mod does the job, and `-Dsnowball.disable=<name>` (or `all`) keeps its mixins from loading at all.
- A/B on the same jar with that property, interleaved, at least three launches a side on the scenes it should move, plus `terrain` as a control.
- **Kept** if the runs do not overlap and it is faster, or if speed is level and it clearly cuts garbage. **Reverted** otherwise. The numbers are recorded either way.

## Our own code

None of it is copied or translated from any project. Ideas 1 to 4 are general caching techniques we also saw described in the Phase 2 notes; the code was written from our profile and vanilla's source.

| # | Change | Mechanism | Evidence | Expect it in | Overlap | Risk |
|---|---|---|---|---|---|---|
| 1 | `text-layout` | Remembers laid-out lines and widths, skips the direction pass for text with no right-to-left characters, hands glyphs over in batches | Profile: hud, inventory, blockentities | hud, inventory, blockentities, menufree | ImmediatelyFast batches drawing but still lays out every time | Stale text if an input is missed: every input is in the key, and a test compares with vanilla's own reordering |
| 2 | `particle-light` | A particle's light is looked up once a tick; the last layer is remembered | Profile: particles | particles | none | Light can be one tick (50 ms) old |
| 3 | `item-refresh` | Animated item icons are redrawn once per screen refresh, not once per frame | Profile: hud | hud, inventory | Works on top of ImmediatelyFast | Above the refresh rate nobody sees the difference; below it nothing changes |
| 4 | `framebuffers` | Clears no longer unbind and rebind; the screen is not cleared twice | Profile: terrain, menu | terrain, menufree, all others a little | OpenGL only; stands down for Iris | OpenGL state: kept to two vanilla classes |
| 5 | `pass-switches` | Fewer bindings when a pass ends and the frame is shown | Same | terrain | **ImmediatelyFast already does it**, so it stands down there | as 4 |
| 6 | Smart Culling | Stands down when Entity Culling is installed; one clock read per thing instead of two | Read in our code: two clock reads per entity, two mods testing the same thing | entities, blockentities | Entity Culling | Low |
| 7 | Main menu start | The old menu waited on the network for your profile on the render thread; the new one does not | Read in our code | Start-up when offline or on a slow line | none | Low |

**Judged again after these, from a new profile:** reusing entity render states, remembering block entity light, the notification and waypoint lookups in our HUD. Each is built only if it still shows up. **Result:** none was built. After changes 1 to 6 the slowest scene, `entities`, spends its time in Sodium building models (34%) and vanilla copying vertices to the GPU (19%), neither of which is ours to change.

## Mods and settings

| Change | Why | How it enters | Licence | Measured by |
|---|---|---|---|---|
| Sodium and Iris versions that fit each other | The launcher takes the newest of each, and on 26.2 that pair refuses to start (Sodium 0.9.4, Iris 1.11.4) | The launcher follows the exact version Iris's Modrinth entry asks for (Sodium 0.9.2) | Both downloaded unmodified, as today | Launches or does not |
| Java settings (**done**: 0.1% lows +28 to +120%, average within noise) | Mojang ships ZGC, compact object headers and string deduplication for 26.2; our launcher passed none of them | Launcher, read from Mojang's own version file, never over the player's own flags | none | `release` with and without, all scenes, lows first |
| ModernFix-mVUS in Maximum FPS (**not done**: still no 26.2 build) | The profile names a project with no 26.2 build | Launcher | LGPL-3.0, downloaded | Start-up and reload; only if it helps |
| First-run settings (**not done**: no entity shadows is within noise in every scene) | OneClient ships VSync off, unlimited FPS, no entity shadows | **Not changed silently.** They change what players see. Measured separately and offered as a visible choice only if worth it | none | Same build, settings on and off |

## Vulkan on 26.2

What already exists, read from 26.2's own source and Sodium's (`notes/sodium.md`, section 2):

- **The option.** Vanilla lists Graphics API in its own Video Settings (`VideoSettingsScreen`, `options.preferredGraphicsBackend()`): Default, OpenGL, Vulkan. Sodium shows the same option on its General page as "Prefer Vulkan". A player can choose Vulkan with or without Sodium; nothing for Snowball to add.
- **The recovery path.** If the chosen backend fails to start, vanilla logs it, closes the window and tries the other one; only if both fail does the game stop with a message. After a start that did not end cleanly, a Vulkan choice is reset to Default, which tries OpenGL first. A `--graphicsBackend` launch argument skips that reset, so the launcher must not force a backend; it doesn't.
- **What needs code** is only a different default.

**What was measured** (`data/final-26.2.md`, one PC, render distance 12): Vulkan is faster in every in-game scene. With the FPS Boost mods, against the same build on OpenGL: terrain +34%, entities +15%, signs +16%, particles +27%, HUD +61%, inventory +63%, flight +51%; 1% lows level or better everywhere.

**Decision (the user's, 2026-12-23): Vulkan is the default on 26.2 where Iris is not installed.** My advice had been to wait for an AMD card and an integrated GPU; the user chose the speed now. How it works (`vulkan-default`: `perf/DefaultBackend`, `mixin/perf/MinecraftBackendMixin`):

- **It changes only what "Default" means.** A player who picked OpenGL or Vulkan under Graphics API keeps their pick, and `options.txt` still says `default`.
- **Vulkan goes first only if Minecraft's own check finds a card that can run it.** OpenGL stays second, so a card that passes the check and still fails gets OpenGL in the same start.
- **A start that never reached the menu ends on OpenGL.** Vanilla moves Vulkan back to Default and Default on to OpenGL. With Default meaning Vulkan the first step would only fail again, so it goes straight to OpenGL. Any start that is cut short counts, also one closed by hand while loading: that player stays on OpenGL until they pick Default or Vulkan again.
- **With Iris installed nothing changes.** Iris 1.11.4, the newest for 26.2 on 2026-12-20, says so itself (read from its jar): "Iris cannot run when using Vulkan". Adding Iris later brings OpenGL back at the next start.

What is still open: no AMD, Intel or integrated graphics and no Mac was tried; Sodium's changelog calls Vulkan experimental on this version, and Mojang made it its own default only in 26.4. A mod that calls OpenGL directly can crash on Vulkan; of the mods the launcher's profiles install only Sodium and Iris contain such calls, and Sodium supports both.

**1.21.11 and 1.8.9** have no Vulkan. The two ways to add it there are ruled out (Polydium's licence; VulkanMod drops Sodium and Iris). A player who wants it has Snowball on 26.2 already. Moving Snowball to 26.4, where Vulkan is the default and newer Iris builds have a Vulkan backend (from the research in the brief, not checked here), is the clean route to Vulkan for everyone; it needs a port to Renderpearl and SDL3 and was not part of this work.

## Rejected

| Option | Why, with the evidence |
|---|---|
| Polydium, Tekst | Licence: PolyForm Shield forbids use in a competing product; Tekst needs Polydium |
| Adaptive occlusion culler | No scene is GPU-bound in the profile; needs Sodium internals; a wrong answer is missing terrain |
| Nearest-plane quad order, indirect terrain draws | Sodium's private formats; GPU and driver time are not the limit |
| Culling particles by section | Needs a Sodium internal class; light and layer lookups cost more and need none |
| Deferred sky | Snowball has its own sky module it would break; saves GPU fill we are not short of |
| OpenGL state filtering | Any raw OpenGL call from another mod breaks it; changes 4 and 5 remove the calls instead |
| Parallel particle extraction | Threading risk; change 2 first, then look again |
| Cull Fewer Leaves | Changes how trees look |
| Async Logger | A log line during play is rare |
| C2ME, Very Many Players | Only alpha or beta builds for 26.2; server-side |
| VulkanMod | Drops Sodium and Iris |
| Windows Priority Boost | Changes a system setting |
| Dropping Entity Culling for Smart Culling | Both do the same job; the installed mod wins and ours stands down (change 6) |

## 1.21.11 and 1.8.9

Added after the user put all three versions in scope (2026-12-21). Each version gets its own measurements; a change that does not help there is switched off there in `perf/Optimizations` for that version, not kept on trust.

**1.21.11** is built from the same source as 26.2 (Stonecutter), so all six changes exist there from the same code. Where 1.21.11 names or does things differently the hooks differ, written from 1.21.11's own source: its screen is cleared in `Minecraft` rather than `GameRenderer` (`MinecraftClearMixin`), its clear call takes a packed colour, and a few methods have other names. Same mods in the profile, in the versions the launcher installs for 1.21.11 (`mod-manifest.json`). Measured with the same scenes and world recipe.

**1.8.9** has a different renderer (immediate-mode OpenGL, no Sodium, no ImmediatelyFast, no Entity Culling), so none of the 26.2 hooks apply. Its own list, from reading its source with the same scenes in mind; each is measured like the others:

| Change | Mechanism | Why |
|---|---|---|
| `text-layout` | A line drawn unchanged more than 8 times is recorded once as an OpenGL display list and replayed; obfuscated (§k), struck-through and underlined text, mixed font pages and right-to-left text are left to the game | Every letter costs about 12 immediate-mode calls, every frame |
| `sign-text` | A sign's lines are fitted to its width once, not every frame | Every visible sign re-wraps and re-formats its four lines each frame |
| `particle-light` | Light once per tick, as on 26.2 | Looked up for every particle every frame |
| ~~`error-checks`~~ | `glGetError` once per tick instead of twice per frame | Each call makes the driver finish its queued work. **Measured and dropped:** uncapped menu +8.8%, signs -1.6%, every other scene within noise (`data/ab-code-1.8.9.md`) |
| Smart Culling | One clock read per check (shared code) | As on 26.2; 1.8.9 has no Entity Culling to step aside for |

Left alone on 1.8.9: particles are removed with a list search each tick (O(n·m)); changing the list type touches code other mods hook.
