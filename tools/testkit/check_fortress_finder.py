"""Phase 5: the Fortress Finder attunes exactly one compass to the nearest fortress.

    python tools/testkit/check_fortress_finder.py

The "no fortress in reach" case uses a tiny world datapack that empties the
explorerstools:fortress_finder_targets tag, enabled only for that check.

With YUNG's Better Nether Fortresses installed (setup.py --yung) it runs as its own phase:
the finder must point at a YUNG's fortress that really generated, never at one of the
vanilla fortresses YUNG's suppresses (their placement still "predicts" them).
"""
import json
import re
import time

from areas import NETHER, NX, NZ, SURFACE_Y, X0, Z0, build_nether, build_overworld
from harness import BOT, CLIENT, SERVER, Chat, Checks, Session, ensure_client

TOOLTIPS = CLIENT / "test-tooltips.txt"

YUNG_CONFIG = SERVER / "config" / "betterfortresses-neoforge-1_21.toml"

FINDER = "explorerstools:fortress_finder"
COMPASS = "minecraft:compass"
PACK = "file/et_empty_fortress"


def world_dir():
    for line in (SERVER / "server.properties").read_text(encoding="utf-8").splitlines():
        if line.startswith("level-name="):
            return SERVER / line.split("=", 1)[1].strip()
    return SERVER / "world"


def write_empty_tag_pack():
    root = world_dir() / "datapacks" / "et_empty_fortress"
    tag = root / "data" / "explorerstools" / "tags" / "worldgen" / "structure" / "fortress_finder_targets.json"
    tag.parent.mkdir(parents=True, exist_ok=True)
    (root / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 48, "description": "test: no fortress targets"}}),
                                      encoding="utf-8")
    tag.write_text(json.dumps({"replace": True, "values": []}), encoding="utf-8")


def spot(s):
    s.tp(NX + 3.5, 70, NZ + 2.5, dim=NETHER)


def use(s):
    s.instruct("press", "use")
    time.sleep(1.5)


def yung_installed(s):
    return "error" not in s.c(f"execute in {NETHER} run ettest nearest betterfortresses:fortress {NX} 70 {NZ} 0")


def targets(s):
    return sorted(json.loads(s.c(f"execute in {NETHER} run ettest targets explorerstools:fortress_finder").strip() or "[]"))


def set_yung_disable_vanilla(value):
    text = YUNG_CONFIG.read_text(encoding="utf-8")
    text = re.sub(r'("Disable Vanilla Nether Fortresses"\s*=\s*)(true|false)', rf"\g<1>{str(value).lower()}", text)
    YUNG_CONFIG.write_text(text, encoding="utf-8")


def attuned(inv):
    return [stack for stack in [inv["offHand"]] + inv.get("slots", []) if stack["id"] == COMPASS and "lodestone" in stack]


