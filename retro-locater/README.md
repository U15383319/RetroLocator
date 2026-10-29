## Retro Locater

让 Minecraft 1.12.2 原版的 `/locate` 指令也能定位**其他模组添加的结构**，并像高版本一样支持 `/locate biome` 查找群系（包括模组群系）。

基于 [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) 模板（Java 25 运行 Gradle 9.7 + RetroFuturaGradle 2.0.3，Forge 14.23.5.2847，MixinBooter 11.18）。

**运行依赖**：[MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)（测试用的是 11.18，需要带 MixinExtras 的版本）。服务端安装即可，客户端可选（装上之后单人游戏也能用）。

### 用法

```
/locate <结构名>              1.12 原有写法，等同于 structure
/locate structure <结构名>
/locate biome <群系名>
```

- 原版结构名（`Village`、`Stronghold`……）照旧走原版逻辑；只有原版找不到时才会查询模组结构。
- 结构和群系的 id 都形如 `modid:路径/名字`，查询时**大小写不敏感**：
  - 带 `:` 时和完整 id 比较：`twilightforest:landscape/druid_hut/druid_doubledeck`、`biomesoplenty:lavender_fields`。
  - 不带 `:` 时只和路径的任意后缀比较，不看模组名：`druid_hut/druid_doubledeck`、`druid_doubledeck`、`lavender_fields` 都行。所以 `*forest*` 不会因为 `twilightforest` 这个模组名而匹配到暮色森林的全部内容。
- `*` 是通配符，可以出现在任意位置：`/locate somemod:tower*`、`/locate druid_hut*`、`/locate biome *forest*`。会在所有匹配的结构或群系里找最近的一个。
- 群系还可以用显示名查，空格写成 `_`，比如 `/locate biome Sunflower_Plains`（注册名是 `minecraft:mutated_plains`）。
- 成功提示用的是原版的翻译文本，客户端不装本模组也会显示成自己的语言。点击提示会把 `/tp @s x ~ z` 填进聊天框。
- Tab 补全会列出 `structure` / `biome`、当前维度所有已知的结构 id，以及所有已注册的群系。

### 群系查找

群系分布完全由种子决定，本模组直接问维度的群系提供器（`BiomeProvider`），**不需要生成区块，未探索区域也能找到**。模组群系、自定义维度的群系都走同一套接口，所以一样能找。

- 按原版生成群系时的 1/4 分辨率，以 256×256 格为一块批量读取，从玩家位置一圈圈向外搜，直到不可能有更近的结果；最后再按精确坐标确认具体是哪一格。
- 搜索半径 `biomes.searchRadius`，默认 6400 格（和高版本一致），超出范围报“找不到”。
- 实测耗时（Biomes O' Plenty 世界类型）：附近就有的群系几毫秒；稀有群系几十到一百多毫秒；**整个半径内都没有**时最慢，约 1.2 秒，搜索期间服务器会卡住这么久。暮色森林同样情况约 0.45 秒。
- 生成之后才被改掉的群系（比如某些模组的腐化、仪式）不在种子算法里，查不到。

### 列出能定位的结构和群系

服务器控制台没有 Tab 补全，可以用：

```
/retrolocate structure list [过滤词] [维度 ID]
/retrolocate biome list [过滤词] [维度 ID]
```

- `structure list`：列出该维度所有能定位的结构 id，每个后面注明来源：`predicted`（按种子预测，或者模组提前规划好了，未探索区域也能找到）、`recorded xN`（生成时记录下来的 N 处）、或者兼容模块的名字（比如 `Recurrent Complex`）。
- `biome list`：在你周围（控制台是 0, 0）`biomes.listRadius` 格内（默认 2048）采样，列出出现过的群系，附带显示名和最近距离，近的在前。1.12 没有通用的办法知道一个维度到底会生成哪些群系，所以这里是“附近实际有的”，比采样范围更稀有的群系可能不在列表里，但仍然可以用 `/locate biome` 去更远的地方找。实测一次 60～200 毫秒。
- 过滤词不带 `*` 时，列出**包含**该词的项（方便浏览），比如 `/retrolocate structure list dragon`、`/retrolocate biome list forest`；带 `*` 时和 `/locate` 的匹配规则一样，比如 `/retrolocate structure list reccomplex:Stone*`。不带 `:` 时同样不看模组名。
- 第四个参数指定维度，比如 `/retrolocate biome list * -1` 列出下界的群系，`/retrolocate structure list tower 7` 列出暮色森林里名字带 tower 的结构。没人在的维度会被加载。
- 权限等级和 `/locate` 一样（2）。
- `/retrolocate structure verify <id> [半径] [维度]`：只对有“按种子预测”的结构，比对预测和实际生成的结果（见下文“专门兼容”）。
- `/retrolocate structure predictions <id> [个数] [维度]`：列出离你最近的若干个预测位置，以及每个现在的状态（还没生成 / 确实在 / 没生成），并统计个数。用来测可信度：生成这些位置周围的区域后再列一次，就知道有多少真的存在。
- `structure list` 里有可信度的预测结构会注明，例如 `predicted (reliability: high)`。

### 工作原理（通用方案）

1.12.2 的 `/locate` 最终调用 `WorldServer#findNearestStructure`，它只会去问当前维度的区块生成器，而区块生成器只认识自己的结构名。本模组在该方法返回 `null` 时追加查询以下几个来源，取水平距离最近的结果：

