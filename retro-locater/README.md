## Retro Locator Almanac

Lets Minecraft 1.12.2's vanilla `/locate` find **structures added by other mods**, and, like later versions, find biomes with `/locate biome` (modded biomes included) and nether portals, spawners, unopened loot chests and Future MC's bee nests and beehives with `/locate poi`.

**Requires** [MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter) (tested with 11.18; a version that includes MixinExtras). Install it on the server; on the client it's optional (needed for single player).

**More documentation** (in Chinese): [support for each mod](docs/compatibility.md) · [reliability and test data](docs/reliability.md) · [how it works and performance](docs/how-it-works.md) · [API](docs/api.md) · [mod versions in popular modpacks](docs/modpacks.md)

### Usage

```
/locate <structure>              1.12's own form, same as structure
/locate structure <structure> [default|predict|confirm|generated]
/locate biome <biome>
/locate poi nether_portal
/locate poi spawner [mob]
/locate poi loot_chest [loot table]
/locate poi bee_nest | beehive   needs Future MC
```

- Vanilla structure names (`Village`, `Stronghold`...) go through vanilla's own search; modded structures are asked only when vanilla finds nothing.
- Structure and biome ids look like `modid:path/name`, and matching **ignores case**:
  - With a `:` the whole id is compared: `twilightforest:landscape/druid_hut/druid_doubledeck`, `biomesoplenty:lavender_fields`.
  - Without one, only a tail of the path is compared, never the mod id: `druid_hut/druid_doubledeck`, `druid_doubledeck` and `lavender_fields` all work. So `*forest*` doesn't match everything of the Twilight Forest just because of its mod id.
- `*` is a wildcard anywhere in the name: `/locate somemod:tower*`, `/locate druid_hut*`, `/locate biome *forest*`. The nearest of all matching structures or biomes is found.
- Biomes can also be named by their display name with `_` for spaces, e.g. `/locate biome Sunflower_Plains` (registered as `minecraft:mutated_plains`). Biomes follow from the seed alone, so **unexplored areas are searched too**, within `biomes.searchRadius` (6400 blocks by default).
- Success messages use vanilla's translations, so clients without this mod still see them in their own language. Clicking one puts `/tp @s x ~ z` in the chat box.
- A result that is only predicted and hasn't generated yet gets a grey note, "(predicted, not generated yet, may not exist; reliability: high)"; exact positions only say "(not generated yet)". The note is in the player's language.
- When a search found nothing because its mode left a structure's predictions out (see "Search modes" below), a note says which reliability tier it skipped.
- Tab completion lists `structure` / `biome` / `poi`, every structure id known in the dimension, and all registered biomes and mobs.

### Nether portals, spawners, loot chests and bee nests

Like `/locate poi` in later versions, only areas that **have generated and loaded since this mod was installed** are searched, within 256 blocks by default (`poi.searchRadius`).

