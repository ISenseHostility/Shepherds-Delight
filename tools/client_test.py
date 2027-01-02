#!/usr/bin/env python3
"""Plays the real game: two players join a server, use everything the mod adds with mouse and keyboard, and take screenshots.

    python3 tools/client_test.py --accept-eula                      every version and loader, one after the other
    python3 tools/client_test.py --accept-eula --only 26.4-fabric   a part, --list shows the names

It works on a copy of the project in build/client_test, for 1.21.1 and 1.20.1 on a copy of those branches. Gradle prepares the
server and the game there, like for runServer and runClient. The screenshots end up in build/client_test/<name>/screenshots, and
sheet-*.png shows them together. Look at them: the checks can't see whether something looks right.

It needs no screen, but it does need Xvfb, Pillow, numpy, libXtst and software OpenGL (libegl1, libegl-mesa0 and
libgl1-mesa-dri), the Java versions of test_jars.py, and about 7 GB of memory.

--accept-eula means that you agree to the Minecraft EULA (https://aka.ms/MinecraftEULA) for these servers.
"""
import argparse
import concurrent.futures
import ctypes
import io
import math
import os
import pickle
import re
import shutil
import signal
import subprocess
import sys
import tarfile
import threading
import time
import traceback
from pathlib import Path

import numpy
from PIL import Image, ImageDraw, ImageGrab

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True
import test_jars  # noqa: E402
from test_jars import MOD, Y, Failure, Server, download, fetch, modrinth, number  # noqa: E402

ROOT = Path(__file__).resolve().parents[1]
WORK = ROOT / "build" / "client_test"
BRANCHES = ["1.20.1", "1.21.1"]
TARGETS = [f"{mc}-{loader}" for mc in BRANCHES + sorted((f.stem for f in (ROOT / "versions").glob("*.properties")), key=number)
           for loader in ("fabric", "forge", "neoforge") if (mc, loader) != ("1.20.1", "neoforge")]
WIDTH, HEIGHT = 1280, 720
ITEMS = test_jars.FOODS
ADVANCEMENTS = ["root", "sun", "rain", "snow", "lightning", "four_skies_pie"]
# Where the button for the list of mods is in the pause menu, and in that list the search box and the first mod it finds. A name
# with a Minecraft version counts from that version on.
MODS = {
    "fabric-1.20.1": ((744, 312), (288, 64), (320, 176)),
    "fabric-1.21.1": ((640, 310), (288, 64), (320, 176)),
    "fabric-26.2": ((734, 312), (288, 64), (320, 176)),
    "forge-1.20.1": ((640, 395), (116, 589), (112, 91)),
    "neoforge-1.21.1": ((640, 395), (116, 589), (112, 91)),
    "neoforge-26.2": ((544, 310), (317, 30), (368, 96)),
}
print_lock = threading.Lock()
gradle_slots = threading.Semaphore(1)


# --- Mouse, keyboard and screen ---

# Windows come and go while the game starts, and without this an error about one ends the script
IGNORE_ERRORS = ctypes.CFUNCTYPE(ctypes.c_int, ctypes.c_void_p, ctypes.c_void_p)(lambda *_: 0)

