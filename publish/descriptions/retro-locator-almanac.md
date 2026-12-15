# Retro Locator Almanac

**`/locate` for the modded 1.12.2 world.** Vanilla's `/locate` only knows vanilla's structures. Retro Locator Almanac teaches it the structures of other mods, and brings back what later versions added: `/locate biome` and `/locate poi`.

## What it does

- **`/locate <structure>` finds modded structures**: Twilight Forest labyrinths, Ice and Fire dragon caves, Chocolate Quest castles, Advent of Ascension temples and many more. Vanilla structures keep working as before. `/locate structure <structure>` does the same and takes a search mode (see *Search modes*).
- **Even where nobody has been yet.** For many mods it works the positions out from the world seed, by replaying the mod's own placement rules, so you can find a structure before its chunks exist. By default only predictions rated *exact*, *high* or *medium* are handed out; `/locate structure <structure> predict` hands out the less reliable ones too.
- **Tells you how sure it is.** Every position worked out from the seed has a reliability tier from extensive testing: *exact*, *high*, *medium*, *low*, *very low* or *unknown*. Results that haven't generated yet are marked as such, in each player's own language.
- **Can make sure before pointing you there**: with `/locate structure <structure> confirm`, a prediction is confirmed first by generating the chunks it's decided in, moving on to the next candidate if the structure isn't there. No search generates chunks unless a player chooses to confirm, or the server owner turns it on for some tiers.
- **Records everything else as it generates**, so structures of mods without dedicated support can be found once they exist. `/locate structure <structure> generated` only finds structures that already generated.
- **`/locate biome <biome>`**: the nearest place with a biome, worked out from the seed: any mod's biomes, in the dimension you're in (modded ones too), unexplored areas included.
- **`/locate poi <type>`**: the nearest nether portal, spawner (`spawner [mob]`), unopened loot chest (`loot_chest [loot table]`; with Lootr, unopened by *you*), and with Future MC bee nests and beehives.
- **Server only**: clients don't need it (install it on the client for single player).

## Supported mods

Found in unexplored areas too:

- **Exact**:
  - vanilla, the Twilight Forest, the Aether, Atum 2, AbyssalCraft, YUNG's Better Mineshafts, Into The Maelstrom, TofuCraftReload and other MapGen structures (any version: their own generation code is replayed)
  - pieces mods add to villages (e.g. Waystones)
  - Lycanites Mobs dungeons: 2.0.8.9, 2.0.8.10
  - Chocolate Quest Repoured: 2.6.15B, 2.8.0B
  - Doomlike Dungeons: 1.13.2, 1.14.10, 1.14.12, 1.14.16, 1.14.17
  - the Aurorian's dungeons: 1.2 and the May 2021 release
  - Deeper Depths trial chambers: 1.1.2a
- **Predicted**:
  - Ice and Fire: 1.7.1, 1.9.1; Ice and Fire: RotN Edition: 1.9.1-1.2.1
  - Ice and Fire: RLCraft Edition: 2.0.9, 2.2.9
  - Quark: r1.6-179 (and r1.5-158, all but archaeologist houses); Quark: RotN Edition r1.6-190, r1.6-191
  - Mowzie's Mobs: 1.5.6, 1.5.8
  - Tinkers' Construct islands: 2.12.0.135, 2.13.0.183
  - Roguelike Dungeons: 1.8.0; Fnar's Edition: 2.4.4, 2.4.6
  - Electroblob's Wizardry: 4.3.11, 4.3.15, 4.3.19
  - Advent of Ascension, in all its dimensions: 3.3.6
  - Raids Backport pillager outposts: 1.1.5b (also read from its own records)
  - Oceanic Expanse shipwrecks: 1.2.3
  - Fish's Undead Rising desert tombs: 1.6.2 (and 1.3.2, 1.4.0, 1.4.2); small cemeteries: 1.4.2 (and 1.3.2, 1.4.0; later versions never build them)

These are the versions tested or checked, including the ones RLCraft, RLCraft Dregora, Roguelike Adventures and Dungeons, MC Eternal, SevTech: Ages, Dungeons, Dragons and Space Shuttles, Rebirth of the Night, Divine Journey 2, Enigmatica 2 and 2: Expert, All the Mods 3 and Project Ozone 3 ship. Other versions are still predicted; if one decides differently from the tested version, its results show reliability *unknown*.

