"""Cairns: chipping stones, stacking, shrinking, taking apart from the top, and the trails between them.

    python tools/testkit/check_cairns.py
"""
import math
import re
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from check_end_city import has
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

STONE = "explorerstools:small_stone"
CAIRN = "explorerstools:cairn"
Y = SURFACE_Y
A = (X0, Y, Z0)


def data(s, pos):
    return s.c(f"data get block {pos[0]} {pos[1]} {pos[2]} stones")


def sizes(s, pos):
    return re.findall(r'size: "(\w+)"', data(s, pos))


def yaws(s, pos):
    return [float(n) for n in re.findall(r"yaw: (-?[\d.]+)f", data(s, pos))]


def block(s, pos):
    return s.c(f"ettest block {pos[0]} {pos[1]} {pos[2]}").strip()


def aim(s, pos, dy=0.05):
    """From two blocks north-west, at a point dy above the bottom of pos."""
    s.look(pos[0] - 1.5, Y, pos[2] + 0.5, pos[0] + 0.5, pos[1] + dy, pos[2] + 0.5, settle=0.8)


def aim_face(s, pos, inset, dy):
    """At the west face of a stone set back by inset, in under the stone above it."""
    s.look(pos[0] - 1.5, Y, pos[2] + 0.5, pos[0] + inset, pos[1] + dy, pos[2] + 0.5, settle=0.8)


def click(s, key="use"):
    s.instruct("press", key)
    time.sleep(0.6)


def give(s, source, count):
    s.c(f'item replace entity {BOT} weapon.mainhand with {STONE}[explorerstools:stone_source="{source}"] {count}')
    time.sleep(0.4)


def compass(s, name):
    s.c(f"""item replace entity {BOT} weapon.mainhand with minecraft:compass[custom_name='"{name}"']""")
    time.sleep(0.4)


def build(s, pos, stones=3, source="minecraft:cobblestone"):
    """A cairn by command, for the trails."""
    y = pos[1]
    while stones > 0:
        n = min(4, stones)
        entry = f'{{source:"{source}",size:"large",facing:"north",roll:0.5f}}'
        s.c(f"setblock {pos[0]} {y} {pos[2]} {CAIRN}{{stones:[{','.join([entry] * n)}]}}")
        stones -= n
        y += 1


def trail(s, name):
    return s.json(f"ettest trail {name}")


