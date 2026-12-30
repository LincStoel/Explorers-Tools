"""The glider: opening and folding, sinking, smoke, rain, lightning, the Nether, hands, crafting and the anvil.

    python tools/testkit/check_glider.py                # the core checks: flight camera smoke wear storm making
    python tools/testkit/check_glider.py slot           # its own slot: after setup.py --accessories, --curios or both
    python tools/testkit/check_glider.py rides          # after setup.py --rides
    python tools/testkit/check_glider.py ship           # after setup.py --sable
    python tools/testkit/check_glider.py hands          # first person, to look at; also after setup.py --punchy
    python tools/testkit/check_glider.py hang           # third person, both hands on the bar; also after setup.py --punchy
    python tools/testkit/check_glider.py shots          # screenshots, to look at
"""
import math
import sys
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from harness import (BOT, CLIENT, Checks, Session, bot_online, client_report, ensure_client, quit_client, server_up, start_server,
                     stop_server)

X, Y, Z = X0 + 0.5, SURFACE_Y, Z0 + 0.5
GLIDER = "explorerstools:glider"
ALL = "explorerstools:copper_lined={},explorerstools:waxed={},explorerstools:fireproof={}"


def glider(s):
    return s.json(f"ettest glider {BOT}")


def look(s):
    """The client's own report. Each has a new tag, as the file keeps those of earlier runs."""
    return client_report(s, f"glider{time.time()}")


def wear(s, components=""):
    s.c(f"item replace entity {BOT} armor.chest with {GLIDER}[{components}]")


def boot():
    """A fresh server and client, for code or mods that changed. Run with `boot` as the first phase."""
    if server_up():
        quit_client(Session())
        stop_server()
    start_server()
    ensure_client(Session())


def fly(s, height=40, dim="minecraft:overworld", at=None, yaw=0, pitch=0):
    """Drops TestBot from a height and has it press jump. Returns whether the glider is open."""
    x, y, z = at or (X, Y, Z)
    s.tp(x, y + height, z, yaw=yaw, pitch=pitch, dim=dim)
    time.sleep(0.45)
    if not glider(s)["open"]:
        s.instruct("press", "jump")
    return s.wait(lambda: glider(s)["open"], timeout=2, interval=0.05)


def sink_rate(s, seconds=2.0):
    a, t = glider(s)["y"], time.time()
    time.sleep(seconds)
    return (glider(s)["y"] - a) / (time.time() - t)


def fresh(s):
    s.instruct("release", "jump")
    s.c(f"spawnpoint {BOT} {X0} {Y} {Z0}")
    if s.state()["health"] <= 0:
        s.instruct("respawn")
        s.wait(lambda: s.state()["health"] > 0, timeout=5)
    s.reset_bot()
    s.tp(X, Y, Z)
    time.sleep(0.5)


