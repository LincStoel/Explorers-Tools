"""RoadWeaver road crossings: a linked cairn on each bank where a road stops at water. Needs setup.py --roads (Better
RoadWeaver Slopes takes every bridge out) or --roads-plain (RoadWeaver leaves out the long ones itself), and a world with
those roads in it. Finds the crossings in the road files, not by the code under test.

    python tools/testkit/check_road_crossings.py
"""
import math
import re
import struct
import time

from harness import BOT, SERVER, Chat, Checks, Session, client_report, ensure_client, quit_client, restart_server

CAIRN = "explorerstools:cairn"
MIN_WIDTH = 24
MAX_BRIDGE, MIN_BRIDGE, MERGE = 24, 5, 8  # RoadWeaver's settings, as setup.py writes them


def read_nbt(raw):
    at = 0

    def num(fmt):
        nonlocal at
        value = struct.unpack_from(">" + fmt, raw, at)[0]
        at += struct.calcsize(fmt)
        return value

    def text():
        nonlocal at
        size = num("H")
        at += size
        return raw[at - size:at].decode("utf-8", "replace")

    def tag(kind):
        nonlocal at
        if 1 <= kind <= 6:
            return num("bhiqfd"[kind - 1])
        if kind == 7:
            at += num("i")
            return None
        if kind == 8:
            return text()
        if kind == 9:
            of = num("b")
            return [tag(of) for _ in range(num("i"))]
        if kind == 10:
            out = {}
            while (of := num("b")) != 0:
                name = text()
                out[name] = tag(of)
            return out
        return [num("i" if kind == 11 else "q") for _ in range(num("i"))]

    kind = num("b")
    text()
    return tag(kind)


def road_in(value):
    if not isinstance(value, dict):
        return None
    return value if "placements" in value else next(filter(None, map(road_in, value.values())), None)


def flat(a, b):
    return math.dist((a[0], a[2]), (b[0], b[2]))


def crossings(road):
    """(near bank, far bank) of each gap wide enough, by RoadWeaver's rules."""
    middles = [tuple(p["middle_pos"]) for p in road["placements"]]
    built = [bool(p["positions"]) and 9 <= i <= len(middles) - 7 for i, p in enumerate(road["placements"])]
    index = {pos: i for i, pos in enumerate(middles)}
    spans = []
    for a, b in sorted(sorted((index[tuple(s["start"])], index[tuple(s["end"])])) for s in road.get("spans", []) if s["type"] == "BRIDGE"):
        if spans and a <= spans[-1][1] + MERGE:
            spans[-1][1] = max(spans[-1][1], b)
        else:
            spans.append([a, b])
    for a, b in spans:
        if b - a + 1 >= MIN_BRIDGE and round(sum(flat(middles[i], middles[i + 1]) for i in range(a, b))) > MAX_BRIDGE:
            built[a:b + 1] = [False] * (b + 1 - a)
    roads = [i for i, ok in enumerate(built) if ok]
    return [(middles[a], middles[b]) for a, b in zip(roads, roads[1:]) if b > a + 1 and flat(middles[a], middles[b]) >= MIN_WIDTH]


def saved_crossings():
    level = re.search(r"level-name=(.*)", (SERVER / "server.properties").read_text(encoding="utf-8")).group(1).strip()
    found = []
    for path in (SERVER / level / "data" / "roadweaver" / "persistence" / "roads").rglob("*.nbt"):
        try:
            road = road_in(read_nbt(path.read_bytes()))
        except (struct.error, OSError):
            continue  # being written
        if road:
            found += crossings(road)
    return sorted(set(found), key=lambda c: (flat(*c), c))


def links(s):
    return [tuple(tuple(int(n) for n in end.split(", ")) for end in link.split(" - ")) for link in s.json("ettest trail crossings")["links"]]


def near(cairn, bank):
    return flat(cairn, bank) <= 14


def load(s, pos, add=True):
    s.c(f"forceload {'add' if add else 'remove'} {pos[0] - 16} {pos[2] - 16} {pos[0] + 16} {pos[2] + 16}")


def block(s, x, y, z):
    return s.c(f"ettest block {x} {y} {z}").strip()


