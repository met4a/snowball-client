# Sodium study notes

Read-only study of CaffeineMC/sodium, in our own words. No Sodium code is copied here.

**Branch tips read:** `26.2/stable` 53355662 (2026-12-08), `1.21.11/stable` 2acb1f86, `dev` aa9d23a0 (Minecraft 26.4). Everything is from `26.2/stable` unless a branch is named.
**Vanilla facts** come from the local Loom sources jar for 26.2 (`client/.gradle/loom-cache/.../minecraft-merged-043a8b3edf-26.2-sources.jar`), marked [vanilla].
**Nothing was run.** These are source-reading findings. Conflict statements mean "the injection points do / do not overlap", not "tested together in game".

Path shorthand:
- `MAIN/` = `common/src/main/java/net/caffeinemc/mods/sodium/`
- `MIXIN/` = `MAIN/mixin/`
- `API/` = `common/src/api/java/net/caffeinemc/mods/sodium/api/`
- `BOOT/` = `common/src/boot/java/net/caffeinemc/mods/sodium/client/compatibility/`

## Short version

- 26.2 gets Sodium **0.9.4**; 1.21.11 gets **0.8.15**. Both match what our launcher pins (`snowball-launcher.md`).
- **Yes, 26.2 has a Graphics API option.** It is vanilla's own setting shown on Sodium's screen. Sodium's changelog calls its Vulkan support experimental.
- **There is no public visibility query.** `SodiumWorldRenderer.isBoxVisible` exists and is `public`, but it is internal and outside the API jar.
- Sodium has **no mixin** in ParticleEngine, SkyRenderer, WeatherEffectRenderer, EntityRenderDispatcher, LivingEntityRenderer, BlockEntityRenderDispatcher, GuiRenderer, LoadingOverlay or LightmapRenderStateExtractor. No Snowball mixin targets a method Sodium overwrites.
- Biggest trap: with Sodium installed, vanilla's `LevelRenderer.isSectionCompiledAndVisible` only means "section is built", and vanilla's visible-section list is not used.

## 1. Version, licence, metadata

| | 26.2/stable | 1.21.11/stable | dev |
|---|---|---|---|
| Sodium | 0.9.4 | 0.8.15 | 0.9.4 |
| Minecraft | 26.2 | 1.21.11 | 26.4 |
| Java toolchain | 25 | 21 | 25 |

- Versions are in `buildSrc/src/main/kotlin/BuildConfig.kt`, not in `gradle.properties` (that only holds JVM flags). Java is in `buildSrc/src/main/kotlin/multiloader-base.gradle.kts`.
- **Licence:** PolyForm Shield 1.0.0, `LICENSE.md`; `fabric.mod.json` says `Polyform-Shield-1.0.0`. The switch is commit d70c1042, 2024-04-06. The file states no separate effective date. Before that the repo had LGPL/GPL texts (b3ff4fff, 2023-12-08). The licence file is the same on all three branches. Some files are third-party (`thirdparty/NOTICE.txt`).
- Sodium bundles the Fabric API modules it needs (`fabric/build.gradle.kts`).

`fabric/src/main/resources/fabric.mod.json`:

| | 26.2 | 1.21.11 | dev |
|---|---|---|---|
| depends minecraft | `~26.2` | none declared | `26.4.x` |
| depends fabricloader | `>=0.16.0` | `>=0.16.0` | `>=0.16.0` |
| depends block getter/view | `fabric-block-getter-api-v2 *` | `fabric-block-view-api-v2 *` | `fabric-block-getter-api-v2 *` |
| depends fluids | `fabric-rendering-fluids-v1 >=2.0.0` | same | same |
| depends resource loader | `-v0 *` | `-v0 *` | `-v1 *` |
| **breaks iris** | **`<=1.11.4`** | **`<=1.10.7`** | **`<=1.12.0`** |
| breaks fabric-api | `<0.145.1` | `<0.140.0` | `<0.145.1` |
| breaks sodium-extra | `<0.8.0` | `<0.8.0` | `<0.8.0` |
| breaks reeses-sodium-options | `<=2.2.0` | `<2.0.2` | `<=2.2.0` |
| breaks moreculling | `<1.6.0-beta.2` | `<1.6.0-beta.2` | `<1.9.2` |

