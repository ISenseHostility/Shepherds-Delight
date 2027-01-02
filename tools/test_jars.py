#!/usr/bin/env python3
"""Tests the finished jars on real servers, with the newest Farmer's Delight for each of them, and then with Serene Seasons too.

    python3 tools/test_jars.py --accept-eula                       every jar, on the oldest and the newest Minecraft it's for
    python3 tools/test_jars.py --accept-eula --only 26.4.1-fabric  a part, --list shows the names
    python3 tools/test_jars.py --accept-eula --previous <folder>   makes each world with the jars of an older release first

The jars come from build/release. ./build-all.sh puts those for 26.x there. Copy the ones from the 1.21.1 and 1.20.1 branches
next to them, or name more folders with --jars. It needs Java 17, 21 and 25 in /usr/lib/jvm (or JAVA_17_HOME and so on), and
internet to download the servers. Everything it downloads and makes stays in build/test_jars.

--accept-eula means that you agree to the Minecraft EULA (https://aka.ms/MinecraftEULA) for these servers.
"""
import argparse
import concurrent.futures
import json
import os
import re
import shutil
import socket
import struct
import subprocess
import sys
import threading
import time
import urllib.parse
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build" / "test_jars"
MOD = "shepherdsdelight"
# The name of the jar for each Minecraft version these tests run on
LABELS = {"1.20.1": "1.20.1", "1.21.1": "1.21.1", "26.1": "26.1.x", "26.1.2": "26.1.x", "26.2": "26.2", "26.3": "26.3",
          "26.4": "26.4.x", "26.4.1": "26.4.x"}
# Every kind of server: Minecraft version, loader of the jar, and what it runs on if that's something else
TARGETS = {f"{mc}-{loader}": (mc, loader, loader) for mc in LABELS for loader in ("fabric", "forge", "neoforge")
           if (mc, loader) != ("1.20.1", "neoforge")}
TARGETS["1.20.1-neoforge"] = ("1.20.1", "forge", "neoforge")  # NeoForge for 1.20.1 runs the Forge jar

# Every item of the mod, in the order of the creative tab
FOODS = ["weather_rack", "sun_dried_tomatoes", "jerky", "raindrop_cake", "berry_snow_cone", "thunder_steak", "zapped_potato",
         "four_skies_pie", "four_skies_pie_slice", "dried_fish", "frosted_apple", "thunder_toast", "weathervane"]
Y = -60  # The first free layer of a flat world

print_lock = threading.Lock()
port_lock = threading.Lock()
used_ports = set()
download_lock = threading.Lock()


def free_port():
    """A port for a server, with a free one after it for its console."""
    with port_lock:
        for port in range(25600 + os.getpid() % 2000 * 10, 65000, 2):
            if port in used_ports:
                continue
            try:
                for i in range(2):
                    with socket.socket() as test:
                        test.bind(("127.0.0.1", port + i))
            except OSError:
                continue
            used_ports.add(port)
            return port
    raise RuntimeError("No free port")


def number(mc):
    return tuple(int(part) for part in mc.split("."))


# --- Downloads ---

def fetch(url):
    """Tries again after a while if a server is too busy."""
    for attempt in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "test-jars"}), timeout=120) as answer:
                return answer.read()
        except OSError as error:
            if attempt == 4 or getattr(error, "code", 0) in (400, 401, 403, 404):
                raise RuntimeError(f"{url}: {error}") from error
            time.sleep(60 if getattr(error, "code", 0) == 429 else 10)


def fetch_json(url):
    return json.loads(fetch(url))


def download(url):
    path = WORK / "downloads" / urllib.parse.unquote(url.rsplit("/", 1)[1])
    with download_lock:
        if not path.exists():
            path.parent.mkdir(parents=True, exist_ok=True)
            part = path.with_name(path.name + ".part")
            part.write_bytes(fetch(url))
            part.rename(path)
    return path


