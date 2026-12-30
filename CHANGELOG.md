# Changelog

## 1.4.2

### Changed
- In third person, a gliding player's body swings from the bar: it trails behind the way they fly, and swings through as they stop.

### Fixed
- With Punchy Moves, a gliding player and their glider no longer sway from side to side, and their legs no longer pedal.

## 1.4.1

### Fixed
- With Punchy Moves, a gliding player hangs from the glider in third person instead of being animated as falling.

## 1.4.0

### Added
- **Return Altar.** After you die, make an offering at the altar to go back to where it happened, with 10 seconds of Resistance III and Regeneration. The price rises with distance, up to a limit that another dimension always costs. It is only taken as you go.
  - Set `blocksPerOffering` and `maxPrice` under `[returnAltar]` in the server config, and what it accepts with the `explorerstools:return_offering` item tag.
- **Glider.** A paper wing with a slot of its own in Accessories or Curios. Press jump in mid-air to open it. Smoke from campfires, fires and magma lifts it, including from a campfire on a Sable ship.
  - Rain wears it 3 times as fast and draws lightning, and the Nether wears it 5 times as fast. Wax, a copper lining and fireproofing, added in an anvil, each stop one of those.
  - Dye it, and craft it with a banner to put the banner on both wing tips.
  - It folds when you catch a cable from Ziplines Rezipped or throw a hook from Grappling Hook Mod: Skybound. All of these mods are optional.
  - Set the wear, the lightning and the height of the smoke under `[glider]` in the server config. The camera moves behind you as you glide: press Alt + G to switch that off or on, or set `thirdPerson` in the client config. In first person you see your hands on the bar, with Punchy! too.
- **Picket Line.** Tie up your horse anywhere: use the line on the animal, then on any solid block. Punch the pin to take it up with the animal still tied, or get on to put the line away. Getting off with a spare line in your hotbar ties the animal for you and puts the line in your hand.
  - Ordinary leads can share its pin, and while you lead several animals, the one on the line shows its name. Crouch and use the pin to take the leads off it.
  - A line in use is grayed out and locked to its slot, which turns dark in the inventory, except for the swap hands key.
  - A **Picket Pin** (three iron nuggets) also works on its own as a tiny fence post for leads. Five fit on each side of a block, and one on top of a fence post.
- **Cairns.** Chip any stone or cobblestone into Small Stones with a pickaxe, pile them up at any angle, and shape them: a pickaxe makes a stone smaller, and any stone or cobblestone block makes it larger without being used up.
- **Cairn trails.** Use a named compass on cairns to link them, then hold it to see a path of smoke between them. A plain compass used on a cairn picks up the trail it's on. If a cairn is removed, its neighbours link up so the trail stays whole. Set the spacing, height and which game modes can change trails under `[cairns]` in the server config.
- **RoadWeaver support.** Where a road stops at water and carries on across it, a cairn stands on each shore. Use a plain compass on one to see smoke lead to the other side. Switch it off or set the narrowest crossing with `roadCrossings` and `roadCrossingMinWidth` under `[cairns]` in the server config. RoadWeaver is optional (2.3.1 or later).
- **Via Romana support.** Trail smoke follows the charted road between two cairns, where there is one that isn't a big detour. Use the Charting Map on a cairn beside a road to make it a travel point, as signs are; then crouch to mine it. Via Romana is optional (3.0 or later; older versions are left alone).
- **End City Compass.** Use a bottle of dragon's breath in the End, with a compass in your off hand, to find an End city. Each bottle finds a new one.
- **Trampling.** An armored horse ridden at full speed deals half a heart to hostile mobs it runs over, and nudges them away. Set the damage and knockback under `[horseTrample]` in the server config.
- **Saddle landing.** Fall onto the back of a saddled horse and you land in the saddle, unhurt, even if it's someone else's horse. The camera bounces a little as you land (turn it off with `cameraBounce` in the new client config, or with View Bobbing). Crouch to fall past it; gliding with an elytra never lands you in one.
- **Advancements** for every item and feature, in a tab of their own.
- Compass attunements can set `skip_located`, to find a different structure each time.
- **Void rescue:** if the animal you were riding couldn't be brought to where you wake, a chat message tells you its coordinates, and says so if it is in the Overworld while you are in another dimension.

### Changed
- Compass attunements hand back the empty bottle or bucket when they use up their item.
- The campfire advancement moved from the Adventure tab to the new one.

## 1.3.0

### Added
- **Void rescue.** A player who ends up 6 or more blocks below the world is brought back to their spawn point, alive and with their items. An animal they're riding comes too, onto a Sable ship as well if that's where they wake.
  - Works in the Overworld only by default. Set the depth and a dimension whitelist or blacklist under `[voidRescue]` in the server config, or switch the feature off like any other.

## 1.2.0

### Added
- **Campfire respawn.** Use a lit campfire with an empty hand to set your respawn point there. You wake up beside the fire, never in it. If the campfire is put out, broken or boxed in when you respawn, the spawn point is gone and a message tells you so. With an item in hand, campfires work as in vanilla (shovels, buckets, cooking, eating).
  - Works in the Overworld and the Aether by default. Set the list under `[campfireRespawn] dimensions` in the server config, or switch the feature off like any other.
  - Placing a campfire grants the advancement *Home Is Where the Hearth Is*, which explains how it works.
- **Sable (Create Aeronautics) support.** A campfire on a ship is a spawn point that moves with the ship. It still works when the ship is parked out of range, as long as the fire was lit when you left it. Sable is optional (2.0.6 or later).

### Changed
- The mods list now shows the mod's real version.
- Rewrote the mod description, and reorganised the README as a player's guide with a section for pack makers.