- Breaks in every version on all three: `embeddium`, `optifabric`, `canvas`, `vulkanmod`, `sodium-blendingregistry`, `ocrenderfix_sodium`.
- 26.2 also breaks `betterblockentities <=1.3.9`, `fusion <=1.3.16`, `noxesium <2.3.3`, `bobby <5.2.4`, and others.
- No `recommends` or `suggests`. It `provides` `indium`.
- ImmediatelyFast, EntityCulling and Lithium are not mentioned in any list.

## 2. Graphics backend on 26.2

### How vanilla chooses [vanilla]
- Option `preferredGraphicsBackend` in options.txt, label key `options.graphicsApi`. Values `default`, `opengl`, `vulkan`; default is `default` (`Options`, `PreferredGraphicsApi`).
- Launch argument **`--graphicsBackend`** exists (`client/main/Main`). It overrides the saved option and logs a warning. Case handling of the value was not checked.
- Order tried on 26.2: `vulkan` tries Vulkan then OpenGL. **`default` and `opengl` both try OpenGL first, then Vulkan.**
- On failure: a `BackendCreationException` is logged, the window is closed and the next backend is tried. If both fail, the player gets a message box and the game stops (`Minecraft` constructor).
- Unclean last start (`startedCleanly` false): `vulkan` is reset to `default` and saved; `default` becomes `opengl`. This is skipped when the launch argument is used, so a launcher that forces Vulkan **loses the crash reset** (it still falls back if creation fails).
- Vulkan needs API 1.2, five device extensions (dynamic rendering, push descriptor, synchronization2, vertex attribute divisor, swapchain) and features including multi-draw indirect (`VulkanBackend`).

### What Sodium does
- `MAIN/client/gui/SodiumConfigBuilder.java` adds `sodium:general.graphics_api` on the General page. It is bound to vanilla's option, needs a restart, and labels the third choice "Prefer Vulkan". 26.3/stable and dev have it too. 1.21.11 has no Vulkan backend and no such option.
- `MAIN/client/gpu/device/backend/DrawBackend.java` picks one path, once, from the live device:
  - not Vulkan: `OPENGL`
  - Vulkan with interleaved direct multi-draw: `VK_MULTIDRAW`
  - Vulkan with indirect multi-draw: `VK_INDIRECT`
  - neither: it throws
- All three submit through Blaze3D's `RenderPass`. They differ in how the batch is packed and how region offset, time and ID reach the shader: raw GL uniforms on OpenGL, push constants on Vulkan (`client/gpu/device/batch/*`, `client/gpu/device/context/*`).

### Vulkan limits found
- The 26.2 port changelog (commit bf93ed83, 2026-06-16) says this is the first version to support Vulkan, experimentally.
- "No error context" is greyed out unless the backend is OpenGL (`SodiumConfigBuilder`).
- Driver bug checks in `GlSurfaceMixin` hang off the OpenGL surface, so they do not run on Vulkan.
- Sub-texel precision is assumed rather than queried on Vulkan (TODO in `client/gpu/GPULimits.java`).
- Fixed along the way: a crash when drawing very many sections (0.9.1) and an indirect command memory bug (0.9.2).
- Sodium's `breaks` on `vulkanmod` is about that separate mod, not vanilla's Vulkan.

## 3. Public API

The boundary is the `api` source set. It ships as its own artifact, `net.caffeinemc:sodium-fabric-api` (`fabric/build.gradle.kts`, `API/config/USAGE.md`). Anything under `net.caffeinemc.mods.sodium.client.*` or `.mixin.*` is internal.

| Package in `API/` | What it offers | Stability |
|---|---|---|
| `config`, `config.option`, `config.structure` | Add pages, groups and options to Sodium's video settings; overlay or replace options; flag hooks; pages that open your own screen | Documented for third parties in `USAGE.md`; no Experimental mark |
| `blockentity.BlockEntityRenderHandler` | Per-type yes/no predicate for block entities | `@Experimental`, since 0.6.0 |
| `texture.SpriteUtil` | `markSpriteActive`, `hasAnimation` | `@Experimental` |
| `vertex.buffer.VertexBufferWriter` | Bulk vertex writing into a `VertexConsumer` | Unmarked |
| `vertex.attributes`, `vertex.format`, `vertex.serializer` | Vertex layouts and format conversion | Unmarked |
| `util`, `math`, `memory` | Colour, normal, matrix and raw memory helpers | Unmarked (`ColorMixer` has one Experimental method) |
| `internal` | Loads implementations | `@Internal`, do not use |

