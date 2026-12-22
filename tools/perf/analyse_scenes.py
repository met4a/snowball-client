"""Turns scene benchmark results (docs/overhaul/01-benchmark.md) into tables.

    python tools/perf/analyse_scenes.py table <results folder>
    python tools/perf/analyse_scenes.py compare <results folder> <before> <after>
    python tools/perf/analyse_scenes.py startup <results folder>
    python tools/perf/analyse_scenes.py presentmon <capture.csv> ...
    python tools/perf/analyse_scenes.py selftest

Definitions, the same everywhere:
- average FPS: frames divided by total time.
- 1% and 0.1% low: the average FPS over the slowest 1% and 0.1% of frames.
- percentiles: frame times, nearest rank.
- stutter: a frame longer than 2.5 times the average of the 60 frames before it.
- CPU busy: time from the start of the frame to the command submit, without waiting for a swapchain image.
- GPU busy: time between a GPU timestamp at the start of the frame's rendering and one at its end.
- a change counts only when the two configurations' runs do not overlap; anything else is noise.
"""
import argparse
import csv
import gzip
import io
import json
import math
import statistics
import sys
from collections import defaultdict, deque
from pathlib import Path

STUTTER_FACTOR = 2.5
STUTTER_WINDOW = 60


def read(path):
    data = Path(path).read_bytes()
    return io.StringIO((gzip.decompress(data) if str(path).endswith(".gz") else data).decode("utf-8-sig"))


def low(sorted_frames, share):
    worst = sorted_frames[-max(1, math.ceil(len(sorted_frames) * share)):]
    return 1000 * len(worst) / sum(worst)


def percentile(sorted_frames, share):
    return sorted_frames[max(0, math.ceil(len(sorted_frames) * share) - 1)]


def stutters(frames):
    recent, total, found = deque(), 0.0, 0
    for frame in frames:
        if len(recent) == STUTTER_WINDOW:
            found += frame > STUTTER_FACTOR * total / STUTTER_WINDOW
            total -= recent.popleft()
        recent.append(frame)
        total += frame
    return found


def metrics(frames, cpu=None, gpu=None, wait=None, alloc=None):
    """Every reported number for one capture; times in milliseconds."""
    ordered = sorted(frames)
    total = sum(frames)
    gpu = [g for g in gpu or [] if g >= 0]
    result = {
        "fps": 1000 * len(frames) / total, "low1": low(ordered, 0.01), "low01": low(ordered, 0.001),
        "p50": percentile(ordered, 0.5), "p95": percentile(ordered, 0.95), "p99": percentile(ordered, 0.99), "p999": percentile(ordered, 0.999),
        "max": ordered[-1], "stutters_per_min": stutters(frames) * 60000 / total,
    }
    if cpu:
        result["cpu_ms"] = sum(cpu) / len(cpu)
    if gpu:
        result["gpu_ms"] = sum(gpu) / len(gpu)
    if wait:
        result["wait_ms"] = sum(wait) / len(wait)
    if alloc:
        result["alloc_kb"] = sum(alloc) / len(alloc) / 1024
    return result


def harness(path):
    rows = list(csv.DictReader(read(path)))
    # The first frame's time includes switching the recorder on.
    rows = rows[1:]
    return metrics(*[[int(row[name]) / 1000 for row in rows] for name in ("frame_us", "cpu_us", "gpu_us", "wait_us")], [int(row["alloc_bytes"]) for row in rows])


def presentmon(path):
    """PresentMon 1.x and 2.x name their columns differently; both are accepted."""
    rows = list(csv.DictReader(read(path)))
    if not rows:
        sys.exit(f"{path}: no frames")

    def column(*names):
        name = next((n for n in names if n in rows[0]), None)
        return [float(row[name]) for row in rows if row[name] not in ("", "NA")] if name else None
    frames = column("MsBetweenPresents", "FrameTime", "msBetweenPresents")
    if not frames:
        sys.exit(f"{path}: no frame time column")
    return metrics([f for f in frames if f > 0], column("MsCPUBusy", "CPUBusy"), column("MsGPUBusy", "GPUBusy", "msGPUActive"))


