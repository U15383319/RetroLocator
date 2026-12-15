## Retro Locator Almanac (1.7.10) 对各模组的兼容

[← 返回 README](../README.md) · 可信度和实测数据见 [reliability.md](reliability.md) · 热门整合包版本普查见 [modpacks.md](modpacks.md)

### 通用定位机制（1.7.10）

1.7.10 原版尚无 `/locate` 指令，也没有 1.9+ 的 `StructureTemplate` 和 `ILootContainer` / LootTable 体系。本模组通过 **UniMixins（GTNHMixins + MixinExtras）+ ASM 捕获** 提供与 1.12.2 对齐的定位能力：

1. **原版与 `MapGenStructure` 模组结构（未探索区域可精确查找）**：
   - `MixinMapGenStructure` 追踪各维度所有注册的 `MapGenStructure` 实例，配合 `MapGenReplay` 离线重放 `canSpawnStructureAtCoords` / `getStructureStart`（不生成区块）。
   - 对村庄、神殿/女巫小屋、下界要塞、要塞等采用 `O(rings²)` 网格/区域扫描；对矿井及其他自定义 `MapGenStructure` 模组结构按圈重放种子。
   - **1.7.10 特殊处理**：通过 `AnvilChunkLoaderAccessor` 直接查询已加载/已落盘区块状态，避免调用 1.7.10 `RegionFileCache.createOrLoadRegionFile` 在未生成区域创建空 `.mca` 文件的泄漏问题。
2. **通用模组结构捕获（`WorldGenCapture`）**：
   - 通过 Mixin 包装 `GameRegistry.generateWorld` 里的 `IWorldGenerator` 与 `WorldGenerator#generate`，结合方块变化体积、方块种类多样性与结构名白名单/黑名单，在区块生成时自动记录大型建筑或已知结构，保存到各维度的 `WorldSavedData`（`retrolocater_structures`）。
   - 仅记录实际生成的结构，**不存在误报**；对未探索区域则需依赖下方专门兼容或种子预测。
3. **群系定位（`BiomeLocator`）**：
   - 直接采样各维度的 `WorldChunkManager`（不触发区块生成），支持原版与模组维度/群系。
   - 兼容 Biomes O' Plenty 等替换原版 `BiomeGenBase` 实现的模组：按 1.7.10 原版群系 ID（`0..39` 与原版变体 ID）保留 `minecraft:` 命名空间，同时将自定义群系保留在各自模组命名空间下。
4. **未开启战利品箱追踪（1.7.10 方案 A）**：
   - 1.7.10 没有原版 `LootTable` 字段，本模组通过 `MixinChestGenHooks` + `MixinWeightedRandomChestContent` 捕获通过 `ChestGenHooks` / `WeightedRandomChestContent` 填充的容器并记录其战利品分类（如 `dungeonChest`、`mineshaftCorridor`、`villageBlacksmith`、`strongholdLibrary` 等）；
   - 同时在区块填充结束后扫描非空容器作为兜底（标记为通用 `worldgen`），玩家首次打开或破坏容器即自动清除记录。

### 专门兼容（精确定位与读取模组自身数据）

全部通过反射接入，不增加编译期硬依赖；若遇到不兼容版本会在日志中降级提示并安全退回通用捕获。

