#!/usr/bin/env node
// Builds the benchmark tables in docs/perf from raw results. No dependencies.
//
//   node tools/perf/summarise.mjs frames <dir>      every frames-*.csv(.gz) under <dir> (the bench mod's output)
//   node tools/perf/summarise.mjs runs <dir>        each run's average FPS in the order they ran, to spot
//                                                    a machine that was busy or still settling
//   node tools/perf/summarise.mjs launches <log>...  "Launch timing" lines from the launcher's JSON logs
//
// Frame CSVs have one frame per line: "frame_ns,heap_used_bytes" (heap is sampled, 0 between samples).
// The summary per run: average FPS, 1% low (the average FPS of the slowest 1% of frames), p95 and p99
// frame time, and heap average and peak. Runs of the same configuration are combined as their median,
// with the lowest and highest beside it, so a difference smaller than that spread is not read as real.
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { basename, dirname, join, relative, sep } from 'node:path';
import { gunzipSync } from 'node:zlib';

/** A frame file's text; the kept ones are gzipped (frames-*.csv.gz). */
function readFrames(file) {
  const bytes = readFileSync(file);
  return (file.endsWith('.gz') ? gunzipSync(bytes) : bytes).toString('utf8');
}

export function percentile(sorted, p) {
  if (!sorted.length) return NaN;
  const i = Math.min(sorted.length - 1, Math.max(0, Math.ceil((p / 100) * sorted.length) - 1));
  return sorted[i];
}

/** One run's numbers from its frame times (ns) and heap samples (bytes). */
export function summariseRun(framesNs, heapBytes) {
  const ms = framesNs.map((n) => n / 1e6).filter((v) => v > 0);
  const sorted = [...ms].sort((a, b) => a - b);
  const total = ms.reduce((a, b) => a + b, 0);
  const slowest = sorted.slice(Math.floor(sorted.length * 0.99));
  const slowAvg = slowest.reduce((a, b) => a + b, 0) / Math.max(1, slowest.length);
  const heap = heapBytes.filter((b) => b > 0);
  return {
    frames: ms.length,
    avgFps: ms.length ? (1000 * ms.length) / total : NaN,
    low1Fps: slowest.length ? 1000 / slowAvg : NaN,
    p95Ms: percentile(sorted, 95),
    p99Ms: percentile(sorted, 99),
    heapAvgMb: heap.length ? heap.reduce((a, b) => a + b, 0) / heap.length / 1048576 : NaN,
    heapPeakMb: heap.length ? Math.max(...heap) / 1048576 : NaN,
  };
}

export function readFramesCsv(text) {
  const frames = [];
  const heap = [];
  for (const line of text.split(/\r?\n/)) {
    const m = /^(\d+),(\d+)$/.exec(line.trim());
    if (!m) continue;
    frames.push(Number(m[1]));
    heap.push(Number(m[2]));
  }
  return { frames, heap };
}

export function median(values) {
  const v = values.filter((x) => Number.isFinite(x)).sort((a, b) => a - b);
  if (!v.length) return NaN;
  const mid = Math.floor(v.length / 2);
  return v.length % 2 ? v[mid] : (v[mid - 1] + v[mid]) / 2;
}

const fmt = (v, digits = 1) => (Number.isFinite(v) ? v.toFixed(digits) : 'n/a');

function walk(dir) {
  const out = [];
  for (const name of readdirSync(dir)) {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) out.push(...walk(path));
    else if (/^frames-.*\.csv(\.gz)?$/.test(name)) out.push(path);
  }
  return out;
}

