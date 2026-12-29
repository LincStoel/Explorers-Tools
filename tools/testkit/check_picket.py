"""Picket pins and lines: tying, pinning, taking up, popping leads off, the slot lock, mounting, dismounting, snapping, and leads sharing a pin.

    python tools/testkit/check_picket.py            # the checks
    python tools/testkit/check_picket.py restart    # only that a pinned animal survives a server restart
    python tools/testkit/check_picket.py shots      # screenshots, to look at
"""
import sys
import time

from areas import SURFACE_Y, X0, Z0
from harness import BOT, Checks, Session, client_report, ensure_client, quit_client, restart_server

X, Y, Z = X0 + 140.5, SURFACE_Y, Z0 + 0.5
LINE, PIN = "explorerstools:picket_line", "explorerstools:picket_pin"
SADDLED = 'Tame:1b,SaddleItem:{id:"minecraft:saddle",count:1}'
NONE = {"pins": [], "ground": [], "carried": []}


def look(s):
    return s.json(f"ettest picket {BOT}")


def settles(s, timeout=3, **want):
    """Waits until the report matches. Returns (ok, report)."""
    def ok():
        r = look(s)
        return all((len(r.get(k, [])) if isinstance(v, int) and not isinstance(v, bool) else r.get(k)) == v for k, v in want.items())
    return bool(s.wait(ok, timeout=timeout, interval=0.1)), look(s)


def clean(s, gamemode="survival"):
    s.c(f"ride {BOT} dismount")
    s.instruct("release", "sneak")
    s.c(f"execute positioned {X} {Y} {Z} run kill @e[distance=..40,type=!player]")
    time.sleep(0.15)
    s.c(f"execute positioned {X} {Y} {Z} run kill @e[distance=..40,type=item]")
    s.reset_bot(gamemode)
    s.tp(X, Y, Z)
    time.sleep(0.3)


def animal(s, tag, dx=0.0, dz=2.0, mob="horse", nbt=SADDLED):
    s.c(f"summon minecraft:{mob} {X + dx} {Y} {Z + dz} {{Tags:[{tag}],NoAI:1b,Silent:1b,Health:20f{',' + nbt if nbt else ''}}}")


def at(s, tx, ty, tz, press="use"):
    s.look(X, Y, Z, tx, ty, tz, settle=0.35)
    s.instruct("press", press)
    time.sleep(0.25)


def click_animal(s, dx=0.0, dz=2.0):
    at(s, X + dx, Y + 0.7, Z + dz)


SPOT = (X + 1.0, Y, Z)


def click_ground(s, press="use"):
    at(s, *SPOT, press=press)


def hooked(s, tag="a", **kw):
    """TestBot leading a horse by a line in its hand."""
    animal(s, tag, **kw)
    s.hold(LINE)
    click_animal(s)
    return settles(s, animals={tag: "player+line"}, carried=["picket_line+tied"])