def modrinth(project, mc, loader):
    """The newest version of a mod, or None if it doesn't exist for this Minecraft version and loader."""
    query = urllib.parse.urlencode({"game_versions": json.dumps([mc]), "loaders": json.dumps([loader])})
    versions = fetch_json(f"https://api.modrinth.com/v2/project/{project}/version?{query}")
    if not versions:
        return None
    newest = max(versions, key=lambda version: version["date_published"])
    file = next((file for file in newest["files"] if file["primary"]), newest["files"][0])
    return download(file["url"])


def newest_loader(mc, platform):
    if platform == "forge":
        promos = fetch_json("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")["promos"]
        return promos[f"{mc}-latest"]
    if mc == "1.20.1":
        versions = fetch_json("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/forge")["versions"]
        return max((v.split("-", 1)[1] for v in versions if v.startswith("1.20.1-47.1.")), key=number)
    versions = fetch_json("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")["versions"]
    parts = number(mc)
    prefix = f"{parts[1]}.{parts[2]}." if parts[0] == 1 else ".".join(map(str, (parts + (0,))[:3])) + "."
    return max((v for v in versions if v.startswith(prefix)), key=lambda v: number(v.split("-")[0]))


def java_home(mc):
    version = 17 if mc == "1.20.1" else 21 if mc == "1.21.1" else 25
    if home := os.environ.get(f"JAVA_{version}_HOME"):
        return Path(home)
    for home in sorted(Path("/usr/lib/jvm").glob(f"java-{version}-*")):
        if (home / "bin" / "java").exists():
            return home
    raise RuntimeError(f"Java {version} not found. Set JAVA_{version}_HOME")


def install(folder, mc, platform, java):
    """Puts a server in the folder and returns the command that starts it."""
    memory = ["-Xmx1500M"]
    if platform == "fabric":
        loader = next(v["version"] for v in fetch_json("https://meta.fabricmc.net/v2/versions/loader") if v["stable"])
        installer = next(v["version"] for v in fetch_json("https://meta.fabricmc.net/v2/versions/installer") if v["stable"])
        jar = folder / "server.jar"
        jar.write_bytes(fetch(f"https://meta.fabricmc.net/v2/versions/loader/{mc}/{loader}/{installer}/server/jar"))
        return f"Fabric Loader {loader}", [java, *memory, "-jar", jar.name, "nogui"]

    version = newest_loader(mc, platform)
    if platform == "forge":
        base, name = "https://maven.minecraftforge.net/net/minecraftforge/forge", f"{mc}-{version}"
    elif mc == "1.20.1":
        base, name = "https://maven.neoforged.net/releases/net/neoforged/forge", f"{mc}-{version}"
    else:
        base, name = "https://maven.neoforged.net/releases/net/neoforged/neoforge", version
    artifact = base.rsplit("/", 1)[1]
    installer = download(f"{base}/{name}/{artifact}-{name}-installer.jar")
    for attempt in range(5):
        with open(folder / "install.log", "wb") as log:
            result = subprocess.run([java, "-jar", installer, "--installServer", "."], cwd=folder, stdout=log, stderr=subprocess.STDOUT)
        if result.returncode == 0:
            break
        if attempt == 4:
            raise RuntimeError(f"The installer failed, see {folder / 'install.log'}")
        time.sleep(60)
    if arguments := list(folder.glob("libraries/**/unix_args.txt")):
        return f"{platform} {version}", [java, *memory, f"@{arguments[0].relative_to(folder)}", "nogui"]
    jar = next(folder.glob(f"{artifact}-*-shim.jar"), None) or next(folder.glob(f"{artifact}-*.jar"))
    return f"{platform} {version}", [java, *memory, "-jar", jar.name, "nogui"]


# --- The server ---