Other entry points for mods:
- **`sodium:config_api_user`**: Fabric entrypoint for a class implementing `ConfigEntryPoint`. Most mods only need `registerConfigLate`. `USAGE.md` says it is for video settings, not general config.
- **`sodium:options`**: a custom block in a mod's `fabric.mod.json` that turns Sodium mixin groups on or off (`fabric/.../FabricMixinOverrides.java`, `MAIN/client/data/config/MixinConfig.java`). Disabling wins over enabling. Rule names look like `mixin.features.render.particle`. Players have the same switches in a properties file.
- **`frex_flawless_frames`**: lets a capture mod force all chunk updates to finish each frame (`SodiumFabricMod.java`).
- Fabric Renderer API: Sodium is the renderer on Fabric.

API file differences: 1.21.11 also has `ColorVertex` and `LineVertex`, which are gone on 26.2. dev has the same file list as 26.2.

### Can a mod ask "is this block / box / section visible this frame?"

**Not through the public API, on any of the three branches.** The nearest things:

| Call | Where | Public API? | What it really answers |
|---|---|---|---|
| `isBoxVisible(x1..z2)` | `MAIN/client/render/SodiumWorldRenderer.java` | No, internal | Does the box touch a section in the current visibility tree? |
| `isEntityVisible(renderer, entity)` | same | No, internal | The same, with exceptions for names, glow and big boxes |
| `isSectionReady(x, y, z)` | same | No, internal | Is the section **built**? Not visibility |
| `LevelRenderer.isSectionCompiledAndVisible(BlockPos)` | vanilla, overwritten by Sodium | Vanilla method | With Sodium: built only. Vanilla [vanilla]: compiled and at least 30% faded in. Neither means "on screen" |
| `BlockEntityRenderHandler.addRenderPredicate` | `API/blockentity` | Yes, experimental | You tell Sodium, it does not tell you. Runs at **chunk build**, not per frame |
| Vanilla `Frustum` via `Camera.getCullFrustum()` | vanilla | Vanilla method | Frustum only, no walls. Works with or without Sodium |

If someone still considers calling `isBoxVisible`, know that:
1. **It is not a frustum test.** A comment in `RenderSectionManager` says the tree may not be frustum-filtered and callers must do that test themselves.
2. Empty sections always count as visible, so a box in open air nearly always returns true. It is of little use for particles.
3. Boxes wholly outside the build height return true, as does everything before the first tree exists.
4. Since 0.9.0 culling runs on its own thread, so the tree can be older than the current camera.
5. It has no null guard for "no level loaded".
6. The internals do move: `isEntityVisible` takes two arguments on 26.2 and 1.21.11, three on 26.3 and dev. `isBoxVisible` is built differently on 1.21.11 (per-section check, no tree).

**Recommendation:** use the vanilla frustum plus our own occlusion check, and do not call Sodium internals.

## 4. What Sodium already does that overlaps our ideas

Defaults are from `MAIN/client/gui/SodiumOptions.java`; names from the `en_us.json` language file. Saved in `sodium-options.json`.

