## Retro Locater

让 Minecraft 1.12.2 原版的 `/locate` 指令也能定位**其他模组添加的结构**，并像高版本一样支持 `/locate biome` 查找群系（包括模组群系），用 `/locate poi` 查找下界传送门、刷怪笼、未开过的战利品箱，以及 Future MC 的蜂巢和蜂箱。

**运行依赖**：[MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixin-booter)（测试用的是 11.18，需要带 MixinExtras 的版本）。服务端安装即可，客户端可选（装上之后单人游戏也能用）。

**详细文档**：[各模组的兼容](docs/compatibility.md) · [可信度和实测数据](docs/reliability.md) · [工作原理和性能](docs/how-it-works.md) · [API](docs/api.md)

### 用法

```
/locate <结构名>              1.12 原有写法，等同于 structure
/locate structure <结构名>
/locate biome <群系名>
/locate poi nether_portal
/locate poi spawner [生物]
/locate poi loot_chest [战利品表]
/locate poi bee_nest | beehive    需要 Future MC
```

- 原版结构名（`Village`、`Stronghold`……）照旧走原版逻辑；只有原版找不到时才会查询模组结构。
- 结构和群系的 id 都形如 `modid:路径/名字`，查询时**大小写不敏感**：
  - 带 `:` 时和完整 id 比较：`twilightforest:landscape/druid_hut/druid_doubledeck`、`biomesoplenty:lavender_fields`。
  - 不带 `:` 时只和路径的任意后缀比较，不看模组名：`druid_hut/druid_doubledeck`、`druid_doubledeck`、`lavender_fields` 都行。所以 `*forest*` 不会因为 `twilightforest` 这个模组名而匹配到暮色森林的全部内容。
- `*` 是通配符，可以出现在任意位置：`/locate somemod:tower*`、`/locate druid_hut*`、`/locate biome *forest*`。会在所有匹配的结构或群系里找最近的一个。
- 群系还可以用显示名查，空格写成 `_`，比如 `/locate biome Sunflower_Plains`（注册名是 `minecraft:mutated_plains`）。群系分布完全由种子决定，**未探索区域也能找到**，搜索半径 `biomes.searchRadius`（默认 6400 格）。
- 成功提示用的是原版的翻译文本，客户端不装本模组也会显示成自己的语言。点击提示会把 `/tp @s x ~ z` 填进聊天框。
- 结果如果只是预测、那里还没生成，提示后面会加一句灰字“（预测位置，那里还没生成，可能不存在；可信度：高）”，精确的位置只说“（那里还没生成）”，按玩家客户端的语言显示。
- 因为搜索方式只找已生成的而没有用上某种结构的预测时（见下文“搜索方式”），“没有找到”后面会说明是哪一档可信度被排除了。
- Tab 补全会列出 `structure` / `biome` / `poi`、当前维度所有已知的结构 id，以及所有已注册的群系和生物。

### 下界传送门、刷怪笼、战利品箱和蜂巢

和高版本的 `/locate poi` 一样，只找**已经生成、而且装了本模组之后加载过**的区域，默认半径 256 格（`poi.searchRadius`）。

