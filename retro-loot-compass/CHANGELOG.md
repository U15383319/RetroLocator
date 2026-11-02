# Changelog

## [1.0.0]

### Added
- Loot Compass item: anywhere in the inventory, the needle points to the nearest loot container its holder hasn't opened, within `searchRadius` (default 256, like /locate poi) blocks of horizontal distance and `searchHeight` (default 256, any height) up and down, in loaded areas only
- Unopened means still holding its loot table (chests, dispensers, hoppers, chest minecarts, modded containers that work the same way); with Lootr installed, not opened by this player, so containers others have opened still count
- Right-click outlines the target through walls for `highlightSeconds` and tells how far and how deep it is
- Recipe after Looter's Compass (1.20.1), with a diamond for its echo shard; `enableRecipe` leaves it out
- Its own 32 needle frames, shaped like vanilla's compass: gold like its recipe's ingots, the ender chest's eye on top and the diamond set below, a dark ender-green dial and a diamond-blue needle