| 来源 | 覆盖的结构 | 能否找到未探索区域 | id 格式 |
| --- | --- | --- | --- |
| **MapGenStructure 发现** | 用原版 `MapGenStructure` 体系写的结构 | ✅ 可以，按种子预测 | `modid:getStructureName()` |
| **结构模板记录** | 通过 `TemplateManager` 加载 `.nbt` 模板放置的结构 | ❌ 只能找到已生成区块中的 | `modid:模板路径` |
| **生成步骤捕获** | `IWorldGenerator`、Forge 地形事件监听器（`PopulateChunkEvent`、`DecorateBiomeEvent`…）、模组自己的 `WorldGenerator` 子类 | ❌ 只能找到已生成区块中的 | `modid:类名` |
| **API** | 其他模组/兼容代码主动注册的定位器或记录 | 取决于实现 | 自定义 |

- **MapGenStructure**：每个 `MapGenStructure` 都必须实现 `getNearestStructurePos`。实例通过三种途径找到：本次运行中调用过 `generateStructure` 的实例；当前维度区块生成器字段里持有的实例（包括集合、Map、数组里的）；以及存档里记下的、曾在该维度生成过的 MapGen 类的现存实例（构造函数被 Mixin 登记）。这样重启服务器之后，不生成新区块也能定位。如果一个 MapGen 只是包着另一个同名 MapGen 并转发调用（Recurrent Complex 就这样包装了原版的村庄、要塞等），id 归被包装的那个所属的模组。名字里已经带命名空间的（Atum 的 `atum:pyramid`）直接用这个名字。
- **模组 MapGen 按生成过程重放**：`getNearestStructurePos` 是各模组自己写的，有的写错了：Aether 的地牢用没重新播种的随机数判断（每次查的结果都不一样），AbyssalCraft 的恐惧之地矿井和 Omothol 直接返回空。但一个区块里有没有结构，是在 `MapGenStructure#recursiveGenerate`（`final`，模组改不了）里决定的：按 `MapGenBase#generate` 的方式给随机数播种，调用 `canSpawnStructureAtCoords`，再看结构起点是否“够大”（`isSizeableStructure`）。这些都不看地形，所以本模组对**模组的** MapGen 直接重放这个过程，一圈圈往外找最近的，不再用它自己的查找方法，也不问区块生成器（它们一般只是转发 MapGen 的答案）。原版自己的结构仍走原版的查找，唯独**原版矿井**例外：原版 1.12 找矿井时用 `x ^ z ^ 种子` 播种，和生成时的公式不同，`/locate Mineshaft` 给的位置其实没有矿井；本模组把它也换成重放（YUNG's Better Mineshafts 等继承原版矿井查找的也一起修好）。重写了 `MapGenBase#generate` 的生成器按别的方式决定，不重放，照旧调用它自己的查找。
  - 实测（新世界，在已生成区域里逐个区块比对“重放说有起点”和“实际生成的起点”）：原版矿井 50/50、村庄 3/3、海底神殿 1/1；暮色森林各种结构全部一致（空心树 22/22、娜迦庭院 3/3、巫妖塔 2/2……）；Aether 黄金地牢 1/1、巨型寒冷云团 93/93；Better Mineshafts 13/13；恐惧之地矿井 1/1、Omothol 1/1；Atum 陵墓 33/33、金字塔 7/7、灯塔 5/5、长颈鹿陵墓 2/2，遗迹 101 个里 97 个一致（另外 4 个挨着金字塔：遗迹会避开“已经生成的”金字塔，取决于生成顺序）。
  - Atum 的结构起点把“是否有效”存在一个不存档的字段里，从存档读回来的起点都显示“无效”；这时以重放的结果为准。
  - 耗时：一般几十到一百多毫秒，查过的区块会缓存；找不到时搜完整个半径（`predictionSearchRadius`，默认 4096 格）约 0.5 秒。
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
| The Aether 1.5.4.1 | `aether_legacy:GoldDungeon`、`SilverDungeon`、`cold_aercloud`（未探索区域也行） | MapGen（重放） |
| Atum 2 2.0.20 | `atum:pyramid`、`tomb`、`ruin`、`lighthouse`、`girafi_tomb`（未探索区域也行）；`atum:ruins/ruin*`、`atum:fossils/*`、`WorldGenAtumDungeons` | MapGen（重放）+ 模板 + 生成步骤 |
| AbyssalCraft 1.11.3 | `AbyStronghold`、`Dreadlands_Mineshaft`、`Omothol`（未探索区域也行）；Omothol 城的建筑、杰扎哈神殿、修格斯巢穴、暗域的神龛和遗迹 | MapGen（重放）+ 模板 + 生成步骤 |
| The Betweenlands 3.9.6 | `WorldGenSludgeWormDungeon`、`WorldGenUndergroundRuins`、`WorldGenTarPoolDungeon`、`WorldGenWightFortress`… | 生成步骤（结构和树、矿共用一串随机数，没法预测） |
| YUNG's Better Mineshafts 2.2.1 | `bettermineshafts:Mineshaft`（替换原版矿井，`/locate Mineshaft` 也能找到；未探索区域也行） | MapGen（重放） |

测试中的误判 `quark:SpeleothemGenerator`（钟乳石）和 `iceandfire:WorldGenRoostBoulder`（龙巢旁的巨石）已默认加进 `disabledGenerators`。`quark:UndergroundBiomes`（地下生物群系）保留，它也算一种有意义的地点。Ruins 用自己的结构格式，目前只能按模组笼统定位。

### 专门兼容

**Recurrent Complex**：ReC 的结构全是两个地形事件处理器放的，通用捕获只能叫它们 `reccomplex:RCForgeEventHandler`。但 ReC 自己会在每个维度的存档里（`data/reccomplex-structuredata.dat`）记下每个生成过的结构的 id 和包围盒，本模组直接读取它：

