# Explorer's Tools

**Small tools and tweaks for explorers, from the World Traveler 2 modpack.**

Minecraft 1.21.1 · NeoForge 21.1.248+ · no required dependencies (Ars Nouveau optional)

---

## Features

- **Surface Warper.** A cheap, three-use escape from deep caves. Hold right click underground for three seconds and you warp to the surface directly above. Releasing early or taking damage cancels the charge. It only works where no daylight reaches, so it can't lift you onto floating islands or structures. Made by holding right click with a **Mossy Amethyst** (moss carpet + amethyst) for two seconds, which infuses 3 experience levels.
- **Fortress Finder.** Use it in the Nether with a compass in your off hand: one compass is attuned, lodestone-style, to the nearest Nether fortress and keeps pointing there. With YUNG's Better Nether Fortresses installed it points at YUNG's fortresses, and skips the vanilla ones YUNG's stops generating (unless YUNG's config keeps them). Targets come from the `explorerstools:fortress_finder_targets` structure tag.
- **Portal Rods.** Right click a nether portal in the Nether with a Portal Rod to bind it. Crouch-use the resulting Crying Portal Rod anywhere in the Nether to drop back into that portal. A broken portal, or a rod with no binding, turns back into a plain Portal Rod. Crafting a Crying Portal Rod on its own unbinds it.
- **Wither Skull Fragments.** Wither skeletons drop a fragment half the time (more with Looting, like the skull itself). Nine fragments make a wither skeleton skull.
- **/afk.** After a 3-second countdown, you're parked: frozen in place and protected from all harm. Hunger, drowning, fire and mobs can't touch you, and you can't use items, break or place blocks, attack, drop items or open inventories. Chat still works. Other players see an `[afk]` tag. Operators can toggle anyone instantly with `/afk <player>`. Built on vanilla and NeoForge only.
- **Wandering trader → villager.** Offer a wandering trader an emerald block and it may settle down as a villager of the local biome's type (5% chance, 40% once it has refused you before). Every offer costs one block.
- **Evoker glow.** An evoker glows for 10 seconds whenever it summons vexes, so you can find the caster.
- **Structure spell protection** (with Ars Nouveau). Break, Animate Block, Intangible and Pull, cast on blocks, can't remove or move blocks inside protected structures (ocean monuments and YUNG's desert temples by default). Blocks outside a structure's pieces are affected normally, even in the same cast. Pull still works on mobs, and every other spell works everywhere.

## Configuration

- `config/explorerstools-common.toml`: an `enabled` switch for every feature (default on; restart to apply). A disabled feature's items leave the creative tab and JEI and do nothing, and its recipes, drops and `/afk` command disappear.
- `explorerstools-server.toml` (per world in `serverconfig/`): trader chances, glow duration and radius, the AFK countdown, the Fortress Finder search radius, the Surface Warper's landing ring, and the spell-protection lists (`protectedEffects`, `protectedStructures` as ids or `#tags`, and an opt-in `blockUnderMiningFatigue`).
- Tags: `explorerstools:unsafe_landing` (blocks the Surface Warper won't land on) and `explorerstools:fortress_finder_targets` (structures the Fortress Finder points at).

## Building and testing

```
./gradlew build                         # jar + unit tests
python tools/testkit/run_all.py         # in-game checks, see tools/testkit/README.md
```

To compile the Ars Nouveau integration, put `ars_nouveau-1.21.1-5.13.1.jar` in `libs/` (see `gradle.properties`).

## License

GPL-3.0-only
