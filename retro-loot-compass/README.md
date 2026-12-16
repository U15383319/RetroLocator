## Retro Loot Compass: Gilded (1.7.10)

A loot compass for **Minecraft 1.7.10**: points to the nearest unopened loot chest or chest minecart tracked by **Retro Locator Almanac**, and highlights it through walls on right-click.

**Requires** [Retro Locator Almanac](../retro-locater) and UniMixins. Install on both client and server. *(Unlike the standalone 1.12.2 edition, 1.7.10 has no vanilla loot table field on chests, so unopened loot tracking is provided by Retro Locator Almanac's shared worldgen index.)*

### Usage

1. Craft it (`enableRecipe` in `config/retrolootcompass.cfg` can disable the recipe for quest-gated packs):
   ```
   G E G
   H C H
   G D G
   ```
   (`G` = gold ingot, `E` = eye of ender, `H` = wooden chest, `C` = compass, `D` = diamond)
2. While carried anywhere in your main inventory, the needle automatically points to the nearest unopened loot chest or minecart within `searchRadius` (256 blocks) and `searchHeight` (256 blocks).
3. Right-click with it in hand to outline the target container in gold through walls for `highlightSeconds` (5 seconds by default) and print its distance and relative height in chat.

### How unopened loot is tracked in 1.7.10

Because 1.7.10 predates vanilla loot tables and Lootr, this compass uses Retro Locator Almanac's worldgen loot index: containers populated via `ChestGenHooks` / `WeightedRandomChestContent` (or non-empty worldgen chests) are tracked when generated and removed as soon as any player opens or breaks them.
