# Changelog

## [1.0.0]

### Added
- `/locate` falls back to modded structures when vanilla finds nothing
- Discovery of MapGenStructure-based structures, also after a restart (constructor tracking, chunk generator scan, remembered classes per dimension); the chunk generator is asked again with the structure's own name first
- Recording of template-based structures as they generate
- Recording of structures placed by IWorldGenerators, Forge terrain event listeners and mod WorldGenerator subclasses (coremod transformer), named after the innermost class that placed them
- Tab completion for modded structure ids, `*` wildcards, matching on any tail of the id's path
- `largeStructureBlocks`, `forcedGenerators` and `logCandidates` options
- `RetroLocaterAPI` for registering locators, structure sources and recording structures, and for querying: `listStructures` and `locateStructure`
- Recurrent Complex compat: locate its structures by name from its own generation record, decorations hidden by default
- `/locate structure <name>` and `/locate biome <name>` like later versions; `/locate <name>` keeps working. Biomes are found from the seed through the dimension's BiomeProvider, modded biomes and dimensions included, unexplored areas included, within `biomes.searchRadius`
- Locate messages suggest a teleport when clicked
- Queries without a ':' only match names, not the mod id
- Structure generators get their world before /locate asks them, fixing vanilla's nether fortress throwing right after a restart
- `/retrolocate structure list [filter] [dimension]` lists the structure ids /locate can answer and where each comes from, for the server console
- `/retrolocate biome list [filter] [dimension]` lists the biomes found within `biomes.listRadius` around you, nearest first
- MapGenStructures that wrap another one (Recurrent Complex's hooks around vanilla structures) are attributed to the wrapped generator's mod
- Default `disabledStructures`: Twilight Forest's `no_feature` placeholder
- Generator and structure filters remember their results instead of matching regexes on every generation step
- Seed-based prediction, so these are found in unexplored areas too: Tinkers' Construct slime and magma islands; Ice and Fire dragon caves and roosts, gorgon temples, siren islands, cyclops and hydra caves, pixie villages, myrmex hives and mausoleums; Quark pirate ships, archaeologist houses, nether fossils and underground biomes (each kind also on its own); Mowzie's Mobs Wroughtnaut chambers and Barakoa villages; Roguelike Dungeons. Validated against recorded structures on fresh worlds
- `predictStructures` and `disabledPredictions` options; predictions that are right but mostly ruled out by the terrain (archaeologist houses, nether fossils, Wroughtnaut chambers, magma islands) are off by default
- A quarter-resolution biome pass skips chunks where a predicted structure's biome can't be, so searching far for a rare one stays fast
- Generators with a prediction count every block they place and are recorded whatever their density (sprawling villages, caves dug into the ground)
- `IStructureLocator#canGenerateIn`: predicted structures are only listed and searched for in dimensions where the mod's config and the biomes let them generate
- Reliability tiers (high, medium, low, unknown) for every predicted structure, from testing: shown in `/locate`'s note, `/retrolocate structure list` and through `RetroLocaterAPI.predictionReliability` and `StructureEntry#getReliability`; predictions for a mod version other than the tested one keep working but show as unknown
- `/retrolocate structure predictions <id> [count] [dimension]` lists the nearest predictions and whether they turned out to be there
- Predictions for the forks RLCraft ships: I&F RLCraft Edition 2.2.9 (its own generation order, lightning dragon roosts and caves, dragon biomes from its config) and Roguelike Dungeons Fnar's Edition 2.4.6; the matching predictor is picked for the loaded version
- Structures of supported mods are recorded in full whenever the mod is loaded, also when predictions are off or the version isn't supported
- A version other than the tested one keeps its reliability when the methods a prediction replays decide exactly as before (compared by a fingerprint of their instructions); the note then says the version differs but the logic is the same
- Default `disabledPredictions` also lists the RLCraft edition's gorgon temples, which its terrain check almost never lets generate
- Optional confirming by generating (`confirmMode`: `OFF`, `CONFIGURED` for the reliabilities in `confirmReliabilities`, or `PLAYER_CHOICE` where each search picks prediction only, the server setting or confirm all, through `/locate structure <name> [predict|default|confirm]`; `confirmChoiceOperatorsOnly` limits the choice to operators): before handing out a prediction, generate the chunks it is decided in (the anchor and its east, south and south-east neighbours, or the whole square around it for structures that wait for their neighbours), a few per tick, and move on to the next prediction while the structure doesn't appear; `RetroLocaterAPI.locateStructureConfirmed` does the same for other mods
- Chunks populated while installed are remembered, and predictions there without a recorded structure are skipped
- `/retrolocate structure verify <id> [radius] [dimension]` compares predictions with recorded structures
- `/locate` marks results that are only predicted, in the player's language; `RetroLocaterAPI.predictionStatus` tells whether a position is unconfirmed, confirmed or contradicted
- Default `disabledGenerators`: Quark speleothems and Ice and Fire roost boulders; disabled generators also hide their existing records
- Default `forcedGenerators`: Tinkers' Construct slime and magma islands, Quark underground biomes
- Lycanites Mobs dungeons located by kind (`lycanitesmobs:<dungeon>`) from the dungeons Lycanites plans ahead and saves, exactly and also where nothing has generated yet
- Pieces other mods add to vanilla villages (e.g. `waystones:village_waystone`) located by working out village layouts from the seed as MapGenStructure would, exactly and also in villages that haven't generated
- Electroblob's Wizardry 4.3: predictions for wizard towers, obelisks, shrines and library ruins (underground libraries off by default), tested and rated, plus Wizardry's own record of the structures it generated
- Battle Towers and Astral Sorcery located from the mods' own records (Astral by kind), including structures from before Retro Locater was installed; where they go depends on exploration order, so they aren't predicted
- `lycanitesMobs`, `wizardry`, `battleTowers`, `astralSorcery` and `villagePieces` options
- `IStructureSource#findsUnexplored` for sources that know structures before their chunks generate
- Generators with a prediction are recorded whatever their size too (small Wizardry obelisks and shrines were missed)
- Modded MapGenStructures are located by replaying how they generate (the random seeded as MapGenBase does, canSpawnStructureAtCoords, a sizeable start) instead of trusting their own getNearestStructurePos: fixes the Aether's dungeons (a different answer every time) and AbyssalCraft's Dreadlands mineshafts and Omothol (never found); checked chunk by chunk against what generated for vanilla, Twilight Forest, the Aether, Atum, AbyssalCraft and Better Mineshafts
- Vanilla mineshafts too: 1.12's own search seeds with the wrong formula, so /locate Mineshaft pointed at chunks without one (also fixes mods that keep that search, such as YUNG's Better Mineshafts)
- MapGen structures whose name already has a namespace (Atum's `atum:pyramid`) no longer get a second one
- Default `disabledGenerators` also lists decorations from the Aether, Atum, the Betweenlands and AbyssalCraft
