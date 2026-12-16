## Retro Locator Almanac and its compasses

Structure and biome finding for Minecraft 1.12.2, built on the [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) template.

| Mod | Folder | What it does |
| --- | --- | --- |
| **Retro Locator Almanac** | [retro-locater](retro-locater) | Lets `/locate` find structures added by other mods, and adds `/locate structure`, `/locate biome` (modded biomes included) and `/locate poi`. Can be installed on the server only. |
| **Retro Structure Compass: Weathered** | [retro-structure-compass](retro-structure-compass) | Choose a structure and the needle points to the nearest one. Requires Retro Locator Almanac; install on both client and server. |
| **Retro Biome Compass: Verdant** | [retro-biome-compass](retro-biome-compass) | Choose a biome and the needle points to the nearest place with it, unexplored areas included. Requires Retro Locator Almanac; install on both client and server. |
| **Retro Loot Compass: Gilded** | [retro-loot-compass](retro-loot-compass) | Points to the nearest loot chest you haven't opened yet, with Lootr support. Needs neither of the others; install on both client and server. |

### Building

Gradle needs **JDK 25** (RetroFuturaGradle 2.0.3 itself is compiled for Java 25); the mods are still compiled for Java 8, with a Java 8 toolchain Gradle downloads by itself.

```bash
./gradlew build                                  # every mod
./gradlew :retro-locater:build                   # Retro Locator Almanac only
./gradlew :retro-structure-compass:runClient     # development client with Retro Locator Almanac
```

The jars end up in each mod's `build/libs`.

### Layout

- Root: the Gradle wrapper, `settings.gradle`, `build.gradle` declaring the plugin versions, and the shared `gradle/scripts/helpers.gradle` and `publishing.gradle`.
- Each mod's folder: the template's `build.gradle`, its own `gradle.properties` (mod id, version, mixin/coremod switches...), `gradle/scripts/dependencies.gradle`, sources and CHANGELOG.
- `.github/workflows/deploy.yml` is still the template's, written for a single project; it needs adapting to the four mods before use.

### License

All four mods are released under [All Rights Reserved](LICENSE). Source code is publicly viewable for transparency and compatibility reference. Free modpacks, resource/language packs, config/recipe tweaks, and integration via `RetroLocaterAPI` are permitted without asking; re-uploading, modifying, or redistributing modified builds is not permitted without prior written permission. The `LICENSE` file is also included in every mod jar's `META-INF`.
