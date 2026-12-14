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
| **匠魂（Tinkers' Construct）** | `1.8.8`（`build988`）→ FTB Infinity Evolved、PO2、Space Astronomy、Regrowth、Direwolf20、Divine Journey、Crackpack、Journey to the Core | 实测版本（`EXACT`）。**审计发现**：`SlimeIslandGen` 继承了 MC `WorldGenerator`，开发环境（`rfg.deobf`）指纹为 `5c07121017d335d5`，**正式原始 JAR（SRG）指纹实为 `1953f672fe526bd0`**，待更新代码中的指纹常量 |
| | `1.8.8.build991`（CurseForge 最新）→ Agrarian Skies 2、SkyFactory 2.5、TolkienCraft II | 逻辑相同（SRG 指纹同为 `1953f672fe526bd0`） |
| | `1.8.7` → FTB Departed | 逻辑相同（SRG 指纹同为 `1953f672fe526bd0`） |
| | `1.14.124-GTNH` → GTNH 2.9.2 | 逻辑相同（SRG 指纹同为 `1953f672fe526bd0`；`PHConstruct.islandRarity`/`genIslandsFlat` 与 `DimensionBlacklist.isDimInBlacklist(int)` 签名经 `javap` 核对全部存在） |
| **Roguelike Dungeons** | `1.7.0-GTNH` → GTNH Maven 较新版 | 实测版本（`HIGH`）；当前 2 方法 SRG 指纹 `9904a8ef8200bde5` 与开发环境一致；**完整 6 方法调用链**（`DungeonGenerator#generate` + `Dungeon#{spawnInChunk,canSpawnInChunk,generateNear,getNearbyCoord,validLocation}`）SRG 指纹为 `b6c172c03b27804d` |
| | `1.6.6-GTNH` → GTNH 2.9.2 | 逻辑相同（2 方法与 6 方法 SRG 指纹均与 `1.7.0-GTNH` 完全一致） |
| | `1.5.0b`（CurseForge 最新）→ Crackpack、TolkienCraft II | 逻辑相同（2 方法与 6 方法 SRG 指纹均与 `1.7.0-GTNH` 完全一致，说明 1.7.10 原版与 GTNH 分支的选址调用链字节码完全相同；待扩充至 6 方法指纹并补测 `1.5.0b`） |
| **Doomlike Dungeons** | `1.11.0.1`（CurseForge 最新）→ 这 14 个包均未收录（单装/自定义包常用） | 实测版本（`EXACT`），正式 SRG 指纹 `152d2cd73516654d` 与开发环境一致 |
| **Et Futurum Requiem** | `2.6.2`（Modrinth / 独立最新版）→ 单装/现代自组包 | 实测版本（紫水晶 `HIGH`，SRG 指纹 `db998f4432973321` 与开发环境一致；海底神殿 `EXACT`） |
| | `2.6.66-GTNH` → GTNH 2.9.2 | **待核对与实测**：GTNH 维护分支打包在整合包 `overrides/mods` 中，尚未抽取字节码核对是否修改了 `EtFuturumWorldGenerator` / `OceanMonument` / `ConfigWorld` |
| **Applied Energistics 2** | `rv3-beta-6`（CurseForge 最新）→ Infinity Evolved、AS2、PO2、SF2.5、Space Astronomy、Divine Journey；`rv2-stable-10` → Regrowth、DW20、Crackpack；`rv3-beta-5` → TolkienCraft II | 无 `Platform.seedFromGrid`，自动跳过网格预测并安全回退到通用已生成捕获（传统 AE2 陨石按探索顺序动态放点，无法预测） |
| | `rv3-beta-1104-GTNH` → GTNH 2.9.2 | **待修正与实测**：离线 `javap -c` 核对了 `MeteoriteWorldGen#generate` + `Platform#seedFromGrid`（SRG 指纹 `e5505e288f1595bd`），发现关键逻辑差异——`meteoriteSpawnChance` 掷骰失败（`check == 0`）时**仍会生成陨石**，只是改为 `y = 128` 地下生成而非 `y = 180..199` 空中坠落（当前代码误把 `check != 1` 当作不生成），待修正并实装跑服验证 |