class Server:
    """A running server. Its console is reached over RCON, because that gives the answer to each command."""

    def __init__(self, folder, command, java, port):
        self.folder, self.command, self.port = folder, command, port
        self.environment = {**os.environ, "JAVA_HOME": str(java)}
        self.process = self.socket = None

    def start(self):
        self.log = open(self.folder / "console.log", "ab")
        self.process = subprocess.Popen(self.command, cwd=self.folder, env=self.environment, stdin=subprocess.PIPE, stdout=self.log,
                                        stderr=subprocess.STDOUT)
        deadline = time.time() + 900
        while True:
            if self.process.poll() is not None:
                raise RuntimeError(f"The server stopped by itself, see {self.folder / 'console.log'}")
            if time.time() > deadline:
                raise RuntimeError(f"The server didn't start in 15 minutes, see {self.folder / 'console.log'}")
            try:
                self.socket = socket.create_connection(("127.0.0.1", self.port + 1), timeout=5)
                self.socket.settimeout(600)
                self.send(3, "test")
                return
            except OSError:
                time.sleep(1)

    def send(self, kind, text):
        body = struct.pack("<ii", 1, kind) + text.encode() + b"\0\0"
        self.socket.sendall(struct.pack("<i", len(body)) + body)
        data = self.read(struct.unpack("<i", self.read(4))[0])
        return data[8:-2].decode("utf-8", "replace")

    def read(self, count):
        data = b""
        while len(data) < count:
            chunk = self.socket.recv(count - len(data))
            if not chunk:
                raise ConnectionError("The server closed the console")
            data += chunk
        return data

    def run(self, command):
        return self.send(2, command)

    def stop(self):
        if self.process and self.process.poll() is None:
            try:
                self.run("save-all flush")
                self.run("stop")
            except OSError:
                pass
            try:
                self.process.wait(120)
            except subprocess.TimeoutExpired:
                self.process.kill()
                self.process.wait()
        if self.socket:
            self.socket.close()
        self.log.close()


# --- The checks ---

class Failure(Exception):
    pass