def basics(s, c):
    clean(s)
    c.check("a line hooks a saddled horse, and stays in hand", *hooked(s))
    click_animal(s)
    c.check("used on it again, it lets go", *settles(s, animals={"a": "none"}, carried=["picket_line"], ground=[]))
    click_animal(s)
    s.c(f"advancement revoke {BOT} only explorerstools:picketed")
    click_ground(s)
    ok, r = settles(s, animals={"a": "picket_pin+line"}, carried=[], pins=1)
    c.check("used on the ground, it pins the horse there", ok, r)
    c.check("the pin is in the middle of the block", ok and [round(float(v), 2) for v in r["pins"][0].split()[:3]] == [SPOT[0], Y + 0.03, Z], r)
    c.check("the advancement is granted", "passed" in s.c(f"execute if entity @a[name={BOT},advancements={{explorerstools:picketed=true}}]").lower())
    click_ground(s)
    c.check("an empty hand's right click leaves it alone", *settles(s, animals={"a": "picket_pin+line"}, carried=[], pins=1))
    click_ground(s, "attack")
    c.check("a punch takes it up, still tied", *settles(s, animals={"a": "player+line"}, carried=["picket_line+tied"], pins=0, ground=[]))

    clean(s)
    hooked(s)
    click_ground(s)
    s.c(f"give {BOT} minecraft:dirt 2304")
    click_ground(s, "attack")
    c.check("a full inventory: it stays in", *settles(s, animals={"a": "picket_pin+line"}, pins=1, ground=[]))

    clean(s)
    s.c(f"setblock {int(X)} {int(Y)} {int(Z) + 3} minecraft:smooth_stone")
    animal(s, "a", dx=2)
    s.hold(LINE)
    click_animal(s, dx=2)
    at(s, X, Y + 0.5, int(Z) + 3)
    c.check("a wall works", *settles(s, animals={"a": "picket_pin+line"}, pins=1, carried=[]))
    s.c(f"setblock {int(X)} {int(Y)} {int(Z) + 3} minecraft:air")
    c.check("its block breaks: the line drops, and the horse is free", *settles(s, animals={"a": "none"}, pins=0, ground=["picket_line"]))

    clean(s)
    s.c(f"setblock {int(X) + 1} {int(Y)} {int(Z)} minecraft:oak_slab")
    hooked(s)
    at(s, X + 1, Y + 0.5, Z)
    c.check("the top of a slab doesn't", *settles(s, animals={"a": "player+line"}, pins=0, carried=["picket_line+tied"]))
    s.c(f"setblock {int(X) + 1} {int(Y)} {int(Z)} minecraft:oak_fence")
    at(s, X + 1, Y + 0.8, Z)
    c.check("nor does a fence", *settles(s, animals={"a": "player+line"}, pins=0, carried=["picket_line+tied"]))
    s.c(f"setblock {int(X) + 1} {int(Y)} {int(Z)} minecraft:air")

    clean(s, "creative")
    hooked(s)
    click_ground(s)
    c.check("creative: it is used up too", *settles(s, animals={"a": "picket_pin+line"}, pins=1, carried=[]))
    click_ground(s, "attack")
    c.check("creative: and comes back", *settles(s, animals={"a": "player+line"}, pins=0, carried=["picket_line+tied"]))


def mounts(s):
    """Gets on the horse. Vanilla allows it only 3 seconds after getting off another."""
    time.sleep(3.2)
    click_animal(s)
    return settles(s, riding=True)[0]


def riding(s, c):
    clean(s)
    hooked(s)
    click_ground(s)
    click_animal(s)
    c.check("getting on a pinned horse returns the line", *settles(s, riding=True, animals={"a": "none"}, pins=0, carried=["picket_line"], ground=[]))
    s.instruct("hold", "sneak 6")
    c.check("getting off ties it again", *settles(s, riding=False, animals={"a": "player+line"}, carried=["picket_line+tied"]))
    s.c(f"item replace entity {BOT} hotbar.8 from entity {BOT} weapon.mainhand")
    s.c(f"item replace entity {BOT} weapon.mainhand with minecraft:air")
    time.sleep(0.4)
    c.check("moving the line to another slot keeps it tied", *settles(s, animals={"a": "player+line"}, carried=["picket_line+tied"]))
    s.tp(X, Y, Z)
    click_animal(s)
    c.check("an empty hand gets on a horse on a line", *settles(s, riding=True, animals={"a": "none"}, carried=["picket_line"]))
    s.c(f"ride {BOT} dismount")
    c.check("getting off by a command ties nothing", *settles(s, riding=False, animals={"a": "none"}, carried=["picket_line"]))

    for where, held, slot in (("hotbar.5", "5", "hotbar.5"), ("weapon.offhand", "0", "weapon.offhand")):
        clean(s)
        animal(s, "a")
        c.check("riding", mounts(s))
        s.c(f"item replace entity {BOT} {where} with {LINE}")
        time.sleep(0.3)
        before = s.c(f"data get entity {BOT} SelectedItemSlot").split()[-1]
        s.instruct("hold", "sneak 6")
        c.check(f"getting off with a line in {where}", *settles(s, riding=False, animals={"a": "player+line"}, carried=["picket_line+tied"]))
        time.sleep(0.5)
        after = s.c(f"data get entity {BOT} SelectedItemSlot").split()[-1]
        c.check("  the right slot is selected, and the line hasn't moved", before == "0" and after == held
                and "passed" in s.c(f"execute if items entity {BOT} {slot} {LINE}").lower(), (before, after))
        if where == "hotbar.5":
            s.tp(X, Y, Z)
            click_ground(s)
            c.check("  so the next click pins the animal", *settles(s, animals={"a": "picket_pin+line"}, pins=1, carried=[]))
        s.instruct("press", "slot1")
        time.sleep(0.3)

    clean(s)
    animal(s, "a")
    c.check("riding", mounts(s))
    s.c(f"item replace entity {BOT} inventory.0 with {LINE}")
    time.sleep(0.3)
    s.instruct("hold", "sneak 6")
    c.check("a line outside the hotbar isn't used", *settles(s, riding=False, animals={"a": "none"}, carried=["picket_line"]))

    clean(s)
    hooked(s)
    click_ground(s)
    s.c(f"give {BOT} minecraft:dirt 2304")
    click_animal(s)
    c.check("getting on with a full inventory drops the line", *settles(s, riding=True, animals={"a": "none"}, pins=0, ground=["picket_line"]))


