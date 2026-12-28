# Explorer's Tools

Explorer's Tools is a NeoForge mod full of small tools and tweaks for people who like to wander. Warp out of a deep cave, point a compass at the nearest Nether fortress, hop back to your portal from anywhere in the Nether, and make camp wherever you end up. Every feature can be switched off on its own, so it drops neatly into a modpack. The Explorer's Tools tab on the advancements screen has a hint for each one.

The tools started out in the World Traveler 2 modpack.

## Contents

- [Installation](#installation)
- [Getting around](#getting-around): [Surface Warper](#surface-warper), [Portal Rods](#portal-rods), [Return Altar](#return-altar)
- [Finding your way](#finding-your-way): [Fortress Finder](#fortress-finder), [End City Compass](#end-city-compass), [cairns](#cairns)
- [Making camp](#making-camp): [campfire respawn](#campfire-respawn), [void rescue](#void-rescue)
- [Animals and villagers](#animals-and-villagers): [saddlebag chests](#saddlebag-chests), [wandering traders](#wandering-traders-that-settle-down)
- [Fights](#fights): [evoker glow](#evoker-glow), [Wither Skull Fragments](#wither-skull-fragments)
- [Going AFK](#going-afk)
- [Optional mods](#optional-mods)
- [For pack makers](#for-pack-makers): [configuration](#configuration), [datapacks](#datapacks)

## Installation

Install Explorer's Tools on both the client and the server, along with:

- Minecraft 1.21.1
- NeoForge 21.1.248 or later

Nothing else is required. Ars Nouveau, JEI, Sable and a few of YUNG's mods each add a little extra (see [Optional mods](#optional-mods)).

## Getting around

### Surface Warper

Lost deep underground? Craft a **Mossy Amethyst** from a moss carpet and an amethyst shard. Hold right click with it for 2 seconds to pour 3 levels of experience into it, and you'll get a **Surface Warper**. You need the levels, or the infusion fails.

Deep in an Overworld cave, hold right click with the warper for 3 seconds to warp to the surface straight above you. Letting go early or taking damage cancels the warp. The warper only works where no daylight reaches, so it won't lift you out of a cave mouth or up onto a floating island. If there's nowhere safe to land directly overhead, the warper checks the columns around you instead.

Each warper has three uses.

### Portal Rods

Craft a **Portal Rod** from two gold nuggets and a crying obsidian, laid out on a diagonal. In the Nether, right click a nether portal with the rod to bind it to that portal, turning it into a **Crying Portal Rod**.

Anywhere in the Nether, crouch and right click with the Crying Portal Rod to drop straight back into its portal. If the portal has been broken, the rod turns back into a plain Portal Rod. Crafting a Crying Portal Rod on its own unbinds it too.

### Return Altar

Dying far from home is bad enough without the walk back. Craft a **Return Altar** from a totem of undying, three gold blocks and three crying obsidian, and place it near where you respawn.

After you die, walk up to the altar and a small frame appears over its head, showing the offering it wants. That's emeralds, and more of them the further away you died: one for every 64 blocks, up to 32. Dying in another dimension always costs the full 32.

Use the emeralds on the altar and you'll glow, rise slowly off the ground, and then appear where you died, with Resistance III and Regeneration for 10 seconds. The emeralds are only taken as you go. If you died somewhere deadly, like lava or the void, you arrive at the nearest safe spot or the last safe ground you stood on. If there's nowhere safe at all, you stay put and keep your emeralds.

Each death is good for one return, and only your latest death counts.

## Finding your way

### Fortress Finder

Surround a lava bucket with four nether bricks to craft a **Fortress Finder**. In the Nether, hold the finder in your main hand and a compass in your off hand, then use it. The finder gets used up, and your compass becomes a **Nether Fortress Compass** that points at the nearest fortress, the way a lodestone compass does. The compass tooltip shows roughly how far away the fortress is.

### End City Compass

In the End, hold a bottle of dragon's breath in your main hand and a compass in your off hand, then use it. The compass becomes an **End City Compass**, pointing at an End city. You get the empty bottle back. Each bottle finds a city that hasn't been found this way before, so another one will always send you somewhere new.

### Cairns

Craft any stone or cobblestone, or blackstone, with a pickaxe to chip it into nine **Small Stones** of the same colour. The pickaxe loses one durability.

Place a stone on the ground to start a cairn, then keep adding to it, as high as you like. Each stone lies at the exact angle you were facing when you placed it, and starts out large. Use a pickaxe on one to chip it down to medium, then small. Use any block you can chip stones from to build it back up a size, which doesn't use up the block. If the stone is already large, the block is placed as normal. Breaking a cairn takes one stone at a time, always from the top.

**Marking a trail.** Name a compass in an anvil, and use it on a cairn at least three stones tall. That cairn is now on the trail with the compass's name. Do the same at the next cairn, and the next. Each one links to the nearest two on the trail, up to 64 blocks away. Now hold the compass, and a path of pale smoke runs over the ground from cairn to cairn.

- To link two cairns yourself, use the compass on one that's already on the trail to select it, then on another. Do it again to unlink them.
- To take a cairn off the trail, crouch and use the compass on it.
- To follow a trail that's already there, use a plain compass on any of its cairns. The compass takes the trail's name, so friends don't need an anvil, and neither do you if you lose yours. If the cairn is on several trails, you get the one with the most cairns.
- A cairn counts as one however tall it is, so use the compass on any part of it.
- A compass that already points at something, like a lodestone or a fortress, can't mark a trail.

Modpacks can add more finders that point at other structures (see [Compass attunements](#compass-attunements)).

## Making camp

### Campfire respawn

Use a lit campfire with an empty hand to set your respawn point there, just like a bed. When you die, you'll wake up beside the fire (never in it!). With an item in your hand, the campfire works as usual. A shovel still puts it out, food still goes on to cook, and blocks still get placed.

Keep it burning! If the campfire has been put out or broken by the time you respawn, the spawn point is gone, like a broken bed, and a message lets you know. Placing your first campfire unlocks an advancement as a reminder of how all this works.

Campfire spawns work in the Overworld and the Aether by default. Modded campfires count too, as long as they're in the `#minecraft:campfires` tag.

**On an airship?** With Sable installed (and so with Create Aeronautics), a campfire on a ship works the same way. You'll wake beside the fire wherever the ship has flown off to, even when it's parked far out of view.

### Void rescue

Glitched through the floor of the world? Once you're 6 blocks below the bottom, you're brought back to your spawn point, alive and with everything you were carrying. If you were riding an animal, it comes too, and arrives at the nearest spot where it fits. If your spawn point is somewhere too cramped for it, it's put on the surface above, or failing that at the world spawn, and a chat message gives you its coordinates.

It follows the same rules as respawning. If your bed or campfire is gone or blocked, you go to the world spawn and need to set a new spawn point. A respawn anchor doesn't lose a charge. Boats and minecarts stay behind.

This only works in the Overworld by default, so falling into the void in the End is as deadly as ever.

## Animals and villagers

### Saddlebag chests

When a donkey, mule, llama or any other horse-family animal dies with something in its saddlebags, or while wearing horse armor or a carpet, it leaves a chest where it fell instead of scattering its things everywhere. The chest holds everything, saddle and armor included. The saddlebag chest itself becomes that chest, so no extra chest drops.

An animal carrying only a saddle, with empty saddlebags or none at all, drops its things the vanilla way. The same goes for one that dies with no free block within 2 blocks.

### Wandering traders that settle down

Offer a wandering trader an emerald block and it might decide to settle down, turning into a villager of the local biome's type. The odds are 5% on the first try, and 40% once it has turned you down before. Every offer costs one emerald block, whether the trader stays or not.

## Fights

### Evoker glow

Evokers glow for 10 seconds whenever they summon vexes, so you can find the caster in all the chaos.

### Wither Skull Fragments

Wither skeletons killed by a player drop a **Wither Skull Fragment** half the time, and more often with Looting (60% at Looting I, plus 10% for each level after that). Nine fragments craft into a wither skeleton skull. Mob farms with no player involved don't get any.

## Going AFK

Run `/afk` and, after a 3-second countdown, you're parked. Moving, attacking or taking damage during the countdown cancels it. Once you're AFK, you're frozen in place and safe from everything, including hunger, drowning, fire and mobs. You can still chat, but you can't use items, break or place blocks, attack, drop items or open inventories. Other players see an `[afk]` tag on your name. Run `/afk` again to come back.

By default, AFK players don't count toward sleeping through the night, and mobs don't spawn naturally around them. Servers can also put idle players AFK automatically (off by default), and those players come back on any activity. Operators can toggle anyone with `/afk <player>`.

## Optional mods

None of these are required. Each one switches on a little extra with nothing to set up.

| Mod | What you get |
|---|---|
| **Ars Nouveau** (5.13+) | [Structure spell protection](#structure-spell-protection). |
| **JEI** | Pages for Mossy Amethyst infusion, Portal Rod binding and every compass attunement, including datapack ones. Items from switched-off features are hidden. |
| **Sable** (2.0.6+), and so **Create Aeronautics** | [Campfire spawn points on ships](#campfire-respawn). |
| **YUNG's Better Nether Fortresses** | The Fortress Finder points at YUNG's fortresses. When vanilla fortresses are switched off (YUNG's default), finders skip them. |
| **YUNG's Better Ocean Monuments** | YUNG's monuments are spell-protected. Finders skip vanilla monuments when they're switched off. |
| **YUNG's Better Desert Temples** | YUNG's desert temples are spell-protected. Finders skip vanilla desert pyramids when they're switched off. |
| **YUNG's Better Jungle Temples** | Finders skip vanilla jungle pyramids when they're switched off. |
| **YUNG's Better Mineshafts** | Finders skip vanilla mineshafts (both kinds) when they're switched off. |
| **YUNG's Better Witch Huts** | Finders skip vanilla swamp huts when they're switched off. |
| **Integrated Dungeons and Structures (IDAS)** | Finders skip vanilla desert pyramids when IDAS switches them off. |
| **Integrated Villages** | Finders skip vanilla villages when Integrated Villages switches them off (off by default in that mod). |

Each "skip" reads the other mod's own config, so it follows whatever that mod is set to. Mods like these replace a vanilla structure but leave its placement registered. Without the skip, a search for the vanilla structure would generate chunk after chunk looking for one that never appears.

### Structure spell protection

With Ars Nouveau installed, the Break, Animate Block, Intangible, Pull and Explosion glyphs can't remove or move blocks inside protected structures. Ocean monuments and YUNG's desert temples are protected by default. Only blocks within the structure's own pieces are guarded, so blocks just outside are fair game, even in the same cast. Pull still works on mobs, explosions still hurt, and every other spell works everywhere.

## For pack makers

### Configuration

Explorer's Tools has two config files.

#### Feature switches

`config/explorerstools-common.toml` has one `enabled` switch per feature, all `true` by default. Changes need a restart. A switched-off feature's items stay registered, so worlds don't lose them, but they leave the creative tab and JEI and do nothing. The feature's recipes, drops and `/afk` command disappear. On a server, the server's switches win, and clients receive them when they join.

| Section | Switches off |
|---|---|
| `[surfaceWarper]` | Surface Warper and Mossy Amethyst |
| `[compassAttunement]` | The Fortress Finder and every datapack attunement |
| `[portalRods]` | Portal Rod and Crying Portal Rod |
| `[witherSkullFragment]` | The fragment, its drop and the skull recipe |
| `[afk]` | The `/afk` command |
| `[traderConversion]` | Wandering traders settling down as villagers |
| `[evokerGlow]` | Evoker glow |
| `[horseDeathChest]` | Saddlebag chests |
| `[campfireRespawn]` | Campfire respawn and its advancement |
| `[voidRescue]` | Void rescue |
| `[returnAltar]` | Return Altar |
| `[cairns]` | Small Stones, cairns and trails |
| `[structureSpellProtection]` | Structure spell protection |

#### Tunables

`config/explorerstools-server.toml` holds the numbers. A copy in a world's `serverconfig/` folder overrides it for that world.

| Section | Key | Default | Meaning |
|---|---|---|---|
| `surfaceWarper` | `landingRing` | `2` (0 to 4) | When the column overhead has no safe landing spot, also try columns up to this many blocks out. |
| `compassAttunement` | `searchRadius` | `100` (1 to 100) | How far finders search, in structure-placement grid cells (not blocks). 100 matches `/locate`. |
| `afk` | `countdownTicks` | `60` (0 to 600) | Countdown before `/afk` takes effect. Damage, moving or attacking cancels it. |
| `afk` | `autoAfkMinutes` | `0.0` | Put idle players AFK after this many minutes. 0 means off. |
| `afk` | `suppressMobSpawning` | `true` | No natural mob spawns around an AFK player, unless an active player is also nearby. |
| `afk` | `excludeFromSleep` | `true` | AFK players don't count toward the players needed to sleep. |
| `traderConversion` | `traderSettleChance` | `0.05` | Chance a trader settles down when offered an emerald block. |
| `traderConversion` | `traderRefusedBonus` | `0.35` | Added to the chance once the trader has refused an offer. |
| `evokerGlow` | `evokerGlowTicks` | `200` | How long an evoker glows after summoning vexes. |
| `evokerGlow` | `evokerGlowRadius` | `15` | When a vex has no owner, evokers within this many blocks glow. |
| `campfireRespawn` | `dimensions` | `["minecraft:overworld", "aether:the_aether"]` | Dimensions where a lit campfire sets your respawn point. A spawn point set at a campfire stops working if its dimension is taken off the list. |
| `voidRescue` | `blocksBelowWorld` | `6` (1 to 64) | How far below the bottom of the world a player has to be. The void starts to hurt at 64. |
| `voidRescue` | `dimensionListMode` | `WHITELIST` | `WHITELIST` rescues only in the listed dimensions, `BLACKLIST` everywhere except in them. |
| `voidRescue` | `dimensions` | `["minecraft:overworld"]` | The dimensions that mode applies to. |
| `returnAltar` | `blocksPerOffering` | `64` | A return costs one offering for every this many blocks. |
| `returnAltar` | `maxPrice` | `32` | The most a return can cost, and the price from another dimension. |
| `cairns` | `maxSpacing` | `64` (4 to 160) | How far apart linked cairns can be, in blocks. |
| `cairns` | `minStones` | `3` (1 to 64) | How many stones tall a cairn must be to mark a trail. |
| `cairns` | `gameModes` | `["creative", "survival"]` | Game modes whose players can shape cairns and change trails. `adventure` can be added. Anyone else can still follow a trail, except spectators. |
| `structureSpellProtection` | `protectedEffects` | Break, Animate Block, Intangible, Pull, Explosion | Ars Nouveau glyph ids that can't touch blocks in protected structures. |
| `structureSpellProtection` | `blockUnderMiningFatigue` | `false` | Also stop those glyphs touching blocks anywhere while the caster has Mining Fatigue. |

### Datapacks

Explorer's Tools reads five kinds of data. Swap `mypack` for your own namespace in the examples.

#### Compass attunements

Each finder is a JSON file at `data/<namespace>/explorerstools/attunement/<name>.json`. Using its item in the main hand, with a compass in the off hand, points one compass at the nearest matching structure in the current dimension. The bundled ones are `fortress_finder.json` and `end_city.json` in `data/explorerstools/explorerstools/attunement/`.

Here's an example, `data/mypack/explorerstools/attunement/bastion_finder.json`:

```json
{
  "item": "minecraft:ender_eye",
  "structures": ["minecraft:bastion_remnant"],
  "target_name": "Bastion Remnants",
  "name": "Bastion Compass",
  "name_color": "#55FFFF",
  "consume": false,
  "dimensions": ["minecraft:the_nether"],
  "description": {"text": "Use in the Nether with a compass in your off hand", "color": "gray"},
  "found_message": {"text": "The compass turns toward a bastion", "color": "aqua"},
  "not_found_message": "No bastion nearby"
}
```

| Field | Meaning |
|---|---|
| `item` | Required. The item that attunes. Any item works. Its own right-click use is replaced, unless the off hand holds something other than a compass. |
| `structures` | Required. A structure id, a `#tag`, or a list of either. |
| `name` | Required. The attuned compass's name, as plain text or a text component (such as `{"translate": "..."}`). A compass that a player has named keeps its name. |
| `target_name` | Optional. What JEI says it finds. Defaults to the structure names. |
| `name_color` | Optional. A colour name (`gold`) or `#RRGGBB`. |
| `consume` | Optional, default `true`. Whether the item is used up. Bottles and buckets are handed back empty. |
| `skip_located` | Optional, default `false`. Pass over structures already found by a finder like this one (or an explorer map), so each use finds a new one. |
| `dimensions` | Optional. Where it works. Empty or absent means anywhere. |
| `description` | Optional. A tooltip line for the item. |
| `found_message`, `not_found_message` | Optional. Action-bar texts. |

To remove or change a bundled attunement, override its file in your own pack. Attunements load when the world loads, so a new or edited one needs a restart (`/reload` isn't enough).

#### Surface Warper uses

How many warps a Surface Warper holds (its durability) is a NeoForge data map. The mod's built-in data sets it to 3 in `data/explorerstools/data_maps/item/surface_warper_uses.json`. To change it, put a file at that same path in your datapack. Keep the `explorerstools` namespace, since a data map's files live under the data map's own namespace rather than your pack's.

```json
{
  "values": {
    "explorerstools:surface_warper": { "uses": 5 }
  }
}
```

`uses` must be at least 1. The new value applies on `/reload`, including to warpers already in the world, and the server sends it to clients so their durability bars match. If you lower it, a warper that has already used up the new total breaks on its next use.

#### Tags

| Tag | Type | Default contents | Used by |
|---|---|---|---|
| `explorerstools:fortress_finder_targets` | Structure | `minecraft:fortress`, `#betterfortresses:better_fortresses` (if present) | What the Fortress Finder points at |
| `explorerstools:end_city_targets` | Structure | `minecraft:end_city` | What dragon's breath points a compass at |
| `explorerstools:return_offering` | Item | Emerald | What the Return Altar accepts. With several, the frame cycles through them, and a payment has to be all one kind. |
| `explorerstools:cairn_stones` | Item | `#c:stones`, `#c:cobblestones`, `#minecraft:stone_crafting_materials` | Blocks that chip into Small Stones, and build up a cairn's stones |
| `explorerstools:trail_ignores` | Block | Leaves, logs, huge mushrooms, bamboo | What a trail's smoke passes through to find the ground |
| `explorerstools:spell_protected` | Structure | `minecraft:monument`, `betteroceanmonuments:ocean_monument`, `betterdeserttemples:desert_temple` (if present) | Structures Ars spells can't damage |
| `explorerstools:unsafe_landing` | Block | Magma block, cactus, campfire, soul campfire | Blocks the Surface Warper won't land you on |

To protect woodland mansions from spells, add `data/explorerstools/tags/worldgen/structure/spell_protected.json`:

```json
{
  "values": [
    "minecraft:mansion",
    {"id": "#minecraft:village", "required": false}
  ]
}
```

To point the Fortress Finder at a modded fortress too, add `data/explorerstools/tags/worldgen/structure/fortress_finder_targets.json`:

```json
{
  "values": [
    {"id": "mymod:blackstone_fortress", "required": false}
  ]
}
```

To never land on pointed dripstone or sweet berry bushes, add `data/explorerstools/tags/block/unsafe_landing.json`:

```json
{
  "values": ["minecraft:pointed_dripstone", "minecraft:sweet_berry_bush"]
}
```

Tags add to the defaults. Put `"replace": true` at the top to start from an empty list instead.

#### Recipes and the `feature_enabled` condition

Every bundled recipe is an ordinary JSON recipe that can be overridden at the same path (`data/explorerstools/recipe/<name>.json`). The recipes are `mossy_amethyst`, `fortress_finder`, `portal_rod`, `portal_rod_unbind`, `return_altar`, `small_stone` and `wither_skeleton_skull`. Each one carries the `explorerstools:feature_enabled` condition, which your own recipes, loot modifiers and advancements can use as well. The condition's `feature` is a section name from the common config (`surfaceWarper`, `compassAttunement`, `portalRods`, `witherSkullFragment`, `afk`, `traderConversion`, `evokerGlow`, `horseDeathChest`, `campfireRespawn`, `voidRescue`, `returnAltar`, `cairns` or `structureSpellProtection`).

For a cheaper Fortress Finder that goes away along with the feature, override `data/explorerstools/recipe/fortress_finder.json`:

```json
{
  "neoforge:conditions": [
    {"type": "explorerstools:feature_enabled", "feature": "compassAttunement"}
  ],
  "type": "minecraft:crafting_shapeless",
  "category": "misc",
  "ingredients": [
    {"item": "minecraft:compass"},
    {"tag": "c:ingots/nether_brick"}
  ],
  "result": {"id": "explorerstools:fortress_finder", "count": 1}
}
```

#### Loot modifiers (`explorerstools:add_item`)

The Wither Skull Fragment drop is a NeoForge global loot modifier of type `explorerstools:add_item`. When every condition passes, it adds `count` (default 1) of `item` to the loot roll. Override `data/explorerstools/loot_modifiers/wither_skull_fragment.json` to change the drop, or add your own. New modifiers also need to be listed in `data/neoforge/loot_modifiers/global_loot_modifiers.json`.

To add fragments to Nether fortress chests, add `data/mypack/loot_modifiers/fortress_fragments.json`:

```json
{
  "neoforge:conditions": [
    {"type": "explorerstools:feature_enabled", "feature": "witherSkullFragment"}
  ],
  "type": "explorerstools:add_item",
  "conditions": [
    {"condition": "neoforge:loot_table_id", "loot_table_id": "minecraft:chests/nether_bridge"},
    {"condition": "minecraft:random_chance", "chance": 0.25}
  ],
  "item": "explorerstools:wither_skull_fragment",
  "count": 2
}
```

Then list it in `data/neoforge/loot_modifiers/global_loot_modifiers.json`:

```json
{
  "replace": false,
  "entries": ["mypack:fortress_fragments"]
}
```

## License

GPL-3.0-only
