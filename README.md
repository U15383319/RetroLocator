## Retro Locater 系列

Minecraft 1.12.2 的结构/群系定位模组，基于 [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) 模板。

| 模组 | 目录 | 说明 |
| --- | --- | --- |
| **Retro Locater** | [retro-locater](retro-locater) | 让 `/locate` 能找到模组结构，支持 `/locate structure` 和 `/locate biome`（含模组群系）。可以只装在服务端。 |
| **Retro Structure Compass** | [retro-structure-compass](retro-structure-compass) | 结构罗盘：选一种结构，指针指向最近的那个。以 Retro Locater 为前置，客户端和服务端都要装。 |
| **Retro Biome Compass** | [retro-biome-compass](retro-biome-compass) | 群系罗盘：选一种群系，指针指向最近的那片，未探索区域也行。以 Retro Locater 为前置，客户端和服务端都要装。 |
| **Retro Loot Compass** | [retro-loot-compass](retro-loot-compass) | 战利品罗盘：指向附近你还没打开过的战利品箱，兼容 Lootr。不依赖另外两个模组，客户端和服务端都要装。 |

### 构建

需要 **JDK 25** 运行 Gradle（RetroFuturaGradle 2.0.3 本身就是用 Java 25 编译的；模组代码仍以 Java 8 编译，Java 8 工具链由 Gradle 自动下载）。

```bash
./gradlew build                                  # 所有模组都构建
./gradlew :retro-locater:build                   # 只构建 Retro Locater
./gradlew :retro-structure-compass:runClient     # 带着 Retro Locater 启动开发客户端
```

产物在各自目录的 `build/libs` 下。

### 仓库结构

- 根目录：Gradle wrapper、`settings.gradle`、统一声明插件版本的 `build.gradle`、共用的 `gradle/scripts/helpers.gradle` 和 `publishing.gradle`。
- 每个模组目录：模板的 `build.gradle`、自己的 `gradle.properties`（mod id、版本、mixin/coremod 开关等）、`gradle/scripts/dependencies.gradle`、源码和 CHANGELOG。
- `.github/workflows/deploy.yml` 还是模板原样，按单项目写的，发布前需要按多项目调整。

### 许可证

四个模组都以 [GNU LGPL 3.0](COPYING.LESSER) 发布，它是在 [GNU GPL 3.0](COPYING) 之上加的一组额外许可：别的模组可以调用本模组的接口、和它一起打包发布，不受影响；修改本模组本身再发布时，改动也要以 LGPL 3.0 公开。两份正文也打包在每个模组 jar 的 `META-INF` 里。
