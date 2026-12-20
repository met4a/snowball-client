import { existsSync, mkdirSync, readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { basename, join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { DownloadBatchError, DownloadError } from '../src/core/download/DownloadManager.js';
import { ModInstallError, ModrinthService, type ModrinthVersion } from '../src/core/mods/Modrinth.js';
import { ModManager } from '../src/core/mods/ModManager.js';
import { explainModError } from '../src/core/mods/modErrors.js';
import { sha1File } from '../src/core/util/fsutil.js';
import { makeZip, tempDir } from './helpers.js';

const API = 'https://api.modrinth.com/v2';

function jar(id: string, version = '1'): Buffer {
  return makeZip({ 'fabric.mod.json': JSON.stringify({ id, name: id, version }) });
}

function version(id: string, project: string, number: string, published: string, deps: ModrinthVersion['dependencies'] = []): ModrinthVersion {
  return {
    id,
    project_id: project,
    version_number: number,
    version_type: 'release',
    game_versions: ['26.2'],
    loaders: ['fabric'],
    date_published: published,
    dependencies: deps,
    files: [{ url: `https://cdn.modrinth.com/data/${project}/${number}.jar`, filename: `${project}-${number}.jar`, primary: true, size: 1, hashes: { sha1: 'a'.repeat(40) } }],
  };
}

function gameDir(): string {
  const dir = tempDir();
  mkdirSync(join(dir, 'mods'), { recursive: true });
  return dir;
}

describe('mod changes that fail or are interrupted', () => {
  it('keeps the old version when the new one cannot be put in place', async () => {
    const dir = gameDir();
    writeFileSync(join(dir, 'mods', 'sodium-1.jar'), jar('sodium', '1'));
    const hash = await sha1File(join(dir, 'mods', 'sodium-1.jar'));
    const http = {
      fetchJson: async () => {
        throw new Error('not used');
      },
      postJson: async (url: string) => (url.endsWith('/version_files')
        ? { [hash]: version('s1', 'sodium', '1', '2026-01-01T00:00:00Z') }
        : { [hash]: version('s2', 'sodium', '2', '2026-06-01T00:00:00Z') }),
      // "Downloads" nothing, so the new jar is not there when it is moved into place.
      downloadAll: async () => undefined,
    };
    const service = new ModrinthService(http as never, new ModManager());
    await expect(service.update({ gameDir: dir, minecraftVersion: '26.2', loader: 'fabric' }, 'sodium-1.jar')).rejects.toThrow(/old one was kept/);
    expect(readdirSync(join(dir, 'mods'))).toEqual(['sodium-1.jar']);
    expect(readFileSync(join(dir, 'mods', 'sodium-1.jar'))).toEqual(jar('sodium', '1'));
  });

  it('takes out every file of an install that failed half way, so no mod is left without its dependency', async () => {
    const dir = gameDir();
    const iris = version('i1', 'iris', '1.11', '2026-01-01T00:00:00Z', [{ project_id: 'sodium', version_id: null, dependency_type: 'required' }]);
    const sodium = version('s1', 'sodium', '0.9', '2026-01-01T00:00:00Z');
    const http = {
      fetchJson: async <T>(url: string): Promise<T> => {
        const key = url.replace(API, '').split('?')[0];
        const answers: Record<string, unknown> = { '/project/iris': { id: 'iris', slug: 'iris', title: 'Iris' }, '/project/sodium': { id: 'sodium', slug: 'sodium', title: 'Sodium' }, '/project/iris/version': [iris], '/project/sodium/version': [sodium] };
        return answers[key] as T;
      },
      postJson: async () => ({}),
      // Iris arrives, then Sodium's download fails.
      downloadAll: async (tasks: Array<{ dest: string }>) => {
        writeFileSync(tasks[0].dest, jar(basename(tasks[0].dest).split('-')[0]));
        throw new DownloadBatchError([new DownloadError('fetch failed', { url: 'https://cdn.modrinth.com/x', dest: tasks[1].dest })]);
      },
    };
    const service = new ModrinthService(http as never, new ModManager());
    await expect(service.install({ gameDir: dir, minecraftVersion: '26.2', loader: 'fabric' }, 'iris')).rejects.toThrow();
    expect(readdirSync(join(dir, 'mods'))).toEqual([]);
  });

  it('finishes or undoes what the launcher was doing when it stopped', async () => {
    const dir = gameDir();
    const mods = join(dir, 'mods');
    // A download under way, and an update's new jar that was never moved into place.
    writeFileSync(join(mods, 'lithium.jar.part'), 'half');
    writeFileSync(join(mods, 'sodium-2.jar.part-update'), jar('sodium', '2'));
    // An update stopped after setting the old jar aside: it goes back.
    writeFileSync(join(mods, 'sodium-1.jar.bak-update'), jar('sodium', '1'));
    // An update that finished but never deleted the old copy: the old copy goes.
    writeFileSync(join(mods, 'iris-2.jar'), jar('iris', '2'));
    writeFileSync(join(mods, 'iris-1.jar.disabled.bak-update'), jar('iris', '1'));
    writeFileSync(join(mods, 'notes.txt'), 'untouched');

    const done = await new ModManager().recoverInterrupted(dir);
    expect(done).toHaveLength(4);
    expect(readdirSync(mods).sort()).toEqual(['iris-2.jar', 'notes.txt', 'sodium-1.jar']);
    expect(readFileSync(join(mods, 'sodium-1.jar'))).toEqual(jar('sodium', '1'));
    expect(await new ModManager().recoverInterrupted(dir)).toEqual([]);
    expect(await new ModManager().recoverInterrupted(join(dir, 'nowhere'))).toEqual([]);
    expect(existsSync(join(mods, 'notes.txt'))).toBe(true);
  });

  it('says in plain words when Modrinth cannot be reached, is busy, or sent a damaged file', () => {
    const offline = new TypeError('fetch failed', { cause: Object.assign(new Error('getaddrinfo ENOTFOUND api.modrinth.com'), { code: 'ENOTFOUND' }) });
    expect(explainModError(offline)).toMatch(/Can't reach Modrinth/);
    expect(explainModError(new Error('The operation was aborted due to timeout'))).toMatch(/Can't reach Modrinth/);
    expect(explainModError(new Error('HTTP 429 for https://api.modrinth.com/v2/search'))).toMatch(/too many requests/);
    expect(explainModError(new Error('HTTP 503 for https://api.modrinth.com/v2/search'))).toMatch(/error 503/);
    const damaged = new DownloadBatchError([new DownloadError('checksum mismatch (expected a, got b)', { url: 'https://cdn.modrinth.com/x', dest: 'x' })]);
    expect(explainModError(damaged)).toMatch(/damaged/);
    expect(explainModError(new ModInstallError('Iris has no Fabric version for Minecraft 26.2.'))).toBeNull();
    expect(explainModError(new Error('This mod is already installed in this instance.'))).toBeNull();
    expect(explainModError('not an error')).toBeNull();
  });
});
