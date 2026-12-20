import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { Launcher } from '../src/core/Launcher.js';
import type { ModIssue } from '../src/core/mods/ModManager.js';
import { makeZip, tempDir } from './helpers.js';

const cipher = { isAvailable: () => false, encrypt: (s: string) => s, decrypt: (s: string) => s };

/**
 * An instance with Visual Quality installed by the launcher on 26.2: the Sodium beta that breaks
 * Iris 1.11.4, and that Iris. Installing the profile again is stubbed and counted.
 */
async function setup(options: { installMods: boolean; managed: string[] }) {
  const launcher = await Launcher.create({ root: tempDir(), cipher, clientBuildDirs: [], launcherVersion: 'test', consoleLogs: false });
  const config = await launcher.instances.create({ name: 'Quality', minecraftVersion: '26.2', loader: 'fabric' });
  await launcher.instances.update(config.id, (c) => {
    c.performanceProfile = 'visual-quality';
    c.managedMods = options.managed;
  });
  await launcher.settings.update((s) => {
    s.performance.installMods = options.installMods;
  });
  const mods = join(launcher.instances.gameDir(config.id), 'mods');
  mkdirSync(mods, { recursive: true });
  const jar = (meta: object) => makeZip({ 'fabric.mod.json': JSON.stringify(meta) });
  writeFileSync(join(mods, 'sodium-beta.jar'), jar({ id: 'sodium', name: 'Sodium', version: '0.9.4-beta.1+mc26.2', breaks: { iris: '<=1.11.4' } }));
  writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris', version: '1.11.4+mc26.2' }));
  const applied: string[] = [];
  launcher.applyPerformanceProfile = async (_id, profile) => {
    applied.push(profile);
    return { installed: [], unavailable: [] };
  };
  const issues = launcher.mods.analyze(await launcher.mods.list(launcher.instances.gameDir(config.id)), '26.2', 'fabric');
  const repair = () => (launcher as unknown as { repairProfileClash: (id: string, issues: ModIssue[]) => Promise<boolean> }).repairProfileClash(config.id, issues);
  return { launcher, id: config.id, issues, applied, repair };
}

describe('repairing a performance profile whose mods refuse each other', () => {
  it('installs the profile again when the clash is between files the launcher installed', async () => {
    const { launcher, id, issues, applied, repair } = await setup({ installMods: true, managed: ['sodium-beta.jar', 'iris.jar'] });
    expect(issues.filter((i) => i.code === 'breaks')).toHaveLength(1);
    expect(await repair()).toBe(true);
    expect(applied).toEqual(['visual-quality']);
    expect(launcher.activity.recent(id).some((e) => /refuse each other/.test(e.message))).toBe(true);
  });

  it("leaves the player's own mods alone", async () => {
    const { applied, repair } = await setup({ installMods: true, managed: [] });
    expect(await repair()).toBe(false);
    expect(applied).toEqual([]);
  });

  it('downloads nothing when the player has not let profiles install mods', async () => {
    const { applied, repair } = await setup({ installMods: false, managed: ['sodium-beta.jar', 'iris.jar'] });
    expect(await repair()).toBe(false);
    expect(applied).toEqual([]);
  });
});
