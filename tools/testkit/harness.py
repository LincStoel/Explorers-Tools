"""Shared plumbing for the check scripts: the test server and TestBot client processes,
an RCON session with JSON helpers, the client's chat log, and PASS/FAIL recording.

Every check script writes run-test/results/<phase>/checks.json. See README.md.
"""
import json
import math
import pathlib
import subprocess
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from rcon import Rcon, wait_for_server  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
SERVER = ROOT / "run-test" / "server"
CLIENT = ROOT / "run-test" / "client"
RESULTS = ROOT / "run-test" / "results"
GRADLEW = str(ROOT / "gradlew.bat")
BOT = "TestBot"
EYE_HEIGHT = 1.62
# Detached, so a server or client started by one script outlives it.
DETACHED = getattr(subprocess, "DETACHED_PROCESS", 0) | getattr(subprocess, "CREATE_NEW_PROCESS_GROUP", 0)


def log(msg):
    line = time.strftime("%H:%M:%S ") + msg
    print(line, flush=True)
    RESULTS.mkdir(parents=True, exist_ok=True)
    with open(RESULTS / "session.log", "a", encoding="utf-8") as f:
        f.write(line + "\n")


def out_dir(name):
    d = RESULTS / name
    d.mkdir(parents=True, exist_ok=True)
    return d


class Checks:
    """PASS/FAIL list for one phase, rewritten to checks.json after every check."""

    def __init__(self, phase):
        self.phase = phase
        self.path = out_dir(phase) / "checks.json"
        self.items = []

    def check(self, name, ok, detail=""):
        self.items.append({"check": name, "ok": bool(ok), "detail": str(detail)[:500]})
        log(f"  [{'PASS' if ok else 'FAIL'}] {name} {str(detail)[:200]}")
        self.path.write_text(json.dumps(self.items, indent=1), encoding="utf-8")
        return ok

    def summary(self):
        passed = sum(1 for c in self.items if c["ok"])
        log(f"{self.phase}: {passed}/{len(self.items)} passed")
        return passed == len(self.items)


# ------------------------------------------------------------------ server

def server_up():
    try:
        Rcon(timeout=5).close()
        return True
    except (OSError, RuntimeError):
        return False


def start_server():
    """Starts runTestServer in the background (unless already up) and waits for RCON."""
    if server_up():
        return
    log("starting test server")
    RESULTS.mkdir(parents=True, exist_ok=True)
    subprocess.Popen(["cmd", "/c", GRADLEW, "runTestServer", "--console=plain"], cwd=str(ROOT),
                     stdout=open(RESULTS / "server-gradle.log", "w"), stderr=subprocess.STDOUT, creationflags=DETACHED)
    wait_for_server(timeout=1200).close()
    log("test server up")


def stop_server(timeout=180):
    if not server_up():
        return
    log("stopping test server")
    r = Rcon()
    try:
        r.cmd("stop", timeout=30)
    except (OSError, ConnectionError):
        pass
    deadline = time.time() + timeout
    while time.time() < deadline and server_up():
        time.sleep(2)
    time.sleep(8)  # let the JVM exit and release the world lock


def restart_server():
    stop_server()
    start_server()


# ------------------------------------------------------------------ session

