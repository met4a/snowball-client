# Performance mod catalogue

Data from the Modrinth API on 2026-12-20, loader Fabric, Minecraft 26.2 and 1.21.11. Conflicts come from each jar's own `fabric.mod.json`. Nothing here was launched in game.

## Main findings

1. **Visual Quality should fail on 26.2 as defined today.** It takes the newest Sodium (0.9.4) and the newest Iris (1.11.4). Sodium 0.9.4 declares `breaks: iris <=1.11.4`, and Fabric Loader ignores the `+mc26.2` suffix when comparing versions, so it will refuse to start. The pair that works by metadata is **Sodium 0.9.2 + Iris 1.11.4**.
2. **Maximum FPS is the same as FPS Boost on both versions.** The `modernfix` project has no Fabric build for either. `modernfix-mvus` does, with the same mod id.
3. **Profiles need pinned sets, not "newest of each".** Sodium's add-ons follow specific Sodium versions, so the newest of each do not always fit together.

## Launcher profiles today

Defined in `launcher/src/core/performance/PerformanceProfiles.ts:36-41`.

| Profile | Mods (Modrinth slugs) |
|---|---|
| Balanced | sodium, lithium, ferrite-core |
| FPS Boost | Balanced + immediatelyfast, entityculling |
| Maximum FPS | FPS Boost + modernfix |
| Visual Quality | sodium, iris, ferrite-core, immediatelyfast |

- **Version choice:** not pinned. `resolveProfile` (lines 78-101) asks Modrinth for versions matching the exact game version and loader, then takes `versions[0]` (line 92), the first result. It does not filter by release type, so a newer beta or alpha would be installed. The mod browser's `pickVersion` (`launcher/src/core/mods/Modrinth.ts:140`) does prefer releases, but profiles do not use it.
- **Hashes:** SHA-1 and size are checked on download (`launcher/src/core/download/DownloadManager.ts:165-181`). The expected SHA-1 comes from the same live API response, so this catches corruption, not a changed upstream file. SHA-512 is not used. If the API gave no SHA-1, the hash check would be skipped.
- **Source:** only `https://cdn.modrinth.com/` URLs ending in `.jar` are accepted (line 94).
- **Dependencies:** not read or installed. Entity Culling, for example, needs Fabric API, which the launcher installs separately.
- **Conflicts:** `CONFLICT_RULES` (lines 51-56) covers Sodium/OptiFabric, Sodium/Embeddium, Iris/OptiFabric and "Iris requires Sodium". Nothing in `launcher/src/core/mods/` reads a mod's `breaks` field, so finding 1 is not caught before launch.
- **Off by default:** profiles only download mods when `performance.installMods` is on (`launcher/src/core/settings/LauncherSettings.ts:50`, used at `launcher/src/core/Launcher.ts:399` and `:516`).

## Sets that fit together

Checked by comparing every pick's `depends` and `breaks` against every other pick.

| Minecraft | Use | Sodium | Iris | Sodium Extra | MoreCulling |
|---|---|---|---|---|---|
| 26.2 | With shaders | 0.9.2 | 1.11.4 | 0.9.5 | 1.8.2 |
| 26.2 | Without shaders | 0.9.4 | none | 0.9.6 | 1.8.4 (beta) |
| 1.21.11 | Either | 0.8.15 | 1.10.8 | 0.9.6 | 1.6.2 |

Better Block Entities 1.4.0 was built for Sodium 0.9.4. Its jar also accepts 0.9.2, but that pairing needs an in-game test. Optimized Block Entities does not depend on Sodium.

## Declared conflicts among the candidates

| Mod | Cannot load with | Versions |
|---|---|---|
| Sodium 0.9.4 | Iris 1.11.4 and older | 26.2 |
| Sodium 0.9.4 | Better Block Entities 1.3.9 and older | 26.2 |
| MoreCulling 1.8.3 and 1.8.4 (beta) | Sodium 0.9.3 and older | 26.2 |
| Cull Fewer Leaves | MoreCulling | both |
| Moonrise | C2ME | both |
| Moonrise | ScalableLux (it provides `starlight`, which Moonrise breaks) | both |
| Sodium Extra 0.9.6 | any Sodium other than 0.9.4 (26.2) or 0.8.15 (1.21.11) | both |

Not declared, but real:

- MoreCulling 1.8.2 with Sodium 0.9.4. The 1.8.3 beta changelog says it fixes this incompatibility.
- Optimized Block Entities and Better Block Entities replace the same rendering. Use one.
- Moonrise switches off the overlapping parts of Lithium and FerriteCore itself, according to its page.

## Licences to check before shipping

The launcher downloads these from Modrinth to the player's machine, which is different from bundling the jars. This is a summary, not legal advice.

