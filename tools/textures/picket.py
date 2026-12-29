"""Greys out the picket line's icon for when it is in use. Needs Pillow. Run again after changing picket_line.png:

    python tools/textures/picket.py
"""
import pathlib

from PIL import Image

ITEMS = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/explorerstools/textures/item"

icon = Image.open(ITEMS / "picket_line.png").convert("RGBA")
for y in range(icon.height):
    for x in range(icon.width):
        r, g, b, a = icon.getpixel((x, y))
        grey = round(0.75 * (0.3 * r + 0.59 * g + 0.11 * b)) + 20
        icon.putpixel((x, y), (grey, grey, grey, a) if a else (0, 0, 0, 0))
icon.save(ITEMS / "picket_line_in_use.png")
