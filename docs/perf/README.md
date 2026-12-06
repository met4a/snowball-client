# Snowball performance measurements

How Snowball's frame rate, frame pacing, memory and launch time are measured, and the raw results.
Nothing here is an estimate: every number in `results.md` comes from a file under `raw/`.

## The FPS benchmark

A development-only mod, `client/src/bench/` (`SnowballBench`). It is its own source set and is never
in the jar players get. It does nothing unless the game is started with `-Dsnowball.bench=<name>`.

**Fixed setup, the same every run:**
- **World:** `snowball-bench`, created once from the seed `snowball` (the website's scene seed),
  as a normal creative world with commands allowed. Later runs open the saved world.
- **Time and weather:** noon with the daylight cycle stopped, and clear weather.
- **Player:** spectator.
- **Path:** a circle of radius 64 blocks around the spawn, 30 blocks above it, looking at its
  centre and 25° down, one turn every 40 s.
- **View settings:** render distance 12, simulation distance 8, FOV 70, V-Sync off, frame limit
  Unlimited, GUI scale 2.
- **No frame caps for an idle or unfocused game:**
  - Vanilla's Inactivity FPS Limit is set to Minimized. Its default, AFK, drops to 30 FPS after a
    minute without input, which every run would hit.
  - Snowball's Background FPS Limit is off.
  - The first attempt, with both on, measured 29.9 FPS: the cap, not the game. It was thrown
    away.
- **The machine runs nothing else.** No other game, and no Electron windows.
- **Window:** 1920×1080 (the run's `--width`/`--height`).
- **Game folder:** `client/run-bench/<Minecraft version>/`, one per version, so a world saved by
  26.2 is never opened by 1.21.11 (it can't be).
- **A run that cannot get into the world in 5 minutes stops and is logged as failed**, so one stuck
  run doesn't hold up the rest.
- **Memory:** `-Xmx4G` (the run's JVM argument).

**Run:** a 60 s warm-up on the path (chunks load, shaders compile, the JIT settles), then a 120 s
capture.
- Every frame's time is recorded: the time between two HUD draws, which Minecraft does once a
  frame.
- The heap in use is recorded once a second.

**Output:**
- `frames-<time>.csv`: one line per frame, `frame_ns,heap_used_bytes`, with the heap 0 between
  samples. `run-bench.mjs` gzips it when the run ends (`frames-<time>.csv.gz`, about a quarter of
  the size), and `summarise.mjs` reads either.
- `run-<time>.json`: the setup, the Minecraft version, the JVM and its arguments, the window and
  every mod loaded.
  - Also `unfocusedFrames`: captured frames drawn while the game's window wasn't in front. A run
    with any isn't the game alone; `summarise.mjs runs` lists them. Runs before December 7, 2026
    don't record it.

**Settings under test** go in `-Dsnowball.bench.setup`, comma separated:

| Key | Values | What it changes |
|---|---|---|
| `boost` | `off`, `max_fps`, `balanced`, `quality` | The FPS BOOST preset (video settings) |
| `culling` | `on`, `off` | Smart Culling |
| `glass` | `full`, `lite`, `off` | Glass quality, for the menus and the HUD |
| `sky` | `on`, `off` | Custom Sky |
| `hud` | `on`, `off` | Every Snowball HUD element (Client HUD) |

**Running it in development:**

```
cd client
./gradlew :26.2:runClientBench -Pbench=<name> -PbenchSetup=glass=full,sky=off [-PcompatMods.26.2=<folder of mod jars>]
```

Results go to `docs/perf/raw/<Minecraft version>/<name>/`. Each configuration is run 3 times. Close
other programs first, and don't touch the computer while it runs.

**Summary tables:** `node tools/perf/summarise.mjs frames docs/perf/raw/<version>`. This gives,
per configuration:
- the average FPS
- the 1% low: the average FPS of the slowest 1% of frames
- p95 and p99 frame time
- heap average and peak

Each is the median of the runs, with the lowest and highest in brackets. A difference smaller than
that spread is reported as "no measurable change".

## Launch time

Measured on real launches from the launcher, in two halves. Both go to the launcher's log
(`<data folder>/logs/launcher-<date>.log`).

- **"Launch timing: launcher"**, from pressing Play to Minecraft's process starting.
  - Each step: `prepare` (with `prepare.java`, `prepare.mods` and `prepare.files`, which run side
    by side), `prepare.mod-check`, `session`, `natives`, `buildLaunchPlan` and `spawn`.
  - Also the total.
- **"Launch timing: game"**, from the process starting to the title screen.
  - `spawnToTitleMs`, as the launcher saw it.
  - `jvmUptimeMs`, the JVM's own uptime when the client reached the title screen.
  - `snowballInitMs`, Snowball Client's own start-up.
  - The client writes one log line at its first title screen, and the launcher reads it.

**Summary:** `node tools/perf/summarise.mjs launches <log files>`.

**Running it:** `launcher/scripts/measure-launch.mjs`.
- It runs the launcher's real code without its window, with its own data folder and an offline
  development profile, and launches an instance several times in a row.
- It closes each game at its title screen, the way Stop does.
- It answers Minecraft's first-launch accessibility screen in advance, like the FPS benchmark does.
  Otherwise the title screen never comes.
- The first launch of a new instance downloads the game or the profile's mods, so it isn't counted
  as a timing.

**Warm, not cold:**
- **Warm**, which is what's measured, is a launch right after another one, with the files in the
  system's cache.
- **Cold** is the first launch after a reboot. It needs the computer restarted between launches, so
  it isn't measured here.
- Each case is 6 warm launches, on 26.2 and 1.21.11, without and with the Maximum FPS profile's
  mods.

## Limits

- **One machine** (`machine.md`). Other hardware, especially other GPUs, can rank things
  differently.
- **Frame time is CPU and GPU together.** There is no separate GPU timer, so a cost hidden behind
  the other side of the pipeline does not show.
- **Development runs** use mapped names and Loom's classpath, not the launcher's jars, so their
  start-up time is not a player's. Launch time is measured with the launcher for that reason. Frame
  times should be close, but are not the same thing.
