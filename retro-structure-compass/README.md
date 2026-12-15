## Retro Structure Compass: Weathered

A structure compass for Minecraft 1.12.2: choose a structure and the needle points to the nearest one, **structures added by other mods included**.

**Requires** [Retro Locator Almanac](../retro-locater) (which does all the finding) and MixinBooter. The compass is an item, so all three go on both the server and the client.

### Usage

1. Craft it: a compass in the middle, a mossy stone brick on each side.
   ```
     M
   M C M
     M
   ```
2. Right-click with it to open the structure list (translucent, so you still see the world, as behind an inventory; the game doesn't pause):
   - the search box at the top filters by name, id or mod;
   - the sort button switches between by name and by mod, and remembers it (in the client config `client.sortByMod`), also after a restart;
   - select a structure and press Locate (or double-click it, or press Enter).
3. The server finds the nearest one, the hotbar says "Found ..., N blocks away", and the needle keeps pointing at it.
4. While held, the target, its coordinates and the distance show in the top left corner (`client.showHud` turns it off; `client.hudSide` moves them to the top right, `client.hudLineOffset` lower down, e.g. below a minimap in that corner). The tooltip shows the target and coordinates too.
   - On the map: the target of each compass in your inventory is also a waypoint, named after the structure, gold, or grey with "(predicted)" for a prediction. It isn't saved with your own waypoints, and goes once the compass has another target or leaves your inventory. `client.mapWaypoints` turns it off. Works with:
     - JourneyMap 5.x (5.5.4 to 5.7.1p3, the versions modpacks ship), on its minimap and full map; turning off other mods' waypoints in JourneyMap turns them off too
     - Xaero's Minimap 26.2.0 or later (the versions that take waypoints from other mods), on the minimap and on Xaero's World Map, without a height. Older versions get none
5. **Visited history & "Next structure"**: the server remembers structures you have arrived at (within `history.visitRadius`, 64 blocks by default, or by teleporting) or actively skipped, per player and dimension—surviving deaths, restarts and crafting a new compass.
   - **Shift-right-click** the compass (or select its current target in the screen and press **Next**) to skip the current target and point at the next nearest unvisited instance; switching to another structure without visiting or skipping leaves an unvisited target intact.
   - The screen includes a **Skip Visited** toggle (remembered per compass) and a **Reset** button (clears the selected structure's history, or the whole dimension's when nothing is selected or holding Shift), with visited counts shown on each row.
   - Server options in `config/retrostructurecompass.cfg` under `history`: `enabled`, `visitRadius`, `maxEntriesPerStructure` (128 by default) and `autoResetWhenExhausted` (off by default: reports how many were skipped so you can reset in the screen).
6. **Teleport** (only for players allowed to use `/tp`, i.e. operators of level 2): the list gets a Teleport button. Selecting an unvisited current target (or with none selected) teleports directly to the compass's current target; selecting a visited current target or another structure locates it first (skipping visited ones when Skip Visited is on) and teleports you there once confirmed. It is greyed out when there is nothing selected and the target is in another dimension or wasn't found.
   - The server checks the permission again and runs a real `/tp` as you, so permissions, messages and the operator log are the same as typing it.
   - Height: in dimensions with a sky you land on the surface (on the water at sea, not on the seabed); without one (the nether) in the highest spot below the bedrock roof with two blocks of air above solid ground, never on top of the bedrock.

- **Predicted targets**: some structures are found from the seed (Tinkers' Construct, Ice and Fire, Quark, Mowzie's Mobs, Roguelike Dungeons and others, see Retro Locator Almanac's [support for each mod](../retro-locater/docs/compatibility.md), in Chinese), and until their area has generated, the mod may still decide against them. The hotbar message, the tooltip and the top left corner then say "Predicted position, not generated yet: it may not exist".
  - They also show how **reliable** the prediction is (high / medium / low / very low / unknown, coloured), as does the grey line of predicted structures in the list. For a version of the mod other than the tested one, "reliability unknown" with both versions (in the list just "Reliability unknown (untested version)", the versions are in the tooltip and the top left). What the tiers mean and what they're based on: Retro Locator Almanac's [reliability notes](../retro-locater/docs/reliability.md) (in Chinese).
  - Predictions the search mode confirms (Retro Locator Almanac's `searchByReliability`, none by default) are first checked on the server by generating their area: meanwhile the compass says it is generating the area to see whether the structure is really there, and its needle spins, then it points at the real structure. If confirming reaches its limits (`confirmMaxSeconds`, 20 by default, and `confirmMaxCandidates`, 64 by default) without finding one, the compass points at the next prediction unconfirmed, and the message, the top left and the tooltip say how many predicted spots generated empty.
  - Where players may choose (Retro Locator Almanac's `playerChoice`, on by default from 1.1.0), a button at the top right of the list switches between predict / as the server is set up / confirm all / generated only (hover for an explanation), remembered by that compass. Where only operators may choose, other players don't see it. Structures the chosen mode only finds where they generated (by default low, very low and unknown reliability) say "(this search only finds generated ones)" in the list, following the mode as you switch.
  - Every 2 seconds the compass checks: once the area has generated, if the structure really appeared the target is confirmed and the needle moves to where it really is (a Roguelike dungeon can be a hundred blocks from its prediction); if it didn't (or the mod's rules have ruled it out meanwhile, e.g. another myrmex hive generated nearby first), it **moves on to the next one by itself** and says so.
- Without a target, with a target in another dimension, or when nothing was found, the needle spins like a normal compass in the nether.
- Structures marked "(explored areas only)" in the list were recorded by Retro Locator Almanac as they generated, so only ones in generated chunks are found; unmarked ones are worked out from the seed and found in unexplored areas too.
- Structures found exactly (vanilla's, MapGen structures found by replaying them, Lycanites dungeons, pieces mods add to villages, CQR dungeons (high while their kind can still change), the Aurorian's and Doomlike's dungeons...) say "(exact, unexplored areas too)", and for an exact position that hasn't generated yet the compass only says "Not generated yet"; predicted ones show their reliability.
- **Structure names**: the list, tooltip, top left and hotbar messages show readable names. The grey line under a name is its mod and a note ("explored areas only" or the reliability); with advanced tooltips (F3+H) each row gets one more line with the full structure id, like vanilla shows item ids.
  - Names come from `structure.<structure id>` keys in the lang files and follow the game's language. English and Chinese names are included for vanilla, Ice and Fire, Quark, Mowzie's Mobs, Roguelike Dungeons, Tinkers' Construct, the Twilight Forest, Ruins, Recurrent Complex, Lycanites Mobs, Electroblob's Wizardry, Battle Towers, Astral Sorcery, Waystones, AbyssalCraft, the Aether, Atum 2, YUNG's Better Mineshafts, the Betweenlands, Chocolate Quest Repoured, Doomlike Dungeons, Advent of Ascension, the Erebus, Vampirism, the Aurorian, Thaumcraft, Defiled Lands, NetherEx and Lands of Icaria's own structures, e.g. `structure.iceandfire:WorldGenFireDragonCave=Fire Dragon Cave`.
  - Other structures get a name derived from their id: words like `WorldGen` and `Generator` dropped, the rest split into words by case, e.g. `somemod:WorldGenRuinedTower` shows as "Ruined Tower".
  - The search box matches the shown name, the derived English name, the mod name and the id, so English works in any language.
  - **Naming or renaming structures yourself**: make a resource pack with the `structure.<id>=Name` lines you want in `assets/retrostructurecompass/lang/en_us.lang` (or your language's file); only the lines you change are needed, they're merged with the built-in ones and win. Structure ids show in the list with F3+H, or with `/retrolocate structure list`.
  - Hotbar messages come from the server: where its built-in English lang file has the key, it sends the key and each player sees their own language; otherwise (e.g. a name only in a client resource pack) it sends the derived name.

### How it works

- The structure list and every search run on the server, through `RetroLocaterAPI.listStructures` / `locateStructure` in Retro Locator Almanac (exactly the logic of `/locate structure`).
- Network: on right-click the server sends the dimension's structure list and opens the screen; the client sends the chosen structure id back, the server searches and writes the target into the item's NBT, which syncs to the client. The Teleport button only sends which hand holds the compass (plus the structure id and search mode when one is selected); coordinates and permissions are always the server's.
- The needle: the same `angle` item property and wobble as vanilla's compass, aimed at the structure instead of the world spawn. The model's 32 frames are this mod's own textures: the same shape, shading and needle positions as vanilla's compass, in the colours of its recipe's mossy stone bricks (a stone casing with moss on four sides), with a slate dial and a torch-orange needle.

### Building

From the repository root:

```bash
./gradlew :retro-structure-compass:build
```

The jar: `retro-structure-compass/build/libs/retrostructurecompass-<version>.jar`. The development `runClient` / `runServer` include Retro Locator Almanac.

The development environment also loads a set of popular mods with structures to try the compass on, see [test mods in development](docs/development.md) (in Chinese).
