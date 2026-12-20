# Performance mods: are the profiles current, and four candidates

Snapshot taken 2026-12-06. Data comes from Modrinth's public API (reachable; every call returned HTTP 200), the mods' GitHub repositories, Codeberg (Dynamic FPS) and the Snowball source in this worktree. Nothing was launched or benchmarked. "Inferred" means it was read from metadata or source and not run. Every performance number below is the mod author's own claim, not a measurement.

## Summary

- The launcher does not pin anything. For each mod, `resolveProfile` asks Modrinth for that mod's versions for the exact Minecraft version and loader, then takes the first entry (`launcher/src/core/performance/PerformanceProfiles.ts:83-92`). Modrinth returns the list newest first, so the launcher installs the newest build available at install time.
- The profile installer also takes betas and alphas. The mod browser prefers releases (`launcher/src/core/mods/Modrinth.ts:134-146`), but the profile installer doesn't. Today that installs Sodium as a beta on both versions: 0.9.4-beta.1 on 26.2 and 0.8.15-beta.2 on 1.21.11.
- **Visual Quality on 26.2 should fail to launch (inferred).** Sodium 0.9.4-beta.1 for 26.2 declares `"breaks": {"iris": "<=1.11.4"}`, and the newest Iris for 26.2 is 1.11.4. In Fabric, a matching `breaks` entry is a hard failure, so the loader should refuse to start. If the release were picked instead (Sodium 0.9.2, which only breaks Iris `<=1.11.2`), the pair would work. On 1.21.11 the pair works: Sodium 0.8.15-beta.2 breaks Iris `<=1.10.7`, and the newest Iris is 1.10.8.
- Installed profile mods are never updated by the launcher. Once a profile is installed, later launches don't look for newer versions (`launcher/src/core/Launcher.ts:399-400`). Updating is a manual step in the mod browser.
- ModernFix is already in Maximum FPS, but it has no Fabric build for 26.2 or 1.21.11, and its author has stopped Fabric support for new Minecraft versions. On both supported versions, Maximum FPS therefore installs exactly the same mods as FPS Boost.
- 1.8.9: none of the profile mods has a Legacy Fabric build. The launcher already turns profiles off on Legacy Fabric.
- Candidates: only MoreCulling is worth benchmarking, with caveats (it needs Cloth Config, its 26.2 builds have to be matched to the right Sodium version, and its author asks clients to contact him). Dynamic FPS mostly overlaps Background FPS Limit. EBE and ModernFix have no builds for Snowball's versions.

## How the launcher picks versions

- **Profiles** (`PerformanceProfiles.ts:36-41`):
  - Balanced: Sodium, Lithium, FerriteCore.
  - FPS Boost: Balanced plus ImmediatelyFast and Entity Culling.
  - Maximum FPS: FPS Boost plus ModernFix.
  - Visual Quality: Sodium, Iris, FerriteCore, ImmediatelyFast.
- **Resolution:** the launcher queries `GET /v2/project/<slug>/version?game_versions=["<mc>"]&loaders=["fabric"]` (Quilt adds `"quilt"`) and uses `versions[0]` and its primary file. It doesn't filter by `version_type`, and it doesn't install dependencies.
- **When it runs:** only when the selected profile changes, or when no managed mods are recorded (`Launcher.ts:399-400`). It also requires the "install mods" setting to be on (`Launcher.ts:398`, `Launcher.ts:516-527`). Otherwise the profile uses whatever jars are already in the folder.
- **Legacy Fabric:** profiles are turned off for 1.8.9 (`Launcher.ts:234`, `Launcher.ts:399`, `Launcher.ts:511-513`).
- **In-game Boost presets** ask the launcher for a profile on the next launch (`client/src/main/java/dev/snowballclient/client/module/fps/FpsBoost.java:197-215`):
  - Max FPS requests `maximum-fps`.
  - Balanced requests `fps-boost`, not `balanced`.
  - Quality requests `visual-quality`.
  So on 26.2, choosing the Quality preset leads to the broken Sodium/Iris pair on the next launch, provided "install mods" is on.
