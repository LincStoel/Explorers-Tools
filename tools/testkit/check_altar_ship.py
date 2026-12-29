"""A Return Altar used on a ship under way, and a cairn that is part of a ship when it is assembled. Needs Sable:

    python tools/testkit/setup.py --sable
    python tools/testkit/check_altar_ship.py
"""
import math
import re
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from check_campfire_ship import ship_position
from check_return_altar import EMERALD, die, emeralds
from harness import BOT, Checks, Session, ensure_client

Y = SURFACE_Y
CAIRN = "explorerstools:cairn"
STONE = '{source:"minecraft:cobblestone",size:"large",yaw:0.0f,roll:0.5f}'
START_Z = Z0 - 6
LENGTH = 60


def build_ship(s):
    """A 5x5 raft with an altar near one corner and a cairn in another, on a strip of ice to slide along."""
    s.c("sable remove @e")
    build_overworld(s)
    s.c(f"forceload add {X0 - 6} {Z0 - 10} {X0 + 6} {Z0 + LENGTH + 10}")
    s.c(f"fill {X0 - 6} {Y - 1} {Z0 - 10} {X0 + 6} {Y - 1} {Z0 + LENGTH + 10} minecraft:blue_ice")
    s.c(f"fill {X0 - 6} {Y} {Z0 - 10} {X0 + 6} {Y + 12} {Z0 + LENGTH + 10} minecraft:air")
    s.c(f"fill {X0 - 2} {Y} {START_Z - 2} {X0 + 2} {Y} {START_Z + 2} minecraft:oak_planks")
    for i, half in enumerate(("lower", "upper")):
        s.c(f"setblock {X0 + 1} {Y + 1 + i} {START_Z} explorerstools:return_altar[facing=west,half={half}]")
    s.c(f"setblock {X0 - 2} {Y + 1} {START_Z + 2} {CAIRN}{{stones:[{','.join([STONE] * 3)}]}}")
    s.c("kill @e[type=minecraft:item]")
    s.c(f"sable assemble area {X0 - 2} {Y} {START_Z - 2} {X0 + 2} {Y + 2} {START_Z + 2}")
    time.sleep(2)


def board(s):
    x, y, z = ship_position(s)
    s.look(x - 1, Y + 1.05, z, x + 1, Y + 2.0, z, settle=2)


def sail(s, seconds):
    """Keeps the ship moving at a few blocks a second. Returns (seconds in, ship, TestBot) along the way."""
    track = []
    started = time.time()
    while time.time() - started < seconds:
        speed = float(re.search(r"Linear Velocity: \S+ \S+ (\S+)", s.c("sable info @n")).group(1))
        if speed < 2.5:
            s.c("sable physics impulse @n linear 0 0 10 global")
        st = s.state()
        track.append((round(time.time() - started, 2), tuple(round(v, 2) for v in ship_position(s)),
                      tuple(round(st[k], 2) for k in "xyz")))
        time.sleep(0.1)
    return track


def main(s=None):
    s = s or Session()
    c = Checks("altar-ship")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    s.c(f"spawnpoint {BOT} {X0} {Y} {Z0}")
    build_ship(s)
    at = ship_position(s)
    drops = s.c(f"ettest drops {X0} {Y} {START_Z} 12")
    c.check("a ship assembled with a cairn on it: no stones drop", at and "small_stone" not in drops, (at, drops))

    death = X0 + 4.5, Z0 + 6.5
    s.tp(death[0], Y, death[1])
    time.sleep(1.5)
    die(s)
    build_ship(s)
    board(s)
    s.c(f"clear {BOT}")
    s.hold(EMERALD, 20)
    s.instruct("press", "use")
    track = sail(s, 2.6)
    moved = track[-1][1][2] - track[0][1][2]
    time.sleep(2)
    st = s.state()
    c.check("the ship sailed further than the leash during the rise", moved > 4.5, track)
    c.check("the return still happens, and is charged", math.dist((st["x"], st["z"]), death) < 2 and emeralds(s) == 19,
            (st["x"], st["y"], st["z"], emeralds(s)))
    s.c("sable remove @e")
    s.c(f"forceload remove {X0 - 6} {Z0 + 12} {X0 + 6} {Z0 + LENGTH + 10}")
    s.c(f"clear {BOT}")
    build_overworld(s)
    return c.summary()


if __name__ == "__main__":
    main()