def load(folder):
    """{(scene, render distance): {config: [metrics per run]}}, leaving out runs that were disturbed."""
    scenes, left_out = defaultdict(lambda: defaultdict(list)), []
    for file in sorted(Path(folder).glob("*/run*/run.json")):
        run = json.loads(file.read_text("utf8"))
        config = file.parent.parent.name
        if run.get("error") or run.get("exit_code"):
            left_out.append(f"{config}/{file.parent.name}: {run.get('error') or 'exit code ' + str(run['exit_code'])}")
            continue
        if run.get("input_during_run"):
            left_out.append(f"{config}/{file.parent.name}: someone used the PC during the run")
            continue
        for scene in run["scenes"]:
            distance = scene["render_distance"]
            name = f"rd{distance}_{scene['scene']}" if distance else scene["scene"]
            if scene["unfocused_frames"] or scene["throttled_frames"]:
                left_out.append(f"{config}/{file.parent.name} {name}: the window was not in front")
                continue
            values = harness(file.parent / f"{name}.csv.gz")
            values["gc_ms_per_s"] = scene["gc_ms"] / scene["seconds"]
            scenes[(scene["scene"], distance)][config].append(values)
    return scenes, left_out


def spread(values, digits=1):
    sd = statistics.stdev(values) if len(values) > 1 else 0
    return f"{statistics.mean(values):.{digits}f} ± {sd:.{digits}f}"


COLUMNS = [("fps", "Avg FPS", 0), ("low1", "1% low", 0), ("low01", "0.1% low", 0), ("p50", "p50 ms", 2), ("p95", "p95 ms", 2), ("p99", "p99 ms", 2),
           ("p999", "p99.9 ms", 2), ("stutters_per_min", "Stutters/min", 1), ("cpu_ms", "CPU ms", 2), ("gpu_ms", "GPU ms", 2), ("alloc_kb", "Alloc KB/frame", 0)]


def table(folder):
    scenes, left_out = load(folder)
    for (scene, distance), configs in scenes.items():
        print(f"\n**{scene}**" + (f", render distance {distance}" if distance else "") + "\n")
        print("| Configuration | Runs | " + " | ".join(title for _, title, _ in COLUMNS) + " |")
        print("|---" * (len(COLUMNS) + 2) + "|")
        for config, runs in configs.items():
            print(f"| {config} | {len(runs)} | " + " | ".join(spread([r[key] for r in runs], digits) if key in runs[0] else "-" for key, _, digits in COLUMNS) + " |")
    report(left_out)


def verdict(before, after):
    return "noise" if min(after) <= max(before) and min(before) <= max(after) else "change"


def compare(folder, before, after):
    scenes, left_out = load(folder)
    print(f"| Scene | RD | Runs | Avg FPS | Change | 1% low | Change | 0.1% low | Change | CPU ms | GPU ms | Alloc KB/frame |")
    print("|---" * 12 + "|")
    for (scene, distance), configs in scenes.items():
        if before not in configs or after not in configs:
            continue
        a, b = configs[before], configs[after]

        def pair(key, digits):
            return f"{statistics.mean(r[key] for r in a):.{digits}f} → {statistics.mean(r[key] for r in b):.{digits}f}"

        def change(key):
            x, y = [r[key] for r in a], [r[key] for r in b]
            return f"{100 * (statistics.mean(y) / statistics.mean(x) - 1):+.1f}%" + (" (noise)" if verdict(x, y) == "noise" else "")
        print(f"| {scene} | {distance or '-'} | {len(a)}/{len(b)} | {pair('fps', 0)} | {change('fps')} | {pair('low1', 0)} | {change('low1')} | "
              f"{pair('low01', 0)} | {change('low01')} | {pair('cpu_ms', 3)} | {pair('gpu_ms', 3)} | {pair('alloc_kb', 0)} |")
    report(left_out)


