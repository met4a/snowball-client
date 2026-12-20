# Licence matrix

Checked on 2026-12-20 against each project's Modrinth page and its repository's licence file (`data/modrinth/_repo-licences.json`). This is a summary for planning, not legal advice.

**Snowball is MIT** (client and launcher). So:

- **Copying code in:** MIT, ISC, BSD, Apache-2.0 only, with the notice kept. No LGPL, MPL, GPL or PolyForm code goes into the client jar.
- **Downloading to the player's PC from Modrinth** (what the launcher does today): the player gets the author's own file under the author's licence.
- **Bundling a jar in our release:** would need each licence's terms met by us. Snowball bundles no mod today and this overhaul adds none.

No code from any project below was copied into Snowball.

## Mods

| Mod | Licence | May we bundle it? | May we download it for the player? | Condition or problem |
|---|---|---|---|---|
| Sodium | PolyForm Shield 1.0.0 | **No** without CaffeineMC's written permission | Yes, unmodified, as today | Not for a product that competes with Sodium. Don't patch its internals |
| Polydium | PolyForm Shield 1.0.0 | **No** | **No** | Polyfrost ships it in OneClient, which Snowball competes with. Study only |
| Entity Culling | tr7zw Protective License | **No** | Today's profiles do; **open question** | No use for commercial advantage, and Snowball sells Snowball+. Ask the author |
| MoreCulling | GPL-3.0 | **No** | Not without asking | Its page asks clients for permission first |
| Lithium | LGPL-3.0 | With notices and source offer | Yes | |
| FerriteCore | MIT | Yes, with notice | Yes | |
| ImmediatelyFast | LGPL-3.0 or later | With notices and source offer | Yes | |
| ModernFix-mVUS | LGPL-3.0 or later | With notices and source offer | Yes | |
| Iris | LGPL-3.0; bundles an AGPL-3.0 part | Ask first | Yes | Its author wants to be asked before anyone hosts compiled copies |
| BadOptimizations | ISC | Yes, with notice | Yes | |
| Krypton, ScalableLux, Debugify, Sodium Extra | LGPL-3.0 | With notices and source offer | Yes | |
| C2ME | LGPL-3.0; its OpenCL module is all rights reserved | No | Yes | Only beta builds for 26.2 |
| Very Many Players | MIT | Yes, with notice | Yes | Alpha builds only |
| Particle Core | MIT | Yes, with notice | Yes | Needs Fzzy Config, under its own TDL-M licence |
| Optimized Block Entities, Better Block Entities | LGPL-3.0 or later | With notices and source offer | Yes | Alternatives: never both |
| Gnetum, Ixeris, Async Logger, Cull Fewer Leaves, Sciophobia | LGPL-3.0 | With notices and source offer | Yes | |
| Fast Server Pings, Windows Priority Boost, Language Reload, Quick Pack | MIT | Yes, with notice | Yes | |
| zFastNoise, zFastSurface, zMaterial Rule Compiler | MPL-2.0 | File-level source terms | Yes | |
| Moonrise, Tekst, spark, Chunky | GPL-3.0 | **No** | Yes | Tekst also needs Polydium, so it is out |
| GLA | All rights reserved | **No** | From Modrinth only | macOS only |
| Dynamic FPS | MIT | Yes, with notice | Yes | 1.21.11 jar marks its battery images all rights reserved |
| Mod Menu | MIT | Yes, with notice | Yes | |
| Fabric API, Fabric Loader | Apache-2.0 | Yes, with notice | Yes | |

## Code we studied

| Project | Licence | Use |
|---|---|---|
| Polydium | PolyForm Shield 1.0.0 | Notes in our own words. The person or agent writing Snowball's code works from the notes and vanilla's source, never from Polydium's |
| Sodium | PolyForm Shield 1.0.0 | Same |
| OneLauncher, Poly+, DataStorageV2 | GPL-3.0, Polyfrost branding reserved | Same. GPL code can't enter an MIT client |
| Minecraft | Mojang EULA | Read through Fabric Loom's decompiled sources, as every mod does. Nothing copied or committed |

## What Snowball already ships

| Part | Licence | Where its notice is |
|---|---|---|
| Inter (Regular, Medium, SemiBold), in the client jars | SIL OFL 1.1 | `assets/snowballclient/fonts/OFL.txt` |
| Monocraft, in the launcher and website | SIL OFL 1.1 | `OFL-Monocraft.txt` beside the font |
| electron-updater and its dependencies, in the launcher | MIT, ISC, Python-2.0 (`argparse`), BlueOak-1.0.0 (`sax`) | In each package's folder, except `lazy-val` |
| Electron, Chromium, ffmpeg | MIT, BSD and others | `LICENSE.electron.txt`, `LICENSES.chromium.html` |

Collected in [`THIRD_PARTY_NOTICES.md`](../../THIRD_PARTY_NOTICES.md), which did not exist before.

## To report, not changed

1. **Entity Culling in two launcher profiles.** The licence bars use for commercial advantage; Snowball sells Snowball+. Ask tr7zw, or take the mod out of the profiles. Snowball's own Smart Culling does a similar job without it.
2. **The 1.8.9 client jar carries no copy of Snowball's `LICENSE`.** The other two do.
3. **`lazy-val` (MIT)** ships in the launcher without its licence text. `THIRD_PARTY_NOTICES.md` now names it.
4. **The images in `client/tools/source-logos/`** have no written statement of where they came from.