| Idea | Sodium on 26.2 | Option (default) | Gap left for us |
|---|---|---|---|
| Particle culling | None. Vanilla already skips quad particles whose centre is outside the frustum (`QuadParticleGroup`) [vanilla] | Vanilla "Particles" | Occlusion, distance and count limits |
| Particle drawing | Faster vertex writing only (`QuadParticleRenderStateMixin`) | none | No extra batching |
| Entity culling | Skips entities not in a visible section, plus the vanilla frustum test. Named and glowing entities are kept; boxes over 50 sections of volume skip the section test (15 on 1.21.11) | **Use Entity Culling (on)** | Per-entity wall checks inside a visible section |
| Block entity culling | Only block entities in visible sections are extracted; "global" ones always are (`extractBlockEntities`) | none, always on | Per-block wall checks, distance |
| Text | Faster glyph and text-effect vertices (`BakedGlyphMixin`) | none | No batching of text draws |
| GUI batching | None. No `GuiRenderer` mixin | none | Open |
| Sky | Skipped while the camera is in a fluid (MC-152504) | none, always on | Not a speed feature |
| Fog | Chunks hidden by fog are not drawn | **Use Fog Occlusion (on)**; Use Spherical Render Fog (off, 26.2 and later, not 1.21.11) | Little |
| Clouds | Faster cloud mesh building | none | Little |
| Fluids | Own fluid mesher | Fluid Culling (Optimized = on); Fluid Shaping (Default = off) | None worth taking |
| Immediate mode | Faster `BufferBuilder`, matrix, model cube and shadow writing; not draw merging | none | Draw merging |
| Translucent blocks | Own sorting, always on outside dev builds | Block Transparency Limits (Safe) | None |
| Translucent entities | Optional sort by nearest point | Entity Sorting (Default = off) | None |
| Block faces | Skips faces pointing away | Use Block Face Culling (on) | None |
| Animated textures | Only sprites marked as used are updated | **Animate Only Visible Textures (on)** | Update rate limit (we have one) |
| Chunk building | Worker threads and deferral | Chunk Update Threads (0 = auto); Chunk Updates (Deferred) | None |
| No error context | Asks GLFW for a context without error checks | Use No Error Context (on; off on Linux, needs GL 4.6 or KHR_no_error) | None, do not duplicate |

1.21.11 has the same defaults, plus `useAdvancedStagingBuffers` (on) and `cpuRenderAheadLimit` (3).

Sprite rule for our own drawing: sprites fetched with `TextureAtlas.getSprite` or drawn with `GuiGraphicsExtractor.blitSprite` are marked automatically. If we cache a sprite and draw it ourselves, its animation freezes unless `SpriteUtil.markSpriteActive` is called every frame.

## 5. Vanilla hooks, and where Snowball could collide

Sodium's mixin lists: `common/src/main/resources/sodium-common.mixins.json`, `fabric/src/main/resources/sodium-fabric.mixins.json`, `frapi/src/main/resources/sodium-frapi.mixins.json`. Its injectors need at least one match by default, so a removed target stops the game from starting.

### What Sodium takes over on 26.2
- **`LevelRenderer`** (`MIXIN/core/render/world/LevelRendererMixin.java`)
  - Overwrites: `hasRenderedAllSections`, `prepareChunkRenders`, `isSectionCompiledAndVisible`.
  - Cancels `invalidateCompiledGeometry` at the start, so **vanilla's body never runs** and later injections there are dead.
  - Wraps `prepareChunkRenders` in `render`; redirects the LINEAR filter constant inside `lambda$addMainPass$0`.
- **`LevelExtractor`** (same folder)
  - Overwrites: `setBlocksDirty`, `setSectionDirtyWithNeighbors`, `setBlockDirty`, `setSectionDirty`, `sectionStatistics`, `countRenderedSections`.
  - Cancels `extractVisibleBlockEntities` at the start; redirects `applyFrustum` in `extract` to do nothing.
- **`ChunkSectionsToRender`**: `renderGroup` cancelled and drawn by Sodium.
- **Other overwrites:** `ModelPart.translateAndRotate`, `CloudRenderer.buildMesh`, plus methods in `VertexConsumer`, `VertexSorting`, `Direction` and `Biome`.
- **Cancelled when the fast path applies:** `BakedSheetGlyph.render` and `buildEffect`, `QuadParticleRenderState.renderRotatedQuad`, `ModelPart.Cube.compile`, `ShadowFeatureRenderer.prepare`. A custom `VertexConsumer` that does not support `VertexBufferWriter` drops to the vanilla path and logs one warning per class.

### Snowball's mixins against Sodium's (26.2)

Snowball side read from `client/src/main/java/dev/snowballclient/client/mixin/`.

