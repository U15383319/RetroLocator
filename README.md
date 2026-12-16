## Retro Locator Almanac and its compasses (Minecraft 1.7.10)

Structure, biome, and unopened loot locating for **Minecraft 1.7.10**, built with **RetroFuturaGradle 2.0.3** and **UniMixins 0.3.1**.

| Mod | Folder | What it does |
| --- | --- | --- |
| **Retro Locator Almanac** | [retro-locater](retro-locater) | Brings `/locate structure`, `/locate biome` (modded biomes included), and `/locate poi` (nether portals, mob spawners, unopened loot chests/minecarts) to 1.7.10, with modded structure recording and seed prediction. Requires **UniMixins**. Can be installed on the server only. |
| **Retro Structure Compass: Weathered** | [retro-structure-compass](retro-structure-compass) | Choose a structure and the needle points to the nearest one, with visited history and optional JourneyMap 5.x/6.x waypoints. Requires Retro Locator Almanac; install on both client and server. |
| **Retro Biome Compass: Verdant** | [retro-biome-compass](retro-biome-compass) | Choose a biome and the needle points to the nearest patch (unexplored areas included), with connected-region visited history. Requires Retro Locator Almanac; install on both client and server. |
| **Retro Loot Compass: Gilded** | [retro-loot-compass](retro-loot-compass) | Points to the nearest unopened loot chest or minecart tracked by Retro Locator Almanac, with through-wall gold highlighting. Requires Retro Locator Almanac (1.7.10 lacks vanilla loot tables, so unopened-chest tracking lives in Retro Locator Almanac); install on both client and server. |

### Building

Gradle needs **JDK 25** (RetroFuturaGradle 2.0.3 is compiled for Java 25); all four mods compile for **Java 8** using a Java 8 toolchain automatically provisioned by Gradle.

```bash
./gradlew build                                  # build and test all four mods
./gradlew :retro-locater:build                   # Retro Locator Almanac only
./gradlew :retro-structure-compass:runClient     # dev client with Retro Locator Almanac
./gradlew :retro-locater:runServer               # dev server
```

Built jars are placed in each subproject's `build/libs/` (`<modid>-1.7.10-<version>.jar`).

### Layout

- Root: Gradle wrapper, `settings.gradle`, `build.gradle`, and shared `gradle/scripts/helpers.gradle` / `publishing.gradle`.
- Subprojects: each mod has its own `build.gradle`, `gradle.properties`, `tags.properties`, `gradle/scripts/dependencies.gradle`, sources, assets, and tests.

### License

All four mods are released under [All Rights Reserved](LICENSE). Source code is publicly viewable for transparency and compatibility reference. Free modpacks, resource/language packs, config/recipe tweaks, and integration via `RetroLocaterAPI` are permitted without asking; re-uploading, modifying, or redistributing modified builds is not permitted without prior written permission. The `LICENSE` file is also included in every mod jar's `META-INF`.
