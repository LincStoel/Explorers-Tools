"""Saddlebag chests: a horse-family animal that dies carrying saddlebags with something in them (or wearing
armor/a carpet) leaves a chest of everything it carried, saddle included; otherwise its things drop the
vanilla way.

    python tools/testkit/check_horse_chest.py

Needs only the server (no TestBot). Each case summons one animal from NBT, /kills it, then reads the loose
item entities and container blocks around it with /ettest drops. Worn items are summoned with
body_armor_drop_chance 2.0, which is what equipping one through the horse's screen sets.
"""
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from harness import Checks, Session

SADDLE = '{id:"minecraft:saddle",count:1}'
RADIUS = 4


def summon(s, entity, pos, nbt):
    s.c(f"summon minecraft:{entity} {pos[0] + 0.5} {pos[1]} {pos[2] + 0.5} {{Tags:[\"hc\"],NoAI:1b,Tame:1b,{nbt}}}")


def kill_and_read(s, pos):
    s.c("kill @e[tag=hc]")
    time.sleep(0.6)
    return s.json(f"ettest drops {pos[0]} {pos[1]} {pos[2]} {RADIUS}")


def loose(drops):
    """Loose item ids to total counts."""
    totals = {}
    for item in drops.get("items", []):
        totals[item["id"]] = totals.get(item["id"], 0) + item["count"]
    return totals


def contents(container):
    totals = {}
    for item in container["items"]:
        totals[item["id"]] = totals.get(item["id"], 0) + item["count"]
    return totals


def clear(s, pos):
    x, y, z = pos
    s.c(f"kill @e[type=minecraft:item,x={x - RADIUS - 2},y={y - RADIUS - 2},z={z - RADIUS - 2},dx=14,dy=14,dz=14]")
    s.c(f"fill {x - RADIUS} {y} {z - RADIUS} {x + RADIUS} {y + RADIUS} {z + RADIUS} minecraft:air")


def full_donkey_case(s, c, pos, label, expect_chest=True):
    """A donkey with a saddle and two stacks in its saddlebag. Also used by check_toggles with the feature off."""
    clear(s, pos)
    summon(s, "donkey", pos, f'ChestedHorse:1b,SaddleItem:{SADDLE},'
                             f'Items:[{{Slot:0b,id:"minecraft:diamond",count:5}},{{Slot:7b,id:"minecraft:oak_log",count:32}}]')
    drops = kill_and_read(s, pos)
    chests = drops.get("containers", [])
    items = loose(drops)
    if expect_chest:
        chest = chests[0] if len(chests) == 1 else None
        c.check(f"{label}: one chest is left", chest is not None and chest["block"] == "minecraft:chest", drops)
        c.check(f"{label}: it holds the saddlebag and the saddle",
                chest is not None and contents(chest) == {"minecraft:diamond": 5, "minecraft:oak_log": 32, "minecraft:saddle": 1},
                chest)
        c.check(f"{label}: nothing it carried drops loose (and no chest item)",
                not any(k in items for k in ("minecraft:diamond", "minecraft:oak_log", "minecraft:saddle", "minecraft:chest")),
                items)
    else:
        c.check(f"{label}: no chest; everything drops loose the vanilla way",
                not chests and items.get("minecraft:diamond") == 5 and items.get("minecraft:oak_log") == 32
                and items.get("minecraft:saddle") == 1 and items.get("minecraft:chest") == 1, drops)