def main(s=None, phase="road-crossings"):
    s = s or Session()
    c = Checks(phase)
    chat = Chat()
    found = s.wait(lambda: len(saved_crossings()) >= 6 and saved_crossings(), timeout=300, interval=5) or saved_crossings()
    c.check("RoadWeaver planned roads with crossings", found, f"{len(found)}: {[round(flat(*x)) for x in found]}")
    picked = [x for x in found if flat(*x) < 500][:20]
    # First only each bank's own chunk, as when a player comes just near enough. Some need the ground behind it too.
    for bank in (bank for one in picked for bank in one):
        s.c(f"ettest loadonly {bank[0]} {bank[2]}")
    waiting = lambda: s.json("ettest banks").get("banks", [])
    some = s.wait(waiting, timeout=60, interval=1)
    time.sleep(20)
    some = waiting()
    c.check("some banks wait for the ground behind them to load", some, some)
    quit_client(s)
    restart_server()
    s = Session()
    c.check("and are remembered over a restart", set(some) <= set(waiting()), waiting())
    for bank in (bank for one in picked for bank in one):
        load(s, bank)
    deadline = time.time() + 120  # for all of them

    linked = []
    for near_bank, far_bank in picked:
        width = round(flat(near_bank, far_bank))
        link = s.wait(lambda: next((l for l in links(s) if any(near(a, near_bank) and near(b, far_bank) for a, b in (l, l[::-1]))), None),
                      timeout=max(1.0, deadline - time.time()), interval=1)
        c.check(f"crossing {width} wide: its banks are linked", link, (near_bank, far_bank, link))
        if not link:
            continue
        linked.append((link, near_bank, far_bank))
        for x, y, z in link:
            stones = s.c(f"data get block {x} {y} {z} stones")
            sizes = re.findall(r'size: "(\w+)"', stones) + re.findall(r'size: "(\w+)"', s.c(f"data get block {x} {y + 1} {z} stones"))
            below = block(s, x, y - 1, z)
            source = re.search(r'source: "([^"]+)"', stones)
            c.check(f"  a cairn of six at {x} {y} {z}, on solid ground", len(sizes) == 6 and below not in ("minecraft:water", "minecraft:air", CAIRN),
                    (sizes, below, source and source.group(1)))
    c.check("no bank that has loaded is still waiting", not set(waiting()) & {"%d, %d, %d" % bank for one in picked for bank in one}, waiting())
    all_links = links(s)
    c.check("no crossing is linked to itself or twice", len(set(map(frozenset, all_links))) == len(all_links) and all(a != b for a, b in all_links), all_links)
    if not linked or not ensure_client(s, timeout=150):
        c.check("something to follow, and TestBot to follow it", False)
        return c.summary()

    # --- Following one with a plain compass
    s.reset_bot()
    link, _, _ = linked[0]
    (x, y, z), other = link
    s.c(f"gamemode creative {BOT}")
    s.tp(x + 0.5, y + 20, z + 0.5)
    time.sleep(6)
    s.hold("minecraft:compass", 1)
    ok = False
    for dx, dz in ((-1.5, 0), (1.5, 0), (0, -1.5), (0, 1.5)):
        fx, fz = math.floor(x + 0.5 + dx), math.floor(z + 0.5 + dz)
        if block(s, fx, y, fz) not in ("minecraft:air", "minecraft:short_grass"):
            continue
        s.instruct("release", "sneak")
        s.look(x + 0.5 + dx, y, z + 0.5 + dz, x + 0.5, y + 0.4, z + 0.5)
        mark = chat.mark()
        s.instruct("press", "use")
        if chat.wait_for("now follows Crossings", mark, 2):
            ok = True
            break
    c.check("a plain compass on a bank's cairn follows the crossings", ok, s.c(f"data get entity {BOT} SelectedItem"))
    time.sleep(3)
    shown = client_report(s, phase + "-shown").get("trail", "")
    c.check("and the smoke shows", re.match(r"[1-9]\d* 1", shown), shown)
    away = [(a - b) / max(1, flat(link[0], other)) for a, b in ((x, other[0]), (z, other[2]))]
    s.c(f"gamemode spectator {BOT}")
    s.look(x + 0.5 + away[0] * 7, y + 5, z + 0.5 + away[1] * 7, other[0], other[1], other[2], settle=4)
    s.instruct("shot", phase.replace("-", "_"))
    time.sleep(1)
    s.c(f"gamemode survival {BOT}")

    # --- A bank's cairn that is gone is off the trail, and isn't built again
    s.c(f"fill {x} {y} {z} {x} {y + 1} {z} minecraft:air")
    c.check("taken down, it is off the trail", link not in links(s), links(s))
    for _, a, b in linked:
        load(s, a, add=False)
        load(s, b, add=False)
    s.tp(x + 3000, 150, z)
    time.sleep(8)
    s.tp(x + 0.5, y + 3, z + 0.5)
    time.sleep(6)
    c.check("and stays gone when the chunk loads again", block(s, x, y, z) != CAIRN, block(s, x, y, z))
    s.c("kill @e[type=minecraft:item]")
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
