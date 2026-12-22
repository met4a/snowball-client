import { existsSync } from 'node:fs';
import { rm } from 'node:fs/promises';
import { join } from 'node:path';
import type { DownloadManager } from '../download/DownloadManager.js';
import type { PerformanceProfileId } from '../instance/InstanceManager.js';
import { getLogger } from '../logging/Logger.js';
import { pickVersion, type ModrinthVersion } from '../mods/Modrinth.js';
import { folderProtection, readModId } from '../snowball/protection.js';
import { safeJoin, sanitizeFileName } from '../util/paths.js';

const log = getLogger('performance');

export interface OptimizationMod {
  /** Modrinth project slug. */
  slug: string;
  /** Mod id inside the jar (fabric.mod.json). */
  modId: string;
  name: string;
}

export interface PerformanceProfile {
  id: Exclude<PerformanceProfileId, 'none'>;
  name: string;
  description: string;
  mods: OptimizationMod[];
}

const SODIUM: OptimizationMod = { slug: 'sodium', modId: 'sodium', name: 'Sodium' };
const LITHIUM: OptimizationMod = { slug: 'lithium', modId: 'lithium', name: 'Lithium' };
const FERRITE: OptimizationMod = { slug: 'ferrite-core', modId: 'ferritecore', name: 'FerriteCore' };
const IMMEDIATELY_FAST: OptimizationMod = { slug: 'immediatelyfast', modId: 'immediatelyfast', name: 'ImmediatelyFast' };
const MODERNFIX: OptimizationMod = { slug: 'modernfix', modId: 'modernfix', name: 'ModernFix' };
const IRIS: OptimizationMod = { slug: 'iris', modId: 'iris', name: 'Iris Shaders' };

/** Fabric optimisation stacks. Every stack is Sodium-based, so none of them can collide with OptiFine. */
export const PERFORMANCE_PROFILES: PerformanceProfile[] = [
  { id: 'balanced', name: 'Balanced', description: 'Rendering, logic and memory optimisations with no visual changes.', mods: [SODIUM, LITHIUM, FERRITE] },
  { id: 'fps-boost', name: 'FPS Boost', description: 'Balanced plus faster HUD rendering.', mods: [SODIUM, LITHIUM, FERRITE, IMMEDIATELY_FAST] },
  { id: 'maximum-fps', name: 'Maximum FPS', description: 'Everything in FPS Boost, plus ModernFix on the Minecraft versions it supports (not 1.21.11 or 26.2).', mods: [SODIUM, LITHIUM, FERRITE, IMMEDIATELY_FAST, MODERNFIX] },
  { id: 'visual-quality', name: 'Visual Quality', description: 'Sodium with Iris for shader packs, plus memory savings.', mods: [SODIUM, IRIS, FERRITE, IMMEDIATELY_FAST] },
];

/**
 * Mods profiles installed before 2.3.0 and no longer do, for their licence. Snowball's own Smart
 * Culling does Entity Culling's job.
 */
const RETIRED_MODS = new Set(['entityculling']);

export interface ConflictRule {
  kind: 'conflict' | 'requires';
  modA: string;
  modB: string;
  message: string;
}

/** Known incompatible rendering stacks, checked for every instance and before launch. */
export const CONFLICT_RULES: ConflictRule[] = [
  { kind: 'conflict', modA: 'sodium', modB: 'optifabric', message: 'OptiFine (OptiFabric) and Sodium both replace the renderer and cannot be loaded together.' },
  { kind: 'conflict', modA: 'sodium', modB: 'embeddium', message: 'Embeddium is a Sodium fork; install only one of them.' },
  { kind: 'conflict', modA: 'iris', modB: 'optifabric', message: 'Iris and OptiFine both provide shaders and cannot be loaded together.' },
  { kind: 'requires', modA: 'iris', modB: 'sodium', message: 'Iris requires Sodium.' },
];

export function getProfile(id: PerformanceProfileId): PerformanceProfile | null {
  return PERFORMANCE_PROFILES.find((p) => p.id === id) ?? null;
}

export interface ResolvedFile {
  mod: OptimizationMod;
  url: string;
  fileName: string;
  sha1?: string;
  size?: number;
}

const MODRINTH_API = 'https://api.modrinth.com/v2';

/**
 * Looks up the file for each mod of a profile on Modrinth: the newest release for this exact
 * Minecraft version and loader, or the newest beta when a mod has no release. Betas came first
 * until 2.1.0, and a beta can refuse a mod its release accepts: Sodium 0.9.4-beta.1 for 26.2
 * declares that it breaks Iris 1.11.4, the newest Iris for 26.2, so Visual Quality failed to start.
 * The release 0.9.4 declares the same, so when a mod names the exact version of another mod in the
 * profile that it was built for, as Iris does with Sodium, that version is installed instead.
 */
