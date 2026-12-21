"""Runs the scene benchmark (docs/overhaul/01-benchmark.md) on real client jars.

Starts the game the way the launcher does: the release jar through -Dfabric.addMods, plain Java, no
Gradle. Every launch gets a fresh game folder and a fresh copy of the benchmark world, so no run can
affect the next.

    python tools/perf/scene_bench.py prepare --chunky <Chunky jar>
    python tools/perf/scene_bench.py run --configs <file.json> --out <folder> --runs 5
    python tools/perf/scene_bench.py startup --configs <file.json> --out <folder> --runs 5

The configs file maps a name to {"client": jar or null, "mods": [jars], "backend": "opengl"|"vulkan",
"jvm": [flags], "options": {options.txt overrides}, "snowball": {config file: content}, "window":
[width, height] (needs "fullscreen": "false" in the options), "account": {"name", "uuid"} (offline; a real
UUID makes the game fetch that player's public skin)}. Relative paths are
looked up in the benchmark home (--home, outside the repository).
"""
import argparse
import ctypes
import gzip
import hashlib
import json
import os
import shutil
import subprocess
import sys
import time
import zipfile
from ctypes import wintypes
from dataclasses import dataclass
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
GRADLE = Path.home() / ".gradle"
LOADER = "0.19.5"


@dataclass
class Version:
    """What a launch needs to know about one Minecraft version. Its world lives in the benchmark home."""
    fabric_api: tuple
    data_version: str
    java: str
    world: str
    jvm: tuple = ()
    # Libraries Fabric's profile for this version replaces, and the file with its renamed class names.
    replaced: tuple = ()
    mappings: str = "intermediary-v2.tiny"
    arguments: tuple = ()
    # Legacy Fabric's Maven jar holds no modules, so its download has to be in the benchmark home.
    api_mod: str = ""


FABRIC = ("net.fabricmc.fabric-api", "fabric-api")
VERSIONS = {
    "26.2": Version((*FABRIC, "0.160.0+26.2"), "4903", "25", "world", ("--sun-misc-unsafe-memory-access=allow",)),
    "1.21.11": Version((*FABRIC, "0.141.6+1.21.11"), "4671", "21", "world-1.21.11"),
    "1.8.9": Version(None, "0", "21", "world-1.8.9",
                     replaced=("org.lwjgl.lwjgl", "2.9.4+legacyfabric.15"), mappings="legacy-intermediary-1-v2.tiny",
                     arguments=("--userProperties", "{}", "--userType", "legacy"),
                     api_mod="mods-1.8.9/legacy-fabric-api-1.13.5.jar"),
}
WORLD = "snowball-bench"
SCENES = "menu,terrain,entities,blockentities,particles,hud,inventory,flight"
LAUNCH_TIMEOUT = 3600
# What the 2.2.0 launcher passes on this PC (a quarter of 32 GB, at most 1 GB to start with).
LAUNCHER_JVM = ["-Xms1024M", "-Xmx7680M"]
# Video settings are vanilla's defaults unless the protocol needs a fixed value; each one is listed there.
OPTIONS = {
    "enableVsync": "false", "maxFps": "260", "fullscreen": "true", "exclusiveFullscreen": "true",
    "renderDistance": "12", "simulationDistance": "8", "inactivityFpsLimit": '"minimized"', "pauseOnLostFocus": "false",
    "onboardAccessibility": "false", "skipMultiplayerWarning": "true", "tutorialStep": "none", "joinedFirstServer": "true",
    "narrator": "0", "soundCategory_master": "0.0", "guiScale": "0", "realmsNotifications": "false",
}


def sha1(path):
    digest = hashlib.sha1()
    with open(path, "rb") as file:
        for block in iter(lambda: file.read(1 << 20), b""):
            digest.update(block)
    return digest.hexdigest()