- **In-game mod rows:** `client/src/main/java/dev/snowballclient/client/module/ModuleRegistry.java:158-164` lists Sodium, Lithium, FerriteCore, Entity Culling and ImmediatelyFast. These rows only enable or disable jars that are already installed; they never choose a version. There's no row for ModernFix or Iris. `PerformanceCompat.KNOWN` lists both, but only to report them.
- **1.8.9 client:** under FPS BOOST it registers only Boost and Smart Culling (`client/legacy/src/main/java/dev/snowballclient/client/module/ModuleRegistry.java:89-91`). Its Boost changes video settings only and never asks the launcher for a profile.
- **Existing test:** `launcher/test/core.test.ts:330-340` already expects ModernFix to come back unavailable on 26.2.

## Part A: profile mods vs. newest on Modrinth

"Newest" means the first entry of the launcher's exact query (Fabric loader, exact game version). I also checked that this entry is the newest by `date_published`, and it was in every case.

| Mod | In profiles | MC | Newest on Modrinth (Fabric) | Type | Published | Newest release, if different | Launcher picks | Current? |
|---|---|---|---|---|---|---|---|---|
| Sodium | Balanced, FPS Boost, Max FPS, Visual Quality | 26.2 | mc26.2-0.9.4-beta.1-fabric | beta | 2026-11-24 | mc26.2-0.9.2-fabric (2026-09-11) | 0.9.4-beta.1 | Newest, but it's a beta, and it breaks Iris 1.11.4 (Visual Quality) |
| Sodium | same | 1.21.11 | mc1.21.11-0.8.15-beta.2-fabric | beta | 2026-11-25 | mc1.21.11-0.8.14-fabric (2026-08-28) | 0.8.15-beta.2 | Newest, but a beta |
| Lithium | Balanced, FPS Boost, Max FPS | 26.2 | mc26.2-0.25.3-fabric | release | 2026-07-29 | - | same | Yes |
| Lithium | same | 1.21.11 | mc1.21.11-0.21.4-fabric | release | 2026-03-11 | - | same | Yes |
| FerriteCore | all four | 26.2 | 9.0.0-fabric (covers 26.1 to 26.3) | release | 2026-03-24 | - | same | Yes |
| FerriteCore | all four | 1.21.11 | 8.2.0-fabric | release | 2026-01-25 | - | same | Yes |
| ImmediatelyFast | FPS Boost, Max FPS, Visual Quality | 26.2 | 1.16.5+26.2-fabric | release | 2026-09-16 | - | same | Yes |
| ImmediatelyFast | same | 1.21.11 | 1.14.3+1.21.11-fabric | release | 2026-06-30 | - | same | Yes |
| Entity Culling | FPS Boost, Max FPS | 26.2 | 1.12.2 (entityculling-fabric-1.12.2-mc26.2.jar) | release | 2026-11-22 | - | same | Yes |
| Entity Culling | same | 1.21.11 | 1.12.2 (entityculling-fabric-1.12.2-mc1.21.11.jar) | release | 2026-11-22 | - | same | Yes |
| ModernFix | Max FPS | 26.2 | **none** | - | - | - | nothing; reported as "unavailable" | No build exists |
| ModernFix | Max FPS | 1.21.11 | **none** | - | - | - | nothing; reported as "unavailable" | No build exists |
| Iris | Visual Quality | 26.2 | 1.11.4+26.2-fabric | release | 2026-09-13 | - | same | Yes, but the Sodium beta breaks it |
| Iris | Visual Quality | 1.21.11 | 1.10.8+1.21.11-fabric | release | 2026-09-29 | - | same | Yes |
| All of the above | all | 1.8.9 (Legacy Fabric) | none have a `legacy-fabric` build | - | - | - | profiles are off on Legacy Fabric | Not applicable |

The only 1.8.9 build of Entity Culling is a 2022 Forge build (1.5.0-forge-1.8.9).

What is stale or wrong:

