"""Feature toggles: switched off in the server's COMMON config, a feature's items leave the
creative tab and JEI, its recipes and drops disappear, its items refuse to work, and /afk isn't
registered. Only the server's file changes: the client's still says "on", so the client
following the server proves the toggles are synced. Restarts the server and the client twice.

    python tools/testkit/check_toggles.py
"""
import re
import time

from areas import CAVE_Y, SURFACE_Y, X0, Z0, build_overworld
from check_campfire_respawn import CAMPFIRE, is_marker, place, respawn, set_marker, use_fire
from check_glider import fly, wear
from check_horse_chest import full_donkey_case
from check_items import ITEMS, RECIPES
from harness import BOT, CLIENT, SERVER, Chat, Checks, Session, client_reports, ensure_client, quit_client, \
    restart_server

OFF = ["surfaceWarper", "compassAttunement", "witherSkullFragment", "afk", "horseDeathChest", "campfireRespawn", "voidRescue", "returnAltar", "cairns",
       "glider", "picketLine"]
CONFIGS = [SERVER / "config" / "explorerstools-common.toml"]
CLIENT_CONFIG = CLIENT / "config" / "explorerstools-common.toml"


def set_features(enabled):
    for path in CONFIGS:
        text = path.read_text(encoding="utf-8")
        for feature in OFF:
            text = re.sub(rf"(\[{feature}\][^\[]*?enabled\s*=\s*)(true|false)", rf"\g<1>{str(enabled).lower()}", text, flags=re.S)
        path.write_text(text, encoding="utf-8")


def restart_all():
    s = Session()
    quit_client(s)
    restart_server()
    s = Session()
    ensure_client(s)
    return s


def main():
    s = Session()
    c = Checks("toggles")
    ensure_client(s)
    for path in CONFIGS:
        c.check(f"common config exists: {path.parent.parent.name}", path.exists(), path)

    set_features(False)
    s = restart_all()
    client_text = CLIENT_CONFIG.read_text(encoding="utf-8") if CLIENT_CONFIG.exists() else ""
    c.check("the client's own config still has every feature on", "enabled = false" not in client_text)
    chat = Chat()
    s.reset_bot()

    before = len(client_reports("tab"))
    s.instruct("tab")
    s.wait(lambda: len(client_reports("tab")) > before, timeout=5)
    tab = client_reports("tab")[-1]["items"]
    c.check("disabled: Surface Warper, Mossy Amethyst, Fortress Finder and the fragment leave the creative tab",
            tab == ["explorerstools:portal_rod", "explorerstools:crying_portal_rod"], tab)
    before = len(client_reports("jei"))
    s.instruct("jei", "dump")
    s.wait(lambda: len(client_reports("jei")) > before, timeout=5)
    jei = client_reports("jei")[-1].get("recipes", {}) if len(client_reports("jei")) > before else {}
    c.check("disabled: no Infusion page in JEI (the client follows the server)", jei.get("infusion") == 0, jei)
    recipes = s.json("ettest recipes").get("explorerstools", [])
    c.check("disabled: their recipes are gone, the others remain",
            sorted(recipes) == ["explorerstools:portal_rod", "explorerstools:portal_rod_unbind"],
            recipes)
    loot = s.json("ettest loot minecraft:entities/wither_skeleton 500 3")
    c.check("disabled: wither skeletons drop no fragments", "explorerstools:wither_skull_fragment" not in loot.get("totals", {}),
            loot.get("totals"))

    tips = CLIENT / "test-tooltips.txt"
    tips.unlink(missing_ok=True)
    s.instruct("tooltip", "minecraft:dragon_breath")
    s.wait(tips.exists, timeout=5)
    time.sleep(0.5)
    text = tips.read_text(encoding="utf-8") if tips.exists() else ""
    c.check("disabled: dragon's breath says nothing about compasses", "Dragon's Breath" in text and "compass" not in text
            and "Consumed" not in text, text)

    build_overworld(s)
    s.tp(X0 + 0.5, CAVE_Y, Z0 + 0.5)
    s.hold("explorerstools:surface_warper", 1)
    mark = chat.mark()
    s.instruct("hold", "use 70")
    time.sleep(4.5)
    st = s.state()
    c.check("disabled: the Surface Warper says 'This item is disabled.' and does nothing",
            chat.wait_for("This item is disabled.", mark, 2) and abs(st["y"] - CAVE_Y) < 0.01, (chat.since(mark)[-200:], st["y"]))
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)
    s.hold("explorerstools:mossy_amethyst", 1)
    s.c(f"experience set {BOT} 5 levels")
    mark = chat.mark()
    s.instruct("hold", "sneak 20")
    time.sleep(0.3)
    s.instruct("press", "use")
    time.sleep(1.5)
    c.check("disabled: Mossy Amethyst infusion refuses",
            chat.wait_for("This item is disabled.", mark, 2) and s.inv()["mainHand"]["id"] == "explorerstools:mossy_amethyst",
            s.inv()["mainHand"])
    mark = chat.mark()
    s.instruct("cmd", "afk")
    time.sleep(4)
    c.check("disabled: /afk isn't registered", not s.state()["afk"] and "Unknown" in chat.since(mark), chat.since(mark)[-200:])
    full_donkey_case(s, c, (X0 + 6, SURFACE_Y, Z0 + 6), "disabled: donkey with full saddlebag", expect_chest=False)
    s.c(f"clear {BOT}")
    place(s, CAMPFIRE)
    set_marker(s)
    use_fire(s, CAMPFIRE)
    c.check("disabled: a lit campfire leaves the spawn point alone", is_marker(respawn(s)), respawn(s))
    out = s.c(f"advancement grant {BOT} only explorerstools:campfire_respawn")
    c.check("disabled: the campfire advancement isn't loaded", "granted" not in out.lower(), out)

    wear(s)
    c.check("disabled: a glider doesn't open", not fly(s, 12))
    s.reset_bot()

    s.tp(X0 + 0.5, -80, Z0 + 0.5)
    time.sleep(1)
    st = s.state()
    c.check("disabled: nobody is rescued from below the world", st["y"] < -80, st["y"])
    s.reset_bot()
    s.tp(X0 + 0.5, SURFACE_Y, Z0 + 0.5)

    set_features(True)
    s = restart_all()
    before = len(client_reports("tab"))
    s.instruct("tab")
    s.wait(lambda: len(client_reports("tab")) > before, timeout=5)
    c.check("re-enabled: every item back in the tab", client_reports("tab")[-1]["items"] == ITEMS)
    c.check("re-enabled: every recipe back", sorted(s.json("ettest recipes").get("explorerstools", [])) == sorted(RECIPES))
    return c.summary()


if __name__ == "__main__":
    main()