### 精确定位和读取模组自己数据的模组

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| **暮色森林（The Twilight Forest）** | `2.3.8` → 单装开发测试版 | 实测版本（`EXACT`，维度 7 全部 16 类地标正常定位） |
| | `2.3.7` → Infinity Evolved、Direwolf20、Divine Journey、Crackpack | 不受版本影响：`javap` 核对 `TFFeature` 的 `featureList`、`name`、`size`、`isStructureEnabled`、`getFeatureDirectlyAt`、`getNearestFeature`、`getFeatureForRegion`、`getNearestCenterXYZ` 签名完全一致 |
| | `2.4.3`（CurseForge 最新）→ 单装/现代自组包 | 不受版本影响：`javap` 核对上述 `TFFeature` 字段与方法签名完全一致 |
| | `2.7.47` → GTNH 2.9.2 | 不受版本影响：`javap` 核对上述 `TFFeature` 字段与方法签名完全一致（后续可随 GTNH 组合实跑复核） |
| **Recurrent Complex** | `0.9.7.1.1` → 单装开发测试版 | 实测版本（读取 `ivorius.reccomplex.worldgen.StructureGenerationData` + `Entry#boundingBox()`） |
| | `0.9.7.1.2`（CurseForge 最新）→ 这 14 个包均未收录 | 不受版本影响：`javap` 核对 `StructureGenerationData.get(World)`、`entryMap`、`instanceMap`、`Entry#getStructureID()`、`Entry#boundingBox()` 与 `0.9.7.1.1` 完全一致 |
| **模组村庄组件**（Forestry、BuildCraft、Railcraft、Immersive Engineering、TConstruct、Mystcraft 等） | Forestry `3.6`/`4.2`/`4.11-GTNH`、BuildCraft `7.1.x`、Railcraft `9.8`/`9.12`/`9.17-GTNH`、IE `0.7.7`、Mystcraft `0.12.3.x` → 几乎覆盖全部非空岛整合包 | 不受版本影响：`VillageComponentSource` 与 `MapGenReplay` 直接调用 `VillagerRegistry` 与原版 `MapGenVillage` 重放村庄布局 |
| **Battle Towers** | 1.7.10 原版 → 这 14 个包均未收录（Hexxit 系 / 冒险自组包常用） | 代码已对接 `AS_BT_WorldGen` 塔列表，尚未挂实装 JAR 实跑 |

### 按记录查找的模组（高频出现在 1.7.10 整合包中）

这些模组通过本模组的 `WorldGenCapture`（`IWorldGenerator` / `WorldGenerator` 捕获 + `MapGenStructure` 追踪）自动发现已生成结构，原则上不依赖小版本：

| 模组 | 版本 → 用它的整合包 | 说明与后续建议 |
| --- | --- | --- |
| **Thaumcraft 4** | `4.2.3.5` → **11 / 14 包**（含 GTNH 2.9.2，全 1.7.10 事实唯一版本） | 已列入 `WorldGenCapture` 白名单；待实装跑服确认神秘遗迹、邪教祭坛、古冢等生成器类名及过滤杂项（矿/树） |
| **Witchery** | `0.24.1` → **10 / 14 包**（含 GTNH 2.9.2，全 1.7.10 事实唯一版本） | 已列入 `WorldGenCapture` 白名单；待实装跑服确认石阵、哥布林小屋、女巫建筑与村落组件（`Witchery` 也有 `MapGen` / 村庄扩展） |
| **Ruins** | `1.7.10` → Mage Quest、Regrowth、TolkienCraft II | 通用捕获可记录笼统生成器；按地表动态放置，无法按种子预测 |
| **Galacticraft** | `3.0.12.375/498/504` → PO2、Space Astronomy、Crackpack；`3.4.39-GTNH` → GTNH 2.9.2 | 月球/火星地牢与村庄走 `MapGenStructure`（`MapGenDungeon`、`MapGenMoonVillage`），理论上 `MapGenReplay` 可直接精确定位，待实装验证 |
| **Hardcore Ender Expansion** | `1.8.6` → Journey to the Core；`1.8.4` → Departed；`1.12.32-GTNH` → GTNH 2.9.2 | 末地岛屿与建筑，待实装检查通用捕获与杂项过滤 |
| **Runic Dungeons** | `1.1.7b` → Infinity Evolved、Crackpack；`1.1.6a` → Divine Journey | 独立符文地牢维度，结构固定网格，通常无需室外定位 |
| **Natura** | `2.2.0.1` / `2.2.1a2` / `2.8.25-GTNH` → 9 / 14 包 | 下界云层、红木等可能触发大体积生成器记录，待实装检查是否需默认过滤 |
| **其他单包冒险/维度模组** | The Erebus `0.4.7`（PO2）、The Aether II `1.6`（PO2）、Ancient Warfare 2 `2.4.115`（TolkienCraft II）、Advent of Ascension `2.4.B`（Departed）、DivineRPG `1.4.1.3`（Divine Journey） | 通用捕获 + `MapGenStructure` 追踪自动兜底 |

