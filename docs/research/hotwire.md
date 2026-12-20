# Hotwire (Modrinth: `irenehotwire`)

Research date: 2026-12-06. Hotwire version at the time: 0.9.7.4-beta (2026-12-05).

## Summary

- Hotwire is a client-only Fabric mod. It turns mods off and on, adds them and updates them while the game runs. It also has an in-game Modrinth store, its own mod profiles and a crash guard.
- Its licence (PolyForm Strict 1.0.0 plus extra terms) bans Minecraft clients from using it in any way. That covers shipping it, adding it to a launcher, using its API, and studying it to build their own. Snowball fits the licence's definition of a client.
- It supports Fabric on 1.21.1–1.21.11 and 26.1–26.3, including 1.21.11 and 26.2. It has no 1.8.9 / Legacy Fabric build.
- It would fight Snowball's launcher over the mods folder: `mod-requests.json`, Mod Profiles and the performance-profile file list all assume nothing changes the folder between launches.
- **Recommendation: leave it out.** Do not build our own hot-swapper either. Make "apply and restart" fast instead.

## How this research was done

- The Modrinth API was reachable. The description and every changelog come from the API's `body` and `changelog` fields. The Modrinth web page shows the same text. I did not load the HTML page.
- On purpose, I did **not** open any Hotwire source file. The licence says people who work on a client may not "study" Hotwire to make their own. Keeping our team out of its code keeps any future work of ours clean. I read the LICENSE, README, DEVELOPERS.md and API.md, the build metadata (`fabric.mod.json`, `gradle.properties`) and the repo's file list. The README's "How it works" section has short code excerpts, and I read that section.
- Some details below depend on Hotwire's code. Those are marked **not verified**.
- The licence reading below is my reading, not legal advice.

## What it is

- Name on Modrinth: "Hotwire". Slug `irenehotwire`, project id `6CCeZxnF`. Author: Moonshee (GitHub `dearIrene`). [1][7]
- Modrinth summary: "Allows hotswapping mods live. Adding/updating mods, turning existing ones off/on. Browsing modrinth ingame." [1]
- Client only (`client_side: required`, `server_side: unsupported`). Loader: Fabric only. Needs Fabric API. [1][2][3]
- Status: beta. All 77 Modrinth versions are `beta`, except the first one, which is `alpha`. [2]
- Opened with **H** or `/hotwire`. [1]
- Features named on the page: switch up to five mods at once (dependencies come along), "Anti-Crash" (turns off a mod that crashes), a built-in Modrinth store (mods, shaders, resource packs, data packs), add a jar live, a "Safe Mod Updater", a developer mode that loads IDE builds into the running game. [1]
- The author says AI "heavily" assisted development and testing. [1][9]
- Popularity: 298,266 downloads, 393 followers, monetized. [1]

## Licence and source

**Source:** public at https://github.com/dearIrene/hotwire-public. The repo was created 2026-10-05. It has about 1,500 commits, the last push was 2026-12-05, and it holds about 1,060 Java files. [7][8][15]

**Licence ids. There is no valid SPDX id.**

| Where | What it says |
|---|---|
| Modrinth API `license.id` | `LicenseRef-Modified-Polyform-Strict-1.0.0` (custom `LicenseRef-`, not a standard id) [1] |
| `fabric.mod.json` (repo, main) | `PolyForm-Strict-1.0.0` [10] |
| GitHub licence detection | `NOASSERTION` [7] |
| SPDX licence list 3.29.0 | Has no `PolyForm-Strict-1.0.0`. Only `PolyForm-Noncommercial-1.0.0` and `PolyForm-Small-Business-1.0.0`. [17][18] |

**Terms** (LICENSE.md, main branch) [11]:

- Base: PolyForm Strict 1.0.0. It allows noncommercial and personal use. It does **not** allow distributing the software or making changes or new works based on it.
- Extra term, modpacks: you may put the official, unmodified jar in a modpack and share it.
- Extra term, mods: a mod may compile against and call `dev.moon.hotwire.api`, as long as it doesn't bundle Hotwire or copy its code.
- Extra term, **clients**: Minecraft clients "may not use Hotwire in any way". They may not ship it, bundle it, add it to their client or launcher, copy it, rewrite it, or study, decompile or reverse engineer it to make their own. A "client" is any project that gives players its own modified client or client launcher with its own features. The licence names Lunar, Badlion, Feather, LabyMod and Dawn as examples. It also covers the people who make, run or work on one. Plain launchers (Prism, MultiMC, Modrinth App, CurseForge) are not clients. A client needs the licensor's written permission.
- The README adds that clients may not use Hotwire's API, even through an independent mod. [9]
- History: the clients clause was added on 2026-10-26 (commit `d49e63b29b`) [12]. The first licence (2026-10-13) only had the modpack permission [13]. The first Modrinth upload was on 2026-10-27 [2]. So every published jar carries the clients clause.