def main(s=None):
    s = s or Session()
    yung = yung_installed(s)
    c = Checks("5-attunement-yung" if yung else "5-attunement")
    expected_structure = "betterfortresses:fortress" if yung else "minecraft:fortress"
    chat = Chat()
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    write_empty_tag_pack()
    s.c("reload")
    time.sleep(3)
    s.c(f'datapack disable "{PACK}"')
    time.sleep(3)
    s.reset_bot()

    # Overworld: refused, nothing consumed.
    build_overworld(s)
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.hold(COMPASS, 1, hand="off")
    s.hold(FINDER, 1)
    mark = chat.mark()
    use(s)
    c.check("overworld: 'You cannot use that here...'", chat.wait_for("You cannot use that here...", mark, 2), chat.since(mark)[-200:])
    c.check("overworld: finder kept", s.inv()["mainHand"]["id"] == FINDER, s.inv()["mainHand"])

    # Nether without a compass.
    build_nether(s)
    spot(s)
    time.sleep(2.5)
    s.c(f"clear {BOT}")
    s.hold(FINDER, 1)
    mark = chat.mark()
    use(s)
    c.check("no compass: 'Try holding a compass in your off hand...'",
            chat.wait_for("Try holding a compass in your off hand...", mark, 2), chat.since(mark)[-200:])
    c.check("no compass: finder kept", s.inv()["mainHand"]["id"] == FINDER, s.inv()["mainHand"])

    # What the finder searches: vanilla fortresses, or only YUNG's when YUNG's has vanilla ones off.
    c.check(f"finder targets: {expected_structure} only", targets(s) == [expected_structure], targets(s))
    # The nearest fortress of that kind, as /locate predicts it from the same block.
    located = s.c(f"execute in {NETHER} positioned {NX + 3} 70 {NZ + 2} run locate structure {expected_structure}")
    match = re.search(r"\[(-?\d+), ~, (-?\d+)\]", located)
    fx, fz = (int(match.group(1)), int(match.group(2))) if match else (None, None)
    c.check(f"/locate finds a {expected_structure}", match is not None, located.strip())

    # A stack of 16 compasses: exactly one is attuned.
    s.hold(COMPASS, 16, hand="off")
    mark = chat.mark()
    started = time.time()
    s.instruct("press", "use")
    answered = chat.wait_for("Your compass hums", mark, 30)
    took = time.time() - started
    time.sleep(0.5)
    c.check("the search answers within 5 s (no server stall)", answered and took < 5, f"{took:.1f} s")
    inv = s.inv()
    compasses = attuned(inv)
    c.check("16 compasses: 15 left in the off hand, one attuned elsewhere",
            inv["offHand"]["id"] == COMPASS and inv["offHand"]["count"] == 15 and "lodestone" not in inv["offHand"]
            and len(compasses) == 1 and compasses[0]["count"] == 1, inv)
    target = compasses[0]["lodestone"] if compasses else {}
    c.check("attuned compass points at the /locate result, in the Nether, untracked",
            target.get("x") == fx and target.get("z") == fz and target.get("dimension") == NETHER and target.get("tracked") is False,
            (target, fx, fz))
    if target:
        built = s.c(f"execute in {NETHER} run ettest startat {expected_structure} {target.get('x')} {target.get('z')}").strip()
        c.check(f"a {expected_structure} really generated where the compass points", built == "true", built)
    if yung:
        # Why vanilla fortresses must be left out: YUNG's stops them generating, so a search that
        # includes them generates chunk after chunk and never finds one. A small radius shows it
        # (the finder's full radius of 100 took minutes).
        started = time.time()
        vanilla = s.json(f"execute in {NETHER} run ettest nearest minecraft:fortress {NX + 3} 70 {NZ + 2} 8")
        c.check("a vanilla-fortress search under YUNG's finds nothing", vanilla.get("found") is False,
                f"{vanilla} in {time.time() - started:.1f} s")
    c.check("attuned compass name: gold, not italic",
            compasses and compasses[0].get("nameColor") == "gold" and compasses[0].get("nameItalic") is False, compasses)
    c.check("attuned compass remembers its attunement", compasses and compasses[0].get("attuned") == "explorerstools:fortress_finder",
            compasses)
    c.check("attuned compass is named 'Nether Fortress Compass'",
            compasses and compasses[0].get("name") == "Nether Fortress Compass", compasses)
    c.check("finder consumed", inv["mainHand"]["id"] == "minecraft:air", inv["mainHand"])
    c.check("'Your compass hums...' message",
            chat.wait_for("Your compass hums and turns toward the nearest fortress...", mark, 2), chat.since(mark)[-200:])

    # A single named compass is attuned in place and keeps its name.
    s.c(f"clear {BOT}")
    s.c(f"item replace entity {BOT} weapon.offhand with {COMPASS}[custom_name='\"Bob\"']")
    s.hold(FINDER, 1)
    use(s)
    off = s.inv()["offHand"]
    c.check("single named compass: attuned in the off hand, name kept",
            off["id"] == COMPASS and "lodestone" in off and off.get("name") == "Bob", off)

    # Creative: the finder isn't consumed.
    s.c(f"gamemode creative {BOT}")
    s.hold(COMPASS, 1, hand="off")
    s.hold(FINDER, 1)
    use(s)
    inv = s.inv()
    c.check("creative: compass attuned, finder kept",
            "lodestone" in inv["offHand"] and inv["mainHand"]["id"] == FINDER, inv)
    s.c(f"gamemode survival {BOT}")

    # The distance tooltip on the attuned compass (held in the main hand for the capture).
    s.c(f"clear {BOT}")
    s.hold(COMPASS, 1, hand="off")
    s.hold(FINDER, 1)
    use(s)
    s.c(f"item replace entity {BOT} weapon.mainhand from entity {BOT} weapon.offhand")
    s.c(f"item replace entity {BOT} weapon.offhand with minecraft:air")
    time.sleep(0.5)
    if TOOLTIPS.exists():
        TOOLTIPS.unlink()
    s.instruct("tooltip", "hand")
    time.sleep(1.5)
    tips = TOOLTIPS.read_text(encoding="utf-8") if TOOLTIPS.exists() else ""
    st = s.state()
    expected = round(((fx + 0.5 - st["x"]) ** 2 + (fz + 0.5 - st["z"]) ** 2) ** 0.5 / 10) * 10 if match else None
    shown = re.search(r"About (\d+) blocks away", tips)
    c.check("attuned compass tooltip: about how far its target is",
            shown is not None and abs(int(shown.group(1)) - expected) <= 10, (shown.group(0) if shown else tips[:200], expected))

    # Datapack attunements (tools/testkit/setup.py installs them): an ender eye that finds bastions,
    # Nether only, not consumed, cyan name; and a stick that finds villages anywhere.
    s.c(f"clear {BOT}")
    s.hold(COMPASS, 1, hand="off")
    s.hold("minecraft:ender_eye", 1)
    mark = chat.mark()
    use(s)
    inv = s.inv()
    bastion = s.json(f"execute in {NETHER} run ettest nearest minecraft:bastion_remnant {NX + 3} 70 {NZ + 2} 100")
    off = inv["offHand"]
    c.check("datapack attunement: ender eye points a compass at the nearest bastion",
            off.get("lodestone", {}).get("x") == bastion.get("x") and off.get("lodestone", {}).get("z") == bastion.get("z"), (off, bastion))
    c.check("datapack attunement: name and colour from the file", off.get("name") == "Bastion Compass" and off.get("nameColor") == "#55FFFF",
            off)
    c.check("datapack attunement: consume false keeps the ender eye, and it isn't thrown",
            inv["mainHand"]["id"] == "minecraft:ender_eye"
            and "passed" not in s.c(f"execute in {NETHER} if entity @e[type=minecraft:eye_of_ender]").lower(), inv["mainHand"])
    c.check("datapack attunement: default found message", chat.wait_for("Your compass hums and turns toward its target...", mark, 2),
            chat.since(mark)[-160:])
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    time.sleep(2.5)
    s.hold(COMPASS, 1, hand="off")
    s.hold("minecraft:ender_eye", 1)
    mark = chat.mark()
    use(s)
    c.check("dimension whitelist: the ender eye does nothing in the overworld (no throw either)",
            chat.wait_for("You cannot use that here...", mark, 2)
            and "passed" not in s.c("execute if entity @e[type=minecraft:eye_of_ender]").lower()
            and "lodestone" not in s.inv()["offHand"], chat.since(mark)[-160:])
    s.hold("minecraft:stick", 2)
    use(s)
    inv = s.inv()
    c.check("empty dimension whitelist: the stick works in the overworld, finds a village, is consumed",
            "lodestone" in inv["offHand"] and inv["offHand"].get("name") == "Village Compass" and inv["mainHand"]["count"] == 1
            and inv["offHand"].get("nameColor") == "none", inv)
    spot(s)
    time.sleep(2.5)

    # No fortress in reach (the target tag emptied by the test datapack): nothing consumed.
    s.c(f'datapack enable "{PACK}"')
    time.sleep(4)
    s.hold(COMPASS, 1, hand="off")
    s.hold(FINDER, 1)
    mark = chat.mark()
    use(s)
    inv = s.inv()
    c.check("no fortress: the finder's own 'no fortress' message",
            chat.wait_for("You sense no fortress within reach...", mark, 3), chat.since(mark)[-200:])
    c.check("no fortress: finder and compass untouched",
            inv["mainHand"]["id"] == FINDER and "lodestone" not in inv["offHand"], inv)
    s.c(f'datapack disable "{PACK}"')
    time.sleep(3)

    if yung:
        # YUNG's own switch, read live: with vanilla fortresses left on, both kinds are real targets.
        set_yung_disable_vanilla(False)
        both = s.wait(lambda: targets(s) == sorted(["betterfortresses:fortress", "minecraft:fortress"]), timeout=15, interval=1)
        c.check("YUNG's 'Disable Vanilla Nether Fortresses' = false: vanilla fortresses are targets again", both, targets(s))
        set_yung_disable_vanilla(True)
        back = s.wait(lambda: targets(s) == ["betterfortresses:fortress"], timeout=15, interval=1)
        c.check("... and = true: YUNG's fortresses only", back, targets(s))
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