| Our mixin | Our hook | Sodium in the same class | Risk |
|---|---|---|---|
| `LevelRendererMixin` | `submitBlockOutline` arguments | Yes, other methods | Low |
| `EntityRenderDispatcherMixin` | `shouldRender` HEAD | None; Sodium wraps the frustum call in `EntityRenderer.shouldRender`, which runs after ours | Low. **Cost issue, see below** |
| `BlockEntityCullingMixin` | `tryExtractRenderState` HEAD | None; Sodium calls this method itself, so our hook still fires | Low |
| `CrystalGlowMixin`, `NameTagMixin` | `EntityRenderer` extract and name tag | `EntityRenderer`: `shouldRender` and an accessor | Low |
| `LivingEntityRendererMixin`, `OwnNameTagMixin` | extract, `shouldShowName` | None | Low |
| `FogRendererMixin` | `computeFogColor` TAIL | Reads the result of `setupFog` at RETURN | Low. Our tint is already in the colour by then |
| `SkyRendererMixin` | sky disc, sunrise, sun and moon | None. Sodium makes `Camera.extractRenderState` report "sky blocked" in any fluid | Low. Custom Sky will not draw underwater with Sodium |
| `WeatherEffectRendererMixin` | `render` HEAD | None | None found |
| `ParticleEngineMixin` | `add` HEAD | None; Sodium works at quad level | None found |
| `TextureAtlasMixin` | `cycleAnimationFrames` HEAD cancel | `getSprite`, `upload`; also animation `tick` and `needsToDraw` | Low. "Active" marks stay set until the next tick we allow |
| `CameraMixin` | rotation, zoom distance, `calculateFov` | `createProjectionMatrixForCulling`, `extractRenderState` | Low. Look for edge culling while zooming |
| `GameRendererMixin` | `bobHurt` | `renderLevel`, `render`, `extractWindow` | Low |
| `GuiRendererMixin` | `draw` | None. Sodium adds its console overlay just before `GuiRenderer.render` | None found |
| `MapArtSlotMixin` | item decorations | `GuiGraphicsExtractor.blitSprite` | Low |
| `LoadingOverlayMixin` | background, logo, bar | None. Sodium only wraps the `registerTextures` call in `Minecraft` | None found |
| `LightmapRenderStateExtractorMixin` | `extract` TAIL | None | None found |
| `MinecraftCrashMixin` | `run` wraps `runTick` | Other methods on 26.2; on 1.21.11 Sodium injects at `runTick` start and end | Low. A swallowed frame skips Sodium's end hook, so one fence is not queued |

### Rules to follow
1. **Never rely on vanilla's visible sections.** Do not hook `applyFrustum`, `invalidateCompiledGeometry`, `extractVisibleBlockEntities`, `prepareChunkRenders` or `ChunkSectionsToRender.renderGroup`.
2. **Never `@Redirect` or `@Overwrite` a spot listed above.** Sodium redirects and wraps there. Prefer `@WrapOperation` and `@ModifyReturnValue`.
3. **Fog distance changes must land before `setupFog` returns.** Sodium copies the values there and uses them to cull chunks. A later change would give holes or wasted chunks.
4. **Bind what our render passes need.** Vanilla particle drawing relied on uniforms left by the chunk pass, and Sodium had to patch that (`ParticleFeatureRendererMixin`, issue 3612). `SkyboxRenderer` already calls `bindDefaultUniforms`.
5. **No raw `glViewport`.** Sodium drops repeated viewport calls through `GlStateManager` (`GlStateManagerMixin`), so a raw call would leave its cache wrong. We have no direct LWJGL OpenGL calls today; keep it so, also for Vulkan.
6. **Run our occlusion check last.** Our hook is at the start of `EntityRenderDispatcher.shouldRender`, so the wall check can run for entities the frustum or Sodium would reject for free. Moving it to the return value, and only when that is true, avoids this. Sodium's newest dev commit (aa9d23a0) reorders its own tests for the same reason; 26.2/stable still checks sections first, then the frustum.

### 1.21.11 and dev
- **1.21.11:** there is no `LevelExtractor`, so `LevelRendererMixin` holds all the overwrites: `countRenderedSections`, `hasRenderedAllSections`, `prepareChunkRenders`, `cullTerrain`, `setBlocksDirty`, `setSectionDirtyWithNeighbors`, `setBlockDirty`, `setSectionDirty`, `isSectionCompiledAndVisible`, `getSectionStatistics`. It wraps `doesMobEffectBlockSky` for the sky. None of these is a method we hook.
- **dev (26.4):** the Vulkan mixins, `GlDeviceMixin`, `StagedVertexBufferMixin`, `ChunkSectionsToRenderMixin` and `GlStateManagerMixin` are gone. New ones include `DebugEntryFpsMixin` and `BlocksMixin`.

## 6. Direct OpenGL, frame pacing, driver workarounds