def losing(s, c):
    clean(s)
    hooked(s)
    s.instruct("press", "drop")
    time.sleep(0.4)
    c.check("a line in use can't be dropped", *settles(s, animals={"a": "player+line"}, ground=[], carried=["picket_line+tied"]))

    clean(s)
    hooked(s)
    s.tp(X + 16, Y, Z)
    c.check("too far away: it lets go, and the line is kept", *settles(s, animals={"a": "none"}, ground=[], carried=["picket_line"]))

    clean(s)
    hooked(s)
    s.c("kill @e[tag=a]")
    c.check("the horse dies on the line: no lead", settles(s, timeout=4, animals={})[0] and "picket_line" in look(s)["carried"], look(s))
    c.check("  only the saddle drops", "lead" not in look(s)["ground"] and "picket_line" not in look(s)["ground"], look(s))

    clean(s)
    hooked(s)
    click_ground(s)
    s.c(f"tp @e[tag=a] {X} {Y} {Z + 16}")
    c.check("a pinned horse moved away snaps the line, which drops", *settles(s, animals={"a": "none"}, pins=0, ground=["picket_line"]))

    clean(s)
    hooked(s)
    click_ground(s)
    s.c("kill @e[type=explorerstools:picket_pin]")
    c.check("a pin removed by a command: one line drops", *settles(s, animals={"a": "none"}, pins=0, ground=["picket_line"]))