def gradle_file(group, name, version, file_name, expected=None):
    for path in (GRADLE / "caches/modules-2/files-2.1" / group / name / version).glob("*/" + file_name):
        if expected is None or sha1(path) == expected:
            return path
    sys.exit(f"Not in the Gradle cache: {group}:{name}:{version} ({file_name}). Build the client for that version once.")


def allowed(rules):
    result = not rules
    for rule in rules:
        system = rule.get("os", {})
        if system.get("name", "windows") == "windows" and system.get("arch", "x86_64") == "x86_64" and "features" not in rule:
            result = rule["action"] == "allow"
    return result


class Install:
    """Where the game's files are: what Gradle already downloaded, each library checked against its SHA-1."""

    def __init__(self, minecraft):
        self.minecraft = minecraft
        self.version = VERSIONS[minecraft]
        self.options = {"version": self.version.data_version} | OPTIONS
        loom = GRADLE / f"caches/fabric-loom/{minecraft}"
        info = json.loads((loom / "mojang_minecraft_info.json").read_text("utf8"))
        loader = gradle_file("net.fabricmc", "fabric-loader", LOADER, f"fabric-loader-{LOADER}.jar")
        with zipfile.ZipFile(loader) as jar:
            loader_info = json.loads(jar.read("fabric-installer.json"))
        files = []
        # Versions before 1.13 ship their native libraries as jars the launcher unpacks.
        self.native_jars = []
        for library in loader_info["libraries"]["common"]:
            group, name, version = library["name"].split(":")
            files.append(gradle_file(group, name, version, f"{name}-{version}.jar", library["sha1"]))
        files.append(loader)
        for library in info["libraries"]:
            if not allowed(library.get("rules", [])):
                continue
            classifier = library.get("natives", {}).get("windows", "").replace("${arch}", "64")
            artifact = library["downloads"]["classifiers"][classifier] if classifier else library["downloads"]["artifact"]
            parts = artifact["path"].split("/")
            if self.version.replaced and library["name"].startswith(self.version.replaced[0] + ":"):
                group, new = self.version.replaced
                path = gradle_file(group, parts[-3], new, f"{parts[-3]}-{new}{'-' + classifier if classifier else ''}.jar")
            else:
                path = gradle_file(".".join(parts[:-3]), parts[-3], parts[-2], parts[-1], artifact["sha1"])
            if classifier:
                self.native_jars.append(path)
                continue
            # Fabric brings its own ASM; two versions on one class path would stop the loader.
            if parts[:3] == ["org", "ow2", "asm"]:
                continue
            files.append(path)
        files.append(loom / "minecraft-client.jar")
        mappings = loom / self.version.mappings
        if mappings.exists():
            # An obfuscated version: Fabric Loader renames the game's classes itself, from the mappings on its class path.
            files.append(self.intermediary(mappings))
        self.classpath = [str(path) for path in files]
        self.main = loader_info["mainClass"]["client"]
        self.assets = GRADLE / "caches/fabric-loom/assets"
        self.asset_index = f"{minecraft}-{info['assetIndex']['id']}"
        if self.version.fabric_api:
            group, name, number = self.version.fabric_api
            self.fabric_api = gradle_file(group, name, number, f"{name}-{number}.jar")
        self.java = self.find_java(self.version.java)

    @staticmethod
    def find_java(major):
        installed = Path(os.environ["ProgramFiles"]) / "Eclipse Adoptium"
        for path in [*(GRADLE / "jdks").glob(f"eclipse_adoptium-{major}-*/bin/java.exe"), *installed.glob(f"jdk-{major}.*/bin/java.exe")]:
            return path
        sys.exit(f"No Eclipse Adoptium JDK {major} found")

    @staticmethod
    def intermediary(tiny):
        """The jar a launcher would download: the mappings under the name Fabric Loader looks for."""
        jar = REPO / "client/build/scenebench" / f"intermediary-{tiny.parent.name}.zip"
        if not jar.exists():
            with zipfile.ZipFile(jar, "w", zipfile.ZIP_DEFLATED) as archive:
                archive.write(tiny, "mappings/mappings.tiny")
        return jar