def main(s=None):
    s = s or Session()
    c = Checks("cairns")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    s.c(f"advancement revoke {BOT} only explorerstools:trail_linked")
    build_overworld(s)
    time.sleep(1)

    # --- Chipping
    chip = s.json("ettest chip minecraft:mossy_cobblestone 0")
    c.check("pickaxe + mossy cobblestone: nine stones that remember it, pickaxe worn by one",
            chip.get("found") and chip["result"]["count"] == 9 and chip["source"] == "minecraft:mossy_cobblestone"
            and chip["pickaxe"].get("damage") == 1, chip)
    chip = s.json("ettest chip minecraft:blackstone 249")
    c.check("blackstone works too, and a pickaxe on its last use breaks", chip.get("found") and chip["pickaxe"]["id"] == "minecraft:air", chip)
    stones = ("stone", "deepslate", "granite", "diorite", "andesite", "tuff")
    chips = {stone: s.json(f"ettest chip minecraft:{stone} 0") for stone in stones}
    c.check("every natural stone chips, keeping its own colour",
            all(chip.get("found") and chip["result"]["count"] == 9 and chip["source"] == f"minecraft:{stone}" for stone, chip in chips.items()), chips)
    c.check("dirt doesn't chip", s.json("ettest chip minecraft:dirt 0").get("found") is False)

    # --- Stacking
    s.c(f"gamemode survival {BOT}")
    give(s, "minecraft:cobblestone", 10)
    s.look(A[0] - 1.5, Y, A[2] + 0.5, A[0] + 0.5, Y - 0.01, A[2] + 0.5)
    click(s)
    c.check("the first stone starts a cairn, large", block(s, A) == CAIRN and sizes(s, A) == ["large"], data(s, A))
    c.check("it was laid at the player's yaw", yaws(s, A) == [-90.0], data(s, A))
    aim(s, A)
    for _ in range(5):
        click(s)
    up = (A[0], Y + 1, A[2])
    c.check("four stones to a block, then the next block up", len(sizes(s, A)) == 4 and len(sizes(s, up)) == 2, (data(s, A), data(s, up)))
    c.check("one stone used for each", s.inv()["mainHand"]["count"] == 4, s.inv()["mainHand"])

    # --- Shrinking the second stone from the bottom
    s.hold("minecraft:iron_pickaxe", 1)
    aim_face(s, A, 0.125, 0.4)
    click(s)
    first = sizes(s, A)
    aim_face(s, A, 0.25, 0.37)
    click(s)
    second = sizes(s, A)
    c.check("a pickaxe shrinks just the stone it is used on, a size at a time",
            first == ["large", "medium", "large", "large"] and second == ["large", "small", "large", "large"], (first, second))
    worn = s.inv()["mainHand"].get("damage")
    aim_face(s, A, 0.375, 0.27)
    click(s)
    c.check("small is the smallest, and costs no more wear", worn == 2 and s.inv()["mainHand"].get("damage") == 2 and sizes(s, A) == second,
            (worn, s.inv()["mainHand"]))

    # --- Building it back up, with any block that chips
    s.hold("minecraft:granite", 5)
    aim_face(s, A, 0.375, 0.27)
    click(s)
    first = sizes(s, A)
    s.hold("minecraft:cobblestone", 5)
    aim_face(s, A, 0.25, 0.37)
    click(s)
    second = sizes(s, A)
    c.check("a stone block grows just the stone it is used on, a size at a time",
            first == ["large", "medium", "large", "large"] and second == ["large"] * 4, (first, second))
    beside = (A[0] - 1, Y, A[2])
    c.check("growing uses up no blocks and places none", s.inv()["mainHand"]["count"] == 5 and block(s, beside) == "minecraft:air", s.inv()["mainHand"])
    aim_face(s, A, 0.125, 0.37)
    click(s)
    c.check("on a large stone, the block is placed as normal",
            s.inv()["mainHand"]["count"] == 4 and block(s, beside) == "minecraft:cobblestone" and sizes(s, A) == second,
            (s.inv()["mainHand"], block(s, beside)))
    s.c(f"setblock {beside[0]} {beside[1]} {beside[2]} minecraft:air")
    s.instruct("shot", "cairn_stack")
    time.sleep(0.5)

    # --- Taking apart: hitting the bottom takes the top stone, one at a time
    s.c(f"clear {BOT}")
    s.hold("minecraft:wooden_axe", 1)
    aim(s, A)
    s.instruct("hold", "attack 200")
    s.wait(lambda: block(s, up) != CAIRN or len(sizes(s, up)) < 2, timeout=10, interval=0.05)
    s.instruct("release", "attack")
    time.sleep(0.3)
    left = len(sizes(s, A)) + (len(sizes(s, up)) if block(s, up) == CAIRN else 0)
    c.check("mining the bottom takes a stone off the top, not the cairn", block(s, A) == CAIRN and 4 <= left <= 5 and len(sizes(s, A)) == 4, left)
    s.instruct("hold", "attack 400")
    s.wait(lambda: block(s, A) != CAIRN, timeout=20)
    s.instruct("release", "attack")
    time.sleep(1.5)
    got = sum(i["count"] for i in s.inv().get("slots", []) if i["id"] == STONE)
    lying = sum(int(n) for n in re.findall(r'small_stone"[^}]*?"count":(\d+)', s.c(f"ettest drops {A[0]} {A[1]} {A[2]} 8")))
    c.check("taken right down, all six stones come back", block(s, A) == "minecraft:air" and got + lying == 6, (got, lying))

    s.c(f"kill @e[type=minecraft:item,distance=..100]")
    build(s, A, 6)
    s.c(f"setblock {A[0]} {Y - 1} {A[2]} minecraft:air")
    time.sleep(1)
    drops = s.c(f"ettest drops {A[0]} {A[1]} {A[2]} 8")
    c.check("the ground taken from under it: it falls apart", block(s, A) == "minecraft:air" and block(s, up) == "minecraft:air", drops)
    s.c(f"setblock {A[0]} {Y - 1} {A[2]} minecraft:stone")
    s.c("kill @e[type=minecraft:item]")

    # --- Moved by command: it goes whole, and drops nothing
    build(s, A, 3)
    to = (A[0] + 3, Y, A[2])
    s.c(f"clone {A[0]} {Y} {A[2]} {A[0]} {Y} {A[2]} {to[0]} {to[1]} {to[2]} replace move")
    time.sleep(0.5)
    drops = s.c(f"ettest drops {A[0]} {A[1]} {A[2]} 8")
    c.check("/clone move: all its stones arrive and none drop", block(s, A) == "minecraft:air" and len(sizes(s, to)) == 3
            and "small_stone" not in drops, (data(s, to), drops))
    s.c(f"setblock {to[0]} {to[1]} {to[2]} minecraft:air")
    s.c("kill @e[type=minecraft:item]")

    # --- Any angle: each stone keeps the yaw it was laid at
    s.c(f"clear {BOT}")
    give(s, "minecraft:cobblestone", 4)
    laid = []
    for dx, dz in ((-1.5, -0.6), (-1.2, -1.2), (-0.5, -1.6), (0.8, -1.5)):
        s.look(A[0] + 0.5 + dx, Y, A[2] + 0.5 + dz, A[0] + 0.5, Y + max(0.05, len(laid) / 4 - 0.1) if laid else Y - 0.01, A[2] + 0.5)
        click(s)
        laid.append(round(math.degrees(math.atan2(-dz, -dx)) - 90, 3))
    got = yaws(s, A)
    c.check("four stones laid from four angles keep each angle",
            len(got) == 4 and all(abs((a - b + 180) % 360 - 180) < 0.1 for a, b in zip(got, laid)), (got, laid))
    s.look(A[0] - 0.9, Y, A[2] - 0.9, A[0] + 0.5, Y + 0.6, A[2] + 0.5)
    s.instruct("shot", "cairn_angles")
    time.sleep(0.5)
    s.c(f"setblock {A[0]} {Y} {A[2]} minecraft:air")
    s.c("kill @e[type=minecraft:item]")

    # --- Trails: three in a line, 8 apart
    s.c(f"clear {BOT}")
    line = [(X0 - 8, Y, Z0), (X0, Y, Z0), (X0 + 8, Y, Z0)]
    for pos in line:
        build(s, pos, 3)
    short = (X0, Y, Z0 + 6)
    build(s, short, 2)

    def mark_with(pos, text):
        aim(s, pos, 0.3)
        mark = chat.mark()
        click(s)
        ok = chat.wait_for(text, mark, 2)
        return ok, chat.since(mark)[-160:]

    s.hold("minecraft:compass", 1)
    c.check("a plain compass on a cairn with no trail is asked for a name", *mark_with(line[0], "isn't on a trail yet"))
    compass(s, "North Road")
    c.check("a cairn of two stones is too short", *mark_with(short, "at least 3 stones"))
    c.check("the first cairn starts the trail", *mark_with(line[0], "North Road starts here"))
    c.check("the second joins it", *mark_with(line[1], "Added to North Road"))
    c.check("the third joins it", *mark_with(line[2], "Added to North Road"))
    t = trail(s, "north road")
    c.check("three cairns, linked in a line", t.get("cairns") == 3 and len(t["links"]) == 2, t)
    c.check("the advancement is granted", has(s, "trail_linked"))
    c.check("using it on one that is on the trail selects it", *mark_with(line[0], "Cairn selected"))
    c.check("and then on another links them", *mark_with(line[2], "Cairns linked"))
    c.check("three links now", len(trail(s, "north road")["links"]) == 3, trail(s, "north road"))
    mark_with(line[0], "Cairn selected")
    c.check("the same again unlinks them", *mark_with(line[2], "Cairns unlinked"))

    # --- Mined below the minimum height: still on the trail, until the last stone
    before = sorted(trail(s, "north road")["links"])
    s.hold("minecraft:wooden_axe", 1)
    aim(s, line[1])
    s.instruct("hold", "attack 400")
    s.wait(lambda: len(sizes(s, line[1])) < 2, timeout=15, interval=0.05)
    s.instruct("release", "attack")
    time.sleep(0.3)
    c.check("mined down to one stone, it keeps its links",
            len(sizes(s, line[1])) == 1 and sorted(trail(s, "north road")["links"]) == before, (data(s, line[1]), trail(s, "north road")))
    compass(s, "North Road")
    aim(s, line[1], 0.1)
    mark = chat.mark()
    click(s)
    c.check("and the compass still selects it", chat.wait_for("Cairn selected", mark, 2), chat.since(mark)[-160:])
    click(s)

    # --- The last stone mined: the trail closes up, and it can go back in
    s.hold("minecraft:wooden_axe", 1)
    s.instruct("hold", "attack 400")
    s.wait(lambda: block(s, line[1]) != CAIRN, timeout=15)
    s.instruct("release", "attack")
    s.c("kill @e[type=minecraft:item]")
    t = trail(s, "north road")
    c.check("the middle cairn gone, its neighbours are linked", t["cairns"] == 2 and len(t["links"]) == 1, t)
    compass(s, "North Road")
    time.sleep(2.5)
    shown = client_report(s, "trail-healed").get("trail", "")
    c.check("and the compass shows the one link", shown.startswith("1 1"), shown)
    compass(s, "North Road")
    build(s, line[1], 3)
    c.check("built again, it joins", *mark_with(line[1], "Added to North Road"))
    c.check("back between the two", sorted(trail(s, "north road")["links"]) == before, trail(s, "north road"))

    # --- What the client shows
    time.sleep(2.5)
    shown = client_report(s, "trail-held").get("trail", "")
    c.check("holding the compass shows both links", shown.startswith("2 1"), shown)
    s.hold("minecraft:stick", 1)
    time.sleep(2)
    c.check("putting it away hides them", client_report(s, "trail-away").get("trail", "").endswith(" 0.0"), client_report(s, "trail-away2"))
    compass(s, "NORTH road")
    time.sleep(2)
    c.check("another compass of that name, whatever its capitals, shows them", client_report(s, "trail-again").get("trail", "").startswith("2 1"))
    s.c(f"""item replace entity {BOT} weapon.mainhand with minecraft:compass[custom_name='"North Road"',lodestone_tracker={{tracked:false}}]""")
    time.sleep(0.4)
    c.check("a compass that points somewhere can't mark a trail", *mark_with(line[1], "already points somewhere"))

    # --- A plain compass picks up the trail
    s.c(f"clear {BOT}")
    s.hold("minecraft:compass", 3)
    ok, said = mark_with(line[1], "now follows North Road")
    held = s.c(f"data get entity {BOT} SelectedItem")
    plain = sum(i["count"] for i in s.inv().get("slots", []) if i["id"] == "minecraft:compass")
    c.check("a plain compass takes the trail's name, as first written", ok and "North Road" in held, (said, held))
    c.check("just one of the stack, and none are lost", "count: 1" in held and plain == 3, (held, plain))
    time.sleep(2)
    c.check("and shows the trail at once", client_report(s, "trail-followed").get("trail", "").startswith("2 1"))
    c.check("following changed nothing on the trail", trail(s, "north road")["cairns"] == 3 and len(trail(s, "north road")["links"]) == 2)

    # --- Tall cairns are one cairn, whichever block is used
    s.c(f"clear {BOT}")
    tall = [(X0 - 6, Y, Z0 + 6), (X0 + 6, Y, Z0 + 6)]
    for pos in tall:
        build(s, pos, 10)
    part = lambda pos, up: (pos[0], pos[1] + up, pos[2])
    compass(s, "Tall Way")
    c.check("the top block of a tall cairn starts a trail", *mark_with(part(tall[0], 2), "Tall Way starts here"))
    c.check("the bottom block is that same cairn", *mark_with(tall[0], "Cairn selected"))
    c.check("so is the middle one", *mark_with(part(tall[0], 1), "no longer selected"))
    c.check("another joins by its middle", *mark_with(part(tall[1], 1), "Added to Tall Way"))
    t = trail(s, "tall way")
    c.check("two tall cairns, one link", t["cairns"] == 2 and len(t["links"]) == 1, t)
    s.hold("minecraft:compass", 1)
    c.check("a plain compass works on the top block too", *mark_with(part(tall[1], 2), "now follows Tall Way"))
    s.c(f"setblock {tall[0][0]} {Y + 2} {tall[0][2]} minecraft:air")
    c.check("made shorter, it is still on the trail", trail(s, "tall way")["cairns"] == 2, trail(s, "tall way"))
    for pos in tall:
        s.c(f"fill {pos[0]} {Y} {pos[2]} {pos[0]} {Y + 2} {pos[2]} minecraft:air")
    s.c("kill @e[type=minecraft:item]")

    # --- A selection left behind doesn't stop a distant cairn joining
    far, near_far = (X0 + 100, Y, Z0), (X0 + 108, Y, Z0)
    s.c(f"forceload add {far[0] - 8} {far[2] - 8} {near_far[0] + 8} {far[2] + 8}")
    s.c(f"fill {far[0] - 4} {Y - 1} {Z0 - 3} {near_far[0] + 4} {Y - 1} {Z0 + 3} minecraft:stone")
    s.c(f"fill {far[0] - 4} {Y} {Z0 - 3} {near_far[0] + 4} {Y + 5} {Z0 + 3} minecraft:air")
    build(s, far, 3)
    build(s, near_far, 3)
    compass(s, "Long Way")
    mark_with(line[1], "Long Way starts here")
    c.check("select a cairn, to be forgotten", *mark_with(line[1], "Cairn selected"))
    s.tp(far[0] - 1.5, Y, Z0 + 0.5)
    time.sleep(3)
    c.check("one 100 blocks on still joins", *mark_with(far, "Added to Long Way, but no other cairn"))
    c.check("and the next links to it", *mark_with(near_far, "Added to Long Way"))
    t = trail(s, "long way")
    c.check("three cairns, one link", t["cairns"] == 3 and len(t["links"]) == 1, t)
    mark_with(far, "Cairn selected")
    s.look(line[1][0] - 1.5, Y, Z0 + 0.5, line[1][0] + 0.5, Y + 0.3, Z0 + 0.5, settle=3)
    c.check("two on the trail but too far apart: told so", *mark_with(line[1], "Too far apart"))
    c.check("and then it can be selected", *mark_with(line[1], "Cairn selected"))
    mark_with(line[1], "no longer selected")

    # --- Spectators can only look
    s.c(f"gamemode spectator {BOT}")
    aim(s, line[1], 0.3)
    mark = chat.mark()
    click(s)
    s.instruct("hold", "sneak 20")
    time.sleep(0.3)
    click(s)
    after = trail(s, "long way")
    c.check("a spectator's compass does nothing to a cairn", after == t and "Cairn" not in chat.since(mark)
            and "Long Way" not in chat.since(mark), (after, chat.since(mark)[-160:]))
    time.sleep(1)
    s.c(f"gamemode survival {BOT}")
    for pos in (far, near_far):
        s.c(f"setblock {pos[0]} {Y} {pos[2]} minecraft:air")
    s.c(f"forceload remove {far[0] - 8} {far[2] - 8} {near_far[0] + 8} {far[2] + 8}")
    s.c("kill @e[type=minecraft:item]")

    # --- Which game modes may change them
    s.c(f"gamemode adventure {BOT}")
    compass(s, "Long Way")
    c.check("adventure, off the list: told no", *mark_with(line[0], "can't change trails in this game mode"))
    c.check("and the trail is as it was", line[0][0] not in [int(n) for n in re.findall(r"-?\d+", str(trail(s, "long way")["links"]))]
            and trail(s, "long way")["cairns"] == 1, trail(s, "long way"))
    s.hold("minecraft:compass", 1)
    c.check("but a plain compass still follows", *mark_with(line[0], "now follows North Road"))
    s.hold("minecraft:iron_pickaxe", 1)
    aim_face(s, line[0], 0.125, 0.4)
    click(s)
    c.check("and a pickaxe shapes nothing", sizes(s, line[0]) == ["large"] * 3, sizes(s, line[0]))
    s.c("ettest config cairns.gameModes adventure")
    time.sleep(1)
    aim_face(s, line[0], 0.125, 0.4)
    click(s)
    c.check("adventure on the list: the pickaxe shapes", sizes(s, line[0]) == ["large", "medium", "large"], sizes(s, line[0]))
    compass(s, "Long Way")
    c.check("and the compass marks", *mark_with(line[0], "Added to Long Way"))
    s.c(f"gamemode survival {BOT}")
    c.check("survival off the list: told no", *mark_with(line[2], "can't change trails in this game mode"))
    s.c("ettest config cairns.gameModes creative,survival")
    time.sleep(1)
    c.check("back on it: allowed", *mark_with(line[2], "Added to Long Way"))

    # --- Leaving
    compass(s, "North Road")
    aim(s, line[2], 0.3)
    s.instruct("hold", "sneak 30")
    time.sleep(0.3)
    mark = chat.mark()
    click(s)
    c.check("crouching takes a cairn off the trail", chat.wait_for("Removed from North Road", mark, 2) and trail(s, "north road")["cairns"] == 2,
            trail(s, "north road"))
    time.sleep(1.5)
    s.c(f"setblock {line[1][0]} {Y} {line[1][2]} minecraft:air")
    c.check("a cairn that is gone is off the trail", trail(s, "north road")["cairns"] == 1, trail(s, "north road"))
    s.c(f"setblock {line[0][0]} {Y} {line[0][2]} minecraft:air")
    s.c("kill @e[type=minecraft:item]")
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