def flight(s, c):
    s.c(f"ettest config glider.ticksPerDurability 100")
    wear(s)
    s.instruct("view", "FIRST_PERSON")
    s.instruct("press", "jump")
    time.sleep(0.15)
    s.instruct("press", "jump")
    time.sleep(0.4)
    c.check("a jump on the ground, pressed twice, doesn't open it", not glider(s)["open"])
    c.check("jump in mid-air opens it", fly(s))
    time.sleep(0.3)
    r = look(s)
    c.check("the client knows, and looks from behind", r["gliding"] and r["view"] == "THIRD_PERSON_BACK", r)
    rate = sink_rate(s)
    c.check("it sinks one block a second", -1.3 < rate < -0.7, rate)
    s.instruct("press", "jump")
    c.check("jump again folds it", s.wait(lambda: not glider(s)["open"], timeout=2))
    time.sleep(0.3)
    c.check("and first person is back", look(s)["view"] == "FIRST_PERSON")
    s.instruct("press", "jump")
    c.check("it opens again in the same fall", s.wait(lambda: glider(s)["open"], timeout=2, interval=0.05))
    s.tp(X, Y + 1.5, Z)
    c.check("it folds on landing, unhurt", s.wait(lambda: not glider(s)["open"], timeout=5) and glider(s)["health"] == 20, glider(s))

    fly(s, 20)
    s.c(f"setblock {X0} {Y} {Z0 + 1} minecraft:stone")
    s.hold("minecraft:ender_pearl", 4)
    s.instruct("press", "use")
    time.sleep(0.5)
    c.check("no throwing with both hands on the bar", s.c(f"clear {BOT} minecraft:ender_pearl 0").count("4") > 0, s.c(f"clear {BOT} minecraft:ender_pearl 0"))
    z0 = s.state()["z"]
    s.instruct("hold", "forward 40")
    time.sleep(2.2)
    c.check("it can be flown forward", s.state()["z"] - z0 > 3, s.state()["z"] - z0)
    s.c(f"summon minecraft:pig {X} {s.state()['y'] - 1} {s.state()['z']} {{Tags:[seat],NoGravity:1b,NoAI:1b}}")
    s.c(f"ride {BOT} mount @e[tag=seat,limit=1]")
    c.check("it folds when riding", s.wait(lambda: not glider(s)["open"], timeout=2))
    s.c(f"ride {BOT} dismount")
    s.c("kill @e[tag=seat]")
    s.c(f"summon minecraft:horse {X} {Y} {Z} {{Tags:[seat],NoAI:1b,Tame:1b,SaddleItem:{{id:\"minecraft:saddle\",count:1}}}}")
    fly(s, 6)
    riding = s.wait(lambda: "horse" in s.c(f"data get entity {BOT} RootVehicle.Entity.id"), timeout=7)
    c.check("it sets TestBot down in a saddle, and folds", riding and s.wait(lambda: not glider(s)["open"], timeout=1, interval=0.05))
    s.c(f"ride {BOT} dismount")
    s.c("kill @e[tag=seat]")

    # A ladder up the side of a pillar, with TestBot facing it
    s.c(f"fill {X0} {Y} {Z0 + 1} {X0} {Y + 30} {Z0 + 1} minecraft:stone")
    s.c(f"fill {X0} {Y} {Z0} {X0} {Y + 30} {Z0} minecraft:ladder[facing=north]")
    s.tp(X, Y + 8, Z)
    time.sleep(0.4)
    s.instruct("hold", "jump 20")
    opened = s.wait(lambda: glider(s)["open"], timeout=1.2, interval=0.05)
    c.check("jump on a ladder climbs, and doesn't open it", not opened and glider(s)["y"] > Y + 8.2, glider(s))
    s.instruct("release", "jump")
    s.c(f"fill {X0} {Y + 12} {Z0} {X0} {Y + 30} {Z0} minecraft:air")
    c.check("it opens above the ladder", fly(s, 16))
    c.check("and folds on reaching it", s.wait(lambda: not glider(s)["open"], timeout=6, interval=0.05) and glider(s)["y"] > Y + 8, glider(s))
    s.c(f"fill {X0} {Y} {Z0} {X0} {Y + 30} {Z0 + 1} minecraft:air")


def third_person():
    text = (CLIENT / "config" / "explorerstools-client.toml").read_text(encoding="utf-8")
    return "thirdPerson = true" in text


def camera(s, c):
    """The key that switches thirdPerson, on the ground and in the air."""
    def switch():
        s.instruct("presskey", "key.explorerstools.glider_camera ALT g")
        time.sleep(0.6)

    def view():
        time.sleep(0.3)
        return look(s)["view"]

    wear(s)
    s.instruct("view", "FIRST_PERSON")
    if not third_person():  # left by a run that stopped halfway
        switch()
    c.check("third person is on to begin with", third_person())
    switch()
    c.check("the key turns it off in the config file", not third_person())
    c.check("and leaves the camera alone on the ground", view() == "FIRST_PERSON")
    c.check("off: gliding stays in first person", fly(s) and view() == "FIRST_PERSON")
    switch()
    c.check("on in mid-air: the camera moves behind", third_person() and glider(s)["open"] and view() == "THIRD_PERSON_BACK")
    switch()
    c.check("off in mid-air: first person is back", not third_person() and glider(s)["open"] and view() == "FIRST_PERSON")
    s.instruct("press", "jump")
    s.wait(lambda: not glider(s)["open"], timeout=2)
    s.instruct("view", "THIRD_PERSON_FRONT")
    c.check("off: another view is kept too", fly(s) and view() == "THIRD_PERSON_FRONT")
    switch()
    c.check("on: a view that isn't first person is kept", third_person() and view() == "THIRD_PERSON_FRONT")
    s.instruct("press", "jump")
    s.wait(lambda: not glider(s)["open"], timeout=2)
    c.check("and still is after folding", view() == "THIRD_PERSON_FRONT")
    s.instruct("view", "FIRST_PERSON")


