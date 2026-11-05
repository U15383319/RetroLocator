# Changelog

## [1.0.0]

### Added
- Structure Compass item: right-click to choose a structure, the needle points to the nearest one
- Structure list with search, sorting by name or mod (remembered in `client.sortByMod`), and a note on every structure: found exactly, how reliable its prediction is, or only found in explored areas; with advanced tooltips (F3+H) each row also shows the full structure id
- Target, coordinates and distance in the tooltip and in the top left corner while held
- Teleport button for players allowed to use /tp: runs /tp as the player to the selected structure, located first (once confirmed, when the search confirms predictions), or with none selected to the compass's target, landing on the surface (water included) or, without a sky, in the highest air pocket below the roof
- Predicted targets are marked as possibly absent; once the area generates the compass confirms them, pointing at where the structure really is, or moves on to the next one by itself
- Structure names from lang keys (`structure.<structure id>`), with English and Chinese names for vanilla, Ice and Fire, Quark, Mowzie's Mobs, Roguelike Dungeons, Tinkers' Construct, the Twilight Forest, Ruins, Recurrent Complex, Lycanites Mobs, Electroblob's Wizardry, Battle Towers, Astral Sorcery, Waystones, AbyssalCraft, the Aether, Atum 2, YUNG's Better Mineshafts, the Betweenlands, Chocolate Quest Repoured, Doomlike Dungeons, Advent of Ascension, the Erebus, Vampirism, the Aurorian, Thaumcraft, Defiled Lands, NetherEx and Lands of Icaria's own structures; resource packs can add or change them, and other structures get a name derived from their id
- The structure search also matches the derived English names
- Names for the RLCraft edition of Ice and Fire (lightning dragon roosts and caves) and Fnar's Roguelike Dungeons
- The list leaves out predicted structures that can't generate in the current dimension
- With Retro Locater's confirming by generating, the compass shows it is checking while the area around a prediction is generated, then points at what really generated (or, when every prediction it checked was empty, says so and points at the next one unconfirmed); where the server lets players choose, a button in the structure list picks prediction only, the server setting or confirm all, and the compass remembers it; structures whose predictions only "confirm all" uses say so in the list
- Predicted targets and list entries show how reliable the prediction is (high, medium, low or unknown, coloured), and say when another version of the mod works the same way as the tested one
- A predicted target that stops being predicted (e.g. a myrmex hive ruled out by one that generated nearby) makes the compass move on instead of counting as confirmed
- English and Chinese translations
- Its own 32 needle frames, shaped like vanilla's compass: a stone casing with moss on four sides like its recipe's mossy stone bricks, a slate dial and a torch-orange needle
- The list is translucent, dimmed like behind an inventory, so the world stays in view while choosing
- The search mode button has a fourth choice, only what already generated; the list says which structures the chosen mode only finds where they generated, and shows the exact and very low tiers
- The top-left text says "not generated yet" instead of "predicted, may not exist" for exact positions, like the tooltip