def sharing(s, c):
    clean(s)
    s.hold(PIN, 2)
    click_ground(s)
    c.check("a plain pin goes in", *settles(s, pins=1, carried=["picket_pin"]))
    click_ground(s)
    c.check("not two in one place", *settles(s, pins=1, carried=["picket_pin"]))
    animal(s, "b", mob="cow", nbt="")
    animal(s, "d", dx=-2, mob="pig", nbt="")
    s.hold("minecraft:lead", 2)
    click_animal(s)
    at(s, X - 2, Y + 0.4, Z + 2)
    c.check("two on leads", *settles(s, animals={"b": "player", "d": "player"}))
    click_ground(s)
    c.check("both tie to the pin", *settles(s, animals={"b": "picket_pin", "d": "picket_pin"}, pins=1))
    click_ground(s, "attack")
    c.check("a punch returns the pin, and both leads", *settles(s, animals={"b": "player", "d": "player"}, pins=0, ground=[], carried=["picket_pin"]))

    clean(s)
    animal(s, "b", dx=-2, mob="cow", nbt="")
    s.hold("minecraft:lead", 1)
    at(s, X - 2, Y + 0.7, Z + 2)
    time.sleep(0.3)
    c.check("one animal on a lead: no name", client_report(s, f"p{time.time()}").get("picketed") == [])
    animal(s, "a")
    s.hold(LINE)
    click_animal(s)
    both = {"a": "player+line", "b": "player"}
    c.check("a line and a lead at once", *settles(s, animals=both))
    names = client_report(s, f"p{time.time()}").get("picketed")
    c.check("the horse on the line shows its name, the cow doesn't", names == ["Horse"], names)
    s.c("data merge entity @e[tag=a,limit=1] {CustomName:'\"Biscuit\"'}")
    time.sleep(0.4)
    names = client_report(s, f"p{time.time()}").get("picketed")
    c.check("or the name it was given", names == ["Biscuit"], names)
    s.c(f"setblock {int(X) - 1} {int(Y)} {int(Z)} minecraft:oak_fence")
    at(s, X - 1, Y + 0.8, Z)
    c.check("a fence takes the lead, not the line", *settles(s, animals={"a": "player+line", "b": "leash_knot"}, carried=["picket_line+tied"]))
    s.c(f"setblock {int(X) - 1} {int(Y)} {int(Z)} minecraft:air")
    s.c("kill @e[type=leash_knot]")
    s.wait(lambda: "lead" in look(s)["ground"], timeout=3)
    s.c("kill @e[type=item]")
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:lead")
    s.c(f"ettest hold {BOT} main minecraft:lead 1")
    clean(s)

    hooked(s)
    animal(s, "b", dx=-2, mob="cow", nbt="")
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:lead")
    time.sleep(0.4)
    at(s, X - 2, Y + 0.7, Z + 2)
    c.check("a lead in the off hand", *settles(s, animals=both))
    click_ground(s)
    pinned = {"a": "picket_pin+line", "b": "picket_pin"}
    c.check("pinning the line pins the lead with it", *settles(s, animals=pinned, pins=1, carried=[]))
    click_ground(s, "attack")
    c.check("and taking it up brings both back", *settles(s, animals=both, pins=0, carried=["picket_line+tied"]))
    click_ground(s)
    click_animal(s)
    c.check("getting on the horse brings the lead along", *settles(s, riding=True, animals={"a": "none", "b": "player"}, pins=0, carried=["picket_line"]))
    s.instruct("hold", "sneak 6")
    settles(s, riding=False)
    s.tp(X, Y, Z)
    time.sleep(0.3)
    click_ground(s)
    settles(s, animals=pinned)
    s.c("kill @e[tag=a]")
    c.check("the horse dies: the pin still holds the cow", *settles(s, timeout=4, animals={"b": "picket_pin"}, pins=1))
    click_ground(s, "attack")
    c.check("and gives the line back", settles(s, animals={"b": "player"}, pins=0)[0] and "picket_line" in look(s)["carried"], look(s))


def restart(s, c):
    clean(s)
    hooked(s)
    click_ground(s)
    animal(s, "b", dx=-1, mob="cow", nbt="")
    before = settles(s, animals={"a": "picket_pin+line", "b": "none"}, pins=1)
    c.check("a pinned horse", *before)
    quit_client(s)
    restart_server()
    s = Session()
    ensure_client(s)
    time.sleep(6)
    c.check("still pinned after a restart", *settles(s, animals={"a": "picket_pin+line", "b": "none"}, pins=1, ground=[]))
    s.tp(X, Y, Z)
    time.sleep(1)
    click_ground(s, "attack")
    c.check("and it can be taken up", *settles(s, animals={"a": "player+line", "b": "none"}, pins=0, carried=["picket_line+tied"]))
    # Rejoining while leading: the line comes back unused, and nothing drops.
    quit_client(s)
    ensure_client(s)
    c.check("leaving lets go of it, and keeps the line", *settles(s, timeout=15, animals={"a": "none", "b": "none"}, ground=[], carried=["picket_line"]))
    return s