**What this means for Snowball:**

- Snowball has its own client mod and its own launcher with features. That is a "client" by the licence's definition.
- Bundling it: not allowed.
- Offering it as an install from our launcher: not allowed ("add it to their ... launcher").
- Calling its API from Snowball Client: not allowed.
- Building our own by studying it: not allowed. A clean-room version written without reading its code is not covered by its copyright. Anyone who has read Hotwire's code should not write ours.
- Attribution: does not apply, because we can't use it. A permitted modpack use would have to keep "Required Notice: Copyright (c) 2026 Moonshee" and ship the official jar unmodified. [11]
- A player who finds Hotwire through the launcher's general Modrinth search and installs it is making their own choice. In my reading, that is not Snowball adding it. We should not feature it, recommend it, special-case it or auto-install it.

## Versions and loaders

Sources: Modrinth version API [2]; README "Support" [9]; `gradle.properties` [14].

| Minecraft | Loader | Latest Hotwire | Date |
|---|---|---|---|
| 26.3 | Fabric | 0.9.7.4-beta+mc26.1-26.3 | 2026-12-05 |
| **26.2** | Fabric | 0.9.7.4-beta+mc26.1-26.3 | 2026-12-05 |
| 26.1, 26.1.1, 26.1.2 | Fabric | 0.9.7.4-beta+mc26.1-26.3 | 2026-12-05 |
| **1.21.11** | Fabric | 0.9.7.4-beta+mc1.21.1-1.21.11 | 2026-12-05 |
| 1.21.10, 1.21.8, 1.21.5, 1.21.4, 1.21.1 | Fabric | 0.9.7.4-beta+mc1.21.1-1.21.11 | 2026-12-05 |
| 1.21.9, 1.21.7, 1.21.6, 1.21.3, 1.21.2 | Fabric | 0.8.0-beta.485 (dropped after) | 2026-11-08 |
| **1.8.9** | Legacy Fabric | **none** | — |
| any | Quilt, Forge, NeoForge, Legacy Fabric | none | — |

- 1.8.9: no Modrinth version has 1.8.9 or `legacy-fabric`. The description's table lists 1.8.9 as "ARCHIVED". [1][2]
- Requirements: Fabric API (required, every version but the first alpha) [2]. `fabricloader >=0.19.3`, built against Loader 0.19.5 [10][14]. Java 21 for 1.21.11, Java 25 for 26.2 [14]. The loader range comes from the repo's main branch. I did not check it against the released jar, because I didn't download the jar.
- Maintenance:
  - First upload 2026-10-27. Last upload 2026-12-05. That's 77 versions in 39 days, often several a day. [2]
  - The repo was pushed on 2026-12-05. [7]
  - No public issue tracker. GitHub issues are disabled (`has_issues: false`), and Modrinth `issues_url` is null. Bugs go through Discord. There is 1 open pull request. [1][7][16]
  - So I could not count open issues.

## What it does at runtime

From the README "How it works" [9], the Modrinth description [1] and changelogs [2]:

- **Gets JVM Instrumentation.** At startup it loads its own jar as a Java agent through JDK internals. It does not need a `-javaagent` flag. [9]
- **Records everything from launch.** It keeps the original bytes of every class, which mixins went where, and every registration a mod makes: listeners, key binds, packet handlers, HUD layers. [9]
- **Turning a mod off** does not unload it. It re-runs Mixin on the original class bytes with every mod except that one, then redefines the classes. The JVM can only swap method bodies, so new methods go into hidden "sidecar" classes and new fields into per-object holders, with call sites rewritten. It clears the mod's registrations. It puts a "tripwire" call at the top of every method of the mod, so the mod's code returns nothing while it is off. [9][2: 0.7.0]
- **Turning a mod on or adding one** runs the same rebuild with the mod included, and puts the jar on Fabric's classpath through `FabricLauncherBase` (Fabric Loader internals). [9]
- **Limits:**
  - These mods are never switched: Fabric API, Hotwire, Sodium, Lithium, Phosphor, FerriteCore, Ixeris, C2ME, ModernFix, VulkanMod. [9]
  - Debugify and Gnetum also stay on. [2: 0.9.2]
  - Mods that add blocks, items or entities only go off at the next start. [2: 0.4.9]
  - Some switches save the world and reopen it. [1][2]
