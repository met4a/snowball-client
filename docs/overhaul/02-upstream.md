# Phase 2: what the upstream projects do

Read from source on 2026-12-20, in our own words, no code copied. Full notes: [`notes/polydium.md`](notes/polydium.md), [`notes/oneclient.md`](notes/oneclient.md), [`notes/sodium.md`](notes/sodium.md), [`notes/mods-catalogue.md`](notes/mods-catalogue.md).

| Repo | Commit studied | Head when read |
|---|---|---|
| Polyfrost/Polydium | `36733f0c` (1.4.46) | `bb967271` (1.4.48) |
| Polyfrost/OneLauncher | `acbdd2de` (2.16.0) | same |
| Polyfrost/polyplus | `0af9858c` (2.7.6) | `7d02e3a6` (2.7.7) |
| Polyfrost/DataStorageV2 | `a69b013f` | `f35b47a0` |
| CaffeineMC/sodium | `aa9d23a0` (dev) | `26.2/stable` at `53355662` (0.9.4) is the branch that matters here |

None of these projects publishes a benchmark with stated conditions.

## What makes OneClient fast, by the evidence

1. **Sodium.** Their own text says so.
2. **First-run settings**: VSync off, unlimited FPS, entity shadows off. This is configuration, not code, and any comparison must hold it equal.
3. **Polydium**, several hundred small savings on top of vanilla and Sodium.
4. **JVM policy**, mostly about stutter.

On 26.2 Polydium has **no Vulkan backend of its own**; vanilla has one, and Sodium runs on it.

## Polydium mechanisms that fit Snowball

Paths are in Polydium at `36733f0c`, under `src/main/java/org/polyfrost/polydium/`. "Target" is the vanilla 26.2 class that would be hooked. Polydium is PolyForm Shield: ideas only, never code.

| # | Mechanism | Saves | Costs and risk | Target (26.2) | Needs | Already done by a mod we may ship? | Upstream path |
|---|---|---|---|---|---|---|---|
| 1 | Prepared-text cache | CPU and garbage for all repeated text | Memory; stale text if an input is missing from the key | `Font.prepareText` | none | ImmediatelyFast speeds up text drawing, not its layout (see the profile in `03-plan.md`) | `client/perf/PreparedTextCache.java` |
| 2 | Text-width cache | CPU in layout | Small | `Font.width(String)` | none | no | `client/perf/TextWidthCache.java` |
| 3 | Left-to-right shortcut | CPU and garbage per string | Must detect every right-to-left character | `FormattedBidiReorder.reorder` | none | no | `client/perf/LtrText.java` |
| 4 | GUI item redraw only on change, glint as an overlay | GPU passes, CPU | Ten cooperating hooks | `GuiItemAtlas`, `GuiRenderer`, item model wrappers | none | partly, unclear | `client/perf/GuiItemBake.java`, `GuiItemGlint.java` |
| 5 | Particle light cached per tick | Chunk lookups, allocation | Small | `Particle.getLightCoords` | none | no | `mixin/client/perf/MixinParticleLightCache.java` |
| 6 | Fast particle extraction, recent-layer lookup | CPU | Subclass overrides must keep vanilla's path | `SingleQuadParticle`, `QuadParticleRenderState` | none | no | `client/perf/ParticleFastExtract.java` |
| 7 | Parallel particle extraction | CPU in storms | Threading; must stand down for Iris data | `QuadParticleGroup` | none | no | `client/perf/ParticleParallelExtract.java` |
| 8 | Particle culling by section, batched writes | CPU | Uses Sodium implementation classes | `QuadParticleGroup` | exact Sodium | Sodium writes the vertices | `mixin/client/perf/sodium/MixinParticleSectionCull.java` |
| 9 | Entity render-state reuse | Garbage | A field that is not reset leaks between frames | `EntityRenderer.createRenderState` | none | no | `client/perf/EntityStateReuse.java` |
| 10 | Block entity light cache | Chunk lookups | Invalidation; off with dynamic lights | `BlockEntityRenderState.extractBase` | none | no | `client/perf/BlockEntityLight.java` |
| 11 | Feature submission: pose pool, GPU buffer pool, empty phases | CPU, garbage | Small each | `SubmitNodeCollection`, `StagedVertexBuffer` | none | no | `client/perf/SubmitPosePool.java` |
| 12 | Outline gate | One clear and one blend per frame | Small | `LevelRenderer` | none | no | `mixin/client/perf/MixinEntityOutlineGate.java` |
| 13 | Deferred sky | GPU fill | Breaks custom skies; Snowball has one | `LevelRenderer`, `SkyRenderer` | none | no | `mixin/client/perf/MixinDeferredSky.java` |
| 14 | Occlusion culling from last frame's depth | GPU | About 1,850 lines; wrong answers show as missing terrain | terrain draw | exact Sodium | Sodium culls by graph | `client/perf/OcclusionCuller.java` |
| 15 | Nearest-plane quad order, indirect terrain draws | GPU; driver CPU | Sodium's private formats | chunk meshing and drawing | exact Sodium | no | `client/perf/NearestPlaneOrder.java`, `SodiumGlIndirect.java` |
| 16 | OpenGL state filtering | Driver CPU per draw | Any raw OpenGL call from a mod breaks it | `GlCommandEncoder` | OpenGL only | no | `mixin/client/perf/opengl/` |
| 17 | Start-up: no profile wait, zip index, pipelines after a reload | Start-up, reload | Small to medium | `Gui`, `FilePackResources`, `ShaderManager` | none | ModernFix covers some | `client/perf/StartupBackground.java`, `ZipPackIndex.java` |
| 18 | One gate for every hook: kill switch, stand-down table, exact Sodium list | Support cost | none | mixin plugin | none | Snowball has no plugin today | `mixin/PolydiumMixinPlugin.java` |