def shots(s, c):
    clean(s)
    s.instruct("view", "FIRST_PERSON")
    s.c(f"setblock {int(X) + 1} {int(Y) + 1} {int(Z) + 3} minecraft:oak_planks")
    s.c(f"setblock {int(X) + 1} {int(Y) + 2} {int(Z) + 3} minecraft:stone_button[face=wall,facing=north]")
    s.c(f"setblock {int(X) + 1} {int(Y) + 2} {int(Z) + 4} minecraft:oak_planks")
    animal(s, "a", dx=-1.5, dz=3)
    s.hold(LINE)
    at(s, X - 1.5, Y + 0.7, Z + 3)
    at(s, X + 1, Y + 1.5, Z + 2.5)
    s.look(X, Y, Z, X + 0.6, Y + 1.4, Z + 2.5)
    s.instruct("shot", "picket_wall")
    time.sleep(1)
    s.tp(X, Y, Z)
    s.hold(PIN)
    at(s, X, Y, Z + 1.2)
    s.look(X, Y, Z, X, Y, Z + 1.2)
    s.instruct("shot", "picket_ground")
    time.sleep(1)
    s.c(f"fill {int(X) + 1} {int(Y) + 1} {int(Z) + 3} {int(X) + 1} {int(Y) + 2} {int(Z) + 4} minecraft:air")
    clean(s)
    animal(s, "a", dx=1.2, dz=3)
    animal(s, "b", dx=-1.2, dz=3, mob="cow", nbt="")
    s.hold(LINE)
    at(s, X + 1.2, Y + 0.7, Z + 2.8)
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:lead")
    time.sleep(0.4)
    at(s, X - 1.2, Y + 0.7, Z + 2.8)
    s.look(X, Y, Z - 2, X, Y + 1.4, Z + 3)
    s.instruct("shot", "picket_names")
    time.sleep(1)


def pop(s):
    """Crouch and right click the pin. Crouching lowers the eyes by 0.35, so the aim is that much higher."""
    s.look(X, Y, Z, SPOT[0], SPOT[1] + 0.35, SPOT[2], settle=0.35)
    s.instruct("hold", "sneak 12")
    time.sleep(0.25)
    s.instruct("press", "use")
    time.sleep(0.6)


def popping(s, c):
    clean(s)
    s.hold(PIN)
    click_ground(s)
    pop(s)
    c.check("nothing tied: crouching does nothing", *settles(s, pins=1, ground=[]))
    animal(s, "b", mob="cow", nbt="")
    animal(s, "d", dx=-2, mob="pig", nbt="")
    s.hold("minecraft:lead", 2)
    click_animal(s)
    at(s, X - 2, Y + 0.4, Z + 2)
    click_ground(s)
    settles(s, animals={"b": "picket_pin", "d": "picket_pin"})
    pop(s)
    c.check("crouching pops both leads off, and the pin stays",
            *settles(s, animals={"b": "none", "d": "none"}, pins=1, ground=["lead", "lead"]))

    clean(s)
    hooked(s)
    animal(s, "b", dx=-2, mob="cow", nbt="")
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:lead")
    time.sleep(0.4)
    at(s, X - 2, Y + 0.7, Z + 2)
    click_ground(s)
    settles(s, animals={"a": "picket_pin+line", "b": "picket_pin"})
    pop(s)
    # TestBot may have picked the lead up already.
    dropped = lambda: look(s)["ground"] + look(s)["carried"] == ["lead"]
    c.check("on a line's pin, only the lead pops off", settles(s, animals={"a": "picket_pin+line", "b": "none"}, pins=1)[0] and dropped(), look(s))
    pop(s)
    c.check("again: the horse stays", settles(s, animals={"a": "picket_pin+line", "b": "none"}, pins=1)[0] and dropped(), look(s))
    # Pins in the corners and the middle, on the ground and on a wall.
    clean(s, "creative")
    s.hold(PIN)
    bx, bz = int(X) + 1, int(Z) + 1
    s.c(f"setblock {bx} {int(Y) + 1} {bz + 1} minecraft:smooth_stone")
    for n, (u, v) in enumerate(((.5, .5), (.1, .3), (.9, .2), (.3, .9), (.95, .95)), 1):
        at(s, bx + u, Y, bz + v)
        c.check(f"pin {n} of 5 on the ground", *settles(s, pins=n * 2 - 1))
        at(s, bx + u, Y + 1 + v, bz + 1)
        c.check(f"pin {n} of 5 on the wall", *settles(s, pins=n * 2))
    pins = [tuple(float(v) for v in pin.split()[:3]) for pin in look(s)["pins"]]
    ground = sorted((round((x - bx) * 16), round((z - bz) * 16)) for x, y, z in pins if y < Y + 0.1)
    wall = sorted((round((x - bx) * 16), round((y - Y - 1) * 16)) for x, y, z in pins if y > Y + 0.1)
    slots = [(3, 3), (3, 13), (8, 8), (13, 3), (13, 13)]
    c.check("in the five slots, on both", ground == slots and wall == slots, (ground, wall))
    at(s, bx + .5, Y, bz + .25)
    c.check("a taken slot takes no other", *settles(s, pins=10))
    s.look(X, Y, Z, bx + .5, Y + 1, bz + .8)
    s.instruct("shot", "picket_slots")
    time.sleep(1)
    s.c(f"setblock {bx} {int(Y) + 1} {bz + 1} minecraft:air")


