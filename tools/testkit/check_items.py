"""Phase 1: the six items, the creative tab (what JEI indexes), recipes, lang and textures.

    python tools/testkit/check_items.py

Needs the test server; launches TestBot if it isn't online.
"""
import time

from harness import BOT, CLIENT, Checks, Session, client_reports, ensure_client, log

ITEMS = ["explorerstools:mossy_amethyst", "explorerstools:surface_warper", "explorerstools:portal_rod",
         "explorerstools:crying_portal_rod", "explorerstools:fortress_finder", "explorerstools:wither_skull_fragment",
         "explorerstools:return_altar", "explorerstools:small_stone", "explorerstools:glider",
         "explorerstools:picket_pin", "explorerstools:picket_line"]
RECIPES = ["explorerstools:mossy_amethyst", "explorerstools:fortress_finder", "explorerstools:portal_rod",
           "explorerstools:portal_rod_unbind", "explorerstools:wither_skeleton_skull", "explorerstools:return_altar",
           "explorerstools:small_stone", "explorerstools:glider", "explorerstools:glider_banner",
           "explorerstools:picket_pin", "explorerstools:picket_line"]
TOOLTIPS = CLIENT / "test-tooltips.txt"

# (item, plain-mode fragments, shift-mode fragments)
EXPECTED_TIPS = [
    ("explorerstools:mossy_amethyst", ["Mossy Amethyst", "Hold right click to imbue 3 levels of experience into this item."],
     ["Hold right click to imbue 3 levels of experience into this item."]),
    ("explorerstools:surface_warper", ["Surface Warper", "Hold right click deep underground", "Hold Shift for crafting info."],
     ["To craft, hold right click with a mossy amethyst in your main hand to imbue it with 3 levels of experience."]),
    ("explorerstools:portal_rod", ["Portal Rod", "Portal rods can be connected to a nether portal", "Hold Shift for crafting info."],
     ["Right click a nether portal with this item in your main hand to connect this rod to that portal"]),
    ("explorerstools:crying_portal_rod", ["Crying Portal Rod", "Shift + Right click while holding this item"],
     ["Right click a nether portal with a portal rod in your main hand to craft this item"]),
    ("explorerstools:fortress_finder", ["Fortress Finder",
                                        "Use in the Nether while holding a compass in your off hand to point it toward the nearest fortress.",
                                        "Consumed on use."], []),
    ("explorerstools:wither_skull_fragment", ["Wither Skull Fragment"], []),
    ("explorerstools:return_altar", ["Return Altar"], []),
    ("explorerstools:small_stone", ["Small Stone", "Cobblestone"], []),
    ("explorerstools:glider", ["Glider", "Jump in mid-air to open it, and again to fold it.", "Hold Shift for crafting info."],
     ["Anvil, 4 copper ingots: safe from lightning", "Anvil, 4 honeycomb: safe from rain", "Anvil, 4 blaze powder: safe from the Nether's heat",
      "Craft it with dye to color it, or with a banner for the wing tips."]),
    ("explorerstools:picket_pin", ["Picket Pin", "Crouch and use it to take the leads off, or punch it to take it all back."], []),
    ("explorerstools:picket_line", ["Picket Line", "carry it in your hotbar"], []),
]


def tooltip_blocks():
    """{item: {"plain": [...], "shift": [...]}} from the last capture of each item."""
    blocks = {}
    if not TOOLTIPS.exists():
        return blocks
    item, mode = None, None
    for line in TOOLTIPS.read_text(encoding="utf-8").splitlines():
        if line.startswith("== "):
            item = line[3:].strip()
            blocks[item] = {"plain": [], "shift": []}
        elif line in ("[plain]", "[shift]"):
            mode = line[1:-1]
        elif item and mode:
            blocks[item][mode].append(line.strip())
    return blocks


