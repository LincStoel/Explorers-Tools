"""Void rescue: a player 6 or more blocks below the world comes back to their spawn point alive, with their things and
the animal they ride, in the dimensions the server config allows (the Overworld by default).

    python tools/testkit/check_void_rescue.py
"""
import re
import time

from areas import CAVE_Y, NETHER, NX, NZ, SURFACE_Y, X0, Z0, build_nether, build_overworld
from check_campfire_respawn import CAMPFIRE, LOST, MARKER, OVERWORLD, place, set_marker, use_fire, woke_beside
from harness import BOT, Chat, Checks, Session, ensure_client

SECTION = "voidRescue"
RESCUED = "You fell out of the world"
ELSEWHERE = "unable to warp to your location"
COOLDOWN = 5.5  # seconds: longer than the pause between two rescues
END = "minecraft:the_end"
TAG = "voidtest"


def where(st):
    return {k: round(st[k], 2) if isinstance(st.get(k), float) else st.get(k) for k in ("dimension", "x", "y", "z", "health")}


def at_marker(st):
    return st["dimension"] == OVERWORLD and abs(st["x"] - MARKER[0] - 0.5) < 1 and abs(st["z"] - MARKER[2] - 0.5) < 1 \
        and abs(st["y"] - MARKER[1]) < 1


last_drop = 0.0


def wait_out_pause():
    """Waits for what is left of the pause since the last rescue."""
    global last_drop
    time.sleep(max(0.0, last_drop + COOLDOWN - time.time()))
    last_drop = time.time()


def after_rescue(s):
    """TestBot's state once out of the void and settled, or after 5 seconds if that never happens."""
    s.wait(lambda: s.state().get("y", -999) > -64, timeout=5)
    time.sleep(1)
    return s.state()


def drop(s, y=-80, dim=OVERWORLD, x=X0 + 0.5, z=Z0 + 0.5, settle=None):
    """Puts TestBot below the world. With settle, looks after that many seconds instead of waiting for a rescue."""
    wait_out_pause()
    s.tp(x, y, z, dim=dim)
    if settle is None:
        return after_rescue(s)
    time.sleep(settle)
    return s.state()


def defaults(s):
    s.c(f"ettest config {SECTION}.blocksBelowWorld 6")
    s.c(f"ettest config {SECTION}.dimensionListMode WHITELIST")
    s.c(f"ettest config {SECTION}.dimensions {OVERWORLD}")


def ride(s, kind, nbt):
    """TestBot on a fresh tagged animal. Returns whether vanilla's /ride put them there."""
    s.c(f"kill @e[tag={TAG}]")
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    time.sleep(1)
    s.c(f"summon {kind} {X0 + 0.5} {SURFACE_Y} {Z0 + 0.5} {{Tags:[\"{TAG}\"],{nbt}}}")
    s.c(f"ride {BOT} mount @e[tag={TAG},limit=1]")
    time.sleep(1)
    return riding(s)


def riding(s):
    return "passed" in s.c(f"execute as {BOT} on vehicle if entity @s[tag={TAG}]").lower()


def animal_near(s, pos, dim=OVERWORLD, name="Rescued"):
    x, y, z = pos
    found = s.json(f"execute in {dim} run ettest entities {x} {y} {z} 10")
    return [e for e in found if e["customName"] == name] if isinstance(found, list) else []


def fill_inventory(s):
    """Every slot full of cobblestone, 5 diamonds on the cursor and 3 emeralds in the crafting grid."""
    s.c(f"clear {BOT}")
    for slot in range(36):
        s.c(f"item replace entity {BOT} container.{slot} with minecraft:cobblestone 64")
    s.c(f"ettest cursor {BOT} minecraft:diamond 5")
    s.c(f"ettest grid {BOT} minecraft:emerald 3")