### 群系与地图整合

| 模组 | 版本 → 用它的整合包 | 结论与后续事项 |
| --- | --- | --- |
| **Biomes O' Plenty** | `2.1.0.2308`（CurseForge 最新）→ GTNH 2.9.2、Space Astronomy、Journey to the Core | 实测版本：已修复原版群系被归入 `BiomesOPlenty:` 的问题，并默认过滤 `SpringForcedGenerator` |
| | `2.1.0.1889` → Infinity Evolved、TolkienCraft II；`2.1.0.1067` → Direwolf20 | `BiomeLocator` 按原版群系 ID 与 `BiomeGenBase` 注册类判断，不依赖具体 BOP 内部方法，版本无关 |
| **ExtrabiomesXL / RWG / RWG2** | ExtrabiomesXL `3.16.4`（Regrowth）；RWG `alpha-1.5.3` + RWG2 `2.0.9`（GTNH 2.9.2） | 走原版 `WorldChunkManager` 采样；待在 RWG/RWG2 下实测 `/locate biome` 采样准确性与性能 |
| **JourneyMap** | `5.1.4p2`（7 包）、`5.1.4p1`/`5.1.4`/`5.1.0`（3 包）、`5.2.x`（GTNH 2.9.2，共 **13 / 14 包**） | 均属 JourneyMap 5.x API（`journeymap.client.waypoint.WaypointStore` / `Waypoint`），与当前 `JourneyMapWaypoints` 兼容 |
| | `6.0.10`（CurseForge 1.7.10 最新，fileId `10140751`） | **待适配**：已检查 `journeymap-forge-1.7.10-6.0.10.jar` 类列表，5.x 的 `WaypointStore` 已被重构移除，当前路径点集成在 JM 6.x 下会静默跳过（不影响崩溃） |

### Mixin 与 Forge 加载环境

本模组依赖 **UniMixins**（提供 GTNHMixins + MixinExtras，要求 Forge `10.13.4.1614`）。14 个整合包的实际情况如下：

| 整合包分组 | 代表整合包 | Forge 版本 | 内置 Mixin / 底层核心模组 | 安装本模组的方式 |
| --- | --- | --- | --- | --- |
| **现代 GTNH 生态** | GT New Horizons `2.9.2` | `10.13.4.1614` | **已内置 `UniMixins 0.3.1`**、FalsePatternLib `1.12.2`、GTNHLib `0.11.58`、Angelica `2.2.46`、ArchaicFix `0.8.2`、BugTorch `1.3.1`、CoreTweaks `0.3.4.8` | 直接放入本模组即可，**不要重复装 UniMixins**（后续需用 `UniMixins 0.3.1` 补跑实测确认无冲突） |
| **传统 1614 整合包（9 个）** | FTB Infinity Evolved、AS2、PO2、SF2.5、Space Astronomy、Regrowth、Divine Journey、Crackpack、Journey to the Core | `10.13.4.1614` | 无内置 Mixin 加载器 | 额外安装 UniMixins（`unimixins-all-1.7.10`）+ 本模组即可 |
| **旧版 Forge 整合包（4 个）** | Direwolf20（`1558`）、TolkienCraft II（`1566`）、Mage Quest（`1448`）、Departed（`1448`） | `< 1614` | 无内置 Mixin 加载器 | 需先将整合包 Forge 升级至 `10.13.4.1614`，再安装 UniMixins + 本模组 |