**Which of these are worth building is decided by Snowball's own profile, in `03-plan.md`**, not by this table.

Numbers 8, 14 and 15 hook Sodium's implementation classes. The brief rules those out unless a gain truly needs them.

## Sodium, the parts that matter

- **26.2 gets 0.9.4** (release, 2026-12-08). It refuses Iris 1.11.4 and older, and 1.11.4 is the newest Iris for 26.2. So shader packs need **Sodium 0.9.2 with Iris 1.11.4**.
- It exposes vanilla's OpenGL or Vulkan choice as a "Graphics API" option. Sodium's changelog calls its Vulkan support experimental.
- **No public call answers "is this position visible"**, so anything of ours that wants section visibility would need an internal class.
- With Sodium installed, vanilla's visible-section list is not used. Anything of ours reading it would be wrong.
- Sodium already culls entities and block entities by visible section, skips chunks behind fog and animates only visible textures. We must not add those again.

## OneClient's Performance bundle for 26.2

37 mods, all on by default. "Overlap" is against what Snowball's launcher installs. Licences and hashes: [`02-licences.md`](02-licences.md) and the note's appendix.

### Helps the client's frame time or start-up

| Mod | What it changes | Overlap or conflict | Candidate for Snowball? |
|---|---|---|---|
| Sodium | Chunk renderer, vertex writing | Base for everything | Already in every profile |
| ImmediatelyFast | Batching of text, items, entities | none | Already in FPS Boost |
| Entity Culling | Line-of-sight test for entities | **Snowball's Smart Culling does the same job** | Already in FPS Boost; licence question open |
| FerriteCore | Memory | none | Already in every profile |
| ModernFix-mVUS | Start-up, memory | Same mod id as ModernFix | Yes: Maximum FPS names a project with no 26.2 build |
| Optimized Block Entities | Draws chests, signs as chunk geometry | Alternative to Better Block Entities | To be measured |
| Particle Core | Particle culling and limits | Snowball's particle limiter; needs two libraries | To be judged against our own particle work |
| Gnetum | Draws the HUD over several frames | HUD shows older data by design | To be measured |
| Ixeris | Input polling on another thread | none | To be measured |
| Cull Fewer Leaves | Hides inner leaf faces | Conflicts with MoreCulling; changes the look slightly | No: visual change |
| Async Logger | Log writing on another thread | none | No: a log line is rare in play |
| Tekst | Text drawing | Needs Polydium | **Ruled out** (licence) |
| Polydium | see above | Needs OneConfig | **Ruled out** (licence) |
| Faster Shadow Mapper | Shader shadows | Built into Iris since 1.11.2 | No |
| GLA, macOS Input Fixes, Slipstream | macOS only | none | No: not testable here |
| Windows Priority Boost | Registers the game for scheduling priority | none | Changes a system setting; not proposed |
| Language Reload, Quick Pack | Resource loading | none | Start-up only |
| Fast Server Pings | Server list | none | No frame effect |

### Helps only or mostly the integrated server (singleplayer)

Lithium (some client ticking too), C2ME (alpha or beta builds only), ScalableLux (both sides), Very Many Players (alpha only), zFastNoise, zFastSurface, zMaterial Rule Compiler.

### Server-only

ServerCore, Structure Layout Optimizer. In a client they only act on the integrated server.

### No speed of their own

Iris, Poly+, Debugify, Sodium Extra, Sciophobia, Sodium Shadowy Path Blocks, Log Cleaner.

## OneClient's launch policy against Snowball's

| | OneLauncher | Snowball launcher 2.2.0 | Mojang's own 26.2 defaults |
|---|---|---|---|
| Collector | G1, 50 ms target; ZGC only with 12+ threads, 8 GB+ heap, RAM at least 3x the heap | none chosen (Java picks G1) | ZGC |
| `-Xms` | at most 512 MB | at most 1 GB | 2 GB, pre-touched |
| `-Xmx` | 1.5 to 4 GB by RAM | a quarter of RAM, 2 to 8 GB | 4 GB |
| Compact object headers | Java 24+ | no | yes |
| Java 25 floor | 25.0.5 (older builds can corrupt the heap with G1) | none | not applicable |
| GPU on Windows | Dedicated, through the registry | not set | not set |

## OneClient's menu, for contrast

Its title screen is a "lobby": a real 3D level with avatars, a page bar and a chat dock. Facts that shaped our requirements, none of it copied:

- It shows no reason when multiplayer is disabled, and we found no demo mode. Snowball keeps both.
- Its preview's dragged pitch is never used, so dragging up and down does nothing.
- It lifts the menu's FPS cap to refresh rate + 60 and ignores a lower limit the player chose. Snowball takes the lower of the two.
- If its page fails to start it falls back to vanilla's title screen. Worth having.