def main(s=None):
    s = s or Session()
    c = Checks("1-items")
    if not ensure_client(s):
        c.check("TestBot joined", False)
        return c.summary()
    s.reset_bot()

    # The creative tab is built client-side; JEI indexes exactly what it holds.
    before = len(client_reports("tab"))
    s.instruct("tab")
    s.wait(lambda: len(client_reports("tab")) > before, timeout=5)
    tab = client_reports("tab")[-1]["items"] if len(client_reports("tab")) > before else []
    c.check("creative tab holds every item, in order", tab == ITEMS, tab)

    recipes = s.json("ettest recipes").get("explorerstools", [])
    c.check("every recipe loads", sorted(recipes) == sorted(RECIPES), recipes)

    if TOOLTIPS.exists():
        TOOLTIPS.unlink()
    for item, _, _ in EXPECTED_TIPS:
        s.instruct("tooltip", item)
    time.sleep(2)
    blocks = tooltip_blocks()
    for item, plain, shifted in EXPECTED_TIPS:
        block = blocks.get(item, {"plain": [], "shift": []})
        plain_text = " | ".join(block["plain"])
        shift_text = " | ".join(block["shift"])
        raw = [line for line in block["plain"] + block["shift"] if "explorerstools." in line]
        c.check(f"tooltip {item}: no raw lang keys", not raw and block["plain"], raw or plain_text)
        c.check(f"tooltip {item}: plain text", all(p in plain_text for p in plain), plain_text)
        if shifted:
            c.check(f"tooltip {item}: shift text", all(p in shift_text for p in shifted), shift_text)

    mossy = blocks.get("explorerstools:mossy_amethyst", {"plain": []})["plain"]
    c.check("Mossy Amethyst: usage shown without Shift, no Shift hint",
            not any("Hold Shift" in line for line in mossy) and any("Hold right click to imbue" in line for line in mossy), mossy)
    warper = blocks.get("explorerstools:surface_warper", {"plain": []})["plain"]
    main_line = next((line for line in warper if "Hold right click deep underground" in line), "")
    c.check("Surface Warper: main tooltip line is white (no colour of its own)", main_line.endswith("[color=none]"), main_line)

    # Textures and models: every item rendered in the inventory, for a screenshot review.
    s.c(f"clear {BOT}")
    for i, item in enumerate(ITEMS):
        s.c(f"item replace entity {BOT} container.{i} with {item}")
    s.instruct("openinv")
    time.sleep(2)
    s.instruct("shot", "1-items-inventory")
    time.sleep(2)
    s.instruct("closescreen")
    shot = CLIENT / "screenshots" / "1-items-inventory.png"
    c.check("inventory screenshot taken", s.wait(shot.exists, timeout=5), shot)

    # JEI: pages for what isn't a crafting recipe.
    before = len(client_reports("jei"))
    s.instruct("jei", "dump")
    s.wait(lambda: len(client_reports("jei")) > before, timeout=5)
    jei = client_reports("jei")[-1] if len(client_reports("jei")) > before else {}
    recipes = jei.get("recipes", {})
    c.check("JEI: Infusion page (Mossy Amethyst to Surface Warper)", recipes.get("infusion") == 1, jei)
    c.check("JEI: Portal Binding page", recipes.get("portal_binding") == 1, jei)
    c.check("JEI: an Attunement page per attunement (the 2 bundled + the 2 test ones)", recipes.get("attunement") == 4, jei)
    for item, role, shot in (("explorerstools:surface_warper", "output", "1-jei-infusion"),
                             ("explorerstools:crying_portal_rod", "output", "1-jei-portal-binding"),
                             ("explorerstools:fortress_finder", "input", "1-jei-attunement")):
        s.instruct("jei", f"show {item} {role}")
        time.sleep(2)
        s.instruct("shot", shot)
        time.sleep(1.5)
        s.instruct("closescreen")
        time.sleep(0.5)
    c.check("JEI page screenshots taken", all((CLIENT / "screenshots" / f"{name}.png").exists()
                                              for name in ("1-jei-infusion", "1-jei-portal-binding", "1-jei-attunement")))

    warper = s.json("ettest warper")
    c.check("surface warper: 3 uses, stacks to 1, glint",
            warper.get("maxDamage") == 3 and warper.get("maxStack") == 1 and warper.get("foil"), warper)
    c.check("surface warper: no grid/anvil repair",
            warper.get("gridRepair") == "" and not warper.get("repairable"), warper)
    c.check("surface warper: not enchantable (table, books, Mending, Unbreaking)",
            not warper.get("enchantable") and not warper.get("bookEnchantable")
            and not warper.get("mending") and not warper.get("unbreaking"), warper)
    s.c(f"clear {BOT}")
    return c.summary()


if __name__ == "__main__":
    main()