- **Watches the mods folder.** If you drop a jar in while the game runs, it asks whether to add it. [2: 0.9.2] In developer mode it also watches your build folders and `hotwire/dev`. [5][2: 0.7.0]
- **Network:**
  - Modrinth API and CDN, for the store, update checks, dependency resolution and its own self-update. Update checks can be set to manual. [1][2: 0.7.0, 0.9.5.3]
  - Pictures from other sites in store pages load only when clicked. [2: 0.9.5]
  - A "Players page" shares your mod list with others in a world hosted by someone with Hotwire, and offers to match the host's mods. You can turn off "Share my mods". [2: 0.9.5]
  - It can switch to a saved profile when you join a server. [2: 0.9.4, 0.9.7]
- **Reads other launchers.** It copies jars from your Modrinth App, Prism, CurseForge or ATLauncher instances instead of downloading them. [1][2: 0.1.0-alpha.171] It adjusts for the Prism and Modrinth App updaters. [2: 0.9.6, 0.9.7]

## How it touches the mods folder (and other folders)

| Action | Evidence | Verified? |
|---|---|---|
| Writes new jars into `mods` (store "for next start", updates, Update all) | [2: 0.1.0-beta.219, 0.4.7, 0.9.2]; API `queueForNextStart` → "into the mods folder for the next start" [6] | Yes, from docs |
| Removes or moves the old jar after an update. Old versions are kept *outside* the instance, up to 256 MB, and kept a month after the instance is deleted | [2: 0.9.3, 0.9.5, 0.9.7] | Yes, from docs. Exact path not verified |
| Deletes mods you turned off, to the Recycle Bin / Trash | [2: 0.9.5.2, 0.9.5.3] | Yes, from docs |
| Finishes "keep off after restart" and deletes right after the game closes, when a file was locked | [2: 0.9.7] | Yes, from docs. Mechanism not verified |
| Renames jars to `.disabled` | It reads `.disabled` jars and can turn on "a mod your launcher had disabled" [2: 0.9.5, 0.9.6] | **Not verified** whether it writes `.disabled` itself |
| Where "stay off after restart" is stored | Asked once at first run [2: 0.9.6] | **Not verified** |
| A jar picked from outside `mods` runs from a copy in Hotwire's own folder | [2: 0.9.7.4] | Yes, from docs |
| `<game>/hotwire/`: `logs`, `downloads`, `reports`, `dev`, `exported`, plus a "Send this to Hotwire" report folder | [2: 0.4.7, 0.7.0, 0.9.7][5][6] | Yes, from docs |
| `updates.json` (pending updates) | [2: 0.9.7] | Location not verified |
| "Switch cache": one per Minecraft version, shared by every instance on the PC "whatever launcher you use". One pack's cache went from 19 MB to 8 MB in 0.9.3. Separately, disk use while playing was 135 MB before 0.9.2 | [2: 0.1.0-alpha.171, 0.9.2, 0.9.3] | Location not verified |
| Store cache, compressed on disk with a size limit | [2: 0.4.7] | Location not verified |
| A temp file ("Hotwire mixin copy"), cleaned after a day | [2: 0.6.0] | Yes, from docs |
| World backups in the game's `backups` folder before a world reopen | [2: 0.6.1] | Yes, from docs |
| Self-update: downloads its own new jar | [2: 0.4.7, 0.9.3, 0.9.5.1, 0.9.5.3] | Yes, from docs |

The README says the only writes to `mods` are user-triggered updates, applied when the game closes [9]. The changelogs contradict that: store installs, deletes and live updates also write there. Trust the changelogs.

## Risks

- **Fabric Loader 0.19.x:** probably fine on paper. Hotwire asks for `>=0.19.3` [10]. Snowball Client asks for `>=0.19.5` (`client/src/main/resources/fabric.mod.json:18`), built on 0.19.5 (`client/stonecutter.properties.toml:3`). Hotwire uses Loader internals (`FabricLauncherBase`) [9], so a Loader update can break it. I did not test them together.
- **Sodium / Iris:**
  - Sodium is always on, and its updates wait until the game closes. [9][2: 0.7.1]
  - Iris switches. On 1.21.x, turning it back on needs a world reopen. [9 tested-mods table]
  - Sodium-related crash fixes keep appearing: ColorLight, Sodium's video settings going blank, Polydium shaders. [2: 0.9.5.2, 0.9.5.4, 0.9.6.2]
  - Every Snowball performance profile is built on Sodium + Lithium/FerriteCore/ModernFix (`launcher/src/core/performance/PerformanceProfiles.ts:36-41`). Hotwire refuses to switch all four of those live. So it adds nothing for the mods Snowball players toggle most.