- id 为 `reccomplex:<ReC 结构名>`，例如 `/locate ShrineSmallFire`、`/locate reccomplex:SmallAbandonedMine`。
- ReC 从安装起就在记录，所以**在装本模组之前生成的 ReC 结构也能找到**。
- ReC 把树、蘑菇也当成“结构”生成（`BirchTree1`、`GenericTree3`……，数量占绝大多数）。只通过“生物群系装饰”或“树苗”方式生成的结构默认隐藏，可用 `compat.recurrentComplexDecorations` 打开。
- 兼容生效时，旧的笼统 id `reccomplex:RC*EventHandler` 自动停用，已有的记录也会隐藏。
- `reccomplex:*` 往往会返回某个很常见的小结构（比如 ReC 自带的石堆 `StonePlantBoulder`），建议写具体结构名。
- 通过反射读取，不需要编译依赖；ReC 内部结构对不上时只会在日志里警告，然后退回通用捕获。

**其他模组自己的记录和规划**：下面这些模组自己会记下（或者提前规划好）结构的位置，本模组直接读取。同样通过反射，不需要编译依赖，内部结构对不上时只在日志里警告，然后退回通用记录。

| 模组 | id | 未探索区域 | 说明 |
| --- | --- | --- | --- |
| Lycanites Mobs 2.0.8 | `lycanitesmobs:<地牢>`，如 `lycanitesmobs:lushtomb` | ✅ 精确 | 某个区块生成时附近没有地牢，Lycanites 会**立刻**在东南西北 170 个区块（约 2700 格）外各规划一个，把种类和布局存进存档，之后随着那些区块生成一块块建出来。读这份规划就能知道还没建的地牢的确切位置和种类。规划时找不到合适地牢的方向（比如海上）不会有。实测：规划在 (-185, -2665) 的繁茂古墓，生成那片区域后确实在那里开建 |
| 村庄里的模组组件 | 组件的注册名，如 Waystones 的 `waystones:village_waystone` | ✅ 精确 | 村庄的整个布局，包括其他模组通过 `VillagerRegistry` 加进去的组件，都由种子和群系决定，地形只影响高度。没生成的村庄按原版生成时完全相同的方式算出布局，看里面有没有这个组件；已生成的直接读。实测（Waystones 4.1.0）：生成前算出 ±1250 格内 7 个村庄传送石，生成后 7 处传送石全部对上，没有多也没有少 |
| Electroblob's Wizardry 4.3 | `ebwizardry:WorldGenWizardTower` 等 | ✅ 预测，见下文 | 它把生成过的每个结构存在存档里，读出来后装本模组之前生成的也能找到。按模板分的 id（`ebwizardry:wizard_tower_0`……）隐藏，统一按种类 |
| Battle Towers | `battletowers:battle_tower` | ❌ | 哪个区块离已有的塔都超过 196 格（默认）就放一座，位置完全取决于探索顺序，没法预测。读它自己的塔列表（存档里的 `BattletowerPositionsFile.txt`），装本模组之前生成的也能找到 |
| Chocolate Quest Repoured 2.8.0B | `cqrepoured:<地牢>`，如 `cqrepoured:Castle`、`cqrepoured:Outpost` | ✅ 精确 | CQR 在区块填充之后才分批建造地牢，通用记录看不到。已生成的读它自己的地牢记录（装本模组之前生成的也有）；没生成的直接调用 CQR 自己的选址方法（`WorldDungeonGenerator#getDungeonAt`）逐个区块问，和它的 `/cqr_locate_dungeon` 一样：它按种子和区块坐标的随机数、网格、群系和配置决定，不看地形。只有“每个世界限几个”或“要等另一种地牢先生成”的地牢取决于生成顺序。实测：生成前算出 70 个区块内 18 个地牢，生成后范围内的 14 个全部在那里、种类也对 |
| Astral Sorcery 1.10 | `astralsorcery:ancient_shrine`、`desert_shrine`、`small_shrine`、`treasure_shrine`、`small_ruin` | ❌ | 每个区块的几率取决于离最近的同类有多远，附近一个都没有时第一个合格的区块必定生成，同样取决于探索顺序。读它自己的结构记录，能分出具体种类（通用记录只能看到笼统的 `AstralWorldGenerator`），装本模组之前生成的也能找到 |

- 能找未探索区域的，在 `/retrolocate structure list` 里也标 `predicted`；但它们是**精确**的，`/locate` 不加“可能不存在”，也没有可信度档位。
- 兼容生效时，对应的笼统 id（`lycanitesmobs:WorldGeneratorDungeon`、`battletowers:WorldGenHandler`、`astralsorcery:AstralWorldGenerator`，以及 Waystones 沙漠村庄单独的模板 `waystones:desert_village_waystone`）自动停用。
- 配置里每项都能单独关掉（见“配置”）。

**按种子预测**：下面这些结构原本只能找到已生成的，现在也能在**未探索区域**找到。做法是照着模组自己的代码，在不生成地形的情况下重放它的选址判断：

- Forge 在每个区块调用每个模组生成器之前，都用“世界种子 + 区块坐标”重置随机数，所以生成器在某个区块里掷出的随机数可以提前算出来；群系也能只靠种子算出来。只要模组“掷骰子 + 看群系”就能决定位置，就能预测。
- 有些模组掷完骰子还要看地形（脚下是不是实心、那里是不是洞穴、有没有岩浆），这一步没法提前算，所以这类预测**可能不存在**，见下面的命中率。
- 支持的结构：

