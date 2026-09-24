"""Phase 7: evokers glow when their vexes are summoned, and only then.

    python tools/testkit/check_evoker_glow.py

Vexes are spawned by /ettest spawnvex in vanilla's summon order (owner set before the vex
joins the level); the last check lets a real evoker cast at TestBot.
"""
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from harness import BOT, Checks, Session, ensure_client

VEX_AT = (X0 + 8, SURFACE_Y + 1, Z0 + 8)
E1 = (X0 + 8.5, SURFACE_Y, Z0 + 5.5)   # 3 blocks from the vex
E2 = (X0 + 4.5, SURFACE_Y, Z0 + 8.5)   # about 3.5 blocks from the vex
E3 = (X0 - 9.5, SURFACE_Y, Z0 - 9.5)   # about 25 blocks from the vex
FAR = (X0 + 300, 200, Z0 + 300)        # a chunk that can unload (more than view distance from TestBot)


def summon_evoker(s, pos, tag, ai=False):
    nbt = f"{{PersistenceRequired:1b,Tags:[\"{tag}\"]{'' if ai else ',NoAI:1b'}}}"
    s.c(f"summon minecraft:evoker {pos[0]} {pos[1]} {pos[2]} {nbt}")
    return uuid_of(s, tag)


def uuid_of(s, tag):
    out = s.c(f"execute as @e[tag={tag},limit=1] run data get entity @s UUID")
    if "[I;" not in out:
        return None
    ints = [int(x) for x in out.split("[I;")[1].split("]")[0].split(",")]
    raw = b"".join((n & 0xFFFFFFFF).to_bytes(4, "big") for n in ints)
    hexed = raw.hex()
    return f"{hexed[:8]}-{hexed[8:12]}-{hexed[12:16]}-{hexed[16:20]}-{hexed[20:]}"


def glow_of(s, pos):
    """The glowing effect on the evoker standing at pos, or None."""
    found = s.json(f"ettest entities {int(pos[0])} {int(pos[1])} {int(pos[2])} 1")
    for entity in found if isinstance(found, list) else []:
        if entity["type"] == "minecraft:evoker":
            for effect in entity["effects"]:
                if effect["id"] == "minecraft:glowing":
                    return effect
    return None


def clear_glow(s):
    s.c("effect clear @e[type=minecraft:evoker]")
    s.c("kill @e[type=minecraft:vex]")
    time.sleep(0.3)


