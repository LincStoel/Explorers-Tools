"""Phase 3: Portal Rod binding and the Crying Portal Rod warp, through TestBot's real clicks.

    python tools/testkit/check_portal_rods.py
"""
import time

from areas import NETHER, NX, NZ, PORTAL_BOTTOM_Y, PORTAL_X, PORTAL_Z, X0, Z0, SURFACE_Y, build_nether, \
    build_overworld, build_portal, break_portal, portal_block
from harness import BOT, CLIENT, Chat, Checks, Session, client_report, ensure_client

ROD = "explorerstools:portal_rod"
CRYING = "explorerstools:crying_portal_rod"
TOOLTIPS = CLIENT / "test-tooltips.txt"


def face_portal(s, top=True):
    """Stand on the nether floor in front of the portal, looking at its top (or bottom) block."""
    y = PORTAL_BOTTOM_Y + (2 if top else 0)
    s.look(PORTAL_X + 0.5, 70, PORTAL_Z - 2.5, PORTAL_X + 0.5, y + 0.5, PORTAL_Z + 0.5, dim=NETHER, settle=1.5)
    hit = client_report(s, f"aim-{top}-{time.time()}").get("hit", "")
    return hit.startswith(f"{PORTAL_X}, {y}, {PORTAL_Z}")


def far_spot(s):
    s.c(f"execute in {NETHER} run tp {BOT} {NX + 12.5} 70 {NZ - 3.5} 90 0")
    time.sleep(1.0)


def sneak_use(s):
    s.instruct("hold", "sneak 30")
    time.sleep(0.4)
    s.instruct("press", "use")
    time.sleep(1.5)