| 模组 | 结构（id） | 怎么推算 |
| --- | --- | --- |
| 匠魂 | 粘液岛 `tconstruct:SlimeIslandGenerator`、岩浆岛 `tconstruct:MagmaSlimeIslandGenerator` | 抽一个种子、掷一次概率，岛的水平位置完全由这个种子决定。岩浆岛还要求起点是岩浆 |
| 冰与火 | 火/冰龙穴、火/冰龙巢、蛇发女妖神殿、塞壬岛、独眼巨人洞、小精灵村、蚁巢、陵墓、九头蛇洞（`iceandfire:WorldGen…`、`iceandfire:MapGenPixieVillage`） | 这些都在同一个生成器里按顺序掷同一个随机数，按群系决定掷不掷。把整条链按原样重放一遍，一次得出这个区块所有结构 |
| Quark | 海盗船、考古学家小屋、下界化石、地下群系（9 种，`quark:UndergroundBiomeLush` 等，也可以用 `quark:UndergroundBiomes` 找任意一种） | 海盗船、小屋、化石：掷概率、随机选一列；地下群系：每种用自己的种子选出“源点”，源点的群系对就生成，直接调用 Quark 自己的方法 |
| Mowzie's Mobs | 铁魔像房间 `mowziesmobs:MowzieWorldGenerator`、巴拉科亚村 `mowziesmobs:ServerEventHandler` | 和原版村庄一样的网格：每格用种子选一个点，再掷概率、看群系。村庄用的是区块生成器的“填充”随机数，只支持原版主世界、超平坦和 BoP 的主世界 |
| Roguelike Dungeons | 地牢 `roguelike:DungeonGenerator` | 网格 + 概率选出区块，然后在离它 40~100 格的地方随机试 50 个点，第一个群系合适、300 格内没有要塞的点就是预测位置。地形不合格时它会换下一个点，所以实际地牢可能离预测点最多 200 格；生成后罗盘会改指真正的位置 |
| Doomlike Dungeons | 地牢 `dldungeonsjbg:GenerationHandler` | 按网格（格子大小由频率配置决定）每格用“种子 + 维度 + 格子”播种的随机数选一个中心区块，排除配置里的群系和出生点附近，再按中心的群系选主题，没有合适主题的不建。都不看地形，所以是精确的；地牢随着周围最多 6 个区块生成一块块建出来 |
| Electroblob's Wizardry | 法师塔、方尖碑、神龛、图书馆遗迹、地下图书馆遗迹（`ebwizardry:WorldGenWizardTower`、`WorldGenObelisk`、`WorldGenShrine`、`WorldGenLibraryRuins`、`WorldGenUndergroundLibraryRuins`） | 每种用 Forge 的区块随机数加上自己的常数重新播种，掷一次稀有度（地上的图书馆还要森林、丛林或沼泽），选模板、旋转、镜像，然后在区块里试 10 个点。第一个点精确预测；地形（地面平不平、水多不多，地下图书馆要旁边正好有空洞）决定 10 个点里有没有合格的 |

- 预测以和记录相同的 id 注册，`/locate`、罗盘取预测和记录里最近的一个；已经生成并记录下来的，直接用记录的真实位置。
- **只在可能生成的维度出现**：每种预测都按模组自己的配置（开关、维度黑白名单）和群系判断这个维度能不能生成，不能的就不出现在 `/retrolocate structure list` 和罗盘列表里，`/locate` 也不去找。原版下界、末地只有一种群系，判断是准确的；其他维度（比如暮色森林）只要配置允许就会列出，因为不生成地形就没法知道那里有哪些群系。
- **标明是预测**：`/locate` 的结果如果只是这种预测、那里还没生成，提示后面会加一句灰字“（预测位置，那里还没生成，可能不存在；可信度：高）”。这句话由服务器按玩家客户端的语言选中文或英文，所以客户端不装本模组也能看懂；控制台是英文。原版结构、MapGen 结构、已记录的结构不加。
- **可信度**：每种预测都标了一个档位，表示“预测的位置上结构真的存在的比例”，也就是跟着去能不能找到（不管漏报）：
  - **高**：八成以上；**中**：四到八成；**低**：四成以下；**未知**：没有依据。
  - 档位写在代码里，依据是下面的实测，不在玩家的世界里统计。受探索顺序影响大的会注明“取决于探索方式”。
  - 每种预测都记着实测时的模组版本（冰与火 1.9.1 和 RLCraft 版 2.2.9、Quark r1.6-179、Mowzie's Mobs 1.5.8、Roguelike Dungeons 1.8.0 和 Fnar 版 2.4.6、匠魂 1.12.2-2.13.0.183、Electroblob's Wizardry 4.3.19、Doomlike Dungeons 1.14.17）。装的版本不同时**照常预测**，然后看它决定结构位置的方式变没变：
    - 启动时读出模组里被重放的那几个方法（例如冰与火的 `WorldGenEvents.generate`），算一个“逻辑指纹”（指令、常量、跳转和模组自己的成员名的哈希，不含调试信息），和实测版本的指纹比较。
    - **相同**：版本号虽然不同，但决定方式没变，沿用实测的档位，并注明“版本与实测不同（实测于 r1.6-179，当前 r1.6-178），但逻辑相同”。实测过 Quark r1.6-178：海盗船、地下群系等的指纹都和 r1.6-179 相同。
    - **不同**（或读不出来）：可信度显示为“未知”，并注明实测版本和当前版本。
    - 只比对被重放的方法，它们调用的其他方法有变化时发现不了；反过来，同一个方法里和结构无关的改动（比如冰与火的矿石生成）也会让指纹不同，这时只是保守地显示“未知”。指纹只在版本号不同时才用，开发环境里 Minecraft 自身方法的名字不同，指纹会不一样，但开发环境用的就是实测版本，不受影响。
    - 控制台的 `/retrolocate structure predictions` 会显示当前的指纹，调试日志里也有每种预测的当前指纹和实测指纹。
  - 公开接口：`RetroLocaterAPI.predictionReliability(world, 查询, 位置)` 返回某个查到的位置背后那条预测的可信度，`StructureEntry#getReliability()` 给出列表里每种预测结构的可信度。
