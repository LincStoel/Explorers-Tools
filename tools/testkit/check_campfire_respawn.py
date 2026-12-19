"""Campfire respawn: using a lit campfire (any block in #minecraft:campfires) with an empty hand sets the respawn
point, in the dimensions the server config lists (the Overworld by default), and TestBot wakes beside it; put out, or
with its dimension taken off the list, it gives no spawn. With an item in hand the campfire works as in vanilla.

    python tools/testkit/check_campfire_respawn.py

Clicks with TestBot's real use key. The dimension list is changed on the server only, so the Nether case checks the
server's decision (the client keeps the list it got on joining).
"""
import math
import time

from areas import NETHER, NX, NZ, SURFACE_Y, X0, Z0, build_nether, build_overworld
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

OVERWORLD = "minecraft:overworld"
CAMPFIRE = (X0 - 4, SURFACE_Y, Z0)
SOUL = (X0 + 4, SURFACE_Y, Z0)
NETHER_FIRE = (NX + 8, 70, NZ + 8)
# A forced /spawnpoint well away from both fires: "unchanged" means still this.
MARKER = (X0, SURFACE_Y, Z0 + 8)
DIMS = "campfireRespawn.dimensions"
LOST = "put out, broken or boxed in"
ADVANCEMENT = "explorerstools:campfire_respawn"


def at(dim, pos):
    return f"execute in {dim} run "


def place(s, pos, block="minecraft:campfire", lit=True, dim=OVERWORLD):
    x, y, z = pos
    s.c(at(dim, pos) + f"setblock {x} {y} {z} {block}[lit={str(lit).lower()}]")


def respawn(s):
    return s.state().get("respawn")


def set_marker(s):
    s.c(f"spawnpoint {BOT} {MARKER[0]} {MARKER[1]} {MARKER[2]}")


def is_marker(spawn):
    return spawn is not None and (spawn["x"], spawn["y"], spawn["z"]) == MARKER and spawn["dimension"] == OVERWORLD


def is_at(spawn, pos, dim=OVERWORLD):
    return spawn is not None and (spawn["x"], spawn["y"], spawn["z"]) == pos and spawn["dimension"] == dim \
        and not spawn["forced"]


def use_fire(s, pos, dim=OVERWORLD):
    """Stand 3 blocks north of the fire, look at it, press use. Returns what the client says it aimed at."""
    x, y, z = pos
    s.look(x + 0.5, y, z - 2.5, x + 0.5, y + 0.25, z + 0.5, dim=dim)
    hit = client_report(s, f"campfire-aim-{time.time()}").get("hit", "")
    s.instruct("press", "use")
    time.sleep(1.0)
    return hit


def die_and_respawn(s):
    s.c(f"kill {BOT}")
    time.sleep(1.5)
    s.instruct("respawn")
    time.sleep(3)
    return s.state()


def woke_beside(st, pos, dim=OVERWORLD):
    """Within 2 blocks of the fire, on its level, and not in the fire's own block."""
    x, y, z = pos
    if st.get("dimension") != dim:
        return False
    fx, fz = math.floor(st["x"]), math.floor(st["z"])
    return (fx, fz) != (x, z) and abs(st["x"] - (x + 0.5)) <= 2 and abs(st["z"] - (z + 0.5)) <= 2 \
        and abs(st["y"] - y) <= 1


