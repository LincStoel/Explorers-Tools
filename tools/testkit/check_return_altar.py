"""The Return Altar: price, payment only on the move, landing somewhere safe, one return per death.

    python tools/testkit/check_return_altar.py
"""
import math
import time

from areas import SURFACE_Y, X0, Z0, build_nether, build_overworld, NETHER, NX, NZ
from check_end_city import has
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

ALTAR = (X0 + 4, SURFACE_Y, Z0)
EMERALD = "minecraft:emerald"
DEATH_X, DEATH_Z = X0 + 600, Z0


def emeralds(s):
    inv = s.inv()
    stacks = {str(i.get("slot", n)): i for n, i in enumerate(inv.get("slots", []))}
    return sum(i["count"] for i in stacks.values() if i["id"] == EMERALD)


def die(s):
    s.c(f"kill {BOT}")
    time.sleep(1)
    s.instruct("respawn")
    time.sleep(2.5)


def at_altar(s):
    s.look(ALTAR[0] - 1.5, SURFACE_Y, Z0 + 0.5, ALTAR[0] + 0.5, SURFACE_Y + 1.0, Z0 + 0.5, settle=2.5)


def offer(s, count, item=EMERALD):
    s.c(f"clear {BOT}")
    s.hold(item, count)
    s.instruct("press", "use")