| 模组 | 结构 ID 示例 | 未探索区域 | 原理与实测状态 |
| --- | --- | --- | --- |
| **The Twilight Forest** | `TwilightForest:lich_tower`、`naga_courtyard`、`hydra_lair`、`dark_tower`、`ice_tower`、`final_castle` 等全部 16 类地标 | ✅ 精确 | 直接按 16×16 区块网格调用模组自身的 `TFFeature` 方法（`getFeatureDirectlyAt` / `getNearestCenterXYZ`）。实测 `2.4.3`（与 `2.3.8`）维度 7 全部 16 类地标正常列出与定位；`javap` 核对 `2.3.7`、`2.7.47`（GTNH 2.9.2）签名完全一致。默认过滤重复的 `TwilightForest:TFFeature` 通用捕获项 |
| **Et Futurum Requiem（海底神殿）** | `etfuturum:ocean_monument` | ✅ 精确 | 在原版 1.8 的 `spacing=32, separation=5, salt=10387313` 网格上以 `O(rings²)` 扫描并调用 `OceanMonument#canSpawnAt`，遵循 `ConfigWorld.enableOceanMonuments`。实测 `2.6.2` 毫秒级定位 `[648, ~, 744]` |
| **Galacticraft（月球/火星地牢）** | `GalacticraftCore:dungeon` | ✅ 精确 | 反射检测当前维度 `IChunkProvider` 是否持有 `MapGenDungeon` 字段（自动覆盖月球、火星及使用 `MapGenDungeon` 的行星附属），以 `O(rings²)` 扫描其确定性 `44×44` 区块网格（`seed + dim + 4291754`）。已核对经典 `3.0.12.504` 与 GTNH `3.4.39-GTNH` 字节码完全一致并通过单元测试；月球村庄（`MapGenVillageMoon`）由 `MapGenReplay` 自动支持 |
| **模组村庄组件** | `TConstruct:SmelteryStructure`、`TConstruct:ToolWorkshopStructure`、`Rc:Village*`、Forestry/Railcraft/BuildCraft/IE/Mystcraft 等 | ✅ 精确 | 复现原版 `MapGenVillage` + `VillagerRegistry` 的确定性村庄拼装布局，未探索村庄也可按组件精确查找。实测匠魂冶炼炉/工匠作坊与 ReC 村庄建筑均正确识别 |
| **Recurrent Complex** | `reccomplex:BigClockworkSite`、`MeteorSite`、`SmallAbandonedMine`、`ShrineSmallFire` 等 | ❌（已生成） | 读取 `ivorius.reccomplex.worldgen.StructureGenerationData`（`Entry#boundingBox()`），装本模组之前生成的结构也能找到，并自动屏蔽笼统的 `reccomplex:RCForgeEventHandler`。实测 `0.9.7.1.2`（与 `0.9.7.1.1`）均正常列出具名结构。（注：0.9.7.1.x 自身将数据写入全局 `mapStorage`，跨维度共享） |
| **Applied Energistics 2（已生成陨石）** | `appliedenergistics2:MeteoriteWorldGen` | ❌（传统版）/ ✅ 结合预测（GTNH） | 通过 `AE2MeteoriteCompat` 反射读取 AE2 自身的 `IWorldSpawnData`（`AE2/spawndata/<dim>_*.dat` 及 GTNH 内存 `cache`），涵盖装本模组前已生成的陨石与 `TickHandler` 异步落块。实测 `rv3-beta-6` 成功定位 `[-160, ~, 64]` |
| **Battle Towers** | `battletowers:battle_tower` | ❌（已生成） | 反射读取 Battle Towers 自身维护的已生成塔列表（`WorldGenHandler` / `BattletowerPositionsFile.txt`），塔的位置取决于玩家探索顺序与最小间距，不适合种子预测。已实装 `BattleTowers-1.7.10.jar` 验证生成与重启重载定位 |
| **Ruins** | `AS_Ruins:CastleModified`、`Mausoleum`、`AlchemistsDungeon`、`ZombieHut` 等 | ❌（已生成） | 通过 `RuinsCompat` 反射读取 `RuinsMod.generatorMap` → `RuinGenerator.registeredRuins`（并回退解析维度目录下的 `RuinsPositionsFile.txt`），暴露实际模板名、过滤 `SpawnPointBlock` 哨兵并自动屏蔽笼统的 `RuinsMod$RuinsWorldGenerator`；装本模组前生成的遗迹也可查。已实装 `Ruins 15.4` 验证 22 种具名模板 |
| **Ancient Warfare 2** | `AncientWarfareStructure:big_fortress`、`large_village`、`pirate_fortress`、`trading_post` 等 | ❌（已生成） | 通过 `AncientWarfareCompat` 反射读取 `AWGameData.INSTANCE.getData(world, StructureMap.class)`，按实际模板名定位已生成建筑（含装本模组前生成的），并自动屏蔽笼统的 `WorldStructureGenerator`。已实装 `2.4.115` 验证 |
| **Hardcore Ender Expansion** | `HardcoreEnderExpansion:hardcoreenderdragon_EndIsland`、`hardcoreenderdragon_EndTower` | ✅ 精确 | 模组自身的 `MapGenIsland` 与 `MapGenTower` 继承原版 `MapGenScatteredFeature` 且不重写 `MapGenBase.generate`，由本模组 `MapGenReplay` 自动精确重放未探索末地结构。已实装 `1.8.6` 验证 |

### 按种子预测（未探索区域可查）

通过重放 Forge 的区块随机数（`ForgeChunkRandom`）或模组自有网格算法，在不生成区块的前提下推算候选结构坐标。命中率、版本实测数据与逻辑指纹见 [reliability.md](reliability.md) 与 [modpacks.md](modpacks.md)。