- `/locate poi nether_portal`：最近的下界传送门方块，不管是玩家点燃的、还是进下界时自动生成的出口。
- `/locate poi spawner`：最近的刷怪笼，提示里写着它刷什么。后面可以加生物，只找刷这种生物的，比如 `/locate poi spawner blaze`、`/locate poi spawner minecraft:cave_spider`。
- `/locate poi loot_chest`：最近的**还没打开过**的战利品箱，也包括废弃矿井里的运输矿车，以及其他模组同样用战利品表的箱子。提示里写着它的战利品表，后面可以加战利品表只找某一种，比如 `/locate poi loot_chest desert_pyramid`、`/locate poi loot_chest simple_dungeon`。箱子第一次被打开（或者被漏斗抽、被放进东西）时才按战利品表生成物品，之后就不算了；正在加载的区域按当前状态找，刚打开的马上就不算。
  - 装了 [Lootr](https://modrinth.com/mod/lootr) 时，同一个箱子每个玩家都能各拿一份，所以按**发指令的玩家自己**有没有打开过来判断：别人开过的，对你仍然算没开过。从控制台发指令时没有具体玩家，有人开过就不算了。
- `/locate poi bee_nest`、`/locate poi beehive`：装了 [Future MC](https://modrinth.com/mod/future-mc)（测试用的是 0.2.21）时可用，分别是自然生成的蜂巢和玩家做的蜂箱，和高版本一样分开找。
- 结果带高度，点击提示会把 `/tp @s x y z` 填进聊天框。
- 装本模组之前就有的，在它们所在的区域下次加载时收录（检查一个区块的传送门约 0.06 毫秒）；老存档后来才装 Future MC 也一样。`poi.enabled` 关掉期间的变化不会被记下。
- 只认原版的下界传送门和刷怪笼，其他模组自己的传送门、刷怪笼方块不算。

### 列出能定位的结构和群系

服务器控制台没有 Tab 补全，可以用：

```
/retrolocate structure list [过滤词] [维度 ID]
/retrolocate biome list [过滤词] [维度 ID]
```

- `structure list`：列出该维度所有能定位的结构 id，每个后面注明来源：`predicted`（按种子算出来，或者模组提前规划好了，未探索区域也能找到）、`recorded xN`（生成时记录下来的 N 处）、或者兼容模块的名字（比如 `Recurrent Complex`）。`predicted` 的都注明可信度，例如 `predicted (reliability: high)`、`predicted (exact)`；按服务器的设置只找已生成的，后面再加一句 `searches as the server is set up only find the generated ones`。
- `biome list`：在你周围（控制台是 0, 0）`biomes.listRadius` 格内（默认 2048）采样，列出出现过的群系，附带显示名和最近距离，近的在前。1.12 没有通用的办法知道一个维度到底会生成哪些群系，所以这里是“附近实际有的”，比采样范围更稀有的群系可能不在列表里，但仍然可以用 `/locate biome` 去更远的地方找。实测一次 60～200 毫秒。
- 过滤词不带 `*` 时，列出**包含**该词的项（方便浏览），比如 `/retrolocate structure list dragon`、`/retrolocate biome list forest`；带 `*` 时和 `/locate` 的匹配规则一样，比如 `/retrolocate structure list reccomplex:Stone*`。不带 `:` 时同样不看模组名。
- 第四个参数指定维度，比如 `/retrolocate biome list * -1` 列出下界的群系，`/retrolocate structure list tower 7` 列出暮色森林里名字带 tower 的结构。没人在的维度会被加载。
- 权限等级和 `/locate` 一样（2）。
- 测可信度用的 `/retrolocate structure verify` 和 `/retrolocate structure predictions` 见 [可信度和实测数据](docs/reliability.md#测试方法)。

### 支持的模组

任何模组的结构，只要生成过，一般都能找到：本模组会在生成时把它们记录下来（只对**装本模组之后**生成的区块有效）。用原版 `MapGenStructure` 写的结构（比如暮色森林的迷宫、巫妖塔）连没去过的地方也能找。下面这些做了专门兼容：

| 模组 | 结构 | 未探索区域 |
| --- | --- | --- |
| 原版、暮色森林、The Aether、Atum 2、AbyssalCraft、YUNG's Better Mineshafts 等用 MapGen 的 | 村庄、要塞……；暮色森林各大结构；Aether 金/银地牢；Atum 金字塔、陵墓、遗迹、灯塔；深渊要塞、恐惧之地矿井、Omothol 城 | ✅ 精确（模组的按生成过程重放，顺带修好了原版 `/locate Mineshaft` 的错误） |
| Lycanites Mobs | 地牢 | ✅ 精确（读它提前规划好的地牢） |
| Chocolate Quest Repoured | 城堡、前哨站、船、飞艇、下界城市等 | ✅ 精确；某个维度里有地牢要等别的地牢先生成、或还没到每个世界的数量上限时，这个维度的为“高” |
| 村庄里的模组组件（如 Waystones 的村庄传送石） | 组件 | ✅ 精确 |
| 冰与火（1.9.1 和 RLCraft 版） | 龙穴、龙巢、蛇发女妖神殿、塞壬岛、小精灵村、陵墓、蚁巢等 | ✅ 预测，可信度高到低不等 |
| Quark | 海盗船、9 种地下群系；考古学家小屋、下界化石 | ✅ 预测；后两种可信度极低 |
| Mowzie's Mobs | 巴拉科亚村；铁魔像房间 | ✅ 预测；后者可信度极低 |
| 匠魂 | 粘液岛；岩浆岛 | ✅ 预测；后者可信度极低 |
| Roguelike Dungeons（原版和 Fnar 版） | 地牢 | ✅ 预测 |
| Doomlike Dungeons | 地牢 | ✅ 精确（不看地形） |
| The Aurorian | 月宫、符石地牢、暗石地牢 | ✅ 精确（按固定网格） |
| Advent of Ascension | 各维度的地牢、神殿、符文神龛、塔、乐透小屋、村庄；主世界和下界的符文神龛、两栖洞穴、废弃传送门框、Nethengeic 坑 | ✅ 预测（大多可信度高，看地形的中或低） |
| Electroblob's Wizardry | 法师塔、方尖碑、神龛、图书馆遗迹；地下图书馆遗迹 | ✅ 预测；后者可信度极低 |
| Recurrent Complex | 全部结构，按名字找 | ❌ 已生成的（装本模组之前的也行） |
| Battle Towers、Astral Sorcery | 战斗塔；各种神殿和遗迹 | ❌ 已生成的（装本模组之前的也行），选址取决于探索顺序，没法预测 |
| The Erebus、Vampirism、The Aurorian、Thaumcraft、Defiled Lands、NetherEx、Lands of Icaria | 各种昆虫地牢、蝗虫神龛；吸血鬼地牢、猎人营地（村庄组件可预测）；本影塔、遗迹、墓地；古冢；召唤祭坛、污秽地牢；恶魂女王神龛、猪民村庄；村庄、神殿 | ❌ 已生成的（树、花、蘑菇、岩石等装饰默认排除） |
| The Betweenlands、Ruins 等其他模组 | 各种结构 | ❌ 已生成的 |

每种结构具体怎么推算、有哪些限制，见 [各模组的兼容](docs/compatibility.md)；每种预测的可信度和实测数据见 [可信度和实测数据](docs/reliability.md)。

### 搜索方式

按种子找到的结构都有一个可信度档位（实测数据见 [可信度和实测数据](docs/reliability.md)）：

| 档位 | 含义 |
| --- | --- |
| 精确 | 位置只由种子和配置决定，一定在：原版结构、按生成过程重放的 MapGen 结构、村庄里的模组组件、模组提前规划好的地牢、Aurorian 和 Doomlike 的地牢 |
| 高 / 中 / 低 | 实测中预测位置真的有结构的比例：八成以上 / 四到八成 / 两到四成 |
| 极低 | 不到两成：结构要求的地形很少见（洞穴、下面有岩浆……），绝大多数预测位置是空的 |
| 未知 | 测得太少，或者装的模组版本和实测的决定方式不同 |

每次搜索对每一档有三种做法：

- **预测**（`PREDICT`）：直接给出预测位置，不生成任何区块。
- **确认**（`CONFIRM`）：先把决定这个预测的区块**真的生成出来**，看结构有没有出现；出现了就指向它真实的位置，没出现就换下一个。精确的位置不需要确认，按预测处理。
- **只找已生成的**（`GENERATED`）：不用预测，只找已经生成的。

服务器在 `compat.searchByReliability` 里给每一档定一种做法，默认精确、高、中用预测，低、极低、未知只找已生成的，所以**默认任何搜索都不生成区块**。

开了 `compat.playerChoice`（默认关）以后，玩家每次搜索可以自己选：

| 方式 | 行为 |
| --- | --- |
| 按服务器设置（`default`，不选时就是它） | 按 `searchByReliability` |
| 只预测（`predict`） | 所有档位都直接给预测，可信度再低的也用 |
| 全部确认（`confirm`） | 所有预测都先生成确认 |
| 只找已生成的（`generated`） | 所有档位都只找已生成的，原版结构也一样 |

- 选择的入口：罗盘结构列表右上角的按钮（只对能选的玩家显示，选择记在罗盘上）；`/locate structure <名字> default|predict|confirm|generated`。没开 `playerChoice` 时，`/locate` 的这个参数会被忽略并提示。
- `choiceOperatorsOnly`（默认关）：开了以后只有管理员（权限等级 2，和 `/locate` 一样）能选，其他玩家按服务器设置搜索。
- 确认时一次搜索最多花 `confirmMaxSeconds`（默认 20 秒）、最多试 `confirmMaxCandidates`（默认 64）个预测，还没找到就给出下一个预测，并注明“生成确认了 N 处预测位置都没有”。生成每 tick 最多占用 `confirmMillisPerTick`（默认 20 毫秒，所有搜索合计，至少 1 个区块）。这些上限对所有方式都生效，玩家改不了。
- **确认的代价**：这些区块会永久生成进存档，结构、宝箱、生物都会真的出现，和玩家亲自飞过去一样；确认期间服务器会短暂掉 tick。具体过程见 [工作原理](docs/how-it-works.md#生成来确认的过程)。

### 配置

`config/retrolocater.cfg`：

- `general.disabledStructures`：永不定位/记录的结构 id，支持 `*` 通配。`disabledGenerators` 里的 id 也会一并隐藏。默认 `twilightforest:no_feature`（暮色森林表示“这里没有结构”的占位项）。
- `mapGenStructures.enabled`
- `templates.enabled` / `onlyDuringWorldGen`（拼成一个结构的多个模板只记录整个结构，见[工作原理](docs/how-it-works.md#通用方案)）
- `worldGenerators`
  - `enabled`
  - `minBlocks`（默认 48）/ `minDensity`（默认 0.08）/ `largeStructureBlocks`（默认 2000，达到这个数量就不看密度）
  - `disabledGenerators`：忽略的生成器，按 id 或完整类名，支持通配。默认是测试里被误认成结构的装饰：`quark:SpeleothemGenerator`、`iceandfire:WorldGenRoostBoulder`、Aether 的云（`AetherGenClouds`）、Atum 的枯树和泉水、Betweenlands 的树木、蘑菇、倒木和矿石、AbyssalCraft 的深渊湖
  - `forcedGenerators`：把泥土、草、树叶等“自然”方块也计入的生成器，适合用自然方块搭的结构，默认匠魂的两种岛和 `quark:UndergroundBiomes`（有预测的结构不用加，自动全部计入）
  - `logCandidates`：把每个放了方块的生成步骤（数量、尺寸、密度、是否记录）打到日志里，方便调阈值
- `biomes.searchRadius`：`/locate biome` 的搜索半径，默认 6400
- `biomes.listRadius`：`/retrolocate biome list` 的采样半径，默认 2048
- `poi.enabled`（默认开）/ `poi.searchRadius`（默认 256）：`/locate poi`
- `compat`
  - `recurrentComplex`（默认开，改动需重启）
  - `recurrentComplexDecorations`（默认关）：也列出 Recurrent Complex 只作为树、蘑菇等装饰生成的“结构”
  - `lycanitesMobs` / `wizardry` / `battleTowers` / `astralSorcery` / `villagePieces` / `chocolateQuest`：读这些模组自己的记录和规划，见 [各模组的兼容](docs/compatibility.md#其他模组自己的记录和规划)（默认都开，改动需重启）
  - `predictStructures`：按种子预测（默认开，改动需重启）
  - `disabledPredictions`：完全不预测的结构 id，支持通配（如 `iceandfire:*`），任何搜索方式都只找已生成的。默认为空，用于在某个整合包里预测不准（别的模组改了它需要的地形）、或者想让玩家自己去探索的结构（改动需重启）
  - `predictionSearchRadius`：预测结构的搜索半径，默认 4096 格
  - `searchByReliability`（`exact` / `high` / `medium` / `low` / `very_low` / `unknown`，每项 `PREDICT` / `CONFIRM` / `GENERATED`）/ `playerChoice`（默认关）/ `choiceOperatorsOnly`（默认关）/ `confirmMaxSeconds`（默认 20）/ `confirmMaxCandidates`（默认 64）/ `confirmMillisPerTick`（默认 20）：见上文“搜索方式”

> Forge 的配置文件只会给**缺失**的项写入默认值。已经生成过配置文件的旧存档，需要手动把新的默认项加进 `disabledGenerators`，或者删掉这一项让它重新生成。

### 构建

基于 [CleanroomMC/ForgeDevEnv](https://github.com/CleanroomMC/ForgeDevEnv) 模板（Java 25 运行 Gradle 9.7 + RetroFuturaGradle 2.0.3，Forge 14.23.5.2847，MixinBooter 11.18）。在仓库根目录（需要 JDK 25 运行 Gradle，见仓库根目录的 README）：

```bash
./gradlew :retro-locater:build
```

产物：`retro-locater/build/libs/retrolocater-<版本>.jar`。开发环境可用 `:retro-locater:runClient` / `:retro-locater:runServer`。
