## 1.7.10 预测可信度与实测数据

[← 返回 README](../README.md) · 各模组怎么定位见 [compatibility.md](compatibility.md) · 热门整合包版本普查见 [modpacks.md](modpacks.md)

### 可信度档位

每种按种子找到的结构都标有一个可信度档位，表示“按预测坐标前往时，该位置上结构真的存在的比例”（不计漏报）：

- **精确 (`EXACT`)**：位置完全由种子、维度与配置决定，不存在生成前地形否决（原版结构与 `MapGenStructure` 重放、村庄组件、暮色森林地标、Et Futurum 海底神殿，以及实测 100% 命中的 1.7.10 匠魂粘液岛与 Doomlike 地牢）。
- **高 (`HIGH`)**：八成以上（实测 93%~100%，但受局部地形/流体/基岩检查否决，可能出现少量多报）。
- **中 (`MEDIUM`)**：四到八成；**低 (`LOW`)**：两到四成；**极低 (`VERY_LOW`)**：不到两成；**未知 (`UNKNOWN`)**：缺少实测依据，或已装模组版本与实测版本不同且逻辑指纹发生变化。

每次 `/locate` 搜索会按档位与配置决定直接返回预测（`PREDICT`）、动态生成少量区块确认（`CONFIRM`），还是只查已生成记录（`GENERATED`）。

### 版本检测与逻辑指纹

每种经过实测的种子预测都在代码里记录了实测模组版本号与被重放方法的**逻辑指纹**（`LogicFingerprint`，对字节码指令、常量、跳转与模组自有成员名做哈希，忽略行号等调试信息）：

- 版本号与实测一致：直接采用实测档位。
- 版本号不同但逻辑指纹一致：沿用实测档位，并提示版本不同但逻辑未变。
- 版本号不同且逻辑指纹不同（或无法读取字节码）：保守降级为“未知”，提示当前版本与实测版本。

可通过 `/retrolocate structure predictions <id> [个数] [维度]` 查看当前运行时计算的逻辑指纹与预测状态。

### 测试环境与方法

- **环境**：Minecraft 1.7.10 + Forge + UniMixins `0.1.22` / **`0.3.1`**，默认配置先后加载了 16 个 1.7.10 热门实装模组：
  - The Twilight Forest `2.3.8` / **`2.4.3`**（CurseForge 最新）
  - Tinkers' Construct `1.7.10-1.8.8.build988` / **`1.7.10-1.8.8.build991`**（CurseForge 最新，+ Mantle `0.3.2b`）
  - Roguelike Dungeons `1.7.0-GTNH` / **`1.5.0b`**（CurseForge 最新）
  - Doomlike Dungeons **`1.11.0.1`**（CurseForge 最新）
  - Et Futurum Requiem **`2.6.2`**（Modrinth 最新）
  - Recurrent Complex `0.9.7.1.1` / **`0.9.7.1.2`**（CurseForge 最新，+ IvToolkit `1.2.1`）
  - Biomes O' Plenty **`2.1.0.2308`**（CurseForge / Modrinth 最新）
  - Thaumcraft **`4.2.3.5`** (+ Baubles `1.0.1.10`)、Witchery **`0.24.1`**、Natura **`2.2.1a2`**
  - Battle Towers **`BattleTowers-1.7.10.jar`**
  - Applied Energistics 2 **`rv3-beta-6`**（传统版）与 **`rv3-beta-1104-GTNH`**（GTNH 2.9.2 网格版，+ GTNHLib `0.11.48`）
- **种子**：`predictall`。
- **连片生成**：使用 `/retrolocate structure gen 35 0` 预生成主世界 `71×71 = 5,041` 个区块（约 ±560 格），使用 `/retrolocate structure gen 20 -1` 预生成下界 `41×41 = 1,681` 个区块（约 ±320 格），再用 `/retrolocate structure verify` 统计命中、漏报与多报。
- **定点生成**：使用 `/retrolocate structure spotcheck <id> 15 0`，对距原点最近的 15 个预测点分别生成触发区块（`Predictions.chunksToSettle`）及目标坐标周围 3×3 区块，统计实际命中率与最大坐标偏移（`maxOffset`）。
- **实时确认模式测试**：直接执行 `/locate structure Roguelike:DungeonGenerator confirm`，验证 `PredictionConfirmer` 在未生成区域按需生成并实锤坐标。