def main(s=None):
    s = s or Session()
    c = Checks("7-evoker-glow")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    build_overworld(s)
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.c("kill @e[type=minecraft:evoker]")
    e1 = summon_evoker(s, E1, "e1")
    summon_evoker(s, E2, "e2")
    summon_evoker(s, E3, "e3")
    c.check("three evokers summoned", e1 is not None, e1)

    # An evoker's own vex: only that evoker lights up; ambient, no particles, 10 s.
    clear_glow(s)
    s.c(f"ettest spawnvex {VEX_AT[0]} {VEX_AT[1]} {VEX_AT[2]} {e1}")
    time.sleep(0.5)
    g1, g2, g3 = glow_of(s, E1), glow_of(s, E2), glow_of(s, E3)
    c.check("owned vex: its evoker glows", g1 is not None, g1)
    c.check("owned vex: glow is ambient with particles hidden, ~200 ticks",
            g1 and g1["ambient"] and not g1["visible"] and 180 <= g1["duration"] <= 200, g1)
    c.check("owned vex: other evokers don't glow", g2 is None and g3 is None, (g2, g3))

    # Another summon refreshes the timer.
    time.sleep(2)
    before = (glow_of(s, E1) or {}).get("duration", 0)
    s.c(f"ettest spawnvex {VEX_AT[0]} {VEX_AT[1]} {VEX_AT[2]} {e1}")
    time.sleep(0.3)
    after = (glow_of(s, E1) or {}).get("duration", 0)
    c.check("a second summon refreshes the glow", after > before, (before, after))

    # An ownerless vex: every evoker within 15 blocks.
    clear_glow(s)
    s.c(f"ettest spawnvex {VEX_AT[0]} {VEX_AT[1]} {VEX_AT[2]} none")
    time.sleep(0.5)
    c.check("ownerless vex: evokers within 15 blocks glow", glow_of(s, E1) and glow_of(s, E2))
    c.check("ownerless vex: an evoker 25 blocks away doesn't", glow_of(s, E3) is None, glow_of(s, E3))

    # A vex owned by something else (a player's summon, say): nothing glows.
    clear_glow(s)
    s.c(f"summon minecraft:zombie {X0 + 8} {SURFACE_Y} {Z0 + 9} {{NoAI:1b,Tags:[\"owner\"]}}")
    zombie = uuid_of(s, "owner")
    s.c(f"ettest spawnvex {VEX_AT[0]} {VEX_AT[1]} {VEX_AT[2]} {zombie}")
    time.sleep(0.5)
    c.check("vex owned by a non-evoker: nothing glows", glow_of(s, E1) is None and glow_of(s, E2) is None)
    s.c("kill @e[tag=owner]")

    # Evoker fangs no longer count.
    clear_glow(s)
    s.c(f"summon minecraft:evoker_fangs {VEX_AT[0]} {SURFACE_Y} {VEX_AT[2]}")
    time.sleep(0.5)
    c.check("evoker fangs: nothing glows", glow_of(s, E1) is None and glow_of(s, E2) is None)

    # Duration follows the config.
    clear_glow(s)
    s.c("ettest config evokerGlow.evokerGlowTicks 400")
    s.c(f"ettest spawnvex {VEX_AT[0]} {VEX_AT[1]} {VEX_AT[2]} {e1}")
    time.sleep(0.3)
    g = glow_of(s, E1)
    c.check("evokerGlowTicks=400: glow lasts ~400 ticks", g and 380 <= g["duration"] <= 400, g)
    s.c("ettest config evokerGlow.evokerGlowTicks 200")

    # A vex reloaded with its chunk is not "freshly created": no glow.
    clear_glow(s)
    fx, fy, fz = FAR
    s.c(f"forceload add {fx} {fz}")
    s.wait(lambda: "passed" in s.c(f"execute if loaded {fx} {fy} {fz}").lower(), timeout=60, interval=1)
    far_evoker = summon_evoker(s, FAR, "far")
    vex = s.c(f"ettest spawnvex {fx} {fy + 2} {fz + 2} none").strip()
    s.c(f"data merge entity {vex} {{PersistenceRequired:1b,NoAI:1b}}")
    time.sleep(0.3)
    fresh = glow_of(s, FAR)
    s.c(f"effect clear {far_evoker}")
    s.c(f"forceload remove {fx} {fz}")
    unloaded = s.wait(lambda: "No entity was found" in s.c(f"data get entity {far_evoker} UUID"), timeout=30, interval=1)
    s.c(f"forceload add {fx} {fz}")
    reloaded = s.wait(lambda: "No entity was found" not in s.c(f"data get entity {vex} UUID"), timeout=30, interval=1)
    time.sleep(1)
    c.check("far setup: the fresh vex made its evoker glow", fresh is not None, fresh)
    c.check("chunk unloaded and reloaded with the vex", unloaded and reloaded, (unloaded, reloaded))
    c.check("vex reloaded from disk: no glow", glow_of(s, FAR) is None, glow_of(s, FAR))
    s.c(f"kill {vex}")
    s.c(f"kill {far_evoker}")
    s.c(f"forceload remove {fx} {fz}")

    # A real evoker casting at TestBot.
    s.c("kill @e[type=minecraft:evoker]")
    clear_glow(s)
    s.c(f"effect give {BOT} minecraft:resistance 60 4 true")
    s.c(f"effect give {BOT} minecraft:regeneration 60 4 true")
    real = (X0 + 0.5, SURFACE_Y, Z0 + 9.5)
    summon_evoker(s, real, "real", ai=True)
    glowed = s.wait(lambda: s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 12") and any(
        e["type"] == "minecraft:evoker" and any(f["id"] == "minecraft:glowing" for f in e["effects"])
        for e in s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 12")), timeout=40, interval=1)
    vexes = [e for e in s.json(f"ettest entities {X0} {SURFACE_Y} {Z0} 16") if e["type"] == "minecraft:vex"]
    c.check("a real evoker summoning vexes at TestBot glows", glowed and vexes, len(vexes))
    s.c("kill @e[type=minecraft:evoker]")
    s.c("kill @e[type=minecraft:vex]")
    s.c(f"effect clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