- **被观察过的区块**：本模组会记下自己在场时填充过的每个区块（每个区块 1 比特）。如果预测的位置落在这样的区块里却没有记录到结构，说明模组最终没有生成它，`/locate` 会跳过。匠魂的岛要等周围 8 个区块也生成完才算数（见下文）。未探索区域、装本模组之前生成的区块不受影响。
- **记录**：这些模组里“只放这一种结构”的生成器，放的每个方块都计入、不看大小和密度。否则小精灵村（分散的小房子）、九头蛇洞、蚁巢（大多是“泥土类”方块）会被当成装饰丢掉。只要装了对应模组就生效，和预测是否开启、这个版本能不能预测无关，所以关掉预测或者装了不支持的版本，生成过的这些结构照样找得到。
- **只在“全部确认”时用的预测**：考古学家小屋、下界化石、铁魔像房间、岩浆岛，冰与火 RLCraft 版的蛇发女妖神殿（`iceandfire:gorgon_temple`，要求中心和四个角下面都是实心方块，实测 26 个预测一个都没建成），以及 Wizardry 的地下图书馆遗迹（要求旁边正好有洞穴，实测 36 个预测只有 5 个建成）。它们**算得准**（实测真实生成的全都预测到了），但地形会否决绝大多数预测，实测只有不到五分之一真的存在：小屋要求随机高度上正好是洞穴，化石要求下面是岩浆，铁魔像要求地下有洞穴墙壁，岩浆岛要求起点是开阔的岩浆。直接给出这些预测，玩家多半会扑空，所以它们默认放在 `confirmOnlyPredictions` 里：只有选了**全部确认**的搜索（`confirmMode` 为 `PLAYER_CHOICE`）才用这些预测，把候选位置真的生成出来，直到确认一处真的存在，或者试满 `confirmMaxCandidates` 处放弃；其他搜索（只预测、按服务器设置、`OFF` 和 `CONFIGURED` 的服务器）只找已经生成的。在 `/retrolocate structure list` 里它们标为 `predicted when confirming all`，罗盘列表里注明“选‘全部确认’时才找未探索区域”。想让它们和其他预测一样，从这个列表删掉即可；想彻底不预测，放进 `disabledPredictions`。
- 搜索：从玩家所在区块一圈圈往外问“这里会不会生成”，找到最近的就停。每个区块只查一列的群系（不触发生成），冰与火还会先用 1/4 分辨率的群系图整片粗筛，结构所需的群系附近根本没有的区块直接跳过。实测冷启动（缓存为空）时每种结构都在 0.7 秒内找到；4096 格内一个都没有的（这个种子的丛林地下群系），整片 26 万个区块搜完用了 0.26 秒。

实测分两种：

- **连片生成**：新世界，种子 `predictall`，主世界 `/forge gen` 预生成 2.1 万个区块（约 ±1250 格），下界 2800 个区块，各模组默认配置。能同时看到漏报和多报，受探索顺序影响的结构以它为准。
- **定点生成**：同一个种子的另一个新世界，用 `/retrolocate structure predictions` 列出最近的 15 个预测，只生成每个预测点周围 5×5 个区块，再看有几个真的存在。便宜，适合稀有结构；但这样生成时“离上一个同类 150 格”这类规则很少触发，数字会偏高。

“预测了但没生成”在被观察过的区块里都会被 `/locate` 跳过。

| 结构 | 可信度 | 连片生成：实际生成 / 其中被预测到 / 预测了但没生成 | 定点生成：真的存在 |
| --- | --- | --- | --- |
| 冰与火蛇发女妖神殿 | 高 | 12 / **12** / 0 | |
| 冰与火塞壬岛 | 高 | 14 / **14** / 1 | |
| 冰与火小精灵村 | 高 | 5 / **5** / 1 | 13/15 |
| 冰与火火龙巢 | 高 | 22 / **22** / 1 | |
| 冰与火冰龙巢 | 高 | 0 / 0 / 0 | 15/15 |
| 冰与火陵墓 | 高 | 0 / 0 / 0 | 15/15 |
| Quark 海盗船 | 高 | 1 / **1** / 0 | 15/15 |
| Quark 地下群系（各种） | 高 | 270 个预测里 265 个对上 | |
| Mowzie 巴拉科亚村 | 高 | 2 / **2** / 0 | 14/15 |
| Wizardry 方尖碑 | 高 | 23 / **23** / 4 | 15/15 |
| Doomlike 地牢 | 高 | 9 / **9** / 0 | 10/10（另 5 个还没生成） |
| Wizardry 图书馆遗迹 | 高 | 12 / **12** / 3 | 12/15 |
| 冰与火火龙穴 | 中 | 32 / 26（另 1 个在“未知”区块） / 8 | |
| 冰与火冰龙穴 | 高 | 2 / **2** / 0 | 12/15 |
| Roguelike 地牢 | 中 | 17 / **17** / 6 | |
| Wizardry 法师塔 | 中 | 14 / **14** / 13 | 10/15 |
| Wizardry 神龛 | 中 | 15 / **15** / 8 | 12/15 |
| 匠魂粘液岛 | 中，取决于探索方式 | 4 / **4** / 25（预生成）；边走边玩 35 个预测有 14 个建成 | |
| 冰与火独眼巨人洞 | 低 | 3 / 2 / 7 | |
| 冰与火九头蛇洞 | 低 | 2 / **2** / 6 | |
| 冰与火蚁巢 | 低，取决于探索方式 | 1 / 0（那个区块里更早的结构先生成了，标为“未知”） / 0 | 4/15 |
| 匠魂岩浆岛（仅全部确认） | 低，取决于探索方式 | 1 / **1** / 32 | |
| Quark 考古学家小屋（仅全部确认） | 低 | 81 / **81** / 2390 | |
| Quark 下界化石（仅全部确认） | 低 | 14 / **14** / 94 | |
| Mowzie 铁魔像房间（仅全部确认） | 低 | 10 / **10** / 127 | |
| Wizardry 地下图书馆遗迹（仅全部确认） | 低 | 5 / **5** / 31 | 2/15 |

