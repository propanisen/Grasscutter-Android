#!/usr/bin/env python3
"""Fill the download mirror for Android clients with the files of one game version.

Usage: python3 mirror.py [version] [options]

Without options it guides you through everything:

1. Asks where the game data comes from: the Windows game of the same version (its folder
   is enough), or an Android device with the official game (a phone with USB debugging, or
   Waydroid). The game version is read from it.
2. Asks which voice languages the mirror gets (players can use only those).
3. Game data (about 1.3 GB): it cannot be downloaded, so it is copied from the Windows game
   or the device. With a device the script waits until the game there has downloaded it;
   pick "Full Resources" in the game's download menu.
4. Graphics, audio and videos: files the device already has are copied, the rest is
   downloaded from the official server. Every file is checked against the official md5.
5. Writes OSRELAndroid<version>.json, the finished region file for the server's folder
   data/version/<version>, and region-<version>.json with only the values.

Stopping (Ctrl+C) and running the same command again goes on where it stopped.

Options:
  --device <serial>     use this adb device without asking (see: adb devices)
  --languages <list>    voice languages without asking, e.g. en,ja or all
                        (en = English, ja = Japanese, ko = Korean, zh = Chinese)
  --only res|data       do only the graphics/audio/videos or only the game data
  --windows <folder>    copy the game data from the Windows game in this folder; no
                        Android device needed
  --no-device           no device: download graphics/audio/videos only (needs the version)
  --data-from <folder>  copy the game data from a folder (the game's "files" folder
                        copied from a device) instead of over adb (needs the version)
  --parallel <n>        parallel downloads (default 4)
  --to <folder>         mirror folder (default: the folder of this script)

Runs on Linux, Windows and macOS with Python 3.8 or newer and adb (Android platform tools).
"""
import hashlib
import io
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import tarfile
import threading
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor

HERE = os.path.dirname(os.path.abspath(__file__))
PACKAGE = "com.miHoYo.GenshinImpact"
DEVICE_FILES = f"/sdcard/Android/data/{PACKAGE}/files"
# Lists the client reads; the first three name the resource files.
RES_LISTS = ["res_versions_external", "res_versions_medium", "res_versions_streaming",
             "patch_node_versions", "base_revision"]
LANGUAGES = {"en": "English(US)", "ja": "Japanese", "ko": "Korean", "zh": "Chinese"}
PLATFORM_TOOLS = "https://developer.android.com/tools/releases/platform-tools"


class Stop(Exception):
    """A problem the user can fix; printed without a traceback."""


TTY = sys.stdout.isatty()
try:
    "█░".encode(sys.stdout.encoding or "ascii")
    FULL, EMPTY = "█", "░"
except (UnicodeEncodeError, LookupError):
    FULL, EMPTY = "#", "-"


def say(text=""):
    # On a terminal, first clear a progress bar that may stand in the current line.
    print(("\r\x1b[K" if TTY else "") + text, flush=True)


def bar(fraction, width=30):
    filled = int(max(0.0, min(1.0, fraction)) * width)
    return FULL * filled + EMPTY * (width - filled)


def clock(seconds):
    seconds = int(seconds)
    return f"{seconds // 3600}:{seconds // 60 % 60:02}:{seconds % 60:02}"


def amount(done, total):
    if total >= 2**30:
        return f"{done / 2**30:.1f}/{total / 2**30:.1f} GB"
    if total >= 2**20:
        return f"{done / 2**20:.1f}/{total / 2**20:.1f} MB"
    return f"{done / 2**10:.0f}/{total / 2**10:.0f} KB"


class Progress:
    """A progress bar in one line (on a terminal), or a line every 5 % (in a log)."""

    def __init__(self, label, total):
        self.label, self.total, self.done = label, max(total, 1), 0
        self.start = self.drawn = time.time()
        self.step = -1
        self.lock = threading.Lock()

    def add(self, size):
        with self.lock:
            self.done += size
            now = time.time()
            if TTY:
                if now - self.drawn >= 0.25 or self.done >= self.total:
                    self.drawn = now
                    sys.stdout.write("\r" + self.text() + "\x1b[K")
                    sys.stdout.flush()
            elif int(self.done * 20 / self.total) != self.step:
                self.step = int(self.done * 20 / self.total)
                print(self.text(), flush=True)

    def text(self):
        fraction = self.done / self.total
        elapsed = max(time.time() - self.start, 0.001)
        speed = self.done / elapsed
        eta = clock((self.total - self.done) / speed) if speed and fraction < 1 else "0:00:00"
        return (f"{self.label} {bar(fraction)} {fraction * 100:5.1f}%  "
                f"{amount(self.done, self.total)}  "
                f"{speed / 2**20:.1f} MB/s  left {eta}")

    def finish(self):
        self.done = self.total
        if TTY:
            sys.stdout.write("\r" + self.text() + "\x1b[K\n")
            sys.stdout.flush()
        elif self.step != 20:
            print(self.text(), flush=True)


def ask(prompt):
    try:
        return input(prompt).strip()
    except EOFError:
        raise Stop("no answer (input closed).")


def interactive():
    return sys.stdin.isatty()


def known_versions():
    return sorted(f[:-5] for f in os.listdir(os.path.join(HERE, "versions")) if f.endswith(".json"))


# ---------------------------------------------------------------- arguments