def main(s=None):
    s = s or Session()
    c = Checks("3-portal-rods")
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()
    build_nether(s)

    # Bind from a stack of 16, clicking the TOP portal block: one rod converts, bound to the BOTTOM block.
    c.check("TestBot aims at the top portal block", face_portal(s, top=True))
    s.hold(ROD, 16)
    s.instruct("press", "use")
    time.sleep(1.5)
    inv = s.inv()
    bound = [slot for slot in inv.get("slots", []) if slot["id"] == CRYING]
    c.check("16 rods: one converts, 15 stay in hand",
            inv["mainHand"]["id"] == ROD and inv["mainHand"]["count"] == 15 and len(bound) == 1, inv)
    target = bound[0].get("boundPortal", {}) if bound else {}
    c.check("bound to the bottom portal block, in the Nether",
            target == {"dimension": NETHER, "x": PORTAL_X, "y": PORTAL_BOTTOM_Y, "z": PORTAL_Z}, target)

    # A single rod is replaced in the hand.
    s.c(f"clear {BOT}")
    s.hold(ROD, 1)
    c.check("TestBot aims at the bottom portal block", face_portal(s, top=False))
    s.instruct("press", "use")
    time.sleep(1.5)
    hand = s.inv()["mainHand"]
    c.check("single rod is replaced in hand by a bound Crying Portal Rod",
            hand["id"] == CRYING and hand.get("boundPortal", {}).get("y") == PORTAL_BOTTOM_Y, hand)

    if TOOLTIPS.exists():
        TOOLTIPS.unlink()
    s.instruct("tooltip", "hand")
    time.sleep(1.5)
    tips = TOOLTIPS.read_text(encoding="utf-8") if TOOLTIPS.exists() else ""
    c.check("tooltip shows the bound position",
            f"Bound to portal at {PORTAL_X}, {PORTAL_BOTTOM_Y}, {PORTAL_Z}" in tips, tips[:300])

    # Plain use (no crouch) does nothing.
    far_spot(s)
    s.instruct("press", "use")
    time.sleep(1.0)
    st = s.state()
    c.check("uncrouched use does not warp", abs(st["x"] - (NX + 12.5)) < 0.1, (st["x"], st["y"], st["z"]))

    # Crouch-use: into the portal's centre, rod consumed; the portal then carries the bot home.
    mark = chat.mark()
    sneak_use(s)
    st = s.state()
    c.check("warps to the portal block's centre",
            abs(st["x"] - (PORTAL_X + 0.5)) < 0.01 and abs(st["y"] - PORTAL_BOTTOM_Y) < 0.01
            and abs(st["z"] - (PORTAL_Z + 0.5)) < 0.01, (st["x"], st["y"], st["z"]))
    c.check("'Teleporting!' on the action bar", chat.wait_for("[overlay] Teleporting!", mark, 2), chat.since(mark)[-200:])
    c.check("rod consumed", s.inv()["mainHand"]["id"] == "minecraft:air", s.inv()["mainHand"])
    home = s.wait(lambda: s.state().get("dimension") == "minecraft:overworld", timeout=12)
    c.check("the portal then carries the bot to the overworld", home, s.state().get("dimension"))

    # Back to the Nether for the failure paths.
    build_nether(s)
    far_spot(s)

    # An unbound Crying Portal Rod (as from the creative tab) reverts to a plain rod.
    s.hold(CRYING, 1)
    mark = chat.mark()
    sneak_use(s)
    c.check("unbound rod: 'disconnected' message", chat.wait_for("disconnected from its portal", mark, 2), chat.since(mark)[-200:])
    c.check("unbound rod turns back into a Portal Rod", s.inv()["mainHand"]["id"] == ROD, s.inv()["mainHand"])

    # Bind, break the portal, then use: nothing to return to.
    s.c(f"clear {BOT}")
    s.hold(ROD, 1)
    face_portal(s)
    s.instruct("press", "use")
    time.sleep(1.5)
    break_portal(s)
    c.check("portal broken", portal_block(s) != "minecraft:nether_portal", portal_block(s))
    far_spot(s)
    mark = chat.mark()
    sneak_use(s)
    st = s.state()
    c.check("portal gone: 'gone' message", chat.wait_for("bound to is gone", mark, 2), chat.since(mark)[-200:])
    c.check("portal gone: no teleport", abs(st["x"] - (NX + 12.5)) < 0.1, (st["x"], st["y"], st["z"]))
    c.check("portal gone: rod turns back into a Portal Rod", s.inv()["mainHand"]["id"] == ROD, s.inv()["mainHand"])
    build_portal(s)

    # Overworld: neither binding nor warping works.
    build_overworld(s)
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.c(f"item replace entity {BOT} weapon.mainhand with {CRYING}[explorerstools:bound_portal="
        f"{{dimension:\"{NETHER}\",pos:[I;{PORTAL_X},{PORTAL_BOTTOM_Y},{PORTAL_Z}]}}]")
    c.check("bound rod given (component syntax)", s.inv()["mainHand"].get("boundPortal", {}).get("x") == PORTAL_X,
            s.inv()["mainHand"])
    mark = chat.mark()
    sneak_use(s)
    st = s.state()
    c.check("overworld warp refused: 'You cannot use that here...'",
            chat.wait_for("You cannot use that here...", mark, 2), chat.since(mark)[-200:])
    c.check("overworld warp refused: rod kept", s.inv()["mainHand"]["id"] == CRYING and st["dimension"] == "minecraft:overworld",
            s.inv()["mainHand"])

    # Binding in the overworld: an overworld portal refuses.
    ox, oz = X0 + 5, Z0 + 5
    s.c(f"fill {ox - 1} {SURFACE_Y} {oz} {ox + 2} {SURFACE_Y + 4} {oz} minecraft:obsidian")
    s.c(f"fill {ox} {SURFACE_Y + 1} {oz} {ox + 1} {SURFACE_Y + 3} {oz} minecraft:nether_portal[axis=x]")
    s.look(ox + 0.5, SURFACE_Y, oz - 2.5, ox + 0.5, SURFACE_Y + 1.5, oz + 0.5)
    s.hold(ROD, 1)
    mark = chat.mark()
    s.instruct("press", "use")
    time.sleep(1.5)
    c.check("overworld bind refused", chat.wait_for("You cannot use that here...", mark, 2)
            and s.inv()["mainHand"]["id"] == ROD, s.inv()["mainHand"])
    s.c(f"fill {ox - 1} {SURFACE_Y} {oz} {ox + 2} {SURFACE_Y + 4} {oz} minecraft:air")
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
