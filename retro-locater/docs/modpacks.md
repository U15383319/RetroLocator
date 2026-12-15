## 1.7.10 热门整合包里的模组版本

[← 返回 README](../README.md) · 各模组怎么定位见 [compatibility.md](compatibility.md) · 实测数据见 [reliability.md](reliability.md)

1.7.10 玩家生态天然分为两大阵营：**传统 CurseForge 经典整合包**（多锁定 2015～2019 年的 CurseForge 原版模组）与 **现代 1.7.10 / GTNH 生态**（广泛使用 GTNH 维护分支、UniMixins 与向后移植模组）。按种子预测、反射读取模组数据和地图路径点集成都与模组具体版本和字节码相关，因此参照 1.12.2 的方法，对 14 个代表性 1.7.10 热门整合包做了完整的 `manifest.json` + `overrides/mods` 普查，并对各版本**正式原始 JAR（未反混淆 SRG）**做了离线字节码指纹与签名审计。

分析日期：2026 年 12 月 14 日。

### 分析了哪些整合包

每个包取的是当时 CurseForge 上最新的 1.7.10 正式版（下载量也是当时的）：

| 整合包 | 分析的文件 | CurseForge 项目 / 文件 id | 下载量 | Forge 版本 |
| --- | --- | --- | --- | --- |
| FTB Infinity Evolved | `FTBInfinity-3.1.0-1.7.10.zip` | `227724 / 2731544` | 573 万 | `10.13.4.1614` |
| Agrarian Skies 2 | `Agrarian Skies 2 (2.0.6a).zip` | `225550 / 3045516` | 254 万 | `10.13.4.1614` |
| Project Ozone 2: Reloaded | `Project Ozone 2 Reloaded-2.4.0.zip` | `244939 / 2504853` | 253 万 | `10.13.4.1614` |
| FTB Presents SkyFactory 2.5 | `FTB-Presents-SkyFactory-2.5-2.5.9.zip` | `245163 / 3558961` | 195 万 | `10.13.4.1614` |
| GT New Horizons（GTNH） | `GT_New_Horizons_2.9.2_CurseForge.zip` | `252507 / 9833354` | 190 万 | `10.13.4.1614` |
| Space Astronomy | `SpaceAstronomy-1.7.7-1.7.10.zip` | `233384 / 2597634` | 129 万 | `10.13.4.1614` |
| Regrowth | `Regrowth-1.0.2-1.7.10.zip` | `235223 / 2367002` | 97 万 | `10.13.4.1614` |
| FTB Presents Direwolf20 (1.7.10) | `direwolf20_17-1.10.0-1.7.10.zip` | `225578 / 2272690` | 83 万 | `10.13.4.1558` |
| FTB Mage Quest | `FTBMageQuest-1.3.0-1.7.10.zip` | `225581 / 2266395` | 63 万 | `10.13.4.1448` |
| Divine Journey | `Divine Journey-1.5.7.zip` | `270093 / 2529981` | 40 万 | `10.13.4.1614` |
| FTB Presents Crackpack | `FTBPresentsCrackpack-1.1.0-1.7.10.zip` | `246578 / 2313796` | 34 万 | `10.13.4.1614` |
| TolkienCraft II | `TolkienCraftII-2.9.5-1.7.10.zip` | `229704 / 2327627` | 26 万 | `10.13.4.1566` |
| Journey to the Core | `Journey_to_the_Core-1.9.5.zip` | `244440 / 3559116` | 21 万 | `10.13.4.1614` |
| FTB Departed | `FTBDeparted-1.4.0-1.7.10.zip` | `230825 / 2263444` | 17 万 | `10.13.4.1448` |

> 注：GTNH 2.9.2 的 CurseForge 压缩包包含 53 个 CurseForge 清单模组和 190 个 `overrides/mods/*.jar`（绝大多数 GTNH 维护分支都在 `overrides/mods` 中），本次均已完整提取核对。

### 结论标记

- **实测版本**：已在本模组 1.7.10 开发服务器上实装跑服验证过的版本。
- **逻辑相同（已审计 SRG 指纹）**：已离线提取正式原始 JAR 字节码并按 `LogicFingerprint` 算法核算，指纹与实测版本完全一致，正式环境自动沿用实测档位。
- **待修正 / 待实测**：本次普查与字节码审计新发现的差异、缺口或未跑服分支，已整理在文末“后续优先完善清单”中。
- **不受版本影响**：直接调用模组自己的类方法或读取其自身存档，且已核对各版本的类/方法签名不变；或只按生成时捕获的记录查找。