1. **No version is pinned**, so nothing is stale at install time. But the launcher picks betas, and betas can carry `breaks` entries that the current release doesn't.
2. **The Sodium/Iris pair on 26.2 (inferred, not launched).**
   - Sodium's own metadata, read at tag `mc26.2-0.9.4-beta.1`, has `"breaks": {"iris": "<=1.11.4"}`.
   - The same file at tag `mc26.2-0.9.2` has `"iris": "<=1.11.2"`.
   - Iris for 26.2 is versioned `1.11.4+mc26.2`, and the head of its 26.2 branch is still 1.11.4. Build metadata after `+` is ignored when versions are compared, so the `<=1.11.4` rule matches.
   - The Fabric spec says a matching `breaks` entry "causes a hard failure".
   - Sodium's 0.9.4-beta.1 changelog warns that its refactor "may break some third-party mods".
3. **Installed instances are frozen** at whatever was newest on install day. Updates go through the mod browser's "Check for updates" (`Modrinth.ts:212-224`), which recognises profile-installed jars by SHA-1. That check sends no version-type filter to Modrinth's `version_files/update` (`Modrinth.ts:406-409`), so it may offer the same Sodium beta. Not verified.
4. **ModernFix has no Fabric build for 26.2 or 1.21.11.** The Maximum FPS description ("plus load-time fixes where available") never applies on supported versions.
5. **The fix to consider:** resolve profile mods with the existing release-first `pickVersion` instead of `versions[0]`. That would choose Sodium 0.9.2 / 0.8.14 today, and the 26.2 Iris problem goes away. The other profile mods' newest builds are already releases.

## Part B: candidates

### ModernFix

- **Slug and licence:** `modernfix` (Modrinth id nmDcB62a). Licence LGPL-3.0-only (Modrinth). The project is already in the Maximum FPS profile.
- **Last releases:**
  - Newest overall: 5.28.x on 2026-11-28, for Forge 1.20.1 and NeoForge 1.21.1.
  - Newest Fabric release: 5.25.2+mc1.20.1 on 2025-12-08.
  - Newest Fabric builds for 1.21.x: 5.25.1+mc1.21.1 (2025-11-08) and 5.20.3+mc1.21.4 (2025-02-08). Nothing on Fabric is newer than 1.21.4.