def parse_args(argv):
    usage = ("Usage: python3 mirror.py [version] [--device <serial>] [--languages en,ja|all]"
             " [--only res|data] [--no-device] [--windows <folder>] [--data-from <folder>]"
             " [--parallel <n>] [--to <folder>]\nKnown versions: " + ", ".join(known_versions())
             + "\nMore: python3 mirror.py --help")
    opts = {"only": None, "data_from": None, "parallel": 4, "to": HERE, "languages": None,
            "device": True, "serial": None, "version": None, "windows": None}
    it = iter(argv)
    for a in it:
        if a in ("-h", "--help"):
            print(__doc__)
            sys.exit(0)
        if a == "--no-device":
            opts["device"] = False
        elif a in ("--only", "--data-from", "--parallel", "--to", "--languages", "--device",
                   "--windows"):
            value = next(it, None)
            if value is None:
                sys.exit(f"{a} needs a value.\n{usage}")
            if a == "--only":
                if value not in ("res", "data"):
                    sys.exit(f"--only takes res or data.\n{usage}")
                opts["only"] = value
            elif a == "--data-from":
                opts["data_from"] = os.path.abspath(value)
            elif a == "--windows":
                opts["windows"] = os.path.abspath(os.path.expanduser(value))
            elif a == "--parallel":
                opts["parallel"] = int(value)
            elif a == "--languages":
                opts["languages"] = parse_languages(value)
                if opts["languages"] is None:
                    sys.exit(f"--languages takes en, ja, ko, zh (comma-separated) or all.\n{usage}")
            elif a == "--device":
                opts["serial"] = value
            else:
                opts["to"] = os.path.abspath(value)
        elif a.startswith("-") or opts["version"]:
            sys.exit(usage)
        else:
            if a not in known_versions():
                sys.exit(f"Unknown version {a}.\n{usage}")
            opts["version"] = a
    if opts["windows"] and opts["data_from"]:
        sys.exit(f"--windows and --data-from do not go together.\n{usage}")
    if (opts["data_from"] or not opts["device"]) and not opts["version"] and not opts["windows"]:
        sys.exit(f"--no-device and --data-from need the version, e.g. python3 mirror.py 7.3.0 ...\n{usage}")
    if opts["data_from"] or opts["windows"]:
        opts["device"] = False
    return opts


def parse_languages(text):
    text = text.strip().lower()
    if text in ("all", "a", ""):
        return list(LANGUAGES.values())
    keys = [k.strip() for k in text.split(",") if k.strip()]
    if not keys or any(k not in LANGUAGES for k in keys):
        return None
    return [LANGUAGES[k] for k in dict.fromkeys(keys)]


# ---------------------------------------------------------------- choosing the device

PHONE_HELP = """
Phone or tablet: turn on USB debugging and connect it.
  1. Settings > About phone > tap "Build number" 7 times (developer options turn on).
  2. Settings > System > Developer options > turn on "USB debugging".
  3. Connect the phone to this computer by USB.
  4. On the phone, tap "Allow" for USB debugging (tick "Always allow from this computer").
"""

GAME_HELP = """
Next, on the device:
  1. Start the official game and log in with an official account (the download starts
     only after the login).
  2. In its download menu ("Select Game Resource Plan") pick "Full Resources" and confirm.
  3. Leave the game open while it downloads. This script waits and copies what it needs.
"""


def adb(*args, serial=None, **kw):
    cmd = ["adb"] + (["-s", serial] if serial else []) + list(args)
    return subprocess.run(cmd, capture_output=True, **kw)


def list_devices():
    out = adb("devices", "-l", text=True).stdout
    devices = []
    for line in out.splitlines()[1:]:
        parts = line.split()
        if len(parts) < 2:
            continue
        info = dict(p.split(":", 1) for p in parts[2:] if ":" in p)
        devices.append({"serial": parts[0], "state": parts[1],
                        "name": info.get("model", "").replace("_", " ")})
    return devices


def game_version(serial):
    r = adb("shell", f"dumpsys package {PACKAGE} | grep -m1 versionName", serial=serial, text=True)
    return r.stdout.strip().replace("versionName=", "") or None


def yes(prompt, default=True):
    answer = ask(prompt + (" [Y/n]: " if default else " [y/N]: ")).lower()
    return default if not answer else answer in ("y", "yes", "j", "ja")


def wait_ready(serial, what):
    """Waits until the device allowed USB debugging; returns False if it went away."""
    told = False
    for _ in range(120):
        state = next((d["state"] for d in list_devices() if d["serial"] == serial), None)
        if state == "device":
            return True
        if state is None:
            return False
        if not told:
            say(f"{what} asks to allow USB debugging: tap \"Allow\" there (tick \"Always allow "
                "from this computer\" so it does not ask again). Waiting...")
            told = True
        time.sleep(2)
    raise Stop(f"USB debugging was not allowed on {what}.")


# Waydroid

def waydroid_status():
    out = subprocess.run(["waydroid", "status"], capture_output=True, text=True).stdout
    running = re.search(r"Session:\s*RUNNING", out) is not None
    ip = re.search(r"IP address:\s*([0-9.]+)", out)
    return running, ip.group(1) if ip else None


