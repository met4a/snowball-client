#!/usr/bin/env node
// Runs the FPS benchmark (docs/perf/README.md) for a list of configurations, each a few times, one
// after another. Each run is a separate game launch through Gradle; results land in
// docs/perf/raw/<Minecraft version>/<configuration>/ and a log of every run in docs/perf/raw/runs.log.
//
//   node tools/perf/run-bench.mjs <minecraft version> [repeats=3] [configuration ...]
//
// With no configurations, runs the standard set below. Close other programs first, and leave the
// computer alone while it runs (about 3.5 minutes a run).
import { appendFileSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { spawnSync } from 'node:child_process';
import { dirname, join } from 'node:path';
import { gzipSync } from 'node:zlib';
import { fileURLToPath } from 'node:url';

const repo = join(dirname(fileURLToPath(import.meta.url)), '..', '..');

/** Snowball's defaults, then one change at a time. The setups are applied on top of the defaults. */
export const CONFIGURATIONS = {
  default: '',
  'glass-lite': 'glass=lite',
  'glass-off': 'glass=off',
  'hud-off': 'hud=off',
  'culling-off': 'culling=off',
  'sky-on': 'sky=on',
  'boost-balanced': 'boost=balanced',
  'boost-max-fps': 'boost=max_fps',
};

const [version, repeatsArg, ...wanted] = process.argv.slice(2);
if (!version) {
  console.error('Usage: node tools/perf/run-bench.mjs <minecraft version> [repeats=3] [configuration ...]');
  process.exit(2);
}
const repeats = Number(repeatsArg ?? 3) || 3;
const names = wanted.length ? wanted : Object.keys(CONFIGURATIONS);
const log = join(repo, 'docs', 'perf', 'raw', 'runs.log');
mkdirSync(dirname(log), { recursive: true });
const extra = (process.env.BENCH_GRADLE_ARGS ?? '').split(' ').filter(Boolean);

// A new game folder opens on Minecraft's first-launch accessibility screen, which would stand in
// front of the title screen the benchmark waits for. The bench's folder starts with it answered.
// Each Minecraft version has its own folder (client/build.gradle.kts): an older version cannot open a
// newer one's world.
const runDir = join(repo, 'client', 'run-bench', version);
mkdirSync(runDir, { recursive: true });
if (!existsSync(join(runDir, 'options.txt'))) {
  writeFileSync(join(runDir, 'options.txt'), ['onboardAccessibility:false', 'skipMultiplayerWarning:true', 'joinedFirstServer:true', 'tutorialStep:none', 'pauseOnLostFocus:false', ''].join('\n'));
}

/** A run's frame file is about 2 MB as text and a quarter of that gzipped; it is kept gzipped. */
function gzipFrames(dir) {
  if (!existsSync(dir)) return;
  for (const file of readdirSync(dir).filter((f) => /^frames-.*\.csv$/.test(f))) {
    writeFileSync(join(dir, `${file}.gz`), gzipSync(readFileSync(join(dir, file)), { level: 9 }));
    rmSync(join(dir, file));
  }
}

for (let round = 1; round <= repeats; round++) {
  // Rounds go through every configuration before repeating any, so a slow drift of the machine
  // (heat, background work) spreads over all of them instead of landing on one.
  for (const name of names) {
    if (!(name in CONFIGURATIONS)) throw new Error(`Unknown configuration ${name}`);
    const args = [`:${version}:runClientBench`, `-Pbench=${name}`, '--console=plain', ...extra];
    if (CONFIGURATIONS[name]) args.push(`-PbenchSetup=${CONFIGURATIONS[name]}`);
    const started = new Date();
    console.log(`[${started.toISOString()}] ${version} ${name}, round ${round}/${repeats}`);
    // The wrapper by its full path: a shell does not always look in the working folder for programs.
    const gradle = join(repo, 'client', process.platform === 'win32' ? 'gradlew.bat' : 'gradlew');
    const result = spawnSync(process.platform === 'win32' ? `"${gradle}"` : gradle, args, { cwd: join(repo, 'client'), stdio: ['ignore', 'pipe', 'pipe'], shell: process.platform === 'win32', encoding: 'utf8', maxBuffer: 64 * 1024 * 1024 });
    const minutes = ((Date.now() - started.getTime()) / 60000).toFixed(1);
    const ok = result.status === 0 && /Benchmark: \d+ frames written/.test(result.stdout);
    appendFileSync(log, `${started.toISOString()} ${version} ${name} round ${round}: ${ok ? 'ok' : `FAILED (exit ${result.status})`} in ${minutes} min${extra.length ? ` [${extra.join(' ')}]` : ''}\n`);
    if (ok) gzipFrames(join(repo, 'docs', 'perf', 'raw', version, name));
    if (!ok) {
      console.error(result.stdout.split('\n').slice(-40).join('\n'));
      console.error(result.stderr.split('\n').slice(-20).join('\n'));
    }
  }
}