“预测了但没生成”和“没预测到”的原因：

- 匠魂：岛决定生成时，如果周围 8 个区块没有全部加载，它会把岛**存在内存里等待**，等周围加载齐了才建；这份等待列表不存档，服务器重启或周围一直没同时加载就会丢。预生成时这种情况特别多，正常游玩时少得多（之前边走边生成的测试里 35 个预测有 14 个建成）。
- 冰与火：同一种结构之间至少隔 150 格，按“本次运行中上一个生成的”计算，取决于玩家的探索顺序，没法预测，这是多报的主要来源。更麻烦的是，龙巢、游荡独眼巨人等的这项检查在**掷骰子之前**：附近刚生成过一个时，这次就不掷了，后面所有结构的随机数都错开一位。火龙穴的 6 个漏报就是这样来的（其中 2 个离刚生成的龙巢不到 150 格，其余大概是游荡独眼巨人，它只生成生物，没有记录可查）。独眼巨人洞、九头蛇洞掷中之后还要求脚下是实心方块，沼泽地表常常是水。
- 一个区块里如果有更早的冰火结构真的生成了，它会按地形消耗随机数，同区块后面的结构标为“未知”，不预测。
- Roguelike：50 个候选点都可能因为地形不平或有洞穴而不合格。
- Quark 地下群系的 8 个“没预测到”都在预生成范围的边缘：源点在范围外，只有一部分伸进了范围内。
- Wizardry（另一个新世界，同一个种子，连片生成 2.4 万个区块；“最近 15 个”直接在这片范围里统计）：没有漏报，多报全是地形否决：法师塔和神龛要求地面足够平、水不超过四成；地下图书馆要求随机高度上正好挨着洞穴。
- 冰与火蚁巢：一个蚁巢 500 格内不会再生成新的蚁巢。沙漠、丛林里候选点成片出现，每一片里只有最先生成的那个能建成，定点测试里没建成的 11 个都在某个真实蚁巢 500 格以内。预测会避开已经存在的蚁巢，但同一片里哪个先生成取决于探索顺序。

验证用的指令：`/retrolocate structure verify <id> [半径] [维度]`，在已生成的区块里比对预测和实际记录，给出命中、漏报（以及其中有几个挨着“未知”区块）和多报（附坐标）。

**生成来确认（可选，默认关）**：可以让 `/locate` 和罗盘在给出预测之前，先把决定它的区块**真的生成出来**，看结构有没有出现。由配置 `compat.confirmMode` 决定，分三档：

| 档位 | 行为 |
| --- | --- |
| `OFF`（默认） | 纯预测，从不生成，也没有任何选项 |
| `CONFIGURED` | 只对 `confirmReliabilities` 列出的可信度（默认 `low`）自动生成确认，其他直接给预测；玩家不能选 |
| `PLAYER_CHOICE` | 每次搜索自己选：**只预测**、**按服务器设置**（同 `CONFIGURED`，不选时默认是它）、**全部确认**（不管可信度都先生成确认，也会用 `confirmOnlyPredictions` 里平时不用的预测） |

- 选择的入口：罗盘结构列表右上角的按钮（只对能选的玩家显示，选择记在罗盘上）；`/locate structure <名字> predict|default|confirm`。服务器不是 `PLAYER_CHOICE` 时，`/locate` 的这个参数会被忽略并提示。
- `confirmChoiceOperatorsOnly`（默认关）：开了以后只有管理员（权限等级 2，和 `/locate` 一样）能选，其他玩家按 `CONFIGURED` 搜索。
- 下面的上限对所有档位都生效，玩家改不了。

确认的过程：

- 只生成必要的区块：一个区块要等它东、南、东南三个邻居都存在才会“装饰”（模组在这一步决定放不放结构），所以生成预测所在的区块和这三个邻居就够了。匠魂的岛例外：它要求周围 8 个区块都已加载，否则会推迟建岛，所以先把 3×3 都加载上，最后才让中间的区块装饰。
- 结构出现了，就指向它真实的位置；没出现就换下一个最近的预测，最多试 `confirmMaxCandidates`（默认 8）个，还没有就照常给出下一个预测（标“可能不存在”），并注明“生成确认了 8 处预测位置都没有”，免得被当成普通的预测。
- 生成分摊到多个 tick，所有查找加起来每 tick 最多 `confirmChunksPerTick`（默认 1）个区块；生成完不在玩家附近的区块会再卸载。
- `/locate` 先回一句“正在生成预测位置附近的区块来确认，请稍候……”，确认完再给出结果；罗盘在这期间显示“正在确认预测位置……”，指针乱转。
- **代价**：这些区块会永久生成进存档，结构、宝箱、生物（比如冰与火的龙）都会真的出现，和玩家亲自飞过去一样。装了很多模组时一个区块要几十毫秒，确认期间服务器会短暂掉 tick。实测（冰与火九头蛇洞，默认配置）：前 3 个预测没生成、第 4 个确认，大约 1 秒；独眼巨人洞第 3 个确认，同样约 1 秒。