def waydroid_device():
    if not shutil.which("waydroid"):
        raise Stop("Waydroid is not installed on this computer (see https://waydro.id).")
    running, ip = waydroid_status()
    if not running:
        if not yes("Waydroid is not running. Start it now?"):
            raise Stop("start Waydroid and run the same command again.")
        subprocess.Popen(["waydroid", "show-full-ui"], stdout=subprocess.DEVNULL,
                         stderr=subprocess.DEVNULL, start_new_session=True)
        say("Starting Waydroid...")
    serial = None
    for _ in range(90):  # up to 3 minutes for Android to boot
        running, ip = waydroid_status()
        if running and ip:
            serial = f"{ip}:5555"
            adb("connect", serial, text=True, timeout=30)
            if any(d["serial"] == serial for d in list_devices()):
                break
        time.sleep(2)
    else:
        raise Stop("could not connect to Waydroid over adb. Is Waydroid open? In Waydroid: "
                   "Settings > About > tap \"Build number\" 7 times, then Developer options > "
                   "USB debugging on.")
    if not wait_ready(serial, "Waydroid"):
        raise Stop("Waydroid went away while waiting.")
    return serial


# Phone

def phone_device():
    say(PHONE_HELP)
    shown = None
    while True:
        usb = [d for d in list_devices() if ":" not in d["serial"]]  # not network devices
        ready = [d for d in usb if d["state"] == "device"]
        if len(ready) == 1 and len(usb) == 1:
            return ready[0]["serial"]
        if len(ready) > 1:
            say("\nMore than one phone is connected:")
            for n, d in enumerate(ready, 1):
                say(f"  {n}  {d['name'] or d['serial']}  ({d['serial']})")
            while True:
                answer = ask("Which one? ")
                if answer.isdigit() and 1 <= int(answer) <= len(ready):
                    return ready[int(answer) - 1]["serial"]
        state = ("unauthorized" if any(d["state"] == "unauthorized" for d in usb)
                 else usb[0]["state"] if usb else None)
        if state != shown:
            say({None: "Waiting for a phone over USB... (Ctrl+C stops)",
                 "unauthorized": "Phone found. Tap \"Allow\" on the phone for USB debugging.",
                 }.get(state, f"Phone found, but it is {state}; unplug it and plug it in again."))
            shown = state
        time.sleep(2)


def ensure_game(serial, version):
    """Checks that the official game is installed, then offers to start it."""
    installed = game_version(serial)
    if not installed:
        raise Stop(f"the official game ({PACKAGE}) is not installed on the device. Install it "
                   "first (Play Store, or the APK of the version you want), then run the same "
                   "command again.")
    if version and not installed.startswith(version + "_"):
        raise Stop(f"the device has the game {installed}, not {version}.")
    have_data = adb("shell", f"ls '{DEVICE_FILES}/data_versions_persist'", serial=serial,
                    text=True).returncode == 0
    if not have_data:
        say(GAME_HELP)
        if yes("Start the game on the device now?"):
            adb("shell", f"monkey -p {PACKAGE} -c android.intent.category.LAUNCHER 1", serial=serial)
    return installed


def pick_source():
    """Asks where the game data comes from; returns "windows", "phone" or "waydroid"."""
    say("""
Where does the game data come from? It has to be the same game version as the mirror.
  1  The Windows game on this computer (only its folder is needed; the easiest way)
  2  Phone or tablet with the official game (USB)
  3  Waydroid on this computer with the official game (Linux)""")
    while True:
        answer = ask("Choice [1/2/3]: ")
        if answer in ("1", "2", "3"):
            return ("windows", "phone", "waydroid")[int(answer) - 1]


def ask_windows_folder():
    while True:
        folder = os.path.expanduser(ask("Folder of the Windows game (with its .exe file): ").strip("\"' "))
        try:
            return WindowsGame(folder)
        except Stop as s:
            say(str(s))


def pick_device(opts, kind=None):
    if not shutil.which("adb"):
        raise Stop("adb was not found. Install the Android platform tools and make sure adb is "
                   f"on your PATH: {PLATFORM_TOOLS}")
    adb("start-server")
    if opts["serial"]:
        state = adb("get-state", serial=opts["serial"], text=True).stdout.strip()
        if state != "device":
            raise Stop(f"device {opts['serial']} is not ready ({state or 'not found'}).")
        return opts["serial"]
    if not interactive():
        ready = [d for d in list_devices() if d["state"] == "device"]
        if len(ready) == 1:
            return ready[0]["serial"]
        raise Stop("not exactly one ready adb device; pick one with --device <serial>.")
    say("""
Before you start: install the OFFICIAL game on the device (not our Grasscutter app),
from the Play Store or as the APK of the version you want. No root is needed.""")
    serial = phone_device() if kind == "phone" else waydroid_device()
    say(f"Connected: {serial}")
    return serial


# ---------------------------------------------------------------- where the game files are

