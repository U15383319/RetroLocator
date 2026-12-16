# Retro Locator Almanac

**`/locate` for modded Minecraft 1.12.2 and 1.7.10.** Vanilla's `/locate` in 1.12.2 only knows vanilla's structures, and 1.7.10 doesn't have `/locate` at all. Retro Locator Almanac brings `/locate structure`, `/locate biome`, and `/locate poi`—for both vanilla and modded content—to both versions.

## What it does

- **`/locate <structure>` finds modded structures**: Twilight Forest labyrinths, Ice and Fire dragon caves, Chocolate Quest castles, Roguelike and Doomlike dungeons, Galacticraft planet dungeons, Advent of Ascension temples, and many more. Vanilla structures work as expected. `/locate structure <structure>` does the same and takes a search mode (see *Search modes*).
- **Even where nobody has been yet.** For many mods it works the positions out from the world seed, by replaying the mod's own placement rules, so you can find a structure before its chunks exist. By default only predictions rated *exact*, *high* or *medium* are handed out; `/locate structure <structure> predict` hands out the less reliable ones too.
- **Tells you how sure it is.** Every position worked out from the seed has a reliability tier from extensive testing: *exact*, *high*, *medium*, *low*, *very low* or *unknown*. Results that haven't generated yet are marked as such, in each player's own language.
- **Can make sure before pointing you there**: with `/locate structure <structure> confirm`, a prediction is confirmed first by generating the chunks it's decided in, moving on to the next candidate if the structure isn't there. No search generates chunks unless a player chooses to confirm, or the server owner turns it on for some tiers.
- **Records everything else as it generates**, so structures of mods without dedicated support can be found once they exist. `/locate structure <structure> generated` only finds structures that already generated.
- **`/locate biome <biome>`**: the nearest place with a biome, worked out from the seed: any mod's biomes, in the dimension you're in (modded ones too), unexplored areas included.
- **`/locate poi <type>`**: the nearest nether portal, spawner (`spawner [mob]`), unopened loot chest (`loot_chest [loot table / category]` — reads loot tables and Lootr on 1.12.2; tracks newly generated worldgen loot chests and minecarts on 1.7.10), and on 1.12.2 with Future MC, bee nests and beehives.
- **Server only**: clients don't need it (install it on the client for single player).

## Supported mods

Both **1.12.2** and **1.7.10** replay vanilla & modded `MapGenStructure` generators, village pieces, and seed-based predictors in unexplored chunks, read compatible mods' own structure data, and record other mods' structures as chunks generate. Biomes work for any mod automatically.

<details>
<summary><strong>Minecraft 1.12.2 — Supported mods (click to expand)</strong></summary>

Found in unexplored areas too:

- **Exact**:
  - Vanilla, the Twilight Forest, the Aether, Atum 2, AbyssalCraft, YUNG's Better Mineshafts, Into The Maelstrom, TofuCraftReload and other `MapGenStructure` mods (any version: their own generation code is replayed)
  - Pieces mods add to villages (e.g. Waystones)
  - Lycanites Mobs dungeons: 2.0.8.9, 2.0.8.10
  - Chocolate Quest Repoured: 2.6.15B, 2.8.0B
  - Doomlike Dungeons: 1.13.2, 1.14.10, 1.14.12, 1.14.16, 1.14.17
  - The Aurorian's dungeons: 1.2 and the May 2021 release
  - Deeper Depths trial chambers: 1.1.2a
- **Predicted**:
  - Ice and Fire: 1.7.1, 1.9.1; Ice and Fire: RotN Edition: 1.9.1-1.2.1; Ice and Fire: RLCraft Edition: 2.0.9, 2.2.9
  - Quark: r1.6-179 (and r1.5-158, all but archaeologist houses); Quark: RotN Edition r1.6-190, r1.6-191
  - Mowzie's Mobs: 1.5.6, 1.5.8
  - Tinkers' Construct islands: 2.12.0.135, 2.13.0.183
  - Roguelike Dungeons: 1.8.0; Fnar's Edition: 2.4.4, 2.4.6
  - Electroblob's Wizardry: 4.3.11, 4.3.15, 4.3.19
  - Advent of Ascension, in all its dimensions: 3.3.6
  - Raids Backport pillager outposts: 1.1.5b (also read from its own records)
  - Oceanic Expanse shipwrecks: 1.2.3
  - Fish's Undead Rising desert tombs: 1.6.2 (and 1.3.2, 1.4.0, 1.4.2); small cemeteries: 1.4.2 (and 1.3.2, 1.4.0)

Tested against the versions shipped in RLCraft, RLCraft Dregora, Roguelike Adventures and Dungeons, MC Eternal, SevTech: Ages, Dungeons, Dragons and Space Shuttles, Rebirth of the Night, Divine Journey 2, Enigmatica 2 / 2: Expert, All the Mods 3, and Project Ozone 3.

Found once generated (also from before installing, where the mod keeps a record): Ice and Fire: RotN Edition 2.1.0, Recurrent Complex (1.4.8.2–1.4.8.7), Battle Towers, Astral Sorcery (1.10.21–1.10.27), the Erebus, Vampirism, Thaumcraft, Defiled Lands, NetherEx, Lands of Icaria, the Betweenlands, Ruins and others.