class Screen:
    """A screen that nobody sees, with the mouse and the keyboard of one player."""
    KEYS = {"escape": 0xFF1B, "shift": 0xFFE1, "f1": 0xFFBE, "pagedown": 0xFF56}

    def __init__(self, display):
        self.name = f":{display}"
        self.xvfb = subprocess.Popen(["Xvfb", self.name, "-screen", "0", f"{WIDTH}x{HEIGHT}x24", "-nolisten", "tcp"],
                                     stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        self.x, self.xtst = ctypes.CDLL("libX11.so.6"), ctypes.CDLL("libXtst.so.6")
        self.x.XOpenDisplay.restype = ctypes.c_void_p
        self.x.XDefaultRootWindow.restype = ctypes.c_ulong
        for _ in range(100):
            if handle := self.x.XOpenDisplay(self.name.encode()):
                break
            time.sleep(0.1)
        else:
            raise RuntimeError("Xvfb didn't start")
        self.display = ctypes.c_void_p(handle)
        self.root = ctypes.c_ulong(self.x.XDefaultRootWindow(self.display))
        self.x.XSetErrorHandler(IGNORE_ERRORS)

    def close(self):
        self.x.XCloseDisplay(self.display)
        self.xvfb.terminate()
        self.xvfb.wait()

    def fit(self):
        """There's no window manager, so the window has to be told to fill the screen and to listen to the keyboard."""
        root, parent, count = ctypes.c_ulong(), ctypes.c_ulong(), ctypes.c_uint()
        children = ctypes.POINTER(ctypes.c_ulong)()
        self.x.XQueryTree(self.display, self.root, ctypes.byref(root), ctypes.byref(parent), ctypes.byref(children), ctypes.byref(count))
        best, size = None, 10000
        for i in range(count.value):
            position = [ctypes.c_int(), ctypes.c_int()]
            values = [ctypes.c_uint() for _ in range(4)]
            window = ctypes.c_ulong(children[i])
            if self.x.XGetGeometry(self.display, window, ctypes.byref(root), *map(ctypes.byref, position + values)) \
                    and values[0].value * values[1].value > size:
                best, size = window, values[0].value * values[1].value
        if best:
            self.x.XMoveResizeWindow(self.display, best, 0, 0, WIDTH, HEIGHT)
            self.x.XRaiseWindow(self.display, best)
            self.x.XSetInputFocus(self.display, best, 1, 0)
            self.x.XSync(self.display, 0)

    def key(self, name, down=None):
        code = self.x.XKeysymToKeycode(self.display, ctypes.c_ulong(self.KEYS.get(name) or ord(name)))
        for pressed in ([True, False] if down is None else [down]):
            self.xtst.XTestFakeKeyEvent(self.display, code, pressed, 0)
            self.x.XSync(self.display, 0)
            time.sleep(0.08)

    def type(self, text):
        for letter in text:
            if letter == ":":
                self.key("shift", True)
                self.key(";")
                self.key("shift", False)
            else:
                self.key(letter)

    def move(self, x, y):
        self.xtst.XTestFakeMotionEvent(self.display, -1, int(x), int(y), 0)
        self.x.XSync(self.display, 0)
        time.sleep(0.15)

    def button(self, button, down):
        self.xtst.XTestFakeButtonEvent(self.display, button, down, 0)
        self.x.XSync(self.display, 0)

    def click(self, button=1):
        self.button(button, True)
        time.sleep(0.08)
        self.button(button, False)
        time.sleep(0.12)

    def picture(self):
        return ImageGrab.grab(xdisplay=self.name).convert("RGB")


def difference(a, b, box):
    """How much two pictures differ in this part, from 0 to 255."""
    a, b = (numpy.asarray(picture.crop(box), dtype=float) for picture in (a, b))
    return float(numpy.abs(a - b).mean())


# --- Starting the game ---

def copy_project(name, folder):
    """The project as it is now, or the newest commit of the branch for an older Minecraft version."""
    shutil.rmtree(folder, ignore_errors=True)
    folder.mkdir(parents=True)
    mc = name.split("-")[0]
    if mc in BRANCHES:
        for ref in (f"refs/heads/{mc}", f"refs/remotes/origin/{mc}"):
            result = subprocess.run(["git", "archive", ref], cwd=ROOT, capture_output=True)
            if result.returncode == 0:
                break
        else:
            raise RuntimeError(f"There's no branch {mc}")
        with tarfile.open(fileobj=io.BytesIO(result.stdout)) as archive:
            archive.extractall(folder, filter="data")
        return
    files = subprocess.run(["git", "ls-files", "-co", "--exclude-standard", "-z"], cwd=ROOT, check=True, capture_output=True).stdout
    for file in files.decode().split("\0"):
        if file and (ROOT / file).is_file() and not file.startswith("branding/"):
            (folder / file).parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(ROOT / file, folder / file)


class Launch:
    """How Gradle starts the server or the game. Read from the process it starts, so it works the same for every loader."""

    def __init__(self, pid, keep):
        self.folder = Path(os.readlink(f"/proc/{pid}/cwd"))
        self.command = Path(f"/proc/{pid}/cmdline").read_bytes().decode().split("\0")[:-1]
        pairs = Path(f"/proc/{pid}/environ").read_bytes().decode().split("\0")
        self.environment = dict(pair.split("=", 1) for pair in pairs if "=" in pair)
        for i, argument in enumerate(self.command):
            if argument.startswith("@"):  # Gradle may throw this file away
                copy = keep.with_name(f"{keep.name}-{i}.txt")
                shutil.copy(self.folder / argument[1:], copy)
                self.command[i] = f"@{copy}"

    def with_arguments(self, folder, player=None, port=None):
        command = list(self.command)
        command.insert(1, "-Xmx2G" if player else "-Xmx1500M")
        if player:
            for i, argument in enumerate(command):
                if argument.startswith("@"):  # Some loaders keep the name of the player and the folder in there
                    file = Path(argument[1:])
                    copy = file.with_name(f"{player}-{file.name}")
                    copy.write_text(re.sub(r'(?m)^"?--username"?\s+\S+$', "", file.read_text()).replace(str(self.folder), str(folder)))
                    command[i] = f"@{copy}"
                else:
                    command[i] = argument.replace(str(self.folder), str(folder))
            while "--username" in command:
                at = command.index("--username")
                del command[at:at + 2]
            command += ["--username", player, "--width", str(WIDTH), "--height", str(HEIGHT), "--quickPlayMultiplayer", f"127.0.0.1:{port}"]
        return command


def find_game(folder):
    for process in Path("/proc").glob("[0-9]*"):
        try:
            if os.readlink(process / "cwd") == str(folder) and os.readlink(process / "exe").endswith("/java"):
                return int(process.name)
        except OSError:
            continue
    return None


def prepare(project, mc, loader, log):
    """Lets Gradle build the mod and start the server and the game, to see how it does that."""
    launches = {}
    environment = {**os.environ, "JAVA_HOME": str(test_jars.java_home("26.1"))}  # Gradle needs Java 25 on every branch
    for kind in ("server", "client"):
        folder = project / loader / "runs" / kind
        folder.mkdir(parents=True)
        (folder / "eula.txt").write_text("eula=true\n")
        command = ["./gradlew", f":{loader}:run{kind.capitalize()}"] + ([f"-Pmc={mc}"] if mc not in BRANCHES else [])
        for attempt in range(5):
            with open(log, "ab") as output:
                gradle = subprocess.Popen(command, cwd=project, env=environment, stdout=output, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
            while not (pid := find_game(folder)) and gradle.poll() is None:
                time.sleep(0.2)
            if pid:
                time.sleep(0.5)  # Between fork and exec it's still a copy of Gradle
                (project / "build").mkdir(exist_ok=True)
                launches[kind] = Launch(pid, project / "build" / kind)
                os.kill(pid, signal.SIGKILL)
                gradle.wait()
                break
            text = Path(log).read_text(errors="replace")[-20000:]
            if attempt == 4 or not re.search(r"Too Many Requests|Could not (GET|HEAD|download)|timed out", text):
                raise RuntimeError(f"Gradle couldn't start the {kind}, see {log}")
            time.sleep(180)
    return launches


class Player:
    def __init__(self, test, name, display):
        self.test, self.name = test, name
        self.screen = Screen(display)
        self.process = None

    def start(self, launch, folder, port):
        folder.mkdir(parents=True, exist_ok=True)
        (folder / "options.txt").write_text("\n".join([
            "guiScale:2", "pauseOnLostFocus:false", "onboardAccessibility:false", "skipMultiplayerWarning:true", "tutorialStep:none",
            "soundCategory_master:0.0", "renderDistance:4", "simulationDistance:5", "joinedFirstServer:true", "narrator:0",
            "renderClouds:\"false\"", "enableVsync:false", "maxFps:60", "bobView:false", "toggleCrouch:false", "overrideWidth:0"]) + "\n")
        runtime = folder / "xdg"
        runtime.mkdir(exist_ok=True)
        runtime.chmod(0o700)
        environment = {**launch.environment, "DISPLAY": self.screen.name, "LIBGL_ALWAYS_SOFTWARE": "1", "SDL_VIDEO_FORCE_EGL": "1",
                       "SDL_VIDEO_X11_FORCE_EGL": "1", "XDG_RUNTIME_DIR": str(runtime)}
        environment.pop("WAYLAND_DISPLAY", None)
        self.log = open(folder / "console.log", "wb")
        self.process = subprocess.Popen(launch.with_arguments(folder, self.name, port), cwd=folder, env=environment,
                                        stdin=subprocess.DEVNULL, stdout=self.log, stderr=subprocess.STDOUT)

    def stop(self):
        if self.process and self.process.poll() is None:
            self.process.terminate()
            try:
                self.process.wait(20)
            except subprocess.TimeoutExpired:
                self.process.kill()
                self.process.wait()
        self.screen.close()

    def slot(self, x, y, width=176, height=166):
        """Moves the mouse to a place in a window of this size, in Minecraft's own pixels."""
        self.screen.move(((WIDTH // 2 - width) // 2 + x) * 2, ((HEIGHT // 2 - height) // 2 + y) * 2)


# --- The test ---

class Test(test_jars.Test):
    """Borrows the commands from the server tests."""

    def __init__(self, name, options, slot):
        self.name, self.options = name, options
        self.mc, self.loader = name.split("-")
        self.old = self.mc == "1.20.1"
        self.port = test_jars.free_port()
        self.display = 90 + slot * 2
        self.folder = WORK / name
        self.pictures = self.folder / "screenshots"
        self.failures, self.passed = [], 0
        self.server, self.players = None, []

    # Helpers

    def wait(self, what, condition, seconds=90, required=False):
        """Checks something that may take a moment."""
        deadline = time.time() + seconds
        while not (fine := condition()) and time.time() < deadline:
            self.alive()
            time.sleep(0.3)
        self.check(what, bool(fine), f"not after {seconds} seconds")
        if required and not fine:
            raise Failure(what)
        return bool(fine)

    def alive(self):
        for player in self.players:
            if player.process and player.process.poll() is not None:
                raise Failure(f"The game of {player.name} stopped, see {player.log.name}")

    def shoot(self, player, name, box=None):
        time.sleep(0.7)
        picture = player.screen.picture()
        (picture.crop(box) if box else picture).save(self.pictures / f"{name}.png")
        return picture

    def count(self, player, item):
        found = re.search(r"Found (\d+)", self.run(f"clear {player.name} {item} 0"))
        return int(found[1]) if found else 0

    def stand(self, player, x, y, z, look, eyes=1.62):
        """Puts the eyes of a player here, and turns them to a point."""
        dx, dy, dz = (b - a for a, b in zip((x, y, z), look))
        yaw = math.degrees(math.atan2(-dx, dz))
        pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
        self.run(f"tp {player.name} {x:.3f} {y - eyes:.3f} {z:.3f} {yaw:.2f} {pitch:.2f}")
        time.sleep(1)

    def hold(self, player, item, count=1):
        self.run(f"item replace entity {player.name} weapon.mainhand with {item if ':' in item else f'{MOD}:{item}'} {count}")
        time.sleep(0.5)

    def settle(self, player):
        """Waits until the player really sees the world, by putting something bright in front of them."""
        x = 20 + 6 * self.players.index(player)
        self.run(f"setblock {x} {Y} 25 minecraft:lime_concrete")
        self.stand(player, x + 0.5, Y + 1.62, 22.5, (x + 0.5, Y + 0.6, 25))

        def sees_green():
            player.screen.fit()
            red, green, blue = numpy.asarray(player.screen.picture().crop((600, 340, 630, 380)), dtype=float).mean(axis=(0, 1))
            return green > 60 and green > red * 1.3 and green > blue * 2

        self.wait(f"{player.name} sees the world", sees_green, 420, required=True)
        self.run(f"setblock {x} {Y} 25 air")

    # What players do

    def advanced(self, player, name):
        return "passed" in self.run(f"execute if entity @a[name={player.name},advancements={{{MOD}:{name}=true}}]").lower()

    def advances(self, player, name):
        self.wait(f"the advancement {name} is done", lambda: self.advanced(player, name), 20)

    def craft(self, a):
        early = [name for name in ADVANCEMENTS if self.advanced(a, name)]
        self.check("no advancement is done at the start", not early, early)
        self.run(f"setblock 20 {Y} 0 crafting_table")
        for i, (item, count) in enumerate((("stick", 3), ("copper_ingot", 2), ("string", 1), ("oak_planks", 2))):
            self.run(f"item replace entity {a.name} hotbar.{i} with minecraft:{item} {count}")
        a.screen.key("9")
        self.stand(a, 20.5, Y + 1.62, 2.5, (20.5, Y + 0.6, 0.9))
        before = a.screen.picture()
        a.screen.click(3)
        self.wait("the crafting table opens", lambda: difference(before, a.screen.picture(), (464, 194, 816, 526)) > 25, required=True)
        time.sleep(2)  # A busy machine can miss a click right after the window opens
        for i, cells in enumerate(((0, 1, 2), (3, 5), (4,), (6, 8))):
            a.slot(16 + 18 * i, 150)
            a.screen.click(1)
            for cell in cells:
                a.slot(38 + 18 * (cell % 3), 25 + 18 * (cell // 3))
                a.screen.click(3)
        self.shoot(a, "crafting")
        a.slot(132, 43)
        a.screen.key("shift", True)
        a.screen.click(1)
        a.screen.key("shift", False)
        self.wait("a player crafts a Weather Rack", lambda: self.count(a, f"{MOD}:weather_rack") == 1 and self.count(a, "minecraft:stick") == 0)
        self.advances(a, "root")
        a.screen.key("escape")
        time.sleep(1)

    def use_rack(self, a, b):
        self.run(f"clear {a.name}")
        a.screen.key("1")
        self.wait("a player picks the first slot", lambda: self.run(f"data get entity {a.name} SelectedItemSlot").rstrip().endswith(" 0"))
        self.hold(a, "weather_rack")
        self.stand(a, 0.5, Y + 1.62, 2.9, (0.5, Y, 0.6))
        a.screen.click(3)
        self.wait("a player puts down the rack", lambda: "passed" in self.run(f"execute if block 0 {Y} 0 {MOD}:weather_rack").lower(), required=True)
        self.stand(a, 0.5, Y + 1.62, 2.3, (0.5, Y + 0.6, 0.6))
        self.stand(b, 0.5, Y + 2.4, -0.7, (0.5, Y + 0.6, 0.5))
        time.sleep(2)
        rack = (440, 210, 840, 510)
        empty = self.shoot(b, "second-player-1-empty")
        self.hold(a, "minecraft:beef", 6)
        for i in range(4):
            a.screen.click(3)
            self.wait(f"piece {i + 1} lies on the rack", lambda: self.food(0, 0) == ["minecraft:beef"] * (i + 1))
        self.check("four pieces left the hand", self.count(a, "minecraft:beef") == 2, self.count(a, "minecraft:beef"))
        self.wait("a second player sees the food appear", lambda: difference(empty, b.screen.picture(), rack) > 4)
        self.shoot(b, "second-player-2-food")
        self.shoot(a, "rack-with-beef")
        self.run(f"clear {a.name}")
        a.screen.click(3)
        self.wait("an empty hand takes one piece back", lambda: len(self.food(0, 0)) == 3 and self.count(a, "minecraft:beef") == 1)
        self.run(f"clear {a.name}")
        self.run(f"summon lightning_bolt 0.5 {Y} -2.5")
        self.wait("lightning cooks the beef", lambda: self.food(0, 0) == [f"{MOD}:thunder_steak"] * 3)
        self.shoot(b, "second-player-3-steak")
        a.screen.click(3)
        self.wait("an empty hand collects everything that's done", lambda: self.food(0, 0) == [] and self.count(a, f"{MOD}:thunder_steak") == 3)
        self.advances(a, "lightning")
        self.wait("a second player sees the food disappear", lambda: difference(empty, b.screen.picture(), rack) < 2)
        self.shoot(b, "second-player-4-taken")
        self.hoppers(b, rack)

    def hoppers(self, b, rack):
        """Food that hoppers move has to show up and disappear in the game too."""
        self.run(f"setblock 0 {Y - 1} 0 hopper")
        self.run(f"setblock -1 {Y} 0 hopper[facing=east]")
        time.sleep(2)
        empty = self.shoot(b, "second-player-5-hoppers")
        self.run(f"item replace block -1 {Y} 0 container.0 with minecraft:beef 4")
        self.wait("a hopper fills the rack", lambda: self.food(0, 0) == ["minecraft:beef"] * 4)
        self.wait("a second player sees the food from the hopper", lambda: difference(empty, b.screen.picture(), rack) > 4)
        self.shoot(b, "second-player-6-hopper-food")
        self.run(f"summon lightning_bolt 0.5 {Y} -2.5")
        self.wait("a hopper takes the steaks", lambda: self.food(0, 0) == [] and "thunder_steak" in self.run(f"data get block 0 {Y - 1} 0 Items"))
        self.wait("a second player sees the steaks go", lambda: difference(empty, b.screen.picture(), rack) < 2)
        self.shoot(b, "second-player-7-hopper-took")
        self.run(f"setblock -1 {Y} 0 air")
        self.run(f"setblock 0 {Y - 1} 0 grass_block")

    def level(self, player):
        found = re.search(r"data: (\d+)", self.run(f"data get entity {player.name} foodLevel"))
        return int(found[1]) if found else 20

    def hungry(self, player):
        self.run(f"effect give {player.name} minecraft:hunger 30 255")
        deadline = time.time() + 60
        while self.level(player) > 4 and time.time() < deadline:
            time.sleep(0.2)
        self.run(f"effect clear {player.name}")
        time.sleep(1.5)

    def has_effect(self, player, effect):
        return re.search("(?i)removed", self.run(f"effect clear {player.name} {effect}")) is not None

    def eat(self, a):
        self.run(f"clear {a.name}")
        self.stand(a, 10.5, Y + 1.62, 10.5, (10.5, Y + 1.0, 14.5))
        pie = "farmersdelight:nourishment" if self.farmers_delight else "minecraft:absorption"
        for food, hunger, effect in (("sun_dried_tomatoes", 3, None), ("jerky", 5, None), ("dried_fish", 4, None), ("raindrop_cake", 3, None),
                                     ("berry_snow_cone", 4, "minecraft:fire_resistance"),
                                     ("frosted_apple", 6, "minecraft:fire_resistance"), ("thunder_steak", 10, "minecraft:speed"),
                                     ("zapped_potato", 7, "minecraft:speed"), ("thunder_toast", 8, "minecraft:speed"), ("four_skies_pie_slice", 8, pie)):
            self.hungry(a)
            before = self.level(a)
            self.hold(a, food, 2)
            burning = food == "raindrop_cake"
            if burning:
                self.run(f"effect give {a.name} minecraft:fire_resistance 60")
                self.run(f"setblock 10 {Y} 10 fire")
                time.sleep(1)
                self.run(f"setblock 10 {Y} 10 air")
                fire = self.run(f"data get entity {a.name} Fire")
            a.screen.button(3, True)
            deadline = time.time() + 60
            while (left := self.count(a, f"{MOD}:{food}")) == 2 and time.time() < deadline:
                time.sleep(0.05)
            a.screen.button(3, False)
            if burning:
                now = self.run(f"data get entity {a.name} Fire")
                burned, burns = (int(re.search(r"data: (-?\d+)", answer)[1]) for answer in (fire, now))
                self.check("a Raindrop Cake puts out the fire", burned > 0 >= burns, f"{burned} before, {burns} after")
            after = self.level(a)
            self.check(f"a player eats {food}", left == 1 and after == before + hunger, f"{left} left, hunger from {before} to {after}")
            if effect:
                self.check(f"{food} gives {effect}", self.has_effect(a, effect), "no such effect")
        for weather in ("sun", "rain", "snow"):
            self.advances(a, weather)

    def pie(self, a):
        self.run(f"clear {a.name}")
        self.check("the advancement for the pie waits for the pie", not self.advanced(a, "four_skies_pie"))
        self.hold(a, "four_skies_pie")
        self.advances(a, "four_skies_pie")
        self.stand(a, 10.5, Y + 1.62, 2.5, (10.5, Y, 0.5))
        a.screen.click(3)
        state = lambda bites: "passed" in self.run(f"execute if block 10 {Y} 0 {MOD}:four_skies_pie[bites={bites}]").lower()  # noqa: E731
        self.wait("a player puts down the pie", lambda: state(0))
        self.hungry(a)
        self.stand(a, 10.5, Y + 1.62, 2.2, (10.35, Y + 0.2, 0.35))
        a.screen.click(3)
        self.wait("a player eats a slice from the pie", lambda: state(1))
        self.check("the slice gives its effect", self.has_effect(a, "farmersdelight:nourishment" if self.farmers_delight else "minecraft:absorption"))
        if self.farmers_delight:  # The game itself has no knives
            self.hold(a, "farmersdelight:iron_knife")
            a.screen.click(3)
            self.wait("a player cuts off a slice with a knife", lambda: state(2) and "passed" in self.run(
                f"execute positioned 10.5 {Y} 0.5 if entity @e[type=item,distance=..4]").lower()
                or state(2) and self.count(a, f"{MOD}:four_skies_pie_slice") == 1)

    def weathervane(self, a):
        """Puts one down, lets the sky change, and reads it."""
        self.run(f"clear {a.name}")
        x, z = 24, 8
        self.hold(a, "weathervane")
        self.stand(a, x + 0.5, Y + 1.62, z + 2.5, (x + 0.5, Y, z + 0.5))
        a.screen.click(3)
        shows = lambda forecast: "passed" in self.run(f"execute if block {x} {Y} {z} {MOD}:weathervane[forecast={forecast}]").lower()  # noqa: E731
        self.wait("a player puts down the weathervane", lambda: shows("sun"), required=True)
        self.stand(a, x + 0.5, Y + 1.62, z + 2.1, (x + 0.5, Y + 0.6, z + 0.5))
        box, text = (400, 120, 880, 640), (400, 560, 880, 640)
        before = None
        for forecast, commands in (("sun", []), ("rain", ["weather rain"]),
                                   ("snow", [f"fillbiome {x - 4} {Y - 1} {z - 4} {x + 4} {Y + 8} {z + 4} minecraft:snowy_plains"]),
                                   ("lightning", ["weather thunder"]), ("red", ["weather clear", "time set 12700"]),
                                   ("none", ["time set 6000", f"setblock {x} {Y + 2} {z} stone"])):
            for command in commands:
                self.run(command)
            self.wait(f"the weathervane shows {forecast}", lambda: shows(forecast))
            time.sleep(4)  # The message of the last one has to fade away first
            quiet = a.screen.picture()
            if before:
                self.check(f"a player sees the weathervane change to {forecast}", difference(before, quiet, (560, 250, 720, 480)) > 2)
            before = quiet
            a.screen.click(3)
            self.wait(f"the weathervane says that it shows {forecast}", lambda: difference(quiet, a.screen.picture(), text) > 0.5, 20)
            self.shoot(a, f"weathervane-{forecast}", box)
        self.run(f"setblock {x} {Y + 2} {z} air")
        self.check("the block below holds the weathervane", "passed" in self.run(f"execute if block {x} {Y} {z} {MOD}:weathervane").lower())

    # What it looks like

    def scenes(self, a):
        self.run(f"gamemode spectator {a.name}")
        a.screen.key("f1")
        z, snow = 30, 60
        self.run(f"fillbiome -4 {Y - 1} 50 12 {Y + 10} 70 minecraft:snowy_plains")

        def racks(z, *food, bits):
            slots = ",".join(f"{{Slot:{i}b,Item:{self.item(name)},AffectedBy:{bits}b}}" for i, name in enumerate(food))
            for x in (0, 2):
                self.run(f"setblock {x} {Y} {z} air")  # 1.20.1 only empties a rack that's already there
            time.sleep(1.5)  # After very fast changes, 26.4 sometimes shows an old picture of a block, also of its own blocks
            for x in (0, 2):
                self.run(f"setblock {x} {Y} {z} {MOD}:weather_rack{{Slots:[{slots}]}}")

        fresh = "farmersdelight:tomato" if self.farmers_delight else "minecraft:porkchop"
        racks(z, "minecraft:kelp", "minecraft:beef", "minecraft:mutton", fresh, bits=1)
        self.stand(a, 1.5, Y + 2.1, z + 2.6, (1.5, Y + 0.6, z + 0.4))
        time.sleep(3)
        self.shoot(a, "weather-sun")
        if not self.old:
            self.pass_time(2440)
        self.wait("everything dries in the sun", lambda: self.food(0, z) == [
            "minecraft:dried_kelp", f"{MOD}:jerky", f"{MOD}:jerky", f"{MOD}:sun_dried_tomatoes" if self.farmers_delight else f"{MOD}:jerky"], 400)
        self.shoot(a, "weather-sun-done")
        self.run("weather rain")
        racks(z, "minecraft:dried_kelp", "minecraft:dried_kelp", f"{MOD}:raindrop_cake", f"{MOD}:raindrop_cake", bits=2)
        time.sleep(8)
        self.shoot(a, "weather-rain")
        racks(snow, "minecraft:sweet_berries", "minecraft:glow_berries", f"{MOD}:berry_snow_cone", f"{MOD}:berry_snow_cone", bits=4)
        self.stand(a, 1.5, Y + 2.1, snow + 2.6, (1.5, Y + 0.6, snow + 0.4))
        time.sleep(4)
        self.shoot(a, "weather-snow")
        self.run("weather clear")
        racks(z, "minecraft:beef", "minecraft:potato", "minecraft:beef", "minecraft:potato", bits=8)
        self.stand(a, 1.5, Y + 2.1, z + 2.6, (1.5, Y + 0.6, z + 0.4))
        time.sleep(6)
        self.run(f"summon lightning_bolt 1.5 {Y} {z - 2}.5")
        time.sleep(0.1)
        self.shoot(a, "weather-lightning")
        self.wait("lightning cooks both racks", lambda: self.food(0, z) == self.food(2, z) == [f"{MOD}:thunder_steak", f"{MOD}:zapped_potato"] * 2)
        time.sleep(2)
        self.shoot(a, "weather-lightning-done")
        racks(z, f"{MOD}:dried_fish", f"{MOD}:frosted_apple", f"{MOD}:thunder_toast", "minecraft:bread", bits=0)
        time.sleep(2)
        self.shoot(a, "weather-other-foods")
        for bites in range(4):
            self.run(f"setblock {bites} {Y} 40 {MOD}:four_skies_pie[bites={bites}]")
        self.stand(a, 2, Y + 1.6, 42.3, (2, Y + 0.1, 40.5))
        self.shoot(a, "pies")
        a.screen.key("f1")

    def hands(self, a):
        self.run(f"gamemode survival {a.name}")
        self.run(f"clear {a.name}")
        self.run(f"effect clear {a.name}")
        self.stand(a, 10.5, Y + 1.62, 10.5, (10.5, Y + 1.5, 20))
        time.sleep(1)
        box = (640, 300, 1280, 720)
        empty = a.screen.picture()
        for item in ITEMS:
            self.hold(a, item)
            time.sleep(1)
            picture = self.shoot(a, f"hand-{item}", box)
            self.check(f"{item} is visible in the hand", difference(empty, picture, box) > 1.5, difference(empty, picture, box))

    def tooltips(self, a):
        self.run(f"clear {a.name}")
        self.run(f"gamemode creative {a.name}")
        time.sleep(2)
        a.screen.key("e")
        time.sleep(2)
        a.screen.key("t")  # The chat key goes to the search tab
        time.sleep(1)
        a.screen.type(f"{MOD}:")
        time.sleep(2)
        a.slot(97, -40, 195, 136)
        nothing = self.shoot(a, "creative-search")
        for i, item in enumerate(ITEMS):
            a.slot(17 + 18 * (i % 9), 26 + 18 * (i // 9), 195, 136)
            picture = self.shoot(a, f"tooltip-{i + 1:02}", (440, 200, 1000, 400))
            self.check(f"item {i + 1} of the creative menu has a tooltip", difference(nothing, picture, (440, 200, 1000, 400)) > 1)
        a.screen.key("escape")
        time.sleep(1)

    def jei(self, a):
        """Looks up how to make a food of every kind of weather, and what the game says about that weather."""
        self.run(f"gamemode survival {a.name}")
        self.run(f"clear {a.name}")
        foods = [("sun", "jerky"), ("rain", "raindrop_cake"), ("snow", "berry_snow_cone"), ("lightning", "thunder_steak"),
                 ("sun", "dried_fish"), ("snow", "frosted_apple"), ("lightning", "thunder_toast")]
        for i, (_, food) in enumerate(foods):
            self.run(f"item replace entity {a.name} hotbar.{i} with {MOD}:{food}")
        self.run(f"item replace entity {a.name} hotbar.{len(foods)} with {MOD}:weathervane")
        time.sleep(1)
        a.screen.key("e")
        time.sleep(1.5)
        for i, (weather, food) in enumerate(foods):
            a.slot(16 + 18 * i, 150)
            time.sleep(0.5)
            a.screen.key("r")
            time.sleep(1)
            for _ in range(8):  # Some versions of JEI start with the tags of the item, so this goes through the other tabs
                if place := self.find_icon(a.screen.picture(), weather):
                    break
                a.screen.key("shift", True)
                a.screen.key("pagedown")
                a.screen.key("shift", False)
                time.sleep(1.5)
            self.check(f"JEI shows that {food} needs {weather}", place is not None, "its icon isn't on the page")
            if place:
                a.screen.move(place[0] + 16, place[1] + 16)
            self.shoot(a, f"jei-{i + 1}-{food}")
            a.screen.key("escape")
            time.sleep(0.7)
        inventory = a.screen.picture()
        a.slot(16 + 18 * len(foods), 150)
        time.sleep(0.5)
        a.screen.key("r")
        time.sleep(1.5)
        crafting = self.shoot(a, "jei-8-weathervane-crafting")
        self.check("JEI shows how to make a weathervane", difference(inventory, crafting, (300, 100, 980, 620)) > 3)
        for _ in range(4):  # JEI for 26.1 has a page with tags before this one
            a.screen.key("shift", True)
            a.screen.key("pagedown")
            a.screen.key("shift", False)
            time.sleep(1.5)
            info = a.screen.picture()
            if explained := self.is_text(info):
                break
        self.shoot(a, "jei-9-weathervane-info")
        self.check("JEI explains the weathervane", explained and not self.is_text(crafting), "there's no page with text")
        a.screen.key("escape")
        time.sleep(0.7)
        a.screen.key("escape")
        time.sleep(1)

    def is_text(self, picture):
        """Whether the page of JEI has lines of text in the middle, and no items."""
        page = numpy.asarray(picture, dtype=float)[290:520, 530:730]
        gray = page.max(axis=2) - page.min(axis=2) < 12
        dark = page.max(axis=2) < 100
        return bool(gray.mean() > 0.99 and 0.05 < dark.mean() < 0.4)

    def advancements(self, a):
        """Looks for the tab of this mod, which has a blue sky of wool behind it."""
        a.screen.key("l")
        time.sleep(2)

        def blue():
            picture = numpy.asarray(a.screen.picture(), dtype=float)[260:470, 420:860]
            near = numpy.abs(picture - (58, 175, 217)).max(axis=2) < 40
            return near.mean() > 0.3

        for tab in range(8):
            a.slot(14 + 32 * tab, -14, 252, 140)
            a.screen.click(1)
            time.sleep(1)
            if found := blue():
                break
        self.check("the advancements have a tab of their own", found, "no tab is blue like the sky")
        a.screen.move(20, 20)
        self.shoot(a, "advancements")
        a.screen.key("escape")
        time.sleep(1)

    def find_icon(self, picture, weather):
        """Where the icon of this weather is in a picture, at twice its size."""
        screen = numpy.asarray(picture, dtype=numpy.int16)
        file = self.project / "common/src/main/resources/assets" / MOD / "textures/gui/weather" / f"{weather}.png"
        icon = numpy.asarray(Image.open(file).convert("RGBA").resize((32, 32), Image.NEAREST), dtype=numpy.int16)
        close = numpy.ones((HEIGHT - 32, WIDTH - 32), dtype=bool)
        for y, x in numpy.argwhere(icon[..., 3] == 255)[::7]:
            part = screen[y:y + HEIGHT - 32, x:x + WIDTH - 32]
            close &= numpy.abs(part - icon[y, x, :3]).max(axis=2) < 12
            if not close.any():
                return None
        y, x = numpy.argwhere(close)[0]
        return int(x), int(y)

    def mod_list(self, a):
        """Opens the list of mods from the pause menu, on Fabric with Mod Menu, and looks for this one."""
        a.screen.key("escape")
        time.sleep(1.5)
        menu = self.shoot(a, "mods-1-pause-menu")
        versions = [version for loader, version in (name.split("-") for name in MODS) if loader == self.loader]
        newest = max((version for version in versions if number(version) <= number(self.mc)), key=number)
        button, search, first = MODS[f"{self.loader}-{newest}"]
        a.screen.move(*button)
        a.screen.click(1)
        time.sleep(2)
        opened = self.shoot(a, "mods-2-list")
        self.check("the list of mods opens", difference(menu, opened, (0, 0, WIDTH, HEIGHT)) > 3 and a.name in self.run("list"))
        for name, place in (("search", search), ("this-mod", first)):
            a.screen.move(*place)
            a.screen.click(1)
            if name == "search":
                a.screen.type("shepherd")
            time.sleep(1.5)
            picture = self.shoot(a, f"mods-{3 if name == 'search' else 4}-{name}")
        self.check("the list of mods shows this mod", difference(opened, picture, (0, 0, WIDTH, HEIGHT)) > 1)

    def run_all(self):
        started = time.time()
        try:
            self.prepare()
            a, b = self.players
            self.settle(a)
            self.settle(b)
            self.run(f"gamemode spectator {b.name}")
            for part in (lambda: self.craft(a), lambda: self.use_rack(a, b), lambda: self.eat(a), lambda: self.pie(a), lambda: self.finish(b), lambda: self.weathervane(a),
                         lambda: self.scenes(a), lambda: self.hands(a), lambda: self.tooltips(a), lambda: self.jei(a) if self.has_jei else None,
                         lambda: self.advancements(a), lambda: self.mod_list(a)):
                part()
            self.logs()
        except Exception as error:
            traceback.print_exc()
            self.check("the test ran to its end", False, f"{type(error).__name__}: {error}")
            for player in self.players:
                try:
                    self.shoot(player, f"error-{player.name}")
                except Exception:  # The screen may be gone too
                    pass
        finally:
            for player in self.players:
                player.stop()
            if self.server:
                self.server.stop()
            self.sheets()
        self.say(f"{'FAILED' if self.failures else 'PASSED'}: {self.passed} ok, {len(self.failures)} failed, {time.time() - started:.0f} seconds")
        return not self.failures

    def finish(self, player):
        """The second player isn't needed anymore, and the first one gets faster without."""
        player.process.terminate()
        self.players.remove(player)
        player.stop()

    def prepare(self):
        self.project = self.folder / "project"
        shutil.rmtree(self.pictures, ignore_errors=True)
        self.pictures.mkdir(parents=True)
        saved = self.folder / "launches.pickle"
        if self.options.reuse and saved.exists():
            launches = pickle.loads(saved.read_bytes())
        else:
            saved.unlink(missing_ok=True)
            copy_project(self.name, self.project)
            with gradle_slots:
                launches = prepare(self.project, self.mc, self.loader, self.folder / "gradle.log")
            saved.write_bytes(pickle.dumps(launches))
        properties = (self.project / "versions" / f"{self.mc}.properties") if self.mc not in BRANCHES else self.project / "gradle.properties"
        self.game = re.search(r"(?m)^minecraft_version=(\S+)", properties.read_text())[1]
        self.farmers_delight = self.loader == "fabric" or (self.mc, self.loader) in {("1.20.1", "forge"), ("1.21.1", "neoforge")}
        self.has_jei = self.loader != "forge" or self.mc in BRANCHES
        server, client = launches["server"], launches["client"]
        folders = [client.folder, client.folder.with_name("client2")]
        for file in self.client_mods():
            (folders[0] / "mods").mkdir(exist_ok=True)
            shutil.copy(file, folders[0] / "mods")
        (server.folder / "server.properties").write_text(
            f"online-mode=false\nlevel-type=minecraft\\:flat\nserver-port={self.port}\nserver-ip=127.0.0.1\nenable-rcon=true\n"
            f"rcon.port={self.port + 1}\nrcon.password=test\nspawn-protection=0\nview-distance=5\nsimulation-distance=5\n"
            "white-list=false\nallow-flight=true\ndifficulty=easy\nmax-tick-time=-1\ngenerate-structures=false\nspawn-monsters=false\ngamemode=survival\n"
            + ("pause-when-empty-seconds=-1\n" if number(self.mc)[0] >= 26 else ""))
        shutil.rmtree(server.folder / "world", ignore_errors=True)
        self.server = ServerFromGradle(server, self.port)
        self.server.start()
        for old, new in (("doDaylightCycle", "minecraft:advance_time"), ("doWeatherCycle", "minecraft:advance_weather"),
                         ("doMobSpawning", "minecraft:spawn_mobs")):
            self.rule(old, new, "false")
        self.run("time set 6000")
        self.run("weather clear")
        self.run("forceload add -16 -16 31 79")
        for i, name in enumerate(("Shepherd", "Watcher")):
            player = Player(self, name, self.display + i)
            self.players.append(player)
            player.start(client, folders[i], self.port)

            def joined():
                player.screen.fit()
                return player.name in self.run("list")

            # One at a time, because the first one may still have to download the sounds and languages of the game
            self.wait(f"{player.name} joins the server", joined, 900, required=True)

    def client_mods(self):
        if self.loader == "fabric":
            return [file for file in [modrinth("modmenu", self.game, "fabric")] if file]
        if self.name == "1.21.1-forge":  # The build doesn't bring JEI along for this one
            files = []
            for group, name in (("mezz/jei", "jei-1.21.1-forge"), ("net/mezzdev/config", "mezz_config-1.21.1-forge")):
                base = f"https://maven.blamejared.com/{group}/{name}"
                version = re.search(r"<release>([^<]+)</release>", fetch(f"{base}/maven-metadata.xml").decode())[1]
                files.append(download(f"{base}/{version}/{name}-{version}.jar"))
            return files
        return []

    def logs(self):
        for file in (self.server.folder / "console.log", Path(self.players[0].log.name)):
            text = file.read_text(errors="replace")
            bad = [line[:300] for line in text.splitlines() if re.search(r"(WARN|ERROR|FATAL)", line) and re.search(r"(?i)shepherdsdelight[:.]", line)]
            self.check(f"no errors or warnings about the mod in the log of the {file.parent.name}", not bad, "\n".join(bad[:10]))

    def sheets(self):
        """Puts the small pictures together, so there's less to look at."""
        for name, columns, scale in (("second-player", 2, 0.5), ("weather", 2, 0.75), ("weathervane", 3, 1), ("hand", 5, 0.5), ("tooltip", 3, 1), ("jei", 2, 0.6), ("mods", 2, 0.75)):
            pictures = [(file.stem, Image.open(file)) for file in sorted(self.pictures.glob(f"{name}-*.png"))]
            if not pictures:
                continue
            pictures = [(title, p.resize((int(p.width * scale), int(p.height * scale)))) for title, p in pictures]
            width, height = max(p.width for _, p in pictures), max(p.height for _, p in pictures) + 14
            sheet = Image.new("RGB", (width * columns, height * math.ceil(len(pictures) / columns)))
            for i, (title, picture) in enumerate(pictures):
                at = (i % columns * width, i // columns * height)
                sheet.paste(picture, (at[0], at[1] + 14))
                ImageDraw.Draw(sheet).text(at, title, "white")
            sheet.save(self.pictures / f"sheet-{name}.png")


class ServerFromGradle(Server):
    def __init__(self, launch, port):
        super().__init__(launch.folder, launch.with_arguments(launch.folder), "", port)
        self.environment = launch.environment


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="agree to the Minecraft EULA for these servers")
    parser.add_argument("--only", nargs="+", default=[], metavar="NAME", help="a Minecraft version, a loader or a full name like 26.4-fabric")
    parser.add_argument("--jobs", type=int, default=1, help="how many tests run at the same time")
    parser.add_argument("--slot", type=int, default=0, help="another number for each script that runs at the same time")
    parser.add_argument("--reuse", action="store_true", help="skip Gradle and run what it built the last time, while you work on this script")
    parser.add_argument("--list", action="store_true", help="show the names and stop")
    options = parser.parse_args()
    names = [name for name in TARGETS if not options.only or {name, *name.split("-")} & set(options.only)]
    if options.list:
        print("\n".join(names))
        return
    if not names:
        parser.error("--only doesn't match anything, see --list")
    if not options.accept_eula:
        parser.error("these servers need --accept-eula, see https://aka.ms/MinecraftEULA")
    test_jars.WORK.mkdir(parents=True, exist_ok=True)
    with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
        results = dict(zip(names, pool.map(lambda job: Test(job[1], options, options.slot + job[0]).run_all(), enumerate(names))))
    failed = [name for name, fine in results.items() if not fine]
    print(f"{len(names) - len(failed)} of {len(names)} passed" + (f", these failed: {', '.join(failed)}" if failed else ""))
    sys.exit(bool(failed))


if __name__ == "__main__":
    main()