def smoke(s, c):
    wear(s)
    for block, lifts in (("campfire[lit=true]", True), ("campfire[lit=false]", False), ("magma_block", True)):
        s.c(f"setblock {X0} {Y} {Z0} minecraft:{block}")
        fly(s, 4)  # low, so a glider still open from the last one doesn't reach the top first
        rate = sink_rate(s, 1.0)
        c.check(f"{block}: {'lifts' if lifts else 'nothing'}", (rate > 5) == lifts, rate)
    s.c(f"setblock {X0} {Y} {Z0} minecraft:campfire")
    fly(s, 15)
    time.sleep(4)
    top = glider(s)["y"] - Y
    c.check("smoke carries it about 20 blocks up and holds it there", 17 < top < 24, top)
    time.sleep(3)
    c.check("still open", glider(s)["open"])
    s.instruct("press", "jump")
    time.sleep(1)
    c.check("and folding after all that isn't a kick for flying", bot_online(s))
    c.check("the updraft advancement", "passed" in s.c(f"execute if entity @a[name={BOT},advancements={{explorerstools:updraft=true}}]").lower())
    s.c(f"fill {X0 - 2} {Y + 5} {Z0 - 2} {X0 + 2} {Y + 5} {Z0 + 2} minecraft:stone")
    fly(s, 15)
    c.check("a floor over the fire stops the smoke", sink_rate(s, 1.0) < 0)
    s.c(f"fill {X0 - 2} {Y} {Z0 - 2} {X0 + 2} {Y + 5} {Z0 + 2} minecraft:air")


def wearing(s, c):
    # Sped up: a point every 10 ticks
    s.c("ettest config glider.ticksPerDurability 10")

    def worn_in(components, seconds=4.0, dim="minecraft:overworld", at=None):
        wear(s, components)
        if not fly(s, 60 if at is None else 0, dim, at):
            return -1
        a, t = glider(s)["damage"], time.time()
        time.sleep(seconds)
        return round((glider(s)["damage"] - a) / (time.time() - t) / 2, 2)  # times the plain rate

    dry = worn_in("")
    c.check("plain wear", 0.75 < dry < 1.25, dry)
    s.c("weather rain")
    time.sleep(6)
    s.c("ettest config glider.lightning false")
    wet, waxed = worn_in(""), worn_in("explorerstools:waxed={}")
    c.check("rain wears it three times as fast", 2.5 < wet < 3.5, wet)
    c.check("but not a waxed one", 0.75 < waxed < 1.25, waxed)
    s.c("ettest config glider.lightning true")
    s.c("weather clear")
    # Nether
    s.c("execute in minecraft:the_nether run forceload add 0 0")
    s.c("execute in minecraft:the_nether run fill -8 60 -8 8 110 8 minecraft:air")
    s.c("execute in minecraft:the_nether run fill -8 59 -8 8 59 8 minecraft:stone")
    s.c("ettest config glider.ticksPerDurability 10")
    there = (0.5, 100, 0.5)
    hot, proof = worn_in("", 3, "minecraft:the_nether", there), worn_in("explorerstools:fireproof={}", 3, "minecraft:the_nether", there)
    c.check("the Nether wears it five times as fast", 4.2 < hot < 5.8, hot)
    c.check("but not a fireproof one", 0.7 < proof < 1.3, proof)
    s.c("ettest config glider.ticksPerDurability 100")
    s.tp(X, Y, Z)


