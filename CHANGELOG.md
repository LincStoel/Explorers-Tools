# Changelog

## Unreleased

### Added
- **Void rescue:** if the animal you were riding couldn't be brought to where you wake, a chat message tells you its coordinates, and says so if it is in the Overworld while you are in another dimension.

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
