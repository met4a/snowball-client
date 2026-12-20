# Third-party notices

Snowball Client is MIT licensed (`LICENSE`). It contains or downloads the third-party work listed here. Each part stays under its own licence.

## Shipped in the client jars

| Work | Copyright | Licence | Full text |
|---|---|---|---|
| Inter (Regular, Medium, SemiBold) | 2016 The Inter Project Authors, https://github.com/rsms/inter | SIL Open Font License 1.1 | `assets/snowballclient/fonts/OFL.txt` in the jar |

The client jars contain no other third-party files and no nested jars. Fabric API and Fabric Loader (Apache-2.0) are separate downloads.

## Shipped in the launcher

| Work | Copyright | Licence | Full text |
|---|---|---|---|
| Monocraft | 2022 Idrees Hassan, https://github.com/IdreesInc/Monocraft | SIL Open Font License 1.1 | `OFL-Monocraft.txt` beside the font |
| Electron, with Chromium, Node.js and ffmpeg | their authors | MIT, BSD, LGPL-2.1 and others | `LICENSE.electron.txt` and `LICENSES.chromium.html` in the install folder |
| electron-updater, builder-util-runtime, lazy-val | Vladimir Krivosheev | MIT | in each package; lazy-val ships without one, so the text is below |
| js-yaml, fs-extra, jsonfile, universalify, tiny-typed-emitter, lodash.escaperegexp, lodash.isequal, debug, ms | their authors | MIT | in each package |
| semver, graceful-fs | GitHub Inc.; Isaac Z. Schlueter and contributors | ISC | in each package |
| argparse | its contributors | Python-2.0 | in the package |
| sax | Isaac Z. Schlueter and contributors | BlueOak-1.0.0 | in the package |

The website also uses Monocraft, with its licence beside the font.

## Downloaded to the player's PC, not shipped by Snowball

When a player turns on a performance profile, the launcher downloads each mod, unmodified, from its own Modrinth page. The exact versions are in `docs/overhaul/mod-manifest.json`.

| Mod | Licence |
|---|---|
| Sodium | PolyForm Shield 1.0.0 |
| Lithium | LGPL-3.0 |
| FerriteCore | MIT |
| ImmediatelyFast | LGPL-3.0 or later |
| Entity Culling | tr7zw Protective License |
| ModernFix-mVUS | LGPL-3.0 or later |
| Iris Shaders | LGPL-3.0 |
| Fabric API, Fabric Loader | Apache-2.0 |

## Ideas, not code

Snowball's own optimisations were written from notes about how other projects work (`docs/overhaul/notes/`), without copying their code. The projects studied were Polydium and Sodium (PolyForm Shield 1.0.0) and OneLauncher, Poly+ and DataStorageV2 (GPL-3.0).

## MIT licence text for lazy-val

Copyright (c) Vladimir Krivosheev

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
