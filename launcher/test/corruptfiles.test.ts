import { readdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { AuthManager } from '../src/core/auth/AuthManager.js';
import { SettingsStore } from '../src/core/settings/LauncherSettings.js';
import { keepCorruptCopy } from '../src/core/util/fsutil.js';
import { tempDir } from './helpers.js';

const cipher = { isAvailable: () => false, encrypt: (s: string) => s, decrypt: (s: string) => s };

describe('damaged launcher files are kept, not overwritten', () => {
  it('keeps a damaged settings.json beside the defaults that replace it', async () => {
    const dir = tempDir();
    const file = join(dir, 'settings.json');
    writeFileSync(file, '{"java": {"autoDownloadRuntime": tru');
    const settings = await new SettingsStore(file).load();
    expect(settings.java.autoDownloadRuntime).toBe(true);
    const copies = readdirSync(dir).filter((f) => /^settings\.corrupt-\d+\.json$/.test(f));
    expect(copies).toHaveLength(1);
    expect(readFileSync(join(dir, copies[0]), 'utf8')).toBe('{"java": {"autoDownloadRuntime": tru');
  });

  it('keeps accounts.json when it is damaged or has accounts this version cannot read', async () => {
    const dir = tempDir();
    const file = join(dir, 'accounts.json');
    writeFileSync(file, '{"accounts": [');
    const auth = new AuthManager(file, cipher, () => '');
    await auth.load();
    expect(auth.list()).toEqual([]);
    expect(readdirSync(dir).filter((f) => f.startsWith('accounts.corrupt-'))).toHaveLength(1);

    const second = tempDir();
    const file2 = join(second, 'accounts.json');
    const good = { id: 'a', type: 'offline', name: 'Alex', uuid: '0'.repeat(32) };
    writeFileSync(file2, JSON.stringify({ accounts: [good, { id: 'b', type: 'something-new', name: 'Sam', uuid: '1'.repeat(32) }] }));
    const auth2 = new AuthManager(file2, cipher, () => '');
    await auth2.load();
    expect(auth2.list().map((a) => a.name)).toEqual(['Alex']);
    expect(readdirSync(second).filter((f) => f.startsWith('accounts.corrupt-'))).toHaveLength(1);
  });

  it('makes no copy when the file is fine or missing', async () => {
    const dir = tempDir();
    const file = join(dir, 'settings.json');
    await new SettingsStore(file).load();
    writeFileSync(file, JSON.stringify({ java: { autoDownloadRuntime: false } }));
    await new SettingsStore(file).load();
    expect(readdirSync(dir)).toEqual(['settings.json']);
    expect(await keepCorruptCopy(join(dir, 'gone.json'))).toBeNull();
  });
});