**RLCraft 用的分支**：RLCraft 及其衍生整合包用的不是原版冰与火和 Roguelike Dungeons，而是两个分支，生成逻辑都重写过，所以各有一套单独的预测（按加载的是哪个自动选择）：

- **I&F: RLCraft Edition 2.2.9**：生成器换成了 `StructureGenerator`，顺序全变，大多数结构**先掷骰子再看群系**，新增雷龙巢、雷龙穴，龙的种类和龙巢、龙穴的几率可以按群系名配置（通过分支自己的公开方法读取）。结构 id 也有变化：龙巢是单数的 `iceandfire:WorldGenFireDragonRoost` 等，蛇发女妖神殿只有模板 `iceandfire:gorgon_temple`。同样假设“离上一个同类够远”，以及龙穴的位置看不到天空、游荡独眼巨人不站在水里。
- **Roguelike Dungeons – Fnar's Edition 2.4.6**（`roguelike:DungeonGenerator1_12`）：区块坐标都是 3×spawnFrequency（默认 30）的倍数的区块是候选，按区块坐标掷概率，然后在区块角落周围半个间距（默认 240 格）内试 spawnAttempts（默认 10）个点。这些点用的随机数只由世界种子决定，所以每个候选区块试的相对位置都一样。不重放离原版结构的距离检查（要跑原版的林地府邸搜索，太慢），海洋、河流里的点跳过（它的地面检查反正不会通过）。实际地牢可能离预测点最多约 480 格，确认后罗盘会改指真实位置。

分支的实测（新世界，同一个种子，连片生成 2.1 万个区块后，再定点生成最近 15 个预测周围的区域）：

| 结构 | 可信度 | 连片生成：预测了 / 其中真的有 | 定点（最近 15 个）：真的存在 |
| --- | --- | --- | --- |
| 小精灵村 | 高 | 5 / 5 | 15/15 |
| 冰龙巢 | 高 | 0 / 0 | 13/15 |
| 雷龙巢 | 高 | 1 / 1 | 14/15 |
| 冰龙穴 | 高 | 3 / 3 | 14/15 |
| Roguelike 地牢（Fnar 版） | 高 | 25 / 21 | 12/15 |
| 塞壬岛 | 中 | 18 / 14 | 12/15 |
| 火龙巢 | 中 | 21 / 14（另有 2 个没预测到） | 8/15 |
| 火龙穴 | 中 | 34 / 22 | 9/15 |
| 雷龙穴 | 中 | 1 / 1 | 10/15 |
| 陵墓 | 中 | 1 / 1 | 8/15 |
| 蚁巢 | 中，取决于探索方式 | 0 / 0（另有 1 个没预测到） | 6/15 |
| 九头蛇洞 | 低 | 8 / 2 | 4/15 |
| 独眼巨人洞 | 低 | 7 / 1 | 2/15 |
| 蛇发女妖神殿（仅全部确认） | 低 | 11 / 0 | 0/15 |

- 冰龙、雷龙的巢穴比火龙的准，原因是它们所在的群系更稀疏，“离上一个同类够远”的规则很少触发；原版 1.9.1 的冰龙穴同理（连片 2/2、定点 12/15），所以也定为“高”。
- 漏报和原版一样主要来自“离上一个同类够远”的检查：分支里这项检查在整个龙的部分之前，附近刚生成过龙的结构时，龙巢、龙穴的几次掷骰都跳过，后面的随机数整体错开。

**没做的**：冰与火雪村（它用一个**没有种子**的随机数决定生不生成，每次都不一样）；Quark 的变种地牢（替换原版地牢，原版地牢要在地下找空腔）；Ruins（按地表形状和附近已有遗迹选址）；Battle Towers、Astral Sorcery（选址取决于探索顺序，只读它们自己的记录，见上文）；Recurrent Complex（已经有它自己的生成记录，见上文）；暮色森林的结构走原版 MapGen 体系，本来就能预测。

### 性能

本模组挂在每次 `World#setBlockState`、每个模组 `WorldGenerator#generate` 和每个 Forge 事件监听器上，所以专门和不装本模组的情况对比过（Forge 14.23.5.2860 正式环境，14 个模组含 Biomes O' Plenty，固定种子，每轮新建世界，用 `/forge gen` 在远离出生点处预生成）：

| | 不装 | 装 |
| --- | --- | --- |
| 生成约 3350 个新区块（两轮） | 116 秒、117 秒 | 116 秒、116 秒 |
| 服务器启动 | 约 10～11 秒 | 约 10～12 秒 |

- 墙钟时间测不出差别。
- 用 Java Flight Recorder 采样：服务器线程上**本模组自身代码占 0.6%～0.7%**，主要是判断方块是不是“自然方块”和每个生成步骤的进出栈。
- 不在世界生成时，`setBlockState` 上的额外开销只是一次原子变量读取。

### 配置

`config/retrolocater.cfg`：