class LastInput(ctypes.Structure):
    _fields_ = [("size", wintypes.UINT), ("time", wintypes.DWORD)]


def idle_seconds():
    """Seconds since anyone touched the mouse or keyboard."""
    info = LastInput(ctypes.sizeof(LastInput), 0)
    ctypes.windll.user32.GetLastInputInfo(ctypes.byref(info))
    return ((ctypes.windll.kernel32.GetTickCount() - info.time) & 0xFFFFFFFF) / 1000


def cpu_times():
    idle, kernel, user = wintypes.FILETIME(), wintypes.FILETIME(), wintypes.FILETIME()
    ctypes.windll.kernel32.GetSystemTimes(ctypes.byref(idle), ctypes.byref(kernel), ctypes.byref(user))
    return [t.dwHighDateTime << 32 | t.dwLowDateTime for t in (idle, kernel, user)]


def machine_load(seconds=3):
    """Share of all CPU time in use, as a check that nothing else is running."""
    before = cpu_times()
    time.sleep(seconds)
    idle, kernel, user = (b - a for a, b in zip(before, cpu_times()))
    return 1 - idle / (kernel + user)


def drop_from_file_cache(path):
    """Opening a file unbuffered makes Windows drop its cached pages, so the next read comes from the disk."""
    create = ctypes.windll.kernel32.CreateFileW
    create.restype = wintypes.HANDLE
    create.argtypes = [wintypes.LPCWSTR, wintypes.DWORD, wintypes.DWORD, wintypes.LPVOID, wintypes.DWORD, wintypes.DWORD, wintypes.HANDLE]
    handle = create(str(path), 0x80000000, 7, None, 3, 0x20000000, None)
    if handle not in (None, wintypes.HANDLE(-1).value):
        ctypes.windll.kernel32.CloseHandle(wintypes.HANDLE(handle))