Found once generated (also from before installing, where the mod keeps a record): Ice and Fire: RotN Edition 2.1.0 (its own records read when its structure locator is on), Recurrent Complex (its records read for 1.4.8.2, 1.4.8.4, 1.4.8.6, 1.4.8.7), Battle Towers, Astral Sorcery (its records read for 1.10.21, 1.10.25, 1.10.27), the Erebus, Vampirism, Thaumcraft, Defiled Lands, NetherEx, Lands of Icaria, the Betweenlands, Ruins and others.

Biomes: `/locate biome` finds any mod's biomes, with no support needed for each mod.

## Search modes

By default, positions rated *exact*, *high* or *medium* are handed out directly, while *low*, *very low* and *unknown* ones are only found where they already generated, so **no search ever generates chunks**. Players can choose otherwise for each search (`/locate structure <name> predict|confirm|generated`, or the Structure Compass's mode button), including *confirming* predictions by generating the chunks they're decided in before pointing anyone there. Server owners can change the default per tier, and can limit the choice to operators or turn it off.

## Commands

```
/locate <structure>
/locate structure <structure> [default|predict|confirm|generated]
/locate biome <biome>
/locate poi nether_portal | spawner [mob] | loot_chest [loot table] | bee_nest | beehive
/retrolocate structure list [filter] [dimension]
/retrolocate biome list [filter] [dimension]
```

Names can be a full id (`twilightforest:landscape/druid_hut/druid_doubledeck`), any end of its path (`druid_doubledeck`), or a pattern with `*` (`druid_hut*`). Tab completion lists every structure id known in your dimension.

## Configuration

The main options in `config/retrolocater.cfg`:

- `compat.searchbyreliability`: how searches treat each reliability tier by default: hand the position out, confirm it first, or only find what already generated
- `compat.playerChoice` / `compat.choiceOperatorsOnly`: whether players choose a search mode for each search, and whether only operators may
- `compat.disabledPredictions`: structures never worked out from the seed, only found once generated (wildcards allowed, e.g. `iceandfire:*`)
- `general.disabledStructures`: structures never located or recorded
- `worldgenerators.disabledGenerators`: generators not recorded as structures
- `compat.predictionSearchRadius` / `biomes.searchRadius` / `poi.searchRadius`: how far searches reach, 4096, 6400 and 256 blocks by default
- `compat.confirmMaxSeconds` / `compat.confirmMaxCandidates`: how long one search may confirm, and how many predictions it may try, 20 seconds and 64 by default

## Companion mods

- **Retro Structure Compass: Weathered**: point a compass at any structure found by this mod.
- **Retro Biome Compass: Verdant**: point a compass at any biome.
- **Retro Loot Compass: Gilded** (standalone): point at the nearest loot chest you haven't opened.

## Requirements

- Minecraft 1.12.2, Forge 14.23.5.2847 or later
- [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter) (with MixinExtras; tested with 11.18)

### Packs without MixinBooter

Some older packs load mixins another way. Instead of adding MixinBooter next to it:

- **Packs with [FermiumBooter](https://www.curseforge.com/minecraft/mc-mods/fermiumbooter)** (e.g. RLCraft Dregora): keep FermiumBooter and add [MixinBooter2FermiumBooter](https://www.curseforge.com/minecraft/mc-mods/mixinbooter2fermiumbooter) in MixinBooter's place. It stands in for MixinBooter and hands this mod's mixins to FermiumBooter; it covers what this mod uses (MixinBooter's early mixin loading, and MixinExtras, which it bundles), but this setup hasn't been tested in game yet.
- **Packs with [MixinBootstrap](https://www.curseforge.com/minecraft/mc-mods/mixinbootstrap) and [MixinCompat](https://modrinth.com/mod/mixincompat)** (e.g. RLCraft): remove both and add MixinBooter, which takes their place. The catch: mods written for the old Mixin may break with it. Phosphor (the lighting engine) is the one known so far; [Phosphor Crash Fix](https://www.curseforge.com/minecraft/mc-mods/phosphorcrashfix) is meant for its crashes with newer Mixin, though it hasn't been tested with this mod.

## For developers

`RetroLocaterAPI` lets other mods register their structures, record them, and locate structures and biomes the same way `/locate` does—including position-exclusion predicates (`locateStructure`, `locateStructureConfirmed`, `structureMatchRadius`) for skipping already-visited structures to locate the next nearest instance.

## License and source

Released under the GNU LGPL 3.0. Source, full documentation and issue tracker: https://github.com/U15383319/RetroLocator
