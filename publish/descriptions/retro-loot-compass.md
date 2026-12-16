# Retro Loot Compass: Gilded

**A compass that points to the nearest loot chest you haven't opened yet — for Minecraft 1.12.2 (with Lootr support) and 1.7.10.**

Keep it anywhere in your inventory and the needle points to the nearest loot container nobody has looted yet: dungeon and temple chests, mineshaft minecarts, and modded loot containers.

## Features

- **Works from your inventory** (any slot, and the off-hand on 1.12.2)
- **Right-click** to outline the target in gold through walls for a few seconds and see how far away and how deep it is
- **Lootr support (1.12.2)**: with Lootr, every player gets their own loot from each chest, so the compass points to chests *you* haven't opened, even if others have
- **Worldgen loot tracking (1.7.10)**: because 1.7.10 predates vanilla loot tables, Retro Locator Almanac records newly generated loot chests and minecarts as chunks populate and clears them as soon as anyone opens or breaks them
- **Cheap**: only looks at loaded chunks near the player, never generates or loads any
- Configurable range, height, search interval and highlight time; the recipe can be turned off (e.g. to give it out as a quest reward)
- Its own textures, in the colours of its recipe

## Recipe

```
Gold    Eye of Ender  Gold
Chest   Compass       Chest
Gold    Diamond       Gold
```

Accepts any ore-dictionary gold ingot, wooden chest (`chestWood`), and diamond.

## Requirements

- **Minecraft 1.12.2**: Forge only; Lootr optional (tested with Lootr 0.6.2). Independent of Retro Locator Almanac and the other compasses.
- **Minecraft 1.7.10**: [Retro Locator Almanac](https://www.curseforge.com/minecraft/mc-mods/retro-locator-almanac) and [UniMixins](https://github.com/LegacyModdingMC/UniMixins).
- Install on both client and server

## License and source

**All Rights Reserved** — free modpacks, resource/language packs, and config/recipe tweaks are permitted without asking; re-uploading or distributing modified builds is not permitted. Source and issue tracker on [GitHub](https://github.com/U15383319/RetroLocator).
