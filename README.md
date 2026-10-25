## Retro Locater

让 Minecraft 1.12.2 原版的 `/locate` 指令也能定位**其他模组添加的结构**。

基于 [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) 模板（Java 25 运行 Gradle 9.7 + RetroFuturaGradle 2.0.3，Forge 14.23.5.2847，MixinBooter 11.18）。

**运行依赖**：[MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)（测试用的是 11.18，需要带 MixinExtras 的版本）。服务端安装即可，客户端可选（装上之后单人游戏也能用）。

### 用法

```
/locate <结构名>
```

- 原版结构名（`Village`、`Stronghold`……）照旧走原版逻辑；只有原版找不到时才会查询模组结构。
- 模组结构的 id 形如 `modid:路径/名字`，查询时**大小写不敏感**，可以写完整 id，也可以只写路径的任意后缀：`twilightforest:landscape/druid_hut/druid_doubledeck`、`druid_hut/druid_doubledeck`、`druid_doubledeck` 都行。
- `*` 是通配符，可以出现在任意位置：`/locate somemod:tower*`、`/locate druid_hut*`、`/locate *dungeon*`。会在所有匹配的结构里找最近的一个。
- Tab 补全会列出当前维度里所有已知的模组结构 id。

### 列出结构 id

服务器控制台没有 Tab 补全，可以用：

```
/retrolocate list [过滤词] [维度 ID]
```

- 不带参数：列出当前维度（控制台是主世界）所有能定位的结构 id，每个后面注明来源：`predicted`（按种子预测，未探索区域也能找到）、`recorded xN`（生成时记录下来的 N 处）、或者兼容模块的名字（比如 `Recurrent Complex`）。
- 过滤词不带 `*` 时，列出**包含**该词的 id（方便浏览），比如 `/retrolocate list dragon`；带 `*` 时和 `/locate` 的匹配规则一样，比如 `/retrolocate list reccomplex:Stone*`。
- 第三个参数指定维度，比如 `/retrolocate list * 7` 列出暮色森林里的结构，`/retrolocate list maze 7` 只看名字里带 maze 的。没人在的维度会被加载。
- 权限等级和 `/locate` 一样（2）。

### 工作原理（通用方案）

1.12.2 的 `/locate` 最终调用 `WorldServer#findNearestStructure`，它只会去问当前维度的区块生成器，而区块生成器只认识自己的结构名。本模组在该方法返回 `null` 时追加查询以下几个来源，取水平距离最近的结果：

| 来源 | 覆盖的结构 | 能否找到未探索区域 | id 格式 |
| --- | --- | --- | --- |
| **MapGenStructure 发现** | 用原版 `MapGenStructure` 体系写的结构 | ✅ 可以，按种子预测 | `modid:getStructureName()` |
| **结构模板记录** | 通过 `TemplateManager` 加载 `.nbt` 模板放置的结构 | ❌ 只能找到已生成区块中的 | `modid:模板路径` |
| **生成步骤捕获** | `IWorldGenerator`、Forge 地形事件监听器（`PopulateChunkEvent`、`DecorateBiomeEvent`…）、模组自己的 `WorldGenerator` 子类 | ❌ 只能找到已生成区块中的 | `modid:类名` |
| **API** | 其他模组/兼容代码主动注册的定位器或记录 | 取决于实现 | 自定义 |

- **MapGenStructure**：每个 `MapGenStructure` 都必须实现 `getNearestStructurePos`。实例通过三种途径找到：本次运行中调用过 `generateStructure` 的实例；当前维度区块生成器字段里持有的实例（包括集合、Map、数组里的）；以及存档里记下的、曾在该维度生成过的 MapGen 类的现存实例（构造函数被 Mixin 登记）。这样重启服务器之后，不生成新区块也能定位。如果一个 MapGen 只是包着另一个同名 MapGen 并转发调用（Recurrent Complex 就这样包装了原版的村庄、要塞等），id 归被包装的那个所属的模组。匹配上之后会先用结构自己的名字和 `modid:名字` 再问一遍区块生成器（例如暮色森林的生成器只认 `twilightforest:hedge_maze`，它自己的答案比 MapGen 的更准），问不到再调用 MapGen 本身。
- **模板**：给 `TemplateManager#get` 返回的 `Template` 打上 id，在 `Template#addBlocksToWorld` 时把放置包围盒记录下来（默认只记录区块填充期间的放置，排除结构方块、道具召唤建筑等）。
- **生成步骤捕获**：统计每个生成步骤通过 `World#setBlockState` 放下的“人造”方块（排除空气、液体、植物、树叶、矿石和自然地形方块）。数量和密度都过阈值，或者数量特别多（默认 2000），才算结构。
  - 步骤可以嵌套。核心转换器会给所有模组 `WorldGenerator#generate(World, Random, BlockPos)` 包上一层，所以方块会算到最内层的结构类头上：例如冰与火的 `WorldGenFireDragonCave`、`WorldGenGorgonTemple`，而不是笼统的 `WorldGenEvents`。内层步骤不够格时，方块交给外层继续累计。原版的 `WorldGenerator`（树、矿脉……）不包装，它们放的方块归调用它的模组代码。
  - 区块填充期间会压入屏障帧，连带生成的邻近区块不会被算到当前步骤头上。
- 记录的结构按维度保存在存档的 `data/retrolocater_structures.dat` 中，同一结构相近的多个部件会合并为一个包围盒。

> 记录类来源只对**安装本模组之后**生成的区块有效。

### 实测（Forge 14.23.5.2860 正式环境，固定种子，预生成约 2400 个主世界区块 + 235 个暮色森林区块）