</details>

<details>
<summary><strong>Minecraft 1.7.10 — Supported mods (click to expand)</strong></summary>

Found in unexplored areas too:

- **Exact**:
  - Vanilla (Villages, Temples, Strongholds, Nether Fortresses, Mineshafts) and any modded `MapGenStructure` (including Galacticraft Moon Villages and Hardcore Ender Expansion End islands/towers)
  - Modded village pieces via `VillagerRegistry` (Tinkers' Construct, Thaumcraft 4, Railcraft, Forestry, Witchery, Immersive Engineering, BuildCraft, etc.)
  - The Twilight Forest: all 16 major landmarks via exact `TFFeature` grid lookup (2.3.8, 2.4.3)
  - Et Futurum Requiem: Ocean Monuments (2.6.2, 2.6.66-GTNH)
  - Galacticraft: Moon, Mars and addon planet boss dungeons
  - Tinkers' Construct: floating slime islands (1.8.7, 1.8.8 build988/build991, 1.14.124-GTNH)
  - Doomlike Dungeons: 1.11.0.1
- **Predicted**:
  - Et Futurum Requiem: Amethyst Geodes (2.6.2, 2.6.66-GTNH)
  - Roguelike Dungeons: 1.5.0b, 1.6.6-GTNH, 1.7.0-GTNH, and Continuation 1.5.5
  - Applied Energistics 2 (GTNH branch): Meteorites (rv3-beta-1104-GTNH)

Audited and tested against the versions shipped in FTB Infinity Evolved, GT New Horizons, Project Ozone 2: Reloaded, Agrarian Skies 2, SkyFactory 2.5, Regrowth, Space Astronomy, Direwolf20, Divine Journey, Crackpack, and others.

Found once generated (also from before installing, where the mod keeps a record): Applied Energistics 2 (reads `AE2/spawndata` directly for rv3-beta-6 / GTNH), Battle Towers, Recurrent Complex (0.9.7.1.x), Ruins (15.4, reads named templates), Ancient Warfare 2 (2.4.115), Thaumcraft 4, Witchery, Chocolate Quest, the Aether II, the Erebus, DivineRPG, and other `IWorldGenerator` / `WorldGenerator` mods.

</details>

Other versions of predicted mods are still predicted; if a version decides differently from the tested one (checked via bytecode logic fingerprints), its results are automatically marked reliability *unknown*.

## Search modes

By default, positions rated *exact*, *high* or *medium* are handed out directly, while *low*, *very low* and *unknown* ones are only found where they already generated, so **no search ever generates chunks**. Players can choose otherwise for each search (`/locate structure <name> predict|confirm|generated`, or the Structure Compass's mode button), including *confirming* predictions by generating the chunks they're decided in before pointing anyone there. Server owners can change the default per tier, and can limit the choice to operators or turn it off.

## Commands

```
/locate <structure>
/locate structure <structure> [default|predict|confirm|generated]
/locate biome <biome>
/locate poi nether_portal | spawner [mob] | loot_chest [loot table / category] | bee_nest | beehive
/retrolocate structure list [filter] [dimension]
/retrolocate biome list [filter] [dimension]
```

*(On 1.7.10, `bee_nest` and `beehive` are omitted.)*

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
- **Retro Loot Compass: Gilded**: point at the nearest loot chest you haven't opened (standalone on 1.12.2; uses this mod's worldgen loot index on 1.7.10).

## Requirements

### Minecraft 1.12.2

- Forge 14.23.5.2847 or later
- Any Mixin 0.8+ loader — for a plain Forge setup, install [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)
- Since **1.2.1**, no MixinExtras or MixinBooter-specific interfaces are required, so it works out of the box with whatever Mixin loader a modpack already ships:
  - **MixinBooter** (from legacy 5.0 in MC Eternal through current 10.x / 11.x / 12.x)
  - **[FermiumBooter](https://www.curseforge.com/minecraft/mc-mods/fermiumbooter)** (e.g. RLCraft Dregora) — detected automatically, no bridge mod needed
  - **[MixinBootstrap](https://www.curseforge.com/minecraft/mc-mods/mixinbootstrap) + [MixinCompat](https://modrinth.com/mod/mixincompat)** (e.g. RLCraft) — works alongside Phosphor without replacing the pack's Mixin stack

### Minecraft 1.7.10

- Forge 10.13.4.1614 or later
- [UniMixins](https://github.com/LegacyModdingMC/UniMixins) (tested with 0.1.22 and 0.3.1)

## For developers

`RetroLocaterAPI` lets other mods register their structures, record them, and locate structures and biomes the same way `/locate` does—including position-exclusion predicates (`locateStructure`, `locateStructureConfirmed`, `structureMatchRadius`) for skipping already-visited structures to locate the next nearest instance.

## License and source

**All Rights Reserved** — free modpacks, resource/language packs, config tweaks, and integration via `RetroLocaterAPI` are permitted without asking; re-uploading or distributing modified builds is not permitted. Source, full documentation and issue tracker on [GitHub](https://github.com/U15383319/RetroLocator).
