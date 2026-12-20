import { existsSync, mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { describe, expect, it } from 'vitest';
import { ModManager, parseModsToml } from '../src/core/mods/ModManager.js';
import { compareVersions, matchesFabricPredicate, matchesMavenRange } from '../src/core/mods/versionRange.js';
import { makeZip, tempDir } from './helpers.js';

describe('version ranges', () => {
  it('compares releases, snapshots and build metadata', () => {
    expect(compareVersions('26.2', '26.1.2')).toBe(1);
    expect(compareVersions('26.3-rc-2', '26.3')).toBe(-1);
    expect(compareVersions('1.21.4', '1.21.4+build.7')).toBe(0);
    expect(compareVersions('0.19.10', '0.19.9')).toBe(1);
  });

  it('matches Fabric predicates', () => {
    expect(matchesFabricPredicate('26.2', '~26.2')).toBe(true);
    expect(matchesFabricPredicate('26.3', '~26.2')).toBe(false);
    expect(matchesFabricPredicate('1.21.4', '>=1.21 <1.22')).toBe(true);
    expect(matchesFabricPredicate('1.22', '>=1.21 <1.22')).toBe(false);
    expect(matchesFabricPredicate('1.21.4', '1.21.x')).toBe(true);
    expect(matchesFabricPredicate('1.20.6', ['1.21.x', '1.20.6'])).toBe(true);
    expect(matchesFabricPredicate('26.2', '*')).toBe(true);
    expect(matchesFabricPredicate('2.5.0', '^2.1')).toBe(true);
    expect(matchesFabricPredicate('3.0.0', '^2.1')).toBe(false);
  });

  it('matches Maven ranges', () => {
    expect(matchesMavenRange('1.21.1', '[1.21,1.22)')).toBe(true);
    expect(matchesMavenRange('1.22', '[1.21,1.22)')).toBe(false);
    expect(matchesMavenRange('1.21.1', '[1.21.1]')).toBe(true);
    expect(matchesMavenRange('1.20', '(,1.20]')).toBe(true);
    expect(matchesMavenRange('1.21.1', '1.21')).toBe(true);
    expect(matchesMavenRange('1.19', '[1.18,1.19),[1.20,)')).toBe(false);
  });
});

describe('mods.toml parsing', () => {
  it('reads mods and minecraft dependency ranges', () => {
    const toml = [
      'modLoader="javafml" # comment',
      '[[mods]]',
      'modId="examplemod"',
      'version="1.2.3"',
      "displayName='Example Mod'",
      '[[dependencies.examplemod]]',
      'modId="minecraft"',
      'versionRange="[1.21.1,1.22)"',
    ].join('\n');
    const parsed = parseModsToml(toml);
    expect(parsed.mods[0]).toMatchObject({ modId: 'examplemod', version: '1.2.3', displayName: 'Example Mod' });
    expect(parsed.dependencies.examplemod[0].versionRange).toBe('[1.21.1,1.22)');
  });
});

describe('ModManager', () => {
  function fabricJar(id: string, mc: string) {
    return makeZip({ 'fabric.mod.json': JSON.stringify({ id, name: id.toUpperCase(), version: '1.0.0', depends: { minecraft: mc } }) });
  }

  it('lists, toggles, detects duplicates, loader and version problems', async () => {
    const game = tempDir();
    const mods = join(game, 'mods');
    mkdirSync(mods, { recursive: true });
    writeFileSync(join(mods, 'sodium-a.jar'), fabricJar('sodium', '~26.2'));
    writeFileSync(join(mods, 'sodium-b.jar'), fabricJar('sodium', '~26.2'));
    writeFileSync(join(mods, 'old.jar'), fabricJar('oldmod', '1.20.x'));
    writeFileSync(join(mods, 'forge.jar'), makeZip({ 'META-INF/mods.toml': '[[mods]]\nmodId="forgemod"\nversion="1"' }));
    writeFileSync(join(mods, 'notes.txt'), 'not a mod');
    writeFileSync(join(mods, 'broken.jar'), 'garbage');

    const manager = new ModManager();
    const list = await manager.list(game);
    expect(list.map((m) => m.fileName).sort()).toEqual(['broken.jar', 'forge.jar', 'old.jar', 'sodium-a.jar', 'sodium-b.jar']);
    expect(list.find((m) => m.fileName === 'broken.jar')?.error).toBeTruthy();

    const issues = manager.analyze(list, '26.2', 'fabric');
    const codes = issues.map((i) => i.code);
    expect(codes).toContain('duplicate');
    expect(codes).toContain('wrong-loader');
    expect(codes).toContain('minecraft-version');

    const disabled = await manager.setEnabled(game, 'sodium-b.jar', false);
    expect(disabled).toBe('sodium-b.jar.disabled');
    expect(existsSync(join(mods, 'sodium-b.jar.disabled'))).toBe(true);
    const after = manager.analyze(await manager.list(game), '26.2', 'fabric');
    expect(after.map((i) => i.code)).not.toContain('duplicate');
  });

  it("says before launch when a mod's breaks list matches another mod, as Fabric would stop the game", async () => {
    const game = tempDir();
    const mods = join(game, 'mods');
    mkdirSync(mods, { recursive: true });
    const jar = (meta: object) => makeZip({ 'fabric.mod.json': JSON.stringify(meta) });
    // Sodium 0.9.4-beta.1 for 26.2, as published, and the newest Iris for 26.2.
    writeFileSync(join(mods, 'sodium.jar'), jar({ id: 'sodium', name: 'Sodium', version: '0.9.4-beta.1+mc26.2', breaks: { iris: '<=1.11.4', embeddium: '*', broken: 42 } }));
    writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris', version: '1.11.4+mc26.2', depends: { sodium: '*' } }));
    const manager = new ModManager();
    let list = await manager.list(game);
    expect(list.find((m) => m.id === 'sodium')?.breaks).toEqual({ iris: '<=1.11.4', embeddium: '*' });
    const clash = manager.analyze(list, '26.2', 'fabric').filter((i) => i.code === 'breaks');
    expect(clash).toEqual([{
      severity: 'error',
      code: 'breaks',
      message: "Sodium 0.9.4-beta.1+mc26.2 doesn't work with Iris 1.11.4+mc26.2, so Minecraft won't start. Update Iris, or use another version of Sodium.",
      files: ['sodium.jar', 'iris.jar'],
    }]);

    // A newer Iris, a turned-off Iris, a version that is not a number, or a Forge instance: no clash.
    writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris', version: '1.11.5+mc26.2' }));
    expect(manager.analyze(await manager.list(game), '26.2', 'fabric').some((i) => i.code === 'breaks')).toBe(false);
    writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris', version: 'mc26.2-1.11.4' }));
    expect(manager.analyze(await manager.list(game), '26.2', 'fabric').some((i) => i.code === 'breaks')).toBe(false);
    writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris', version: '1.11.4' }));
    await manager.setEnabled(game, 'iris.jar', false);
    list = await manager.list(game);
    expect(manager.analyze(list, '26.2', 'fabric').some((i) => i.code === 'breaks')).toBe(false);
    await manager.setEnabled(game, 'iris.jar.disabled', true);
    list = await manager.list(game);
    expect(manager.analyze(list, '26.2', 'quilt').some((i) => i.code === 'breaks')).toBe(true);
    expect(manager.analyze(list, '26.2', 'forge').some((i) => i.code === 'breaks')).toBe(false);
  });

  it('detects known rendering conflicts', async () => {
    const game = tempDir();
    mkdirSync(join(game, 'mods'), { recursive: true });
    writeFileSync(join(game, 'mods', 'iris.jar'), fabricJar('iris', '*'));
    const issues = new ModManager().analyze(await new ModManager().list(game), '26.2', 'fabric');
    expect(issues.some((i) => i.message.includes('Iris requires Sodium'))).toBe(true);
  });

  it('says which mod a mod needs, counting bundled and provided mods', async () => {
    const game = tempDir();
    const mods = join(game, 'mods');
    mkdirSync(mods, { recursive: true });
    const jar = (meta: object, extra: Record<string, Buffer> = {}) => makeZip({ 'fabric.mod.json': JSON.stringify(meta), ...extra });
    writeFileSync(join(mods, 'iris.jar'), jar({ id: 'iris', name: 'Iris Shaders', depends: { minecraft: '1.21.1', fabricloader: '*', sodium: '0.8.x' } }));
    writeFileSync(join(mods, 'modmenu.jar'), jar(
      { id: 'modmenu', name: 'Mod Menu', depends: { 'fabric-screen-api-v1': '*', 'fabric-key-binding-api-v1': '*', 'fabric-lifecycle-events-v1': '*' }, jars: [{ file: 'META-INF/jars/screen.jar' }] },
      { 'META-INF/jars/screen.jar': makeZip({ 'fabric.mod.json': JSON.stringify({ id: 'fabric-screen-api-v1' }) }) },
    ));
    const manager = new ModManager();
    let issues = manager.analyze(await manager.list(game), '1.21.1', 'fabric').filter((i) => i.code === 'missing-dependency');
    expect(issues.map((i) => i.message).sort()).toEqual(['Iris Shaders needs Sodium to run.', 'Mod Menu needs Fabric API to run.']);
    expect(issues.find((i) => i.message.startsWith('Iris'))?.dependency).toEqual({ id: 'sodium', name: 'Sodium', slug: 'sodium' });
    // The built-in "Iris requires Sodium" rule is merged into the same message and still blocks launching.
    const all = manager.analyze(await manager.list(game), '1.21.1', 'fabric');
    expect(all.filter((i) => /Iris/.test(i.message)).map((i) => [i.severity, i.message])).toEqual([['error', 'Iris Shaders needs Sodium to run.']]);

    writeFileSync(join(mods, 'fabric-api.jar'), jar({ id: 'fabric-api', provides: ['fabric'], jars: [{ file: 'META-INF/jars/keys.jar' }, { file: 'META-INF/jars/life.jar' }] }, {
      'META-INF/jars/keys.jar': makeZip({ 'fabric.mod.json': JSON.stringify({ id: 'fabric-key-binding-api-v1' }) }),
      'META-INF/jars/life.jar': makeZip({ 'fabric.mod.json': JSON.stringify({ id: 'fabric-lifecycle-events-v1' }) }),
    }));
    writeFileSync(join(mods, 'sodium.jar.disabled'), jar({ id: 'sodium', name: 'Sodium' }));
    issues = manager.analyze(await manager.list(game), '1.21.1', 'fabric').filter((i) => i.code === 'missing-dependency');
    expect(issues.map((i) => i.message)).toEqual(['Iris Shaders needs Sodium to run. Turn Sodium on.']);
  });

  it('reads required dependencies from NeoForge and Forge metadata', async () => {
    const game = tempDir();
    const mods = join(game, 'mods');
    mkdirSync(mods, { recursive: true });
    const jeiToml = '[[mods]]\nmodId="jei"\ndisplayName="Just Enough Items"\n[[dependencies.jei]]\nmodId="mezz_config"\ntype="required"\n[[dependencies.jei]]\nmodId="neoforge"\ntype="required"\n[[dependencies.jei]]\nmodId="emi"\ntype="optional"';
    writeFileSync(join(mods, 'jei.jar'), makeZip({ 'META-INF/neoforge.mods.toml': jeiToml }));
    writeFileSync(join(mods, 'forgemod.jar'), makeZip({ 'META-INF/mods.toml': '[[mods]]\nmodId="forgemod"\ndisplayName="Forge Mod"\n[[dependencies.forgemod]]\nmodId="geckolib"\nmandatory=true\nside="BOTH"' }));
    const manager = new ModManager();
    const messages = manager.analyze(await manager.list(game), '1.21.1', 'neoforge').filter((i) => i.code === 'missing-dependency').map((i) => [i.message, i.dependency?.slug]);
    expect(messages).toEqual([['Forge Mod needs GeckoLib to run.', 'geckolib'], ['Just Enough Items needs mezz_config to run.', null]]);

    writeFileSync(join(mods, 'jei.jar'), makeZip({
      'META-INF/neoforge.mods.toml': jeiToml,
      'META-INF/jarjar/metadata.json': JSON.stringify({ jars: [{ path: 'META-INF/jarjar/mezz.jar' }] }),
      'META-INF/jarjar/mezz.jar': makeZip({ 'META-INF/neoforge.mods.toml': '[[mods]]\nmodId="mezz_config"' }),
    }));
    expect(manager.analyze(await manager.list(game), '1.21.1', 'neoforge').filter((i) => i.message.startsWith('Just Enough'))).toEqual([]);
  });

  it('rejects unsafe installs and applies in-game mod requests', async () => {
    const game = tempDir();
    const src = tempDir();
    writeFileSync(join(src, 'lithium.jar'), fabricJar('lithium', '*'));
    writeFileSync(join(src, 'readme.txt'), 'x');
    const manager = new ModManager();
    await expect(manager.install(game, join(src, 'readme.txt'))).rejects.toThrow();
    await manager.install(game, join(src, 'lithium.jar'));
    await expect(manager.install(game, join(src, 'lithium.jar'))).rejects.toThrow(/already installed/);
    await expect(manager.remove(game, '../../etc.jar')).rejects.toThrow();

    await manager.recordToggle(game, 'lithium', false);
    const applied = await manager.applyClientRequests(game);
    expect(applied.changed).toEqual(['disabled LITHIUM']);
    expect(existsSync(join(game, 'mods', 'lithium.jar.disabled'))).toBe(true);
    await manager.recordToggle(game, 'lithium', true);
    await manager.applyClientRequests(game);
    expect(existsSync(join(game, 'mods', 'lithium.jar'))).toBe(true);
  });
});
