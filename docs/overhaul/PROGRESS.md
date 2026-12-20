# Overhaul progress

Branch: `overhaul/perf-and-menu` (local only, never pushed). Upstream clones: `../upstream/` (Polydium, OneLauncher, polyplus, DataStorageV2, sodium; all cited commits present).

## Done (2026-12-20, session 1)
- Recon start: Snowball is MIT; Fabric only; Minecraft 26.2 (src/ is 26.2, Java 25), 1.21.11 (Stonecutter-generated, Java 21) and 1.8.9 (client/legacy, Legacy Fabric). Fabric Loader 0.19.5; Fabric API 0.160.0+26.2 / 0.141.6+1.21.11; Loom 1.17-SNAPSHOT; Stonecutter 0.9.8.
- The launcher (launcher/, Electron) installs optimisation mods from Modrinth through performance profiles, and loads the client jar with -Dfabric.addMods.
- Baseline build of untouched code: `cd client; ./gradlew build` -> BUILD SUCCESSFUL (26.2 tests ran; 1.21.11 up to date; 40 test classes each).
- Machine: RTX 4060, NVIDIA driver 621.01, Temurin 21.0.12 as JAVA_HOME; Python 3.13 available. The client can probably be run here.
- Started `./gradlew :26.2:genSources` for vanilla 26.2 sources (TitleScreen, PlayerSkinWidget, PiP); check it finished.
- Launched six reading agents; their notes go to docs/overhaul/notes/ (snowball-client.md, snowball-launcher.md, polydium.md, oneclient.md, sodium.md, mods-catalogue.md/.json). Any missing file means that agent did not finish: rerun it.

## Decisions
- Optimise 26.2 first (it is the source version and has Vulkan as an opt-in); keep 1.21.11 compiling through Stonecutter; 1.8.9 out of scope for these findings (note in report). Per the brief, 26.2 means: same plan as 26.4, default backend decided by measurement.
- Clean-room rule: the main thread does not open Polydium source; implementation works from notes/polydium.md.
- Never stage the user's modified screenshots under docs/ui-revamp/screenshots (pre-existing uncommitted changes); add files by path only.

## Next
1. Read the six notes files, write 00-recon.md (Phase 0).
2. Phase 1: benchmark harness modelled on the gametest scene harness (client/src/gametest, SnowballSceneCapture), analysis script, baseline runs.
3. Phases 2-6 as in the brief (Downloads/Snowball overhaul prompt.md).

## Numbers
None measured yet.
