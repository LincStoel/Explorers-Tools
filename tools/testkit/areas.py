"""Test sites, rebuilt from scratch by each check (cheap, and never depends on leftovers).

Overworld (around X0, Z0): a 21x21 column of solid stone up to y=62 with open sky above,
so the surface is exactly y=63, and a sealed two-high cave pocket deep below at y=-20.

Nether (around NX, NZ): an open room at y=70 with an obsidian floor and a 2x3 nether
portal on the x axis, bottom portal block at (PORTAL_X, 71, PORTAL_Z).
"""

X0, Z0 = 5000, 5000
SURFACE_Y = 63
CAVE_Y = -20
HALF = 10

NX, NZ = 1000, 1000
NETHER = "minecraft:the_nether"
PORTAL_X, PORTAL_BOTTOM_Y, PORTAL_Z = 1003, 71, 1005
NETHER_FLOOR_Y = 69


def build_overworld(s, biome="minecraft:plains"):
    x1, x2, z1, z2 = X0 - HALF, X0 + HALF, Z0 - HALF, Z0 + HALF
    s.c(f"forceload add {x1} {z1} {x2} {z2}")
    s.c(f"fill {x1} -40 {z1} {x2} {SURFACE_Y - 1} {z2} minecraft:stone")
    s.c(f"fill {x1} {SURFACE_Y} {z1} {x2} 160 {z2} minecraft:air")
    s.c(f"fillbiome {x1} -64 {z1} {x2} 319 {z2} {biome}")
    # The sealed cave pocket the warper is used from.
    s.c(f"fill {X0} {CAVE_Y} {Z0} {X0} {CAVE_Y + 1} {Z0} minecraft:air")
    s.c(f"kill @e[type=!minecraft:player,x={x1},y=-64,z={z1},dx={2 * HALF},dy=400,dz={2 * HALF}]")


def build_nether(s):
    d = f"execute in {NETHER} run "
    s.c(d + f"forceload add {NX - 10} {NZ - 10} {NX + 20} {NZ + 20}")
    s.c(d + f"fill {NX - 5} {NETHER_FLOOR_Y} {NZ - 5} {NX + 15} {NETHER_FLOOR_Y + 12} {NZ + 15} minecraft:air")
    s.c(d + f"fill {NX - 5} {NETHER_FLOOR_Y} {NZ - 5} {NX + 15} {NETHER_FLOOR_Y} {NZ + 15} minecraft:obsidian")
    build_portal(s)
    s.c(d + f"kill @e[type=!minecraft:player,x={NX - 5},y=60,z={NZ - 5},dx=20,dy=20,dz=20]")


def build_portal(s):
    """Obsidian frame x 1002..1005, y 70..74 at z=1005; portal blocks x 1003..1004, y 71..73."""
    d = f"execute in {NETHER} run "
    s.c(d + f"fill {PORTAL_X - 1} 70 {PORTAL_Z} {PORTAL_X + 2} 74 {PORTAL_Z} minecraft:obsidian")
    s.c(d + f"fill {PORTAL_X} 71 {PORTAL_Z} {PORTAL_X + 1} 73 {PORTAL_Z} minecraft:nether_portal[axis=x]")


def break_portal(s):
    d = f"execute in {NETHER} run "
    s.c(d + f"fill {PORTAL_X - 1} 70 {PORTAL_Z} {PORTAL_X + 2} 74 {PORTAL_Z} minecraft:air")


def portal_block(s, y=PORTAL_BOTTOM_Y):
    return s.c(f"execute in {NETHER} run ettest block {PORTAL_X} {y} {PORTAL_Z}").strip()
