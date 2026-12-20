# Runs set aside

Raw results kept for the record but left out of the summary tables in `../../results.md`.
List them with `node tools/perf/summarise.mjs runs docs/perf/raw/excluded/<version>`.

**What happened:** the first runs after each benchmark session started came out far slower,
whatever the setting, and sped up run by run until they matched the rest.

## 26.2, the first six runs of round 1 (December 6, 2026, 11:25 to 11:46 UTC)

| Run | Configuration | Avg FPS |
|---|---|---|
| 1 | default | 551.6 |
| 2 | glass-lite | 586.7 |
| 3 | glass-off | 635.9 |
| 4 | hud-off | 758.9 |
| 5 | culling-off | 876.3 |
| 6 | sky-on | 1198.6 |

The same six settings ran at 1,793 to 1,863 FPS in rounds 2 and 3, half an hour later. They were run
again once the computer was idle.

## 1.21.11, the first five runs of round 1 (December 6, 2026, 20:08 to 20:25 UTC)

| Run | Configuration | Avg FPS |
|---|---|---|
| 1 | default | 549.0 |
| 2 | glass-lite | 535.3 |
| 3 | glass-off | 583.3 |
| 4 | hud-off | 727.6 |
| 5 | culling-off | 1118.1 |

From the sixth run on, every setting ran at 1,409 to 1,609 FPS.

## Why these aren't Snowball or the settings

- **The same settings ran at full speed later on.**
- **The world wasn't being created** during any of these runs: a short smoke run had made it
  beforehand.
- **A session that started on an idle computer didn't climb at all.** The 26.2 re-runs followed
  straight on from the 1.21.11 session.

**Likely cause: window focus.** Both times someone had been using the computer just before.
- Windows doesn't let a new window come to the front within a few minutes of typing in another
  program.
- So each run's game window started behind, and Windows runs a window that isn't in front more
  slowly.
- Once the computer was left alone, new windows came to the front and ran at full speed.

This is likely, not proven: these runs didn't record focus. Runs since record it as
`unfocusedFrames` in `run-*.json`.
