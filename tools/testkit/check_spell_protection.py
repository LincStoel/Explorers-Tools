"""Phase 9: Ars Nouveau's Break can't break blocks inside a protected structure's pieces;
everything else keeps working. Needs Ars: run `setup.py --ars` and restart first.

    python tools/testkit/check_spell_protection.py

Uses the real ocean monument nearest the test site (found with /locate), and casts through
Ars' own SpellResolver with /ettest cast.
"""
import re
import time

from areas import SURFACE_Y, X0, Z0, build_overworld
from check_evoker_glow import uuid_of
from harness import BOT, SERVER, Chat, Checks, Session, ensure_client

BREAK = "glyph_touch,glyph_break"
BREAK_AOE = "glyph_touch,glyph_break,glyph_aoe"
LIGHT = "glyph_touch,glyph_light"


def protected(s, x, y, z):
    return s.c(f"ettest protected {x} {y} {z}").strip() == "true"


def block(s, x, y, z):
    return s.c(f"ettest block {x} {y} {z}").strip()


def cast(s, x, y, z, glyphs, face="up"):
    return s.c(f"ettest cast {BOT} {x} {y} {z} {face} {glyphs}").strip()


def find_edge(s, pieces, bounds):
    """A row crossing a piece boundary: (y, z, x_outside, x_inside) with protected() False then True."""
    for piece in pieces:
        y = piece[1] + 2
        z = (piece[2] + piece[5]) // 2
        states = [(x, protected(s, x, y, z)) for x in range(bounds[0] - 3, bounds[3] + 4)]
        for (xa, pa), (xb, pb) in zip(states, states[1:]):
            if not pa and pb:
                return y, z, xa, xb
    return None


