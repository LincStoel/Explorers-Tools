"""A bottle of dragon's breath points a compass at an End city, a different one each time.

    python tools/testkit/check_end_city.py
"""
import random
import time

from harness import BOT, Chat, Checks, Session, ensure_client

END = "minecraft:the_end"
BREATH = "minecraft:dragon_breath"
FORTRESS_NAME = '{"translate":"item.explorerstools.nether_fortress_compass","color":"gold","italic":false}'
COMPASS = "minecraft:compass"
X, Y, Z = 2000, 120, 2000


def has(s, advancement):
    return "passed" in s.c(f"execute if entity @a[name={BOT},advancements={{explorerstools:{advancement}=true}}]").lower()


def main(s=None):
    s = s or Session()
    c = Checks("end-city")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    c.check("the root advancement is given on joining", has(s, "root"))
    s.c(f"advancement revoke {BOT} only explorerstools:end_city_compass")
    s.c(f"execute in {END} run forceload add {X} {Z}")
    s.c(f"execute in {END} run fill {X - 3} {Y - 1} {Z - 3} {X + 3} {Y - 1} {Z + 3} minecraft:end_stone")
    s.tp(X + 0.5, Y, Z + 0.5, dim=END)
    time.sleep(4)
    found = []
    for turn in range(2):
        s.c(f"clear {BOT}")
        s.hold(COMPASS, 1, hand="off")
        s.hold(BREATH, 2)
        mark = chat.mark()
        started = time.time()
        s.instruct("press", "use")
        answered = chat.wait_for("The breath seeps into your compass", mark, 30)
        took = time.time() - started
        time.sleep(0.5)
        inv = s.inv()
        compasses = [inv["offHand"]] if "lodestone" in inv["offHand"] else []
        c.check(f"use {turn + 1}: a compass is attuned within 5 s", answered and len(compasses) == 1 and took < 5, (f"{took:.1f} s", inv))
        bottles = [i for i in inv.get("slots", []) if i["id"] == "minecraft:glass_bottle"]
        c.check(f"use {turn + 1}: one breath used, its bottle handed back",
                inv["mainHand"]["id"] == BREATH and inv["mainHand"]["count"] == 1 and len(bottles) == 1, inv)
        if compasses:
            at = compasses[0]["lodestone"]
            found.append((at["x"], at["z"]))
            c.check(f"use {turn + 1}: named End City Compass", compasses[0].get("name") == "End City Compass", compasses)
            built = s.c(f"execute in {END} run ettest startat minecraft:end_city {at['x']} {at['z']}").strip()
            c.check(f"use {turn + 1}: a city really is there", built == "true", (at, built))
    c.check("the second bottle finds another city", len(set(found)) == 2, found)
    c.check("the advancement is granted", has(s, "end_city_compass"))
    # A compass another finder named takes the new name; one a player named keeps it.
    for name, expected in ((FORTRESS_NAME, "End City Compass"), ('"Bob"', "Bob")):
        s.c(f"clear {BOT}")
        s.c(f"item replace entity {BOT} weapon.offhand with {COMPASS}[custom_name='{name}',explorerstools:attuned=\"explorerstools:fortress_finder\"]")
        before = s.inv()["offHand"].get("name")
        s.hold(BREATH, 1)
        mark = chat.mark()
        s.instruct("press", "use")
        chat.wait_for("The breath seeps into your compass", mark, 30)
        time.sleep(0.5)
        off = s.inv()["offHand"]
        c.check(f"a fortress compass called {before} is then called {expected}", before and off.get("name") == expected
                and off.get("attuned") == "explorerstools:end_city", off)

    # The city found is marked, and stays marked once its chunk, saved before the search, has unloaded.
    x, z = (random.randrange(10000, 90000) for _ in "xz")
    city = s.json(f"execute in {END} run ettest nearest minecraft:end_city {x} 60 {z} 100")
    at = f"{city['x']} {city['z']}"
    s.c(f"execute in {END} run forceload add {at}")
    loaded = lambda: "passed" in s.c(f"execute in {END} if loaded {city['x']} 60 {city['z']}").lower()
    s.wait(loaded, timeout=60)
    time.sleep(3)
    s.c("save-all flush")
    located = f"execute in {END} run ettest located minecraft:end_city {at}"
    before = s.c(located).strip()
    new = s.json(f"execute in {END} run ettest findnew {x} 60 {z} minecraft:end_city")
    c.check("a search for a new city finds the nearest and marks it", (new.get("x"), new.get("z")) == (city["x"], city["z"])
            and (before, s.c(located).strip()) == ("0", "1"), (city, new, before))
    s.c(f"execute in {END} run forceload remove {at}")
    s.wait(lambda: not loaded(), timeout=60)
    time.sleep(20)
    c.check("and it is still marked after its chunk unloads", s.c(located).strip() == "1", s.c(located))

    # Several kinds at once: only the one it returns is marked.
    kinds = ["minecraft:mineshaft", "minecraft:shipwreck", "minecraft:trial_chambers", "minecraft:ruined_portal", "minecraft:village_plains"]
    x, z = (random.randrange(10000, 90000) for _ in "xz")
    nearest = {kind: s.json(f"ettest nearest {kind} {x} 60 {z} 100") for kind in kinds}
    new = s.json(f"ettest findnew {x} 60 {z} {' '.join(kinds)}")
    marks = {kind: s.c(f"ettest located {kind} {at['x']} {at['z']}").strip() for kind, at in nearest.items() if at.get("found")}
    marked = [kind for kind, times in marks.items() if times == "1"]
    c.check("a search for several kinds marks only the one it returns", len(marks) > 2 and len(marked) == 1
            and (nearest[marked[0]]["x"], nearest[marked[0]]["z"]) == (new.get("x"), new.get("z")), (marks, nearest, new))

    # Dragon's breath doesn't get in the way of what is in the other hand.
    s.c(f"clear {BOT}")
    s.hold("minecraft:golden_apple", 2, hand="off")
    s.hold(BREATH, 1)
    s.instruct("hold", "use 50")
    time.sleep(3.5)
    inv = s.inv()
    c.check("breath in the main hand, food in the off hand: it is eaten", inv["offHand"].get("count") == 1 and inv["mainHand"]["id"] == BREATH, inv)
    s.c(f"clear {BOT}")
    s.hold(BREATH, 1)
    mark = chat.mark()
    s.instruct("press", "use")
    c.check("an empty off hand is still told to hold a compass", chat.wait_for("Try holding a compass", mark, 3), chat.since(mark)[-160:])
    s.c(f"clear {BOT}")
    s.tp(5000.5, 63, 5000.5)
    return c.summary()


if __name__ == "__main__":
    main()
