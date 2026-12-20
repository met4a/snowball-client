// Measures launch time the way a player launches (docs/perf/README.md): the launcher's real core,
// press Play, wait for the game's title screen, close it, again. Each launch writes its two
// "Launch timing" lines to <data folder>/logs/; `node tools/perf/summarise.mjs launches <log>` makes
// the tables. Uses its own data folder and a development offline profile, never a player's
// accounts. The first launch of an instance installs it (downloads), so it is not a timing to keep.
// Run after `npm run build` and `cd client; ./gradlew buildAndCollect`:
//
//   node scripts/measure-launch.mjs <data folder> <minecraft version> [launches=6] [profile=none|maximum-fps]
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

process.env.SNOWBALLCLIENT_DEV_OFFLINE = '1';
const [root, minecraftVersion, launchesArg, profile = 'none'] = process.argv.slice(2);
if (!root || !minecraftVersion) {
  console.error('Usage: node scripts/measure-launch.mjs <data folder> <minecraft version> [launches=6] [profile]');
  process.exit(2);
}
const launches = Number(launchesArg ?? 6) || 6;
const here = fileURLToPath(new URL('.', import.meta.url));
const { Launcher } = await import('../dist/core/Launcher.js');
const { readTitleLine } = await import('../dist/core/process/LaunchTimer.js');

const cipher = { isAvailable: () => false, encrypt: (s) => s, decrypt: (s) => s };
const launcher = await Launcher.create({
  root,
  cipher,
  clientBuildDirs: [join(here, '..', '..', 'client', 'build', 'libs', 'launcher')],
  launcherVersion: 'measure',
  consoleLogs: false,
});

let account = launcher.auth.list()[0];
if (!account) account = await launcher.auth.addOffline('Bench');
await launcher.settings.update((s) => {
  s.accounts.selectedAccountId = account.id;
  s.performance.installMods = profile !== 'none';
});

const name = `measure-${minecraftVersion}-${profile}`;
let instance = (await launcher.instances.list()).find((i) => i.config.name === name)?.config;
if (!instance) {
  console.log(`Creating ${name} (downloads the game on its first launch)`);
  instance = await launcher.createInstance({ name, minecraftVersion, loader: 'fabric', performanceProfile: profile });
}

// A new game folder opens on Minecraft's first-launch accessibility screen, in front of the title
// screen the timing waits for. It starts answered here, as a player's would be after their first launch.
const options = join(launcher.instances.gameDir(instance.id), 'options.txt');
const current = existsSync(options) ? readFileSync(options, 'utf8') : '';
if (!/^onboardAccessibility:false$/m.test(current)) {
  mkdirSync(launcher.instances.gameDir(instance.id), { recursive: true });
  writeFileSync(options, /^onboardAccessibility:/m.test(current) ? current.replace(/^onboardAccessibility:.*$/m, 'onboardAccessibility:false') : `onboardAccessibility:false\n${current}`);
}

/** Resolves when this launch's game reaches its title screen, or rejects when it ends first. */
function titleScreen(instanceId, timeoutMs) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      // Close the game too, so a stuck one doesn't stay open after the script has given up.
      launcher.stop(instanceId);
      done(reject, new Error('No title screen within the time allowed'));
    }, timeoutMs);
    const onRecord = ({ instanceId: id, record }) => {
      if (id === instanceId && readTitleLine(record.message)) done(resolve);
    };
    const onExit = (exit) => {
      if (exit.instanceId === instanceId) done(reject, new Error(`The game ended before its title screen (code ${exit.code})`));
    };
    const done = (settle, value) => {
      clearTimeout(timer);
      launcher.processes.off('record', onRecord);
      launcher.processes.off('exit', onExit);
      settle(value);
    };
    launcher.processes.on('record', onRecord);
    launcher.processes.on('exit', onExit);
  });
}

function exited(instanceId) {
  return new Promise((resolve) => {
    const onExit = (exit) => {
      if (exit.instanceId !== instanceId) return;
      launcher.processes.off('exit', onExit);
      resolve();
    };
    launcher.processes.on('exit', onExit);
  });
}

for (let i = 1; i <= launches; i++) {
  const started = Date.now();
  const reached = titleScreen(instance.id, 600_000);
  await launcher.launch(instance.id);
  await reached;
  console.log(`Launch ${i}/${launches}: title screen ${((Date.now() - started) / 1000).toFixed(1)} s after Play`);
  // Let the line reach the log, then close the game the way Stop does.
  await new Promise((r) => setTimeout(r, 2000));
  const gone = exited(instance.id);
  launcher.stop(instance.id);
  await gone;
  await new Promise((r) => setTimeout(r, 3000));
}
console.log(`Done. Timings are in ${join(root, 'logs')}`);
process.exit(0);
