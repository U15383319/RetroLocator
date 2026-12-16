# Retro Biome Compass: Verdant

**A compass that points to the nearest biome of your choice, modded biomes and unexplored areas included — for Minecraft 1.12.2 and 1.7.10.**

Right-click to open a list of the biomes your dimension can have, pick one, and the needle points to the nearest place with it. Biomes are worked out from the world seed by [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac), so nothing needs to be explored or generated first.

## Features

- **Biome list per dimension**: only the biomes that belong there for vanilla and popular mods (Biomes O' Plenty, the Twilight Forest, the Betweenlands, Atum, the Aether, AbyssalCraft, BetterNether, Traverse, Thaumcraft, Advent of Ascension, Tropicraft, the Aurorian, the Erebus and more)
- Each row shows the biome's **mod and climate**; biomes that never generate or can't be located are marked, and so are biomes of mods whose dimension isn't known
- **Search** by name, original English name, registry name or mod (remembers your last query in the same dimension, right-click to clear); sort by name or mod
- **Next biome & visited history**: automatically records biome patches you enter or teleport to per player and dimension; **shift-right-click** (or click **Next** on the current target) skips the entire connected biome region and points to the next distinct patch. Toggle **Skip Visited** or **Reset** history right in the compass screen
- **Coordinates and distance** in the top-left (or top-right) corner while held, and in the tooltip
- **Teleport button** for players allowed to use `/tp`
- Chinese names for vanilla's and the supported mods' biomes
- **Translucent list**, so you keep an eye on the world while choosing
- Its own textures, in the colours of its recipe

## Configuration

Client options in `config/retrobiomecompass.cfg`: `client.showHud` (the target and distance in a top corner) and `client.hudSide` / `client.hudLineOffset` (which top corner they show in, and how many lines down).

Server options: `biomeBlacklist`, plus `history.*` (`enabled`, `visitRadius`, `minSpacing`, `maxRegionRadius`, `maxEntriesPerBiome`, `autoResetWhenExhausted`) to tune visited-patch tracking and connected-region skipping.

## Recipe

A compass in the middle, saplings in the corners and leaves on the sides (any kind). Like Nature's Compass, with leaves instead of logs, so both can be installed together.

## Requirements

- **Minecraft 1.12.2**: [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac) (1.2.0 or later; 1.2.1+ works directly with MixinBooter, FermiumBooter, or MixinBootstrap without replacing a pack's Mixin loader)
- **Minecraft 1.7.10**: [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac) and [UniMixins](https://github.com/LegacyModdingMC/UniMixins)
- Install on both client and server

## License and source

**All Rights Reserved** — free modpacks, resource/language packs, and config/recipe tweaks are permitted without asking; re-uploading or distributing modified builds is not permitted. Source and issue tracker on [GitHub](https://github.com/U15383319/RetroLocator).