def main(s=None, phase="campfire-respawn"):
    s = s or Session()
    c = Checks(phase)
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.c(f"ettest config {DIMS} {OVERWORLD}")
    s.reset_bot()
    build_overworld(s)

    # --- Placing a campfire grants the advancement that teaches the feature.
    s.c(f"advancement revoke {BOT} only {ADVANCEMENT}")
    s.hold("minecraft:campfire", 1)
    spot = (X0, SURFACE_Y, Z0 - 4)
    s.c("setblock {} {} {} minecraft:air".format(*spot))
    s.look(X0 + 0.5, SURFACE_Y, Z0 - 6.5, X0 + 0.5, SURFACE_Y, Z0 - 3.5)
    s.instruct("press", "use")
    time.sleep(1.0)
    placed = "passed" in s.c("execute if block {} {} {} minecraft:campfire".format(*spot)).lower()
    granted = "passed" in s.c(f"execute if entity @a[name={BOT},advancements={{{ADVANCEMENT}=true}}]").lower()
    c.check("placing a campfire grants the campfire advancement", placed and granted, (placed, granted))
    s.c("setblock {} {} {} minecraft:air".format(*spot))
    s.c(f"clear {BOT}")
    place(s, CAMPFIRE)
    place(s, SOUL, "minecraft:soul_campfire")

    # --- A lit campfire, empty hand: spawn set there, with the vanilla message.
    set_marker(s)
    mark = chat.mark()
    hit = use_fire(s, CAMPFIRE)
    c.check("TestBot aims at the campfire", hit.startswith("{}, {}, {}".format(*CAMPFIRE)), hit)
    spawn = respawn(s)
    c.check("using a lit campfire sets the respawn point there (not forced)", is_at(spawn, CAMPFIRE), spawn)
    c.check("the vanilla 'Respawn point set' message shows",
            chat.wait_for("Respawn point set", mark, 3), chat.since(mark)[-200:])

    # --- Dying: wakes beside it, not in it.
    st = die_and_respawn(s)
    c.check("respawns beside the campfire, not in it", woke_beside(st, CAMPFIRE),
            {k: st.get(k) for k in ("dimension", "x", "y", "z")})
    c.check("the spawn point is kept after respawning there", is_at(respawn(s), CAMPFIRE), respawn(s))

    # --- Put out: no spawn there any more, and TestBot is told why.
    place(s, CAMPFIRE, lit=False)
    mark = chat.mark()
    st = die_and_respawn(s)
    c.check("campfire put out: TestBot is told why", chat.wait_for(LOST, mark, 3), chat.since(mark)[-300:])
    c.check("campfire put out: does not respawn beside it", not woke_beside(st, CAMPFIRE),
            {k: st.get(k) for k in ("dimension", "x", "y", "z")})
    c.check("campfire put out: the spawn point is gone", respawn(s) is None, respawn(s))
    s.reset_bot()

    # --- An unlit campfire does nothing.
    set_marker(s)
    use_fire(s, CAMPFIRE)
    c.check("an unlit campfire leaves the spawn point alone", is_marker(respawn(s)), respawn(s))

    # --- The soul campfire is in the tag too.
    use_fire(s, SOUL)
    c.check("a lit soul campfire sets the respawn point", is_at(respawn(s), SOUL), respawn(s))

    # --- Holding an item: the campfire works as usual and the spawn point is left alone (empty hand only).
    place(s, CAMPFIRE)
    set_marker(s)
    s.hold("minecraft:dirt", 4)
    use_fire(s, CAMPFIRE)
    inv = s.inv()
    c.check("holding dirt: dirt placed, spawn unchanged",
            is_marker(respawn(s)) and inv["mainHand"]["id"] == "minecraft:dirt" and inv["mainHand"]["count"] == 3,
            (respawn(s), inv.get("mainHand")))
    s.c("fill {} {} {} {} {} {} minecraft:air replace minecraft:dirt".format(
        CAMPFIRE[0] - 1, CAMPFIRE[1], CAMPFIRE[2] - 2, CAMPFIRE[0] + 1, CAMPFIRE[1] + 1, CAMPFIRE[2] + 1))

    s.c(f"clear {BOT}")
    s.hold("minecraft:iron_shovel", 1)
    use_fire(s, CAMPFIRE)
    doused = "passed" in s.c("execute if block {} {} {} #minecraft:campfires[lit=false]".format(*CAMPFIRE)).lower()
    c.check("holding a shovel: the campfire is put out, spawn unchanged", doused and is_marker(respawn(s)),
            (doused, respawn(s)))
    place(s, CAMPFIRE)

    # A golden apple: always edible, and no campfire recipe, so vanilla passes the click on to the block.
    s.c(f"clear {BOT}")
    s.hold("minecraft:golden_apple", 2)
    x, y, z = CAMPFIRE
    s.look(x + 0.5, y, z - 2.5, x + 0.5, y + 0.25, z + 0.5)
    s.instruct("hold", "use 50")
    time.sleep(3.5)
    inv = s.inv()
    c.check("holding a golden apple while looking at the fire: it gets eaten, spawn unchanged",
            is_marker(respawn(s)) and inv["mainHand"].get("count") == 1, (respawn(s), inv.get("mainHand")))

    # --- Holding raw beef: it goes on the fire to cook (vanilla), spawn untouched.
    s.c(f"clear {BOT}")
    set_marker(s)
    s.hold("minecraft:beef", 1)
    use_fire(s, CAMPFIRE)
    inv = s.inv()
    c.check("holding raw beef: it goes on the fire, spawn unchanged",
            is_marker(respawn(s)) and inv["mainHand"]["id"] in ("minecraft:air", ""), (respawn(s), inv.get("mainHand")))
    s.c(f"clear {BOT}")
    place(s, CAMPFIRE)  # drops the beef off the fire

    # --- Dimension taken off the list after the spawn was set: no spawn.
    use_fire(s, CAMPFIRE)
    c.check("spawn set again before the list changes", is_at(respawn(s), CAMPFIRE), respawn(s))
    s.c(f"ettest config {DIMS} {NETHER}")
    st = die_and_respawn(s)
    c.check("Overworld taken off the list: does not respawn at the campfire", not woke_beside(st, CAMPFIRE),
            {k: st.get(k) for k in ("dimension", "x", "y", "z")})
    s.c(f"ettest config {DIMS} {OVERWORLD}")
    s.reset_bot()

    # --- The Nether: not on the default list.
    build_nether(s)
    place(s, NETHER_FIRE, dim=NETHER)
    set_marker(s)
    use_fire(s, NETHER_FIRE, dim=NETHER)
    c.check("default list: a Nether campfire does not set the spawn point", is_marker(respawn(s)), respawn(s))

    # --- Added to the list (server side): it does, and TestBot wakes there.
    s.c(f"ettest config {DIMS} {OVERWORLD},{NETHER}")
    use_fire(s, NETHER_FIRE, dim=NETHER)
    c.check("Nether on the list: a Nether campfire sets the spawn point", is_at(respawn(s), NETHER_FIRE, NETHER), respawn(s))
    st = die_and_respawn(s)
    c.check("Nether on the list: respawns beside the Nether campfire", woke_beside(st, NETHER_FIRE, NETHER),
            {k: st.get(k) for k in ("dimension", "x", "y", "z")})

    s.c(f"ettest config {DIMS} {OVERWORLD}")
    s.c(at(NETHER, NETHER_FIRE) + "setblock {} {} {} minecraft:air".format(*NETHER_FIRE))
    s.reset_bot()
    set_marker(s)
    return c.summary()


if __name__ == "__main__":
    main()