| Mod | What to know |
|---|---|
| Sodium | PolyForm Shield 1.0.0: source-available, with a non-compete condition. Polydium (needed by Tekst) uses a PolyForm Shield licence too. |
| Entity Culling | tr7zw Protective License: no commercial advantage or monetary compensation. The page forbids redistributing the jar outside Modrinth and CurseForge. Already in two launcher profiles. |
| GLA | All Rights Reserved. |
| C2ME | Modrinth says LGPL-3.0-only. The repo is LGPL-3.0-only with an All Rights Reserved OpenCL module. The two jars listed here declare MIT and do not contain that module. |
| MoreCulling | GPL-3.0. The page also asks clients to get permission before merging it. |
| Particle Core | MIT, but it needs Fzzy Config, whose licence is the custom `TDL-M`. |
| Tekst, Moonrise, Chunky, spark | GPL-3.0: fine to download, not to bundle into the MIT client. |
| Dynamic FPS | MIT. The 1.21.11 jar marks its battery textures All Rights Reserved. |

## Minecraft 26.2 (Fabric)

| Mod | Version | Type | Date | SHA-1 | Licence: Modrinth / repo | Side | Needs | Notes and conflicts |
|---|---|---|---|---|---|---|---|---|
| [Sodium](https://modrinth.com/mod/sodium/version/ptevCkYt) | mc26.2-0.9.4-fabric | release | 2026-12-08 | `194d95478968b87588c45621b9c3ba4e8cadb40b` | LicenseRef-Polyform-Shield-1.0.0 / PolyForm-Shield-1.0.0 | client | - | breaks iris <=1.11.4, so it cannot load with the newest Iris (1.11.4). Use 0.9.2 with Iris. breaks betterblockentities <=1.3.9. Source-available, not open source. |
| [Lithium](https://modrinth.com/mod/lithium/version/f7vZ0VWU) | mc26.2-0.25.3-fabric | release | 2026-07-29 | `435ad0289209bb72195e7a423756a03f5dfa5a9a` | LGPL-3.0-only / LGPL-3.0 | both; mainly integrated server | - | breaks optifabric. |
| [FerriteCore](https://modrinth.com/mod/ferrite-core/version/d5ddUdiB) | 9.0.0-fabric | release | 2026-03-24 | `eac76ff0f3753422c61b2c44487d0d195d88d4bc` | MIT / MIT | both (memory) | - | 9.0.0 declares minecraft >=26.1 <27. |
| [ModernFix-mVUS](https://modrinth.com/mod/modernfix-mvus/version/L57PZeYe) | 5.27.21-build.1 | release | 2026-12-05 | `3c0af7b7fc7728667ef190b998adf26828a1bab6` | LGPL-3.0-only / LGPL-3.0-or-later (header) | both (load time, memory) | fabric-api | Modrinth lists Fabric API as required; the jar does not. Fork of ModernFix with the same mod id "modernfix"; never install both. breaks dashloader <5.0.0-beta.1. |
| [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast/version/PzdmDwx6) | 1.16.6+26.2-fabric | release | 2026-12-14 | `6b38eaad1e168843c278ced01b9b12ba60509dec` | LGPL-3.0-or-later / LGPL-3.0 | client | - | - |
| [Entity Culling](https://modrinth.com/mod/entityculling/version/Ninn8CgH) | 1.12.3 | release | 2026-12-08 | `008e317e7bc5a022540b3bd99a51ed211c19c32f` | LicenseRef-tr7zw-Protective-License / tr7zw Protective License | client | fabric-api | Licence bars commercial advantage or monetary compensation; project page allows Modrinth/CurseForge-hosted modpacks and forbids redistributing the jar anywhere else. breaks tlskincape. Needs Fabric API. |
| [More Culling](https://modrinth.com/mod/moreculling/version/Qc7V2eKG) | 1.8.2 | release | 2026-11-08 | `0c84eb55036d82e34b329658c481fd8b84c6f0e1` | GPL-3.0-only / GPL-3.0 | client | cloth-config | Not compatible with Sodium 0.9.4: 1.8.3 beta changelog says "fix incompat with sodium 0.9.4", and 1.8.4 beta breaks sodium <=0.9.3. Use 1.8.2 with Sodium 0.9.2, or 1.8.4 beta with 0.9.4. Conflicts with Cull Fewer Leaves. Needs Cloth Config. Project page: clients may not merge it without permission. |
| [BadOptimizations](https://modrinth.com/mod/badoptimizations/version/Yvs8Kmgr) | 3.0.2 | release | 2026-12-08 | `074b20e416206e11713fd98ede0e770bf3530146` | ISC / ISC | client | - | - |
| [Krypton](https://modrinth.com/mod/krypton/version/5WeL0Nkz) | 0.3.1 | release | 2026-07-14 | `c83ed92c0f9f8523d7e6096151e74222fea91e96` | LGPL-3.0-only / LGPL-3.0 | both (networking) | - | - |
| [Concurrent Chunk Management Engine (Fabric)](https://modrinth.com/mod/c2me-fabric/version/hfq4dPFH) | 0.4.1-beta.1.0+26.2 | beta | 2026-06-21 | `284370db4ccf66653de0d250f4b990f4ed41fe1f` | LGPL-3.0-only / LGPL-3.0-only, except c2me-opts-accel-opencl (All Rights Reserved) | mainly integrated server | - | BETA; no release build exists. Newer alpha: 0.4.2-alpha.0.73 (2026-11-26). Conflicts with Moonrise. This jar and its modules declare MIT and do not contain the OpenCL module; later builds may differ. |
| [Very Many Players (Fabric)](https://modrinth.com/mod/vmp-fabric/version/HvWbv5xG) | 0.2.0+beta.7.237+26.2 | alpha | 2026-12-19 | `cb8bb53e94dcc87b18f738e5b1149dda5fe2631b` | MIT / MIT | mainly integrated server; aimed at high player counts | - | ALPHA only. |
| [Debugify](https://modrinth.com/mod/debugify/version/p9lCmVmH) | 26.2.0.1 | release | 2026-09-24 | `6c21e7639c4f6c1a9587dd82f31ff2811289ef87` | LGPL-3.0-only / LGPL-3.0 | both (bug fixes) | - | - |
| [Iris Shaders](https://modrinth.com/mod/iris/version/gxZWWnKH) | 1.11.4+26.2-fabric | release | 2026-09-13 | `bd0b24731a94b8fe164531e6345718d30ab08ed2` | LGPL-3.0-only / LGPL-3.0 | client (shaders) | sodium | Broken by Sodium 0.9.4; pins Sodium 0.9.2 (xJZxADzI) on Modrinth. breaks canvas, embeddium, optifabric, physicsmod <=3.0.13, distanthorizons <=2.1.99 and others. |
| [Moonrise](https://modrinth.com/mod/moonrise-opt/version/72EQ5QZf) | 1.1.2+151ce65 | release | 2026-08-23 | `d31338bc63c5dd571d209315a15446d95765c0d8` | GPL-3.0-only / GPL-3.0 | mainly integrated server | - | breaks c2me, notenoughcrashes and starlight. ScalableLux "provides" starlight, so it is excluded too. |
| [Particle Core](https://modrinth.com/mod/particle-core/version/NPLw1nMG) | 0.3.3+fix1+26.2 | release | 2026-10-10 | `1e04e1a40ea29c704c5ce008a8e737938a53a7f5` | MIT / MIT | client | fabric-language-kotlin, fzzy-config, fabric-api | Needs Fzzy Config (licence LicenseRef-TDL-M) and Fabric Language Kotlin. |
| [ScalableLux](https://modrinth.com/mod/scalablelux/version/FuGn0NlI) | 0.2.1+fabric.2b08348 | release | 2026-06-12 | `4f04d101866a35a50c713efec7181a33f9f657e2` | LGPL-3.0-only / LGPL-3.0 | mainly integrated server (light updates) | - | provides "starlight", so Moonrise rejects it. breaks phosphor. |
| [Sodium Extra](https://modrinth.com/mod/sodium-extra/version/JLwO95QA) | mc26.2-0.9.6+fabric | release | 2026-12-08 | `b5eaa6f0007473c9fee1c6fad00f7056aed76e98` | LGPL-3.0-only / LGPL-3.0 | client | sodium | Jar pins Sodium to exactly 0.9.4. For Sodium 0.9.2 use Sodium Extra 0.9.5. breaks iris <1.7.0 and reeses-sodium-options <1.8.4. Needs Fabric Loader >=0.20.1. |
| [Dynamic FPS](https://modrinth.com/mod/dynamic-fps/version/Sv2umZQf) | 3.11.11 | release | 2026-12-08 | `9da23813071eb74d1a15519d8ce5a9d1e0421005` | MIT / MIT | client (unfocused/idle only) | fabric-api | Does not raise in-game FPS. Needs Fabric API. |
| [Cull Fewer Leaves](https://modrinth.com/mod/cull-fewer-leaves/version/i9qer0In) | 1.1.3 | release | 2026-11-28 | `9dec64b499fa598b4e324224c02786eb436e0a3e` | LGPL-3.0-only / LGPL-3.0 | client | sodium, fabric-api | Two 1.1.3 uploads exist for 26.2; this is the later one. Continuation of Cull Less Leaves. breaks moreculling. Needs Sodium. |
| [Optimized Block Entities [OBE]](https://modrinth.com/mod/obe/version/vSWQspQu) | 1.3.2 | release | 2026-12-19 | `463ef40e963d30d3ccc8a62e35588e4a1a3c6acb` | LGPL-3.0-or-later / LGPL-3.0 | client | fabric-api | Optimized Block Entities. Same job as Better Block Entities: pick one (overlap is not declared). Not tied to Sodium. breaks older EMF/ETF. Needs Fabric API. |
| [Better Block Entities](https://modrinth.com/mod/better-block-entities/version/5ybAUsJb) | 1.4.0+mc26.2 | release | 2026-12-19 | `855119b2206b57c8162c61519e857fe4bb7af52e` | LGPL-3.0-or-later / LGPL-3.0 | client | sodium | Built for Sodium 0.9.4 (Modrinth pin ptevCkYt); jar accepts >=0.9.0. Released 2026-12-19, so very new. Same job as Optimized Block Entities: pick one. Needs Sodium. |
| [Async Logger](https://modrinth.com/mod/asynclogger/version/3Klv7aWV) | 2.2.3+26.1.2-fabric | release | 2026-10-14 | `d578e9e067c8f598bb5eee60b8a1d575edbbcfdf` | LGPL-3.0-only / LGPL-3.0 | client | - | Bundles LMAX Disruptor (Apache-2.0). |
| [Fast Server Pings](https://modrinth.com/mod/fastserverpings/version/ULVx1pVA) | 1.1.5+26.4 | release | 2026-11-14 | `988643a387adbdd5d636afcb38417c91c32eba24` | MIT / MIT | client (server list only) | - | File is named 26.4 but declares minecraft >=26.1 <26.5. No in-game FPS effect. |
| [Faster Shadow Mapper [FSM]](https://modrinth.com/mod/faster-shadow-mapper/version/PQ6EJxIc) | 1.0.2 | release | 2026-09-25 | `8e700b78d4f766167c0dd2c3a4f5d26c98d7d8b4` | MIT / MIT (template placeholders left in) | client (shaders only) | fabric-api | Redundant with Iris 1.11.2+, which builds it in. Supersedes the Iris-only FISM (fism) by the same author. |
| [Faster Iris Shadow Mapper [FISM]](https://modrinth.com/mod/fism/version/4HgtdJ7f) | 1.0.4 | release | 2026-06-19 | `91daf226c77ddd078fd8ce17ff7371f443829d8d` | MIT / MIT (template placeholders left in) | client (shaders only) | fabric-api | Obsolete: built into Iris since 1.11.2. Iris-only sibling of Faster Shadow Mapper. |
| [Gnetum](https://modrinth.com/mod/gnetum/version/TfKYm6vt) | 4.7.0+26.2-fabric | release | 2026-12-14 | `645a05dcb19badca7aab260af6c5cf293647faf4` | LGPL-3.0-only / LGPL-3.0 | client (HUD) | fabric-api | Project page: compatible with ImmediatelyFast. Spreads HUD updates over frames; test against the Snowball HUD. Needs Fabric API. |
| [GLA](https://modrinth.com/mod/gla/version/3y0lo8dU) | 1.2.0 | release | 2026-12-09 | `a8e3f1e253557826516f78c3c2b294b20309265e` | LicenseRef-All-Rights-Reserved / All Rights Reserved | client, macOS only | - | OpenGL Additions for macOS. No use on Windows. |
| [Ixeris](https://modrinth.com/mod/ixeris/version/FjHHi7Ya) | 4.7.1+26.2-fabric | release | 2026-12-14 | `9dc551e3785cc7719d026bfb2dd624388378939d` | LGPL-3.0-only / LGPL-3.0 | client (input/event polling) | - | - |
| [Slipstream](https://modrinth.com/mod/slipstream/version/lO79NMOH) | 0.2.0-26.3-fabric | release | 2026-12-11 | `bf57f4324e20be1f195f02a2b45e063cf4aff0e2` | MIT / MIT (template placeholders left in) | client, macOS only | - | File is named 26.3 but declares minecraft >=26.1. Frame presentation for macOS. No use on Windows. |
| [Tekst](https://modrinth.com/mod/tekst/version/uD9vBrd5) | 2.4.0+26.2 | release | 2026-12-17 | `40637ed5ea97a148d71eb20e669a9d24aca64fd9` | GPL-3.0-only / GPL-3.0 | client (text) | oneconfig, sodium, polydium | Needs Sodium, OneConfig (LGPL-3.0 with additional terms) and Polydium (PolyForm Shield). |
| [Sciophobia](https://modrinth.com/mod/sciophobia/version/NPhooHoA) | 2.0.2 | release | 2026-11-07 | `69b8f3eba5d91659b1e1faeba1a898aaecf51455` | LGPL-3.0-only / LGPL-3.0 | client (text shadows) | - | File is named 26.3 but declares minecraft >=26.1. A text-shadow customiser, not mainly an optimiser. |
| [Windows Priority Boost](https://modrinth.com/mod/windows-priority-boost/version/ZKOItDNB) | 1.0.0 | release | 2026-08-04 | `1d069d8c141083ac762451ca48514fb3868a976c` | MIT / MIT | client, Windows only | - | One build for all versions; declares no minecraft range. |
| [Chunky](https://modrinth.com/mod/chunky/version/4TTPJJVn) | 1.5.116 | release | 2026-12-12 | `01d379fb671fbb58c74f9e622716b6e39a534cfe` | GPL-3.0-only / GPL-3.0 | tool (world pre-generation) | fabric-api | Benchmark tool. Needs Fabric API. |
| [spark](https://modrinth.com/mod/spark/version/9no1HuPN) | 1.10.199-fabric | release | 2026-12-08 | `2c95e04736646da11e6283335e1272a4e63507c9` | GPL-3.0-only / GPL-3.0 | tool (profiler) | - | Benchmark tool. |
| [Mod Menu](https://modrinth.com/mod/modmenu/version/tYTaNv6M) | 20.0.5 | release | 2026-12-10 | `969992457c8ab4aeca8fa8a3bff5391c39cc277a` | MIT / MIT | client (menu) | fabric-api, placeholder-api | Text Placeholder API is required but bundled in the jar. |
| [Fabric API](https://modrinth.com/mod/fabric-api/version/DObWGuFb) | 0.161.2+26.2 | release | 2026-12-13 | `8f9e9b7263127296ff1c607b3944138599ce9919` | Apache-2.0 / Apache-2.0 | library | - | Dependency, not a candidate. |
| [Sodium](https://modrinth.com/mod/sodium/version/xJZxADzI) *(alternate)* | mc26.2-0.9.2-fabric | release | 2026-09-11 | `62a70961a5b3e06938e06ab5f2dc4c5a51cf3323` | LicenseRef-Polyform-Shield-1.0.0 / PolyForm-Shield-1.0.0 | client | - | Newest Sodium that loads with Iris 1.11.4 (breaks iris <=1.11.2). |
| [Sodium Extra](https://modrinth.com/mod/sodium-extra/version/GJjGKm2A) *(alternate)* | mc26.2-0.9.5+fabric | release | 2026-10-25 | `ac099861fd861f5de2b62501f9c3c07ee81c5046` | LGPL-3.0-only / LGPL-3.0 | client | sodium | Pins Sodium to exactly 0.9.2; pair with Sodium 0.9.2 + Iris 1.11.4. |
| [More Culling](https://modrinth.com/mod/moreculling/version/raGdCS1A) *(alternate)* | 1.8.4 | beta | 2026-11-29 | `9627df4b290a29aba43b10c4e93b8d27d8c17c7f` | GPL-3.0-only / GPL-3.0 | client | cloth-config | BETA. For Sodium 0.9.4; breaks sodium <=0.9.3. |
| ModernFix (`modernfix`) | **none** | - | - | - | LGPL-3.0-only | - | - | No Fabric build for either version. Newest Fabric build is 5.25.2 for 1.20.1 (2025-12-08); the mVUS page says upstream no longer releases Fabric builds. Use ModernFix-mVUS. |
| Enhanced Block Entities (`ebe`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.4. Use OBE or Better Block Entities. |
| Cull Less Leaves (`cull-less-leaves`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.1. Continued as Cull Fewer Leaves. |
| Noisium (`noisium`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.6; the Modrinth project is now unlisted. Server-side worldgen. |
| Starlight (`starlight`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.20.4; no longer maintained. ScalableLux is the successor. |
| LazyDFU (`lazydfu`) | **none** | - | - | - | MIT | - | - | Stops at 1.20.6; its page says it is mostly unnecessary since 1.19.4. |

## Minecraft 1.21.11 (Fabric)

| Mod | Version | Type | Date | SHA-1 | Licence: Modrinth / repo | Side | Needs | Notes and conflicts |
|---|---|---|---|---|---|---|---|---|
| [Sodium](https://modrinth.com/mod/sodium/version/YDluZZCl) | mc1.21.11-0.8.15-fabric | release | 2026-12-08 | `16491ddd2d516aef2d1c59a018630883911e3ff4` | LicenseRef-Polyform-Shield-1.0.0 / PolyForm-Shield-1.0.0 | client | - | breaks iris <=1.10.7; Iris 1.10.8 is fine. Source-available, not open source. |
| [Lithium](https://modrinth.com/mod/lithium/version/Ow7wA0kG) | mc1.21.11-0.21.4-fabric | release | 2026-03-11 | `203bdcb26e97b3217b045e1182651a7d7b6462ec` | LGPL-3.0-only / LGPL-3.0 | both; mainly integrated server | - | breaks optifabric. |
| [FerriteCore](https://modrinth.com/mod/ferrite-core/version/Ii0gP3D8) | 8.2.0-fabric | release | 2026-01-25 | `c2e2f5e008f5bc9f401dfad8ca94909917006b65` | MIT / MIT | both (memory) | - | - |
| [ModernFix-mVUS](https://modrinth.com/mod/modernfix-mvus/version/QrRIY2rV) | 5.26.3-build.2 | release | 2026-09-28 | `5a51d1a9768bbf9943e6eef83abf43d2b82baa30` | LGPL-3.0-only / LGPL-3.0-or-later (header) | both (load time, memory) | - | Fork of ModernFix with the same mod id "modernfix"; never install both. breaks dashloader <5.0.0-beta.1. |
| [ImmediatelyFast](https://modrinth.com/mod/immediatelyfast/version/H6kGSQ5g) | 1.14.4+1.21.11-fabric | release | 2026-12-14 | `f8b73455a14b575fb6627076a4a422140844895e` | LGPL-3.0-or-later / LGPL-3.0 | client | - | - |
| [Entity Culling](https://modrinth.com/mod/entityculling/version/TEVSrwME) | 1.12.3 | release | 2026-12-08 | `05bc7ea2e52c1481228027a7fbea527e2d3ffecb` | LicenseRef-tr7zw-Protective-License / tr7zw Protective License | client | fabric-api | Licence bars commercial advantage or monetary compensation; project page allows Modrinth/CurseForge-hosted modpacks and forbids redistributing the jar anywhere else. breaks tlskincape. Needs Fabric API. |
| [More Culling](https://modrinth.com/mod/moreculling/version/wOzykoLV) | 1.6.2 | release | 2026-02-17 | `11a929de62650cc536244d4c2ba889fa84c1c0f2` | GPL-3.0-only / GPL-3.0 | client | cloth-config | Conflicts with Cull Fewer Leaves. Needs Cloth Config. Project page: clients may not merge it without permission. |
| [BadOptimizations](https://modrinth.com/mod/badoptimizations/version/v0MMPMmh) | 3.0.1 | release | 2026-11-28 | `e446f18ea34fe5ac43287fcfd612b4afa77d20c9` | ISC / ISC | client | - | - |
| [Krypton](https://modrinth.com/mod/krypton/version/O9LmWYR7) | 0.2.10 | release | 2025-10-05 | `94ddaeeae6ca7fecc79e54a0aa02a5438a775a99` | LGPL-3.0-only / LGPL-3.0 | both (networking) | - | Predates 1.21.11; declares minecraft >=1.21. |
| [Concurrent Chunk Management Engine (Fabric)](https://modrinth.com/mod/c2me-fabric/version/olrVZpJd) | 0.3.6.0.0 | release | 2025-12-31 | `587f9a3d9e4591e8e1a1c3eda61ed2f7bfa5dc46` | LGPL-3.0-only / LGPL-3.0-only, except c2me-opts-accel-opencl (All Rights Reserved) | mainly integrated server | - | Newer alpha: 0.4.0-alpha.0.28 (2026-10-11). Conflicts with Moonrise. This jar and its modules declare MIT and do not contain the OpenCL module; later builds may differ. |
| [Very Many Players (Fabric)](https://modrinth.com/mod/vmp-fabric/version/UewvbtTL) | 0.2.0+beta.7.228+1.21.11 | alpha | 2026-12-19 | `ab7db9f5fed2238045ab1a979b7b7634376bd9b2` | MIT / MIT | mainly integrated server; aimed at high player counts | - | ALPHA only. |
| [Debugify](https://modrinth.com/mod/debugify/version/eY6cliLn) | 1.21.11+1.2 | release | 2026-09-28 | `996ddc157481f3350310fde42da3fb89bab067bc` | LGPL-3.0-only / LGPL-3.0 | both (bug fixes) | yacl, fabric-api | Needs YACL (per Modrinth) and Fabric API. |
| [Iris Shaders](https://modrinth.com/mod/iris/version/ka9PDlsN) | 1.10.8+1.21.11-fabric | release | 2026-09-29 | `acfbe6d065b6c35d85c14da04d35e073363f3acf` | LGPL-3.0-only / LGPL-3.0 | client (shaders) | sodium | Needs Sodium 0.8.x; Modrinth pin is 0.8.14, and 0.8.15 also satisfies both jars. breaks canvas, embeddium, optifabric, physicsmod <=3.0.13, distanthorizons <=2.1.99 and others. |
| [Moonrise](https://modrinth.com/mod/moonrise-opt/version/ksbx9Ph5) | 0.9.0-beta.4+d086547 | beta | 2026-02-15 | `565917ee66d790eeb59b59e04fefc9a7cc614c6e` | GPL-3.0-only / GPL-3.0 | mainly integrated server | - | BETA; no release build exists. breaks c2me, notenoughcrashes and starlight. ScalableLux "provides" starlight, so it is excluded too. |
| [Particle Core](https://modrinth.com/mod/particle-core/version/kIlv5noY) | 0.3.2+1.21.11 | release | 2026-02-05 | `9d5b466bd0eabcf49564c760b9e88d781cbe0feb` | MIT / MIT | client | fabric-api, fzzy-config, fabric-language-kotlin | Needs Fzzy Config (licence LicenseRef-TDL-M) and Fabric Language Kotlin. |
| [ScalableLux](https://modrinth.com/mod/scalablelux/version/PV9KcrYQ) | 0.1.6+fabric.c25518a | release | 2025-09-26 | `9df93ab6442fa374c17fab6b5181fe2c215d9d5b` | LGPL-3.0-only / LGPL-3.0 | mainly integrated server (light updates) | - | Predates 1.21.11; declares minecraft >1.21.1. provides "starlight", so Moonrise rejects it. breaks phosphor. |
| [Sodium Extra](https://modrinth.com/mod/sodium-extra/version/FHJKuXxl) | mc1.21.11-0.9.6+fabric | release | 2026-12-08 | `10b81b211dd6ffb2b955797e68ef486c7a356254` | LGPL-3.0-only / LGPL-3.0 | client | sodium | Jar pins Sodium to exactly 0.8.15. breaks iris <1.7.0 and reeses-sodium-options <1.8.4. Needs Fabric Loader >=0.20.1. |
| [Dynamic FPS](https://modrinth.com/mod/dynamic-fps/version/Fab7e5Th) | 3.11.6 | release | 2026-04-05 | `2e5ab45e69b43812491cfa34f8f7a4ce7623c233` | MIT / MIT | client (unfocused/idle only) | fabric-api | Jar marks its battery textures All Rights Reserved. Does not raise in-game FPS. Needs Fabric API. |
| [Cull Fewer Leaves](https://modrinth.com/mod/cull-fewer-leaves/version/wV9V8Iww) | 1.1.2 | release | 2026-03-27 | `de9ddf108622b1b517f575dff5d7ebbd152cf47b` | LGPL-3.0-only / LGPL-3.0 | client | sodium | Continuation of Cull Less Leaves. breaks moreculling. Needs Sodium. |
| [Optimized Block Entities [OBE]](https://modrinth.com/mod/obe/version/jeDQm3sL) | 1.3.2 | release | 2026-12-19 | `9ee5baf93fd146b22146d6d81158317ee416fc7e` | LGPL-3.0-or-later / LGPL-3.0 | client | fabric-api | Optimized Block Entities. Same job as Better Block Entities: pick one (overlap is not declared). Not tied to Sodium. breaks older EMF/ETF. Needs Fabric API. |
| [Better Block Entities](https://modrinth.com/mod/better-block-entities/version/VTUyYQyY) | 1.3.4+mc1.21.11 | release | 2026-05-11 | `e9f247278ef17128fbfcd2b0e248ac02a3de279b` | LGPL-3.0-or-later / LGPL-3.0 | client | sodium | Same job as Optimized Block Entities: pick one. Needs Sodium. |
| [Async Logger](https://modrinth.com/mod/asynclogger/version/P5wu4rZ2) | 2.2.3+1.21.11-fabric | release | 2026-10-14 | `1514721244703f0c0b8710a999e79b5599596bee` | LGPL-3.0-only / LGPL-3.0 | client | - | Bundles LMAX Disruptor (Apache-2.0). |
| [Fast Server Pings](https://modrinth.com/mod/fastserverpings/version/2BvcoPHo) | 1.1.4+1.21.11 | release | 2026-08-01 | `6bbe2b1395699b1739f680bc0a57b766102db786` | MIT / MIT | client (server list only) | - | No in-game FPS effect. |
| [Faster Shadow Mapper [FSM]](https://modrinth.com/mod/faster-shadow-mapper/version/EwqmcYgR) | 1.0.2 | release | 2026-09-27 | `9a987c70267b192b2a132a8118bd90b9bf73897d` | MIT / MIT (template placeholders left in) | client (shaders only) | fabric-api | Supersedes the Iris-only FISM (fism) by the same author. |
| [Faster Iris Shadow Mapper [FISM]](https://modrinth.com/mod/fism/version/9ek39DRZ) | 1.0.2 | release | 2026-06-14 | `2d3304575766008462d1e1474c673fcde0ff06f1` | MIT / MIT (template placeholders left in) | client (shaders only) | fabric-api | Iris-only sibling of Faster Shadow Mapper. |
| [Gnetum](https://modrinth.com/mod/gnetum/version/I21KasUl) | 4.7.0+1.21.11-fabric | release | 2026-12-14 | `4249742d19edc1b1a48b031f7c6cac4cb5d31795` | LGPL-3.0-only / LGPL-3.0 | client (HUD) | fabric-api | Project page: compatible with ImmediatelyFast. Spreads HUD updates over frames; test against the Snowball HUD. Needs Fabric API. |
| [GLA](https://modrinth.com/mod/gla/version/3y0lo8dU) | 1.2.0 | release | 2026-12-09 | `a8e3f1e253557826516f78c3c2b294b20309265e` | LicenseRef-All-Rights-Reserved / All Rights Reserved | client, macOS only | - | OpenGL Additions for macOS. No use on Windows. |
| [Ixeris](https://modrinth.com/mod/ixeris/version/MP0R3Y33) | 4.7.1+1.21.11-fabric | release | 2026-12-14 | `86aff6ae8d1437bcd371c9e4c4d507fa6e28a434` | LGPL-3.0-only / LGPL-3.0 | client (input/event polling) | - | - |
| [Slipstream](https://modrinth.com/mod/slipstream/version/o9u5V6ii) | 0.2.0-1.21.11-fabric | release | 2026-12-11 | `cd8df1335435a560edf37f8b8afeb6ca082f0add` | MIT / MIT (template placeholders left in) | client, macOS only | - | Frame presentation for macOS. No use on Windows. |
| [Tekst](https://modrinth.com/mod/tekst/version/9HcF2FqT) | 2.4.0+1.21.11 | release | 2026-12-17 | `2a23e43ed6c2a8fd9dfe59fa2389ea1ac22e1220` | GPL-3.0-only / GPL-3.0 | client (text) | sodium, oneconfig, polydium | Needs Sodium, OneConfig (LGPL-3.0 with additional terms) and Polydium (PolyForm Shield). |
| [Sciophobia](https://modrinth.com/mod/sciophobia/version/kYotWaB4) | 1.2.5 | release | 2026-01-25 | `3cd7a96b3ba721e6d088f333d79cb8a2a39186cc` | LGPL-3.0-only / LGPL-3.0 | client (text shadows) | modmenu, fabric-api, yacl | Needs YACL and Fabric API. breaks feather, labymod. A text-shadow customiser, not mainly an optimiser. |
| [Windows Priority Boost](https://modrinth.com/mod/windows-priority-boost/version/ZKOItDNB) | 1.0.0 | release | 2026-08-04 | `1d069d8c141083ac762451ca48514fb3868a976c` | MIT / MIT | client, Windows only | - | One build for all versions; declares no minecraft range. |
| [Chunky](https://modrinth.com/mod/chunky/version/1CpEkmcD) | 1.4.55 | release | 2025-12-22 | `19c34a23a5c1b2f6c73117b8eb4524b521e1926b` | GPL-3.0-only / GPL-3.0 | tool (world pre-generation) | fabric-api | Benchmark tool. Needs Fabric API. |
| [spark](https://modrinth.com/mod/spark/version/gonLOAU1) | 1.10.170-fabric | release | 2026-03-26 | `2a3745baa44e11672c4befe3beeccef758581f80` | GPL-3.0-only / GPL-3.0 | tool (profiler) | - | Benchmark tool. |
| [Mod Menu](https://modrinth.com/mod/modmenu/version/cLkYaVuL) | 17.0.1 | release | 2026-09-24 | `d5612d70bda58e0179b177ca9990e57471e67d19` | MIT / MIT | client (menu) | fabric-api, placeholder-api | Newer beta: 17.1.0-beta.2 (2026-12-10). Text Placeholder API is required but bundled in the jar. |
| [Fabric API](https://modrinth.com/mod/fabric-api/version/aBAd8A8F) | 0.141.7+1.21.11 | release | 2026-12-04 | `e5805026aba354802b6117cc69ec483650909a73` | Apache-2.0 / Apache-2.0 | library | - | Dependency, not a candidate. |
| ModernFix (`modernfix`) | **none** | - | - | - | LGPL-3.0-only | - | - | No Fabric build for either version. Newest Fabric build is 5.25.2 for 1.20.1 (2025-12-08); the mVUS page says upstream no longer releases Fabric builds. Use ModernFix-mVUS. |
| Enhanced Block Entities (`ebe`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.4. Use OBE or Better Block Entities. |
| Cull Less Leaves (`cull-less-leaves`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.1. Continued as Cull Fewer Leaves. |
| Noisium (`noisium`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.21.6; the Modrinth project is now unlisted. Server-side worldgen. |
| Starlight (`starlight`) | **none** | - | - | - | LGPL-3.0-only | - | - | Stops at 1.20.4; no longer maintained. ScalableLux is the successor. |
| LazyDFU (`lazydfu`) | **none** | - | - | - | MIT | - | - | Stops at 1.20.6; its page says it is mostly unnecessary since 1.19.4. |

## How candidates were matched

- **Cull Fewer Leaves:** `cull-fewer-leaves`, the continuation of `cull-less-leaves`.
- **Optimized Block Entities:** `obe` is the project with that name. `better-block-entities` and `ebe` (Enhanced) are separate projects, so all three are listed.
- **Faster Shadow Mapper:** `faster-shadow-mapper`. The Iris-only `fism` by the same author is listed too.
- **Moonrise:** `moonrise-opt`. The `moonrise` slug is an unrelated mod about the moon.
- **GLA:** `gla` ("OpenGL Additions for macOS").

## Method and limits

- "Newest" means the newest release; a beta or alpha is used only where no release exists, and the Type column says so.
- "Side" combines Modrinth's client/server fields with the project description. The "mainly integrated server" label is a judgement.
- SHA-1 and SHA-512 are the values Modrinth reports. Only the two C2ME jars were read in full and matched their SHA-1. For the rest, only metadata was read from the jar; no jars were saved.
- The repo licence is the current default branch, which can differ from the licence of an older build.
- Dependencies that are not candidates (Cloth Config, YACL, Fzzy Config, Fabric Language Kotlin, OneConfig, Polydium) are named but not pinned.
- `mods-catalogue.json` has three extra fields: `versionType`, `selection` (`newest`, `alternate` or `dependency`) and Modrinth's raw side values. Filter on `selection`, because Sodium, Sodium Extra and MoreCulling appear twice for 26.2. Mods with no build are left out of the JSON.
- Raw responses are in `docs/overhaul/data/modrinth/`: `*.project.json`, `*.versions.json` (Fabric builds for these two versions) and `*.jarmeta.json`. The long page text and changelogs were removed.