### 实测结果

| 结构（ID） | 实测版本 | 可信度 | 连片生成（实际 / 被预测到 / 预测了但没生成） | 定点 15 个（实锤 / 最大偏移） | 逻辑指纹 |
| --- | --- | --- | --- | --- | --- |
| 匠魂粘液岛（`TConstruct:SlimeIslandGen`） | `1.7.10-1.8.8.build991`（同 `build988`） | **精确** | 4 / **4** / 0 | **15/15**（`maxOffset=3` 格） | `1953f672fe526bd0`（正式 SRG；覆盖 `1.8.7`/`build988`/`build991`/`1.14.124-GTNH`） |
| Doomlike 地牢（`dldungeonsjdg:GenerationHandler`） | `1.11.0.1` | **精确** | 4 / **4** / 0 | **15/15**（`maxOffset=14` 格） | `152d2cd73516654d`（正式 SRG） |
| Et Futurum 紫水晶母岩（`etfuturum:WorldGenGeode`） | `2.6.2` | **高** | 81 / **80**（另 1 个边界外触发） / 6（93.0%） | **15/15**（`maxOffset=12` 格） | `db998f4432973321`（另以 `sameLogicAs` 登记 `2.6.66-GTNH`: `2df7fb4c76c615ff`） |
| Roguelike 地牢（`Roguelike:DungeonGenerator`） | `1.5.0b`（同 `1.7.0-GTNH`） | **高** | 5 / **4**（另 1 个边界外触发） / 0 | **15/15**（`maxOffset=175` 格） | `b6c172c03b27804d`（6 方法完整链；覆盖 `1.5.0b`/`1.6.6-GTNH`/`1.7.0-GTNH`） |
| AE2 GTNH 陨石（`appliedenergistics2:MeteoriteWorldGen`） | `rv3-beta-1104-GTNH` | **中** | 2 / **2** / 2（50.0%，`maxOffset=0` 格） | — | `e5505e288f1595bd`（正式 SRG；配合 `AE2MeteoriteCompat` 实锤） |
| Et Futurum 海底神殿（`etfuturum:ocean_monument`） | `2.6.2` | **精确** | 确定性网格扫描（`/locate` 毫秒级返回 `[648, ~, 744]`） | — | 确定性调用 `OceanMonument#canSpawnAt` |
| 暮色森林 16 类地标（`TwilightForest:*`） | `2.4.3`（同 `2.3.8`） | **精确** | 维度 7 全部 16 类地标正常列出并按 `TFFeature` 16×16 网格定位 | — | 确定性调用 `TFFeature` |
| 模组村庄组件（`TConstruct:*`、`Rc:Village*` 等） | 同上 | **精确** | 与原版村庄一并由 `MapGenReplay` + `VillagerRegistry` 重放 | — | 确定性村庄布局重放 |

### 实测细节与校准说明

1. **匠魂粘液岛为何在 1.7.10 定为“精确”（与 1.12.2 不同）**：
   1.12.2 匠魂在周围 8 个区块未全加载时会把岛塞进内存等待队列、容易丢失；而 1.7.10 `SlimeIslandGen` 在 `ForgeChunkRandom.nextInt(islandRarity) == 0` 命中后直接建岛，连片 4/4 与定点 15/15 全部命中，最大偏移仅 3 格。
2. **Et Futurum 紫水晶母岩（93.0%）**：
   连片 86 个预测命中 80 个，6 个未生成均由生成点的局部方块/地形条件否决（其中 4 个位于已被观察过的区块内，会被 `/locate` 自动跳过）；1 个位于 `(-529, -220)` 的漏报处于连片区域边缘，其触发区块在预生成范围之外。