def main(s=None):
    s = s or Session()
    c = Checks("return-altar")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    s.c(f"advancement revoke {BOT} only explorerstools:returned")
    build_overworld(s)
    s.c(f"spawnpoint {BOT} {X0} {SURFACE_Y} {Z0}")
    s.c(f"setblock {ALTAR[0]} {ALTAR[1]} {ALTAR[2]} explorerstools:return_altar[facing=west,half=lower]")
    s.c(f"setblock {ALTAR[0]} {ALTAR[1] + 1} {ALTAR[2]} explorerstools:return_altar[facing=west,half=upper]")

    # A death on a platform 600 blocks away.
    s.c(f"forceload add {DEATH_X} {DEATH_Z}")
    s.c(f"fill {DEATH_X - 6} 99 {DEATH_Z - 6} {DEATH_X + 6} 99 {DEATH_Z + 6} minecraft:stone")
    s.c(f"fill {DEATH_X - 6} 100 {DEATH_Z - 6} {DEATH_X + 6} 108 {DEATH_Z + 6} minecraft:air")
    s.tp(DEATH_X + 0.5, 100, DEATH_Z + 0.5)
    time.sleep(3)
    die(s)
    at_altar(s)
    price = math.ceil(math.dist((ALTAR[0], ALTAR[1], ALTAR[2]), (DEATH_X, 100, DEATH_Z)) / 64)
    s.instruct("shot", "altar_panel")
    s.c(f"clear {BOT}")
    mark = chat.mark()
    s.instruct("press", "use")
    c.check(f"an empty hand is told the price, {price}", chat.wait_for(f"an offering of {price}...", mark, 3), chat.since(mark)[-200:])

    mark = chat.mark()
    offer(s, price - 1)
    c.check("one too few: refused, nothing taken", chat.wait_for(f"asks for {price} Emerald. You have {price - 1}.", mark, 3)
            and emeralds(s) == price - 1, (chat.since(mark)[-200:], emeralds(s)))

    offer(s, 20)
    time.sleep(1.8)
    st = s.state()
    c.check("on the way up: risen, glowing, not yet charged", 0.2 < st["y"] - SURFACE_Y < 1.4 and emeralds(s) == 20
            and any("glowing" in e["id"] for e in st["effects"]), (st["y"], emeralds(s), st["effects"]))
    s.instruct("shot", "altar_rise")
    time.sleep(3)
    st = s.state()
    c.check("returned to within a block or two of the death", math.dist((st["x"], st["y"], st["z"]), (DEATH_X + 0.5, 100, DEATH_Z + 0.5)) < 2,
            (st["x"], st["y"], st["z"]))
    c.check(f"charged {price}", emeralds(s) == 20 - price, emeralds(s))
    amps = s.c(f"data get entity {BOT} active_effects")
    c.check("Resistance III and Regeneration I, 10 s", "resistance" in amps and "amplifier: 2b" in amps and "regeneration" in amps
            and all(e["duration"] <= 200 for e in st["effects"]) and not any("glowing" in e["id"] for e in st["effects"]), amps[-300:])
    gravity = s.c(f"attribute {BOT} minecraft:generic.gravity get")
    c.check("gravity is back to normal", "0.08" in gravity, gravity)
    c.check("the advancement is granted", has(s, "returned"))

    at_altar(s)
    mark = chat.mark()
    offer(s, 20)
    c.check("a second return from the same death is refused", chat.wait_for("no death to return to", mark, 3) and emeralds(s) == 20,
            chat.since(mark)[-200:])

    # Going AFK. A countdown running when the offering is made is called off, and AFK on the way up ends the return.
    s.c(f"clear {BOT}")  # or it would pick its own emeralds up again on returning
    s.tp(DEATH_X + 0.5, 100, DEATH_Z + 0.5)
    time.sleep(2.5)
    die(s)
    at_altar(s)
    s.c(f"clear {BOT}")
    s.hold(EMERALD, 20)
    s.instruct("cmd", "afk")
    time.sleep(1.5)
    counting = s.state()["afkCountdown"]
    s.instruct("press", "use")
    time.sleep(0.7)
    c.check("an offering calls off an /afk countdown", counting > 0 and s.state()["afkCountdown"] <= 0, (counting, s.state()["afkCountdown"]))
    s.c(f"afk {BOT}")
    time.sleep(4)
    st = s.state()
    c.check("AFK on the way up: not moved, not charged", st["afk"] and abs(st["x"] - ALTAR[0]) < 4 and emeralds(s) == 20,
            (st["afk"], st["x"], emeralds(s)))
    s.c(f"afk {BOT}")
    at_altar(s)
    offer(s, 20)
    time.sleep(6)
    st = s.state()
    c.check("the death is still there to return to, and they stay there", abs(st["x"] - DEATH_X) < 3 and emeralds(s) == 20 - price,
            (st["x"], emeralds(s)))

    # Offering dropped on the way up: set down, not moved.
    s.tp(DEATH_X + 0.5, 100, DEATH_Z + 0.5)
    time.sleep(2.5)
    die(s)
    at_altar(s)
    offer(s, 20)
    time.sleep(1)
    s.c(f"clear {BOT} {EMERALD}")
    time.sleep(3.5)
    st = s.state()
    c.check("the offering gone before the end: not moved, and back on the ground", abs(st["x"] - ALTAR[0]) < 4 and abs(st["y"] - SURFACE_Y) < 0.1,
            (st["x"], st["y"]))

    # The death spot drowned in lava: the last safe ground is used, or somewhere dry nearby.
    s.c(f"fill {DEATH_X - 6} 100 {DEATH_Z - 6} {DEATH_X + 6} 101 {DEATH_Z + 6} minecraft:lava")
    at_altar(s)
    offer(s, 20)
    time.sleep(5)
    st = s.state()
    feet = s.c(f"ettest block {math.floor(st['x'])} {math.floor(st['y'])} {math.floor(st['z'])}").strip()
    below = s.c(f"ettest block {math.floor(st['x'])} {math.floor(st['y'] - 0.1)} {math.floor(st['z'])}").strip()
    moved = abs(st["x"] - DEATH_X) < 20
    c.check("a death spot under lava: never put in lava, and charged only if moved",
            "lava" not in feet and "lava" not in below and st["fireTicks"] <= 0 and (emeralds(s) == 20 - price) == moved,
            (moved, st["x"], st["y"], st["z"], feet, below, emeralds(s)))
    s.c(f"fill {DEATH_X - 6} 99 {DEATH_Z - 6} {DEATH_X + 6} 101 {DEATH_Z + 6} minecraft:air")

    # From another dimension: always the most it can cost.
    build_nether(s)
    s.c(f"clear {BOT}")  # or it would pick its own emeralds up again on returning
    s.tp(NX + 3.5, 70, NZ + 2.5, dim=NETHER)
    time.sleep(3)
    die(s)
    at_altar(s)
    mark = chat.mark()
    s.c(f"clear {BOT}")
    s.instruct("press", "use")
    c.check("a death in another dimension costs the maximum, 32", chat.wait_for("an offering of 32...", mark, 3), chat.since(mark)[-200:])
    offer(s, 40)
    time.sleep(6)
    st = s.state()
    c.check("returned across dimensions, charged 32", st["dimension"] == NETHER and emeralds(s) == 8, (st["dimension"], emeralds(s)))

    # Lost to the void: back to the last safe ground stood on.
    end = "minecraft:the_end"
    s.c(f"execute in {end} run forceload add 3000 3000")
    s.c(f"execute in {end} run fill 2998 99 2998 3002 99 3002 minecraft:end_stone")
    s.tp(3000.5, 100, 3000.5, dim=end)
    time.sleep(3)
    s.tp(3000.5, -30, 3040.5, dim=end)
    die(s)
    at_altar(s)
    offer(s, 40)
    time.sleep(5)
    st = s.state()
    c.check("a death in the void: returned to the last ground stood on",
            st["dimension"] == end and math.dist((st["x"], st["y"], st["z"]), (3000.5, 100, 3000.5)) < 4, (st["dimension"], st["x"], st["y"], st["z"]))

    # Without the right tool, the upper half gives nothing either.
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    time.sleep(2)
    s.c(f"clear {BOT}")
    s.c("kill @e[type=minecraft:item]")
    s.hold("minecraft:stick", 1)
    s.c(f"effect give {BOT} minecraft:haste 60 20 true")
    s.look(ALTAR[0] - 1.5, SURFACE_Y, Z0 + 0.5, ALTAR[0] + 0.5, SURFACE_Y + 1.6, Z0 + 0.5, settle=1.5)
    s.instruct("hold", "attack 400")
    s.wait(lambda: s.c(f"ettest block {ALTAR[0]} {ALTAR[1] + 1} {ALTAR[2]}").strip() == "minecraft:air", timeout=20)
    s.instruct("release", "attack")
    time.sleep(1.5)
    blocks = [s.c(f"ettest block {ALTAR[0]} {ALTAR[1] + i} {ALTAR[2]}").strip() for i in (0, 1)]
    count = sum(i["count"] for i in s.inv().get("slots", []) if i["id"] == "explorerstools:return_altar")
    on_ground = s.c(f"ettest drops {ALTAR[0]} {ALTAR[1]} {ALTAR[2]} 5")
    c.check("breaking the upper half by hand takes both and gives nothing", blocks == ["minecraft:air"] * 2
            and count + on_ground.count("return_altar") == 0, (blocks, count, on_ground))
    s.c(f"effect clear {BOT}")
    s.c(f"setblock {ALTAR[0]} {ALTAR[1]} {ALTAR[2]} explorerstools:return_altar[facing=west,half=lower]")
    s.c(f"setblock {ALTAR[0]} {ALTAR[1] + 1} {ALTAR[2]} explorerstools:return_altar[facing=west,half=upper]")

    # Breaking either half takes both, and drops one altar.
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    time.sleep(2)
    s.c(f"clear {BOT}")
    s.hold("minecraft:netherite_pickaxe", 1)
    at_altar(s)
    s.instruct("hold", "attack 60")
    time.sleep(4)
    blocks = [s.c(f"ettest block {ALTAR[0]} {ALTAR[1] + i} {ALTAR[2]}").strip() for i in (0, 1)]
    count = sum(i["count"] for i in s.inv().get("slots", []) if i["id"] == "explorerstools:return_altar")
    on_ground = s.c(f"ettest drops {ALTAR[0]} {ALTAR[1]} {ALTAR[2]} 5")
    c.check("mining it takes both halves and gives one altar", blocks == ["minecraft:air"] * 2
            and count + on_ground.count("return_altar") == 1, (blocks, count, on_ground))
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
