# Retro Loot Compass: Gilded

**A compass that points to the nearest loot chest you haven't opened yet, with Lootr support.**

Keep it anywhere in your inventory and the needle points to the nearest loot container nobody has looted yet: dungeon and temple chests, mineshaft minecarts, and modded containers that use loot tables.

## Features

- **Works from your inventory**, any slot or the off hand
- **Right-click** to outline the target through walls for a few seconds and see how far away and how deep it is
- **Lootr support**: with Lootr, every player gets their own loot from each chest, so the compass points to chests *you* haven't opened, even if others have
- **Cheap**: only looks at loaded chunks near the player, never generates or loads any
- Configurable range, height, search interval and highlight time; the recipe can be turned off (e.g. to give it out as a quest reward)
- Its own textures, in the colours of its recipe

## Recipe

```
Gold    Ender Chest  Gold
Gold    Compass      Gold
Gold    Diamond      Gold
```

Inspired by Looter's Compass for 1.20.1, with a diamond in place of the echo shard 1.12 doesn't have.

## Requirements

- Nothing but Forge; Lootr optional (tested with Lootr 0.6.2)
- Install on both client and server
- Independent of Retro Locator Almanac and the other compasses

## License and source

Released under the GNU LGPL 3.0. Source and issue tracker: https://github.com/U15383319/RetroLocator
