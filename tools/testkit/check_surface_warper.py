"""Phase 4: Mossy Amethyst infusion and the Surface Warper's hold-to-charge warp, through
TestBot's real key presses (the client must keep holding use, as a player would).

    python tools/testkit/check_surface_warper.py
"""
import time

from areas import CAVE_Y, NETHER, NX, NZ, SURFACE_Y, X0, Z0, build_nether, build_overworld
from harness import BOT, Chat, Checks, Session, client_report, ensure_client

MOSSY = "explorerstools:mossy_amethyst"
WARPER = "explorerstools:surface_warper"


def in_cave(s):
    s.tp(X0 + 0.5, CAVE_Y, Z0 + 0.5)
    s.c(f"ettest resetcd {BOT}")
    time.sleep(0.8)


def main(s=None):
    s = s or Session()
    c = Checks("4-surface-warper")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    build_overworld(s)
    time.sleep(2)  # let sky light settle over the rebuilt column

    # --- Infusion: hold use for 2 s, no crouch
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.hold(MOSSY, 2)
    s.c(f"experience set {BOT} 2 levels")
    mark = chat.mark()
    s.instruct("hold", "use 50")
    cooled = s.saw_cooldown(MOSSY)
    time.sleep(0.5)
    charging = s.state()["usingItem"]
    time.sleep(2.0)
    inv = s.inv()
    c.check("2 levels: refused at once with the level message, no charge",
            chat.wait_for("You need at least 3 levels of experience to infuse this.", mark, 2) and not charging,
            chat.since(mark)[-200:])
    c.check("2 levels: nothing consumed, cooldown set",
            inv["mainHand"]["count"] == 2 and cooled and s.state()["xpLevel"] == 2, (cooled, inv))

    s.c(f"ettest resetcd {BOT}")
    s.c(f"experience set {BOT} 5 levels")
    mark = chat.mark()
    s.instruct("hold", "use 15")
    time.sleep(0.5)
    started = s.state()["usingItem"] and client_report(s, f"infuse-{time.time()}").get("usingItem")
    time.sleep(1.5)
    inv = s.inv()
    c.check("holding use starts the infusion charge (server and client)", started)
    c.check("released after 0.75 s: 'Infusion aborted...', nothing spent",
            chat.wait_for("Infusion aborted...", mark, 2) and inv["mainHand"]["count"] == 2 and s.state()["xpLevel"] == 5,
            (chat.since(mark)[-120:], inv["mainHand"], s.state()["xpLevel"]))

    s.c(f"ettest resetcd {BOT}")
    s.instruct("hold", "use 50")
    time.sleep(1.2)
    mid = s.inv()["mainHand"]["count"]
    time.sleep(2.0)
    inv = s.inv()
    c.check("still a Mossy Amethyst halfway through the charge", mid == 2, mid)
    c.check("after 2 s, stack of 2: one becomes a warper in the inventory, 3 levels taken",
            inv["mainHand"]["id"] == MOSSY and inv["mainHand"]["count"] == 1 and any(x["id"] == WARPER for x in inv.get("slots", []))
            and s.state()["xpLevel"] == 2, inv)
    s.c(f"ettest resetcd {BOT}")
    s.c(f"experience set {BOT} 3 levels")
    s.instruct("hold", "use 50")
    time.sleep(3.2)
    inv = s.inv()
    c.check("single Mossy Amethyst is replaced in hand by a Surface Warper",
            inv["mainHand"]["id"] == WARPER and s.state()["xpLevel"] == 0, inv["mainHand"])

    # --- Refusals, reported at once (no wasted charge)
    s.c(f"clear {BOT}")
    s.hold(WARPER, 1)
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    mark = chat.mark()
    s.instruct("press", "use")
    cooled = s.saw_cooldown(WARPER)
    c.check("on the surface: daylight message, no charge",
            chat.wait_for("Traces of daylight still reach this place", mark, 2) and not s.state()["usingItem"],
            chat.since(mark)[-200:])
    c.check("refusal sets a short cooldown", cooled)

    s.c(f"fill {X0 - 3} 80 {Z0 - 3} {X0 + 3} 80 {Z0 + 3} minecraft:stone")
    time.sleep(1.5)
    s.c(f"ettest resetcd {BOT}")
    mark = chat.mark()
    s.instruct("press", "use")
    time.sleep(1.0)
    c.check("under a floating island: refused (sky light reaches sideways)",
            chat.wait_for("Traces of daylight still reach this place", mark, 2), chat.since(mark)[-200:])
    s.c(f"fill {X0 - 3} 80 {Z0 - 3} {X0 + 3} 80 {Z0 + 3} minecraft:air")

    # --- The warp itself
    in_cave(s)
    mark = chat.mark()
    s.instruct("hold", "use 70")
    time.sleep(1.5)
    charging = s.state()["usingItem"]
    client_charging = client_report(s, f"charge-{time.time()}").get("usingItem")
    c.check("holding use starts the charge (server and client)", charging and client_charging, (charging, client_charging))
    time.sleep(1.3)
    cooled = s.saw_cooldown(WARPER, timeout=2.5)
    time.sleep(0.5)
    st = s.state()
    inv = s.inv()
    c.check("after 3 s: warped to the surface directly above",
            abs(st["x"] - (X0 + 0.5)) < 0.01 and abs(st["y"] - SURFACE_Y) < 0.01 and abs(st["z"] - (Z0 + 0.5)) < 0.01,
            (st["x"], st["y"], st["z"]))
    c.check("one use spent", inv["mainHand"].get("damage") == 1, inv["mainHand"])
    c.check("warp sets a cooldown", cooled)
    c.check("no failure message", "Teleportation" not in chat.since(mark) and "Unable" not in chat.since(mark), chat.since(mark))

    # Released early.
    in_cave(s)
    mark = chat.mark()
    s.instruct("hold", "use 20")
    time.sleep(2.5)
    st = s.state()
    c.check("released after 1 s: 'Teleportation aborted...'", chat.wait_for("Teleportation aborted...", mark, 2),
            chat.since(mark)[-200:])
    c.check("released: no warp, no use spent", abs(st["y"] - CAVE_Y) < 0.01 and s.inv()["mainHand"].get("damage") == 1,
            (st["y"], s.inv()["mainHand"]))

    # Damage mid-charge.
    in_cave(s)
    mark = chat.mark()
    s.instruct("hold", "use 70")
    time.sleep(1.2)
    s.c(f"damage {BOT} 1 minecraft:generic")
    s.instruct("release", "use")
    time.sleep(3.0)
    st = s.state()
    c.check("damage mid-charge: 'Teleportation interrupted...'", chat.wait_for("Teleportation interrupted...", mark, 2),
            chat.since(mark)[-200:])
    c.check("damage mid-charge: no warp, no use spent", abs(st["y"] - CAVE_Y) < 0.01 and s.inv()["mainHand"].get("damage") == 1,
            (st["y"], s.inv()["mainHand"]))

    # The surface is sealed off during the charge: re-checked at the end, fails cleanly.
    in_cave(s)
    mark = chat.mark()
    s.instruct("hold", "use 70")
    time.sleep(1.0)
    s.c(f"fill {X0 - 2} {SURFACE_Y} {Z0 - 2} {X0 + 2} 319 {Z0 + 2} minecraft:stone")
    time.sleep(3.5)
    st = s.state()
    c.check("surface sealed during the charge: 'No valid surface' at the end",
            chat.wait_for("No valid surface found above you.", mark, 2), chat.since(mark)[-200:])
    c.check("surface sealed: no warp, no use spent", abs(st["y"] - CAVE_Y) < 0.01 and s.inv()["mainHand"].get("damage") == 1,
            (st["y"], s.inv()["mainHand"]))
    s.c(f"fill {X0 - 2} {SURFACE_Y} {Z0 - 2} {X0 + 2} 319 {Z0 + 2} minecraft:air")

    # A lava pool in the own column: the ring finds the nearest safe column instead.
    s.c(f"fill {X0} {SURFACE_Y - 2} {Z0} {X0} {SURFACE_Y - 1} {Z0} minecraft:lava")
    time.sleep(1.5)
    in_cave(s)
    s.instruct("hold", "use 70")
    time.sleep(4.5)
    st = s.state()
    offset = abs(st["x"] - (X0 + 0.5)) + abs(st["z"] - (Z0 + 0.5))
    c.check("lava above: lands one column over, on the surface", abs(offset - 1) < 0.01 and abs(st["y"] - SURFACE_Y) < 0.01,
            (st["x"], st["y"], st["z"]))
    s.c(f"fill {X0} {SURFACE_Y - 2} {Z0} {X0} {SURFACE_Y - 1} {Z0} minecraft:stone")

    # The last use breaks it.
    s.c(f"item replace entity {BOT} weapon.mainhand with {WARPER}[minecraft:damage=2]")
    in_cave(s)
    s.instruct("hold", "use 70")
    time.sleep(4.5)
    st = s.state()
    c.check("third use: warps and the warper breaks",
            abs(st["y"] - SURFACE_Y) < 0.01 and s.inv()["mainHand"]["id"] == "minecraft:air", s.inv()["mainHand"])

    # Anywhere but the overworld.
    build_nether(s)
    s.tp(NX + 12.5, 70, NZ - 3.5, dim=NETHER)
    time.sleep(2.5)
    s.hold(WARPER, 1)
    s.c(f"ettest resetcd {BOT}")
    mark = chat.mark()
    s.instruct("press", "use")
    time.sleep(1.0)
    c.check("in the Nether: 'does not seem to work here'",
            chat.wait_for("The magic imbued in this item does not seem to work here...", mark, 2), chat.since(mark)[-200:])
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