### 基于本次普查的后续优先完善清单

1. **P0 — 修正生产 SRG 指纹与方法链**
   - `TinkersIslandPrediction`：将指纹由开发环境值 `5c07121017d335d5` 修正为正式 SRG 指纹 `1953f672fe526bd0`（一次性覆盖 `1.8.7` / `1.8.8.build988` / `1.8.8.build991` / `1.14.124-GTNH` 全部 13 个整合包）；
   - `RoguelikeDungeonPrediction`：指纹覆盖扩充至完整 6 方法调用链（SRG 指纹 `b6c172c03b27804d`，统一覆盖 CurseForge `1.5.0b`、`1.6.6-GTNH`、`1.7.0-GTNH`）；
   - 为 `Predictions.Builder` 补齐 1.12.2 同款的 `sameLogicAs(...)` 等效指纹接口。
2. **P1 — 补齐 GTNH 核心差异项与 AE2 陨石修正**
   - 修正 `AE2MeteoritePrediction` 中 `check == 0` 仍会在地下 `y=128` 生成陨石的逻辑，并挂 `appliedenergistics2-rv3-beta-1104-GTNH` 实装跑服验证、定档与录入指纹 `e5505e288f1595bd`；
   - 抽检并实测 GTNH 2.9.2 的 `etfuturum-2.6.66-GTNH`（与独立 `2.6.2` 对比）以及 `UniMixins 0.3.1` 兼容；
   - 用 CurseForge 最新版 `TwilightForest 2.4.3`、`RecurrentComplex 0.9.7.1.2`、`Roguelike 1.5.0b`、`TConstruct 1.8.8.build991` 补跑一轮验证。
3. **P2 — 高频传统模组实装排查与 JourneyMap 6.x 适配**
   - 实装跑服检查 **Thaumcraft `4.2.3.5`**（11/14 包）、**Witchery `0.24.1`**（10/14 包）、**Natura**（9/14 包）和 **Galacticraft**（4/14 包）的通用捕获记录、MapGen 重放与杂项过滤名单；
   - 适配 **JourneyMap 6.x**（`journeymap-forge-1.7.10-6.0.10.jar`）的路径点 API，与现有 5.x 反射实现并存。

### 怎么复查

1. **拿到整合包的模组清单**：CurseForge 整合包与模组的文件列表可从 `https://api.cfwidget.com/<项目id>` 获取，下载地址为 `https://mediafilez.forgecdn.net/files/<文件id除以1000的商>/<余数>/<URL编码文件名>`。通过 HTTP `Range` 请求只读取 ZIP 末尾的中央目录与 `manifest.json`（及 GTNH 的 `overrides/mods/*.jar` 文件名列表），无需下载完整压缩包。
2. **离线核算正式 SRG 指纹**：同样用 HTTP `Range` 从 CurseForge CDN 或 GTNH Maven（`https://nexus.gtnewhorizons.com/repository/public/`）只拉取目标 `.class` 文件，按 `LogicFingerprint` 算法离线计算原始未反混淆字节码的指纹并与代码中的常量比对。
3. **检查反射签名**：用 `javap` 检查暮色森林 `TFFeature`、ReC `StructureGenerationData`、匠魂 `PHConstruct`/`DimensionBlacklist`、AE2 `Platform`/`MeteoriteWorldGen` 等反射目标在新版本中是否变动。
4. **实测定档**：需要新增实测的版本，在 `retro-locater/gradle.properties` 中临时开启 `use_dev_test_mods = true`，启动 `:retro-locater:runServer` 运行 `/retrolocate structure gen`、`/retrolocate structure verify` 与 `/retrolocate structure spotcheck`（做法见 [reliability.md](reliability.md)）。