def storm(s, c):
    s.c("weather rain")
    time.sleep(6)
    s.c(f"effect give {BOT} minecraft:resistance 60 4 true")
    wear(s)
    fly(s, 90)
    struck = s.wait(lambda: not glider(s)["open"], timeout=45, interval=0.5)
    g = glider(s)
    c.check("lightning strikes a plain glider in the rain, and ruins it", struck and g["damage"] == 199 and g["y"] > Y + 5, g)
    s.tp(X, Y, Z)
    time.sleep(1)
    c.check("a ruined one won't open", not fly(s))
    wear(s, "unbreakable={}")
    opened = fly(s, 60)
    s.c(f"execute at {BOT} run summon minecraft:lightning_bolt ~ ~ ~")
    folded = s.wait(lambda: not glider(s)["open"], timeout=3, interval=0.05)
    c.check("a bolt folds an unbreakable one without ruining it", opened and folded and glider(s)["damage"] == 0, glider(s))
    c.check("so it opens again", fly(s, 60))
    wear(s, "explorerstools:copper_lined={}")
    fly(s, 90)
    time.sleep(25)
    c.check("no bolt for a copper-lined one", glider(s)["open"] and glider(s)["damage"] < 30, glider(s))
    s.c(f"execute at {BOT} run summon minecraft:lightning_bolt ~ ~ ~")
    time.sleep(1.2)
    c.check("and one that hits anyway does nothing", glider(s)["open"] and glider(s)["health"] == 20, glider(s))
    s.c("weather clear")


def making(s, c):
    p, st, b, tw = "minecraft:paper", "minecraft:stick", "minecraft:bamboo", "minecraft:string"
    r = s.c(f"ettest craft {p};{p};{p};{b};-;{b};-;{st};-")
    c.check("paper, bamboo and a stick make one", GLIDER in r, r)
    r = s.c(f"ettest craft {p};{p};{p};{p};{st};{p};{tw};{st};{tw}")
    c.check("the old recipe, with string, doesn't", "none" in r, r)
    r = s.c(f"ettest craft {GLIDER}[explorerstools:waxed={{}}];minecraft:red_dye;-;-;-;-;-;-;-")
    c.check("dye, keeping the wax", "dyed_color" in r and "waxed" in r, r)
    banner = 'minecraft:blue_banner[banner_patterns=[{pattern:"minecraft:creeper",color:"yellow"}]]'
    r = s.c(f"ettest craft {GLIDER};{banner};-;-;-;-;-;-;-")
    c.check("banner", "blue" in r and "creeper" in r, r)
    r = s.c(f"ettest craft {GLIDER}[explorerstools:waxed={{}}];{GLIDER};-;-;-;-;-;-;-")
    c.check("two gliders don't merge in the grid", "none" in r, r)
    for up, item in (("copper_lined", "copper_ingot"), ("waxed", "honeycomb"), ("fireproof", "blaze_powder")):
        r = s.json(f"ettest anvil {BOT} {GLIDER}[damage=50]|1|minecraft:{item}|4")
        c.check(f"4 {item} at the anvil: {up}", up in r["result"] and r["damage"] == 50 and r["levels"] == 2 and r["materials"] == 4, r)
        r = s.json(f"ettest anvil {BOT} {GLIDER}|1|minecraft:{item}|3")
        c.check(f"3 {item} aren't enough", r["result"] == "none", r)
    r = s.json(f"ettest anvil {BOT} {GLIDER}[explorerstools:waxed={{}},damage=150]|1|{p}|2|Kite")
    c.check("paper mends it, keeping the wax, with a new name", r["damage"] == 50 and "waxed" in r["result"] and "Kite" in r["result"], r)
    s.instruct("tooltip", GLIDER)


def slot(s, c):
    s.c(f"clear {BOT}")
    s.c(f"item replace entity {BOT} weapon.mainhand with {GLIDER}[{ALL}]")
    time.sleep(0.5)
    s.instruct("press", "use")
    time.sleep(1)
    g = glider(s)
    c.check("a right click puts it in its own slot, not on the chest", GLIDER in g["worn"] and not g["onChest"], g)
    s.c(f"item replace entity {BOT} armor.chest with minecraft:diamond_chestplate")
    c.check("and it flies from there, over a chestplate", fly(s) and glider(s)["damage"] == 0)
    s.c("ettest config glider.ticksPerDurability 10")
    time.sleep(3)
    c.check("wearing the one in the slot", glider(s)["damage"] >= 4, glider(s))
    s.c("ettest config glider.ticksPerDurability 100")
    s.tp(X, Y, Z)
    wear(s, "damage=199")
    time.sleep(0.5)
    c.check("a worn-out one on the chest doesn't keep it from opening", fly(s) and not glider(s)["onChest"], glider(s))


