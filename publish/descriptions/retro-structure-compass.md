# Retro Structure Compass: Weathered

**A compass that points to the nearest structure of your choice, modded structures included — for Minecraft 1.12.2 and 1.7.10.**

Right-click to open a list of every structure that can be found in your dimension, pick one, and the needle points to the nearest one. The finding is done by [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac), so the compass knows everything `/locate` knows: vanilla's structures and those of popular mods across 1.12.2 and 1.7.10 (Twilight Forest, Ice and Fire, Chocolate Quest, Galacticraft, Et Futurum Requiem, Roguelike & Doomlike Dungeons, Quark, Advent of Ascension and many more), often in unexplored areas too.

## Features

- **Searchable list** of every structure in your dimension, sorted by name or mod, with readable names (English and Chinese), visited counts, and a note on each: *exact*, its *reliability* for predicted ones, or *explored areas only*
- **Visited history & "Next structure"**: remembers structures you have arrived at (or actively skipped) per player and dimension, surviving deaths, restarts and crafting a new compass. Shift-right-click the compass—or press **Next** on its current target in the screen—to skip ahead to the next nearest instance without looping back to ones you already looted. Includes a **Skip Visited** toggle and per-structure / per-dimension **Reset** directly in the screen
- **Coordinates and distance** in the top-left (or top-right) corner while held, and in the tooltip
- **Waypoint on the map**: the target of each compass you carry shows on JourneyMap 5.x (1.12.2 & 1.7.10) or Xaero's Minimap 26.2.0+ / Xaero's World Map (1.12.2), and follows the compass to its next target
- **Honest about predictions**: positions worked out from the seed say they haven't generated yet and how reliable they are; once the area generates, the compass switches to where the structure really is (and only then counts arrival as visited), or moves on to the next one by itself
- **Teleport button** for players allowed to use `/tp`, landing safely on the surface (or below the nether's roof)—teleports directly to an unvisited current target, or advances to the next one once visited
- **Search modes**: predict, confirm by generating first, or only what already generated (server owners can limit the choice to operators or turn it off)
- **Translucent list**, so you keep an eye on the world while choosing
- Its own textures, in the colours of its recipe

## Configuration

Options in `config/retrostructurecompass.cfg`:

- **Client**: `client.showHud` (the target and distance in a top corner), `client.hudSide` / `client.hudLineOffset` (which top corner they show in, and how many lines down), `client.sortByMod` and `client.mapWaypoints` (the waypoint on the map)
- **Server (`history`)**: `history.enabled` (enable visited history and skipping), `history.visitRadius` (horizontal arrival distance in blocks, 64 by default), `history.maxEntriesPerStructure` (cap per structure per player per dimension, 128 by default) and `history.autoResetWhenExhausted` (automatically clear and wrap around when no more unvisited instances remain in range)

## Recipe

A compass surrounded by four mossy stone bricks (above, below, left and right).

## Requirements

- **Minecraft 1.12.2**: [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac) (1.2.0 or later; 1.2.1+ works directly with MixinBooter, FermiumBooter, or MixinBootstrap without replacing a pack's Mixin loader)
- **Minecraft 1.7.10**: [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac) and [UniMixins](https://github.com/LegacyModdingMC/UniMixins)
- Install on both client and server

## License and source

**All Rights Reserved** — free modpacks, resource/language packs, and config/recipe tweaks are permitted without asking; re-uploading or distributing modified builds is not permitted. Source and issue tracker on [GitHub](https://github.com/U15383319/RetroLocator).