def side(folder, reference, configs, key="fps"):
    """One row per scene, one column per configuration: the mean, and its change from the reference configuration."""
    scenes, left_out = load(folder)
    title = dict((k, t) for k, t, _ in COLUMNS)[key]
    print(f"{title}, mean of the runs; change from {reference}; (noise) where the runs overlap.\n")
    print("| Scene | RD | " + " | ".join(configs) + " |")
    print("|---" * (len(configs) + 2) + "|")
    for (scene, distance), found in scenes.items():
        base = [r[key] for r in found.get(reference, [])]

        def cell(config):
            runs = [r[key] for r in found.get(config, [])]
            if not runs:
                return "-"
            text = f"{statistics.mean(runs):.0f}"
            if base and config != reference:
                text += f" ({100 * (statistics.mean(runs) / statistics.mean(base) - 1):+.0f}%" + (", noise)" if verdict(base, runs) == "noise" else ")")
            return text
        print(f"| {scene} | {distance or '-'} | " + " | ".join(cell(c) for c in configs) + " |")
    report(left_out)


def startup(folder):
    print("| Configuration | Cold: launch to title, ms | Warm: launch to title, ms | Resource reload, ms |\n|---|---|---|---|")
    for config in sorted(p for p in Path(folder).iterdir() if p.is_dir()):
        runs = [json.loads(f.read_text("utf8")) for f in sorted(config.glob("*/run.json"))]

        def cell(values):
            return f"{statistics.median(values):.0f} ({min(values):.0f}-{max(values):.0f}), n={len(values)}" if values else "-"
        times = {cold: [r["title_ms"] - r["process_start_ms"] for r in runs if r["cold"] is cold] for cold in (True, False)}
        # The first reload of a launch still compiles code, so it is left out.
        reloads = [ms for r in runs for ms in r.get("reload_ms", [])[1:]]
        print(f"| {config.name} | {cell(times[True])} | {cell(times[False])} | {cell(reloads)} |")


def report(left_out):
    if left_out:
        print("\nLeft out:\n" + "\n".join("- " + line for line in left_out))


def selftest():
    """Checks the arithmetic on made-up frames whose answers are known."""
    steady = metrics([10.0] * 1000)
    assert abs(steady["fps"] - 100) < 1e-9 and abs(steady["low1"] - 100) < 1e-9 and steady["stutters_per_min"] == 0
    # 990 frames of 10 ms and ten of 100 ms, spread out: 10.9 s in all.
    frames = ([10.0] * 99 + [100.0]) * 10
    mixed = metrics(frames)
    assert abs(mixed["fps"] - 1000 / 10.9) < 1e-9
    assert abs(mixed["low1"] - 10) < 1e-9 and abs(mixed["low01"] - 10) < 1e-9
    assert mixed["p50"] == 10 and mixed["p99"] == 10 and mixed["p999"] == 100
    assert abs(mixed["stutters_per_min"] - 10 * 60 / 10.9) < 1e-9
    assert verdict([1, 2], [2, 3]) == "noise" and verdict([1, 2], [2.1, 3]) == "change"
    assert metrics([1.0, 1.0], gpu=[-1, 4.0])["gpu_ms"] == 4
    print("ok")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("table").add_argument("folder")
    comparing = commands.add_parser("compare")
    for name in ("folder", "before", "after"):
        comparing.add_argument(name)
    beside = commands.add_parser("side", help="every configuration side by side, against one of them")
    beside.add_argument("folder")
    beside.add_argument("reference")
    beside.add_argument("configs", help="comma separated, in column order")
    beside.add_argument("--metric", default="fps", choices=[k for k, _, _ in COLUMNS])
    commands.add_parser("startup").add_argument("folder")
    commands.add_parser("presentmon").add_argument("files", nargs="+")
    commands.add_parser("selftest")
    args = parser.parse_args()
    if args.command == "table":
        table(args.folder)
    elif args.command == "compare":
        compare(args.folder, args.before, args.after)
    elif args.command == "side":
        side(args.folder, args.reference, args.configs.split(","), args.metric)
    elif args.command == "startup":
        startup(args.folder)
    elif args.command == "selftest":
        selftest()
    else:
        for path in args.files:
            print(path, json.dumps({k: round(v, 3) for k, v in presentmon(path).items()}))


if __name__ == "__main__":
    main()