### Direct GL on 26.2
Seven files import `org.lwjgl.opengl` (34 on 1.21.11, 5 on dev):
- `GLDrawContext`: three uniforms per region, the only direct GL in terrain drawing.
- `GlFallbackAllocatorMixin`: one `glFinish` when the fallback buffer closes.
- `NvidiaWorkarounds`: turns on synchronous debug output.
- `GlContextInfo`, `GlDeviceMixin`, `GlSurfaceMixin`, `SodiumConfigBuilder`: vendor strings, context and capability checks.
- `MappedStagingBuffer` also flushes mapped memory through Blaze3D's GL device, without importing LWJGL GL.

### Frame pacing
- **The "CPU Render-Ahead Limit" is gone on 26.2.** Only unused language strings remain. On 1.21.11 it is a Sodium advanced setting (default 3), enforced with fences in `MinecraftMixin`; its tooltip says it is for debugging and not recommended.
- Vanilla 26.2 does this itself: both backends allow 2 submits in flight, and the GL encoder waits on the older fence at each submit [vanilla: `GlCommandEncoder`, `VulkanCommandEncoder`]. **We should not add our own limiter on 26.2.**
- VSync, FPS limit and inactivity limit on Sodium's screen are vanilla's options. The VSync tooltip says it is smoother but adds input latency. The fullscreen tooltip says exclusive fullscreen can improve latency and borderless can cost a lot of performance.
- Sodium sets vanilla's exclusive fullscreen option once, on its first run: on, unless it detects an input method editor (`MIXIN/core/MinecraftMixin.java`). 1.21.11 does not do this. **If we manage fullscreen, expect this one-time change.**

### Driver workarounds (`BOOT/`)
- **NVIDIA threaded optimisation:** on Windows Sodium temporarily changes the process command line while the window is created so the driver does not recognise Minecraft, then enables synchronous GL debug output to keep threading off. On Linux it sets an environment variable.
- **NVIDIA 526.47 up to, not including, 536.23:** the game is stopped with an error and 536.23 is asked for.
- **NVIDIA (and, by intent, Intel Gen7):** persistent buffer storage is turned off in vanilla's GL device to avoid stalls (`GlDeviceMixin`). The Intel test looks for lowercase "intel" in a vendor string that is not lowercased, so it may never match; not tested.
- **AMD on Windows:** the same command line trick, because drivers from 25.10.2 can make terrain invisible. The note says this shows up mostly with **third-party PvP clients**, so it applies to us. Skipped if an NVIDIA card is also present.
- **Intel Gen7:** drivers older than 10.18.10.5161 are refused. **Gen8 and older:** extra minimised-window check and a depth comparison workaround.
- **RivaTuner (RTSS):** on Windows, versions before 7.3.4, or ones it cannot read, stop the game with a message. **ASUS GPU Tweak III:** also shows an error box.
- **LWJGL:** a startup check compares the LWJGL version with the one Sodium was built for. **Our launcher must not swap LWJGL.**

Most of this covers OpenGL only. The module scan is also started from the OpenGL surface.

## 7. Changelog entries that matter for performance

`CHANGELOG.md` is rewritten each release, so older entries come from its git history.

- **0.9.4** (tagged 2026-12-08): option for spherical render distance and fog; fixes for some Intel GPU glitches, the fluid culling of odd shapes, a leaked debug image, and a culling task that could fail to start when the camera stopped. Mixin members now start with `sodium$`, which may break mods that reached into them.
- **0.9.2** (6c26e7b7, 2026-09-11): new terrain buffer allocator with fewer allocations and resizes; a backport that fixes **severe frame pacing issues**; a backport that restores inventory item speed; fast quad writing restored for entity formats.
- **0.9.1** (2cfb93d3, 2026-07-08): cheaper draw-size and presentation checks; enhanced entity sorting works again; async culling and Vulkan crash fixes.
- **26.2 port** (bf93ed83, 2026-06-16): all rendering moved to Blaze3D, first Vulkan support, **culling on a background thread**.
- **0.8.15 for 1.21.11:** mostly fixes, plus cheaper pitcher plant and dried ghast models.
- **dev / 26.4:** frustum before section test for entities (aa9d23a0). Not in 26.2.

Because of the pacing fix, 0.9.2 is a sensible minimum for 26.2. We already ship 0.9.4.

## Not verified
- No build or game run with Sodium and Snowball together.
- Iris, ImmediatelyFast and EntityCulling interactions were not studied here.
- Sodium's wiki page on configuration was not read.
