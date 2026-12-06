// Seeds a throwaway launcher data folder for page screenshots, so "before" and "after" pictures show
// the same instances and mods: two instances (26.2 Fabric and 1.8.9), a few mods, no accounts and
// no network. Run after `npm run build`:
//
//   node scripts/capture-fixture.mjs <empty folder>
//   SNOWBALLCLIENT_LAUNCHER_HOME=<that folder> SNOWBALLCLIENT_CAPTURE_DIR=<out> SNOWBALLCLIENT_CAPTURE_SIZE=1280x720,1920x1080 npx electron .
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { deflateRawSync, crc32 } from 'node:zlib';
import { InstanceManager } from '../dist/core/instance/InstanceManager.js';

const root = process.argv[2];
if (!root) {
  console.error('Usage: node scripts/capture-fixture.mjs <empty folder>');
  process.exit(2);
}

/** A small real jar holding only a fabric.mod.json. */
function jar(meta) {
  const data = Buffer.from(JSON.stringify(meta));
  const name = Buffer.from('fabric.mod.json');
  const body = deflateRawSync(data);
  const crc = crc32(data) >>> 0;
  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0);
  local.writeUInt16LE(20, 4);
  local.writeUInt16LE(8, 8);
  local.writeUInt32LE(crc, 14);
  local.writeUInt32LE(body.length, 18);
  local.writeUInt32LE(data.length, 22);
  local.writeUInt16LE(name.length, 26);
  const central = Buffer.alloc(46);
  central.writeUInt32LE(0x02014b50, 0);
  central.writeUInt16LE(20, 4);
  central.writeUInt16LE(20, 6);
  central.writeUInt16LE(8, 10);
  central.writeUInt32LE(crc, 16);
  central.writeUInt32LE(body.length, 20);
  central.writeUInt32LE(data.length, 24);
  central.writeUInt16LE(name.length, 28);
  const end = Buffer.alloc(22);
  end.writeUInt32LE(0x06054b50, 0);
  end.writeUInt16LE(1, 8);
  end.writeUInt16LE(1, 10);
  end.writeUInt32LE(46 + name.length, 12);
  end.writeUInt32LE(30 + name.length + body.length, 16);
  return Buffer.concat([local, name, body, central, name, end]);
}

const instances = new InstanceManager(join(root, 'instances'));
const survival = await instances.create({ name: 'Survival', minecraftVersion: '26.2', loader: 'fabric', loaderVersion: '0.19.5', memory: { minMb: 1024, maxMb: 4096 } });
const pvp = await instances.create({ name: 'PvP 1.8.9', minecraftVersion: '1.8.9', loader: 'fabric', loaderVersion: '0.19.3', memory: { minMb: 1024, maxMb: 3072 } });
await instances.update(survival.id, (c) => {
  c.pendingFabricApi = false;
});
await instances.update(pvp.id, (c) => {
  c.pendingFabricApi = false;
});

const mods = join(instances.gameDir(survival.id), 'mods');
mkdirSync(mods, { recursive: true });
for (const [file, meta] of [
  ['fabric-api-0.160.0+26.2.jar', { id: 'fabric-api', name: 'Fabric API', version: '0.160.0+26.2', depends: { minecraft: '~26.2' } }],
  ['sodium-fabric-0.9.2+mc26.2.jar', { id: 'sodium', name: 'Sodium', version: '0.9.2+mc26.2', depends: { minecraft: '~26.2' } }],
  ['lithium-fabric-0.25.3+mc26.2.jar', { id: 'lithium', name: 'Lithium', version: '0.25.3+mc26.2', depends: { minecraft: '~26.2' } }],
  ['iris-fabric-1.11.4+mc26.2.jar.disabled', { id: 'iris', name: 'Iris', version: '1.11.4+mc26.2', depends: { minecraft: '~26.2', sodium: '0.9.x' } }],
]) {
  writeFileSync(join(mods, file), jar({ schemaVersion: 1, ...meta }));
}

writeFileSync(join(root, 'settings.json'), JSON.stringify({ selectedInstanceId: survival.id }, null, 2));
console.log(`Seeded ${root}: instances ${survival.id} and ${pvp.id}`);