def rides(s, c):
    wear(s)
    s.c(f"item replace entity {BOT} weapon.mainhand with grapplemod:grappling_hook")
    c.check("opens with a hook in hand", fly(s, 40, pitch=-60))
    out = s.c(f"ettest hook {BOT}")
    c.check("throwing the hook folds it at once", "true" in out and not glider(s)["open"], (out, glider(s)))
    s.instruct("press", "jump")
    time.sleep(0.3)
    c.check("jump doesn't open it while the hook is out", not glider(s)["open"])
    s.c(f"ettest hook {BOT}")
    time.sleep(0.5)
    s.c(f"clear {BOT} grapplemod:grappling_hook")
    c.check("it opens once the hook is back", fly(s, 40))
    c.check("and sinks as usual", -1.3 < sink_rate(s) < -0.7)

    ends = f"{X} {Y + 34} {Z - 4} {X} {Y + 20} {Z + 60}"
    s.c(f"ettest cable {ends}")
    s.instruct("cable", ends)
    s.hold("minecraft:iron_pickaxe")
    s.tp(X, Y + 45, Z)
    time.sleep(0.4)
    s.instruct("press", "jump")
    c.check("opens above the cable", s.wait(lambda: glider(s)["open"], timeout=2, interval=0.05))
    s.tp(X, Y + 31, Z)
    s.instruct("hold", "use 60")
    on = s.wait(lambda: look(s)["onZipline"], timeout=2.5, interval=0.05)
    c.check("holding use catches the zipline while gliding", on)
    c.check("which folds the glider", s.wait(lambda: not glider(s)["open"], timeout=1, interval=0.05))
    z0 = s.state()["z"]
    time.sleep(1)
    c.check("and the ride goes on", s.state()["z"] - z0 > 1.5, s.state()["z"] - z0)
    s.instruct("press", "jump")
    time.sleep(0.4)
    c.check("the jump that lets go doesn't open it", not glider(s)["open"])
    s.instruct("release", "use")
    s.instruct("cable", "0 0 0 1 0 0")
    s.c("ettest cable 0 0 0 1 0 0")


def raft(s, y, campfire=True):
    """A 5x5 ship resting on a barrier pillar under each corner, with open air below the rest of it."""
    s.c("sable remove @e")
    for dx in (-2, 2):
        for dz in (-2, 2):
            s.c(f"fill {X0 + dx} {y - 3} {Z0 + dz} {X0 + dx} {y - 1} {Z0 + dz} minecraft:barrier")
    s.c(f"fill {X0 - 2} {y} {Z0 - 2} {X0 + 2} {y} {Z0 + 2} minecraft:oak_planks")
    if campfire:
        s.c(f"setblock {X0} {y + 1} {Z0} minecraft:campfire")
    s.c(f"sable assemble area {X0 - 2} {y} {Z0 - 2} {X0 + 2} {y + 1} {Z0 + 2}")
    time.sleep(2)