class Adb:
    """Reads the game's files on an Android device over adb; no root needed."""

    def __init__(self, serial):
        self.serial = serial

    def exists(self, rel):
        r = adb("shell", f"test -f '{DEVICE_FILES}/{rel}' && echo yes", serial=self.serial, text=True)
        return r.stdout.strip() == "yes"

    def read(self, rel):
        r = adb("exec-out", "cat", f"{DEVICE_FILES}/{rel}", serial=self.serial)
        if r.returncode != 0:
            raise Stop(f"could not read {rel} over adb.")
        return r.stdout

    def used_gb(self):
        r = adb("shell", f"du -sk '{DEVICE_FILES}'", serial=self.serial, text=True)
        first = r.stdout.split()[:1]
        return int(first[0]) / 2**20 if first and first[0].isdigit() else None

    def voices(self):
        r = adb("shell", f"ls '{DEVICE_FILES}/AudioAssets'", serial=self.serial, text=True)
        return [lang for lang in LANGUAGES.values() if lang in r.stdout.split()]

    def sizes(self, rels):
        """{rel: size} for the ones of rels (below the game's files folder) that exist."""
        script = "".join(f"[ -f '{r}' ] && stat -c '%s %n' '{r}'\n" for r in rels)
        r = adb("shell", f"cd '{DEVICE_FILES}' && sh", serial=self.serial, input=script, text=True)
        out = {}
        for line in r.stdout.splitlines():
            size, _, name = line.strip().partition(" ")
            if size.isdigit():
                out[name] = int(size)
        return out

    def copy(self, rels, target, strip="", progress=None):
        # tar streams in batches instead of one adb call per file.
        rels = list(rels)
        for i in range(0, len(rels), 200):
            batch = [r[len(strip):] if strip else r for r in rels[i:i + 200]]
            command = (f"cd '{DEVICE_FILES}/{strip}' && tar -cf - "
                       + " ".join(f"'{r}'" for r in batch))
            p = subprocess.Popen(["adb", "-s", self.serial, "exec-out", command],
                                 stdout=subprocess.PIPE)
            with tarfile.open(fileobj=p.stdout, mode="r|") as tar:
                for member in tar:
                    try:
                        tar.extract(member, target, filter="data")
                    except TypeError:  # Python older than 3.12
                        tar.extract(member, target)
                    if progress and member.isfile():
                        progress.add(member.size)
            if p.wait() != 0:
                raise Stop("copying over adb failed.")


class Folder:
    """Reads the game's files from a folder on this computer."""

    def __init__(self, root):
        if not os.path.isdir(root):
            raise Stop(f"{root} is not a folder, or it cannot be read.")
        self.root = root

    def exists(self, rel):
        return os.path.isfile(os.path.join(self.root, rel))

    def read(self, rel):
        with open(os.path.join(self.root, rel), "rb") as f:
            return f.read()

    def sizes(self, rels):
        return {r: os.path.getsize(os.path.join(self.root, r)) for r in rels if self.exists(r)}

    def copy(self, rels, target, strip="", progress=None):
        for r in rels:
            dest = os.path.join(target, r[len(strip):] if strip else r)
            os.makedirs(os.path.dirname(dest), exist_ok=True)
            shutil.copyfile(os.path.join(self.root, r), dest)
            if progress:
                progress.add(os.path.getsize(dest))


class WindowsGame(Folder):
    """Reads the game data the Windows game was installed with.

    The game data is the same for every platform (its folder on the server is called
    "General"): the same files in the same format, only from another revision. Later
    downloads of the Windows game (its Persistent folder) are left out on purpose, so
    every installation of one version gives the same files.
    """

    LISTS = {"data_versions_persist": "data_versions_streaming",
             "silence_data_versions_persist": "silence_versions_streaming"}

    def __init__(self, root):
        for sub in ("", "GenshinImpact_Data", "YuanShen_Data"):
            folder = os.path.join(root, sub, "StreamingAssets")
            if os.path.isfile(os.path.join(folder, "data_versions_streaming")):
                super().__init__(folder)
                return
        raise Stop(f"{root} is not the folder of the Windows game (the one with the game's .exe "
                   "file).")

    def path(self, rel):
        return self.LISTS.get(rel, rel)

    def exists(self, rel):
        return super().exists(self.path(rel))

    def read(self, rel):
        return super().read(self.path(rel))

    def revision(self, name):
        try:
            text = self.read(f"AssetBundles/{name}_revision").decode().strip()
        except (OSError, UnicodeDecodeError):
            text = ""
        if not text.isdigit():
            raise Stop(f"the Windows game has no readable {name}_revision file.")
        return int(text)

    def version(self):
        """The known game version whose Windows release has this game data, or None."""
        found = self.revision("data")
        for version in known_versions():
            with open(os.path.join(HERE, "versions", version + ".json")) as f:
                if json.load(f).get("windowsData") == found:
                    return version
        return None

    def check(self):
        """Every file must be the original one: a changed file would go to every player."""
        for name in self.LISTS:
            entries = read_list(self.read(name))
            progress = Progress("Checking the Windows game", sum(e["fileSize"] for e in entries))
            bad = []
            for e in entries:
                path = os.path.join(self.root, "AssetBundles", e["remoteName"])
                if not os.path.isfile(path) or md5_of(path) != e["md5"]:
                    bad.append(e["remoteName"])
                progress.add(e["fileSize"])
            progress.finish()
            if bad:
                raise Stop(f"{len(bad)} game data file(s) of the Windows game are missing or "
                           f"changed, e.g. {bad[0]}. Repair the game first.")


# ---------------------------------------------------------------- checksums

def md5_of(path):
    h = hashlib.md5()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


_P1, _P2, _P3, _P4, _P5 = (11400714785074694791, 14029467366897019727, 1609587929392839161,
                           9650029242287828579, 2870177450012600261)
_M = (1 << 64) - 1


def _rotl(x, r):
    return ((x << r) | (x >> (64 - r))) & _M


def _round(acc, value):
    return (_rotl((acc + value * _P2) & _M, 31) * _P1) & _M


