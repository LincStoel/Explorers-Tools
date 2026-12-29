"""Via Romana: smoke that takes the charted road, and cairns as its travel points. Needs setup.py --via-romana.

    python tools/testkit/check_via_romana.py
"""
import itertools
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from check_cairns import CAIRN, aim, block, build, click, compass, data, sizes, trail
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

Y = SURFACE_Y
WEST, EAST = (X0 - 8, Y, Z0), (X0 + 8, Y, Z0)
# Out to the south and back: 26 blocks for cairns 16 apart.
BEND = [(-8, 2), (-8, 5), (-4, 6), (0, 6), (4, 6), (8, 5), (8, 2)]
DETOUR = [(-8, 2), (-8, 9), (-4, 9), (-4, 2), (0, 2), (0, 9), (4, 9), (8, 9), (8, 2)]
TAGS = itertools.count()


def report(s):
    """client_report finds the last report with a tag, so each needs its own."""
    return client_report(s, f"via-romana-{time.time():.0f}-{next(TAGS)}")


def chart(s, road):
    return s.c("ettest road " + " ".join(f"{X0 + x} {Y} {Z0 + z}" for x, z in road))


def screen(s, wanted=None, timeout=5):
    """The screen that is up, once it is the wanted one."""
    return s.wait(lambda: (lambda up: up if wanted is None or up == wanted else None)(report(s).get("screen")), timeout) or report(s).get("screen")


def links(s, wanted):
    """The linked blocks, once there are that many."""
    s.wait(lambda: len(s.json("ettest roads")["links"]) == wanted, 3)
    return s.json("ettest roads")["links"]


def smoke(s, by_road):
    """A report once the smoke does or doesn't go by road. It is laid again every two seconds or so."""
    s.wait(lambda: (lambda seen: seen["trail"].startswith("1 1") and bool(seen["byRoad"]) == by_road)(report(s)), 6)
    return report(s)


