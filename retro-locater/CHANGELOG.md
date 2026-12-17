# Changelog

## [1.2.1]

### Changed
- Lowered Mixin requirement to `0.8` and replaced the single MixinExtras `@WrapOperation` in `MixinGameRegistry` with standard Mixin `@Redirect`, removing the hard dependency on MixinExtras and Mixin 0.8.5+
- Removed the hard `zone.rong.mixinbooter.IEarlyMixinLoader` interface dependency from `RetroLocaterLoadingPlugin`; early mixin registration now auto-detects FermiumBooter (`FermiumRegistryAPI`), MixinBooter (4.2–12.x), and MixinBootstrap + MixinCompat so older modpacks (such as MC Eternal, RLCraft, and RLCraft Dregora) work with their stock Mixin loaders without upgrading MixinBooter or breaking unpatched Phosphor
- Added default `worldGenerators.disabledGenerators` filters for non-structure worldgen noise found in RLCraft, RLCraft Dregora, MC Eternal, and Enigmatica 2: Expert (Dynamic Trees, YUNG's Law, TAIGA ores, Quark nether obsidian spikes, CoralReef reefs/rocks, Biomes O' Plenty decorators, Snow! Real Magic! snow layers, Charm village decorations, Chisel stone veins, Forestry tree decorator, Ghost's Explosives ores, BetterNether biome event features) as well as catch-all generators superseded by their template names (Mystical World, Dungeon Tactics, Illagers+, Bewitchment)
- Hid RLTweaker's wrappers (`rltweaker:RecurrentHandler*`, `rltweaker:BattleTowersHandler*`) when Recurrent Complex / Battle Towers compat is active, and hid the duplicate `iceandfire:gorgon_temple` template under Ice and Fire 1.9.1 (where `WorldGenGorgonTemple` is used)
- Added optional `config/retrolocater_biome_homes.json` override file (layered on top of the built-in biome dimension table and reloaded when entering a world) so players and modpack authors can map extra mod biomes or hide/override built-in entries without replacing updates
- Added default noise filters, template deduplication, known-structure recording, and biome dimension mappings for popular 1.12.2 backport mods: Future Decoration (`fd` deepslate/ores/geodes/plants + deduplicated Lush Cave), Cherry On (`suikecherry` trees/petals/duplicate templates + Ocean Ruins, Trail Ruins, Desert Well, Desert Pyramid Treasure Room & Cherry Grove biome), Unseen's Nether Backport (`nb` ores/trees/basalt pillars/fossils/terrain/strider markers/duplicate templates + Bastion Remnant, Ruined Portals & Nether biomes), Deeper Depths ores & Ancient City support, Oceanic Expanse warm-ocean corals/rocks/tide pools/shell sand, and Future MC non-structure worldgen

## [1.2.0]

### Added
- `RetroLocaterAPI.locateStructure` and `RetroLocaterAPI.locateStructureConfirmed` overloads that accept a position exclusion predicate, letting callers such as compasses skip already-visited structures and locate the next nearest instance across vanilla MapGen structures (villages, temples, monuments, mansions, strongholds, nether fortresses, end cities, mineshafts), replayed modded MapGen structures, seed-based predictions, recorded structures, mod record sources, village pieces, Chocolate Quest Repoured plans, and non-replayable modded chunk generators
- `RetroLocaterAPI.structureMatchRadius` so callers match excluded positions using each structure's own predicted-to-recorded tolerance
- `RetroLocaterAPI.locateBiome` overload that accepts previously visited biome seeds, a minimum horizontal spacing, and a bounded connected-region flood-fill radius so callers such as biome compasses skip entire visited biome patches and jump straight to the next distinct patch
- Deeper Depths 1.1.2a: trial chambers are predicted exactly (a grid from the seed, kept outside oceans), asking the mod's own placement check
- Raids Backport 1.1.5b: pillager outposts are predicted (high, depends on how the area is explored: a village counts only while it hasn't generated, so an outpost can only come where none was predicted, never be missing where one was), and read from the list of outposts the mod keeps, which covers outposts from before installing (`compat.raidsOutposts`)
- Oceanic Expanse 1.2.3: shipwrecks are predicted (high), replaying its roll with Forge's random for each ocean chunk
- Ice and Fire: RotN Edition 1.9.1-1.2.1 (Rebirth of the Night) keeps 1.9.1's tiers: read and found to place structures as 1.9.1 does but for pixie villages, whose biomes come from its config list, now followed
- Ice and Fire: RotN Edition 2.1.0 is recognised: its rewritten generator matches none of the predicted versions, so it is no longer mistaken for 1.9.1 and its structures are found once generated. Its dragon roosts, built through its own overload of `generate`, are recorded too, and with its structure locator on, the structures it keeps are read as well, including ones from before installing (`compat.iceAndFireRotN`)
- Fish's Undead Rising 1.6.2: desert tombs are predicted (high); 1.3.2 to 1.4.2 (Rebirth of the Night, MC Eternal, Dregora) were read and found to place them alike. Small cemeteries are predicted (medium) where they are built, in 1.3.2 to 1.4.2: later versions check the wrong block before building and never build them
- Into The Maelstrom 0.4.4 and TofuCraftReload 0.1.0.9: tested; their fortresses, strongholds, mineshafts, ruins, temples, castles and villages are found in unexplored areas, like other vanilla-style structures
- Deeper Depths' geodes and Oceanic Expanse's icebergs, coquina outcrops and shipwreck templates, Into The Maelstrom's ore veins, bare cliff ledges and Crimson Kingdom tiles, and Fish's Undead Rising's generator as a whole (its desert tombs are recorded by their template) are not recorded by default (`worldGenerators.disabledGenerators`)

### Fixed
- `/locate biome`'s messages for an unknown biome and for one not found within the radius are in the player's language, like the rest of `/locate`

## [1.1.0]

Support for the older mod versions popular modpacks ship (see `docs/modpacks.md` for which pack uses which version), each tested on its own.

### Added
- Ice and Fire 1.7.1 (RLCraft 2.9.3) is predicted: it was taken for the RLCraft edition, whose predictions then failed to register. Its own chain is replayed, the gorgon temple's roll judged by the biome at the chunk centre; siren islands, pixie villages, dragon caves and ice roosts rate high, fire roosts and myrmex hives medium
- Ice and Fire: RLCraft Edition 2.0.9 (RLCraft Dregora) is predicted: it has no mausoleums, which made every Ice and Fire prediction fail to register, and rolls the wandering cyclops differently. With no "far from the last one" checks, most of its structures rate higher than in 2.2.9
- Roguelike Dungeons – Fnar's Edition 2.4.4 (RLCraft, RAD, MC Eternal): spots from Forge's chunk random, under water too, and none where the mod's own settings have no kind of dungeon for the spot; rated high
- Mowzie's Mobs 1.5.6 and Doomlike Dungeons 1.13.2 (Dungeons, Dragons and Space Shuttles), which failed to register: the older config layout, and the chamber reading the Barakoa's dimensions and the Frostmaw's chance, are replayed as written
- The Aurorian's May 2021 release (MC Eternal): the same code under other names, predicted and recorded under its own generator names; the Structure Compass names them
- Quark: RotN Edition's underground biomes (Rebirth of the Night, Divine Journey 2) keep their tier: their code was read and found to place them as r1.6-179 does

### Changed
- Players choose how each search treats predictions by default (`compat.playerChoice` is now on), so the Structure Compass's mode button and `/locate structure <name> predict|confirm|generated` work without editing the config; searches still go as the server is set up until a player chooses otherwise. Config files written by 1.0.0 keep the value they have
- Versions read and found to decide the same way as the tested one, though their fingerprint differs, keep the rated tier too

## [1.0.0]

### Added
- `/locate` finds structures added by other mods, falling back to them when vanilla finds nothing; also `/locate structure <name> [default|predict|confirm|generated]`, `/locate biome <name>` and `/locate poi <type>` like later versions. Names can be a full id, any tail of the id's path, or a pattern with `*`; tab completion lists every structure id known in the dimension. Results suggest a teleport when clicked
- Modded structures are found three ways:
  - **MapGen structures** (vanilla-style, like the Twilight Forest's, the Aether's or Atum's): located by replaying how they generate, so also in unexplored areas, and more reliably than the mods' own search (the Aether's dungeons, AbyssalCraft's Dreadlands mineshafts and Omothol were never found or found wrongly before; vanilla's mineshafts too)
  - **Recorded as they generate**: template structures, IWorldGenerators, Forge terrain events and mod WorldGenerators are recorded with their real bounds, named after the class that placed them; decorations (trees, rocks, plants...) are told apart by size and density and ignored, with defaults for the mods tested
  - **Predicted from the seed**, so also in unexplored areas, by replaying the mod's own placement rules: Ice and Fire (1.9.1 and the RLCraft edition), Tinkers' Construct islands, Quark's pirate ships, archaeologist houses, nether fossils and underground biomes, Mowzie's Mobs, Roguelike Dungeons (and Fnar's edition), Electroblob's Wizardry, Doomlike Dungeons, the Aurorian's dungeons and Advent of Ascension's structures in all its dimensions
- Read from other mods' own records and plans, including what generated before Retro Locator Almanac was installed: Recurrent Complex, Lycanites Mobs dungeons, Electroblob's Wizardry, Battle Towers, Astral Sorcery, Chocolate Quest Repoured (also its planned dungeons) and pieces mods add to vanilla villages (e.g. `waystones:village_waystone`)
- Every structure found from the seed has a reliability tier from testing: exact, high, medium, low, very low or unknown. Another version of a mod keeps the tier when the methods a prediction replays decide the same way (compared by a fingerprint of their logic), otherwise it shows as unknown
- Search modes, by tier: hand the prediction out, confirm it by generating the chunks it is decided in (trying the next one if the structure isn't there), or only find what already generated (`compat.searchByReliability`). By default exact, high and medium predictions are handed out and the rest only found where they generated, so no search generates anything. With `compat.playerChoice`, players choose for each search
- `/locate` marks results that are only predicted, with their reliability, in the player's language, and says when a search left a tier's predictions out
- Predictions are checked against what really generated: once their area has generated while installed, ones that didn't appear are skipped and ones that did point at the real structure
- Biomes are found from the seed, modded biomes and dimensions included; each dimension knows which of vanilla's and popular mods' biomes it can have, and which biomes never generate or can't be located
- Points of interest: nether portals, spawners (by mob), unopened loot containers (by loot table; with Lootr, unopened by the player asking) and, with Future MC, bee nests and beehives, indexed as blocks change and chunks load
- Console commands: `/retrolocate structure list`, `/retrolocate biome list`, and `/retrolocate structure predictions` and `verify` to check predictions against a world
- `RetroLocaterAPI` for other mods: register locators and structure sources, record structures, list and locate structures and biomes (also with the search modes), and ask how sure a result is
- Searches stay fast in large, well explored worlds, and the per-chunk answers they keep are capped in memory
- English and Chinese messages