- **Maintenance:** active on Forge and NeoForge, and NeoForge has builds for 26.1 and 26.1.2. Fabric is dropped for new versions. In issue #653 (2026-05-03), the owner said he is a solo developer and no longer has time to maintain two loaders. He would rather spend that time on older versions that still have active modpacks.
- **Builds:** 26.2 Fabric: none. 1.21.11 Fabric: none. 1.8.9 Legacy Fabric: none.
- **Conflicts:** moot, since there's nothing to install. Modrinth lists no incompatibilities for its Fabric builds.
- **What it claims:** faster launch and world loading, lower memory use, and bug fixes. The headline claim (roughly twice as fast to launch) is about Forge 1.16-1.19.2 modpacks, not a light Fabric client.
- **Overlap with Snowball:** Snowball has no startup or memory module. FerriteCore, already in every profile, covers some of the memory side.
- **Verdict:** skip (no Fabric build for 26.2 or 1.21.11, and the author has said Fabric won't get new versions). Separately, the Maximum FPS entry always resolves to "unavailable". Remove it or reword the profile description.

### MoreCulling

- **Slug and licence:** `moreculling` (Modrinth id 51shyZVL). Licence GPL-3.0-only.
- **Last releases:** 1.9.2 (for 26.3) and 1.8.2 (for 26.2), both 2026-11-08. Newest build: 1.8.4 beta for 26.2, 2026-11-29.
- **Maintenance:** actively maintained. The repo was last pushed 2026-12-04 and has 33 open issues and PRs.
- **Builds:**
  - 26.2 Fabric: 1.8.4 (beta, 2026-11-29). Newest release: 1.8.2 (2026-11-08).
  - 1.21.11 Fabric: 1.6.2 (release, 2026-02-17).
  - 1.8.9: none. It ships for Fabric, Quilt and NeoForge only.
- **Dependencies:** requires Cloth Config (Modrinth dependency, plus `cloth-config >=16.0.0` in `fabric.mod.json`). The profile installer doesn't resolve dependencies, so Cloth Config would need its own profile entry.
- **Conflicts:**
  - **Sodium's side:** Sodium for 26.2 (0.9.2 and 0.9.4-beta.1) and for 1.21.11 (0.8.14 and 0.8.15-beta.2) breaks `moreculling <1.6.0-beta.2`. Current MoreCulling builds are newer than that.
  - **MoreCulling's side, 26.2:**
    - The 26.2 branch head (1.8.4) breaks `sodium <=0.9.3`. That came from commit 22a7a58f7d, "Fix incompat with sodium 0.9.4", on 2026-11-26.
    - Before that commit the file only broke `sodium <=0.6.6`, so 1.8.2 (released 2026-11-08) should run with Sodium 0.9.2. This is inferred from the source history; I didn't read the jar.
    - Net effect on 26.2: the newest MoreCulling needs the Sodium beta, and the Sodium beta breaks Iris 1.11.4. The release set (Sodium 0.9.2 + MoreCulling 1.8.2 + Iris 1.11.4) should work.
  - **Fabric API:** MoreCulling breaks Fabric API `<=0.145.2`. The newest Fabric API for 26.2 is 0.161.1, so that's fine.
  - **1.21.11:** MoreCulling's own `breaks` on 1.21.11: not verified.
  - **Iris, ImmediatelyFast, FerriteCore:** none of their `fabric.mod.json` files mention MoreCulling, and MoreCulling's doesn't mention them.
  - **Lithium and Entity Culling:** I didn't read their metadata (not verified). Modrinth lists no incompatibilities either way.
  - **Issue tracker:** six open issues mention Sodium and one mentions Iris. None is a Fabric 26.2 or 1.21.11 incompatibility; #485 is a NeoForge 1.21.1 crash. In #472, a user reports seeing the same FPS before and after in a village test. That's one anecdote, and a reason to measure.
  - **Modded blocks:** its wiki warns that blocks from mods with wrong cull shapes can get culled incorrectly. There's a per-mod toggle for this.
- **Permission:** the Modrinth description says the author doesn't allow clients or other mods to merge MoreCulling without permission, and asks to be contacted. Snowball would download it from Modrinth rather than merge it, but Snowball is a client. Ask the author before putting it in a profile. (Legal reading not verified.)
- **What it claims:** it culls faces that vanilla keeps:
  - faces between non-full blocks (bamboo, chorus plants, fences);
  - leaves, item frames, paintings and sign text;
  - beacon beams, end gateways, rain and snow, and clouds.
  The author's example is about 136 to about 210 FPS in a bamboo forest, with a "results may vary drastically" caveat.
- **Overlap with Snowball:**
  - Smart Culling (`SmartCulling.java`, `platform/WorldCulling.java`, `mixin/BlockEntityCullingMixin.java`) skips whole entities and block entities that walls hide, using a ray walk through the block grid. MoreCulling mostly removes faces inside chunk meshes, which Smart Culling doesn't touch.
  - They overlap a little: sign text, item frames and beacon beams.
  - Entity Culling, already in FPS Boost, overlaps Smart Culling far more than MoreCulling does.
- **Verdict:** candidate to benchmark. Use 1.6.2 on 1.21.11 now, and the release set on 26.2. Contact the author first.

### Enhanced Block Entities (EBE)

- **Slug and licence:** `ebe` (Modrinth id OVuFYfre). Licence LGPL-3.0-only.
- **Last release:** 0.11.3+1.21.4 on 2025-01-20.
- **Maintenance:** appears unmaintained for newer Minecraft versions.
  - The repo was last pushed 2025-05-26 and has 148 open issues and PRs.
  - Update requests for 1.21.5 (#292, #293) and 1.21.6 (#299, #303) are still open. #293 has only user comments, the latest from 2025-11-07.
- **Builds:** 26.2 none, 1.21.11 none, 1.8.9 none. The newest supported version is 1.21.4.
- **Conflicts:**
  - `fabric.mod.json` on its 1.21.4 branch breaks only `optifabric`.
  - The description says v0.10.2+ works with Sodium 0.6+ without Indium.
  - Open issues include chest lid flashing with Sodium (#109), rendering errors with Sodium 0.6.0-beta.1 (#247), a crash with shaders (#174), and invisible block entities with shaders (#53).
- **What it claims:** chests, ender chests, signs, bells, beds, shulker boxes and decorated pots are drawn as baked block models instead of entity models, while keeping their animations. The author's example is 1,700 chests at +155% FPS.
- **Overlap with Snowball:** Smart Culling skips hidden chests, signs, banners and heads; EBE makes the visible ones cheaper. These are different approaches. Inferred: block entities that EBE bakes into the chunk mesh would no longer pass through the `BlockEntityRenderDispatcher` hook that Smart Culling uses.
- **Verdict:** skip (no build for 26.2 or 1.21.11, and no release since January 2025).
- **Aside, not researched:** Better Block Entities (`better-block-entities`, LGPL-3.0-or-later, updated 2026-11-07, has 26.2 Fabric builds) does a similar job on current versions. Sodium 0.9.4-beta.1 breaks it at `<=1.3.9`.

### Dynamic FPS

- **Slug and licence:** `dynamic-fps` (Modrinth id LQ3K71Q1). Licence MIT. The source is on Codeberg (LostLuma/Dynamic-FPS).
- **Last release:** 3.11.10 (for 26.3) on 2026-09-15/16.
- **Maintenance:** maintained. The repo was updated 2026-12-05 and has 5 open issues.
- **Builds:**
  - 26.2 Fabric: 3.11.9 (release, 2026-06-16).
  - 1.21.11 Fabric: 3.11.6 (release, 2026-04-05).
  - 1.8.9: nothing on Modrinth. The repo has folders for old versions; whether any of them targets Legacy Fabric 1.8.9 is not verified.
- **Dependencies:** Fabric API is required. Mod Menu and Cloth Config are optional (they're only needed for the config screen).
- **Conflicts:**
  - Modrinth lists no incompatibilities.
  - The Sodium, Iris, MoreCulling, ImmediatelyFast and FerriteCore `fabric.mod.json` files don't mention it.
  - Its own main `fabric.mod.json` is generated at build time, and I didn't read the published jar, so its `breaks` list is not verified.
  - Issue tracker: one open issue mentions Sodium (#256, a feature request about windows hidden behind other windows). None mention Iris.
- **Runtime download:** the battery feature downloads a native library at runtime. The mod checks it against stored hashes, and it can be turned off. Snowball's launcher scans mods for stealer and loader behaviour (`Launcher.ts:444-455`). Whether that scan flags this download is not verified.
- **What it claims:**
  - lower FPS, volume and toast notifications depending on window state (focused, hovered, unfocused, minimised), an idle timeout and battery;
  - a fix for a vanilla bug that causes high background CPU use;
  - no world rendering while the resource-reload overlay covers it.
- **Overlap with Snowball:**
  - Background FPS Limit (`module/fps/InactiveFpsLimiter.java`, default 30 FPS, range 5-120) caps FPS while the window isn't active, through `mixin/FramerateLimitTrackerMixin.java:12-15`.
  - Dynamic FPS adds hovered, minimised, idle and battery states, volume control, and the CPU fix.
  - With both installed, both would change the frame limit; how they stack is not verified.
- **Verdict:** already covered by Background FPS Limit for FPS. What it adds is about power and CPU while you're not playing, not in-game FPS. Benchmark it only if the project starts measuring background CPU or power.

## Other notes

- **List order:** the launcher relies on Modrinth returning versions newest first. Every list I fetched was in descending date order (one tie at the same timestamp in ImmediatelyFast's full list), but I didn't find that order documented. Not verified as a guarantee.
- **Entity Culling and Smart Culling:** Entity Culling (in FPS Boost and Max FPS) and Snowball's Smart Culling both skip hidden entities and block entities. A benchmark of FPS Boost should run with each one on alone and with both on.
- **26.3:** Modrinth already has 26.3 builds for most of these mods. Snowball doesn't target 26.3, so they're left out.

## Sources

URLs are shown readable; in the actual requests, brackets and quotes were URL-encoded. Requests were sent with the User-Agent `snowball-research/1.0`.

Modrinth API:
- https://api.modrinth.com/v2/projects?ids=["sodium","lithium","ferrite-core","immediatelyfast","entityculling","modernfix","iris","moreculling","ebe","dynamic-fps"]
- https://api.modrinth.com/v2/project/{slug}/version?game_versions=["26.2"]&loaders=["fabric"] and the same with ["1.21.11"], for sodium, lithium, ferrite-core, immediatelyfast, entityculling, modernfix, iris (the launcher's own query)
- https://api.modrinth.com/v2/project/{slug}/version?include_changelog=false for sodium, lithium, ferrite-core, immediatelyfast, entityculling, modernfix, iris, moreculling, ebe, dynamic-fps
- https://api.modrinth.com/v2/versions?ids=["xJZxADzI","rkdTcxoT"] (the Sodium versions Iris names as dependencies)
- https://api.modrinth.com/v2/projects?ids=["9s6osm5g","mOgUt4GM"] (Cloth Config, Mod Menu)
- https://api.modrinth.com/v2/project/fabric-api/version?game_versions=["26.2"]&loaders=["fabric"]&include_changelog=false and the same for ["1.21.11"]
- https://api.modrinth.com/v2/version/Ql1mFeyg (Sodium mc26.2-0.9.4-beta.1 changelog)
- https://api.modrinth.com/v2/search?query=better%20block%20entities&limit=5&facets=[["project_type:mod"],["versions:26.2"],["categories:fabric"]]

GitHub:
- https://api.github.com/repos/CaffeineMC/sodium
- https://api.github.com/repos/IrisShaders/Iris
- https://api.github.com/repos/CaffeineMC/lithium-fabric (redirects to CaffeineMC/lithium)
- https://api.github.com/repos/malte0811/FerriteCore
- https://api.github.com/repos/RaphiMC/ImmediatelyFast
- https://api.github.com/repos/tr7zw/EntityCulling
- https://api.github.com/repos/embeddedt/ModernFix
- https://api.github.com/repos/fxmorin/moreculling
- https://api.github.com/repos/FoundationGames/EnhancedBlockEntities
- https://api.github.com/repos/{repo}/git/trees/{branch}?recursive=1 for CaffeineMC/sodium (dev), IrisShaders/Iris (26.3-new), FxMorin/MoreCulling (master), FoundationGames/EnhancedBlockEntities (1.21.4), RaphiMC/ImmediatelyFast (26.3), tr7zw/EntityCulling (main), malte0811/FerriteCore (26.1)
- https://api.github.com/repos/CaffeineMC/sodium/git/matching-refs/tags/mc26.2
- https://api.github.com/repos/CaffeineMC/sodium/git/matching-refs/tags/mc1.21.11
- https://api.github.com/repos/CaffeineMC/sodium/git/matching-refs/heads/
- https://api.github.com/repos/IrisShaders/Iris/git/matching-refs/heads/
- https://api.github.com/repos/IrisShaders/Iris/git/matching-refs/tags/1.1
- https://api.github.com/repos/IrisShaders/Iris/tags?per_page=100
- https://api.github.com/repos/FxMorin/MoreCulling/git/matching-refs/heads/
- https://api.github.com/repos/FxMorin/MoreCulling/git/matching-refs/tags/1.8
- https://api.github.com/repos/FxMorin/MoreCulling/git/matching-refs/tags/1.6
- https://api.github.com/repos/FxMorin/MoreCulling/commits?sha=26.2&path=fabric/src/main/resources/fabric.mod.json&per_page=6
- https://api.github.com/repos/embeddedt/ModernFix/branches?per_page=100
- https://api.github.com/search/issues?q=repo:FxMorin/MoreCulling is:issue is:open sodium
- https://api.github.com/search/issues?q=repo:FxMorin/MoreCulling is:issue is:open iris
- https://api.github.com/search/issues?q=repo:FoundationGames/EnhancedBlockEntities is:issue is:open sodium
- https://api.github.com/search/issues?q=repo:FoundationGames/EnhancedBlockEntities is:issue is:open iris
- https://api.github.com/search/issues?q=repo:FoundationGames/EnhancedBlockEntities is:issue 1.21.5 OR 1.21.11 OR 26.1 OR update
- https://api.github.com/search/issues?q=repo:embeddedt/ModernFix is:issue fabric 1.21.5 OR 1.21.11 OR 26.1 OR "fabric support"
- https://github.com/embeddedt/ModernFix/issues/653 (read via api.github.com/repos/embeddedt/ModernFix/issues/653 and /comments)
- https://github.com/embeddedt/ModernFix/issues/683 (same, via API)
- https://github.com/FoundationGames/EnhancedBlockEntities/issues/293 (same, via API)
- https://github.com/FxMorin/MoreCulling/issues/485, /472 (titles from search results)
- https://github.com/FoundationGames/EnhancedBlockEntities/issues/53, /109, /174, /247, /292, /299, /303 (titles from search results)
- https://raw.githubusercontent.com/CaffeineMC/sodium/dev/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/CaffeineMC/sodium/mc26.2-0.9.4-beta.1/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/CaffeineMC/sodium/mc26.2-0.9.2/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/CaffeineMC/sodium/mc1.21.11-0.8.15-beta.2/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/CaffeineMC/sodium/mc1.21.11-0.8.14/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/IrisShaders/Iris/26.3-new/common/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/IrisShaders/Iris/26.2/common/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/IrisShaders/Iris/1.21.11/common/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/IrisShaders/Iris/26.2/build.gradle.kts
- https://raw.githubusercontent.com/IrisShaders/Iris/26.2/gradle.properties
- https://raw.githubusercontent.com/FxMorin/MoreCulling/master/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/FxMorin/MoreCulling/26.2/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/FxMorin/MoreCulling/f828886e89/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/FxMorin/MoreCulling/26.2/gradle.properties
- https://raw.githubusercontent.com/wiki/FxMorin/MoreCulling/Home.md
- https://raw.githubusercontent.com/wiki/FxMorin/MoreCulling/BlockState-Culling.md
- https://raw.githubusercontent.com/FoundationGames/EnhancedBlockEntities/1.21.4/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/RaphiMC/ImmediatelyFast/26.3/fabric/src/main/resources/fabric.mod.json
- https://raw.githubusercontent.com/malte0811/FerriteCore/26.1/Fabric/src/main/templates/fabric.mod.json
- https://raw.githubusercontent.com/embeddedt/ModernFix/1.20/README.md

Codeberg (Dynamic FPS):
- https://go.lostluma.net/dynamic-fps-source (redirects to https://codeberg.org/LostLuma/Dynamic-FPS)
- https://go.lostluma.net/dynamic-fps-issues (redirects to https://codeberg.org/LostLuma/Dynamic-FPS/issues)
- https://codeberg.org/api/v1/repos/LostLuma/Dynamic-FPS
- https://codeberg.org/api/v1/repos/LostLuma/Dynamic-FPS/git/trees/main?recursive=true&per_page=1000
- https://codeberg.org/api/v1/repos/LostLuma/Dynamic-FPS/contents?ref=main, /contents/module?ref=main, /contents/version?ref=main, /contents/version/r26.2.0-fabric?ref=main
- https://codeberg.org/api/v1/repos/LostLuma/Dynamic-FPS/issues?state=open&type=issues&q=sodium&limit=30 (and q=iris)
- https://codeberg.org/LostLuma/Dynamic-FPS/raw/branch/main/module/common/src/main/resources/fabric.mod.json
- https://codeberg.org/LostLuma/Dynamic-FPS/raw/branch/main/module/framerate-limit/r26.2.0/src/main/resources/fabric.mod.json
- https://codeberg.org/LostLuma/Dynamic-FPS/issues/256

Fabric:
- https://wiki.fabricmc.net/documentation:fabric_mod_json_spec (`breaks` = hard failure, `conflicts` = warning)

Requests that failed (404), listed for completeness:
- https://raw.githubusercontent.com/embeddedt/ModernFix/26.1/settings.gradle
- https://raw.githubusercontent.com/embeddedt/ModernFix/1.21.1/settings.gradle
- https://raw.githubusercontent.com/wiki/FxMorin/MoreCulling/Compatibility.md
- https://raw.githubusercontent.com/IrisShaders/Iris/26.2/buildSrc/src/main/kotlin/Constants.kt
- https://codeberg.org/LostLuma/Dynamic-FPS/raw/branch/main/src/main/resources/fabric.mod.json