def xxh64(data, seed=0):
    """xxHash64, the "hash" field of the client's file lists (only used for small files)."""
    n, i = len(data), 0
    if n >= 32:
        v = [(seed + _P1 + _P2) & _M, (seed + _P2) & _M, seed, (seed - _P1) & _M]
        while i <= n - 32:
            for k, word in enumerate(struct.unpack_from("<4Q", data, i)):
                v[k] = _round(v[k], word)
            i += 32
        h = (_rotl(v[0], 1) + _rotl(v[1], 7) + _rotl(v[2], 12) + _rotl(v[3], 18)) & _M
        for x in v:
            h = ((h ^ _round(0, x)) * _P1 + _P4) & _M
    else:
        h = (seed + _P5) & _M
    h = (h + n) & _M
    while i + 8 <= n:
        h ^= _round(0, struct.unpack_from("<Q", data, i)[0])
        h = (_rotl(h, 27) * _P1 + _P4) & _M
        i += 8
    if i + 4 <= n:
        h ^= (struct.unpack_from("<I", data, i)[0] * _P1) & _M
        h = (_rotl(h, 23) * _P2 + _P3) & _M
        i += 4
    while i < n:
        h ^= (data[i] * _P5) & _M
        h = (_rotl(h, 11) * _P1) & _M
        i += 1
    h ^= h >> 33
    h = (h * _P2) & _M
    h ^= h >> 29
    h = (h * _P3) & _M
    h ^= h >> 32
    return f"{h:016x}"


def list_entry(name, data):
    return {"remoteName": name, "md5": hashlib.md5(data).hexdigest(), "hash": xxh64(data),
            "fileSize": len(data)}


# ---------------------------------------------------------------- game data

def data_sets(opts):
    cfg = opts["cfg"]
    base = os.path.join(opts["to"], "client_design_data", cfg["branch"])
    return [("data_versions", os.path.join(
                base, f"output_{cfg['data']['version']}_{cfg['data']['suffix']}",
                "client", "General", "AssetBundles")),
            ("silence_data_versions", os.path.join(
                base, f"output_{cfg['silence']['version']}_{cfg['silence']['suffix']}",
                "client_silence", "General", "AssetBundles"))]


def read_list(raw):
    return [json.loads(line) for line in io.StringIO(raw.decode()) if line.strip()]


def game_data(opts, src):
    say(f"\n== Game data of {opts['version']}")
    sets = data_sets(opts)
    # Wait until the game downloaded every file its lists name. A file whose size differs
    # from the list is accepted only once its size stays the same between two checks
    # (some files come from the APK in an older revision and are never downloaded again).
    shown, before = None, None
    while True:
        state = []
        for list_base, _ in sets:
            name = (list_base + "_persist" if src.exists(list_base + "_persist")
                    else list_base + "_remote")
            if not src.exists(name):
                state.append((list_base, name, None, {}))
                continue
            entries = read_list(src.read(name))
            sizes = src.sizes(["AssetBundles/" + e["remoteName"] for e in entries])
            state.append((list_base, name, entries, sizes))
        now = {r: s for st in state for r, s in st[3].items()}
        complete = all(st[2] is not None and len(st[3]) == len(st[2]) for st in state)
        odd = [r for st in state if st[2] for e in st[2]
               for r in ["AssetBundles/" + e["remoteName"]] if r in st[3] and st[3][r] != e["fileSize"]]
        if complete and (not odd or isinstance(src, Folder)
                         or (before and all(before.get(r) == now[r] for r in odd))):
            break
        if isinstance(src, Folder):
            raise Stop("the folder does not hold all game data files.")
        if complete and before is None:
            # Everything is there; only the files whose size differs from the list are checked
            # once more, to be sure the game is not still writing them.
            before = now
            time.sleep(5)
            continue
        text = ", ".join(f"{st[0]}: " + ("no list yet" if st[2] is None else f"{len(st[3])}/{len(st[2])}")
                         for st in state)
        if shown is None:
            say("The game on the device has not downloaded the game data yet; it comes at the very end")
            say("of its download. Keep the game open and downloading (\"Full Resources\"). This is")
            say("checked every 30 seconds; Ctrl+C stops, and the same command goes on later.")
        used = src.used_gb()
        have = sum(len(st[3]) for st in state)
        need = sum(len(st[2]) for st in state if st[2] is not None)
        line = (time.strftime("%H:%M ") + "Game data on the device "
                + (f"{bar(have / need)} {have}/{need} files" if need else "no list yet")
                + (f"  (device: {used:.1f} GB downloaded)" if used is not None else ""))
        if TTY:
            sys.stdout.write("\r" + line + "\x1b[K")
            sys.stdout.flush()
        elif text != shown:
            print(line, flush=True)
        shown = text
        before = now
        time.sleep(30)

    if shown is not None:
        say("Game data on the device: complete.")
    for (list_base, name, entries, _), (_, target) in zip(state, sets):
        os.makedirs(target, exist_ok=True)
        progress = Progress(f"Copying {list_base:21}", sum(e["fileSize"] for e in entries))
        src.copy(["AssetBundles/" + e["remoteName"] for e in entries], target,
                 strip="AssetBundles/", progress=progress)
        progress.finish()
        raw = src.read(name)
        # Keep the list byte for byte (it uses \r\n) except for the changed entries.
        lines = [line for line in raw.decode().splitlines(keepends=True) if line.strip()]
        changed = []
        for k, e in enumerate(entries):
            path = os.path.join(target, e["remoteName"])
            with open(path, "rb") as f:
                data = f.read()
            if len(data) != e["fileSize"] or hashlib.md5(data).hexdigest() != e["md5"]:
                fixed = dict(e, md5=hashlib.md5(data).hexdigest(), hash=xxh64(data),
                             fileSize=len(data))
                end = lines[k][len(lines[k].rstrip("\r\n")):]
                lines[k] = json.dumps(fixed) + end
                changed.append(f"{e['remoteName']} ({len(data)} bytes, list says {e['fileSize']})")
        with open(os.path.join(target, "data_versions"), "wb") as f:
            f.write("".join(lines).encode() if changed else raw)
        if changed:
            # Without this the client never accepts the older file and stops with error -9011.
            with open(os.path.join(target, "data_versions.official"), "wb") as f:
                f.write(raw)
            say(f"{list_base}: the device has an older revision of {len(changed)} file(s); the list "
                "was changed to match (the official list is kept as data_versions.official):")
            for c in changed:
                say(f"  {c}")
        say(f"{list_base}: {len(entries)} files copied to {target}")
    say("Game data complete." if isinstance(src, WindowsGame)
        else "Game data complete. Keep this copy: it cannot be downloaded.")


