# Changelog

## [1.0.0]

### Added
- Initial Minecraft 1.7.10 release (requires UniMixins)
- `/locate <structure>` and `/locate structure <structure> [default|predict|confirm|generated]`:
  - Exact seed/grid replay for vanilla structures (villages, temples, strongholds, nether fortresses, mineshafts) and modded `MapGenStructure` generators (including Galacticraft Moon Villages and Hardcore Ender Expansion End islands/towers)
  - Deterministic modded village piece replay via `VillagerRegistry`
  - Exact deterministic locators for The Twilight Forest (all 16 landmarks), Et Futurum Requiem (Ocean Monuments), Galacticraft (Moon/Mars/addon planet boss dungeons), Tinkers' Construct (floating slime islands), and Doomlike Dungeons
  - Seed-based predictions with bytecode logic fingerprinting and reliability tiers for Et Futurum Requiem (Amethyst Geodes), Roguelike Dungeons (1.5.0b, 1.6.6/1.7.0-GTNH, Continuation 1.5.5), and Applied Energistics 2 GTNH (Meteorites), plus on-demand chunk confirmation (`confirm` mode)
  - Direct save-data reading (including structures generated before installing) for Applied Energistics 2 (`AE2/spawndata`), Battle Towers, Recurrent Complex, Ruins, and Ancient Warfare 2
  - Automatic worldgen capture via ASM + Mixin for other `IWorldGenerator` / `WorldGenerator` mods (Thaumcraft 4, Witchery, Chocolate Quest, The Aether II, The Erebus, DivineRPG, etc.), with built-in noise filters
- `/locate biome <biome>` and `/retrolocate biome list`:
  - Quarter-resolution seed-based biome locating across unexplored chunks and modded dimensions, with connected-region visited exclusion support for companion compasses
  - Built-in 1.7.10 biome dimension mapping (vanilla, Twilight Forest, Erebus, Betweenlands, Aether II & Aether Legacy, Atum, Tropicraft, Thaumcraft 4, AbyssalCraft, DivineRPG, Nevermine/AoA, Biomes O' Plenty including Nether/End and RWG/RTG/ATG world types, Et Futurum Requiem, Hardcore Ender Expansion, BuildCraft, AE2, Aroma1997, Runic Dungeons, Thaumic Horizons, GT++ Toxic Everglades, Galacticraft & space addons)
  - Optional `config/retrolocater_biome_homes.json` override file layered on top of the built-in table (reloaded when entering a world)
- `/locate poi nether_portal | spawner [mob] | loot_chest [category]`:
  - Tracks newly generated worldgen loot chests and chest minecarts (`ChestGenHooks` / `WeightedRandomChestContent` + fallback scan) and clears entries when opened or broken
- `/retrolocate structure list|predictions|verify` diagnostic commands and `RetroLocaterAPI` for companion mods