- **Mixin-heavy mods:**
  - A switch re-runs Mixin for every class the switched mod touched, so other mods' patches to those classes are rebuilt too. [9]
  - Snowball Client has 38 Java files in mixin packages under `client/src/main/java`, wired through `snowballclient.mixins.json`. It does not appear in Hotwire's tested-mods table, which has 0 mentions of Snowball. [9]
  - Most changelog lines are per-mod fixes (OneConfig, Essential, PolyPlus, Xaero's, ImmediatelyFast...). Each untested mod is a new case. [2]
- **Servers and cheating:**
  - It lets a player add any mod, including a cheat mod, in the middle of a server session. A server only sees packets, so it can't tell.
  - Live switches have caused kicks and disconnects (ViaFabricPlus, SkyBlock API, chat during a switch). Those are fixed, but they show the risk. [2: 0.4.7, 0.7.0, 0.9.6.2]
  - Whether any server network allows or bans Hotwire: **not verified**.
- **Security:**
  - It self-attaches as a Java agent with full class redefinition. [9]
  - Avast and Avira flagged it as a "Java exploit" (fixed in 0.4.7). Avast flagged its cache file (fixed in 0.9.6). [2]
  - It loads code at runtime from the mods folder, a file picker or drag-and-drop, the Modrinth store, other launchers' instance folders, and dev folders. Jars it adds skip Snowball's launcher-side mod scan (`launcher/src/core/Launcher.ts:449`).
  - An early version let a *server* make the client run Hotwire commands and load a mod the server chose. It was fixed by removing all chat commands except `/hotwire`. [2: 0.1.0-alpha.171]
  - Fake Hotwire jars have been circulating. [2: 0.9.5.5, 0.9.5.6]
- **Churn:** 77 beta releases in 39 days, and it updates itself. Pinning a version would not hold.

## Conflicts with Snowball's launcher

Today's design, in one line: the game never changes mods. The launcher changes the mods folder before each launch. Hotwire breaks that assumption.

1. **`mod-requests.json` overrides Hotwire on the next launch.**
   - What we do: `ModManager.applyClientRequests` (`launcher/src/core/mods/ModManager.ts:328-345`) runs before every Fabric launch (`launcher/src/core/Launcher.ts:394`). For *every* jar with an id, the jar is on unless its id is in `disabledMods`.
   - If Hotwire keeps a mod off by renaming it to `.disabled` (not verified), our next launch turns it back on.
   - If Hotwire keeps that state in its own file (not verified), our list says "on" and Hotwire says "off". There are two sources of truth.
   - Hotwire can turn on a jar that our list disabled. Our next launch disables it again.
   - Our UI says changes wait for a restart. See `ExternalModModule.java:7-11` and "Changes apply on the next launch" (`ModProfilesView.java:88`). With Hotwire the change already happened, so the UI is wrong.
2. **Mod Profiles vs Hotwire profiles.**
   - Ours: named sets in `mod-requests.json` → `modProfiles` (`client/src/main/java/dev/snowballclient/client/perf/ModRequests.java:57-64, 128-140`), applied by the launcher at launch.
   - Hotwire's: its own profiles, including per-server auto-switch on join and per-profile resource packs and shader. They are applied live. [2: 0.9.4, 0.9.5, 0.9.7]
   - Both claim the same jars, and neither knows about the other.
3. **Performance profiles track file names.**
   - `installProfile` removes only the file names in `managedMods` (`PerformanceProfiles.ts:103-126`). Only launcher-side updates keep that list in sync (`Launcher.ts:327-339`).
   - Hotwire's Update all would replace a managed Sodium jar under a new name and move the old one out of the instance. `managedMods` would then point at a missing file. The next profile change would leave Hotwire's Sodium in place and download another one.
   - Two Sodium jars give a `duplicate` error (`ModManager.ts:305-307`), and that blocks launch (`Launcher.ts:380-381`).
4. **The launcher can already write `mods` while the game runs.**
   - These have no running-game guard: `mods:set-enabled` (`launcher/src/main/ipc.ts:317`), `mods:remove` (`:327`), `mods:add` (`:332`) and `perf:apply` (`:384`).
   - These do have one: `browse:install` (`:365`) and `mods:update` (`:378`).
   - With Hotwire watching the folder, a launcher add becomes an in-game "add this mod?" prompt. A launcher rename or delete of a loaded jar would happen under Hotwire's feet, with unknown results. This gap exists without Hotwire too.
5. **Snowball Client is loaded through `-Dfabric.addMods`** (`Launcher.ts:615`; `launcher/src/core/snowball/SnowballCore.ts:121-126`). It is still a normal entry in Fabric's mod list.
   - Whether Hotwire would offer to turn it off, update it or delete it is **not verified**. Its jar lives in the launcher's store, not in `mods`.
   - `SnowballCore.ensure` re-checks the SHA-1 and repairs the jar at the next launch, so the file would recover. A live "off" of Snowball Client is untested.
6. **Fabric API:** no conflict. Both keep it on. We protect it by id (`launcher/src/core/snowball/protection.ts:67-77`), so Hotwire renaming it on update is harmless.
7. **Files outside the instance.** Hotwire's switch cache and set-aside jars live outside the instance [2], so our instance delete and clone don't clean them up.

**What coordination would take.** This is only relevant with the licensor's written permission. Without it, we can't use Hotwire's API, so we can only fix our own side.

- One owner of `mods` while the game runs. The launcher must never write there while the instance is running. Add guards to the four handlers in point 4.
- One source of truth for on/off. Either the launcher reads Hotwire's state (needs its API or its files, which the licence forbids), or `applyClientRequests` touches only jars it disabled itself instead of re-enabling everything not listed.
- Track `managedMods` by mod id, not file name, so any updater's rename doesn't orphan it.
- A lock file (for example, `.snowball/game.lock` while running) only binds tools that read it. Hotwire doesn't, so it would only stop us.
- Hotwire "owning a different folder" is not possible. It works on the instance's `mods` folder by design.

## Recommendation: leave it out

Reasons:

1. **The licence forbids it.** Snowball is a "client" under its terms. No bundling, no install button, no API use, and no studying it to make our own, unless the licensor gives written permission.
2. **Little gain for our players.** The mods Snowball players toggle most (Sodium, Lithium, FerriteCore, ModernFix) are exactly the ones Hotwire won't switch live.
3. **It fights our launcher.** It disagrees with `mod-requests.json`, Mod Profiles and `managedMods`, which can end in a launch blocked by duplicate jars.
4. **Risk.** It is a beta that updates itself and attaches a JVM agent. It has been flagged by antivirus, and it once had a server-triggered code-load bug. It also has no 1.8.9 build.

**Don't build our own hot-swapper either.**

- Fabric cannot unload a mod. Mixins are merged into game classes at load time, and all mods share one class loader, so nothing is ever unloaded.
- A plain JVM can only swap method bodies, unless you run JetBrains Runtime with enhanced redefinition.
- Doing it anyway takes a Java agent, re-running Mixin, workarounds for class layout changes, and per-mod fixes. Hotwire is about 1,060 Java files and 1,500 commits in two months. It is still beta, and it still defers blocks, items, entities and the big optimisation mods to a restart.
- Our launcher controls the JVM arguments, so getting an agent would be easy for us. Everything after that is the hard part.
- None of this is worth it to save a 10–30 second restart.

**What covers the need instead (not built today):**

- "Apply and restart" in Mod Profiles and the FPS mod toggles. The game saves `mod-requests.json` and quits. The launcher applies it and relaunches straight away. On 1.21.11 and 26.2 it can return the player to the same world or server with vanilla Quick Play launch arguments (added in 1.20). I have not checked these against our launch code.
- Add running-game guards to `mods:set-enabled`, `mods:remove`, `mods:add` and `perf:apply`.
- Optional: if an instance has a jar with mod id `hotwire`, show a warning that Hotwire and Snowball's mod toggles both manage the mods folder. Reading a mod id is not using Hotwire.

## Sources

1. https://api.modrinth.com/v2/project/irenehotwire (project metadata, description `body`, licence). Web page: https://modrinth.com/mod/irenehotwire (not loaded directly).
2. https://api.modrinth.com/v2/project/irenehotwire/version (all 77 versions, dates, game versions, loaders, dependencies, changelogs). Version pages cited by number above:
   - 0.9.7.4 https://modrinth.com/mod/irenehotwire/version/IGtCAMme
   - 0.9.7 https://modrinth.com/mod/irenehotwire/version/dzKi0Piv
   - 0.9.6.2 https://modrinth.com/mod/irenehotwire/version/kAQAIHfa
   - 0.9.6 https://modrinth.com/mod/irenehotwire/version/UTb00Hdo
   - 0.9.5.6 https://modrinth.com/mod/irenehotwire/version/w6g17TYr
   - 0.9.5.5 https://modrinth.com/mod/irenehotwire/version/lWIS83Mx
   - 0.9.5.4 https://modrinth.com/mod/irenehotwire/version/PkE0d96f
   - 0.9.5.3 https://modrinth.com/mod/irenehotwire/version/q4I9evwh
   - 0.9.5.2 https://modrinth.com/mod/irenehotwire/version/RFabQfET
   - 0.9.5.1 https://modrinth.com/mod/irenehotwire/version/k2o1pvPo
   - 0.9.5 https://modrinth.com/mod/irenehotwire/version/agniMrxR
   - 0.9.4 https://modrinth.com/mod/irenehotwire/version/pGjAmBMw
   - 0.9.3 https://modrinth.com/mod/irenehotwire/version/WAvNAucW
   - 0.9.2 https://modrinth.com/mod/irenehotwire/version/nFFKSCiT
   - 0.8.0 https://modrinth.com/mod/irenehotwire/version/58viqVV1
   - 0.7.1 https://modrinth.com/mod/irenehotwire/version/2lxs1SCA
   - 0.7.0 https://modrinth.com/mod/irenehotwire/version/VoVOU3np
   - 0.6.1 https://modrinth.com/mod/irenehotwire/version/tWYwlZDe
   - 0.6.0 https://modrinth.com/mod/irenehotwire/version/Ztsc6cON
   - 0.4.9 https://modrinth.com/mod/irenehotwire/version/zdlAnnZw
   - 0.4.7 https://modrinth.com/mod/irenehotwire/version/4VNEEZL8
   - 0.1.0-beta.219 https://modrinth.com/mod/irenehotwire/version/yCqRFUnS
   - 0.1.0-alpha.171 https://modrinth.com/mod/irenehotwire/version/L9LHR2yH
3. https://api.modrinth.com/v2/project/P7dR8mSH (confirms the required dependency is Fabric API)
4. https://github.com/dearIrene/hotwire-public (source repo linked from Modrinth)
5. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/DEVELOPERS.md
6. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/API.md
7. https://api.github.com/repos/dearIrene/hotwire-public (created, pushed, issues disabled, licence detection)
8. https://api.github.com/repos/dearIrene/hotwire-public/git/trees/HEAD?recursive=1 (file list only)
9. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/README.md
10. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/fabric/src/main/resources/fabric.mod.json
11. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/LICENSE.md
12. https://api.github.com/repos/dearIrene/hotwire-public/commits?path=LICENSE.md
13. https://raw.githubusercontent.com/dearIrene/hotwire-public/7c57c0ff6c/LICENSE.md (first licence)
14. https://raw.githubusercontent.com/dearIrene/hotwire-public/main/gradle.properties, https://raw.githubusercontent.com/dearIrene/hotwire-public/main/fabric/versions/1.21.11/gradle.properties, https://raw.githubusercontent.com/dearIrene/hotwire-public/main/fabric/versions/26.2/gradle.properties
15. https://api.github.com/repos/dearIrene/hotwire-public/commits (commit count from the pagination header)
16. https://api.github.com/repos/dearIrene/hotwire-public/pulls?state=all and https://api.github.com/repos/dearIrene/hotwire-public/releases
17. https://spdx.org/licenses/licenses.json (SPDX list 3.29.0, 2026-09-16)
18. https://raw.githubusercontent.com/spdx/license-list-data/main/json/licenses.json
19. https://polyformproject.org/licenses/strict/1.0.0 (linked from LICENSE.md; not fetched, since the full text is in LICENSE.md)

Snowball code read: `launcher/src/core/mods/ModManager.ts`, `launcher/src/core/performance/PerformanceProfiles.ts`, `launcher/src/core/snowball/SnowballCore.ts`, `launcher/src/core/snowball/protection.ts`, `launcher/src/core/Launcher.ts`, `launcher/src/main/ipc.ts`, `client/src/main/java/dev/snowballclient/client/perf/ModRequests.java`, `client/src/main/java/dev/snowballclient/client/gui/ModProfilesView.java`, `client/src/main/java/dev/snowballclient/client/module/fps/ExternalModModule.java`, `client/src/main/resources/fabric.mod.json`, `client/stonecutter.properties.toml`.