function frames(root) {
  // A configuration is the folder a run's CSV is in; its runs are the CSVs beside each other.
  const byConfig = new Map();
  for (const file of walk(root)) {
    const config = (relative(root, dirname(file)) || basename(root)).split(sep).join('/');
    const { frames: f, heap } = readFramesCsv(readFrames(file));
    (byConfig.get(config) ?? byConfig.set(config, []).get(config)).push(summariseRun(f, heap));
  }
  const keys = ['avgFps', 'low1Fps', 'p95Ms', 'p99Ms', 'heapAvgMb', 'heapPeakMb'];
  console.log('| Configuration | Runs | Avg FPS | 1% low FPS | p95 frame ms | p99 frame ms | Heap avg MB | Heap peak MB |');
  console.log('|---|---|---|---|---|---|---|---|');
  for (const [config, runs] of [...byConfig].sort()) {
    const cells = keys.map((k) => {
      const values = runs.map((r) => r[k]);
      const range = runs.length > 1 ? ` (${fmt(Math.min(...values))}-${fmt(Math.max(...values))})` : '';
      return fmt(median(values), k.endsWith('Ms') ? 2 : 1) + range;
    });
    console.log(`| ${config} | ${runs.length} | ${cells.join(' | ')} |`);
  }
}

function runs(root) {
  // A run's file name holds when it finished (frames-yyyyMMdd-HHmmss.csv, UTC).
  const rows = walk(root).map((file) => {
    const { frames: f, heap } = readFramesCsv(readFrames(file));
    // Frames drawn with the window not in front; runs from before the bench counted them have none.
    let unfocused;
    try {
      unfocused = JSON.parse(readFileSync(join(dirname(file), basename(file).replace(/^frames-/, 'run-').replace(/\.csv(\.gz)?$/, '.json')), 'utf8')).unfocusedFrames;
    } catch {
      unfocused = undefined;
    }
    return { when: basename(file).slice(7, 22), config: relative(root, dirname(file)).split(sep).join('/'), unfocused, ...summariseRun(f, heap) };
  });
  rows.sort((a, b) => a.when.localeCompare(b.when));
  console.log('| Finished (UTC) | Configuration | Avg FPS | 1% low FPS | Frames with the window not in front |');
  console.log('|---|---|---|---|---|');
  for (const r of rows) console.log(`| ${r.when} | ${r.config} | ${fmt(r.avgFps)} | ${fmt(r.low1Fps)} | ${r.unfocused ?? 'not recorded'} |`);
}

function launches(files) {
  const launcherRows = [];
  const gameRows = [];
  for (const file of files) {
    for (const line of readFileSync(file, 'utf8').split(/\r?\n/)) {
      if (!line.includes('Launch timing')) continue;
      let entry;
      try {
        entry = JSON.parse(line);
      } catch {
        continue;
      }
      const data = entry.data ?? entry;
      if (/launcher/.test(entry.msg ?? entry.message ?? '')) launcherRows.push(data);
      else gameRows.push(data);
    }
  }
  console.log('Launcher part (Play to process start), ms:');
  console.log('| # | Minecraft | Total | Steps |');
  console.log('|---|---|---|---|');
  launcherRows.forEach((r, i) => console.log(`| ${i + 1} | ${r.minecraftVersion ?? ''} | ${r.totalMs} | ${(r.steps ?? []).map((s) => `${s.step} ${s.ms}`).join(', ')} |`));
  console.log('\nGame part (process start to title screen), ms:');
  console.log('| # | Spawn to title | JVM uptime at title | Snowball Client start-up | Launcher part |');
  console.log('|---|---|---|---|---|');
  gameRows.forEach((r, i) => console.log(`| ${i + 1} | ${r.spawnToTitleMs} | ${r.jvmUptimeMs} | ${r.snowballInitMs} | ${r.launcherMs} |`));
}

if (import.meta.url === `file://${process.argv[1].replace(/\\/g, '/')}` || process.argv[1]?.endsWith('summarise.mjs')) {
  const [mode, ...args] = process.argv.slice(2);
  if (mode === 'frames' && args[0]) frames(args[0]);
  else if (mode === 'runs' && args[0]) runs(args[0]);
  else if (mode === 'launches' && args.length) launches(args);
  else {
    console.error('Usage: node tools/perf/summarise.mjs frames <dir> | runs <dir> | launches <launcher log>...');
    process.exit(2);
  }
}
