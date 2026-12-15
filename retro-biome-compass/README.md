## Retro Biome Compass: Verdant

A biome compass for Minecraft 1.12.2: choose a biome and the needle points to the nearest place with it, **biomes added by other mods included, and unexplored areas too**. Inspired by [Nature's Compass](https://www.curseforge.com/minecraft/mc-mods/natures-compass).

**Requires** [Retro Locator Almanac](../retro-locater) (1.2.0 or later; its `/locate biome` does the finding) and MixinBooter. The compass is an item, so all three go on both the server and the client.

### Usage

1. Craft it: a compass in the middle, saplings in the corners and leaves on the sides (any kind, by ore dictionary).
   ```
   S L S
   L C L
   S L S
   ```
   The same layout as Nature's Compass with leaves instead of logs, so the two recipes don't clash when both mods are installed.
2. Right-click with it to open the biome list (translucent, so you still see the world, as behind an inventory; the game doesn't pause):
   - each row shows the biome's mod and climate (cold / temperate / warm / ocean, rain / snow / dry); with advanced tooltips (F3+H) also its registry name;
   - the search box at the top filters by name (the translated and the original English name both work), registry name or mod; it remembers your last query while staying in the same world and dimension, selects it on reopen so typing replaces it immediately, and clears on right-click;
   - the sort button switches between by name and by mod, and remembers it (client config `client.sortByMod`);
   - select a biome and press Locate (or double-click it, or press Enter). When selecting the compass's current target with **Skip Visited** on, the button switches to **Next** to jump to the next distinct patch.
3. The server finds the nearest place with that biome from the seed, the hotbar says "Found Plains, N blocks away", and the needle keeps pointing there.
4. **Next biome & visited history**:
   - Entering the target biome within `history.visitRadius` (64 blocks by default), stepping directly onto the target spot, or teleporting to it automatically records it in that dimension's world data (surviving deaths, restarts and crafting a new compass).
   - **Shift-right-click** the compass (or re-locate the current target in the screen) to skip the current patch and point to the next distinct patch of that biome. Skipping flood-fills the connected biome region (up to `history.maxRegionRadius`, default 2048 blocks) plus a minimum spacing (`history.minSpacing`, default 256 blocks), so large biomes are skipped whole while thin dividers like rivers don't immediately bounce back to the same area.
   - Toggle **Skip Visited** per compass or click **Reset** (selected biome, or whole dimension when none is selected or holding Shift) directly in the compass screen.
5. While held, the target biome, its coordinates and the distance show in the top left corner (client config `client.showHud` turns it off; `client.hudSide` moves them to the top right, `client.hudLineOffset` lower down, e.g. below a minimap in that corner). The tooltip shows the target and coordinates too.
6. Players allowed to use `/tp` (operators) get a Teleport button in the list: clicking it on an unvisited current target teleports straight there without skipping it; on a visited current target or a different biome, it locates first and teleports you there; with none selected, to the compass's current target. You land on the surface (water counts) in dimensions with a sky, and in the highest air pocket below the bedrock roof in roofed ones like the nether.

### Finding

- Exactly like `/locate biome`: the biome layout is worked out from the seed without generating chunks, so unexplored areas are found too, modded biomes and modded dimensions included.
- Within Retro Locator Almanac's `biomes.searchRadius` (6400 blocks by default). A biome nearby takes a few milliseconds; one far away or nowhere in range takes about a second, during which the server waits.
- Which biomes are listed is decided by Retro Locator Almanac, see [which dimension a biome belongs to](../retro-locater/docs/how-it-works.md) (in Chinese). Single-biome dimensions like the nether and the end list just theirs. Biomes of vanilla and popular mods (the Twilight Forest, Biomes O' Plenty, the Betweenlands, Atum, the Aether, AbyssalCraft, BetterNether, BetterEnd Forge Backport, Thaumcraft, Traverse, NetherEx, the Erebus, Defiled Lands, Vampirism, the Midnight, Advent of Ascension, Tropicraft, Lands of Icaria, the Aurorian, Stygian End) only show in their own dimension: the Twilight Forest lists only its own biomes, and the overworld lists Biomes O' Plenty's only in BOP's world type. Biomes of mods not covered are listed in every dimension, marked "Dimension unconfirmed" in yellow after the mod name; choosing one that isn't there says it wasn't found within 6400 blocks. In a modded dimension not covered, every biome is marked "Dimension unconfirmed". Registered biomes that never generate (like Thaumcraft's eerie) are still listed in their dimension, marked "Doesn't generate" in red; ones that generate underground where the seed can't find them (BetterEnd's caves) are marked "Can't be located" in red. The colours match the Structure Compass's reliability: yellow may not be found, red can't be.
- Config `biomeBlacklist` (server): biomes neither listed nor searched for, by registry name, e.g. `minecraft:ocean`.

### Biome names

Biomes in 1.12 have only English names and no translations. This mod's lang files hold Chinese names for vanilla's biomes (the official names from later versions) and for the popular mods' biomes in the dimensions covered (266 in all), under `biome.<registry name>` keys, e.g. `biome.minecraft:plains=平原`, `biome.traverse:autumnal_woods=秋树林`. Modded biomes use their mod's own translation where there is one: Biomes O' Plenty, the Twilight Forest, BetterEnd, BetterNether, Traverse, Tropicraft, Vampirism and Advent of Ascension take the official Chinese of their newer versions; AbyssalCraft, Atum and the Betweenlands the place names in their own 1.12 texts; the rest are translated in the same style. Resource packs can add or change them the same way. Biomes without a translation show their own English name with missing spaces put back (`ForestHills` shows as `Forest Hills`).

### Development

With `use_dev_test_mods = true` (the default), `runClient` / `runServer` also load Biomes O' Plenty (plenty of modded biomes to try) and JEI; neither goes into the compass's jar.