class Test:
    def __init__(self, name, options):
        self.name = name
        self.mc, self.loader, self.platform = TARGETS[name]
        self.options = options
        self.port = free_port()
        self.old = self.mc == "1.20.1"
        self.folder = WORK / "servers" / name
        self.failures, self.passed = [], 0

    def say(self, text):
        with print_lock:
            print(f"[{self.name}] {text}", flush=True)

    def check(self, what, fine, detail=""):
        self.say(f"{'ok' if fine else 'FAILED'}  {what}" + ("" if fine else f": {detail}"))
        if fine:
            self.passed += 1
        else:
            self.failures.append(what)

    def jar(self, folders):
        pattern = f"{MOD}-{self.loader}-{LABELS[self.mc]}-*.jar"
        jars = [jar for folder in folders for jar in Path(folder).glob(pattern) if not jar.stem.endswith("-sources")]
        if len(jars) != 1:
            raise RuntimeError(f"Expected one {pattern}, found {len(jars)}")
        with zipfile.ZipFile(jars[0]) as archive:
            tests = [name for name in archive.namelist() if "gametest" in name.lower() or "test_instance" in name]
            names = json.loads(archive.read(f"assets/{MOD}/lang/en_us.json"))
        self.check("the jar has no tests in it", not tests, tests)
        # An older release has fewer foods
        self.foods = [food for food in FOODS if {f"item.{MOD}.{food}", f"block.{MOD}.{food}"} & names.keys()]
        return jars[0]

    # Commands

    def run(self, command):
        return self.server.run(command)

    def must(self, command, expected):
        answer = self.run(command)
        if not re.search(expected, answer):
            raise Failure(f"/{command} answered {answer!r}")
        return answer

    def item(self, name, count=1):
        name = name if ":" in name else f"{MOD}:{name}"
        return f'{{id:"{name}",Count:{count}b}}' if self.old else f'{{id:"{name}",count:{count}}}'

    def rack(self, x, z, *food):
        slots = ",".join(f"{{Slot:{i}b,Item:{self.item(name)}}}" for i, name in enumerate(food))
        self.must(f"setblock {x} {Y} {z} {MOD}:weather_rack{{Slots:[{slots}]}}", "Changed the block")

    def slots(self, x, z):
        return self.run(f"data get block {x} {Y} {z} Slots")

    def food(self, x, z):
        return re.findall(r'id: "([^"]+)"', self.slots(x, z))

    def expect(self, what, x, z, *food, ticks=0):
        """Waits until the rack holds this food. After the ticks it needs, it gets a lot of extra time on a slow machine."""
        food = [name if ":" in name else f"{MOD}:{name}" for name in food]
        self.pass_time(ticks)
        deadline = time.time() + 120 + ticks / 20
        while (found := self.food(x, z)) != food and time.time() < deadline:
            time.sleep(1)
        self.check(what, found == food, f"the rack holds {found}")

    def game_time(self):
        return int(re.search(r"(\d+)", self.run("time query gametime").replace("minecraft:", ""))[1])

    def pass_time(self, ticks):
        """Waits for this many ticks. Since 1.20.3 the game can run them faster."""
        if not ticks:
            return
        end = self.game_time() + ticks
        if not self.old:
            self.run(f"tick sprint {ticks}")
        deadline = time.time() + 300 + ticks / 5
        while self.game_time() < end:
            if time.time() > deadline:
                raise Failure(f"{ticks} ticks took too long")
            time.sleep(0.5)

    def rule(self, old, new, value):
        """26.x has other names for the game rules."""
        for name in (old, new):
            if re.search("is now set to", self.run(f"gamerule {name} {value}")):
                return
        raise Failure(f"No game rule {old} or {new}")

    # The tests

    def prepare(self):
        shutil.rmtree(self.folder, ignore_errors=True)
        (self.folder / "mods").mkdir(parents=True)
        java = java_home(self.mc)
        version, command = install(self.folder, self.mc, self.platform, java / "bin" / "java")
        used = [version]
        found = [modrinth("fabric-api", self.mc, "fabric"), modrinth("farmers-delight-refabricated", self.mc, "fabric")] \
            if self.loader == "fabric" else [modrinth("farmers-delight", self.mc, self.loader)]
        for mod in found:
            if mod:
                shutil.copy(mod, self.folder / "mods")
                used.append(mod.name)
        self.farmers_delight = found[-1] is not None
        self.say("runs with " + ", ".join(used))
        (self.folder / "eula.txt").write_text("eula=true\n")
        (self.folder / "server.properties").write_text(
            f"online-mode=false\nlevel-type=minecraft\\:flat\nserver-port={self.port}\nserver-ip=127.0.0.1\nenable-rcon=true\n"
            f"rcon.port={self.port + 1}\nrcon.password=test\nspawn-protection=0\nview-distance=4\nsimulation-distance=4\n"
            "white-list=false\ndifficulty=peaceful\nmax-tick-time=-1\ngenerate-structures=false\nsync-chunk-writes=false\n"
            + ("pause-when-empty-seconds=-1\n" if number(self.mc)[0] >= 26 else ""))
        self.datapack()
        self.server = Server(self.folder, command, java, self.port)

    def datapack(self):
        """The wet sponge recipe from "For modpacks" in the README."""
        pack = self.folder / "world" / "datapacks" / "sponge"
        recipe = pack / "data" / "test" / ("recipes" if self.old else "recipe") / "sponge.json"
        recipe.parent.mkdir(parents=True)
        new = number(self.mc)[0] >= 26
        recipe.write_text(json.dumps({
            "type": f"{MOD}:weathering", "weather": "sun",
            "ingredient": "minecraft:wet_sponge" if new else {"item": "minecraft:wet_sponge"},
            "result": {"item" if self.old else "id": "minecraft:sponge"}, "time": 600}))
        meta = {"description": "Test", "pack_format": 15 if self.old else 48}
        if new:
            meta = {"description": "Test", "min_format": 101, "max_format": 999}
        (pack / "pack.mcmeta").write_text(json.dumps({"pack": meta}))

    def weather(self, kind):
        self.must(f"weather {kind}", "(?i)weather|rain|clear")

    def build(self):
        self.must("forceload add -32 -32 47 47", "(?i)force")
        for old, new in (("doDaylightCycle", "minecraft:advance_time"), ("doWeatherCycle", "minecraft:advance_weather")):
            self.rule(old, new, "false")
        self.must("time set 6000", "(?i)set")
        self.weather("clear")
        # Chunks that were just made need a moment before their blocks are there and the light is right
        deadline = time.time() + 120
        while "passed" not in self.run(f"execute if block 40 {Y - 1} 40 grass_block").lower() and time.time() < deadline:
            time.sleep(1)
        self.pass_time(100)

    def sun_rain_and_snow(self):
        self.must(f"fillbiome 16 {Y - 1} 16 32 {Y + 8} 32 minecraft:snowy_plains", "(?i)biome")
        sun = ["minecraft:kelp", "minecraft:beef"]
        dried = ["minecraft:dried_kelp", "jerky"]
        if self.farmers_delight:
            sun.append("farmersdelight:tomato")
            dried.append("sun_dried_tomatoes")
        sun.append("minecraft:cod")
        dried.append("dried_fish")
        self.rack(0, 0, *sun)
        self.rack(3, 0, "minecraft:wet_sponge")
        self.rack(20, 20, "minecraft:sweet_berries", "minecraft:glow_berries", "minecraft:apple")
        self.hoppers()
        self.expect("a wet sponge dries with the recipe from the README", 3, 0, "minecraft:sponge", ticks=640)
        self.expect("kelp, beef, tomatoes and cod dry in the sun", 0, 0, *dried, ticks=1840)
        self.hoppers_done()
        self.weather("rain")
        self.expect("dried kelp becomes a Raindrop Cake in the rain", 0, 0, "raindrop_cake", *dried[1:], ticks=1500)
        self.expect("berries become snow cones and an apple freezes in a snowy biome", 20, 20, "berry_snow_cone", "berry_snow_cone", "frosted_apple")
        self.weather("clear")

    def hoppers(self):
        """One rack between two hoppers, and one next to a comparator."""
        self.rack(12, -10)
        self.must(f"setblock 12 {Y - 1} -10 hopper", "Changed")
        self.must(f"setblock 11 {Y} -10 hopper[facing=east]{{Items:[{{Slot:0b,{self.item('minecraft:kelp', 6)[1:]}]}}", "Changed")
        self.rack(16, -10, "minecraft:kelp", "minecraft:kelp", "minecraft:beef")
        self.must(f"setblock 17 {Y} -10 comparator[facing=west]", "Changed")
        self.expect("a hopper puts four pieces on a rack", 12, -10, *["minecraft:kelp"] * 4, ticks=100)

    def hoppers_done(self):
        """Six pieces of kelp don't fit at once, so the last two dry after the first four."""
        self.pass_time(300)
        self.expect("the rack is empty after the hopper took everything", 12, -10)
        items = self.run(f"data get block 12 {Y - 1} -10 Items")
        self.check("a hopper takes all the food that's done", re.search(r"minecraft:dried_kelp", items) is not None
                   and re.search(r"(?i)count: 6", items) is not None and '"minecraft:kelp"' not in items, items)
        signal = self.run(f"data get block 17 {Y} -10 OutputSignal")
        self.check("a comparator counts the food that's done", signal.rstrip().endswith(": 3"), signal)

    def lightning(self):
        food = ["minecraft:beef", "minecraft:potato", "minecraft:bread"]
        cooked = ["thunder_steak", "zapped_potato", "thunder_toast"]
        for x in (-20 + 4, -20 - 5):
            self.rack(x, 0, *food)
        self.rack(-20, 3, *food)
        self.must(f"setblock -20 {Y + 2} 3 glass", "Changed")
        self.must(f"summon lightning_bolt -19.5 {Y} 0.5", "(?i)summoned")
        self.expect("a bolt cooks beef, potatoes and bread 4 blocks away", -16, 0, *cooked)
        self.expect("a bolt cooks them under glass too", -20, 3, *cooked)
        self.pass_time(40)
        self.check("a bolt doesn't cook anything 5 blocks away", self.food(-25, 0) == food, self.food(-25, 0))

    def the_end(self):
        end = "execute in minecraft:the_end run"
        self.must(f"{end} forceload add 100 100", "(?i)force")
        furnace = ",".join(f'{{Slot:{i}b,{self.item(name)[1:]}' for i, name in enumerate(("minecraft:beef", "minecraft:coal")))
        for x, block in ((100, f"{MOD}:weather_rack{{Slots:[{{Slot:0b,Item:{self.item('minecraft:kelp')}}}]}}"), (102, f"furnace{{CookTimeTotal:200s,cooking_total_time:200s,Items:[{furnace}]}}")):
            deadline = time.time() + 120
            while "Changed" not in (answer := self.run(f"{end} setblock {x} 80 100 {block}")):
                if time.time() > deadline:
                    raise Failure(f"Can't build in the End: {answer}")
                time.sleep(1)
        # The furnace proves that time passes in this part of the End
        deadline = time.time() + 120
        while "cooked_beef" not in self.run(f"{end} data get block 102 80 100 Items"):
            if time.time() > deadline:
                raise Failure("Nothing happens in the End")
            self.pass_time(100)
        self.pass_time(1500)
        self.must(f"{end} setblock 102 79 101 stone", "Changed")
        self.must(f"{end} setblock 102 80 101 {MOD}:weathervane", "Changed")
        self.pass_time(60)
        self.must(f"execute in minecraft:the_end if block 102 80 101 {MOD}:weathervane[forecast=none]", "(?i)passed")
        answer = self.run(f"{end} data get block 100 80 100 Slots")
        self.check("nothing dries in the End, where there's no sun", re.findall(r'id: "([^"]+)"', answer) == ["minecraft:kelp"], answer)

    def vane(self, x, z):
        """What a weathervane shows."""
        for forecast in ("none", "sun", "rain", "snow", "lightning", "red"):
            if "passed" in self.run(f"execute if block {x} {Y} {z} {MOD}:weathervane[forecast={forecast}]").lower():
                return forecast
        return None

    def shows(self, what, x, z, forecast):
        deadline = time.time() + 120
        while (found := self.vane(x, z)) != forecast and time.time() < deadline:
            time.sleep(0.5)
        self.check(what, found == forecast, f"it shows {found}")

    def weathervanes(self):
        for x, z in ((6, -10), (24, 20)):
            self.must(f"setblock {x} {Y} {z} {MOD}:weathervane", "Changed")
        self.shows("a weathervane shows the sun on a dry day", 6, -10, "sun")
        self.weather("rain")
        self.shows("a weathervane shows the rain", 6, -10, "rain")
        self.shows("a weathervane shows the snow in a snowy biome", 24, 20, "snow")
        self.weather("thunder")
        self.shows("a weathervane shows the thunder", 6, -10, "lightning")
        self.weather("clear")
        self.must("time set 13000", "(?i)set")
        self.shows("a weathervane turns red in the evening before a dry day", 6, -10, "red")
        self.must("time set 6000", "(?i)set")
        rule = lambda value: self.rule("doWeatherCycle", "minecraft:advance_weather", value)  # noqa: E731
        rule("true")
        self.weather("clear 5500")  # A thunderstorm follows right after
        self.shows("a weathervane sees a storm before it's there", 6, -10, "lightning")
        self.weather("rain 5500")
        self.shows("a weathervane sees the end of the rain", 6, -10, "sun")
        rule("false")
        self.weather("clear")
        self.must(f"setblock 6 {Y + 1} -10 stone", "Changed")
        self.shows("a weathervane shows nothing under a roof", 6, -10, "none")
        self.must(f"setblock 6 {Y + 1} -10 air", "Changed")
        self.must(f"setblock 6 {Y - 1} -10 air", "Changed")
        self.pass_time(5)
        answer = self.run(f"execute if block 6 {Y} -10 air")
        self.check("a weathervane falls when the block below it goes", "passed" in answer.lower(), answer)

    def drops(self, x):
        self.pass_time(5)
        # Forge's console never answers a command that says nothing, so this first asks whether there's anything
        near = "@e[type=item,distance=..3,limit=1]"
        if "passed" not in self.run(f"execute positioned {x} {Y} 10 if entity {near}").lower():
            return []
        return re.findall(r'"([^"]+)"', self.run(f"execute positioned {x} {Y} 10 run data get entity {near.replace('distance', 'sort=nearest,distance')} Item.id"))

    def pies(self):
        for x, bites in ((0, 0), (8, 1)):
            self.must(f"setblock {x} {Y} 10 {MOD}:four_skies_pie[bites={bites}]", "Changed")
            self.must(f"setblock {x} {Y} 10 air destroy", "Changed")
        whole, cut = self.drops(0), self.drops(8)
        self.check("a whole pie drops itself", whole == [f"{MOD}:four_skies_pie"], whole)
        self.check("a pie with a slice gone drops nothing", cut == [], cut)

    def add_seasons(self):
        """Installs Serene Seasons, for when the server starts again."""
        mods = [modrinth(name, self.mc, self.loader) for name in ("serene-seasons", "glitchcore")]
        if None in mods or self.name == "1.20.1-neoforge":  # Serene Seasons needs Forge 47.3, and this NeoForge is a fork of 47.1
            self.say("skips the seasons: there's no Serene Seasons for it")
            return False
        for mod in mods:
            shutil.copy(mod, self.folder / "mods")
        self.say("adds " + ", ".join(mod.name for mod in mods))
        return True

    def seasons(self):
        """Serene Seasons changes what falls from the sky, but not what the biome says about it."""
        for x, biome in ((-32, "jungle"), (32, "desert")):
            self.must(f"fillbiome {x} {Y - 1} 16 {x + 15} {Y + 8} 32 minecraft:{biome}", "(?i)biome")
        food = ["minecraft:dried_kelp", "minecraft:kelp", "minecraft:sweet_berries"]
        rained, dried, snowed = ["raindrop_cake", *food[1:]], [food[0], food[0], food[2]], [*food[:2], "berry_snow_cone"]
        self.weather("rain")
        for season, places in (
            ("mid_winter", [("it snows on plains in winter", 8, -8, snowed)]),
            ("late_summer", [("it rains on plains in summer", 0, -8, rained), ("the sun shines in a jungle in the dry season", -24, 24, dried)]),
            ("early_spring", [("it rains in a desert in the wet season", 40, 24, rained)]),
        ):
            self.must(f"season set {season}", "(?i)season")
            if season == "mid_winter":
                self.must(f"setblock 10 {Y} -8 {MOD}:weathervane", "Changed")
                self.shows("a weathervane knows that it snows on plains in winter", 10, -8, "snow")
            if season == "late_summer":
                self.shows("a weathervane knows that it rains on plains in summer", 10, -8, "rain")
            for _, x, z, _ in places:
                self.rack(x, z, *food)
            self.pass_time(1500)
            for what, x, z, expected in places:
                self.expect(what, x, z, *expected)
        self.weather("clear")

    def keep(self):
        """Builds what has to survive a restart, or a newer version of the mod."""
        self.rack(0, 5, "minecraft:beef", "minecraft:kelp", "minecraft:beef")
        self.pass_time(400)
        self.must("time set 18000", "(?i)set")  # The progress stops at night
        self.pass_time(40)
        self.must(f"setblock 5 {Y} 5 {MOD}:four_skies_pie[bites=2]", "Changed")
        if "weathervane" in self.foods:
            self.must(f"setblock 3 {Y} 5 {MOD}:weathervane", "Changed")
            self.shows("a weathervane is red before the restart", 3, 5, "red")
        chest = ",".join(f"{{Slot:{i}b,{self.item(name, 3)[1:]}" for i, name in enumerate(self.foods))
        self.must(f"setblock 7 {Y} 5 chest{{Items:[{chest}]}}", "Changed")
        self.kept, self.kept_foods = self.state(), self.foods
        self.check("a rack has made progress before the restart", re.search(r"Progress: [1-9]\d\d", self.kept[0]) is not None, self.kept[0])

    def state(self):
        return [self.slots(0, 5), self.run(f"data get block 7 {Y} 5 Items"), self.run(f"execute if block 5 {Y} 5 {MOD}:four_skies_pie[bites=2]")]

    def survived(self, how):
        deadline = time.time() + 120
        while (now := self.state()) != self.kept and time.time() < deadline:
            time.sleep(1)
        self.check(f"a rack keeps its food and progress {how}", now[0] == self.kept[0], f"{now[0]} instead of {self.kept[0]}")
        self.check(f"a chest keeps every item of the mod {how}", now[1] == self.kept[1] and all(f'"{MOD}:{food}"' in now[1] for food in self.kept_foods), now[1])
        self.check(f"a pie keeps its slices {how}", "passed" in now[2].lower(), now[2])
        if "weathervane" in self.kept_foods:
            self.check(f"a weathervane is still red {how}", self.vane(3, 5) == "red", self.vane(3, 5))
        else:
            self.must(f"setblock 3 {Y} 5 {MOD}:weathervane", "Changed")
        self.must("time set 6000", "(?i)set")
        self.shows(f"a weathervane looks at the sky {how}", 3, 5, "sun")
        self.expect("the rack goes on where it was", 0, 5, "jerky", "minecraft:dried_kelp", "jerky", ticks=2040)

    def log(self):
        """Every warning or error with the name of the mod in it, or in the stack trace below it."""
        found, entry = [], ""
        text = (self.folder / "console.log").read_text(encoding="utf-8", errors="replace")
        text = text.replace(str(ROOT), "")  # The folder of the project can have the name of the mod in it
        for line in text.splitlines() + ["["]:
            if line.startswith("["):
                # NeoForge tells about every mod that got an update
                if re.search(r"(?i)shepherd", entry) and re.search(r"[/ \[](WARN|ERROR|FATAL)\b", entry.split("\n")[0]) \
                        and "mods have version differences" not in entry:
                    found.append(entry[:600])
                entry = line
            else:
                entry += "\n" + line
        self.check("no errors or warnings about the mod in the log", not found, "\n".join(found))

    def run_all(self):
        started = time.time()
        self.server = None
        try:
            jar = self.jar(self.options.jars)
            self.prepare()
            mods = self.folder / "mods"
            previous = self.jar(self.options.previous) if self.options.previous else None
            seasons = False
            shutil.copy(previous or jar, mods)
            self.server.start()
            self.build()
            if not previous:
                self.lightning()
                self.pies()
                self.sun_rain_and_snow()
                self.weathervanes()
                self.the_end()
            self.keep()
            self.server.stop()
            if previous:
                (mods / previous.name).unlink()
                shutil.copy(jar, mods)
            else:
                seasons = self.add_seasons()
            self.server.start()
            self.survived("after an update" if previous else "after a restart")
            if seasons:
                self.seasons()
            self.server.stop()
            self.log()
        except Exception as error:  # One broken server shouldn't stop the others
            self.check("the test ran to its end", False, f"{type(error).__name__}: {error}")
        finally:
            if self.server and self.server.process:
                self.server.stop()
        self.say(f"{'FAILED' if self.failures else 'PASSED'}: {self.passed} ok, {len(self.failures)} failed, {time.time() - started:.0f} seconds")
        return not self.failures


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="agree to the Minecraft EULA for these servers")
    parser.add_argument("--only", nargs="+", default=[], metavar="NAME", help="a Minecraft version, a loader or a full name like 26.4-fabric")
    parser.add_argument("--jars", nargs="+", default=[ROOT / "build" / "release"], metavar="FOLDER")
    parser.add_argument("--previous", nargs="+", metavar="FOLDER", help="jars of an older release, to test that worlds survive the update")
    parser.add_argument("--jobs", type=int, default=2, help="how many servers run at the same time")
    parser.add_argument("--list", action="store_true", help="show the names and stop")
    options = parser.parse_args()
    names = [name for name in sorted(TARGETS, key=lambda name: number(name.split("-")[0]))
             if not options.only or {name, *name.split("-")} & set(options.only)]
    if options.list:
        print("\n".join(names))
        return
    if not names:
        parser.error("--only doesn't match anything, see --list")
    if not options.accept_eula:
        parser.error("these servers need --accept-eula, see https://aka.ms/MinecraftEULA")

    with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
        results = dict(zip(names, pool.map(lambda name: Test(name, options).run_all(), names)))
    failed = [name for name, fine in results.items() if not fine]
    print(f"{len(names) - len(failed)} of {len(names)} servers passed" + (f", these failed: {', '.join(failed)}" if failed else ""))
    sys.exit(bool(failed))


if __name__ == "__main__":
    main()
