## Retro Locator Almanac (1.7.10)

Brings modern `/locate` to **Minecraft 1.7.10**: find vanilla and modded **structures**, **biomes** (including unexplored chunks and modded dimensions), and **POIs** (nether portals, mob spawners, and unopened loot chests / chest minecarts).

**Requires** [UniMixins](https://github.com/LegacyModdingMC/UniMixins) (tested with `0.1.22` and `0.3.1`, providing GTNHMixins + MixinExtras). Install on the server (and client for single-player).

### Commands

```
/locate <structure>
/locate structure <structure> [default|predict|confirm|generated]
/locate biome <biome>
/locate poi nether_portal
/locate poi spawner [mob]
/locate poi loot_chest [category]

/retrolocate structure list [filter] [dimension]
/retrolocate structure predictions <structure> [count] [dimension]
/retrolocate structure verify <structure> [radius] [dimension]
/retrolocate biome list [filter] [dimension]
```

- Supports case-insensitive names, tail matching without namespace, and `*` wildcards.
- Clicking a coordinate message suggests `/tp <player> x y z`.
- **Unopened loot tracking (1.7.10)**: 1.7.10 lacks 1.9+ `ILootContainer`/LootTables; this mod hooks `ChestGenHooks#getItems` + `WeightedRandomChestContent#generateChestContents/generateDispenserContents` plus a post-populate fallback scan for non-empty chests, and clears containers as soon as any player opens or breaks them.

### Supported 1.7.10 Mods

- **Vanilla & `MapGenStructure` mods**: exact O(rings²) grid/region replay for Villages, Temples, Strongholds, Nether Fortresses, and exact seed replay for Mineshafts & custom `MapGenStructure` generators (including unexplored chunks).
- **The Twilight Forest**: exact deterministic `TFFeature` 16×16-chunk region lookup for all major landmarks.
- **Et Futurum Requiem**: exact Ocean Monument grid locator (`etfuturum:ocean_monument`) + Amethyst Geode seed predictor (`etfuturum:WorldGenGeode`).
- **Galacticraft**: exact `44×44` chunk grid locator for Moon/Mars/addon planet boss dungeons (`GalacticraftCore:dungeon`), plus automatic `MapGenReplay` for Moon Villages (`MapGenVillageMoon`).
- **Tinkers' Construct**: exact floating slime island seed predictor (`TConstruct:SlimeIslandGen`).
- **Roguelike Dungeons** & **Doomlike Dungeons**: seed predictors for unexplored dungeons.
- **Applied Energistics 2 (GTNH / Unofficial 1.7.10)**: deterministic grid meteorite predictor (`appliedenergistics2:MeteoriteWorldGen`).
- **Battle Towers** & **Recurrent Complex**: reads generated structures directly from each mod's own world data (including structures generated before this mod was installed).
- **Modded Village Pieces**: replays `VillagerRegistry` village layouts deterministically (Tinkers' Construct, Thaumcraft, Railcraft, Forestry, Witchery, Immersive Engineering, BuildCraft, etc.).
- **Any other `IWorldGenerator` / `WorldGenerator` mod**: automatically captured via ASM + Mixin as chunks generate (with built-in whitelist for Thaumcraft 4, Witchery, Et Futurum, Chocolate Quest, AE2).

See [docs/compatibility.md](docs/compatibility.md) for mod integration details, [docs/reliability.md](docs/reliability.md) for 1.7.10 empirical verification data & reliability tiers, and [docs/modpacks.md](docs/modpacks.md) for popular 1.7.10 modpack version & UniMixins compatibility audits.

### Configuration

`config/retrolocater.cfg` covers structure blacklists, world generator thresholds, biome search/list radii, POI tracking (`poi.enabled`, `poi.searchRadius`, `poi.trackWorldGenChests`), compat module toggles, and per-reliability search modes (`PREDICT` / `CONFIRM` / `GENERATED`).