### 按种子预测的模组

| 模组 | 版本 → 用它的整合包 | 正式 SRG 指纹审计与结论 |
| --- | --- | --- |
| **匠魂（Tinkers' Construct）** | `1.8.8.build991`（CurseForge 最新）→ Agrarian Skies 2、SkyFactory 2.5、TolkienCraft II | 实测版本（`EXACT`，15/15 命中），代码已使用正式 SRG 指纹 `1953f672fe526bd0` |
| | `1.8.8`（`build988`）→ FTB Infinity Evolved、PO2、Space Astronomy、Regrowth、Direwolf20、Divine Journey、Crackpack、Journey to the Core | 实测版本 + 逻辑相同（连片 4/4、定点 15/15，SRG 指纹同为 `1953f672fe526bd0`） |
| | `1.8.7` → FTB Departed | 逻辑相同（SRG 指纹同为 `1953f672fe526bd0`） |
| | `1.14.124-GTNH` → GTNH 2.9.2 | 逻辑相同（SRG 指纹同为 `1953f672fe526bd0`；`PHConstruct.islandRarity`/`genIslandsFlat` 与 `DimensionBlacklist.isDimInBlacklist(int)` 签名经 `javap` 核对全部存在） |
| **Roguelike Dungeons** | `1.5.0b`（CurseForge 最新，版本串 `1.5.0`）→ Crackpack、TolkienCraft II | 实测版本（`HIGH`，定点 15/15 命中），代码已升级为**完整 6 方法调用链**正式 SRG 指纹 `b6c172c03b27804d` |
| | `1.6.6-GTNH` → GTNH 2.9.2 | 逻辑相同（完整 6 方法 SRG 指纹同为 `b6c172c03b27804d`） |
| | `1.7.0-GTNH` → GTNH Maven 较新版 | 实测版本 + 逻辑相同（连片 4/4、定点 15/15、`CONFIRM` 实时确认通过，6 方法 SRG 指纹同为 `b6c172c03b27804d`） |
| | `Continuation 1.5.5`（CurseForge 社区分支 `947270:5023671`） | **实测版本（`HIGH`，已登记 `sameLogicAs("d8212466c8cffc80")`）**：`validLocation` 删去了未使用的 `Random` 参数，且 `WorldEditor` 新增防级联 `chunkExists` 守卫；优化 `chunksToSettle` 先加载落点区块后实测 **定点 15/15**（`maxOffset=35`），连片 2,832 区块 `12/13`（92.3%） |
| **Doomlike Dungeons** | `1.11.0.1`（CurseForge 最新）→ 这 14 个包均未收录（单装/自定义包常用） | 实测版本（`EXACT`），正式 SRG 指纹 `152d2cd73516654d` 与开发环境一致 |
| **Et Futurum Requiem** | `2.6.2`（Modrinth / 独立最新版）→ 单装/现代自组包 | 实测版本（紫水晶 `HIGH`，SRG 指纹 `db998f4432973321`；海底神殿 `EXACT`） |
| | `2.6.66-GTNH` → GTNH 2.9.2 | **读代码确认相同（已登记 `sameLogicAs`）**：离线抽包对比 `EtFuturumWorldGenerator#generate` 字节码，紫水晶判定与生成段（偏移 `0..124`）与 `2.6.2` 逐条指令完全一致，差异仅在后面的新增矿石/特性；已登记等效指纹 `2df7fb4c76c615ff`，且 `OceanMonument#canSpawnAt` 与 `ConfigWorld` 全部字段签名一致 |
| **Applied Energistics 2** | `rv3-beta-6`（CurseForge 最新）→ Infinity Evolved、AS2、PO2、SF2.5、Space Astronomy、Divine Journey；`rv2-stable-10` → Regrowth、DW20、Crackpack；`rv3-beta-5` → TolkienCraft II | **已接入 `AE2MeteoriteCompat` 并实测通过**：无 `Platform.seedFromGrid` 时自动跳过网格预测，并通过 `AE2MeteoriteCompat` 直接读取 AE2 自身的 `IWorldSpawnData`（`AE2/spawndata/<dim>_*.dat`）定位已生成陨石（装本模组前生成的也可查）。`rv3-beta-6` 实测 `/locate appliedenergistics2:MeteoriteWorldGen` 返回 `[-160, ~, 64]` |
| | `rv3-beta-1104-GTNH` → GTNH 2.9.2 | **实测版本（`MEDIUM`）**：连片 5,041 区块实测 2/2 真实陨石全部以 **0 格水平偏移**命中（`(-340, 66, -139)`、`(252, 47, 489)`），另 2/4 被 `MeteoritePlacer` 地形/海洋否决（50% 命中率）；正式 SRG 指纹 `e5505e288f1595bd` 与 `confirmedBy(AE2MeteoriteCompat)` 实锤通过 |