- `general.disabledStructures`：永不定位/记录的结构 id，支持 `*` 通配。`disabledGenerators` 里的 id 也会一并隐藏。默认 `twilightforest:no_feature`（暮色森林表示“这里没有结构”的占位项）。
- `mapGenStructures.enabled`
- `templates.enabled` / `onlyDuringWorldGen` / `includeVanilla`
- `worldGenerators`
  - `enabled`
  - `minBlocks`（默认 48）/ `minDensity`（默认 0.08）/ `largeStructureBlocks`（默认 2000，达到这个数量就不看密度）
  - `disabledGenerators`：忽略的生成器，按 id 或完整类名，支持通配。默认是测试里被误认成结构的装饰：`quark:SpeleothemGenerator`、`iceandfire:WorldGenRoostBoulder`、Aether 的云（`AetherGenClouds`）、Atum 的枯树和泉水、Betweenlands 的树木、蘑菇、倒木和矿石、AbyssalCraft 的深渊湖
  - `forcedGenerators`：把泥土、草、树叶等“自然”方块也计入的生成器，适合用自然方块搭的结构，默认匠魂的两种岛和 `quark:UndergroundBiomes`（有预测的结构不用加，自动全部计入）
  - `logCandidates`：把每个放了方块的生成步骤（数量、尺寸、密度、是否记录）打到日志里，方便调阈值
- `biomes.searchRadius`：`/locate biome` 的搜索半径，默认 6400
- `biomes.listRadius`：`/retrolocate biome list` 的采样半径，默认 2048
- `compat`
  - `recurrentComplex`（默认开，改动需重启）
  - `recurrentComplexDecorations`（默认关）
  - `lycanitesMobs` / `wizardry` / `battleTowers` / `astralSorcery` / `villagePieces` / `chocolateQuest`：上文“其他模组自己的记录和规划”的各项（默认都开，改动需重启）
  - `predictStructures`：按种子预测上面那些结构（默认开，改动需重启）
  - `disabledPredictions`：完全不预测的结构 id，支持通配（如 `iceandfire:*`），默认为空（改动需重启）
  - `confirmOnlyPredictions`：只在“全部确认”时预测的结构 id，默认是命中率太低的六种，见上文（改动需重启）
  - `predictionSearchRadius`：预测结构的搜索半径，默认 4096 格
  - `confirmMode`（`OFF` / `CONFIGURED` / `PLAYER_CHOICE`，默认 `OFF`）/ `confirmChoiceOperatorsOnly`（默认关）/ `confirmReliabilities`（默认 `low`）/ `confirmMaxCandidates`（默认 8）/ `confirmChunksPerTick`（默认 1）：生成来确认，见上文

> Forge 的配置文件只会给**缺失**的项写入默认值。已经生成过配置文件的旧存档，需要手动把新的默认项加进 `disabledGenerators`，或者删掉这一项让它重新生成。

### API

```java
// 能按种子预测位置的结构
RetroLocaterAPI.registerLocator("mymod:castle", (world, origin, findUnexplored) -> findCastle(world, origin));

// 只在某些维度生成的，覆盖 canGenerateIn，其他维度的列表和 /locate 就不会出现它
RetroLocaterAPI.registerLocator("mymod:nether_keep", new IStructureLocator() {
    public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) { return findKeep(world, origin); }
    public boolean canGenerateIn(WorldServer world) { return world.provider.isNether(); }
});

// 生成时主动登记
RetroLocaterAPI.recordStructure(world, "mymod:castle", boundingBox);

// 运行时才知道有哪些 id 的结构来源（Recurrent Complex、Lycanites 等兼容就是这样实现的）；
// 能知道还没生成的结构时（比如模组提前规划好的），让 findsUnexplored() 返回 true
RetroLocaterAPI.registerSource(new IStructureSource() { ... });

// 查询：当前维度能定位的所有结构（id、来源、能否找到未探索区域），以及和 /locate structure 相同的查找
List<StructureEntry> structures = RetroLocaterAPI.listStructures(worldServer);
BlockPos nearest = RetroLocaterAPI.locateStructure(worldServer, "iceandfire:WorldGenFireDragonCave", player.getPosition());

// 和 /locate 一样查找，按服务器的 confirmMode（以及玩家能选时玩家选的 SearchMode）先生成区块确认预测；
// 回调在服务器线程上，可能立刻、也可能几个 tick 后
RetroLocaterAPI.locateStructureConfirmed(worldServer, "iceandfire:WorldGenHydraCave", player.getPosition(), owner, player, SearchMode.CONFIRM,
        (pos, status, ruledOut) -> { /* pos 为 null 表示没找到；ruledOut：途中生成确认后排除了几个预测 */ });
boolean canChoose = RetroLocaterAPI.canChooseSearchMode(player);

// 查到的位置有多确定：NOT_PREDICTED（记录或可靠来源）、UNCONFIRMED（预测，还没生成）、CONFIRMED（预测并已生成）、CONTRADICTED（预测但没生成）
PredictionStatus status = RetroLocaterAPI.predictionStatus(worldServer, "iceandfire:WorldGenFireDragonCave", nearest);
```

[Retro Structure Compass](../retro-structure-compass) 就是只通过这两个查询方法使用本模组的。

### 构建

在仓库根目录（需要 JDK 25 运行 Gradle，见仓库根目录的 README）：

```bash
./gradlew :retro-locater:build
```

产物：`retro-locater/build/libs/retrolocater-<版本>.jar`。开发环境可用 `:retro-locater:runClient` / `:retro-locater:runServer`。
