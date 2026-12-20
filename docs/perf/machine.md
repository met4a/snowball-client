# The benchmark machine

Every number under `docs/perf/` was measured on this one computer, read from Windows on 2026-12-06.

| Part | |
|---|---|
| CPU | AMD Ryzen 7 5700X, 8 cores, 16 threads |
| GPU | NVIDIA GeForce RTX 4060 (8 GB; Windows reports 4 GB through a field that cannot show more), driver 32.0.16.2101 |
| RAM | 32 GB |
| OS | Windows 11 Home, build 26300 |
| Java | Temurin 25.0.4 for 26.2 and Temurin 21.0.12 for 1.21.11, as the dev runs use them |

Things on this machine that can move the numbers:
- **Parsec's virtual display adapter** is installed beside the RTX 4060. Minecraft runs on the RTX
  4060 (each run's log names its renderer).
- An earlier session saw **OBS's graphics hook** loaded into the game.
- Both stay as they are for every run. Before-and-after comparisons are always made in the same
  conditions, but absolute FPS may be a little lower than on a clean machine.