def fence(s, c):
    fx, fz = int(X) + 1, int(Z)
    done = lambda: "passed" in s.c(f"execute if entity @a[name={BOT},advancements={{explorerstools:picket_on_fence=true}}]").lower()
    top = lambda: at(s, fx + .5, Y + 1, fz + .5)
    clean(s)
    s.c(f"setblock {fx} {int(Y)} {fz} minecraft:oak_fence")
    s.c(f"setblock {fx} {int(Y)} {fz + 1} minecraft:oak_fence")
    s.c(f"advancement revoke {BOT} only explorerstools:picket_on_fence")
    s.hold(PIN, 3)
    at(s, fx + .5, Y + .9375, fz + 1)
    c.check("not on a fence's rail", *settles(s, pins=0))
    at(s, fx + .375, Y + .6, fz + .5)
    c.check("nor on the side of its post", *settles(s, pins=0))
    click_ground(s)
    c.check("  and no advancement yet", not done())
    top()
    ok, r = settles(s, pins=1)
    c.check("on the top of the post", ok and [float(v) for v in r["pins"][0].split()[:3]] == [fx + .5, Y + 1.03125, fz + .5], r)
    c.check("  which grants the advancement", done())
    s.look(X, Y, Z, fx + .5, Y + 1, fz + .5)
    s.instruct("shot", "picket_fence")
    top()
    time.sleep(1)
    c.check("only one, and it stays", *settles(s, pins=1))
    s.c(f"setblock {fx} {int(Y) + 1} {fz} minecraft:oak_fence")
    c.check("a fence built on top knocks it out", *settles(s, pins=0, ground=["picket_pin"]))
    s.c(f"setblock {fx} {int(Y) + 1} {fz} minecraft:air")

    clean(s)
    s.c(f"advancement revoke {BOT} only explorerstools:picket_on_fence")
    hooked(s)
    animal(s, "b", dx=-2, mob="cow", nbt="")
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:lead")
    time.sleep(0.4)
    at(s, X - 2, Y + 0.7, Z + 2)
    settles(s, animals={"a": "player+line", "b": "player"})
    top()
    c.check("a line there takes the leads too, not the fence", *settles(s, animals={"a": "picket_pin+line", "b": "picket_pin"}, pins=1, carried=[]))
    c.check("  and grants it as well", done())
    s.c(f"setblock {fx} {int(Y)} {fz} minecraft:air")
    c.check("the fence breaks: line and lead drop", *settles(s, animals={"a": "none", "b": "none"}, pins=0))
    c.check("  both of them", sorted(look(s)["ground"]) == ["lead", "picket_line"], look(s))
    s.c(f"setblock {fx} {int(Y)} {fz + 1} minecraft:air")