class Session:
    def __init__(self):
        self.r = wait_for_server()
        self.world_rules()

    def c(self, command, quiet=True):
        try:
            out = self.r.cmd(command)
        except (OSError, ConnectionError):
            self.r = wait_for_server()
            out = self.r.cmd(command)
        if not quiet:
            log(f"> {command}\n  {out.strip()[:400]}")
        return out

    def json(self, command):
        out = self.c(command).strip()
        try:
            return json.loads(out)
        except json.JSONDecodeError:
            log(f"! non-JSON reply to {command}: {out[:300]}")
            return {}

    # --- TestBot

    def instruct(self, action, arg=""):
        return self.c(f"ettest instruct {BOT} {action} {arg}".rstrip())

    def state(self):
        return self.json(f"ettest state {BOT}")

    def inv(self):
        return self.json(f"ettest inv {BOT}")

    def hold(self, item, count=1, hand="main"):
        """Puts a stack in TestBot's hand. Waits for the slot to reach the client: a client that
        still sees an empty hand never sends the use packet at all."""
        out = self.c(f"ettest hold {BOT} {hand} {item} {count}")
        time.sleep(0.4)
        return out

    def saw_cooldown(self, item, timeout=1.0):
        """True if the item goes on cooldown at any point within the timeout (short cooldowns expire fast)."""
        deadline = time.time() + timeout
        while time.time() < deadline:
            if item in self.inv().get("cooldowns", {}):
                return True
            time.sleep(0.05)
        return False

    def tp(self, x, y, z, yaw=0, pitch=0, dim="minecraft:overworld"):
        return self.c(f"execute in {dim} run tp {BOT} {x} {y} {z} {yaw} {pitch}")

    def look(self, x, y, z, tx, ty, tz, dim="minecraft:overworld", settle=1.0):
        """Stand at (x, y, z) looking from eye height at (tx, ty, tz). Vanilla's
        'tp ... facing' aims from the feet, which misses targets above."""
        dx, dy, dz = tx - x, ty - (y + EYE_HEIGHT), tz - z
        yaw = math.degrees(math.atan2(dz, dx)) - 90.0
        pitch = -math.degrees(math.atan2(dy, math.hypot(dx, dz)))
        self.tp(x, y, z, round(yaw, 3), round(pitch, 3), dim)
        time.sleep(settle)

    def reset_bot(self, gamemode="survival"):
        """A clean survival bot: empty inventory, no effects, no cooldowns, full health and food."""
        for cmd in [f"gamemode {gamemode} {BOT}", f"clear {BOT}", f"effect clear {BOT}", f"ettest resetcd {BOT}",
                    f"experience set {BOT} 0 levels", f"experience set {BOT} 0 points",
                    f"effect give {BOT} minecraft:instant_health 1 10 true",
                    f"effect give {BOT} minecraft:saturation 1 10 true"]:
            self.c(cmd)
        self.instruct("release", "sneak")
        self.instruct("release", "use")

    def world_rules(self):
        for cmd in ["gamerule doDaylightCycle false", "time set 6000", "gamerule doWeatherCycle false",
                    "weather clear", "gamerule doMobSpawning false", "gamerule doFireTick false",
                    "gamerule doInsomnia false", "gamerule doPatrolSpawning false", "gamerule doTraderSpawning false",
                    "gamerule commandModificationBlockLimit 2147483647", "gamerule sendCommandFeedback true"]:
            self.c(cmd)

    def wait(self, predicate, timeout=10.0, interval=0.25):
        deadline = time.time() + timeout
        while time.time() < deadline:
            value = predicate()
            if value:
                return value
            time.sleep(interval)
        return predicate()


# ------------------------------------------------------------------ client

class Chat:
    """The client's system-chat and action-bar log (run-test/client/test-chat.txt)."""

    PATH = CLIENT / "test-chat.txt"

    def mark(self):
        return self.PATH.stat().st_size if self.PATH.exists() else 0

    def since(self, offset):
        if not self.PATH.exists():
            return ""
        with open(self.PATH, "rb") as f:
            f.seek(offset)
            return f.read().decode("utf-8", "replace")

    def wait_for(self, text, offset, timeout=8.0):
        deadline = time.time() + timeout
        while time.time() < deadline:
            if text in self.since(offset):
                return True
            time.sleep(0.25)
        return text in self.since(offset)


def client_reports(tag=None):
    path = CLIENT / "test-client.jsonl"
    if not path.exists():
        return []
    lines = [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines() if line.strip()]
    return [line for line in lines if tag is None or line.get("tag") == tag]


def client_report(s, tag, timeout=5.0):
    """Asks the client for a state report and returns it."""
    s.instruct("report", tag)
    deadline = time.time() + timeout
    while time.time() < deadline:
        found = client_reports(tag)
        if found:
            return found[-1]
        time.sleep(0.25)
    return {}


def bot_online(s):
    return BOT in s.c("list")


def close_screens(s):
    """Closes any menu a mod opens on joining, such as Punchy Moves' tutorial: while one is up, no key reaches the game."""
    def closed():
        screen = client_report(s, f"screen{time.time()}").get("screen")
        if screen not in (None, "none"):
            log(f"closing {screen}")
            s.instruct("respawn" if screen == "DeathScreen" else "escape")
        return screen == "none"
    return s.wait(closed, timeout=10, interval=0.5)


def ensure_client(s, timeout=900):
    """Launches the test client (it auto-joins as TestBot) unless TestBot is already online."""
    if bot_online(s):
        close_screens(s)
        return True
    log("launching TestBot client")
    subprocess.Popen(["cmd", "/c", GRADLEW, "runTestClient", "--console=plain"], cwd=str(ROOT),
                     stdout=open(RESULTS / "client-gradle.log", "w"), stderr=subprocess.STDOUT, creationflags=DETACHED)
    deadline = time.time() + timeout
    while time.time() < deadline:
        if bot_online(s):
            time.sleep(8)  # let the client finish loading the world
            log("TestBot joined")
            close_screens(s)
            return True
        time.sleep(3)
    log("! TestBot never joined; see run-test/results/client-gradle.log")
    return False


def quit_client(s):
    if bot_online(s):
        s.instruct("quit")
        s.wait(lambda: not bot_online(s), timeout=30, interval=1)
        time.sleep(8)  # let the client JVM exit


def relaunch_client(s):
    """Quits TestBot's client (if running) and starts a fresh one; returns once it has joined."""
    quit_client(s)
    return ensure_client(s)