def main(s=None):
    s = s or Session()
    c = Checks("horse-chest")
    build_overworld(s)
    s.c("gamerule doMobLoot true")
    y = SURFACE_Y
    a, b, d, e, f, g, h = ((X0 - 6, y, Z0 - 6), (X0, y, Z0 - 6), (X0 + 6, y, Z0 - 6), (X0 - 6, y, Z0),
                           (X0 + 6, y, Z0), (X0 - 6, y, Z0 + 6), (X0 + 6, y, Z0 + 6))

    full_donkey_case(s, c, a, "donkey with full saddlebag")

    # Saddle and empty saddlebag: vanilla.
    clear(s, b)
    summon(s, "donkey", b, f"ChestedHorse:1b,SaddleItem:{SADDLE}")
    drops = kill_and_read(s, b)
    items = loose(drops)
    c.check("donkey with saddle, empty saddlebag: no chest; saddle and chest drop loose",
            not drops.get("containers") and items.get("minecraft:saddle") == 1 and items.get("minecraft:chest") == 1, drops)

    # Saddlebag empty but wearing a carpet: the carpet goes in the chest.
    clear(s, d)
    summon(s, "llama", d, 'ChestedHorse:1b,Strength:3,body_armor_item:{id:"minecraft:red_carpet",count:1},'
                          'body_armor_drop_chance:2.0f')
    drops = kill_and_read(s, d)
    chests, items = drops.get("containers", []), loose(drops)
    c.check("llama with carpet, empty saddlebag: a chest holds the carpet",
            len(chests) == 1 and contents(chests[0]) == {"minecraft:red_carpet": 1}, drops)
    c.check("llama with carpet: no loose carpet or chest item",
            "minecraft:red_carpet" not in items and "minecraft:chest" not in items, items)

    # No saddlebag: armor and saddle drop loose.
    clear(s, e)
    summon(s, "horse", e, f'SaddleItem:{SADDLE},body_armor_item:{{id:"minecraft:iron_horse_armor",count:1}},'
                          'body_armor_drop_chance:2.0f')
    drops = kill_and_read(s, e)
    items = loose(drops)
    c.check("horse with saddle and armor, no saddlebag: no chest; both drop loose",
            not drops.get("containers") and items.get("minecraft:saddle") == 1 and items.get("minecraft:iron_horse_armor") == 1,
            drops)

    # In water: the chest is waterlogged.
    clear(s, f)
    fx, fy, fz = f
    s.c(f"fill {fx - 2} {fy - 2} {fz - 2} {fx + 2} {fy + 1} {fz + 2} minecraft:stone")
    s.c(f"fill {fx - 1} {fy - 1} {fz - 1} {fx + 1} {fy + 1} {fz + 1} minecraft:water")
    summon(s, "llama", (fx, fy - 1, fz), 'ChestedHorse:1b,Strength:3,Items:[{Slot:0b,id:"minecraft:emerald",count:9}]')
    drops = kill_and_read(s, (fx, fy - 1, fz))
    chests = drops.get("containers", [])
    c.check("llama dying in water: a waterlogged chest holds its saddlebag",
            len(chests) == 1 and chests[0]["waterlogged"] and contents(chests[0]) == {"minecraft:emerald": 9}, drops)
    s.c(f"fill {fx - 2} {fy - 2} {fz - 2} {fx + 2} {fy + 1} {fz + 2} minecraft:air")
    s.c(f"fill {fx - 2} {fy - 2} {fz - 2} {fx + 2} {fy - 1} {fz + 2} minecraft:stone")

    # doMobLoot off: vanilla wouldn't drop the carpet, so the chest doesn't get it either.
    clear(s, g)
    s.c("gamerule doMobLoot false")
    summon(s, "llama", g, 'ChestedHorse:1b,Strength:3,body_armor_item:{id:"minecraft:blue_carpet",count:1},'
                          'body_armor_drop_chance:2.0f,Items:[{Slot:1b,id:"minecraft:gold_ingot",count:4}]')
    drops = kill_and_read(s, g)
    s.c("gamerule doMobLoot true")
    chests, items = drops.get("containers", []), loose(drops)
    c.check("doMobLoot false: the chest holds the saddlebag but not the carpet",
            len(chests) == 1 and contents(chests[0]) == {"minecraft:gold_ingot": 4} and "minecraft:blue_carpet" not in items,
            drops)

    # A full mule: 15 stacks plus the saddle, all in one chest.
    clear(s, h)
    bag = ",".join(f'{{Slot:{i}b,id:"minecraft:cobblestone",count:64}}' for i in range(15))
    summon(s, "mule", h, f"ChestedHorse:1b,SaddleItem:{SADDLE},Items:[{bag}]")
    drops = kill_and_read(s, h)
    chests, items = drops.get("containers", []), loose(drops)
    c.check("mule with a full saddlebag: one chest holds all 15 stacks and the saddle",
            len(chests) == 1 and contents(chests[0]) == {"minecraft:cobblestone": 960, "minecraft:saddle": 1}
            and "minecraft:cobblestone" not in items, drops)

    # Nowhere to put a chest: vanilla.
    box = (X0, y, Z0 + 6)
    clear(s, box)
    summon(s, "donkey", box, 'ChestedHorse:1b,Items:[{Slot:0b,id:"minecraft:diamond",count:3}]')
    bx, by, bz = box
    s.c(f"fill {bx - 3} {by} {bz - 3} {bx + 3} {by + 3} {bz + 3} minecraft:stone")
    drops = kill_and_read(s, box)
    items = loose(drops)
    c.check("no free block within 2: no chest; the saddlebag drops loose",
            not drops.get("containers") and items.get("minecraft:diamond") == 3 and items.get("minecraft:chest") == 1, drops)
    s.c(f"fill {bx - 3} {by} {bz - 3} {bx + 3} {by + 3} {bz + 3} minecraft:air")

    s.c("kill @e[type=minecraft:item]")
    return c.summary()


if __name__ == "__main__":
    main()
