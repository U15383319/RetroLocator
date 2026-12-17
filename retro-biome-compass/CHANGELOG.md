# Changelog

## [1.0.0]

### Added
- Initial Minecraft 1.7.10 release (requires Retro Locator Almanac and UniMixins)
- **Retro Biome Compass: Verdant** item crafted from a compass surrounded by ore-dictionary saplings (`treeSapling`) in the corners and leaves (`treeLeaves`) on the sides, with 32 animated needle frames
- Searchable translucent biome picker filtered per dimension, showing mod name, climate, dimension status, and visited counts, with English and Chinese names for vanilla 1.7.10 biomes and popular 1.7.10 mods
- Visited biome history and "Next biome" locating (shift-right-click or press Next) with connected-region flood-fill skipping, Skip Visited toggle, and per-biome / per-dimension Reset
- Target HUD overlay (`client.showHud`, `client.hudSide`, `client.hudLineOffset`), tooltip coordinates/distance, operator Teleport button, and `biomeBlacklist` / `history.*` server configuration
