"""Phase 2: the Wither Skull Fragment drop, through the real wither skeleton loot table.

    python tools/testkit/check_loot.py

Server only. Expected: one fragment in about 50% of player kills, 60% with Looting I, 80% with
Looting III, always exactly one, none without a player kill, and the skeleton's own drops untouched.
"""
from harness import Checks, Session

FRAGMENT = "explorerstools:wither_skull_fragment"
ROLLS = 4000
TOLERANCE = 0.03  # about 4 standard deviations at 4000 rolls


def rate(s, looting):
    result = s.json(f"ettest loot minecraft:entities/wither_skeleton {ROLLS} {looting}")
    with_fragment = result.get("rollsWith", {}).get(FRAGMENT, 0)
    total = result.get("totals", {}).get(FRAGMENT, 0)
    return with_fragment / ROLLS, total, with_fragment, result


def main(s=None):
    s = s or Session()
    c = Checks("2-loot")
    for looting, expected in ((0, 0.5), (1, 0.6), (3, 0.8)):
        observed, total, with_fragment, result = rate(s, looting)
        c.check(f"Looting {looting}: fragment in ~{expected:.0%} of kills", abs(observed - expected) <= TOLERANCE,
                f"{observed:.3f} ({with_fragment}/{ROLLS})")
        c.check(f"Looting {looting}: exactly one fragment per drop", total == with_fragment, f"{total} items in {with_fragment} rolls")
        if looting == 0:
            vanilla = result.get("totals", {})
            c.check("wither skeleton's own drops still roll (coal, bones)",
                    vanilla.get("minecraft:bone", 0) > 0 and vanilla.get("minecraft:coal", 0) > 0, vanilla)
    # Only a player's kill drops a fragment, like the vanilla skull: an unattended farm gets none.
    farm = s.json(f"ettest loot minecraft:entities/wither_skeleton {ROLLS} 0 nokiller")
    c.check("no player kill (a mob farm): no fragments", FRAGMENT not in farm.get("totals", {}), farm.get("totals"))
    c.check("no player kill: the skeleton's own drops still roll", farm.get("totals", {}).get("minecraft:bone", 0) > 0,
            farm.get("totals"))
    return c.summary()


if __name__ == "__main__":
    main()