# ---------------------------------------------------------------- resources

def rel_path(name):
    """Path of a listed resource below client/Android (and below the game's files folder)."""
    if name.endswith(".pck"):
        return "AudioAssets/" + name
    if name.endswith(".usm") or name.endswith(".cuepoint"):
        return "VideoAssets/" + name
    if name.startswith("blocks/"):
        return "AssetBundles/" + name
    return name


def res_root(opts):
    cfg = opts["cfg"]
    rel = f"output_{cfg['res']['version']}_{cfg['res']['suffix']}/client/Android"
    return (f"{cfg['res']['officialBase']}/{cfg['branch']}/{rel}",
            os.path.join(opts["to"], "client_game_res", cfg["branch"], rel))


def res_lists(opts):
    cfg = opts["cfg"]
    if not cfg["res"].get("suffix"):
        raise Stop(f"{opts['version']}: the resource suffix is not known yet, so the files "
                   f"cannot be downloaded. {cfg['res'].get('note', '')}")
    base, root = res_root(opts)
    os.makedirs(root, exist_ok=True)
    for name in RES_LISTS[:-1]:
        try:
            urllib.request.urlretrieve(base + "/" + name, os.path.join(root, name))
        except Exception as e:
            raise Stop(f"could not get the list {name} from the official server: {e}")
    # The official base_revision is empty; the client keeps "<version> <suffix>",
    # and that is the md5 the region file names.
    with open(os.path.join(root, "base_revision"), "w") as f:
        f.write(f"{cfg['res']['version']} {cfg['res']['suffix']}")
    entries = {}
    for name in RES_LISTS[:3]:
        with open(os.path.join(root, name)) as f:
            for line in f:
                if line.strip():
                    e = json.loads(line)
                    # svc_catalog is kept outside the game's folder ("../svc_catalog"); the
                    # official server does not offer it here (404), and the 7.2 mirror works
                    # without it.
                    if not e.get("localName", "").startswith("../"):
                        entries[e["remoteName"]] = e
    return base, root, entries


def language_of(name):
    first = name.split("/")[0]
    return first if first in LANGUAGES.values() else None


def choose_languages(opts, entries):
    if opts["languages"] is not None:
        return opts["languages"]
    if not interactive():
        return list(LANGUAGES.values())
    sizes = {}
    for e in entries.values():
        lang = language_of(e["remoteName"])
        if lang:
            sizes[lang] = sizes.get(lang, 0) + e["fileSize"]
    rest = sum(e["fileSize"] for e in entries.values() if not language_of(e["remoteName"]))
    say(f"\nThe mirror always gets everything except voices ({rest / 2**30:.1f} GB), so players can")
    say("pick Basic or Full Resources in the game. Which voice languages should it get?")
    say("Players can only use the ones you pick; at least one is needed.")
    for key, lang in LANGUAGES.items():
        say(f"  {key}  {lang:12} {sizes.get(lang, 0) / 2**30:5.1f} GB")
    say(f"  all              {sum(sizes.values()) / 2**30:5.1f} GB  (recommended)")
    while True:
        chosen = parse_languages(ask("Languages, e.g. en or en,ja [all]: "))
        if chosen:
            return chosen
        say("Please type en, ja, ko, zh (comma-separated) or all.")


def done_names(opts):
    path = os.path.join(opts["to"], f"done-{opts['version']}.txt")
    return path, (set(open(path).read().split("\n")) if os.path.exists(path) else set())


def check_space(opts, entries, languages):
    _, done = done_names(opts)
    need = sum(e["fileSize"] for n, e in entries.items()
               if n not in done and (language_of(n) is None or language_of(n) in languages))
    need += 2 * 2**30  # game data and some room
    os.makedirs(opts["to"], exist_ok=True)
    free = shutil.disk_usage(opts["to"]).free
    say(f"\nNeeded: about {need / 2**30:.0f} GB, free in {opts['to']}: {free / 2**30:.0f} GB.")
    if free < need:
        say("Not enough space for everything.")
        if interactive() and ask("Go on anyway? [y/N]: ").lower() not in ("y", "yes"):
            raise Stop("stopped: not enough space. Use --to <folder> on a bigger disk.")