### 精确定位和读取模组自己数据的模组

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| **暮色森林（The Twilight Forest）** | `2.4.3`（CurseForge 最新） / `2.3.8` → 实装开发测试版 | 实测版本（`EXACT`，两版均验证维度 7 全部 16 类地标正常定位） |
| | `2.3.7` → Infinity Evolved、Direwolf20、Divine Journey、Crackpack | 不受版本影响：`javap` 核对 `TFFeature` 全部反射字段与方法签名完全一致 |
| | `2.7.47` → GTNH 2.9.2 | 不受版本影响：`javap` 核对 `TFFeature` 全部反射字段与方法签名完全一致 |
| **Recurrent Complex** | `0.9.7.1.2`（CurseForge 最新） / `0.9.7.1.1` → 实装开发测试版 | 实测版本（两版均实测正常读取 `ivorius.reccomplex.worldgen.StructureGenerationData` + `Entry#boundingBox()` 并屏蔽 `RCForgeEventHandler`） |
| **模组村庄组件**（Forestry、BuildCraft、Railcraft、Immersive Engineering、TConstruct、Mystcraft 等） | Forestry `3.6`/`4.2`/`4.11-GTNH`、BuildCraft `7.1.x`、Railcraft `9.8`/`9.12`/`9.17-GTNH`、IE `0.7.7`、Mystcraft `0.12.3.x` → 几乎覆盖全部非空岛整合包 | 不受版本影响：`VillageComponentSource` 与 `MapGenReplay` 直接调用 `VillagerRegistry` 与原版 `MapGenVillage` 重放村庄布局 |
| **Battle Towers** | `BattleTowers-1.7.10.jar`（CurseForge 最终版）→ 单装/冒险包常用 | **实测版本**：实装生成 37 座高塔并重启重载存档验证，`BattleTowersCompat` 正常定位 `[0, ~, 160]` 并屏蔽重复 `WorldGenHandler` |
| **Ruins** | `15.4`（`Ruins-1.7.10.zip`）→ Mage Quest、Regrowth、TolkienCraft II | **实测版本（`RuinsCompat`）**：直接读取 `RuinsMod.generatorMap` → `RuinGenerator.registeredRuins` 与 `RuinsPositionsFile.txt`，按模板名拆分为 `AS_Ruins:<TemplateName>`（实测主世界列出 22 种具名遗迹，自动过滤 `SpawnPointBlock` 哨兵并屏蔽笼统 `RuinsWorldGenerator`） |
| **Ancient Warfare 2** | `2.4.115`（`2.4.114-beta`）→ TolkienCraft II | **实测版本（`AncientWarfareCompat`）**：直接读取 `AWGameData` 中的 `StructureMap`，按模板名拆分为 `AncientWarfareStructure:<TemplateName>`（实测列出 `big_fortress`、`large_village`、`pirate_fortress`、`trading_post`、`lava_trap_new` 等并屏蔽笼统 `WorldStructureGenerator`） |
| **Hardcore Ender Expansion** | `1.8.6` → Journey to the Core；`1.8.4` → Departed；`1.12.32-GTNH` → GTNH 2.9.2 | **实测版本（`1.8.6`）**：`MapGenIsland` 与 `MapGenTower` 继承 `MapGenScatteredFeatureCustom`（`MapGenScatteredFeature`）且不重写 `MapGenBase.generate`，由 `MapGenReplay` 自动精确重放未探索末地结构（`hardcoreenderdragon_EndIsland`、`hardcoreenderdragon_EndTower`）；已默认过滤 `WorldGenBlob`/`WorldGenEndPowderOre`/`WorldGenEndiumOre`/`WorldGenObsidianSpike`/`WorldGenEnergyCluster`/`WorldGenMeteoroid` |