export async function resolveProfile(profile: PerformanceProfile, minecraftVersion: string, loader: 'fabric' | 'quilt', downloads: Pick<DownloadManager, 'fetchJson'>): Promise<{ files: ResolvedFile[]; unavailable: OptimizationMod[] }> {
  const files: ResolvedFile[] = [];
  const unavailable: OptimizationMod[] = [];
  const loaders = loader === 'quilt' ? ['quilt', 'fabric'] : ['fabric'];
  const found: { mod: OptimizationMod; versions: ModrinthVersion[]; version: ModrinthVersion | null }[] = [];
  for (const mod of profile.mods) {
    const url = `${MODRINTH_API}/project/${encodeURIComponent(mod.slug)}/version?game_versions=${encodeURIComponent(JSON.stringify([minecraftVersion]))}&loaders=${encodeURIComponent(JSON.stringify(loaders))}`;
    let versions: ModrinthVersion[];
    try {
      versions = await downloads.fetchJson<ModrinthVersion[]>(url);
    } catch (err) {
      log.warn(`Could not query Modrinth for ${mod.slug}`, { error: String(err) });
      unavailable.push(mod);
      continue;
    }
    if (!Array.isArray(versions)) versions = [];
    found.push({ mod, versions, version: pickVersion(versions, minecraftVersion, loaders) });
  }
  for (const { version } of found) {
    for (const needed of version?.dependencies ?? []) {
      if (needed.dependency_type !== 'required' || !needed.version_id) continue;
      for (const other of found) {
        const exact = other.versions.find((v) => v.id === needed.version_id);
        if (exact) other.version = pickVersion([exact], minecraftVersion, loaders) ?? other.version;
      }
    }
  }
  for (const { mod, version } of found) {
    const file = version?.files?.find((f) => f.primary) ?? version?.files?.[0];
    if (!file || !/^https:\/\/cdn\.modrinth\.com\//.test(file.url) || !/\.jar$/i.test(file.filename)) {
      unavailable.push(mod);
      continue;
    }
    files.push({ mod, url: file.url, fileName: sanitizeFileName(file.filename.replace(/\.jar$/i, ''), mod.slug) + '.jar', sha1: file.hashes?.sha1, size: file.size });
  }
  return { files, unavailable };
}

/**
 * Installs a profile into an instance's mods folder. Only files the launcher previously installed
 * (tracked in managedMods) are removed, so the player's own mods are never touched.
 */
export async function installProfile(gameDir: string, previouslyManaged: string[], resolved: ResolvedFile[], downloads: Pick<DownloadManager, 'downloadAll'>, signal?: AbortSignal): Promise<string[]> {
  const modsDir = join(gameDir, 'mods');
  const keep = new Set(resolved.map((r) => r.fileName));
  const protectedFiles = await folderProtection(modsDir);
  for (const old of previouslyManaged) {
    if (keep.has(old)) continue;
    for (const candidate of [old, old + '.disabled']) {
      // Snowball Client and the Fabric API it needs are never removed by a profile change.
      if (protectedFiles.has(candidate)) continue;
      const path = safeJoin(modsDir, candidate);
      if (existsSync(path)) await rm(path);
    }
  }
  await downloads.downloadAll(
    resolved.map((r) => ({ url: r.url, dest: safeJoin(modsDir, r.fileName), sha1: r.sha1, size: r.size, label: r.mod.name })),
    signal,
  );
  log.info('Installed performance profile', { files: [...keep] });
  return [...keep];
}

/**
 * Removes retired mods a profile installed earlier. Only the launcher's own files are looked at: a
 * copy the player added is theirs to keep. Returns the managed files that are left.
 */
export async function removeRetiredMods(gameDir: string, managed: string[]): Promise<string[]> {
  const modsDir = join(gameDir, 'mods');
  const left: string[] = [];
  for (const name of managed) {
    const paths = [name, name + '.disabled'].map((file) => safeJoin(modsDir, file)).filter((path) => existsSync(path));
    const ids = await Promise.all(paths.map(readModId));
    if (!ids.some((id) => id !== null && RETIRED_MODS.has(id))) {
      left.push(name);
      continue;
    }
    for (const path of paths) await rm(path);
    log.info('Removed a mod profiles no longer install', { file: name });
  }
  return left;
}