3. **Roguelike 地牢（偏移校准与 `CONFIRM` 实测）**：
   - Roguelike 在触发区块周围 40~100 格内尝试 50 个候选点，叠加上地牢自身结构范围，实测定点最大偏移达到 **175 格**，因此已将 `matchDistance` 从 `140` 校准为 **`180`**。
   - 连片中的 1 个漏报 `(537, 168)` 同样是触发区块位于 ±540 格边界之外。
   - 50 个候选点在极端地形/洞穴下仍可能全部被否决，因此保守定为 **高** 而非 **精确**。
   - 执行 `/locate structure Roguelike:DungeonGenerator confirm` 时，`PredictionConfirmer` 在约 2 秒内增量生成区块并成功确认 `[211, ~, -109]` 处的真实地牢。
4. **实测中顺带发现并修复的 1.7.10 兼容问题**：
   - **Recurrent Complex `0.9.7.1.1`**：1.7.10 类名为 `ivorius.reccomplex.worldgen.StructureGenerationData` 且边界盒方法名为 `Entry#boundingBox()`（而非 1.12.2 的 `WorldStructureGenerationData` / `getBoundingBox()`）。修复后成功读取 25 种具名结构（如 `reccomplex:BigClockworkSite`、`MeteorSite`、`SmallAbandonedMine`）并屏蔽无效的 `reccomplex:RCForgeEventHandler`。（注：RC `0.9.7.1.1` 自身将 `StructureGenerationData` 写入全局 `mapStorage`，故跨维度共享。）
   - **Biomes O' Plenty `2.1.0.2308`**：BOP 会替换原版群系类实例，原逻辑会将 `plains`/`forest` 等误归入 `BiomesOPlenty:` 命名空间；现已按 1.7.10 原版群系 ID（`0..39` 及原版变体 ID）保留 `minecraft:` 命名空间，同时正确保留 BOP 自定义群系（如 `BiomesOPlenty:polar_chasm`、`BiomesOPlenty:corrupted_sands`）。
   - **默认杂项过滤**：实测中捕捉到的非结构生成器 `etfuturum:WorldGenDeepslateLayerBlob`、`BiomesOPlenty:SpringForcedGenerator` 与重复记录项 `TwilightForest:TFFeature` 已加入默认过滤表。

### 其他实装验证项（非种子预测 / 直接读存档）

- **AE2 陨石（`appliedenergistics2:MeteoriteWorldGen`）**：
  - 传统 `rv3-beta-6`：通过 `AE2MeteoriteCompat` 直接读取 `AE2/spawndata/<dim>_*.dat`，实测定位 `[-160, ~, 64]`；
  - GTNH `rv3-beta-1104-GTNH`：连片 5,041 区块实测 `2/2` 真实陨石全部以 **0 格水平偏移**精准命中（`(-340, 66, -139)` 与 `(252, 47, 489)`），另 2 处预测点被 `MeteoritePlacer` 的地形/海洋检查否决（50% 命中率，定档为 **中**）。
- **Battle Towers（`battletowers:battle_tower`）**：实装 `BattleTowers-1.7.10.jar` 生成 37 座高塔并重启重载存档验证，`BattleTowersCompat` 正常读取并定位 `[0, ~, 160]`，且无 `BattleTowers:WorldGenHandler` 重复项。
- **Thaumcraft `4.2.3.5` / Witchery `0.24.1` / Natura `2.2.1a2`**：已完成 14 模组实装跑服验证（Thaumcraft 古冢/山顶石阵/邪教环与村庄组件、Witchery 6 类村庄组件与世界结构均正常捕获，并默认过滤 `WorldGenBigMagicTree`、Natura 云层/大树/巨蘑菇与 BOP 下界骨刺/熔岩湖等杂项）。

### 开发与复现

如需自行复现或补充更多 1.7.10 模组的实测数据，可在 `retro-locater/gradle.properties` 中将 `use_dev_test_mods = true`，然后启动 `:retro-locater:runServer` 并运行：

```text
/retrolocate structure gen 35 0
/retrolocate structure verify <结构ID> 600 0
/retrolocate structure spotcheck <结构ID> 15 0
/retrolocate structure predictions <结构ID> 5 0
```
