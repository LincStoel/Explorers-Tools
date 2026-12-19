"""Campfire respawn on Sable ships (the physics ships Create Aeronautics builds on). Needs Sable in the test run:

    python tools/testkit/setup.py --sable
    python tools/testkit/check_campfire_ship.py

Sable keeps a spawn point set on a ship as a point on the ship and hands it back on respawn without asking the block,
so these check that explorerstools puts the campfire's rules back: TestBot wakes beside the fire (not in it), on the
ship wherever it has moved and however it is turned, and not at all once the fire is out or broken or its dimension
is off the list. Also with the ship parked out of range, so that Sable has unloaded it by the time TestBot dies.

The raft is 5x5 planks with the campfire in the middle, so the campfire stays straight above the ship's centre
(what /sable info reports) when the ship turns about the vertical.
"""
import re
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from check_campfire_respawn import die_and_respawn
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

DIMS = "campfireRespawn.dimensions"
OVERWORLD = "minecraft:overworld"


def ship_position(s):
    out = s.c("sable info @n")
    m = re.search(r"Position: (\S+) (\S+) (\S+)", out)
    return tuple(float(v) for v in m.groups()) if m else None


def build_raft(s):
    s.c("sable remove @e")
    build_overworld(s)
    y = SURFACE_Y
    s.c(f"fill {X0 - 2} {y} {Z0 - 2} {X0 + 2} {y} {Z0 + 2} minecraft:oak_planks")
    s.c(f"setblock {X0} {y + 1} {Z0} minecraft:campfire[lit=true]")
    out = s.c(f"sable assemble area {X0 - 2} {y} {Z0 - 2} {X0 + 2} {y + 1} {Z0 + 2}")
    time.sleep(2)
    return "Assembled" in out


def click_fire(s):
    """From 4 blocks south-west of the ship's centre, look at the campfire on it and press use."""
    sx, sy, sz = ship_position(s)
    s.look(sx - 3, SURFACE_Y, sz - 3, sx, sy + 0.75, sz, settle=2)
    hit = client_report(s, f"ship-aim-{time.time()}").get("hit", "")
    s.instruct("press", "use")
    time.sleep(1.5)
    return hit


LOST = "put out, broken or boxed in"


def woke_beside_fire(s, st):
    """Within 2.5 blocks of the fire, but not on top of its block. False if the ship isn't loaded."""
    ship = ship_position(s)
    if ship is None:
        return False
    sx, _, sz = ship
    dx, dz = st["x"] - sx, st["z"] - sz
    return st.get("dimension") == OVERWORLD and max(abs(dx), abs(dz)) <= 2.5 and max(abs(dx), abs(dz)) >= 0.6


def leave_ship(s):
    """Takes TestBot 400 blocks away (slow-falling, high up) and waits for Sable to unload the ship. The test area is
    force-loaded (build_overworld), which would keep the ship in: that is lifted here and put back after the test."""
    s.c("forceload remove all")
    s.c(f"effect give {BOT} minecraft:slow_falling 120 0 true")
    s.c(f"tp {BOT} {X0 + 400.5} {SURFACE_Y + 60} {Z0 + 0.5}")
    return s.wait(lambda: ship_position(s) is None, timeout=90, interval=2)


def where(st):
    return {k: round(st[k], 2) if isinstance(st.get(k), float) else st.get(k) for k in ("dimension", "x", "y", "z", "health")}


