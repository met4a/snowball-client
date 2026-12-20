# Polydium: clean-room mechanism notes

Status: complete. Read from source only; nothing was built, run or measured. Vanilla hook classes and methods were checked by name against the 26.2 sources, and the main Sodium classes against a Sodium dev checkout (aa9d23a0), not against the 0.9.2 release.

Source studied: github.com/Polyfrost/Polydium at commit 36733f0c (2026-12-17, version 1.4.46), then compared with bb967271 (2026-12-20, version 1.4.48).

**How to use this file.** These notes describe behaviour in our own words and contain no upstream code. Implementers should work from this file plus the vanilla 26.2 sources, and should not open the Polydium repository. Names of vanilla and Sodium classes are given because they are the hook points; Polydium's own class names appear only in citations.

**Claims.** Any number marked "Polydium claim" comes from its comments, changelog, settings text or commit messages. None was measured by us.

## 1. Overview

**Size (counted at 36733f0c).** 984 Java files (about 64,600 lines), 49 Kotlin files (about 4,900 lines, nearly all unit tests), 19 shader files. One mixin config with 694 entries, plus a small second config for two late-loaded targets.

**What it is.** A client-only Fabric performance mod by Polyfrost, shipped with their OneClient pack. It has three very different halves:
1. Several hundred small CPU and GPU savings in vanilla, Sodium and popular mods.
2. A backport of Mojang's Vulkan backend to 1.21.11 through 26.1.2 (not used on 26.2, where vanilla has Vulkan).
3. Compatibility patches for third-party mods, mostly to keep half 2 working.

**Version targeting.** A single source tree is preprocessed by Stonecutter (conditional comments evaluated per Minecraft version) for six targets: 1.21.1, 1.21.11, 26.1, 26.2, 26.3 and 26.4. The checked-in tree is in its 26.4 state, so a casual reader sees 26.4 hook points; the 26.2 variants sit in commented-out branches. Text replacements also rename packages, because Mojang moved much of `com.mojang.blaze3d` to `com.mojang.renderpearl` in 26.3. On 26.2 the classes are still under `com.mojang.blaze3d`. Version-specific dependencies live in one TOML file.

**Active mixins per version.** Computed by evaluating every condition in the mixin config (before the runtime gate in section 2 removes more):

| Group | 26.2 | 1.21.11 |
|---|---|---|
| Total entries active | 528 | 493 |
| General vanilla performance | 262 | 244 |
| Sodium internals | 62 | 52 |
| Sodium on backported Vulkan | 0 | 12 |
| Vanilla Vulkan tuning | 71 | 7 |
| Vulkan backport | 0 | 54 |
| OpenGL backend | 13 | 12 |
| Iris | 14 | 13 |
| GPU profiler (off unless a property is set) | 11 | 8 |
| Compatibility packages | 14 | 11 |
| Vanilla bug fixes | 8 | 8 |
| Other (small per-mod packages, client basics) | 73 | 72 |

