import { mkdirSync, writeFileSync } from 'node:fs';
import { platform } from 'node:os';
import { join } from 'node:path';
import { afterEach, describe, expect, it } from 'vitest';
import { JavaManager } from '../src/core/java/JavaManager.js';
import { tempDir } from './helpers.js';

const PROPERTIES = '    java.version = 21.0.4\n    java.vendor = Eclipse Adoptium\n    os.arch = amd64\n    sun.arch.data.model = 64\n';
const savedEnv = { PATH: process.env.PATH, JAVA_HOME: process.env.JAVA_HOME };

/** A fake Java in a runtimes folder whose path has spaces and letters from outside English. */
function fakeRuntime(): { runtimes: string; java: string } {
  const runtimes = join(tempDir(), 'Snowball Läuncher データ', 'runtimes');
  const bin = join(runtimes, 'java-runtime-delta', 'bin');
  mkdirSync(bin, { recursive: true });
  const java = join(bin, JavaManager.executableName());
  writeFileSync(java, 'not really java');
  return { runtimes, java };
}

describe('finding Java', () => {
  afterEach(() => {
    process.env.PATH = savedEnv.PATH;
    if (savedEnv.JAVA_HOME === undefined) delete process.env.JAVA_HOME;
    else process.env.JAVA_HOME = savedEnv.JAVA_HOME;
  });

  it('finds and asks a Java whose folders have spaces and non-English names, by its exact path', async () => {
    const { runtimes, java } = fakeRuntime();
    process.env.PATH = '';
    delete process.env.JAVA_HOME;
    const asked: string[] = [];
    const manager = new JavaManager(runtimes, undefined, async (path) => {
      asked.push(path);
      return PROPERTIES;
    });
    const candidates = (await manager.candidatePaths()).filter((c) => c.source === 'managed');
    expect(candidates).toEqual([{ path: java, source: 'managed' }]);
    const found = await manager.pickFor(21);
    expect(found?.path).toBe(java);
    expect(found?.majorVersion).toBe(21);
    expect(asked).toContain(java);
  });

  it.runIf(platform() === 'win32')('asks the same Java once when two places name it in different case', async () => {
    const { runtimes, java } = fakeRuntime();
    const home = join(java, '..', '..');
    process.env.JAVA_HOME = home.toUpperCase();
    process.env.PATH = join(home, 'bin').toLowerCase();
    const manager = new JavaManager(runtimes, undefined, async () => PROPERTIES);
    const same = (await manager.candidatePaths()).filter((c) => c.path.toLowerCase() === java.toLowerCase());
    expect(same).toHaveLength(1);
  });

  it('says so when there is no usable Java, rather than picking one that is too old', async () => {
    const { runtimes } = fakeRuntime();
    process.env.PATH = '';
    delete process.env.JAVA_HOME;
    const manager = new JavaManager(runtimes, undefined, async () => PROPERTIES);
    expect(await manager.pickFor(25)).toBeNull();
    const broken = new JavaManager(join(tempDir(), 'none'), undefined, async () => {
      throw new Error('not a program');
    });
    const check = await broken.validateFor(join(tempDir(), 'missing', 'java.exe'), 21);
    expect(check.ok).toBe(false);
    expect(check.message).toMatch(/is not a working Java executable/);
  });
});