def launch(install, home, config, properties, world=None, cold=False, timeout=LAUNCH_TIMEOUT):
    """One launch, from an empty game folder to the process ending. Returns the folder and what was measured outside."""
    game = home / "game"
    if game.exists():
        shutil.rmtree(game)
    (game / "mods").mkdir(parents=True)
    out = game / "bench"
    mods = [install.fabric_api if install.version.fabric_api else home / install.version.api_mod] + [home / m for m in config.get("mods", [])]
    for mod in mods:
        shutil.copy2(mod, game / "mods")
    options = install.options | config.get("options", {})
    (game / "options.txt").write_text("".join(f"{k}:{v}\n" for k, v in options.items()), "utf8")
    for name, content in config.get("snowball", {}).items():
        target = game / "config/snowballclient" / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(content), "utf8")
    if world:
        with zipfile.ZipFile(world) as archive:
            archive.extractall(game / "saves")
    harness = max((REPO / "client/build/scenebench").glob(f"snowball-scenebench-*+{install.minecraft}.jar"), key=lambda p: p.stat().st_mtime)
    added = [str(harness)] + ([str(home / config["client"])] if config.get("client") else [])
    natives = home / "natives"
    width, height = config.get("window", (1920, 1080))
    command = [str(install.java), *config.get("jvm", LAUNCHER_JVM),
               *install.version.jvm, "--enable-native-access=ALL-UNNAMED",
               f"-Djava.library.path={natives / 'java'}", f"-Djna.tmpdir={natives / 'jna'}",
               f"-Dorg.lwjgl.system.SharedLibraryExtractPath={natives / 'lwjgl'}", f"-Dio.netty.native.workdir={natives / 'netty'}",
               "-Dminecraft.launcher.brand=snowball-bench", "-Dminecraft.launcher.version=1",
               "-Xlog:gc,safepoint:file=gc.log:uptime", "-Dfabric.addMods=" + os.pathsep.join(added),
               f"-Dsnowball.scenes.out={out}", *[f"-Dsnowball.scenes{'.' + k if k else ''}={v}" for k, v in properties.items()],
               "-cp", os.pathsep.join(install.classpath), install.main,
               "--username", config.get("account", {}).get("name", "SnowballBench"), "--version", install.minecraft, "--gameDir", str(game), "--assetsDir", str(install.assets),
               "--assetIndex", install.asset_index, "--uuid", config.get("account", {}).get("uuid", "0" * 31 + "1"), "--accessToken", "0", "--versionType", "release",
               "--width", str(width), "--height", str(height), *install.version.arguments]
    if config.get("backend"):
        command += ["--graphicsBackend", config["backend"]]
    for folder in ("java", "jna", "lwjgl", "netty"):
        (natives / folder).mkdir(parents=True, exist_ok=True)
    for path in install.native_jars:
        with zipfile.ZipFile(path) as archive:
            archive.extractall(natives / "java", [name for name in archive.namelist() if name.endswith(".dll")])
    load = machine_load()
    if cold:
        cached = [*install.classpath, *added, *(game / "mods").iterdir(), *(p for p in install.java.parents[1].rglob("*") if p.is_file()),
                  *(p for p in natives.rglob("*") if p.is_file()), *(p for p in install.assets.rglob("*") if p.is_file())]
        for path in cached:
            drop_from_file_cache(path)
    started = time.time()
    with open(game / "stdout.log", "wb") as log:
        process = subprocess.Popen(command, cwd=game, stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
        touched = False
        while process.poll() is None:
            # An input after the launch means somebody used the computer during the run.
            touched |= idle_seconds() < time.time() - started - 1
            if time.time() - started > timeout:
                process.kill()
                sys.exit(f"The game did not finish in {timeout} s; see {game / 'logs/latest.log'}")
            time.sleep(0.5)
    outside = {"process_start_ms": int(started * 1000), "cold": cold, "cpu_load_before": round(load, 3), "input_during_run": touched,
               "exit_code": process.returncode, "wall_seconds": round(time.time() - started, 1),
               "command": [part.replace(str(Path.home()), "~") for part in command if os.pathsep not in part or part.startswith("-D")]}
    return game, outside


def collect(install, game, outside, config, name, target):
    """Moves one launch's results into the results folder, with everything needed to judge and repeat it."""
    bench = game / "bench"
    if not (bench / "run.json").exists():
        sys.exit(f"{name}: no result was written; see {game / 'logs/latest.log'}")
    result = json.loads((bench / "run.json").read_text("utf8"))
    result["jvm_args"] = [a.replace(str(Path.home()), "~") for a in outside.pop("command")]
    result |= outside | {"config": name, "minecraft": install.minecraft, "options": install.options | config.get("options", {}), "mod_files": {p.name: sha1(p) for p in sorted((game / "mods").iterdir())}}
    log = (game / "logs/latest.log").read_text("utf8", "replace").replace(str(Path.home()), "~").replace(Path.home().as_posix(), "~")
    result["log_warnings"] = sum("/WARN]" in line for line in log.splitlines())
    result["log_errors"] = sum("/ERROR]" in line or "/FATAL]" in line for line in log.splitlines())
    target.mkdir(parents=True, exist_ok=True)
    (target / "run.json").write_text(json.dumps(result, indent=1), "utf8")
    for csv in bench.glob("*.csv"):
        # mtime=0: the same data always gives the same file.
        (target / (csv.name + ".gz")).write_bytes(gzip.compress(csv.read_bytes(), 9, mtime=0))
    (target / "latest.log.gz").write_bytes(gzip.compress(log.encode(), 9, mtime=0))
    if (game / "gc.log").exists():
        (target / "gc.log.gz").write_bytes(gzip.compress((game / "gc.log").read_bytes(), 9, mtime=0))
    if (bench / "screenshots").exists():
        shutil.copytree(bench / "screenshots", target / "screenshots", dirs_exist_ok=True)
    return result


def prepare(install, home, args):
    config = {"client": None, "mods": [args.chunky] if args.chunky else []}
    game, outside = launch(install, home, config, {"": "prepare"}, timeout=3 * LAUNCH_TIMEOUT)
    result = json.loads((game / "bench/run.json").read_text("utf8"))
    if "error" in result or outside["exit_code"] != 0:
        sys.exit(f"Preparing the world failed: {result.get('error', outside)}")
    world = home / f"{install.version.world}.zip"
    with zipfile.ZipFile(world, "w", zipfile.ZIP_DEFLATED, compresslevel=1) as archive:
        for path in sorted((game / "saves" / WORLD).rglob("*")):
            if path.is_file() and path.name != "session.lock":
                archive.write(path, path.relative_to(game / "saves"))
    digest = hashlib.sha256(world.read_bytes()).hexdigest()
    (home / f"{install.version.world}.sha256").write_text(digest, "utf8")
    print(f"World ready: {world} ({world.stat().st_size >> 20} MB), SHA-256 {digest}")


def measure(install, home, args, startup):
    configs = json.loads(Path(args.configs).read_text("utf8"))
    names = args.only.split(",") if args.only else list(configs)
    out = Path(args.out).resolve()
    for run in range(args.first, args.first + args.runs):
        # Interleaved, and every other round reversed, so a slow drift of the machine hits every configuration alike.
        for name in names if run % 2 else reversed(names):
            for cold in (True, False) if startup else (False,):
                target = out / name / (f"{'cold' if cold else 'warm'}{run}" if startup else f"run{run}")
                if (target / "run.json").exists():
                    continue
                if startup:
                    properties, world = {"": "startup" if cold else "startup,reload"}, None
                else:
                    properties, world = {"": args.scenes, "rd": args.rd, "warmup": args.warmup, "settle": args.settle, "measure": args.measure,
                                         "screenshots": str(args.screenshots).lower()}, home / f"{install.version.world}.zip"
                game, outside = launch(install, home, configs[name], properties, world, cold)
                result = collect(install, game, outside, configs[name], name, target)
                note = "".join([" INPUT" if result["input_during_run"] else "", f" ERROR {result['error']}" if "error" in result else "",
                                " UNFOCUSED" if any(s["unfocused_frames"] for s in result["scenes"]) else ""])
                fps = " ".join(f"{s['scene']}{s['render_distance'] or ''}={s['frames'] / s['seconds']:.0f}" for s in result["scenes"])
                print(f"{time.strftime('%H:%M:%S')} {target.relative_to(out)}: title {result.get('title_ms', 0) - result['process_start_ms']} ms, "
                      f"{fps}, load before {result['cpu_load_before']:.0%}{note}", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--home", default=str(REPO.parent / "snowball-bench"), help="working folder, outside the repository")
    parser.add_argument("--minecraft", default="26.2", choices=VERSIONS)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("prepare").add_argument("--chunky", help="Chunky jar, relative to the benchmark home; not for 1.8.9")
    for command in ("run", "startup"):
        sub = commands.add_parser(command)
        sub.add_argument("--configs", required=True)
        sub.add_argument("--out", required=True)
        sub.add_argument("--runs", type=int, default=5)
        sub.add_argument("--first", type=int, default=1, help="number of the first run, to add to earlier ones")
        sub.add_argument("--only", help="configurations to run, comma separated")
        if command == "run":
            sub.add_argument("--scenes", default=SCENES)
            sub.add_argument("--rd", default="12", help="render distances, comma separated")
            sub.add_argument("--warmup", type=float, default=60)
            sub.add_argument("--settle", type=float, default=10)
            sub.add_argument("--measure", type=float, default=20)
            sub.add_argument("--screenshots", action="store_true")
    args = parser.parse_args()
    home = Path(args.home).resolve()
    home.mkdir(parents=True, exist_ok=True)
    install = Install(args.minecraft)
    if args.command == "prepare":
        prepare(install, home, args)
    else:
        measure(install, home, args, args.command == "startup")


if __name__ == "__main__":
    main()
