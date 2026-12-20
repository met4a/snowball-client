import { describe, expect, it } from 'vitest';
import { normalizeSettings } from '../src/core/settings/LauncherSettings.js';

describe('launcher behaviour settings', () => {
  it('minimise when Minecraft starts, by default', () => {
    const s = normalizeSettings({});
    expect(s.game.minimizeOnLaunch).toBe(true);
    expect(s.game.closeLauncherOnLaunch).toBe(false);
  });

  it('keep what an old config meant: its only switch minimised the window', () => {
    // Before 1.8.0 "Minimize when the game starts" was stored as closeLauncherOnLaunch.
    const turnedOn = normalizeSettings({ game: { closeLauncherOnLaunch: true } });
    expect(turnedOn.game).toMatchObject({ minimizeOnLaunch: true, closeLauncherOnLaunch: false });
    const turnedOff = normalizeSettings({ game: { closeLauncherOnLaunch: false } });
    expect(turnedOff.game).toMatchObject({ minimizeOnLaunch: true, closeLauncherOnLaunch: false });
  });

  it('respect both switches once they have been saved separately', () => {
    const s = normalizeSettings({ game: { closeLauncherOnLaunch: true, minimizeOnLaunch: false } });
    expect(s.game).toMatchObject({ minimizeOnLaunch: false, closeLauncherOnLaunch: true });
  });
});

describe('the scene behind the launcher', () => {
  it('shows for everyone by default, older settings files included, and can be turned off', () => {
    expect(normalizeSettings(undefined).appearance.scene).toBe(true);
    // A 2.1.0 settings.json has no such key: the scene shows.
    expect(normalizeSettings({ appearance: { accent: '#7fcbff', density: 'cosy', background: { enabled: false, opacity: 35, blur: 0 } } }).appearance.scene).toBe(true);
    expect(normalizeSettings({ appearance: { scene: false } }).appearance.scene).toBe(false);
    expect(normalizeSettings({ appearance: { scene: 'no' } }).appearance.scene).toBe(true);
  });
});

describe('installing optimisation mods', () => {
  it('stays off unless the player turns it on', () => {
    expect(normalizeSettings(undefined).performance.installMods).toBe(false);
    expect(normalizeSettings({ performance: { installMods: true } }).performance.installMods).toBe(true);
  });
});