def main(s=None):
    s = s or Session()
    c = Checks("campfire-ship")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.c(f"ettest config {DIMS} {OVERWORLD}")
    s.reset_bot()
    s.c(f"spawnpoint {BOT} {X0} {SURFACE_Y} {Z0 + 12}")  # a forced spawn off the ship: a click must replace it
    c.check("Sable assembles the raft into a ship", build_raft(s) and ship_position(s) is not None, s.c("sable info @n"))

    # --- Setting it: Sable keeps the campfire's position inside the ship's own space.
    hit = click_fire(s)
    spawn = s.state().get("respawn")
    c.check("TestBot aims at the campfire on the ship", hit.endswith("minecraft:campfire"), hit)
    c.check("using it sets the spawn point there (not forced)",
            spawn is not None and not spawn["forced"] and spawn["z"] != Z0 + 12, spawn)
    plot = f"{spawn['x']} {spawn['y']} {spawn['z']}" if spawn else None

    # --- Waking: beside it, not in it, and not burning.
    st = die_and_respawn(s)
    c.check("respawns beside the campfire on the ship, not in it", woke_beside_fire(s, st), (where(st), ship_position(s)))
    time.sleep(3)
    st = s.state()
    c.check("and isn't burning 3 seconds later", st["health"] == 20.0 and st["fireTicks"] <= 0, where(st))

    # --- The ship moved and turned: still beside the fire.
    sx, sy, sz = ship_position(s)
    s.c(f"tp {BOT} {X0 + 0.5} {SURFACE_Y} {Z0 - 8.5}")
    s.c(f"sable teleport @n {sx} {sy + 0.5} {sz + 5} 45 0")
    time.sleep(3)
    orientation = re.search(r"Orientation: (.*)", s.c("sable info @n"))
    c.check("the ship moved and turned", abs(ship_position(s)[2] - (sz + 5)) < 0.5 and orientation
            and abs(float(orientation.group(1).split()[3])) < 0.99, (ship_position(s), orientation and orientation.group(1)))
    st = die_and_respawn(s)
    c.check("ship moved 5 blocks and turned 45 degrees: respawns beside the fire", woke_beside_fire(s, st),
            (where(st), ship_position(s)))
    c.check("the spawn point is kept", (s.state().get("respawn") or {}).get("x") == (spawn or {}).get("x"),
            s.state().get("respawn"))

    # --- Put out: no spawn, and TestBot isn't held to the ship.
    s.c(f"setblock {plot} minecraft:campfire[lit=false]")
    mark = chat.mark()
    st = die_and_respawn(s)
    c.check("campfire put out: TestBot is told why", chat.wait_for(LOST, mark, 3), chat.since(mark)[-300:])
    c.check("campfire put out: does not respawn on the ship", not woke_beside_fire(s, st), (where(st), ship_position(s)))
    c.check("campfire put out: the spawn point is gone", s.state().get("respawn") is None, s.state().get("respawn"))

    # --- Broken: the same.
    s.c(f"setblock {plot} minecraft:campfire[lit=true]")
    s.reset_bot()
    hit = click_fire(s)
    c.check("relit: the spawn point is set again", s.state().get("respawn") is not None, (hit, s.state().get("respawn")))
    s.c(f"setblock {plot} minecraft:air")
    mark = chat.mark()
    st = die_and_respawn(s)
    c.check("campfire broken: TestBot is told why", chat.wait_for(LOST, mark, 3), chat.since(mark)[-300:])
    c.check("campfire broken: does not respawn on the ship", not woke_beside_fire(s, st), (where(st), ship_position(s)))
    c.check("campfire broken: the spawn point is gone", s.state().get("respawn") is None, s.state().get("respawn"))

    # --- Dimension taken off the list: the same.
    s.c(f"setblock {plot} minecraft:campfire[lit=true]")
    s.reset_bot()
    click_fire(s)
    c.check("set again before the list changes", s.state().get("respawn") is not None, s.state().get("respawn"))
    s.c(f"ettest config {DIMS} minecraft:the_nether")
    st = die_and_respawn(s)
    c.check("Overworld off the list: does not respawn on the ship", not woke_beside_fire(s, st),
            (where(st), ship_position(s)))
    s.c(f"ettest config {DIMS} {OVERWORLD}")

    # --- Parked out of range: Sable has unloaded the ship, and TestBot still wakes beside the fire, not in it.
    s.reset_bot()
    click_fire(s)
    c.check("set again before leaving the ship", s.state().get("respawn") is not None, s.state().get("respawn"))
    c.check("the ship unloads once TestBot is 400 blocks away", leave_ship(s), s.c("sable info @n"))
    die_and_respawn(s)
    time.sleep(3)
    st = s.state()
    c.check("ship unloaded: respawns beside the fire, on the ship", woke_beside_fire(s, st), (where(st), ship_position(s)))
    c.check("ship unloaded: not burning 3 seconds later", st["health"] == 20.0 and st["fireTicks"] <= 0, where(st))
    c.check("ship unloaded: the spawn point is kept", s.state().get("respawn") is not None, s.state().get("respawn"))

    # --- Put out, then left: the ship unloads with the fire out, so there is no spawn.
    s.reset_bot()
    s.c(f"setblock {plot} minecraft:campfire[lit=false]")
    c.check("the ship unloads again, with its fire out", leave_ship(s), s.c("sable info @n"))
    mark = chat.mark()
    st = die_and_respawn(s)
    c.check("put out before the ship unloaded: does not respawn on the ship",
            st.get("dimension") == OVERWORLD and abs(st["x"] - X0) + abs(st["z"] - Z0) > 50
            and abs(st["x"] - (X0 + 400)) > 50,
            (where(st), ship_position(s)))
    c.check("put out before the ship unloaded: the spawn point is gone", s.state().get("respawn") is None,
            s.state().get("respawn"))
    c.check("put out before the ship unloaded: TestBot is told why", chat.wait_for(LOST, mark, 3),
            chat.since(mark)[-300:])

    # The unloaded ship would stay in the test world: go back so it loads, then remove it.
    s.c(f"tp {BOT} {X0 + 0.5} {SURFACE_Y + 3} {Z0 - 8.5}")
    s.wait(lambda: ship_position(s) is not None, timeout=60, interval=2)
    s.c("sable remove @e")
    build_overworld(s)  # puts the force-loading back
    s.reset_bot()
    return c.summary()


if __name__ == "__main__":
    main()
