"""Trampling: an armored horse ridden at full speed hurts the hostile mobs it runs over. TestBot really rides.

    python tools/testkit/check_horse_trample.py
"""
import re
import time

from areas import SURFACE_Y, X0, Z0
from harness import BOT, Checks, Session, ensure_client

X = X0 + 60            # a track of its own, running towards +z
START, MOB_Z, END = Z0, Z0 + 26, Z0 + 60
ARMOR = 'body_armor_item:{id:"minecraft:iron_horse_armor",count:1},'
MOB_HEALTH = 100.0
# No armor attribute, so the damage dealt is the damage taken.
MOB = ('Tags:["target"],PersistenceRequired:1b,Silent:1b,Health:100f,attributes:[{id:"minecraft:generic.max_health",base:100d},'
       '{id:"minecraft:generic.armor",base:0d},{id:"minecraft:generic.movement_speed",base:0d}]')


def number(s, path, tag):
    match = re.search(r"data: (-?[\d.]+)[df]?", s.c(f"data get entity @e[tag={tag},limit=1] {path}"))
    return float(match.group(1)) if match else None


def ride(s, mob="minecraft:husk", armor=ARMOR, mob_z=MOB_Z):
    """Gallops past a mob standing slightly to one side. Returns its health, how far aside it went, and where the horse got to."""
    s.c("kill @e[tag=target]")
    s.c("kill @e[tag=steed]")
    s.tp(X + 0.5, SURFACE_Y, START + 0.5)
    s.c(f"summon minecraft:horse {X + 0.5} {SURFACE_Y} {START + 0.5} {{Tags:[\"steed\"],Tame:1b,{armor}"
        f"SaddleItem:{{id:\"minecraft:saddle\",count:1}},"
        f"attributes:[{{id:\"minecraft:generic.movement_speed\",base:0.225d}}]}}")
    s.c(f"summon {mob} {X + 1.1} {SURFACE_Y} {mob_z + 0.5} {{{MOB}}}")
    s.c(f"ride {BOT} mount @e[tag=steed,limit=1]")
    time.sleep(1)
    s.instruct("hold", "forward 85")
    time.sleep(5.5)
    result = number(s, "Health", "target"), (number(s, "Pos[0]", "target") or 0) - (X + 1.1), number(s, "Pos[2]", "steed")
    s.c(f"ride {BOT} dismount")
    return result


def main(s=None):
    s = s or Session()
    c = Checks("horse-trample")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    s.c(f"effect give {BOT} minecraft:resistance infinite 4 true")
    s.c(f"forceload add {X - 5} {START - 5} {X + 5} {END}")
    s.c(f"fill {X - 5} {SURFACE_Y - 1} {START - 5} {X + 5} {SURFACE_Y - 1} {END} minecraft:stone")
    s.c(f"fill {X - 5} {SURFACE_Y} {START - 5} {X + 5} {SURFACE_Y + 12} {END} minecraft:air")
    s.c(f"advancement revoke {BOT} only explorerstools:trampled")
    past = MOB_Z + 3

    health, aside, z = ride(s, armor="")
    c.check("no horse armor: a husk is unhurt", health == MOB_HEALTH and z > past, (health, aside, z))
    unarmored_aside = aside
    health, aside, z = ride(s, mob="minecraft:cow")
    c.check("a cow is unhurt", health == MOB_HEALTH and z > past, (health, aside, z))
    health, aside, z = ride(s, mob="minecraft:zombified_piglin")
    c.check("a calm zombified piglin is unhurt", health == MOB_HEALTH and z > past, (health, aside, z))
    # Soul sand holds a horse to little more than half its speed (it is at full speed within a few ticks anywhere else).
    s.c(f"fill {X - 5} {SURFACE_Y - 1} {START - 5} {X + 5} {SURFACE_Y - 1} {END} minecraft:soul_sand")
    health, aside, z = ride(s, mob_z=START + 8)
    c.check("slowed by soul sand: a husk is unhurt", health == MOB_HEALTH and z > START + 11, (health, aside, z))
    s.c(f"fill {X - 5} {SURFACE_Y - 1} {START - 5} {X + 5} {SURFACE_Y - 1} {END} minecraft:stone")
    granted = f"execute if entity @a[name={BOT},advancements={{explorerstools:trampled=true}}]"
    c.check("no advancement so far", "passed" not in s.c(granted).lower())

    health, aside, z = ride(s)
    c.check("armored, full speed: a husk loses exactly half a heart, once", health == MOB_HEALTH - 1 and z > past, (health, aside, z))
    c.check("it is pushed away from the horse, but not far", 0 < aside < 3, (aside, "without trampling", unarmored_aside))
    c.check("the advancement is granted", "passed" in s.c(granted).lower())

    s.c("kill @e[tag=target]")
    s.c("kill @e[tag=steed]")
    s.c(f"effect clear {BOT}")
    s.c(f"forceload remove {X - 5} {START - 5} {X + 5} {END}")
    return c.summary()


if __name__ == "__main__":
    main()
