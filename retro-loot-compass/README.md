## Retro Loot Compass: Gilded

A loot compass for Minecraft 1.12.2: the needle points to the nearest loot chest **you haven't opened yet**, with [Lootr](https://modrinth.com/mod/lootr) support. Inspired by [Looter's Compass](https://www.curseforge.com/minecraft/mc-mods/looters-compass) for 1.20.1.

**Requires** nothing (Lootr optional). The compass is an item, so it goes on both the server and the client. If you'd rather not have its help, just leave it out: it and Retro Locator Almanac or the Structure Compass don't depend on each other.

### Usage

1. Craft it (config `enableRecipe` turns the recipe off, e.g. to hand it out as a quest reward):
   ```
   G E G
   G C G
   G D G
   ```
   G: gold ingot, E: ender chest, C: compass, D: diamond. Looter's Compass has an echo shard at the bottom, which 1.12 doesn't have, so a diamond takes its place.
2. Anywhere in your inventory (any slot or the off hand), the needle points to the nearest unopened loot chest nearby; with none nearby it spins.
3. Right-click with it in hand: the target is outlined in gold through walls for a few seconds, and the hotbar says something like "About 12 blocks away, 8 blocks down" (noting when it's in a minecart). The tooltip says it too.

### What counts as unopened

- **Vanilla's rule**: a loot chest generates holding only a loot table, and rolls its items the first time it's opened (or a hopper takes from it, or something is put in). One still holding its table is unopened, for every player alike; once anyone opens it, it no longer counts. Chests, dispensers, hoppers, mineshaft chest minecarts and other mods' containers working the same way all count.
- **With Lootr**: Lootr gives every player their own loot from the same chest and remembers who opened it. Then what counts is whether **you** have opened it: chests others have opened still count for you. Lootr's chests, trapped chests, shulker boxes and minecarts are all supported, and so are chests Lootr converted from ones generated with items instead of a loot table. Lootr's chests always keep their loot table, so vanilla's rule doesn't apply to them.

### Range and cost

- The search runs on the server (a 1.12 client doesn't know whether a chest still holds a loot table), every `searchIntervalTicks` (20 ticks, one second, by default) for players with the compass in their inventory, and only sends the client a result that changed.
- The range matches Retro Locator Almanac's `/locate poi`: within `searchRadius` blocks horizontally (256 by default), at any height (`searchHeight` is 256 by default; set it lower to only search that many blocks up and down). Only loaded areas are searched and no chunks are generated or loaded, so in practice it finds chests in the loaded area around the player.
- Each search only goes through the block entities and entities of loaded chunks in range, which is cheap.

### Configuration

`config/retrolootcompass.cfg`:

- `searchRadius` (256 by default) / `searchHeight` (256 by default, any height) / `searchIntervalTicks` (20 by default): range and frequency, as the server has them
- `highlightSeconds` (5 by default, 0 turns it off): how long right-clicking outlines the target, as the client has it
- `enableRecipe` (on by default, needs a restart)

### Known issues

- On a server with Lootr, if MixinBooter's file name sorts after Lootr's (e.g. `mixinbooter-11.18.jar` after `lootr-1.12.2-0.6.2.jar`), the server fails to start (`NoClassDefFoundError: zone/rong/mixinbooter/IEarlyMixinLoader`). This is a load order problem between Lootr and MixinBooter, unrelated to this mod; renaming MixinBooter to sort first, e.g. `!mixinbooter-11.18.jar`, fixes it.

### Development

With `use_dev_test_mods = true` (the default), `runClient` / `runServer` also load Lootr 0.6.2 and Retro Locator Almanac (whose `/locate poi loot_chest` finds chests to try the compass on); neither goes into the compass's jar.
