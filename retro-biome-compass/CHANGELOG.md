# Changelog

## [1.0.1]

### Added
- English and Chinese names for backport mod biomes: Cherry On (Cherry Grove) and Unseen's Nether Backport (Crimson Forest, Warped Forest, Soul Sand Valley, Basalt Deltas)

### Changed
- Renamed display name to **Retro Biome Compass: Verdant** (mod id `retrobiomecompass` is unchanged)
- Included the Minecraft version (`1.12.2`) in the built jar filename (`retrobiomecompass-1.12.2-1.0.1.jar`)

## [1.0.0]

### Added
- Biome Compass item: right-click to choose a biome, the needle points to the nearest place with it, found from the seed by Retro Locator Almanac's /locate biome, unexplored areas and modded biomes included, within its `biomes.searchRadius`
- Visited biome history and "next biome" locating (requires Retro Locator Almanac 1.2.0):
  - Remembered per player and dimension in world data, surviving deaths, restarts and crafting a new compass
  - Entering the target biome within `history.visitRadius` (default 64 blocks), stepping directly onto the target spot, or teleporting to it automatically marks it visited
  - Shift-right-click the compass (or select its current target in the screen and press Next) to actively skip the current patch and locate the next distinct patch of that biome, skipping the entire connected biome region (bounded by `history.maxRegionRadius`, default 2048 blocks) plus at least `history.minSpacing` (default 256 blocks) so thin dividers like rivers don't immediately re-match the same area
  - Toggle "Skip Visited" per compass and reset history (per biome when selected, or for the whole dimension when nothing is selected or holding Shift) directly in the compass screen, with visited counts shown on each row
  - Clicking Teleport on an unvisited current target teleports directly to it instead of skipping it; once visited, Teleport advances to the next unvisited patch
  - Clear feedback when no more unvisited patches remain in range, plus `history.enabled`, `history.visitRadius`, `history.minSpacing`, `history.maxRegionRadius`, `history.maxEntriesPerBiome` and `history.autoResetWhenExhausted` server config options
- Biome list with search (by name, the biome's own English name, registry name or mod; remembers the last query while staying in the same world and dimension, selects it on reopen so typing replaces it immediately, and clears it on right-click or if it matches nothing), sorting by name or mod (remembered in `client.sortByMod`), each row showing the biome's mod and climate (cut short with "..." when too long, whole when hovered); with advanced tooltips (F3+H) also its registry name
- Each dimension lists the biomes Retro Locator Almanac places there: single-biome dimensions only theirs, vanilla's and popular mods' biomes only in their own dimension (the Twilight Forest lists only its own, the overworld lists Biomes O' Plenty's only in its world type); `biomeBlacklist` hides biomes from the list and the search
- Target, coordinates and distance in the tooltip and in the top left corner while held (`client.showHud`; `client.hudSide` and `client.hudLineOffset` move them to the top right or lower down)
- Teleport button for players allowed to use /tp, to the selected biome (located first) or with none selected to the compass's target, landing on the surface or, without a sky, in the highest air pocket below the roof
- Chinese names for vanilla biomes and the popular mods' biomes Retro Locator Almanac places in their dimensions, the mods' own translations where they have one (`biome.<registry name>` lang keys, which resource packs can add for other biomes); other biomes show their own name with missing spaces put back
- Recipe after Nature's Compass, with leaves instead of logs so the two don't clash
- Biomes listed only because it isn't known which dimension they belong to are marked "Dimension unconfirmed" in yellow; biomes that never generate "Doesn't generate", and underground ones a search can't find "Can't be located", in red; after the mod name, like the Structure Compass's reliability
- Its own 32 needle frames, shaped like vanilla's compass: a leafy casing with a sapling sprouting at each corner like its recipe, a dial the colour of soil and a fresh-leaf needle
- The list is translucent, dimmed like behind an inventory, so the world stays in view while choosing