### 按记录查找的模组（高频出现在 1.7.10 整合包中）

这些模组通过本模组的 `WorldGenCapture`（`IWorldGenerator` / `WorldGenerator` 捕获 + `MapGenStructure` 追踪）自动发现已生成结构，原则上不依赖小版本：

| 模组 | 版本 → 用它的整合包 | 说明与后续建议 |
| --- | --- | --- |
| **Thaumcraft 4** | `4.2.3.5` → **11 / 14 包**（含 GTNH 2.9.2，全 1.7.10 事实唯一版本） | **已实装跑服验证**：正常识别村庄组件 `TCVillageBanker`、`TCVillageTower`（精确预测），通用捕获 `WorldGenEldritchRing`、`WorldGenHilltopStones`、`WorldGenMound`，群系 `magical_forest` / `tainted_land` 正常定位；已将实测捕捉的巨树杂项 `WorldGenBigMagicTree`（x157）加入默认过滤 |
| **Witchery** | `0.24.1` → **10 / 14 包**（含 GTNH 2.9.2，全 1.7.10 事实唯一版本） | **已实装跑服验证**：自动识别 6 种村落组件（`Apothecary`、`bookshop`、`villagekeep`、`villagewall`、`villagewatchtower`、`witchhut`，精确预测），通用捕获 `WitcheryWorldGenerator`（石阵/女巫建筑） |
| **Galacticraft** | `3.0.12.375/498/504` → PO2、Space Astronomy、Crackpack；`3.4.39-GTNH` → GTNH 2.9.2 | **已完成字节码审计并接入 `GalacticraftCompat`**：`MapGenVillageMoon` 继承 `MapGenStructure`（不重写 `generate`），由 `MapGenReplay` 自动精确定位；`MapGenDungeon` 在经典版与 GTNH `3.4.39-GTNH` 中字节码完全一致，已接入 `44×44` 确定性网格精确定位器（`GalacticraftCore:dungeon`）并通过对照单元测试（涵盖月球、火星及附属行星） |
| **The Erebus** | `0.4.7` → PO2 | **已实装跑服验证（维度 66）**：已将全部 8 类真实地标结构（`WorldGenAntlionLair`、`WorldGenAntlionMaze`、`WorldGenDragonflyDungeon`、`WorldGenPyramid`、`WorldGenSpiderDungeons`、`WorldGenSwampHut`、`WorldGenUmbergolemHut`、`WorldGenWaspDungeon`）加入 `KnownStructures` 并补充中英文名称，默认过滤全部树木/植物/装饰杂项；实测干净捕获 `WorldGenSpiderDungeons`（x28）、`WorldGenWaspDungeon`（x6），零杂项 |
| **The Aether II** | `1.6`（+ Gilded Games Util `1.9`）→ PO2 | **已实装跑服验证（维度 3）**：默认过滤云层、树、花、湖等装饰，实测干净捕获 `aether:SliderLabyrinthEntrance`（x1），零杂项 |
| **Chocolate Quest（Better Dungeons）** | `1.1d` → 单装/冒险包常用 | **已实装跑服验证**：干净捕获 `chocolateQuest:WorldGeneratorNew`（x2），零杂项 |
| **DivineRPG** | `1.4.2`（`1.4.1.3` → Divine Journey） | **已实装跑服验证（主世界 + 冰界维度 57）**：主世界干净捕获 `divinerpg:WorldGenHut`，冰界干净捕获 `WorldGenArcherDungeon`、`WorldGenRollumDungeon`、`WorldGenHouse1..5`、`WorldGenLibrary`、`WorldGenWorkShop` 共 9 类建筑；已默认过滤 `WorldGenGiantTree`、`WorldGenLights*`、`WorldGenOres` 及暮色/维西亚树木植物等杂项 |
| **Advent of Ascension 2** | `2.4.B` → FTB Departed | 已完成离线类表审计（467 个 `net.nevermine.structures.*` / `dimension.*` 类），由 `WorldGenCapture` 通用自动记录 |
| **Runic Dungeons** | `1.1.7b` → Infinity Evolved、Crackpack；`1.1.6a` → Divine Journey | 独立符文地牢维度，结构固定网格，通常无需室外定位 |
| **Natura** | `2.2.0.1` / `2.2.1a2` / `2.8.25-GTNH` → 9 / 14 包 | **已实装跑服排查（`2.2.1a2`）**：主世界与下界产生 307 条非结构云层/大树/巨蘑菇记录，已默认过滤 `Natura:CloudGen`、`Natura:*Tree*`、`Natura:*Glowshroom*` |