def main(s=None):
    s = s or Session()
    c = Checks("9-spell-protection")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    probe = s.c(f"ettest cast {BOT} 0 0 0 up glyph_nothing")
    if not c.check("Ars Nouveau loaded (ettest cast available)", "unknown glyph" in probe, probe.strip()):
        return c.summary()
    s.reset_bot(gamemode="creative")

    located = s.c(f"execute positioned {X0} 64 {Z0} run locate structure minecraft:monument")
    match = re.search(r"\[(-?\d+), ~, (-?\d+)\]", located)
    c.check("/locate finds an ocean monument", match is not None, located.strip())
    if not match:
        return c.summary()
    mx, mz = int(match.group(1)), int(match.group(2))
    s.c(f"forceload add {mx - 48} {mz - 48} {mx + 48} {mz + 48}")
    s.tp(mx + 0.5, 70, mz + 0.5)
    time.sleep(4)
    info = s.json(f"ettest pieces minecraft:monument {mx} 50 {mz}")
    c.check("monument structure start found", info.get("valid"), info)
    if not info.get("valid"):
        return c.summary()
    edge = find_edge(s, info["pieces"], info["bounds"])
    c.check("a row crossing a piece boundary", edge is not None, edge)
    if not edge:
        return c.summary()
    y, z, x_out, x_in = edge

    # Ars' AOE footprint depends on where the caster stands, so learn it first: the same cast, with
    # TestBot in the same spot relative to the target, on plain stone far from any structure.
    grid = [(dx, dz) for dx in range(-2, 3) for dz in range(-2, 3)]

    def aoe_cast(tx, ty, tz):
        s.tp(tx - 3.5, ty + 1, tz + 0.5, -90, 0)
        time.sleep(1.5)
        for dx, dz in grid:
            s.c(f"setblock {tx + dx} {ty} {tz + dz} minecraft:stone")
            s.c(f"setblock {tx + dx} {ty + 1} {tz + dz} minecraft:air")
        result = cast(s, tx, ty, tz, BREAK_AOE)
        time.sleep(1)
        return result, {(dx, dz): block(s, tx + dx, ty, tz + dz) != "minecraft:stone" for dx, dz in grid}

    build_overworld(s)
    time.sleep(1)
    _, control = aoe_cast(X0 + 5, SURFACE_Y, Z0 + 5)
    footprint = [offset for offset, broke in control.items() if broke]
    c.check("control: Ars' AOE Break footprint learned on open ground", len(footprint) >= 4, footprint)

    # Aim so the footprint straddles the monument's edge, then cast there.
    target = None
    for tx in range(x_in - 2, x_in + 3):
        guard = {offset: protected(s, tx + offset[0], y, z + offset[1]) for offset in footprint}
        if any(guard.values()) and not all(guard.values()):
            target = tx
            break
    c.check("the footprint can straddle the boundary", target is not None, (x_in, footprint))
    if target is None:
        return c.summary()
    s.tp(mx + 0.5, 70, mz + 0.5)
    time.sleep(2)
    mark = chat.mark()
    result, broke = aoe_cast(target, y, z)
    kept = all(not broke[o] for o, g in guard.items() if g)
    cleared = all(broke[o] for o, g in guard.items() if not g)
    c.check("AOE Break at the edge: blocks inside the monument's pieces stay", kept, (result, guard, broke))
    c.check("AOE Break at the edge: blocks outside them break", cleared, (guard, broke))
    c.check("'The magic of this place resists your spell.'",
            chat.wait_for("The magic of this place resists your spell.", mark, 2), chat.since(mark)[-200:])
    s.tp(mx + 0.5, 70, mz + 0.5)

    # Outside any monument: Break works, and says nothing.
    ox = info["bounds"][0] - 6
    s.c(f"setblock {ox} {y} {z} minecraft:stone")
    c.check("a block outside the monument is unprotected", not protected(s, ox, y, z))
    mark = chat.mark()
    cast(s, ox, y, z, BREAK)
    time.sleep(1)
    c.check("Break outside: the block breaks", block(s, ox, y, z) != "minecraft:stone", block(s, ox, y, z))
    c.check("Break outside: no resist message", "resists your spell" not in chat.since(mark), chat.since(mark)[-200:])

    # Other spells still work inside: Light places its block against a protected one.
    s.c(f"setblock {x_in} {y} {z} minecraft:stone")
    s.c(f"setblock {x_in} {y + 1} {z} minecraft:air")
    cast(s, x_in, y, z, LIGHT)
    time.sleep(1)
    lit = block(s, x_in, y + 1, z)
    c.check("Light still works inside the monument", "light" in lit, lit)

    # Animate Block, Intangible and Pull, cast on blocks, can't move or remove the monument's blocks
    # either. Each is first cast on a plain block outside, to show it really would.
    config_text = (SERVER / "config" / "explorerstools-server.toml").read_text(encoding="utf-8")
    guarded_glyphs = ["glyph_break", "glyph_animate_block", "glyph_intangible", "glyph_pull", "glyph_explosion"]
    c.check("default protectedEffects: Break, Animate Block, Intangible, Pull, Explosion",
            all(f"ars_nouveau:{g}" in config_text for g in guarded_glyphs),
            [line for line in config_text.splitlines() if "protectedEffects" in line])
    c.check("protected structures come from the structure tag, not the config", "protectedStructures" not in config_text)
    # The monument sits in water on the seabed, where a pulled block has nowhere to go and a pulled
    # mob barely moves; so these run in a sealed glass box of air straddling the monument's edge.
    s.c(f"fill {ox - 2} {y} {z - 3} {x_in + 2} {y + 6} {z + 3} minecraft:glass hollow")
    s.tp(ox + 2.5, y + 1, z + 0.5)
    time.sleep(1.5)
    for glyph, name in (("glyph_intangible", "Intangible"), ("glyph_animate_block", "Animate Block"), ("glyph_pull", "Pull")):
        s.c(f"setblock {ox} {y} {z} minecraft:stone")
        s.c(f"setblock {ox} {y + 1} {z} minecraft:air")
        cast(s, ox, y, z, f"glyph_touch,{glyph}")
        # Read at once: the block leaves during the cast, but a pulled block can land back in place.
        outside = block(s, ox, y, z)
        c.check(f"{name} on a block outside the monument: the block moves or vanishes", outside != "minecraft:stone", outside)
        s.c(f"setblock {x_in} {y} {z} minecraft:stone")
        s.c(f"setblock {x_in} {y + 1} {z} minecraft:air")
        mark = chat.mark()
        cast(s, x_in, y, z, f"glyph_touch,{glyph}")
        time.sleep(0.5)
        inside = block(s, x_in, y, z)
        c.check(f"{name} on a block inside the monument: the block stays", inside == "minecraft:stone", inside)
        c.check(f"{name} inside: resist message", chat.wait_for("The magic of this place resists your spell.", mark, 2),
                chat.since(mark)[-160:])
        s.c(f"kill @e[type=!minecraft:player,x={ox - 3},y={y - 3},z={z - 4},dx={x_in - ox + 6},dy=10,dz=8]")
        s.c(f"setblock {ox} {y} {z} minecraft:glass")
        s.c(f"setblock {x_in} {y} {z} minecraft:glass")

    # Explosion: blocks inside the monument's pieces drop out of the blast; others go.
    s.c(f"setblock {x_in} {y} {z} minecraft:stone")
    s.c(f"setblock {x_in - 1} {y + 1} {z} minecraft:dirt")
    s.c(f"setblock {x_in + 1} {y + 1} {z} minecraft:dirt")
    mark = chat.mark()
    boom = cast(s, x_in, y, z, "glyph_touch,glyph_explosion,glyph_amplify")
    time.sleep(0.5)
    outside_dirt, inside_dirt = block(s, x_in - 1, y + 1, z), block(s, x_in + 1, y + 1, z)
    c.check("Explosion: the block outside the monument is blown away", outside_dirt != "minecraft:dirt"
            and not protected(s, x_in - 1, y + 1, z), (boom, outside_dirt))
    c.check("Explosion: the block inside the monument survives", inside_dirt == "minecraft:dirt"
            and protected(s, x_in + 1, y + 1, z), inside_dirt)
    c.check("Explosion inside: resist message", chat.wait_for("The magic of this place resists your spell.", mark, 2),
            chat.since(mark)[-160:])
    s.c(f"fill {ox - 2} {y} {z - 3} {x_in + 2} {y + 6} {z + 3} minecraft:glass hollow")
    s.tp(ox + 2.5, y + 1, z + 0.5)
    time.sleep(1)

    # Pull on a mob is not guarded, even inside the monument.
    s.c(f"summon minecraft:armor_stand {x_in + 0.5} {y + 1} {z + 0.5} {{Tags:[\"pullme\"]}}")
    stand = uuid_of(s, "pullme")
    before = [e for e in s.json(f"ettest entities {x_in} {y + 1} {z} 2") if e["type"] == "minecraft:armor_stand"]
    pulled = s.c(f"ettest castentity {BOT} {stand} glyph_touch,glyph_pull").strip()
    time.sleep(1.5)
    after = s.json(f"ettest entities {x_in} {y + 1} {z} 40")
    after = [e for e in (after if isinstance(after, list) else []) if e["uuid"] == stand]
    moved = before and after and (abs(after[0]["x"] - before[0]["x"]) + abs(after[0]["y"] - before[0]["y"])
                                  + abs(after[0]["z"] - before[0]["z"])) > 0.5
    c.check("Pull on a mob inside the monument still works", moved, (pulled, before, after))
    s.c("kill @e[tag=pullme]")
    s.tp(mx + 0.5, 70, mz + 0.5)

    # Mining Fatigue mode (opt-in): Break is refused anywhere while the caster has it.
    build_overworld(s)
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.c(f"setblock {X0 + 3} {SURFACE_Y} {Z0} minecraft:stone")
    s.c(f"effect give {BOT} minecraft:mining_fatigue 60 0 true")
    cast(s, X0 + 3, SURFACE_Y, Z0, BREAK)
    time.sleep(1)
    c.check("fatigue mode off (default): Break works under Mining Fatigue",
            block(s, X0 + 3, SURFACE_Y, Z0) != "minecraft:stone")
    s.c(f"setblock {X0 + 3} {SURFACE_Y} {Z0} minecraft:stone")
    s.c("ettest config structureSpellProtection.blockUnderMiningFatigue true")
    mark = chat.mark()
    cast(s, X0 + 3, SURFACE_Y, Z0, BREAK)
    time.sleep(1)
    c.check("fatigue mode on: Break refused under Mining Fatigue", block(s, X0 + 3, SURFACE_Y, Z0) == "minecraft:stone")
    c.check("fatigue mode on: the sapping-energy message",
            chat.wait_for("Something nearby is sapping your energy", mark, 2), chat.since(mark)[-200:])
    s.c(f"setblock {X0 + 3} {SURFACE_Y + 1} {Z0} minecraft:dirt")
    cast(s, X0 + 3, SURFACE_Y, Z0, "glyph_touch,glyph_explosion,glyph_amplify")
    time.sleep(0.5)
    c.check("fatigue mode on: an Explosion under Mining Fatigue leaves the blocks", block(s, X0 + 3, SURFACE_Y + 1, Z0) == "minecraft:dirt")
    s.c(f"effect clear {BOT}")
    cast(s, X0 + 3, SURFACE_Y, Z0, BREAK)
    time.sleep(1)
    c.check("fatigue mode on, no fatigue: Break works", block(s, X0 + 3, SURFACE_Y, Z0) != "minecraft:stone")
    s.c("ettest config structureSpellProtection.blockUnderMiningFatigue false")

    s.c(f"forceload remove {mx - 48} {mz - 48} {mx + 48} {mz + 48}")
    s.c(f"gamemode survival {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
