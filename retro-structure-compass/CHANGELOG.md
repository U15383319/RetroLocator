# Changelog

## [1.2.1]

### Added
- English and Chinese names for backport mod structures: Cherry On (Ocean Ruins, Trail Ruins, Desert Well, Desert Pyramid Treasure Room), Unseen's Nether Backport (Bastion Remnant, Ruined Portal, Giant Ruined Portal, Nether Ruined Portal), Future Decoration (Lush Cave), and Deeper Depths (Ancient City)

### Changed
- Renamed display name to **Retro Structure Compass: Weathered** (mod id `retrostructurecompass` is unchanged)
- Included the Minecraft version (`1.12.2`) in the built jar filename (`retrostructurecompass-1.12.2-1.2.1.jar`)

## [1.2.0]

### Added
- Visited structure history and "next structure" locating (requires Retro Locator Almanac 1.2.0):
  - Remembered per player and dimension in world data, surviving deaths, restarts and crafting a new compass
  - Approaching a confirmed or exact target within `history.visitRadius` (default 64 blocks), or teleporting to it, automatically records it as visited; unconfirmed predictions wait until confirmed so false predictions never pollute history
  - Shift-right-click the compass (or select its current target in the screen and press Next) to actively skip the current target and point to the next nearest instance; switching to another structure without visiting or skipping leaves the unvisited target intact
  - Toggle "Skip Visited" per compass and reset history (per structure when selected, or for the whole dimension when nothing is selected or holding Shift) directly in the compass screen, with visited counts shown on each row
  - Clicking Teleport on an unvisited current target teleports directly to it instead of skipping it; once visited, Teleport advances to the next unvisited instance
  - Clear feedback when no more unvisited structures remain in range, plus `history.enabled`, `history.visitRadius`, `history.maxEntriesPerStructure` and `history.autoResetWhenExhausted` server config options
- Names for Deeper Depths' trial chambers, Raids Backport's pillager outposts and Oceanic Expanse's shipwrecks, and for Ice and Fire: RotN Edition's lightning dragon roosts, graveyards and dread ruins
- Names for Into The Maelstrom's mineshafts, golden ruins, fortresses, strongholds and cliff temples, TofuCraftReload's castles, mineshafts, villages and buildings, and Fish's Undead Rising's small cemeteries and desert tombs
- `client.hudSide` and `client.hudLineOffset`: show the target and distance in the top right corner instead, or lower down, e.g. below a minimap in that corner

### Changed
- The search box remembers the last query while staying in the same world and dimension, selects it on reopen so typing replaces it immediately, and clears it on right-click (or automatically if it matches nothing)
- In the list, a note too long for its row ends with "..." and shows whole when hovered, instead of being cut off

## [1.1.0]

### Added
- The target of each compass in your inventory shows as a waypoint on the map, grey and marked "(predicted)" for a prediction, with JourneyMap 5.x (5.5.4 to 5.7.1p3, the versions modpacks ship) or Xaero's Minimap 26.2.0 or later (also on Xaero's World Map). Not saved with your own waypoints; it follows the compass to its next target and goes when the compass leaves your inventory. `client.mapWaypoints` turns it off
- Names for the structures of the Aurorian's May 2021 release (MC Eternal), which Retro Locator Almanac 1.1.0 finds under its own generator names

### Changed
- With Retro Locator Almanac 1.1.0, which lets players choose by default, the search mode button shows without editing its config

## [1.0.0]

### Added
- Structure Compass item: right-click to choose a structure, the needle points to the nearest one, found by Retro Locator Almanac (vanilla and modded structures, in unexplored areas too where it can find them from the seed)
- Structure list with search, sorting by name or mod (remembered in `client.sortByMod`), and a note on every structure: exact, how reliable its prediction is, or only found in explored areas; with advanced tooltips (F3+H) each row also shows the full structure id
- Target, coordinates and distance in the tooltip and in the top left corner while held
- Teleport button for players allowed to use /tp: to the selected structure (located first) or with none selected to the compass's target, landing on the surface or, without a sky, in the highest air pocket below the roof
- Predicted targets say they may not be there and how reliable the prediction is; once the area generates, the compass points at where the structure really is, or moves on to the next one by itself
- Where the server lets players choose, a button in the list picks how searches treat predictions: as the server is set up, predict, confirm all (the compass shows it is checking while the area is generated) or only what already generated; the compass remembers it, and the list says which structures the chosen mode only finds where they generated
- Readable structure names from lang keys (`structure.<structure id>`), English and Chinese for vanilla and the structures of the mods Retro Locator Almanac supports; resource packs can add or change them, and other structures get a name derived from their id
- The list leaves out structures that can't generate in the current dimension
- The list is translucent, so the world stays in view while choosing
- Its own needle frames, shaped like vanilla's compass: a stone casing with moss like its recipe's mossy stone bricks, a slate dial and a torch-orange needle
- English and Chinese translations