### 群系与地图整合

| 模组 | 版本 → 用它的整合包 | 结论与后续事项 |
| --- | --- | --- |
| **Biomes O' Plenty** | `2.1.0.2308`（CurseForge 最新）→ GTNH 2.9.2、Space Astronomy、Journey to the Core | 实测版本：已修复原版群系被归入 `BiomesOPlenty:` 的问题，并默认过滤 `SpringForcedGenerator` |
| | `2.1.0.1889` → Infinity Evolved、TolkienCraft II；`2.1.0.1067` → Direwolf20 | `BiomeLocator` 按原版群系 ID 与 `BiomeGenBase` 注册类判断，不依赖具体 BOP 内部方法，版本无关 |
| **ExtrabiomesXL / RWG / RWG2** | ExtrabiomesXL `3.16.4`（Regrowth）；RWG `alpha-1.5.3` + RWG2 `2.0.9`（GTNH 2.9.2） | 走原版 `WorldChunkManager` 采样；待在 RWG/RWG2 下实测 `/locate biome` 采样准确性与性能 |
| **JourneyMap** | `5.1.4p2`（7 包）、`5.1.4p1`/`5.1.4`/`5.1.0`（3 包）、`5.2.x`（GTNH 2.9.2，共 **13 / 14 包**） | 均属 JourneyMap 5.x API（`journeymap.client.waypoint.WaypointStore` / `Waypoint`），与 `JourneyMapWaypoints` 的 V5 后端兼容 |
| | `6.0.10`（CurseForge 1.7.10 最新，fileId `10140751`） | **已完成反射适配（待实装客户端 UI 复核）**：已核对 `6.0.10` 字节码，在 `JourneyMapWaypoints` 中新增 V6 后端（`WaypointFactory.createWaypoint` + `journeymap.common.waypoint.WaypointStore.getInstance()` + `WaypointScope.self()`），与 5.x 自动共存 |

### Mixin 与 Forge 加载环境

本模组依赖 **UniMixins**（提供 GTNHMixins + MixinExtras，要求 Forge `10.13.4.1614`）。14 个整合包的实际情况如下：

| 整合包分组 | 代表整合包 | Forge 版本 | 内置 Mixin / 底层核心模组 | 安装本模组的方式 |
| --- | --- | --- | --- | --- |
| **现代 GTNH 生态** | GT New Horizons `2.9.2` | `10.13.4.1614` | **已内置 `UniMixins 0.3.1`**、FalsePatternLib `1.12.2`、GTNHLib `0.11.58`、Angelica `2.2.46`、ArchaicFix `0.8.2`、BugTorch `1.3.1`、CoreTweaks `0.3.4.8` | 直接放入本模组即可，**不要重复装 UniMixins**（已用 `UniMixins 0.3.1` + `GTNHLib 0.11.48` + GTNH AE2 实装跑服验证无冲突） |
| **传统 1614 整合包（9 个）** | FTB Infinity Evolved、AS2、PO2、SF2.5、Space Astronomy、Regrowth、Divine Journey、Crackpack、Journey to the Core | `10.13.4.1614` | 无内置 Mixin 加载器 | 额外安装 UniMixins（`unimixins-all-1.7.10`）+ 本模组即可 |
| **旧版 Forge 整合包（4 个）** | Direwolf20（`1558`）、TolkienCraft II（`1566`）、Mage Quest（`1448`）、Departed（`1448`） | `< 1614` | 无内置 Mixin 加载器 | 需先将整合包 Forge 升级至 `10.13.4.1614`，再安装 UniMixins + 本模组 |

### 基于本次普查的后续优先完善清单

