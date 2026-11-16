# Changelog

## [1.0.0]

### Added
- `/locate` finds structures added by other mods, falling back to them when vanilla finds nothing; also `/locate structure <name> [default|predict|confirm|generated]`, `/locate biome <name>` and `/locate poi <type>` like later versions. Names can be a full id, any tail of the id's path, or a pattern with `*`; tab completion lists every structure id known in the dimension. Results suggest a teleport when clicked
- Modded structures are found three ways:
  - **MapGen structures** (vanilla-style, like the Twilight Forest's, the Aether's or Atum's): located by replaying how they generate, so also in unexplored areas, and more reliably than the mods' own search (the Aether's dungeons, AbyssalCraft's Dreadlands mineshafts and Omothol were never found or found wrongly before; vanilla's mineshafts too)
  - **Recorded as they generate**: template structures, IWorldGenerators, Forge terrain events and mod WorldGenerators are recorded with their real bounds, named after the class that placed them; decorations (trees, rocks, plants...) are told apart by size and density and ignored, with defaults for the mods tested
  - **Predicted from the seed**, so also in unexplored areas, by replaying the mod's own placement rules: Ice and Fire (1.7.1, 1.9.1 and the RLCraft edition, 2.0.9 and 2.2.9), Tinkers' Construct islands, Quark's pirate ships, archaeologist houses, nether fossils and underground biomes, Mowzie's Mobs, Roguelike Dungeons (and Fnar's edition, both its older 2.4.4 placement and 2.4.6's), Electroblob's Wizardry, Doomlike Dungeons, the Aurorian's dungeons and Advent of Ascension's structures in all its dimensions
- Read from other mods' own records and plans, including what generated before Retro Locator Almanac was installed: Recurrent Complex, Lycanites Mobs dungeons, Electroblob's Wizardry, Battle Towers, Astral Sorcery, Chocolate Quest Repoured (also its planned dungeons) and pieces mods add to vanilla villages (e.g. `waystones:village_waystone`)
- Every structure found from the seed has a reliability tier from testing: exact, high, medium, low, very low or unknown. Another version of a mod keeps the tier when the methods a prediction replays decide the same way (compared by a fingerprint of their logic, or read and found the same, as for Quark: RotN Edition's underground biomes), otherwise it shows as unknown
- Search modes, by tier: hand the prediction out, confirm it by generating the chunks it is decided in (trying the next one if the structure isn't there), or only find what already generated (`compat.searchByReliability`). By default exact, high and medium predictions are handed out and the rest only found where they generated, so no search generates anything. With `compat.playerChoice`, players choose for each search
- `/locate` marks results that are only predicted, with their reliability, in the player's language, and says when a search left a tier's predictions out
- Predictions are checked against what really generated: once their area has generated while installed, ones that didn't appear are skipped and ones that did point at the real structure
- Biomes are found from the seed, modded biomes and dimensions included; each dimension knows which of vanilla's and popular mods' biomes it can have, and which biomes never generate or can't be located
- Points of interest: nether portals, spawners (by mob), unopened loot containers (by loot table; with Lootr, unopened by the player asking) and, with Future MC, bee nests and beehives, indexed as blocks change and chunks load
- Console commands: `/retrolocate structure list`, `/retrolocate biome list`, and `/retrolocate structure predictions` and `verify` to check predictions against a world
- `RetroLocaterAPI` for other mods: register locators and structure sources, record structures, list and locate structures and biomes (also with the search modes), and ask how sure a result is
- Searches stay fast in large, well explored worlds, and the per-chunk answers they keep are capped in memory
- English and Chinese messages