def main(s=None):
    s = s or Session()
    c = Checks("via-romana")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    build_overworld(s)
    s.c("ettest roadsclear")
    for pos in (WEST, EAST):
        for up in range(3):
            s.c(f"setblock {pos[0]} {Y + up} {pos[2]} minecraft:air")
    s.c("kill @e[type=minecraft:item]")
    time.sleep(1)

    build(s, WEST, 3)
    build(s, EAST, 6)
    c.check("cairns are in Via Romana's tag for travel points",
            "passed" in s.c(f"execute if block {WEST[0]} {Y} {WEST[2]} #via_romana:warp_block"))
    c.check("and so are signs, still", "passed" in s.c(f"setblock {X0} {Y} {Z0 - 5} minecraft:oak_sign") + s.c(
        f"execute if block {X0} {Y} {Z0 - 5} #via_romana:warp_block"))
    s.c(f"setblock {X0} {Y} {Z0 - 5} minecraft:air")
    s.c("reload")
    time.sleep(3)
    c.check("and it is still there after /reload", "passed" in s.c(f"execute if block {WEST[0]} {Y} {WEST[2]} #via_romana:warp_block"))

    # --- The smoke
    compass(s, "Roman Way")
    aim(s, WEST, 0.3)
    click(s)
    aim(s, EAST, 0.3)
    click(s)
    c.check("two cairns, linked", len(trail(s, "roman way").get("links", [])) == 1, trail(s, "roman way"))
    s.look(X0 + 0.5, Y + 8, Z0 - 7, X0 + 0.5, Y, Z0 + 3)
    seen = smoke(s, False)
    c.check("no road: the smoke runs straight", seen["trail"].startswith("1 1") and seen["byRoad"] == "", seen)
    chart(s, BEND)
    seen = smoke(s, True)
    middle = [float(n.replace(",", ".")) for n in seen["byRoad"].split()] if seen["byRoad"] else []
    c.check("a road charted between them: the smoke takes it", len(middle) == 3 and abs(middle[0] - X0 - 0.5) < 1.5
            and abs(middle[1] - Y) < 0.1 and abs(middle[2] - Z0 - 6.5) < 1, seen["byRoad"])
    s.c(f"gamemode spectator {BOT}")
    s.look(X0 + 0.5, Y + 9, Z0 - 6, X0 + 0.5, Y, Z0 + 3)
    s.instruct("shot", "via_romana_bend")
    time.sleep(1)
    s.c(f"gamemode survival {BOT}")
    # A roof over the road, as in a tunnel: the smoke stays on the road.
    s.c(f"fill {X0 - 6} {Y + 4} {Z0 + 4} {X0 + 6} {Y + 6} {Z0 + 9} minecraft:stone")
    time.sleep(3)
    seen = report(s)
    c.check("through a tunnel, it stays on the road", seen["byRoad"] and abs(float(seen["byRoad"].split()[1]) - Y) < 0.1, seen["byRoad"])
    s.c(f"fill {X0 - 6} {Y + 4} {Z0 + 4} {X0 + 6} {Y + 6} {Z0 + 9} minecraft:air")
    s.c("ettest roadsclear")
    c.check("the road gone, it runs straight again", smoke(s, False)["byRoad"] == "")
    chart(s, DETOUR)
    time.sleep(3)
    c.check("a road more than twice as long isn't taken", report(s)["byRoad"] == "", report(s)["byRoad"])
    s.c("ettest roadsclear")
    time.sleep(1)

    # --- Linking
    s.hold("via_romana:charting_map", 1)
    aim(s, WEST, 0.3)
    mark = chat.mark()
    click(s)
    c.check("the charting map on a cairn far from any road says so", chat.wait_for("no free spot on a charted road", mark, 3), chat.since(mark)[-200:])
    chart(s, BEND)
    time.sleep(2)
    click(s)
    up = screen(s, "LinkSignScreen")
    c.check("beside one, it opens Via Romana's link screen", up == "LinkSignScreen", up)
    s.instruct("escape")
    roads = links(s, 1)
    c.check("closing it links the cairn, named after its trail", roads == [f"{WEST[0]}, {Y}, {WEST[2]} Roman Way"], roads)
    aim(s, (EAST[0], Y + 1, EAST[2]), 0.3)
    click(s)
    up = screen(s, "LinkSignScreen")
    s.instruct("escape")
    roads = links(s, 2)
    c.check("used on the upper part, it links the bottom block", up == "LinkSignScreen" and f"{EAST[0]}, {Y}, {EAST[2]} Roman Way" in roads, roads)
    click(s)
    up = screen(s, "LinkSignScreen")
    s.instruct("escape")
    time.sleep(1)
    c.check("again, it opens that link to edit, and adds none", up == "LinkSignScreen" and len(s.json("ettest roads")["links"]) == 2, s.json("ettest roads"))

    # --- Travelling and mining
    s.hold("minecraft:iron_pickaxe", 1)
    for name, pos, bottom in (("the bottom", WEST, WEST), ("the upper part", (EAST[0], Y + 1, EAST[2]), EAST)):
        before = data(s, WEST) + data(s, EAST) + data(s, (EAST[0], Y + 1, EAST[2]))
        aim(s, pos, 0.3)
        s.instruct("hold", "attack 40")
        up = screen(s, "TeleportMapScreen", 8)
        time.sleep(1)
        c.check(f"attacking {name} of a linked cairn opens the map", up == "TeleportMapScreen", up)
        after = data(s, WEST) + data(s, EAST) + data(s, (EAST[0], Y + 1, EAST[2]))
        c.check("and takes no stones", before == after, after)
        s.instruct("escape")
        s.instruct("release", "attack")
        time.sleep(1)
    s.hold("minecraft:iron_pickaxe", 1)
    aim(s, (EAST[0], Y + 1, EAST[2]), 0.3)
    s.instruct("hold", "sneak 100")
    time.sleep(0.4)
    s.instruct("hold", "attack 200")
    top = (EAST[0], Y + 1, EAST[2])
    s.wait(lambda: len(sizes(s, top)) < 2, timeout=8, interval=0.05)
    s.instruct("release", "attack")
    time.sleep(0.3)
    up = report(s).get("screen")
    c.check("crouching, it can be mined", up == "none" and len(sizes(s, top)) < 2, (up, data(s, top)))
    s.instruct("release", "sneak")
    time.sleep(0.5)

    # --- Everything else still works on a linked cairn
    compass(s, "Roman Way")
    aim(s, WEST, 0.3)
    mark = chat.mark()
    click(s)
    c.check("the compass still selects a linked cairn", chat.wait_for("Cairn selected", mark, 3), chat.since(mark)[-200:])
    click(s)
    s.hold("minecraft:iron_pickaxe", 1)
    click(s)
    c.check("and a pickaxe still shapes it", "medium" in sizes(s, WEST), sizes(s, WEST))
    s.c(f"setblock {WEST[0]} {Y} {WEST[2]} minecraft:air")
    c.check("a cairn that is gone is no travel point", len(links(s, 1)) == 1, s.json("ettest roads"))

    s.c(f"fill {EAST[0]} {Y} {EAST[2]} {EAST[0]} {Y + 1} {EAST[2]} minecraft:air")
    c.check("nothing left behind", links(s, 0) == [] and block(s, EAST) != CAIRN, s.json("ettest roads"))
    s.c("ettest roadsclear")
    s.c("kill @e[type=minecraft:item]")
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
