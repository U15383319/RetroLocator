## Retro Locator Almanac (Minecraft 1.7.10)

Structure, biome, and POI finding for Minecraft 1.7.10, built on [RetroFuturaGradle](https://github.com/GTNewHorizons/RetroFuturaGradle) + [UniMixins](https://github.com/LegacyModdingMC/UniMixins).

| Mod | Folder | What it does |
| --- | --- | --- |
| **Retro Locator Almanac** | [retro-locater](retro-locater) | Brings `/locate` to Minecraft 1.7.10 with `/locate structure`, `/locate biome` (modded biomes included), `/locate poi` (portals, spawners, and tracked unopened loot chests), and `/retrolocate`. Can be installed on the server only. |

### Building

Gradle needs **JDK 25** (RetroFuturaGradle 2.0.3 itself runs on Java 25); the mods are compiled for Java 8 using a Java 8 toolchain.

```bash
./gradlew build
./gradlew :retro-locater:build
./gradlew :retro-locater:runClient
```

### License

Released under the [GNU LGPL 3.0](COPYING.LESSER) on top of the [GNU GPL 3.0](COPYING).