| 模组 | 结构 ID | 推算方式 | 实测档位与状态 |
| --- | --- | --- | --- |
| **匠魂（Tinkers' Construct）** | `TConstruct:SlimeIslandGen` | 重放 `ForgeChunkRandom.nextInt(PHConstruct.islandRarity) == 0`，结合 `DimensionBlacklist.isDimInBlacklist` 与超平坦配置。1.7.10 命中后直接建岛，不进延迟等待队列 | **精确 (`EXACT`)**（`1.8.8` 实测 19/19；离线 SRG 指纹核对覆盖 `1.8.7`、`1.8.8.build991`、`1.14.124-GTNH`） |
| **Doomlike Dungeons** | `dldungeonsjdg:GenerationHandler`（或 `dldungeonsjbg:`） | 重放 `GenerationHandler` 网格中心公式（`seed + dim + 2027*(cx/cell) + 1987*(cz/cell)`）、出生点最小距离、排除群系与 `BiomeSets.getTheme` | **精确 (`EXACT`)**（`1.11.0.1` 实测 19/19） |
| **Et Futurum Requiem（紫水晶）** | `etfuturum:WorldGenGeode` | 重放 `EtFuturumWorldGenerator` 首段 `ForgeChunkRandom` 坐标与 `amethystRarity` 掷骰及维度黑白名单 | **高 (`HIGH`)**（`2.6.2` 实测连片 93.0%、定点 15/15；`2.6.66-GTNH` 紫水晶字节码段逐条一致，已通过 `sameLogicAs` 登记） |
| **Roguelike Dungeons** | `Roguelike:DungeonGenerator` | 重放 `Dungeon#canSpawnInChunk` 网格 + `SPAWNCHANCE` 与 `generateNear` 50 次选址（40~100 格，排除海洋/河流/沙滩/蘑菇岛）。实际中心最大偏移实测 175 格，匹配半径校准为 180；`chunksToSettle` 会先加载目标落点周边区块以兼容 Continuation 防级联 `chunkExists` 守卫 | **高 (`HIGH`)**（`1.5.0b`、`1.7.0-GTNH` 与 `Continuation 1.5.5` 均实测定点 15/15，`CONFIRM` 实时确认通过；覆盖指纹 `b6c172c03b27804d` 与 `d8212466c8cffc80`） |
| **Applied Energistics 2（GTNH 网格版）** | `appliedenergistics2:MeteoriteWorldGen` | 仅当检测到 GTNH/Unofficial 的 `Platform#seedFromGrid` 时启用，重放 `minMeteoriteDistance` 网格与 `meteoriteSpawnChance`（`check == 1` 空中 `y=180..199`，`check == 0` 地下 `y=128`），并由 `AE2MeteoriteCompat` 提供 `confirmedBy` 实锤；传统 rv2/rv3 自动回退到已生成记录 | **中 (`MEDIUM`)**（`rv3-beta-1104-GTNH` 实测 2/2 真实陨石 0 格水平偏移命中，2/4 被地形否决；正式 SRG 指纹 `e5505e288f1595bd`） |

### 通用捕获白名单与默认杂项过滤

- **内置已知结构白名单（不限体积记录）**：Thaumcraft 4（`thaumcraft:*` 相关结构生成器）、Witchery（`witchery:*`）、The Erebus（8 类地标结构生成器）、Et Futurum、Chocolate Quest、AE2 陨石等。
- **内置默认排除的非结构杂项**：`thaumcraft:WorldGenBigMagicTree` / `WorldGenGreatwoodTrees` / `WorldGenSilverwoodTrees`、`etfuturum:WorldGenDeepslateLayerBlob` / `EtFuturumWorldGenerator`、`Natura:CloudGen` / `*Tree*` / `*Glowshroom*`、`BiomesOPlenty:SpringForcedGenerator` / `WorldGenBoneSpine` / `WorldGenBOPBigMushroom` / `WorldGenLakes*` / 植物树花、`erebus:*` 树木/植物/水坑装饰、`aether:AetherGen*Tree*` / 云 / 花 / 湖、`HardcoreEnderExpansion:WorldGenBlob` / 矿物 / 黑曜石尖刺 / 陨星、`divinerpg:*Tree*` / `WorldGenLights*` / 矿物 / 植物、`TwilightForest:TFFeature`（由暮色专门兼容接管），均可在 `config/retrolocater.cfg` 中自定义调整。

### 地图模组集成（指南针系列）

结构指南针（`retro-structure-compass`）的自动路径点通过反射同时支持 **JourneyMap 5.x**（`5.1.x` / `5.2.x`，`journeymap.client.waypoint.WaypointStore`）与 **JourneyMap 6.x**（`6.0.x`，`WaypointFactory` + `journeymap.common.waypoint.WaypointStore` + `WaypointScope.self()`），按已安装版本自动选择后端。

### 不做预测的结构

- **完全取决于探索顺序的结构**：如 Battle Towers（按离已生成塔的最小距离决定）、传统 AE2 rv2/rv3 陨石（按已生成陨石最小距离决定）、Ruins（按地表地形与邻近遗迹决定）。这类结构只读取模组存档或依赖通用已生成记录，不做不可靠的盲目跑图。
