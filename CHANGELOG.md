# Changelog

## 1.4.0

### Added
- **Return Altar.** After you die, make an offering at the altar to go back to where it happened, with 10 seconds of Resistance III and Regeneration. The price rises with distance, up to a limit that another dimension always costs. It is only taken as you go.
  - Set `blocksPerOffering` and `maxPrice` under `[returnAltar]` in the server config, and what it accepts with the `explorerstools:return_offering` item tag.
- **Cairns.** Chip any stone or cobblestone into Small Stones with a pickaxe, pile them up at any angle, and shape them: a pickaxe makes a stone smaller, and any stone or cobblestone block makes it larger without being used up.
- **Cairn trails.** Use a named compass on cairns to link them, then hold it to see a path of smoke between them. A plain compass used on a cairn picks up the trail it's on. Set the spacing, height and which game modes can change trails under `[cairns]` in the server config.
- **End City Compass.** Use a bottle of dragon's breath in the End, with a compass in your off hand, to find an End city. Each bottle finds a new one.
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