def ship(s, c):
    deck = Y + 10
    raft(s, deck)
    c.check("the raft is a ship now", "air" in s.c(f"ettest block {X0} {deck} {Z0}"), s.c("sable info @n"))
    wear(s)
    fly(s, 25)
    rate = sink_rate(s, 0.8)
    c.check("a campfire on a ship lifts a glider", rate > 5, rate)

    # Two blocks to the side, out of the campfire's reach but over the deck. The magma below is within reach, but for the deck.
    s.c(f"setblock {X0 + 1} {Y - 1} {Z0} minecraft:magma_block")
    side = (X + 2, Y, Z)
    fly(s, 18, at=side)
    rate = sink_rate(s, 1.5)
    c.check("the deck stops smoke from below", -1.4 < rate < -0.6, rate)
    landed = s.wait(lambda: not glider(s)["open"], timeout=9, interval=0.1)
    time.sleep(0.5)
    g = glider(s)
    c.check("it lands on the deck and folds", landed and deck + 0.8 < g["y"] < deck + 1.3 and g["health"] == 20, g)
    s.instruct("press", "jump")
    time.sleep(0.15)
    s.instruct("press", "jump")
    time.sleep(0.2)
    c.check("a jump on deck, pressed twice, doesn't open it", not glider(s)["open"])
    s.c(f"setblock {X0 + 1} {Y - 1} {Z0} minecraft:stone")

    # Rain, a point of wear every 10 ticks
    s.c("weather rain")
    time.sleep(6)
    s.c("ettest config glider.ticksPerDurability 10")
    s.c("ettest config glider.lightning false")
    for name, at, low, high in (("a ship overhead keeps the rain off", (X, Y, Z), 0.7, 1.4), ("but not beside it", (X + 6, Y, Z), 2.4, 3.6)):
        wear(s)
        opened = fly(s, 8, at=at)
        time.sleep(0.5)
        a, t = glider(s)["damage"], time.time()
        time.sleep(3)
        rate = (glider(s)["damage"] - a) / (time.time() - t) / 2
        c.check(name, opened and low < rate < high, (opened, rate))
    s.c("ettest config glider.lightning true")
    s.c("ettest config glider.ticksPerDurability 100")
    s.c("weather clear")

    # A ship dropping out of the sky hands its speed to whoever jumps off
    raft(s, Y + 90, campfire=False)
    wear(s)
    s.tp(X, Y + 91.1, Z)
    time.sleep(1)
    s.c(f"fill {X0 - 2} {Y + 87} {Z0 - 2} {X0 + 2} {Y + 89} {Z0 + 2} minecraft:air")
    time.sleep(1.2)
    before = sink_rate(s, 0.3)
    s.instruct("press", "jump")
    opened = False
    for _ in range(12):
        time.sleep(0.15)
        s.instruct("press", "jump")
        opened = s.wait(lambda: glider(s)["open"], timeout=0.15, interval=0.03)
        if opened:
            break
    time.sleep(0.3)
    rate = sink_rate(s, 1.0)
    c.check("jumping off a falling ship, the glider catches the fall", before < -5 and opened and -1.5 < rate < -0.5, (before, opened, rate))
    s.c("sable remove @e")
    build_overworld(s)


def pose(s, name, view, yaw=0, pitch=0):
    """One screenshot of TestBot gliding. /tp puts a player on the ground for a moment, which can fold the glider."""
    s.tp(X, Y + 40, Z, yaw=yaw, pitch=pitch)
    time.sleep(0.3)
    if not glider(s)["open"]:
        s.instruct("press", "jump")
        s.wait(lambda: glider(s)["open"], timeout=2, interval=0.05)
    s.instruct("view", view)
    time.sleep(0.5)
    s.instruct("shot", f"glider-{name}")
    time.sleep(0.2)


def hands(s, c):
    """Screenshots of first person, where both hands hold the bar whichever way the player looks."""
    s.c("time set 3000")
    s.hold("minecraft:diamond_sword")
    # Or opening the glider would move the camera just after the first shot had set it.
    s.instruct("view", "THIRD_PERSON_BACK")
    wear(s)
    for name, pitch in (("level", 0), ("down", 50), ("up", -35)):
        pose(s, f"hands-{name}", "FIRST_PERSON", pitch=pitch)
    s.instruct("press", "jump")
    time.sleep(0.6)
    s.instruct("shot", "glider-hands-folded")
    time.sleep(0.3)


def lean_along(frame, way):
    """Degrees that the top of the model leans toward a direction (x, z) of the world, so that its feet trail behind."""
    side, forward, yaw = frame[1], frame[2], math.radians(frame[7])
    x = -math.sin(yaw) * forward - math.cos(yaw) * side
    z = math.cos(yaw) * forward - math.sin(yaw) * side
    return x * way[0] + z * way[1]


