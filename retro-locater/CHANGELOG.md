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
- Seed-based prediction of Tinkers' Construct slime islands and Ice and Fire fire/ice dragon caves, so they are found in unexplored areas too; validated against recorded structures on fresh worlds
- Chunks populated while installed are remembered, and predictions there without a recorded structure are skipped
- `/retrolocate structure verify <id> [radius]` compares predictions with recorded structures
- `/locate` marks results that are only predicted, in the player's language; `RetroLocaterAPI.predictionStatus` tells whether a position is unconfirmed, confirmed or contradicted
- Default `disabledGenerators`: Quark speleothems and Ice and Fire roost boulders; disabled generators also hide their existing records