- `/locate poi nether_portal`: the nearest nether portal block, lit by a player or made as an exit when entering the nether.
- `/locate poi spawner`: the nearest spawner, saying what it spawns. Add a mob to find only spawners of it, e.g. `/locate poi spawner blaze`, `/locate poi spawner minecraft:cave_spider`.
- `/locate poi loot_chest`: the nearest loot chest **nobody has opened yet**, mineshaft chest minecarts and other mods' containers that use loot tables included. The message names its loot table; add one to find only that kind, e.g. `/locate poi loot_chest desert_pyramid`, `/locate poi loot_chest simple_dungeon`. A chest rolls its loot the first time it's opened (or a hopper takes from it, or something is put in), and no longer counts after that; loaded areas are read as they are, so a chest just opened stops counting at once.
  - With [Lootr](https://modrinth.com/mod/lootr), every player gets their own loot from the same chest, so it counts as unopened until **the player asking** has opened it, even if others have. From the console, which is nobody, it stops counting once anyone has opened it.
- `/locate poi bee_nest`, `/locate poi beehive`: with [Future MC](https://modrinth.com/mod/future-mc) (tested with 0.2.21), natural bee nests and crafted beehives, searched separately as in later versions.
- Results include the height; clicking puts `/tp @s x y z` in the chat box.
- What existed before this mod was installed is picked up the next time its area loads (checking a chunk for portals takes about 0.06 ms); the same goes for Future MC added to an old world later. Changes while `poi.enabled` is off aren't noticed.
- Only vanilla's nether portals and spawners count, not other mods' own portal or spawner blocks.

### Listing what can be found

The server console has no tab completion; instead:

```
/retrolocate structure list [filter] [dimension id]
/retrolocate biome list [filter] [dimension id]
```

- `structure list`: every structure id that can be found in the dimension, with where it comes from: `predicted` (computed from the seed, or planned ahead by its mod, so unexplored areas too), `recorded xN` (N instances recorded as they generated), or a compat module's name (e.g. `Recurrent Complex`). `predicted` ones show their reliability, e.g. `predicted (reliability: high)` or `predicted (exact)`, and add `searches as the server is set up only find the generated ones` where the server's settings keep them to generated areas.
- `biome list`: samples `biomes.listRadius` blocks (2048 by default) around you (0, 0 from the console) and lists the biomes found, with display names and distances, nearest first. 1.12 has no general way to tell which biomes a dimension generates, so this is what is actually nearby; biomes rarer than the sampled area may be missing, and `/locate biome` still searches further. One listing takes 60-200 ms in testing.
- A filter without `*` lists entries **containing** it, for browsing, e.g. `/retrolocate structure list dragon`, `/retrolocate biome list forest`; with `*` it matches like `/locate`, e.g. `/retrolocate structure list reccomplex:Stone*`. Without a `:` the mod id is ignored here too.
- The fourth argument picks a dimension, e.g. `/retrolocate biome list * -1` for the nether's biomes, `/retrolocate structure list tower 7` for Twilight Forest structures with "tower" in their name. A dimension nobody is in gets loaded.
- Permission level 2, like `/locate`.
- `/retrolocate structure verify` and `/retrolocate structure predictions`, for testing predictions, are described in [reliability and test data](docs/reliability.md) (in Chinese).

### Supported mods

Any mod's structures can usually be found once they have generated: this mod records them as they generate (only in chunks that generate **after it is installed**). Structures written as vanilla `MapGenStructure`s (like the Twilight Forest's labyrinths and lich towers) are found in unexplored areas too. These have dedicated support:

| Mod | Structures | Unexplored areas |
| --- | --- | --- |
| Vanilla, the Twilight Forest, the Aether, Atum 2, AbyssalCraft, YUNG's Better Mineshafts, Into The Maelstrom, TofuCraftReload and others using MapGen | villages, strongholds...; the Twilight Forest's major structures; the Aether's silver and gold dungeons; Atum's pyramids, tombs, ruins and lighthouses; abyssal strongholds, Dreadlands mineshafts, Omothol; the Maelstrom's fortresses, strongholds, mineshafts, golden ruins and cliff temples; tofu castles, mineshafts and villages | ✅ exact (modded ones are found by replaying how they generate, which also fixes vanilla's wrong `/locate Mineshaft`) |
| Lycanites Mobs | dungeons | ✅ exact (read from the dungeons it plans ahead) |
| Chocolate Quest Repoured | castles, outposts, ships, airships, nether cities... | ✅ exact; high in a dimension where a dungeon still waits for another one to generate first or can still reach its limit per world |
| Pieces mods add to vanilla villages (e.g. Waystones' village waystones) | the pieces | ✅ exact |
| Ice and Fire (1.7.1, 1.9.1, the RLCraft edition 2.0.9 and 2.2.9, and the RotN edition 1.9.1-1.2.1) | dragon caves and roosts, gorgon temples, siren islands, pixie villages, mausoleums, myrmex hives... | ✅ predicted, from high to low reliability |
| Quark | pirate ships, 9 underground biomes; archaeologist houses, nether fossils | ✅ predicted; the last two very low |
| Mowzie's Mobs | Barakoa villages; Wroughtnaut chambers | ✅ predicted; the latter very low |
| Tinkers' Construct | slime islands; magma islands | ✅ predicted; the latter very low |
| Roguelike Dungeons (original and Fnar's edition) | dungeons | ✅ predicted |
| Doomlike Dungeons | dungeons | ✅ exact (terrain plays no part) |
| The Aurorian | Moon Temple, Runestone Dungeon, Darkstone Dungeon | ✅ exact (on a fixed grid) |
| Deeper Depths | trial chambers | ✅ exact (on a grid from the seed) |
| Raids Backport | pillager outposts | ✅ predicted, high (also read from the outposts it keeps, including ones from before this mod was installed) |
| Oceanic Expanse | shipwrecks | ✅ predicted, high |
| Fish's Undead Rising | desert tombs; small cemeteries (1.3.2 to 1.4.2: later versions never build them) | ✅ predicted, high; medium |
| Advent of Ascension | each dimension's dungeons, temples, rune shrines, towers, lotto huts, villages; the overworld and nether rune shrines, Amphibiyte coves, ruined teleporter frames, Nethengeic pits | ✅ predicted (mostly high, medium or low where terrain decides) |
| Electroblob's Wizardry | wizard towers, obelisks, shrines, library ruins; underground library ruins | ✅ predicted; the latter very low |
| Ice and Fire: RotN Edition (2.1.0) | all its structures | ❌ generated ones: its rewritten generator isn't predicted (also from before this mod was installed when its own structure locator is on) |
| Recurrent Complex | all its structures, by name | ❌ generated ones (also from before this mod was installed) |
| Battle Towers, Astral Sorcery | battle towers; shrines and ruins | ❌ generated ones (also from before this mod was installed); where they go depends on the order chunks are explored in, so they can't be predicted |
| The Erebus, Vampirism, The Aurorian, Thaumcraft, Defiled Lands, NetherEx, Lands of Icaria | insect dungeons, locust shrines; vampire dungeons, hunter camps (their village pieces are predicted); Umbra towers, ruins, graveyards; mounds; conjuring altars, defiled dungeons; ghast queen shrines, pigtificate villages; villages, temples | ❌ generated ones (trees, flowers, mushrooms, rocks and other decorations ignored by default) |
| The Betweenlands, Ruins and other mods | their structures | ❌ generated ones |

How each is worked out and its limits: [support for each mod](docs/compatibility.md); the reliability of each prediction and the test data: [reliability and test data](docs/reliability.md) (both in Chinese).

### Search modes

Every structure found from the seed has a reliability tier (test data in [reliability and test data](docs/reliability.md)):

| Tier | Meaning |
| --- | --- |
| Exact | The position follows from the seed and config alone, the structure is always there: vanilla's structures, MapGen structures found by replaying them, village pieces, dungeons a mod plans ahead, the Aurorian's and Doomlike's dungeons, Deeper Depths' trial chambers |
| High / medium / low | How often a predicted position really had the structure in testing: four in five or more / two to four in five / one to two in five |
| Very low | Fewer than one in five: the structure needs terrain that is rarely there (a cave, lava below...), so nearly every prediction is empty |
| Unknown | Not tested enough, or a version of the mod that decides differently from the tested one |

For each tier a search does one of three things:

- **Predict** (`PREDICT`): hand out the predicted position, generating nothing.
- **Confirm** (`CONFIRM`): first **really generate** the chunks the prediction is decided in and see whether the structure appears; if it does, point at where it really is, if not, try the next one. Exact positions need no confirming and are handed out as they are.
- **Generated only** (`GENERATED`): no predictions, only what already generated.

The server sets one for each tier in `compat.searchByReliability`. By default exact, high and medium predictions are handed out, and low, very low and unknown ones are only found where they generated, so **by default no search generates anything**.

With `compat.playerChoice` (on by default), players choose for each search; until they do, searches go as the server is set up:

| Mode | Behaviour |
| --- | --- |
| As the server is set up (`default`, also when nothing is chosen) | as `searchByReliability` says |
| Predict (`predict`) | every tier's predictions are handed out, however unreliable |
| Confirm all (`confirm`) | every prediction is confirmed by generating first |
| Generated only (`generated`) | only what already generated, for every tier, vanilla structures included |

- Where to choose: the button at the top right of the Structure Compass's list (only shown to players who may choose; the compass remembers it), and `/locate structure <name> default|predict|confirm|generated`. With `playerChoice` off, that `/locate` argument is ignored, with a note. Server owners who don't want players to make searches generate chunks turn it off or set `choiceOperatorsOnly`.
- `choiceOperatorsOnly` (off by default): only operators (permission level 2, like `/locate`) choose; other players search as the server is set up.
- Confirming spends at most `confirmMaxSeconds` (20 by default) and `confirmMaxCandidates` predictions (64 by default) on one search; if none had the structure, the next prediction is handed out with a note saying how many generated empty. Generating takes at most `confirmMillisPerTick` per tick (20 ms by default, for all searches together, at least one chunk). These limits apply to every mode and players can't change them.
- **What confirming costs**: those chunks generate into the world for good, with their structures, chests and mobs, just as if a player had flown there, and the server may lag briefly while it confirms. Details in [how it works](docs/how-it-works.md) (in Chinese).

### Configuration

`config/retrolocater.cfg`:

- `general.disabledStructures`: structure ids never located or recorded, `*` wildcards allowed. Ids in `disabledGenerators` are hidden too. Default: `twilightforest:no_feature` (the Twilight Forest's "no structure here" placeholder).
- `mapGenStructures.enabled`
- `templates.enabled` / `onlyDuringWorldGen` (templates making up one structure are recorded as that whole structure only, see [how it works](docs/how-it-works.md))
- `worldGenerators`
  - `enabled`
  - `minBlocks` (48 by default) / `minDensity` (0.08 by default) / `largeStructureBlocks` (2000 by default; at that many blocks density doesn't matter)
  - `disabledGenerators`: generators to ignore, by id or full class name, wildcards allowed. By default the decorations mistaken for structures in testing: `quark:SpeleothemGenerator`, `iceandfire:WorldGenRoostBoulder`, the Aether's clouds (`AetherGenClouds`), Atum's dead trees and springs, the Betweenlands' trees, mushrooms, logs and ores, AbyssalCraft's abyssal lakes, and the decorations of the biome mods listed above
  - `forcedGenerators`: generators whose "natural" blocks (dirt, grass, leaves...) count too, for structures built from them; by default Tinkers' Construct's two islands and `quark:UndergroundBiomes` (predicted structures don't need adding, all their blocks count)
  - `logCandidates`: log every generation step that placed blocks (count, size, density, recorded or not), for tuning the thresholds
- `biomes.searchRadius`: how far `/locate biome` searches, 6400 by default
- `biomes.listRadius`: how far `/retrolocate biome list` samples, 2048 by default
- `poi.enabled` (on by default) / `poi.searchRadius` (256 by default): `/locate poi`
- `compat`
  - `recurrentComplex` (on by default, needs a restart)
  - `recurrentComplexDecorations` (off by default): also list Recurrent Complex "structures" that only generate as trees, mushrooms and other decoration
  - `lycanitesMobs` / `wizardry` / `battleTowers` / `astralSorcery` / `villagePieces` / `chocolateQuest` / `raidsOutposts` / `iceAndFireRotN`: read these mods' own records and plans, see [support for each mod](docs/compatibility.md) (all on by default, need a restart)
  - `predictStructures`: predict from the seed (on by default, needs a restart)
  - `disabledPredictions`: structure ids never predicted, wildcards allowed (e.g. `iceandfire:*`); every search only finds them where they generated. Empty by default; for predictions that are wrong in a modpack (another mod changes the terrain they need), or structures players should find by exploring (needs a restart)
  - `predictionSearchRadius`: how far predicted structures are searched for, 4096 blocks by default
  - `searchByReliability` (`exact` / `high` / `medium` / `low` / `very_low` / `unknown`, each `PREDICT` / `CONFIRM` / `GENERATED`) / `playerChoice` (on by default) / `choiceOperatorsOnly` (off by default) / `confirmMaxSeconds` (20 by default) / `confirmMaxCandidates` (64 by default) / `confirmMillisPerTick` (20 by default): see "Search modes" above

> Forge only writes defaults for **missing** entries. Worlds that already have a config file need new default entries added to `disabledGenerators` by hand, or the entry deleted so it is written again.

### Building

Built on the [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) template (Gradle 9.7 on Java 25 with RetroFuturaGradle 2.0.3, Forge 14.23.5.2847, MixinBooter 11.18). From the repository root (Gradle needs JDK 25, see the root README):

```bash
./gradlew :retro-locater:build
```

The jar: `retro-locater/build/libs/retrolocater-<version>.jar`. For development, `:retro-locater:runClient` / `:retro-locater:runServer`.