def hang(s, c):
    """In third person the glider's own pose is drawn and holds still, whatever Punchy Moves does with a falling player."""
    s.c("time set 3000")
    s.instruct("view", "THIRD_PERSON_BACK")
    wear(s)

    def limbs(count=1):
        return [look(s).get("limbs", {}) for _ in range(count)]

    def off_bar(found):
        """How far, in radians, the worst arm angle is from the glider's pose."""
        want = {"rightArm": (-2.7, 0, 0.12), "leftArm": (-2.7, 0, -0.12)}
        return max(abs(a - b) for one in found for arm, angles in want.items() for a, b in zip(one.get(arm, (9, 9, 9)), angles))

    s.tp(X, Y + 150, Z)  # high enough not to land before the glider opens
    time.sleep(0.8)
    falling = limbs()
    s.instruct("shot", "glider-hang-falling")
    c.check("falling without it, the arms are elsewhere", off_bar(falling) > 0.3, falling)
    for name, view, yaw, pitch in (("back", "THIRD_PERSON_BACK", 0, 15), ("side", "THIRD_PERSON_BACK", 60, -20), ("front", "THIRD_PERSON_FRONT", 0, 5)):
        pose(s, f"hang-{name}", view, yaw=yaw, pitch=pitch)
        found = limbs(8)
        s.instruct("shot", f"glider-hang-{name}-later")
        still_open = glider(s)["open"]
        c.check(f"gliding, seen from the {name}, both arms stay on the bar", still_open and off_bar(found) < 0.01, (still_open, off_bar(found), found[-1]))
        body = [one.get("body", [9, 9, 9]) for one in found]
        c.check(f"gliding, seen from the {name}, the body holds still", all(max(axis) - min(axis) < 0.01 for axis in zip(*body)), body[-1])
    # The frames hold how the whole model was turned and moved, which the limbs' own angles don't show. See PoseProbe.
    for name, key, way in (("hovering", None, (0, 1)), ("flying forward", "forward", (0, 1)), ("flying sideways", "left", (1, 0))):
        pose(s, f"hang-{name.replace(' ', '-')}", "THIRD_PERSON_BACK", pitch=15)
        look(s)  # drops the frames so far
        if key:
            s.instruct("hold", f"{key} 36")
        time.sleep(1.7)
        s.instruct("shot", f"glider-hang-{name.replace(' ', '-')}-later")
        seen = look(s)
        frames = seen.get("frames", [])
        leans = [lean_along(frame, way) for frame in frames] or [99]
        across = max(abs(lean_along(frame, (way[1], way[0]))) for frame in frames) if frames else 99
        jump = max((abs(b - a) / max(0.05, g[0] - f[0]) for f, g, a, b in zip(frames, frames[1:], leans, leans[1:])), default=99)
        if key:
            c.check(f"{name}, the body trails behind", seen.get("gliding") and 4 < leans[-1] < 18 and max(leans) < 18.5 and across < 2,
                    (len(frames), min(leans), max(leans), leans[-1], across))
            c.check(f"{name}, it swings smoothly", jump < 4, jump)
        else:
            c.check("hovering, the whole player holds still", seen.get("gliding") and len(frames) > 20 and max(map(abs, leans)) < 0.5 and across < 0.5
                    and max(abs(v) for frame in frames for v in frame[3:7]) < 0.5, (len(frames), min(leans), max(leans), across))
        # Every joint where the game has it, and every angle still, but for the legs' own slow sway.
        joints = {"head": (0, 0, 0), "body": (0, 0, 0), "rightArm": (-5, 2, 0), "leftArm": (5, 2, 0), "rightLeg": (-1.9, 12, 0), "leftLeg": (1.9, 12, 0)}
        clothes = {"hat": "head", "jacket": "body", "rightSleeve": "rightArm", "leftSleeve": "leftArm", "rightPants": "rightLeg", "leftPants": "leftLeg"}
        parts = seen.get("parts", {})
        astray = {}
        for part, joint in {**joints, **{cloth: joints[on] for cloth, on in clothes.items()}}.items():
            low, high = (parts.get(part, [99] * 18)[i:i + 9] for i in (0, 9))
            sway = (0.3 if key else 0.13) if part.endswith(("Leg", "Pants")) else 0.01
            if part in ("head", "hat"):
                sway = 99  # it follows the player's look, which a real mouse can move: checked below
            if (any(abs(v - at) > 0.01 for end in (low, high) for v, at in zip(end, joint)) or any(b - a > sway for a, b in zip(low[3:6], high[3:6]))
                    or any(abs(v - 1) > 0.01 for v in low[6:] + high[6:])):
                astray[part] = (low, high)
        astray.update({part: found for part, found in parts.items() if "/" in part and any(b - a > 0.01 for a, b in zip(found[:9], found[9:]))})
        c.check(f"{name}, every limb stays on its joint", not astray, astray)
        look_off = max((max(map(abs, frame[10:13])) for frame in frames), default=99)
        looked = [max(column) - min(column) for column in list(zip(*frames))[13:15]]
        c.check(f"{name}, the head faces where the player looks", look_off < 0.01, f"off by {look_off}; the look itself moved by {looked}")
        if key:
            time.sleep(2.5)  # until it has let go of the key, swung through and settled
            frames = look(s).get("frames", [])
            leans = [lean_along(frame, way) for frame in frames] or [99]
            c.check(f"{name}, then stopping, it swings through and settles", min(leans) < -0.3 and all(abs(lean) < 1 for lean in leans[-10:]),
                    (len(leans), min(leans), leans[-1]))
    s.instruct("press", "jump")
    time.sleep(0.8)
    folded = limbs()
    c.check("folded again, the arms let go", not glider(s)["open"] and off_bar(folded) > 0.3, folded)