| 模组 | 能定位的 id（示例） | 来源 |
| --- | --- | --- |
| Twilight Forest 3.11.1021 | `hedge_maze`、`lich_tower`、`dark_tower`…（未探索区域也行）；`druid_hut*`、`TFGenHollowStump`、`TFGenMonolith` | MapGen + 模板 + 生成步骤 |
| Ice and Fire 1.9.1 | `WorldGenFireDragonCave`、`WorldGenFireDragonRoosts`、`gorgon_temple`、`WorldGenSirenIsland` | 生成步骤 + 模板 |
| Quark r1.6-179 | `pirate_ship`、`archaeologist_house`、`dungeon_*`、`VariedDungeons` | 模板 + 生成步骤 |
| Recurrent Complex 1.4.8.7 | `ShrineSmallFire`、`SmallAbandonedMine`、`UndergroundCultChamber`、`MeteorSite`；暮色森林里的 `StoneMazeBig`、`StoneMazeEndChest`、`ForestBeacon` | 专门兼容（读 ReC 自己的生成记录） |
| Roguelike Dungeons 1.8.0 | `roguelike:DungeonGenerator` | 生成步骤（大结构规则） |
| Ruins | `ruins:RuinsMod$RuinsWorldGenerator`（笼统） | 生成步骤 |
| Mowzie's Mobs 1.5.8 | `mowziesmobs:MowzieWorldGenerator` | 生成步骤 |
| Tinkers' Construct 2.13.0.183 | `tconstruct:SlimeIslandGenerator` | 生成步骤（`forcedGenerators` 默认项） |

测试中的误判 `quark:SpeleothemGenerator`（钟乳石）和 `iceandfire:WorldGenRoostBoulder`（龙巢旁的巨石）已默认加进 `disabledGenerators`。`quark:UndergroundBiomes`（地下生物群系）保留，它也算一种有意义的地点。Ruins 用自己的结构格式，目前只能按模组笼统定位。

### 专门兼容

**Recurrent Complex**：ReC 的结构全是两个地形事件处理器放的，通用捕获只能叫它们 `reccomplex:RCForgeEventHandler`。但 ReC 自己会在每个维度的存档里（`data/reccomplex-structuredata.dat`）记下每个生成过的结构的 id 和包围盒，本模组直接读取它：

- id 为 `reccomplex:<ReC 结构名>`，例如 `/locate ShrineSmallFire`、`/locate reccomplex:SmallAbandonedMine`。
- ReC 从安装起就在记录，所以**在装本模组之前生成的 ReC 结构也能找到**。
- ReC 把树、蘑菇也当成“结构”生成（`BirchTree1`、`GenericTree3`……，数量占绝大多数）。只通过“生物群系装饰”或“树苗”方式生成的结构默认隐藏，可用 `compat.recurrentComplexDecorations` 打开。
- 兼容生效时，旧的笼统 id `reccomplex:RC*EventHandler` 自动停用，已有的记录也会隐藏。
- `reccomplex:*` 往往会返回某个很常见的小结构（比如 ReC 自带的石堆 `StonePlantBoulder`），建议写具体结构名。
- 通过反射读取，不需要编译依赖；ReC 内部结构对不上时只会在日志里警告，然后退回通用捕获。

### 配置

`config/retrolocater.cfg`：

- `general.disabledStructures`：永不定位/记录的结构 id，支持 `*` 通配。`disabledGenerators` 里的 id 也会一并隐藏。默认 `twilightforest:no_feature`（暮色森林表示“这里没有结构”的占位项）。
- `mapGenStructures.enabled`
- `templates.enabled` / `onlyDuringWorldGen` / `includeVanilla`
- `worldGenerators`
  - `enabled`
  - `minBlocks`（默认 48）/ `minDensity`（默认 0.08）/ `largeStructureBlocks`（默认 2000，达到这个数量就不看密度）
  - `disabledGenerators`：忽略的生成器，按 id 或完整类名，支持通配。默认 `quark:SpeleothemGenerator`、`iceandfire:WorldGenRoostBoulder`
  - `forcedGenerators`：把泥土、草、树叶等“自然”方块也计入的生成器，适合用自然方块搭的结构，默认 `tconstruct:SlimeIslandGenerator`
  - `logCandidates`：把每个放了方块的生成步骤（数量、尺寸、密度、是否记录）打到日志里，方便调阈值
- `compat`
  - `recurrentComplex`（默认开，改动需重启）
  - `recurrentComplexDecorations`（默认关）

> Forge 的配置文件只会给**缺失**的项写入默认值。已经生成过配置文件的旧存档，需要手动把新的默认项加进 `disabledGenerators`，或者删掉这一项让它重新生成。

### API

```java
// 能按种子预测位置的结构
RetroLocaterAPI.registerLocator("mymod:castle", (world, origin, findUnexplored) -> findCastle(world, origin));

// 生成时主动登记
RetroLocaterAPI.recordStructure(world, "mymod:castle", boundingBox);

// 运行时才知道有哪些 id 的结构来源（Recurrent Complex 兼容就是这样实现的）
RetroLocaterAPI.registerSource(new IStructureSource() { ... });
```

### 构建

需要 **JDK 25** 运行 Gradle（RetroFuturaGradle 2.0.3 本身就是用 Java 25 编译的；模组代码仍以 Java 8 编译，Java 8 工具链由 Gradle 自动下载）。

```bash
./gradlew build
```

产物：`build/libs/retrolocater-<版本>.jar`。开发环境可用 `runClient` / `runServer`。