def resources(opts, src, base, root, entries, languages):
    say(f"\n== Graphics, audio and videos of {opts['version']} into {root}")
    wanted = {n: e for n, e in entries.items()
              if language_of(n) is None or language_of(n) in languages}
    done_file, done = done_names(opts)
    lock = threading.Lock()

    def mark(name):
        with lock, open(done_file, "a") as f:
            f.write(name + "\n")
        done.add(name)

    todo = [e for n, e in wanted.items() if n not in done]
    if src and todo:
        have = src.sizes([rel_path(e["remoteName"]) for e in todo])
        take = [e for e in todo if have.get(rel_path(e["remoteName"])) == e["fileSize"]]
        if take:
            size = sum(e["fileSize"] for e in take)
            say(f"Copying {len(take)} files ({size / 2**30:.1f} GB) the device already has...")
            progress = Progress("Copying from device", size)
            for i in range(0, len(take), 200):
                batch = take[i:i + 200]
                src.copy([rel_path(e["remoteName"]) for e in batch], root, progress=progress)
                for e in batch:
                    path = os.path.join(root, rel_path(e["remoteName"]))
                    if md5_of(path) == e["md5"]:
                        mark(e["remoteName"])
                    else:
                        os.remove(path)  # another revision on the device; downloaded below
            progress.finish()
            todo = [e for e in todo if e["remoteName"] not in done]
    total = sum(e["fileSize"] for e in todo)
    say(f"{len(wanted)} files wanted, {len(todo)} to download, {total / 2**30:.1f} GB")
    failed = []
    progress = Progress("Downloading", total)

    def fetch(entry):
        name = entry["remoteName"]
        dest = os.path.join(root, rel_path(name))
        os.makedirs(os.path.dirname(dest), exist_ok=True)
        tmp = dest + ".part"
        try:
            md5 = hashlib.md5()
            with urllib.request.urlopen(base + "/" + rel_path(name), timeout=60) as r, \
                    open(tmp, "wb") as f:
                for chunk in iter(lambda: r.read(1 << 20), b""):
                    f.write(chunk)
                    md5.update(chunk)
                    progress.add(len(chunk))
            if md5.hexdigest() != entry["md5"]:
                raise ValueError("md5 mismatch")
        except Exception as e:
            if os.path.exists(tmp):
                progress.add(-os.path.getsize(tmp))
                os.remove(tmp)
            say(f"FAILED {name}: {e}")
            failed.append(name)
            return 0
        os.replace(tmp, dest)
        mark(name)
        return entry["fileSize"]

    if todo:
        with ThreadPoolExecutor(opts["parallel"]) as pool:
            list(pool.map(fetch, todo))
        progress.finish()
    if failed:
        raise Stop(f"{len(failed)} files failed; start the same command again to retry them.")
    missing = [lang for lang in LANGUAGES.values() if lang not in languages]
    say("Graphics, audio and videos complete."
        + (f" Not in the mirror: {', '.join(missing)} voices." if missing else ""))


# ---------------------------------------------------------------- final check

def verify(opts, entries, languages, do_res, do_data):
    """Checks that every file the mirror needs is there with the size its list names."""
    say("\n== Checking the mirror")
    ok = True
    if do_res and entries:
        _, root = res_root(opts)
        wanted = [e for n, e in entries.items()
                  if language_of(n) is None or language_of(n) in languages]
        bad = [e["remoteName"] for e in wanted
               if not os.path.isfile(os.path.join(root, rel_path(e["remoteName"])))
               or os.path.getsize(os.path.join(root, rel_path(e["remoteName"]))) != e["fileSize"]]
        missing_lists = [n for n in RES_LISTS if not os.path.isfile(os.path.join(root, n))]
        say(f"Graphics, audio, videos: {len(wanted) - len(bad)}/{len(wanted)} files"
            + (f", lists missing: {', '.join(missing_lists)}" if missing_lists else ""))
        for n in bad[:10]:
            say(f"  missing or wrong size: {n}")
        ok = ok and not bad and not missing_lists
    if do_data:
        for list_base, target in data_sets(opts):
            path = os.path.join(target, "data_versions")
            if not os.path.isfile(path):
                say(f"{list_base}: missing")
                ok = False
                continue
            with open(path, "rb") as f:
                listed = read_list(f.read())
            bad = [e["remoteName"] for e in listed
                   if not os.path.isfile(os.path.join(target, e["remoteName"]))
                   or os.path.getsize(os.path.join(target, e["remoteName"])) != e["fileSize"]]
            say(f"{list_base}: {len(listed) - len(bad)}/{len(listed)} files")
            ok = ok and not bad
    say("Everything is there." if ok else "Not everything is there yet.")
    return ok


# ---------------------------------------------------------------- region values