def shots(s, c):
    s.c("time set 3000")
    banner = 'base_color="yellow",banner_patterns=[{pattern:"minecraft:creeper",color:"black"},{pattern:"minecraft:border",color:"blue"}]'
    looks = {"plain": "", "upgraded": ALL, "dyed": "dyed_color={rgb:11546150}",
             "banner": f"dyed_color={{rgb:3949738}},{banner}", "banner-upgraded": f"dyed_color={{rgb:3949738}},{banner},{ALL}"}
    for name, components in looks.items():
        s.tp(X, Y, Z)
        time.sleep(0.3)
        wear(s, components)
        time.sleep(0.2)
        pose(s, f"{name}-above", "THIRD_PERSON_BACK", pitch=35)
        pose(s, f"{name}-below", "THIRD_PERSON_BACK", yaw=30, pitch=-20)
        pose(s, f"{name}-front", "THIRD_PERSON_FRONT", pitch=5)
        pose(s, f"{name}-first", "FIRST_PERSON", pitch=-35)
    # Water shows through cloth that leaves no depth. Banners in the world used to do that to the glider's, on one wing.
    x, y, z = int(X), int(Y), int(Z)
    s.c(f"fill {x - 24} {y + 20} {z - 24} {x + 24} {y + 20} {z + 24} glass")
    s.c(f"fill {x - 24} {y + 21} {z - 24} {x + 24} {y + 21} {z + 24} water")
    s.c(f"fill {x - 5} {y + 36} {z + 3} {x + 5} {y + 36} {z + 3} barrier")
    for dx in (-5, 5):
        s.c(f"setblock {x + dx} {y + 37} {z + 3} magenta_banner[rotation=8]")
    s.tp(X, Y + 22, Z)
    time.sleep(1)
    wear(s, 'base_color="magenta"')
    time.sleep(0.2)
    pose(s, "banner-water", "THIRD_PERSON_BACK", pitch=50)
    s.c(f"fill {x - 24} {y + 20} {z - 24} {x + 24} {y + 38} {z + 24} air")
    for i, components in enumerate(looks.values()):
        s.c(f"item replace entity {BOT} hotbar.{i} with {GLIDER}[{components}]")
    s.instruct("openinv")
    time.sleep(0.8)
    s.instruct("shot", "glider-inventory")
    time.sleep(0.5)
    s.instruct("closescreen")


PHASES = {"flight": flight, "camera": camera, "smoke": smoke, "wear": wearing, "storm": storm, "making": making, "slot": slot, "rides": rides, "ship": ship, "hands": hands, "hang": hang, "shots": shots}

CORE = ("flight", "camera", "smoke", "wear", "storm", "making")


def main(s=None, phase="flight", name=None):
    s = s or Session()
    c = Checks(name or f"glider-{phase}")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    build_overworld(s)
    s.c(f"forceload add {X0 - 16} {Z0 - 16} {X0 + 16} {Z0 + 64}")
    fresh(s)
    try:
        PHASES[phase](s, c)
    finally:
        fresh(s)
        s.c("weather clear")
    return c.summary()


def all_of(*phases):
    return all([main(phase=p) for p in phases])


if __name__ == "__main__":
    if "boot" in sys.argv:
        sys.argv.remove("boot")
        boot()
    sys.exit(0 if all_of(*(sys.argv[1:] or CORE)) else 1)