- **已完成（全部 P0 + P1 + P2 核心项）**：
  - ✅ `TinkersIslandPrediction` 切换为正式 SRG 指纹 `1953f672fe526bd0` 并补跑 CurseForge 最新 `1.8.8.build991`（15/15）；
  - ✅ `RoguelikeDungeonPrediction` 扩充至 6 方法完整调用链指纹 `b6c172c03b27804d` 并补跑 CurseForge 最新 `1.5.0b`（15/15）；
  - ✅ `EtFuturumCompat` 完成 `2.6.66-GTNH` 字节码比对并以 `sameLogicAs("2df7fb4c76c615ff")` 登记，同时过滤下界 `etfuturum:EtFuturumWorldGenerator` 杂项；
  - ✅ `TwilightForest 2.4.3`、`RecurrentComplex 0.9.7.1.2`、`BattleTowers 1.7.10` 均已实装跑服验证通过；
  - ✅ 新增 `AE2MeteoriteCompat` + `Predictions.Builder#confirmedBy`，已在 `rv3-beta-6` 与 **`rv3-beta-1104-GTNH` + `UniMixins 0.3.1`** 实装跑服验证（GTNH 陨石 0 格偏移命中，50% 地形通过率，定档 `MEDIUM`，SRG 指纹 `e5505e288f1595bd`）；
  - ✅ 完成 **Thaumcraft `4.2.3.5`**、**Witchery `0.24.1`**、**Natura `2.2.1a2`** 与 **BOP 下界** 14 模组实装跑服排查，补充全部非结构杂项默认过滤；
  - ✅ 完成 **Galacticraft `3.0.12.504` / `3.4.39-GTNH`** 字节码核对并新增 `GalacticraftCompat`（`GalacticraftCore:dungeon` `44×44` 确定性网格精确定位器 + 单元测试，月球村庄由 `MapGenReplay` 自动支持）；
  - ✅ `JourneyMapWaypoints` 新增 **JourneyMap 6.x**（`6.0.10`）反射后端，全部 11 个反射类与方法签名已对照正式 JAR 核验通过；
  - ✅ 补齐低频/单包与社区分支 8 款实装跑服验证：**Roguelike Dungeons Continuation `1.5.5`**（`sameLogicAs("d8212466c8cffc80")` + 防级联 `chunksToSettle` 顺序优化，实测 15/15）、**Ruins `15.4`**（新增 `RuinsCompat`）、**Ancient Warfare 2 `2.4.115`**（新增 `AncientWarfareCompat`）、**Hardcore Ender Expansion `1.8.6`**（末地岛/塔自动精确重放 + 杂项过滤）、**The Erebus `0.4.7`**、**The Aether II `1.6`**、**Chocolate Quest `1.1d`**、**DivineRPG `1.4.2`**（+ AoA `2.4.B` 离线审计）。
- **可选增强（后续按需）**：
  1. 在有图形环境的客户端上肉眼复核 JourneyMap `6.0.10` 路径点渲染。

### 怎么复查

1. **拿到整合包的模组清单**：CurseForge 整合包与模组的文件列表可从 `https://api.cfwidget.com/<项目id>` 获取，下载地址为 `https://mediafilez.forgecdn.net/files/<文件id除以1000的商>/<余数>/<URL编码文件名>`。通过 HTTP `Range` 请求只读取 ZIP 末尾的中央目录与 `manifest.json`（及 GTNH 的 `overrides/mods/*.jar` 文件名列表），无需下载完整压缩包。
2. **离线核算正式 SRG 指纹**：同样用 HTTP `Range` 从 CurseForge CDN 或 GTNH Maven（`https://nexus.gtnewhorizons.com/repository/public/`）只拉取目标 `.class` 文件，按 `LogicFingerprint` 算法离线计算原始未反混淆字节码的指纹并与代码中的常量比对。
3. **检查反射签名**：用 `javap` 检查暮色森林 `TFFeature`、ReC `StructureGenerationData`、匠魂 `PHConstruct`/`DimensionBlacklist`、AE2 `Platform`/`MeteoriteWorldGen` 等反射目标在新版本中是否变动。
4. **实测定档**：需要新增实测的版本，在 `retro-locater/gradle.properties` 中临时开启 `use_dev_test_mods = true`，启动 `:retro-locater:runServer` 运行 `/retrolocate structure gen`、`/retrolocate structure verify` 与 `/retrolocate structure spotcheck`（做法见 [reliability.md](reliability.md)）。