**Dependencies.** Fabric Loader 0.16 or later, Fabric API, Fabric Language Kotlin, and OneConfig v1 (Polyfrost's settings library, required). MixinSquared is bundled. Sodium is recommended, not required. On 26.2 it compiles against Sodium 0.9.2 and refuses to load with Sodium older than 0.9.0. It declares itself incompatible with VulkanMod (as a conflict) and with Lunar Client, Ichor and GPU Booster (as a break).

**Licence.** PolyForm Shield License 1.0.0.

**Provenance, verified in the source.**
- Four classes carry an explicit note saying they were ported from Argentum with permission from its author: block entity light caching, F3 entry caching, the particle section visibility pair, and the geometry-cache idea behind the prepared text cache. Permission was given to Polyfrost, not to us, so treat these exactly like the rest.
- One pre-26.1 mixin (a yield skip) cites the Canvas renderer. It is inactive on 26.2.
- Two Vulkan classes say they were ported from a 26.4 snapshot, so they are Mojang-derived. The whole backport package mirrors Mojang's 26.2 `com.mojang.blaze3d.vulkan` class list almost name for name. This is our inference from the names; the files themselves do not say so. None of it is relevant to Snowball, and none of it may be copied.
- Commit 5221414d ports a set of vanilla bug fixes from Noxesium.
- "MC 26.1 does this" notes mark features that only backport later vanilla behaviour. They are useless on 26.2 and are left out below.

**Lunar Client guard, verified.** At mixin-config load and again at client init it looks for Lunar Client (mod ids, game directory path, JVM arguments, system properties, an environment variable, class loader names, thread stack frames, loader jar path) and throws, which stops the game. It also refuses to run if another mod targets these checks with a mixin. Two consequences for Snowball:
- The path check fires on any folder named "lunarclient", ".lunarclient" or "lunar client" anywhere in the game directory, working directory or class path. Whether a Snowball install could sit under such a folder was not checked.
- Nothing in it targets Snowball, but it shows the authors are willing to block other clients. Snowball should not bundle or depend on Polydium.

## 2. The gating pattern

A design worth having, described independently of their implementation.

**One decision function.** Every mixin passes through a single "should this apply" function in the mixin config plugin. It runs cheap rules first and stops at the first rejection:
1. **Profiler-only mixins** are dropped unless a system property turns the profiler on.
2. **Kill switch.** A system property holds a comma-separated list of name fragments. A mixin is off if its class name contains a fragment. This lets support staff bisect a crash without a new build. A second property force-enables opt-in mixins.
3. **Dependency groups.** A table maps a feature to the other mixins it needs (accessors, companion hooks). If any member is killed, the whole feature goes off. Without this, a partial kill leaves half a feature installed, for example a cache with no invalidation.
4. **Stand-down table.** A map from feature to mod ids. If one of those mods is present, the feature is off because the mod owns that area or breaks the assumption. Examples on 26.2: text width cache and left-to-right shortcut yield to ModernUI; prepared text yields to Caxton; the language preload yields to Language Reload; fence batching, the outline scissor and the wait meter yield to VulkanMod; reload overlay hiding yields to RRLS and Force Close World Loading Screen; FPS limit changes yield to two FPS-cap mods.
5. **Presence and version rules** for mixins that patch other mods: the mod must be loaded, and often inside a version range ("only before the release that fixed this").
6. **Shape checks** for closed-source targets (Xaero's maps). The plugin reads the target's bytecode and confirms the expected methods, fields and calls exist. If not, it logs one warning and skips the mixin instead of crashing.
7. **Exact Sodium match.** Anything touching Sodium internals needs the installed Sodium version to start with one of a short tested list. On 26.2 the list is 0.9.2 and 0.9.4. With any other Sodium, every internal hook is off and the game still runs.

**Stand-downs beyond the table.** The block entity light cache is off when a dynamic lights mod is present (LambDynamicLights, Sodium Dynamic Lights, RyoamicLights), because such mods change light without a light update. The parallel block state cache is off when ModernFix ships its own version of that optimisation, and with Jab's Fixed Minecraft (re-entrancy). Chest tick skipping is off with Lithium.

**Runtime self-checks.** Some fast paths also verify at first use that nobody else changed the code they replace. They scan the target class for methods merged in by unknown mixins and, if any is found, log once and fall back to vanilla permanently. This catches conflicts that a mod-id list cannot.

**User toggles.** A plain class of static booleans, one per feature, shown in the settings screen through OneConfig annotations. Hooks read the boolean at call time, so most toggles act immediately; the text says when one applies only after a resource reload, a chunk rebuild or a restart. The mixin always applies and the toggle only picks the path. Toggles on 26.2 (default on unless stated): deferred sky, GUI item baking, GUI glint overlay, particle section culling, larger section copy cache, F3 entry cache, sound listener throttle, skip level-loading delay, hide reload overlay, hide title fade, free sprite mipmaps, merge text decorations, capture-friendly borderless (off), occlusion culling, outline scissor, idle block entity ticks, early swapchain acquire, parallel particle extraction, direct model parts, synced data copies, parallel block state caches, no profile wait, animated sprite order, nearest-plane order, indirect terrain draws, fewer framebuffer switches, background vertex copy, and several that belong to other mods.

**Recommendation for Snowball.** Keep the shape (one decision function, named features, kill-switch property, dependency groups, stand-down table, exact Sodium list for internals) and add a startup log line that lists what was switched off and why. Polydium logs stand-downs from its mod table only at debug level, and we found no log line at all for "Sodium version not on the list, internal hooks off", which makes user reports harder to read.

Citation: `mixin/PolydiumMixinPlugin.java`, `client/PolydiumToggles.java`, `compat/Mods.java`, `early/LunarGuard.java`, `build.gradle.kts`, `stonecutter.properties.toml` at 36733f0c.

## 3. Mechanisms

Paths in citations are relative to `src/main/java/org/polyfrost/polydium/` and to commit 36733f0c unless stated.

Two small shared pieces are used below:
- **Tick and frame counters.** A global tick counter bumped at the end of each client tick and a frame counter bumped once per frame. They let a cache ask "is this still the same tick or frame?" with an integer compare.
- **Font generation.** A global integer bumped at the end of `FontManager.apply` and `FontManager.updateOptions`. Any text cache compares it and empties itself when it changes.

### 3.1 Prepared text cache (HUD-heavy, no Sodium)

- **Saves.** Render thread CPU in GUI extraction, name tags and any world text. Vanilla lays out every string again every frame: style decomposition, glyph lookup, one small object per glyph. A static HUD line repeats the same work hundreds of times per second.
- **Costs.** Up to 8,192 retained prepared texts per `Font`, two hash lookups on a miss. Main risk: any input missing from the key gives stale text.
- **Behaviour.** Wraps the point where `Font` turns text into a `Font.PreparedText`, and returns an earlier result when every input matches. Two levels, each a least-recently-used map of 8,192 entries:
  1. *By object.* Keyed on the text object plus x, y, colour, background and flags. It answers without walking the characters. A text object is trusted only if it is deeply immutable: strings, styles, integers, immutable lists, and vanilla's own `FormattedCharSequence` lambdas whose captured values are themselves immutable (checked by reflection, with the field list cached per class). An unknown implementation never uses this level. The first sighting only marks the key as seen, the second sighting checks immutability, and later sightings hit. One-off strings therefore cost little.
  2. *By content.* The text is walked once into a reusable scratch buffer holding position, code point and style per character, with a running hash. The key is that content plus x, y, colour, background and flags. A hit returns the stored result; a miss copies the scratch into a permanent key, and vanilla then prepares from the copy.
- **Key details.** Flags separate drop shadow, include-empty, "came from a plain string" and "outline text", because each takes a different vanilla path. Style comparison covers colour, shadow colour, bold, italic, underline, strikethrough, obfuscated and font, and a hit also needs full style equality so click and hover data are not mixed up. x and y are part of the key as raw float bits, so text that moves every frame always misses.
- **Never cached.** Obfuscated text (it must change every frame), text longer than 256 characters, fonts that are not a plain resource font, calls off the render thread, and plain strings while the language is right-to-left.
- **Thrash guard.** The cache counts how many distinct entries the current frame has touched or added. Once that reaches the limit, it stops inserting for the rest of the frame. Without this, a frame with more unique texts than slots would evict everything the next frame needs and pay for both the miss and the insert.
- **Invalidation.** Font generation change only.
- **Hooks (26.2).** `net.minecraft.client.gui.Font`: both `prepareText` overloads and `prepare8xTextOutline`. Switched on per instance from `FontManager.createFont` and `createFontFilterFishy`, only when the object's class is exactly `Font`.
- **Preconditions.** 1.21.10 and later for this form. Any backend. Independent of Sodium.
- **Overlap.** Stands down for Caxton. ImmediatelyFast has its own text work; Polydium does not stand down for it, so the two are believed to coexist, but how much they overlap is unknown. Vanilla 26.2 does not cache.
- **For Snowball.** Snowball controls its own HUD, so a stronger version is possible: each HUD element keeps its own prepared text and rebuilds when its value changes. The general cache still helps vanilla and third-party text.
- Citation: `client/perf/PreparedTextCache.java`, `mixin/client/perf/MixinPreparedTextCache.java`, `MixinPreparedTextCacheManager.java`, `client/perf/FontGeneration.java`.

### 3.2 Text width cache (no Sodium)

- **Saves.** Render thread CPU wherever layout asks for the width of a plain string: HUD alignment, menus, scoreboard, chat.
- **Behaviour.** One map per `Font` from string to its rounded-up width. Limit 4,096 entries; when full the whole map is cleared rather than evicting one entry (simple, with rare spikes). Strings over 256 characters are not cached. Render thread only. Cleared when the font generation changes.
- **Hook.** `Font.width(String)`, at its call to `StringSplitter.stringWidth`. Same per-instance switch as 3.1.
- **Correctness.** Section-sign formatting is part of the string, so it is keyed correctly. The `FormattedText` and `FormattedCharSequence` overloads are not covered.
- **Preconditions.** All versions and backends. Stands down for ModernUI.
- Citation: `client/perf/TextWidthCache.java`, `mixin/client/perf/MixinTextWidthCache.java`.

### 3.3 Other text and GUI savings (no Sodium)

- **Left-to-right shortcut.** `FormattedBidiReorder.reorder` runs full bidirectional analysis on every string. If the default direction is left-to-right and no character has a direction class that can cause reordering (code points below U+0590 are accepted without a lookup), the text is returned as one run. Saves CPU and garbage for nearly all Latin text. Stands down for ModernUI.
- **Merged underline and strikethrough.** Vanilla emits one quad per character. In `Font.PreparedTextBuilder`, when a new underline starts exactly where the previous one ended and has the same height, depth, colour, shadow colour and shadow offset, the previous quad is widened and replaced in the effects list. Underline and strikethrough each track their own open run. Fewer vertices; the result is identical for opaque colours. Translucent overlaps between adjacent quads would differ slightly.
- **Glyph matrix reuse.** `GlyphRenderState.buildVertices` allocates a matrix per glyph. A single shared scratch matrix, reset each time, replaces it.
- **Texture setup reuse.** `TextureSetup.singleTextureWithLightmap` allocates a record per glyph draw. An eight-slot ring keyed on texture, sampler, lightmap view and lightmap sampler returns an existing equal record, starting the search at the last hit. Identity is then stable, which also makes later batching comparisons cheaper.
- **Indexed intersection test.** `GuiRenderState.hasIntersection` loops over a list with an iterator for every added element. Using an index when the list supports random access avoids one iterator allocation per element.
- **Font atlas free-space hint.** Each node of the glyph atlas tree (`FontTexture.Node`) keeps a rough upper bound on the largest free size below it, as a power of two in four bits per axis. An insert that cannot fit is rejected at the top instead of walking the tree. This helps the first display of many new glyphs. Needed on 26.2; not needed from 26.3.
- **Name tag reuse.** An entity keeps a deep copy of its last name tag and score text when they consist only of plain or translatable parts. If the new component is equal, the old object is returned, so downstream identity-based caches hit. Widths are kept per component object in an identity map of at most 4,096 entries; entries unused for 200 frames are dropped, and the map is cleared on font generation change.
- **Preconditions.** All apply on 26.2, any backend.
- **Overlap.** ImmediatelyFast covers GUI batching in general; exact overlap unknown.
- Citation: `client/perf/LtrText.java`, `TextEffectRun.java`, `NameTagReuse.java`, `mixin/client/perf/MixinLtrTextFastPath.java`, `MixinTextEffectMerge.java`, `MixinGuiGlyphMatrixReuse.java`, `MixinGuiTextureSetupReuse.java`, `MixinGuiIntersectionIndexed.java`, `MixinFontTextureNodeFreeSpace.java`.

### 3.4 GUI item baking and glint overlay (HUD-heavy, no Sodium)

- **Saves.** GPU passes and CPU. Vanilla draws each GUI item once into an atlas and reuses that image, except for items flagged as animated, which it redraws every frame. Enchanted items and animated textures are flagged, so a PvP hotbar full of enchanted gear is redrawn every frame.
- **Behaviour, part one (baking).**
  - When an item model sets the animated flag, note why instead: animated sprite, foil (enchantment glint), or both. Do not set vanilla's flag for those two reasons.
  - Each atlas slot stores a stamp made from the reasons and the current animation step. The sprite step is a counter bumped once per texture manager tick. The glint step is vanilla's scaled glint time (milliseconds times the glint speed option times 8) divided by 60, plus an epoch that changes when the glint strength option changes. At the default speed of 0.5 that is one step every 15 ms; at full speed, every 7.5 ms.
  - When the slot is asked for, compare stamps. Equal means reuse. Different means mark the slot stale so vanilla redraws it. At default speed glinting items are therefore redrawn at most about 67 times a second, so this half only helps above that frame rate, and animated textures at most 20 times a second.
  - Outside the GUI item preparation step, report the item as animated, as vanilla would, so other users of the flag are unaffected. Oversized items and untracked states keep vanilla behaviour.
- **Behaviour, part two (glint overlay).** For flat (not block-lit) items with the standard foil, draw the item into the atlas without foil, so the slot never goes stale. Then add one extra GUI quad over the item's blit, using a small custom pipeline that samples the item atlas (as a mask) and the glint texture with the glint's scrolling transform and glint blending. The glint moves smoothly and costs one quad. The overlay is inserted immediately after the item's own blit in the same GUI layer, and must sort after item blits.
- **Hooks (26.2).** `GuiRenderer.prepareItemElements` (mark the preparation window), `CuboidItemModelWrapper.update` and `SpecialModelWrapper.update` (record reasons), `ItemStackRenderState` (hold reasons, reset in `clear`, adjust `isAnimated`), `GuiItemAtlas.getOrUpdate` and `drawToSlot`, `DynamicAtlasAllocator.Slot` (hold the stamp), `TextureManager.tick` (count texture ticks), `GuiRenderer.submitBlitFromItemAtlas` and `GuiRenderState.Node.addGuiElement` (insert the overlay), `ItemStackRenderState.LayerRenderState.submit` (leave foil out).
- **Costs and risks.** Ten cooperating hook classes on 26.2 (seven for baking, three for the overlay): if one fails, its whole group must be off. Models that animate for another reason must still set vanilla's flag. 3D items (shields, tridents, heads) keep the stepped path, so their glint advances in 15 ms steps at default speed.
- **Preconditions.** 1.21.8 and later, any backend. The overlay needs a custom shader pair.
- **Overlap.** ImmediatelyFast has an item atlas feature on older versions; overlap on 26.2 unknown. Polydium does not stand down.
- **Claims.** Changelog for 1.4.44 says "faster GUI rendering with enchanted items, shields, compasses and clocks" with no numbers.
- Citation: `client/perf/GuiItemBake.java`, `GuiItemGlint.java`, `mixin/client/perf/MixinGuiItemBake*.java`, `MixinGuiItemGlint*.java`.

### 3.5 Particles without Sodium internals

PvP clients produce heavy particle bursts (crits, potions, crystals, totems), so these matter.

**a. Parallel extraction.**
- *Saves.* Render thread time in the particle extraction phase for large groups.
- *Behaviour.* Per particle group, when it holds at least 2,048 particles (1,024 per task, at least two tasks) and extraction is on the render thread, split the queue into contiguous slices and extract them on worker threads, then append the results in slice order so draw order is unchanged.
  - Workers: processors minus two, capped at six, in a dedicated pool. The render thread also works.
  - Slices: about 512 particles each, between 2 and 32. Every thread claims the next slice from a shared counter, so the render thread never waits for a thread that has not woken up. At the end it spins up to 4,096 times, then yields.
  - Each slice is extracted by a private helper group of the same type running the normal vanilla method, so other mods' hooks on the loop still run.
  - Results are merged per layer: the first particle goes through the normal add call so the layer is created the vanilla way, and the rest is copied as arrays, growing to the next power of two. From 1.4.47 they grow the target through the storage's own grow method instead, so arrays that other mods (Iris) attached to it grow too. Do it that way from the start.
  - A failure in any slice is rethrown on the render thread after all slices finish.
- *Eligibility.* Only groups whose particles are all vanilla classes. A mod's particle may use shared scratch state or need the render thread.
- *Hook (26.2).* `QuadParticleGroup.extractRenderState`, with access to the group's queue and to `QuadParticleRenderState` storage.
- *Risk.* Anything the per-particle extract method calls must be safe off-thread. Polydium's own scratch objects are guarded by a render thread check.

**b. Fast per-particle extraction.** `SingleQuadParticle.extract` goes through several virtual calls and allocates a quaternion per particle. The fast path computes the same values in one method: camera-relative interpolated position, the camera's own rotation object when the particle faces the camera with no roll (the common case), one colour pack, one light lookup. It is used only if no subclass overrides the extract methods (cached per class) and no unknown mod has changed the class. Plain quaternion reuse (one shared object, render thread only) covers the rest.

**c. Light cache.** Each particle remembers its light value with the tick and exact position it was computed at. Within the same tick at the same position, reuse it and skip the chunk lookup and the position allocation. At several hundred frames per second this removes most light lookups. Hook: `Particle.getLightCoords(float)`.

**d. Layer lookup.** `QuadParticleRenderState.add` does a hash lookup per particle. An eight-entry identity array of recently used layers in front of it answers nearly all of them.

**e. Collision without shapes.** `Particle.move` runs full entity collision per tick. The replacement scans the few blocks the moving box can touch, directly from chunk sections:
- Empty sections are skipped. Air and blocks that cannot reach out of their own cell are skipped without asking for a shape. Vanilla's rules for the outer ring of cells apply: face cells only matter for large collision shapes, edge cells only for moving pistons, corner cells never.
- Each particle remembers the last block range it found completely free, with the section and that section's block palette version. If range and version are unchanged, the movement is returned at once. This needs a version counter on `PalettedContainer` that changes whenever blocks change.
- If the area is not loaded, or any needed assumption fails, fall back to vanilla. Vanilla does the final sweep when a shape is hit.

**f. Queue cycling.** `ParticleGroup.tickParticles` removes dead particles from the middle of an array queue, which is slow. Taking each particle from the head and putting survivors back at the tail visits all of them in order with constant-time removal.

- **Preconditions.** 1.21.10 and later for a, b, d; any backend.
- **Overlap.** Particle Core covers async ticking and some culling; Polydium works beside it with special cases. Vanilla 26.2 does none of these. Others unknown.
- **Claims.** Commits fe5b5fed (2026-12-16), e9089b0f (2026-12-07), 7695926a and 8ed6c1c2 (November 2026). No numbers given.
- Citation: `client/perf/ParticleParallelExtract.java`, `ParticleFastExtract.java`, `ParticleAirCollision.java`, `CyclingParticleIterator.java`, `mixin/client/perf/MixinQuadParticleParallelExtract.java`, `MixinParticleFastExtract.java`, `MixinParticleLightCache.java`, `MixinQuadParticleLayerCache.java`, `MixinParticleAirCollision.java`, `MixinParticleTickCycle.java`.

### 3.6 Particle section culling (one Sodium call)

- **Saves.** Extraction and vertex work for particles in chunk sections Sodium already knows are hidden.
- **Behaviour.** After vanilla's frustum test passes, take the bottom-centre point of the particle's bounding box and ask Sodium whether the section containing it is visible. If not, skip the particle. If visible, remember the current tick on the particle and do not ask again this tick; a hidden answer is asked again next frame.
- **Hooks.** `QuadParticleGroup.extractRenderState`, using the result of `Frustum.pointInFrustum`. It reads the existing result instead of wrapping the call, because Particle Core wraps the same call and stacking two wrappers cost more than the cull saved (their comment). Sodium side: `SodiumWorldRenderer.instanceNullable` and `isBoxVisible`. These are Sodium implementation classes, not its API package, but they are long-lived and used by many mods. Polydium still gates it behind its exact-version list.
- **Risk.** A particle whose sprite reaches into a visible section while its base sits in a hidden one disappears.
- **Preconditions.** Sodium present. Any backend.
- Citation: `mixin/client/perf/sodium/MixinParticleSectionCull.java`, `MixinParticleSectionTick.java`.

### 3.7 Particle batch write (Sodium API)

- **Saves.** CPU in building particle vertex buffers.
- **Behaviour.** Vanilla (and Sodium's own override) pushes particles one by one. Instead, for one layer, loop over the stored float and integer arrays and write all four vertices of every particle straight into the output. Corner rotation is cached: most particles share the camera's rotation, so the four rotated corners are recomputed only when the quaternion bits change. The corner order and UV assignment must match vanilla's.
- **Destination.** If the builder is a plain `BufferBuilder` in the particle vertex format and nobody unknown changed it, reserve the bytes and write in place, then fix the builder's vertex count and write position. Otherwise write into a growing native scratch buffer (64 KB minimum, powers of two) and hand it over through Sodium's `VertexBufferWriter`.
- **Fallback.** Subclasses, foreign modifications, an unexpected format, or more than about 4.2 million particles.
- **Hook (26.2).** `QuadParticleRenderState.buildLayer`. Sodium side: `VertexBufferWriter`, `ParticleVertex` and `ColorARGB`, all in Sodium's public `api` package.
- **Preconditions.** 1.21.10 and later, Sodium on the tested list.
- **For Snowball.** In principle the in-place half needs only `BufferBuilder` access and only the fallback needs Sodium. Polydium itself enables the in-place path only when it sees Sodium's own changes in `BufferBuilder`.
- Citation: `mixin/client/perf/sodium/MixinQuadParticleBatchWrite.java`, `client/perf/ParticleQuadSupport.java`.

### 3.8 Entity render state reuse (no Sodium)

- **Saves.** Allocation. Vanilla creates a fresh render state object per visible entity per frame, some of them large.
- **Behaviour.** The entity keeps its last state object, the renderer that made it, and the extraction pass number. On the next pass, if the renderer is the same and the state was not already used in this pass, hand the old object back after resetting the few fields the renderer does not always rewrite: camera distance, name tag, name tag attachment, score text, and Fabric's extra render data.
- **Restriction.** Only an exact list of state classes whose renderers rewrite every field on each extract: slime, sheep, villager, dropped item, armour stand. Players and most mobs are not included, because leftovers from the previous frame would show.
- **Pass number.** An entity drawn twice in a frame (inventory preview, mirrors) must not share one object, so reuse is limited to the window of the level's entity extraction and to one use per pass.
- **Hooks (26.2).** `EntityRenderer.createRenderState(Entity, float)` at its inner factory call; `LevelExtractor.extractVisibleEntities` start and end; a field holder on `Entity`.
- **Risk.** Any renderer or mod that leaves a field untouched leaks the previous frame's value. Extending the list needs a field-by-field audit.
- **Value.** Modest. Best where many dropped items or armour stands are visible.
- Citation: `client/perf/EntityStateReuse.java`, `mixin/client/perf/MixinEntityState*.java`.

### 3.9 Direct model part rendering (partly Sodium internals)

- **Saves.** CPU drawing entity models. Each `ModelPart.render` call runs every mod's injected hook, and an identity pose still pushes and pops a matrix.
- **Behaviour without Sodium.** When a part draws its children, recurse directly with the same visibility, skip-draw and pose rules, instead of calling each child's public render method. Skip the pose push and pop when the part's offset and rotation are zero and its scale is one. Go back to the normal call for subclasses, for a child container of another type, and for parts holding an injected 3D skin mesh (3D Skin Layers). Reset poses from an array instead of a list iterator (`Model.resetPose`).
- **Behaviour with Sodium.** Draw a part's cubes through Sodium's own cuboid writer using the cuboid object Sodium attaches to each vanilla cube. This uses Sodium implementation classes and a field Sodium adds, so it needs the version list.
- **Risk.** Mods that hook `ModelPart.render` for child parts stop seeing them. Polydium argues the known ones (ETF, EMF) only need the root part.
- **Hook.** `net.minecraft.client.model.geom.ModelPart.render` and `compile`.
- Citation: `client/perf/SodiumModelParts.java`, `mixin/client/perf/sodium/MixinModelCubeWrites.java`, `MixinModelPartIdentity.java`, `mixin/client/perf/MixinModelPoseReset.java`. Commit e9089b0f.

### 3.10 Block entity light cache (no Sodium)

- **Saves.** One chunk light lookup per visible block entity per frame. Matters in storage rooms and bases full of chests.
- **Behaviour.** Each block entity stores its last light value, the block state it was computed for, and a generation number. A global map from section to generation says when light near that section last changed. If state and generation match, reuse the value. Double chests combine two cached values by taking the maximum of each channel.
- **Invalidation.** Bump the generation of a section and its 26 neighbours when: a light update arrives for it, a section is marked dirty together with its neighbours, or a range of sections is marked dirty. Forget a chunk's sections when it unloads. A new level clears everything and raises a floor so older values can never match. The map also clears itself above 524,288 sections.
- **Conditions.** Render thread only, and only for the currently loaded client level.
- **Hooks (26.2).** `BlockEntityRenderState.extractBase` at its call to `LightCoordsUtil.getLightCoords`; `BrightnessCombiner.acceptDouble`; `ClientChunkCache.onLightUpdate` and `drop`; `ClientLevel` constructor, `setSectionDirtyWithNeighbors`, `setSectionRangeDirty`.
- **Stand-down.** Any dynamic lights mod. If Snowball ships dynamic lighting of its own, the same rule applies to us.
- **Overlap.** Unknown for EntityCulling and Sodium. Vanilla 26.2 does not cache.
- Citation: `client/perf/BlockEntityLight.java` (marked as ported from Argentum), `mixin/client/perf/MixinBlockEntityLightCache*.java`.

### 3.11 Idle block entity ticks (no Sodium)

- **Saves.** Client tick time for chests and spawners that are doing nothing visible.
- **Behaviour.** Before a client block entity tick, skip it when: the entity is a normal, trapped or ender chest whose lid is fully settled (the target open or closed state has been reached, and the previous and current openness are bit-identical), or a spawner whose spin has stopped and which has no player in range.
- **Why identical bits.** The renderer interpolates between previous and current openness. Skipping the tick while they differ would freeze a half-finished lid.
- **Hook.** `LevelChunk.BoundTickingBlockEntity.tick`.
- **Overlap.** Lithium already does chests, so the chest half is off with Lithium. The spawner half stays.
- **Preconditions.** All versions, any backend.
- Citation: `client/perf/IdleBlockEntityTicks.java`, `mixin/client/perf/MixinIdleBlockEntityTick.java`.

### 3.12 Smaller entity and block entity savings (no Sodium)

- **Renderer lookup cache.** `EntityRenderDispatcher.getRenderer` and `BlockEntityRenderDispatcher.getRenderer` do a hash lookup per object. Store the renderer on the entity type object instead, and clear it in `onResourceManagerReload`. Check that the map being read is still the dispatcher's own.
- **Cull box reuse.** `EntityRenderer.shouldRender` allocates a box per entity. Use one shared mutable box on the render thread. Anything that keeps the box would see it change, so this relies on vanilla not keeping it.
- **Block entity centre.** `BlockEntityRenderer.shouldRender` allocates a centre vector per block entity per frame. Cache it on the block entity and verify it against the position.
- Citation: `mixin/client/perf/MixinEntityRendererCache.java`, `MixinBlockEntityRendererCache.java`, `MixinEntityCullBoxReuse.java`, `MixinBlockEntityRenderDistance.java`.

### 3.13 Deferred sky (no Sodium)

- **Saves.** GPU fill rate. Vanilla draws the sky first and covers most of it with terrain. Drawing it after opaque terrain with a depth test lets the GPU reject hidden sky pixels. The sky shaders are cheap, so the gain is largest at high resolution on weak or integrated GPUs, and small elsewhere.
- **Behaviour (26.2).**
  - In the frame graph's sky pass, do not draw. Remember the draw as a pending action.
  - In the main pass, after opaque terrain and just before solid features (entities), run the pending action if there is one.
  - Every sky pipeline (sky disc, sunrise, stars, sun and moon) is replaced during that draw by a copy that tests depth without writing it, and whose vertex shader places its output on the far plane. 26.2 uses reversed depth, so the far plane is 0 and the test is "greater or equal". Whether clip space runs 0 to 1 or -1 to 1 depends on the backend and must be read from the device info.
  - The far-plane change is made by editing the vertex shader source as it is loaded, behind a shader define, so resource pack shaders also work. If a pack's shader lacks the expected position line, that shader is marked unpatched.
- **Refuse to defer when.** The dimension is not the overworld skybox; a shader pack is active; improved transparency is on (extra targets exist); any sky shader is unpatched; or a sky-changing mod is present that is not specifically handled. Polydium hooks four sky mods (Nuit, Cirrus, Skyboxify, Atmospherics), has special rules for OverflowAnimations, Voxy and Distant Horizons, and gives up entirely with OptiBoxes, Vitrail or ImmersiveVFX. That list is its main maintenance cost.
- **Risks.** Anything that draws in the sky pass and expects to be first, such as fog blending against the sky at the edge of the render distance, custom skies and distant terrain mods. At least eight commits in their history fix sky deferral with one mod or another.
- **Hooks (26.2).** `LevelRenderer.addSkyPass` (its executed body), the body of `addMainPass` at the call to `FeatureRenderDispatcher.PreparedFrame.executeSolid`, `SkyRenderer` pipeline choices, and `ShaderManager` source loading.
- **Snowball conflict.** Snowball ships a Custom Sky feature. It must either draw through the same far-plane path or block deferral while active.
- **Preconditions.** 1.21.10 and later, both backends.
- **Overlap.** Not done by vanilla 26.2, Sodium or the other listed mods as far as Polydium's rules show.
- Citation: `mixin/client/perf/MixinDeferredSky.java`, `client/perf/SkyFarPlane.java`. Commits 901106aa and 794f37d0 are later fixes.

### 3.14 Occlusion culling from last frame's depth (Sodium internals)

The largest single mechanism: about 1,850 lines in four classes plus 14 hook classes on 26.2.

- **Saves.** GPU vertex and fragment work for terrain sections hidden behind nearer terrain. Sodium's own graph culling works by section faces and keeps many sections that are really hidden, especially in cities and caves.
- **Costs.** CPU for testing, one small GPU pass and a readback per capture, several megabytes, and high complexity. Wrong answers show as missing terrain.

**Capture.**
1. After opaque terrain and before entities, draw the main depth buffer into a 320 by 180 single-channel float texture. Each target pixel keeps the farthest depth of all source pixels it covers, so one gap keeps the whole pixel open.
2. Copy it into one of three readback buffers and continue. When the GPU is done, copy the values to a CPU array. If all three buffers are busy, skip this capture.
3. Store with each capture the camera position, the view-projection matrix and a sequence number.

Capture rate: at most every 100 ms, only if the camera or matrix changed or eight frames have passed. The interval grows with the measured cost of a test so testing stays below half of the measured GPU waiting time, with a ceiling of 500 ms.

**Testing.**
1. If the camera moved more than 8 blocks since the capture, show everything and wait for a new capture.
2. Otherwise move the captured depth to the current eye position: each valid pixel is converted to a position, shifted, and written to the up to four target pixels it may cover, keeping the farthest value. Pixels nothing lands on count as open. Up to four threads share this in horizontal bands, claimed from a counter so the render thread never waits for a sleeping thread.
3. Build a chain of half-size images, each pixel the farthest of its four sources.
4. For each listed section, project the real bounds of its geometry, find the screen rectangle, pick the level where the rectangle spans at most four pixels per axis, and compare. The section is hidden only if every covered pixel is strictly nearer than the section's nearest corner, with a relative margin of one in a thousand.
5. Never hide a section that crosses the near plane or touches the screen edge.
6. Before single sections, test the union of a region's untested sections. If the union is hidden, all of them are.

**Reuse.** The result stays valid until the camera moves more than half a block, or a quarter of the distance to the nearest occluder if that is less; a new capture arrives; or the section lists change. New sections are tested alone.

**Tight section bounds.** While Sodium meshes a section, every vertex is included in a bounding box, stored in whole blocks with room for geometry up to 8 blocks outside the section, plus a hash of the opaque geometry. Tracking is off with a shader pack. An unknown box counts as the full section.

**Keeping it correct when the world changes.**
- A section whose box changed after the capture was taken may not be hidden by that capture.
- If the opaque geometry hash of a drawn section changed, the old blocks may no longer hide anything, so the depth pixels its old box covered are set to open in the captured data and in pending captures.
- Sections with animated cut-out textures (such as fire) are treated the same way in every capture, because their holes move.
- Changing the level drops all state.

**Turning itself off.** A meter measures how much of each half second the render thread spends waiting for the GPU: in the buffer swap and in fence waits, not counted with vsync. Culling runs only if that wait is above 2 percent and above culling's own cost. It also compares frame time with culling on against the last settled window with it off. If it does not help, each failed trial doubles the required gain, up to five doublings. Every 60 windows it switches itself off briefly to measure again. The first window after each switch is ignored. Separately, if fewer than 5 percent of sections are hidden on average, captures become up to 16 times rarer; at 15 percent they return to normal.

- **Hooks (26.2).** Vanilla: `LevelRenderer` main pass before `PreparedFrame.executeSolid`, `GlSurface.present`, `GlCommandEncoder.awaitSubmit`, `Minecraft.setLevel`. Sodium: `DefaultChunkRenderer.render` and `fillCommandBuffer`, `RenderRegion`, `ChunkRenderList`, `RenderSection.setInfo` and `delete`, `BuiltSectionInfo`, `ChunkBuildBuffers`, `ChunkMeshBufferBuilder.push`, and three sprite hooks.
- **Preconditions.** Sodium 0.9.2 or 0.9.4 on 26.2, 1.21.8 and later, no shader pack. Both backends.
- **Overlap.** Not the same as EntityCulling (entities) or Sodium (graph based). Vanilla 26.2 has nothing comparable.
- **Claims.** Commit 43838712: the rebuild runs about 40 times a second while flying, and claiming bands removed about 0.4 ms of waiting per rebuild. Commit 95325dec added the frame-time check. Changelog 1.4.46: "now turns itself off when it does not make frames faster".
- Citation: `client/perf/OcclusionCuller.java`, `OcclusionDepth.java`, `GpuWaitMeter.java`, `SectionBounds.java`, `mixin/client/perf/MixinOcclusionDepthCapture.java`, `MixinGl*WaitMeter.java`, `mixin/client/perf/sodium/MixinOcclusion*.java`.

### 3.15 Nearest-plane quad order (Sodium internals)

- **Saves.** Fragment work in terrain. Sodium groups quads by facing but not by depth inside a group.
- **Behaviour.** When a section mesh is finished, and for each of the six axis-aligned facings of opaque passes, sort quads by the plane they lie on, so the plane nearest to a camera that can see that facing is drawn first. Planes are grouped in steps of 32 position units before comparing and the sort is stable, so equal planes keep their order. If already sorted, do nothing. Reorder the raw vertex bytes in place.
- **Requires** Sodium's compact 20-byte vertex layout; anything else is skipped. Runs on chunk build threads.
- **Hook.** `ChunkBuildBuffers.createMesh`. Applies only to sections built after switching it on.
- **Risk.** Depends on the bit layout of Sodium's packed position. Output is identical for opaque geometry.
- Citation: `client/perf/NearestPlaneOrder.java`, `mixin/client/perf/sodium/MixinSodiumNearestPlaneOrder.java`.

### 3.16 Enclosed fluid skipping (vanilla and Sodium variants)

- **Saves.** Chunk build time in oceans. A water block surrounded by the same fluid on all six sides produces no geometry, but the fluid renderer still does its full work to find out.
- **Behaviour.** Before rendering a fluid block: if it is water or lava, no mod overrides its renderer (Fabric `FluidRenderingRegistry`), and all six neighbours hold the same fluid, skip it. The check stops at the first different neighbour.
- **Hooks (26.2).** Vanilla `SectionCompiler.compile` at `FluidRenderer.tesselate`; Sodium `ChunkBuilderMeshingTask.execute` at its fluid renderer call.
- **For Snowball.** With Sodium installed only the Sodium hook matters, so the vanilla half helps only players without Sodium.
- Citation: `client/perf/EnclosedFluid.java`, `mixin/client/perf/MixinEnclosedFluid.java`, `mixin/client/perf/sodium/MixinSodiumEnclosedFluid.java`.

### 3.17 Indirect terrain draws (Sodium internals)

- **Saves.** Driver CPU time. With OpenGL, one multi-draw call with client-side arrays makes the driver read every draw's parameters. Putting those commands in a GPU buffer and issuing one indirect multi-draw avoids it.
- **Behaviour (26.2).** Each Sodium draw batch also writes a 20-byte indirect command per draw as it is filled. Before the terrain pass begins, the commands of all non-empty batches are uploaded together. With persistent mapping they go to transient memory in groups of up to 512 KB; on discrete GPUs they are first written to staging memory and copied, because reading commands over the bus is slow; otherwise they go to a 4 MB ring with sub-data uploads. A generation number detects batches whose prepared commands are out of date, and those upload on demand.
- **Conditions.** Needs multi-draw-indirect and non-zero first instance. Disabled for Intel, where their comment says plain batched multi-draw was faster on every Intel GPU tested, including Arc A770, on both backends (unverified claim). Off for Iris tessellation.
- **On Vulkan** it only switches Sodium from its multi-draw backend to its own indirect backend under the same vendor rule.
- **Hooks.** Sodium `GLDrawBatch`, `DefaultChunkRenderer.render`, `DrawBackend.chooseBackend`, `VKIndirectContext.rotate`.
- Citation: `client/perf/SodiumGlIndirect.java`, `mixin/client/perf/sodium/MixinGlIndirect*.java`, `MixinIndirect*.java`. Commit fdbdb047.

### 3.18 Startup and reload (no Sodium)

- **Parallel block state caches.** At the end of bootstrap, vanilla builds a shape and light cache for every block state on one thread. Collect the states and build them on the common pool after fire block setup, restoring the context class loader on each worker. Hooks: `Blocks` static initialiser and `Bootstrap.bootStrap`. Off when ModernFix has its own version or with Jab's Fixed Minecraft. FerriteCore deduplicates inside this step and is not thread-safe there, so its hook is wrapped in a lock when it is present.
- **Background work.** `Main.main` optimises data fixers and preloads the crash report class on the main thread. Both move to daemon threads; startup joins the crash report thread where vanilla joined the data fixers. The crash report dummy must still be created by vanilla's own method, because crash reporters recognise it by its top stack frame (a regression they fixed in 3c541045).
- **No profile wait.** `Gui.addInitialScreens` blocks on the session profile request to decide whether to show a notice. Use the result only if it has already arrived. With a slow session server this removes a visible pause before the title screen. The notice may then be missed for that launch.
- **Inventory classes.** After loading finishes, a daemon thread loads about 20 classes used when the inventory is first opened (recipe book, creative inventory, effects, some Fabric ones) without initialising them, so the first open does not hitch.
- **Resource pack index.** `FilePackResources.listResources` scans every entry of the zip for each folder it lists. Build a sorted name index once per open zip (weakly held) and find the prefix by binary search. Return entries in the zip's original order. Directories are left out, as vanilla does.
- **Pipelines after a reload.** A reload drops all compiled pipelines, and those not in vanilla's static list compile again in the middle of play. Before applying the reload, remember which extra pipelines the old cache held and compile them together with the static list.
- **SPIR-V cache (Vulkan).** Store compiled SPIR-V on disk, named by a SHA-256 over a format tag, game version, shaderc version, shader name, type and full source. Files carry a magic number and CRC and are written to a temporary file then renamed. Any read problem means "compile normally". Hook: `com.mojang.blaze3d.vulkan.glsl.GlslCompiler.createIntermediary`. Vulkan only, so it does not help the default OpenGL path.
- **Unifont cache.** Keeps up to four parsed Unifont files keyed on file id, size overrides and a content hash, so resource reloads skip parsing them.
- **Claims.** None of these carries a number in the code or in the commits we read.
- Citation: `client/perf/BlockStateCacheBatch.java`, `StartupBackground.java`, `InventoryClassPreload.java`, `ZipPackIndex.java`, `LazyPipelines.java`, `SpirvCache.java`, `UnifontCache.java` and their mixins.

### 3.19 Glowing entity outlines (no Sodium)

Relevant to PvP: team glow and glow-based mods use this path.

- **Gate (simple).** On 26.2 vanilla clears the outline target and blends it over the screen whenever outlines are enabled for the player, even when nothing glows this frame. Ask the prepared feature frame whether it holds any outline geometry, and skip both the clear and the final blend when it does not. Hooks: the clear inside the `LevelRenderer.addMainPass` body, and `LevelRenderer.doEntityOutline`. The clear and the blend must use the same answer, or an old outline is blended.
- **Scissor (complex).** When something does glow, vanilla runs four full-screen post passes and a full-screen blend.
  - While outline geometry is uploaded, record a bounding box of the vertices per draw. Project the corners with the level projection and the draw's own model-view matrix, and take the union in screen space.
  - Grow it by 8 pixels: 2 for rasterisation, 2 for edge detection, 4 for the blur. Use it as the scissor rectangle for the four passes and the final blend. If the rectangle is empty, skip the draws.
  - Give up for the frame (full screen, as vanilla) when a corner is behind or almost on the camera plane, a value is not finite, a draw uses another pipeline or vertex format, or a mod added its own feature phase.
  - Give up until the next chain change when the post chain is not the vanilla one: exactly four passes, and every involved shader and JSON file comes from the vanilla pack. Off with Iris.
- **Saves.** GPU fill rate at high resolution. The gate helps every frame without glow; the scissor only frames with it.
- **Preconditions.** Gate 1.21.10 and later in this form; scissor on all versions. Both backends. The scissor stands down for VulkanMod.
- **Overlap.** Unknown for the listed mods. Snowball effects that draw into the outline target must be counted as outline geometry.
- Citation: `client/perf/OutlineScissor.java`, `mixin/client/perf/MixinOutlineScissor*.java`, `MixinEntityOutlineGate.java`.

### 3.20 Feature submission on 26.2 (no Sodium)

26.2 collects entity, text and item draws as "submits", groups them by phase and render type, uploads them and draws. Small savings along that path, all render thread CPU or garbage:

- **Pose pool.** Every submitted model copies the current pose. Keep up to 4,096 pose objects, hand them out in order, reset the index at the start of `Minecraft.runTick`. Past the limit, or off the render thread, allocate as vanilla does. Nothing may keep a pose beyond its frame. Hook: `SubmitNodeCollection.submitModel`.
- **Collection reuse.** `SubmitNodeStorage.drainPhases` removes the collection of every order that became empty, and the next frame creates it again. Drain without removing, unless there are more than 64.
- **GPU buffer pool.** `StagedVertexBuffer.GpuBufferPool.endFrame` destroys every pooled buffer that was not used that frame, so buffers are created and destroyed constantly when the draw load varies. Keep idle buffers for 60 frames.
- **Skip empty phases.** Remember whether anything was submitted to a `SimpleFeatureRenderPhase` since the last clear, so its emptiness check does not walk the contents. In `FeatureRenderDispatcher.PreparedFrame.executePhase`, return at once for a phase without groups.
- **Render type lookup.** Finding the matching draw for a render type is a linear search with deep equality. Compare cheap fields (pipeline identity, scissor) first, and above 8 entries use a hash index.
- **Fewer pipeline switches.** Within consecutive opaque batches, order by pipeline. Never reorder across a blended batch. Off with a shader pack.
- **Shared item quads (before 26.3).** Item model layers copy the model's quad list on every update. Point the layer at the model's own list instead, and make a private copy only if something asks to modify it. Hooks: `CuboidItemModelWrapper.update` and `ItemStackRenderState.LayerRenderState`.
- **Item bounds cache.** The bounding box for a single-layer item is cached by model extents, item transform, hand and the exact local matrix, up to 4,096 entries, then cleared. Not used for layers holding a Fabric mesh.
- **Preconditions.** 26.2 (the pose pool, collection reuse, quad sharing and bounds cache exist for older versions too). Any backend.
- **Overlap.** Unknown.
- Citation: `client/perf/SubmitPosePool.java`, `RenderTypeEquality.java`, `BatchOrder.java`, `ItemBoundsCache.java`, `mixin/client/perf/MixinSubmit*.java`, `MixinStagedVertexBufferPool.java`, `MixinEmptyFeaturePhase*.java`, `MixinRenderTypeEquality.java`, `MixinBatchPipelineSort.java`, `MixinItemLayerSharedQuads.java`.

### 3.21 Uniform uploads (no Sodium)

- **Ring buffers for per-frame uniforms.** The global settings and level projection uniforms are written through the command encoder each frame. Write them into a mapped ring buffer instead and bind the current slot. If the slot's fence has not signalled yet, use the vanilla path for that frame rather than wait. Hooks: `GlobalSettingsUniform.update`, `ProjectionMatrixBuffer.writeBuffer`.
- **Skip unchanged projections.** Remember the last matrix uploaded to a projection buffer, bit for bit, and skip the upload when it is the same. GUI projections rarely change.
- **Direct transform writes.** The per-draw transform block is 160 bytes on 26.2. Writing the two matrices, colour and offset straight to their fixed positions avoids the generic layout builder.
- **Preconditions.** 1.21.8 and later, any backend. The saving depends on the driver and is unmeasured.
- Citation: `client/perf/UniformRing.java`, `TransformWrites.java`, `mixin/client/perf/MixinGlobalSettingsUniformRing.java`, `MixinLevelProjectionRing.java`, `MixinProjectionUploadSkip.java`.

### 3.22 OpenGL backend state filtering (no Sodium, OpenGL only)

All on 26.2's `com.mojang.blaze3d.opengl`. They save driver CPU time per draw, so they matter with many small draws (GUI, entities).

- **Per-pass filtering in `GlCommandEncoder.trySetup`.** Within one render pass, skip rebinding uniform blocks when the program is the same and the pass marked nothing dirty (textures are still rebound), set draw buffers once per pass (not with Iris), skip an identical scissor, and skip an identical index buffer for the same vertex array. Forget everything when a new pass begins.
- **Vertex array lookup.** `VertexArrayCache` builds a list key for a map lookup on every bind. Remember the last bindings array by identity and its result.
- **Texture buffer attach.** Skip re-attaching a buffer to a buffer texture when that same buffer is already attached.
- **No framebuffer 0 after clears.** Clears and read-backs bind framebuffer 0 when done, and the next pass binds its own again. Leave it bound. Polydium claims the extra switch is expensive on NVIDIA. It has a user toggle, because a mod that assumes framebuffer 0 would break.
- **Coherent mapping (three hooks that only work together).** Create persistent buffers as coherent, map them coherent without explicit flushing, and skip the flush calls. On Windows on ARM, or when the renderer name shows OpenGL running on top of Direct3D 12, also drop the unsynchronised flag.
- **Skip the first clear.** `GameRenderer.render` clears the main target, and the level's own clear pass clears it again. Skip the first when a level will be drawn and no mod replaced the second.
- **Risk.** High for the size of the gain. Any mod calling OpenGL directly inside a pass makes the remembered state wrong, and the result is a wrong texture or missing geometry. Snowball's own raw OpenGL calls, if any, would have to reset it.
- Citation: `mixin/client/perf/opengl/*.java`, `mixin/client/perf/MixinSkipFirstMainClear.java`.

### 3.23 Per-tick and per-frame memos (no Sodium)

- **F3 entries.** Record what each vanilla debug entry prints and replay it for 250 ms, unless the level or either chunk object changed. The FPS entry and modded entries always run. It only helps while F3 is open. Hook: the entry's display call in `DebugScreenOverlay.extractRenderState`. This one is ported from Argentum.
- **Sound listener.** `SoundEngine.updateSource` queues a task to the sound thread every frame. Skip it when position and direction are unchanged, or when less than 5 ms passed since the last one. Forget the last value on `loadLibrary` and `stopAll`.
- **Entity shadows.** Each shadow looks up the blocks below, brightness and shape per frame. Cache that per block position for one client tick. Hook: `EntityRenderer.extractShadowPiece`.
- **Environment attributes.** The camera's attribute probe interpolates the same value many times per frame. Return the last result while both end values and the partial tick are the same. Hook: the value probe inside `EnvironmentAttributeProbe`.
- **Rain fog.** Reuse the camera's biome and sky light within a tick. Hook: `AtmosphericFogEnvironment.updateRainFogState`.
- **Precipitation.** Cache biome and rain-or-snow per column for weather rendering, at most 16,384 entries each, cleared when full. Sections with one biome are answered directly. With Serene Seasons, or a mod whose id is "seasons", always ask the original for the precipitation type. It needs careful invalidation when chunks or biomes change; the one commit after our base that touched it (3645f42a) was a crash fix.
- **Synced entity data.** The shared flags, custom name and name visibility are read constantly while rendering. Mirror them in plain fields on `Entity`, written from `SynchedEntityData` whenever a value is set or assigned. A missed write path would show stale flags (invisible, glowing, sneaking), so both hooks are needed.
- **Frustum test.** `Frustum.isVisible` only needs yes or no, but asks for the detailed answer. Use JOML's plain box test.
- **Interpolated cull boxes.** A correctness fix rather than a saving: cull entities by where they are drawn this frame, not by their position at the end of the tick, so fast players do not vanish at the screen edge.
- **Wake-ups.** Scheduling a task on the client thread wakes it every time. One pending wake is enough until the queue is polled again.
- Citation: `client/perf/DebugEntryCache.java`, `EntityShadowBlockCache.java`, `PrecipitationCache.java`, `SyncedDataCopy.java`, `EntityCullLerp.java`, and the mixins of the same names; `MixinSoundListenerThrottle.java`, `MixinEnvironmentAttributeMemo.java`, `MixinRainFogTickCache.java`, `MixinFrustumBoxTest.java`, `MixinTaskWakeCoalesce.java`.

### 3.24 Smoothness, reload and memory (no Sodium)

- **Deferred texture tick.** Animated textures upload on the tick, in the same frame as the rest of the tick work. Run the upload at the start of the next frame instead. If a second tick arrives first, run the pending one immediately. Spreads the tick spike over two frames. Changelog 1.4.46 claims smoother frames on such ticks.
- **Animated sprite order.** Group sprites that interpolate between frames before the others in the atlas upload, so the pipeline switches once.
- **Free mipmaps after upload.** Sprite contents keep all mip levels in native memory after the atlas upload. Close every level but the first. Saves memory only.
- **Hidden reload overlay.** During a resource reload with a level or screen open, keep drawing the game, let input through, and finish the reload as vanilla does (check for errors, call the finish callback, resize the current screen). Later commits show the hard parts: input reaching the screen, and text typed during the reload.
- **Language preload.** Parse the language files on a worker while the reload prepares. Use the result only if the selected language and text direction are unchanged when it is applied. Stands down for Language Reload.
- **Keep the audio device.** On resource reload, keep the OpenAL device and context instead of reopening them. Off with Sound Physics Remastered. One fix was needed for silent audio after a reload.
- **Unfocused fullscreen throttle (opt-in).** Treat an unfocused exclusive-fullscreen window like a minimised one for the frame limit.
- Citation: `client/perf/TextureTickDefer.java`, `AnimatedSpriteOrder.java`, `PreparedLanguage.java`, `AudioDeviceReuse.java`, `HiddenReloadOverlay.java` and their mixins; `MixinSpriteMipRelease.java`, `MixinUnfocusedFullscreenThrottle.java`.

### 3.25 Vulkan only (outline)

71 mixins on 26.2 tune the Vulkan backend: descriptor writes, pipeline cache on disk, memory pools, barriers. Not studied in depth, because they help only players who select Vulkan. Two ideas stand out:
- **Present on a worker.** With an uncapped present mode, hand the present call to a dedicated thread. Whether it is used is measured in windows of 128 frames, comparing the average frame time with and without it, and it stays off when more than 20 percent of the frame is spent blocked on the GPU.
- **Background vertex copy.** Copy entity vertices into mapped GPU memory on a helper thread in 32 KB pieces, with the render thread finishing whatever is left when the data is needed.

## 4. Changes from 36733f0c to bb967271

13 commits, releases 1.4.47 and 1.4.48, 29 files. The mechanisms above are unchanged except where noted.

| Commit | Relevance |
|---|---|
| 68267064 | **Matters.** Parallel particle extraction crashed with Iris 1.12.5 and gave particles the wrong type. Iris keeps the current particle id in global state and its own id array beside each particle storage. The fix keeps the id per worker thread, grows storage through its own grow method, and copies Iris's ids along with the rest. Any version of 3.5a must handle this, or turn itself off with Iris. |
| 470187b7 | Entity frustum culling skips a Sodium wrapper that allocates. 26.3 and later only, so not for us yet. |
| 3645f42a | Serene Seasons crash in the precipitation cache (1.21.1). Confirms that cache is fragile. |
| d551d377 | Skips handlers aimed at Iris mixins that Iris itself did not apply. |
| cb875390, a8518e77 | Vulkan shader compile fixes: reserved words used as names, and number formatting in non-Latin locales. The locale point applies to any shader source we build with string formatting. |
| e7a182a6 | Flashback crash on zero-size interface areas on 26.2. |
| a16d5131 | Copies mouse wheel events before deferring them (26.4 input library). |
| 31b81a9d, 32387266, b3763133 | Bobby, 1.21.1 outline and Cubes Without Borders fixes. Not relevant on 26.2. |
| 42ae0cdf, bb967271 | Releases. |

## 5. Ranked shortlist (our judgement, not measured)

Ranked for a HUD-heavy PvP client on 26.2 by expected gain, risk and independence. Measure each one before and after; no upstream number should be repeated as ours.

### Without Sodium internals

1. **Text caching (3.1, 3.2, plus the left-to-right shortcut and texture setup reuse in 3.3).** Best fit for a HUD-heavy client. Start with retained text per Snowball HUD element, then add the general cache with its thrash guard.
2. **GUI item baking and glint overlay (3.4).** Enchanted hotbars and armour HUDs are the normal PvP case. The overlay is the valuable half; baking alone only helps above about 67 frames per second.
3. **Particle bundle (3.5 b, c, d, f first, then 3.7 in place, then a).** Cheap and local. Leave parallel extraction for last because of Iris and thread safety.
4. **Outline gate (3.19, first half).** A few lines, saves a full-screen clear and blend in every frame without glow. The scissor is a later step.
5. **Submission path savings (3.20).** Pose pool, GPU buffer pool, collection reuse and empty-phase skip are small, contained and specific to 26.2.
6. **Per-tick memos (3.23).** Sound listener throttle, shadow cache, frustum test, and the F3 cache for players who keep F3 open. Easy to verify.
7. **Block entity light cache and idle ticks (3.10, 3.11).** Good in bases. Invalidation must be complete, and Lithium owns the chest half.
8. **Startup (3.18).** No profile wait, background data fixers, zip index and pipeline recompile after reload. Visible to users, low risk.
9. **Deferred sky (3.13).** Real GPU gain on weak hardware, but it must be designed together with Custom Sky.
10. **OpenGL state filtering (3.22).** Only after profiling shows driver time is the limit.

Skip for now: entity render state reuse (small gain, easy to leak state), precipitation cache (fragile).

### Needing Sodium internals

Put all of these behind an exact Sodium version list, as in section 2.

1. **Particle section culling (3.6).** One visibility call. Best ratio of gain to risk.
2. **Enclosed fluid skipping (3.16).** One small hook, faster chunk building near oceans.
3. **Nearest-plane quad order (3.15).** Contained, works on build threads, but tied to the vertex layout.
4. **Direct cuboid writes for model parts (3.9, Sodium half).** Useful in crowds. The vanilla half (array iteration, identity skip) can ship first without Sodium.
5. **Occlusion culling (3.14).** Potentially the largest gain when the GPU is the limit and possibly none otherwise. Also the most code, the most hooks and the worst failure mode (missing terrain). Treat it as its own project, and build the wait meter first.
6. **Indirect draws (3.17).** Depends on GPU vendor and driver, and Sodium may change its own backend. Lowest priority.