def slot_of(s):
    """Where the line in use is: hotbar 0, the off hand, or elsewhere."""
    for name in ("hotbar.0", "hotbar.3", "weapon.offhand", "container.9"):
        if "passed" in s.c(f"execute if items entity {BOT} {name} explorerstools:picket_line[explorerstools:picket_tie]").lower():
            return name
    return None


def locked(s, c):
    for mode in ("survival", "creative"):
        clean(s, mode)
        s.c(f"clear {BOT}")
        hooked(s)
        home = slot_of(s)
        c.check(f"{mode}: the line is in the hotbar", home == "hotbar.0", home)
        s.instruct("openinv")
        time.sleep(0.5)
        s.instruct("shot", f"picket_slot_{mode}")
        time.sleep(0.5)
        # The player inventory's slots: 36 is hotbar 0, 9 the first of the rows, 45 the off hand.
        for what, click in (("picked up", "36 0 PICKUP"), ("shift clicked", "36 0 QUICK_MOVE"), ("thrown", "36 1 THROW"),
                            ("moved by number", "36 3 SWAP"), ("pulled to another slot by number", "9 0 SWAP"), ("copied", "36 2 CLONE")):
            s.instruct("click", click)
            time.sleep(0.3)
            c.check(f"{mode}: it can't be {what}", slot_of(s) == home and look(s)["carried"] == ["picket_line+tied"], look(s))
        s.instruct("click", "36 40 SWAP")
        time.sleep(0.3)
        c.check(f"{mode}: the off hand key moves it from the inventory", slot_of(s) == "weapon.offhand", look(s))
        s.instruct("shot", f"picket_slot_offhand_{mode}")
        s.instruct("click", "45 0 PICKUP")
        time.sleep(0.3)
        c.check(f"{mode}: it is locked there too", slot_of(s) == "weapon.offhand", look(s))
        s.instruct("closescreen")
        time.sleep(0.3)
        s.instruct("press", "swap")
        time.sleep(0.3)
        c.check(f"{mode}: and the key brings it back", slot_of(s) == home, look(s))
        s.instruct("shot", f"picket_in_use_{mode}")
        s.instruct("press", "drop")
        time.sleep(0.4)
        c.check(f"{mode}: still leading", *settles(s, animals={"a": "player+line"}, carried=["picket_line+tied"], ground=[]))
        click_animal(s)
        c.check(f"{mode}: let go, it is an ordinary line", *settles(s, animals={"a": "none"}, carried=["picket_line"]))
        s.instruct("press", "drop")
        c.check(f"{mode}: which can be dropped", *settles(s, carried=[], ground=["picket_line"]))


PHASES = {"basics": basics, "popping": popping, "fence": fence, "locked": locked, "riding": riding, "losing": losing, "sharing": sharing, "restart": restart, "shots": shots}


def main(s=None, phases=("basics", "popping", "fence", "locked", "riding", "losing", "sharing")):
    s = s or Session()
    c = Checks("picket-" + phases[0] if len(phases) == 1 else "picket")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    x, z = int(X), int(Z)
    s.c(f"forceload add {x - 20} {z - 20} {x + 20} {z + 20}")
    s.c(f"fill {x - 20} {Y - 1} {z - 20} {x + 20} {Y - 1} {z + 20} minecraft:smooth_stone")
    s.c(f"fill {x - 20} {Y} {z - 20} {x + 20} {Y + 12} {z + 20} minecraft:air")
    for phase in phases:
        s = PHASES[phase](s, c) or s
    clean(s)
    s.c(f"forceload remove {x - 20} {z - 20} {x + 20} {z + 20}")
    return c.summary()


if __name__ == "__main__":
    main(phases=tuple(sys.argv[1:]) or ("basics", "popping", "fence", "locked", "riding", "losing", "sharing"))