def dropped(s, pos, dim=OVERWORLD, radius=3):
    """Item id to count, lying around pos."""
    x, y, z = (int(v // 1) for v in pos)
    found = {}
    for item in s.json(f"execute in {dim} run ettest drops {x} {y} {z} {radius}").get("items", []):
        found[item["id"]] = found.get(item["id"], 0) + item["count"]
    return found


def drop_animal(s, y=-80, x=X0 + 0.5):
    wait_out_pause()
    # TestBot's client steers the animal, and a movement packet already on its way can undo the teleport: try again
    # until the rescue has taken TestBot off it.
    for _ in range(10):
        s.c(f"tp @e[tag={TAG},limit=1] {x} {y} {Z0 + 0.5}")
        time.sleep(0.3)
        if not riding(s):
            break
    return after_rescue(s)


def main(s=None, phase="void-rescue"):
    s = s or Session()
    c = Checks(phase)
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    if s.state().get("health") == 0:  # left dead by an interrupted run
        s.instruct("respawn")
        time.sleep(2)
    defaults(s)
    s.reset_bot()
    build_overworld(s)
    set_marker(s)

    # --- Rescued alive, with everything.
    s.hold("minecraft:diamond", 7)
    # Its 100 experience would otherwise land mid-check the first time, in a new world.
    s.c(f"advancement grant {BOT} only minecraft:nether/fast_travel")
    s.c(f"experience set {BOT} 5 levels")
    s.c(f"effect give {BOT} minecraft:glowing 600")
    mark = chat.mark()
    st = drop(s)
    c.check("below the world: back at the spawn point, unhurt", at_marker(st) and st["health"] == 20.0, where(st))
    hand = s.inv()["mainHand"]
    c.check("items and levels are kept", hand["id"] == "minecraft:diamond" and hand["count"] == 7 and st["xpLevel"] == 5,
            (hand, st["xpLevel"]))
    c.check("effects are kept", "passed" in s.c(f"execute if entity @a[name={BOT},nbt={{active_effects:[{{id:\"minecraft:glowing\"}}]}}]").lower())
    c.check("the spawn point is kept", (st.get("respawn") or {}).get("z") == MARKER[2], st.get("respawn"))
    c.check("a message says what happened", chat.wait_for(RESCUED, mark, 3), chat.since(mark)[-300:])
    s.look(X0 + 0.5, SURFACE_Y, Z0 + 0.5, X0 + 0.5, SURFACE_Y, Z0 + 3.5)
    s.instruct("hold", "forward 10")
    time.sleep(1.5)
    st = s.state()
    c.check("the server still tracks TestBot properly afterwards", st["dimension"] == OVERWORLD and st["y"] == SURFACE_Y, where(st))

    # --- A full inventory: what is on the cursor and in the crafting grid isn't left in the void.
    fill_inventory(s)
    st = drop(s)
    found = dropped(s, MARKER)
    slots = s.inv()["slots"]
    c.check("full inventory: the cursor and crafting grid stacks are at TestBot's feet",
            at_marker(st) and found == {"minecraft:diamond": 5, "minecraft:emerald": 3}, (where(st), found))
    c.check("and the inventory is untouched", len(slots) == 36 and all(i["count"] == 64 for i in slots), len(slots))
    s.c("kill @e[type=item]")
    s.c(f"clear {BOT}")

    # --- The threshold: Y -70 in the Overworld.
    s.c(f"attribute {BOT} minecraft:generic.gravity base set 0")  # hangs in place
    time.sleep(1)  # the client has to know before the move, or it falls a little first
    s.tp(X0 + 0.5, -69.5, Z0 + 0.5)
    time.sleep(1.5)
    st = s.state()
    c.check("5.5 blocks below: left alone", abs(st["y"] + 69.5) < 0.2, where(st))
    wait_out_pause()
    s.tp(X0 + 0.5, -70, Z0 + 0.5)
    time.sleep(1.5)
    st = s.state()
    c.check("6 blocks below: rescued", at_marker(st), where(st))
    s.c(f"attribute {BOT} minecraft:generic.gravity base set 0.08")

    st = drop(s, y=-300)
    c.check("teleported 236 blocks down: rescued unhurt", at_marker(st) and st["health"] == 20.0, where(st))

    # --- Creative players are left alone.
    s.c(f"gamemode creative {BOT}")
    st = drop(s, settle=0.7)
    c.check("creative: left alone", not at_marker(st), where(st))
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.reset_bot()

    # --- A horse comes along, with its saddle.
    horse = 'Tame:1b,CustomName:\'"Rescued"\',SaddleItem:{id:"minecraft:saddle",count:1}'
    c.check("TestBot is riding the horse", ride(s, "minecraft:horse", horse))
    st = drop_animal(s)
    found = animal_near(s, MARKER)
    c.check("riding a horse: TestBot is back at the spawn point, unhurt", at_marker(st) and st["health"] == 20.0, where(st))
    c.check("the horse is there too, once, on the ground and unhurt",
            len(found) == 1 and abs(found[0]["y"] - SURFACE_Y) < 0.1 and found[0]["health"] >= 15, found)
    c.check("the horse keeps its saddle", "saddle" in s.c(f"data get entity @e[tag={TAG},limit=1] SaddleItem"))

    # --- Spawn in a tight room: the horse is put where it fits.
    x, y, z = MARKER
    s.c(f"fill {x - 1} {y} {z - 1} {x + 1} {y + 2} {z + 1} minecraft:stone")
    s.c(f"fill {x} {y} {z} {x} {y + 1} {z} minecraft:air")
    ride(s, "minecraft:horse", horse)
    before = animal_near(s, (X0, SURFACE_Y, Z0))
    mark = chat.mark()
    st = drop_animal(s)
    time.sleep(2)
    c.check("a horse put close by: no message about where it is", ELSEWHERE not in chat.since(mark), chat.since(mark)[-300:])
    found = animal_near(s, MARKER)
    c.check("spawn in a 1-wide room: TestBot inside, horse outside and not suffocating",
            at_marker(st) and len(found) == 1 and before and found[0]["health"] == before[0]["health"]
            and max(abs(found[0]["x"] - x - 0.5), abs(found[0]["z"] - z - 0.5)) > 1, (where(st), found))
    s.c(f"fill {x - 1} {y} {z - 1} {x + 1} {y + 2} {z + 1} minecraft:air")
    s.c(f"kill @e[tag={TAG}]")

    # --- Spawn deep underground with no room for a horse anywhere near: it is put on the surface.
    s.c(f"spawnpoint {BOT} {X0} {CAVE_Y} {Z0}")
    # Unable to walk, so that it is still where the message says when we look.
    ride(s, "minecraft:horse", horse + ',attributes:[{id:"minecraft:generic.movement_speed",base:0.0d}]')
    before = animal_near(s, (X0, SURFACE_Y, Z0))
    mark = chat.mark()
    st = drop_animal(s)
    time.sleep(2)
    found = animal_near(s, (X0, SURFACE_Y, Z0))
    at = " ".join(str(int(found[0][k] // 1)) for k in "xyz") if found else "?"
    c.check("a message names the horse and says where it is",
            chat.wait_for(f"Rescued was {ELSEWHERE}, they can be found at {at}", mark, 3), chat.since(mark)[-300:])
    c.check("spawn in a sealed 1-wide cave: TestBot inside it",
            abs(st["x"] - X0 - 0.5) < 1 and abs(st["y"] - CAVE_Y) < 1, where(st))
    c.check("and the horse on the surface above, unhurt", len(found) == 1 and before
            and abs(found[0]["y"] - SURFACE_Y) < 0.1 and found[0]["health"] == before[0]["health"], (before, found))
    ride(s, "minecraft:horse", "Tame:1b")
    mark = chat.mark()
    drop_animal(s)
    c.check("an unnamed horse is called by its type",
            chat.wait_for(f"Your Horse was {ELSEWHERE}, they can be found at ", mark, 3), chat.since(mark)[-300:])
    s.c(f"kill @e[tag={TAG}]")

    # --- Spawn in another dimension.
    build_nether(s)
    s.c(f"execute in {NETHER} run spawnpoint {BOT} {NX} 70 {NZ}")
    ride(s, "minecraft:horse", horse)
    st = drop_animal(s)
    time.sleep(2)
    found = animal_near(s, (NX, 70, NZ), NETHER)
    c.check("spawn point in the Nether: TestBot and the horse both arrive there",
            st["dimension"] == NETHER and abs(st["x"] - NX - 0.5) < 1 and len(found) == 1, (where(st), found))
    left = s.c(f"execute in {OVERWORLD} if entity @e[tag={TAG},distance=0..]")
    c.check("and no horse is left behind in the Overworld", "failed" in left.lower(), left)
    s.c(f"execute in {NETHER} run kill @e[tag={TAG},distance=0..]")

    # --- Spawn in the Nether with no room for a horse within reach: it goes to world spawn, in the Overworld.
    d, bx = f"execute in {NETHER} run ", NX + 100
    s.c(d + f"forceload add {bx - 18} {NZ - 18} {bx + 18} {NZ + 18}")
    time.sleep(2)
    for low, high in ((52, 70), (71, 88)):
        s.c(d + f"fill {bx - 18} {low} {NZ - 18} {bx + 18} {high} {NZ + 18} minecraft:netherrack")
    s.c(d + f"fill {bx} 70 {NZ} {bx} 71 {NZ} minecraft:air")
    s.c(d + f"spawnpoint {BOT} {bx} 70 {NZ}")
    ride(s, "minecraft:horse", horse + ',attributes:[{id:"minecraft:generic.movement_speed",base:0.0d}]')
    mark = chat.mark()
    st = drop_animal(s)
    pos = re.findall(r"(-?[\d.]+)d", s.c(f"execute in {OVERWORLD} run data get entity @e[tag={TAG},limit=1,distance=0..] Pos"))
    at = " ".join(str(int(float(v) // 1)) for v in pos)
    c.check("sealed spawn in the Nether: the message says the horse is in the Overworld",
            st["dimension"] == NETHER and len(pos) == 3
            and chat.wait_for(f"Rescued was {ELSEWHERE}, they can be found at {at} in the Overworld", mark, 3),
            (where(st), pos, chat.since(mark)[-300:]))
    s.c(f"execute in {OVERWORLD} run kill @e[tag={TAG},distance=0..]")
    s.c(d + f"forceload remove {bx - 18} {NZ - 18} {bx + 18} {NZ + 18}")
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    set_marker(s)

    # --- A campfire spawn point, then the same with the fire out.
    s.c(f"clear {BOT}")  # the last horse's saddle: only an empty hand sets the spawn point
    place(s, CAMPFIRE)
    hit = use_fire(s, CAMPFIRE)
    st = s.state()
    c.check("the campfire is set as the spawn point", (st.get("respawn") or {}).get("x") == CAMPFIRE[0],
            (hit, where(st), st.get("respawn"), s.inv()["mainHand"]))
    st = drop(s)
    c.check("campfire spawn point: rescued beside the fire", woke_beside(st, CAMPFIRE), where(st))
    ride(s, "minecraft:horse", horse)
    st = drop_animal(s)
    time.sleep(1)
    st = s.state()
    c.check("campfire spawn point, on a horse: TestBot isn't pushed into the fire",
            woke_beside(st, CAMPFIRE) and st["health"] == 20.0, (where(st), animal_near(s, CAMPFIRE)))
    s.c(f"kill @e[tag={TAG}]")
    place(s, CAMPFIRE, lit=False)
    mark = chat.mark()
    st = drop(s)
    c.check("campfire out: rescued to world spawn, and told why",
            st["y"] > -64 and not woke_beside(st, CAMPFIRE) and chat.wait_for(LOST, mark, 3), (where(st), chat.since(mark)[-300:]))
    s.reset_bot()
    set_marker(s)

    # --- The dimension list.
    st = drop(s, y=-10, dim=END, x=1000.5, z=1000.5, settle=1)
    c.check("whitelist, the End not on it: left to fall", st["dimension"] == END and st["y"] < -10, where(st))
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.reset_bot()
    s.c(f"ettest config {SECTION}.dimensionListMode BLACKLIST")
    st = drop(s, y=-10, dim=END, x=1000.5, z=1000.5, settle=2.5)
    c.check("blacklist of the Overworld: rescued in the End", at_marker(st), where(st))
    st = drop(s, settle=0.7)
    c.check("blacklist of the Overworld: left to fall there", not at_marker(st) and st["y"] < -80, where(st))
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)

    defaults(s)
    s.reset_bot()
    set_marker(s)
    return c.summary()


if __name__ == "__main__":
    main()