def region_values(opts):
    """Writes the values the server's region file (OSRELAndroid<version>.json) needs."""
    cfg = opts["cfg"]
    out = {}
    _, root = res_root(opts) if cfg["res"].get("suffix") else (None, None)
    if root and all(os.path.exists(os.path.join(root, n)) for n in RES_LISTS):
        lists = {}
        for n in RES_LISTS:
            with open(os.path.join(root, n), "rb") as f:
                lists[n] = list_entry(n, f.read())
        order = [dict(lists["res_versions_external"], remoteName="res_versions_remote"),
                 lists["res_versions_external"], lists["base_revision"],
                 lists["res_versions_medium"], lists["res_versions_streaming"],
                 lists["patch_node_versions"]]
        out["ResVersionConfig"] = {"Branch": cfg["branch"], "VersionSuffix": cfg["res"]["suffix"],
                                   "Version": int(cfg["res"]["version"]),
                                   "Md5": "\n".join(json.dumps(e) for e in order)}
    for (list_base, target), key, field in zip(data_sets(opts), ("data", "silence"),
                                               ("ClientData", "ClientSilenceData")):
        path = os.path.join(target, "data_versions")
        if os.path.exists(path):
            with open(path, "rb") as f:
                out[field + "Version"] = int(cfg[key]["version"])
                out[field + "Md5"] = json.dumps(list_entry("data_versions", f.read()))
            out["Client" + ("Silence" if key == "silence" else "") + "VersionSuffix"] = cfg[key]["suffix"]
    if not out:
        return
    path = os.path.join(opts["to"], f"region-{opts['version']}.json")
    with open(path, "w") as f:
        json.dump(out, f, indent=4)
        f.write("\n")
    say(f"\nValues for the server's region file (RegionInfo of OSRELAndroid{opts['version']}.json) "
        f"written to {path}.")
    needed = ("ResVersionConfig", "ClientDataVersion", "ClientSilenceDataVersion")
    if not all(k in out for k in needed):
        return
    branch = cfg["branch"]
    info = {"ResourceUrl": "{mirror}/client_game_res/" + branch,
            "NextResourceUrl": "{mirror}/client_game_res/" + branch,
            "ResourceUrlBak": branch, "ResourceUrlBackup": "",
            "DataUrl": "{mirror}/client_design_data/" + branch, "DataUrlBackup": "",
            "NextResVersionConfig": {"Branch": branch, "Md5": "0", "ReleaseTotalSize": "0",
                                     "Relogin": False, "Version": 0}}
    info.update(out)
    info["ResVersionConfig"] = dict(out["ResVersionConfig"], ReleaseTotalSize="0", Relogin=False)
    # The server puts its own address in.
    info.update({"GameBiz": "hk4e_global", "AreaType": "OVERSEAS", "UseGateserverDomainName": False,
                 "GateserverIp": "127.0.0.1", "GateserverPort": 22102, "PrivacyPolicyUrl": "",
                 "CdkeyUrl": ""})
    name = f"OSRELAndroid{opts['version']}.json"
    with open(os.path.join(opts["to"], name), "w") as f:
        json.dump({"RegionInfo": info, "Retcode": 0}, f, indent=4)
        f.write("\n")
    say(f"The finished region file is {os.path.join(opts['to'], name)}. Copy it into the server's "
        f"folder data/version/{opts['version']} and restart the server.")


# ---------------------------------------------------------------- main

def main():
    opts = parse_args(sys.argv[1:])
    do_res = opts["only"] in (None, "res")
    do_data = opts["only"] in (None, "data")
    problems = []

    src = kind = None
    if opts["windows"]:
        src = WindowsGame(opts["windows"])
    elif opts["device"] and not opts["serial"] and interactive():
        kind = pick_source()
        if kind == "windows":
            src = ask_windows_folder()
    if src:
        found = src.version()
        if not found:
            raise Stop(f"this Windows game has the game data {src.revision('data')}, which belongs "
                       f"to none of the known versions ({', '.join(known_versions())}).")
        if opts["version"] and found != opts["version"]:
            raise Stop(f"this is the Windows game {found}, not {opts['version']}.")
        opts["version"] = found
        say(f"\nUsing the game data of the Windows game {found} in {src.root}.")
    elif opts["data_from"]:
        src = Folder(opts["data_from"])
    elif opts["device"]:
        serial = pick_device(opts, kind)
        installed = ensure_game(serial, opts["version"]) if interactive() else game_version(serial)
        if not installed:
            raise Stop("the official game is not installed on the device.")
        detected = installed.split("_")[0]
        if opts["version"] and detected != opts["version"]:
            raise Stop(f"the device has the game {installed}, not {opts['version']}.")
        if detected not in known_versions():
            raise Stop(f"the device has the game {installed}; versions/{detected}.json does not "
                       f"exist. Known versions: {', '.join(known_versions())}.")
        opts["version"] = detected
        src = Adb(serial)
        say(f"\nUsing {serial} with the game {installed}.")
    opts["cfg"] = json.load(open(os.path.join(HERE, "versions", opts["version"] + ".json")))
    if isinstance(src, WindowsGame):
        # Its own revision numbers, so it never mixes with a copy from a device.
        for key in ("data", "silence"):
            opts["cfg"][key]["version"] = src.revision(key)

    base = root = entries = languages = None
    if do_res:
        try:
            base, root, entries = res_lists(opts)
            languages = choose_languages(opts, entries)
            if isinstance(src, Adb):
                on_device = src.voices()
                say("Voices on the device: " + (", ".join(on_device) or "none yet") + ".")
                rest = [lang for lang in languages if lang not in on_device]
                if rest:
                    say("Downloaded from the official server instead: " + ", ".join(rest) + ".")
            check_space(opts, entries, languages)
        except Stop as s:
            say(f"ERROR (graphics, audio, videos): {s}")
            problems.append("graphics, audio, videos")
            do_res = False

    if do_data:
        if src:
            try:
                if isinstance(src, WindowsGame):
                    src.check()
                game_data(opts, src)
            except Stop as s:
                say(f"ERROR (game data): {s}")
                problems.append("game data")
        else:
            say("Game data skipped (--no-device).")
            problems.append("game data")

    if do_res:
        try:
            resources(opts, None if isinstance(src, WindowsGame) else src, base, root, entries, languages)
        except Stop as s:
            say(f"ERROR (graphics, audio, videos): {s}")
            problems.append("graphics, audio, videos")

    if not verify(opts, entries, languages, do_res, do_data):
        problems.append("check")
    region_values(opts)
    if problems:
        say(f"\nNot complete: {', '.join(dict.fromkeys(problems))}. Fix the error above and run the "
            "same command again; finished files are kept.")
        sys.exit(1)
    say(f"\nDone. The mirror of {opts['version']} is in {opts['to']}.")


if __name__ == "__main__":
    try:
        main()
    except Stop as s:
        say(f"ERROR: {s}")
        sys.exit(1)
    except KeyboardInterrupt:
        say("\nStopped. Run the same command again to go on; finished files are kept.")
        sys.exit(130)
