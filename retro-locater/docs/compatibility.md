## Retro Locator Almanac 对各模组的兼容

[← 返回 README](../README.md) · 可信度和实测数据见 [reliability.md](reliability.md) · 通用方案见 [how-it-works.md](how-it-works.md) · 热门整合包里的版本见 [modpacks.md](modpacks.md)

### 通用方案下各模组能定位的结构

实测（Forge 14.23.5.2860 正式环境，固定种子，预生成约 2400 个主世界区块 + 235 个暮色森林区块）：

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
| Atum 2 2.0.20 | `atum:pyramid`、`tomb`、`ruin`、`lighthouse`、`girafi_tomb`（未探索区域也行）；`atum:fossils/*`、`WorldGenAtumDungeons` | MapGen（重放）+ 模板 + 生成步骤 |
| AbyssalCraft 1.11.3 | `AbyStronghold`、`Dreadlands_Mineshaft`、`Omothol`（未探索区域也行，起点就是中心的杰扎哈神殿）；Omothol 城的建筑、修格斯巢穴、暗域的神龛和遗迹 | MapGen（重放）+ 模板 + 生成步骤 |
| The Betweenlands 3.9.6 | `WorldGenSludgeWormDungeon`、`WorldGenUndergroundRuins`、`WorldGenTarPoolDungeon`、`WorldGenWightFortress`… | 生成步骤（结构和树、矿共用一串随机数，没法预测） |
| YUNG's Better Mineshafts 2.2.1 | `bettermineshafts:Mineshaft`（替换原版矿井，`/locate Mineshaft` 也能找到；未探索区域也行） | MapGen（重放） |
| Vampirism 1.6.2 | `WorldGenVampireDungeon`、`WorldGenHunterCamp`；村庄里的教堂、图腾、猎人训练师小屋（`Vampirism-MC/To/TR`，未探索区域也行） | 生成步骤 + 村庄组件 |
| The Erebus 1.0.32 | `WorldGenSpiderDungeons`、`WorldGenWaspDungeon`、`WorldGenAntlionDungeon`、`WorldGenLocustShrine`、`WorldGenDragonflyDungeon` | 生成步骤 |
| Thaumcraft 6.1.BETA26 | `WorldGenMound`（古冢） | 生成步骤 |
| Advent of Ascension 3.3.6 | 各维度的地牢、神殿、符文神龛、塔、乐透小屋…，如 `FleshTemple`、`DawnlightDungeon`、`WaterRuneShrine`；远古洞穴、不朽地牢按房间列出；分几块生成的只列第一块。除了远古洞穴和不朽地牢，未探索区域也行，见下文“按种子预测” | 生成步骤 |
| The Aurorian 1.2 | `RuinsWorldGenerator`、`GraveyardWorldGenerator`、`UmbraTowerWorldGenerator`；三个地牢（`MoonTempleWorldGenerator`、`RunestoneTowerWorldGenerator`、`DarkstoneDungeonWorldGenerator`）未探索区域也行，见下文“按种子预测” | 生成步骤 |
| NetherEx 2.2.5 | `ghast_queen_shrine`、`pigtificate_village/tiny_pigtificate_village`（都很少见，测试范围里没出现） | 模板 |
| Into The Maelstrom 0.4.4 | 蔚蓝维度的 `Azure_Mineshaft`、`Golden_Ruins`，枢纽维度的 `Maelstrom_Fortress`、`Maelstrom_Stronghold`，悬崖维度的 `Cliff_Hole_Temple`（都是未探索区域也行）；蔚蓝维度的房屋、石柱、漩涡坑（`azure/house_1`…），悬崖维度的栈道、神殿、雕像、女巫小屋（`cliff/swamp_temple`、`cliff/statue_of_nirvana`…） | MapGen（重放）+ 模板。矿脉、光秃的悬崖平台和猩红王国（整个维度由一块块地砖拼成）默认不记录，同一批结构按模板名记录，它们的生成器名也默认不记录 |
| TofuCraftReload 0.1.0.9 | 豆腐世界的 `TofuCastle`、`TofuMineshaft`、`TofuVillage`（未探索区域也行），以及豆腐村庄里的各栋房子；`WorldGenTofuBuilding` | MapGen（重放）+ 生成步骤 |

MapGen 结构的重放调用的是模组自己的 `canSpawnStructureAtCoords` 和 `getStructureStart`，所以装的是哪个版本就照哪个版本的规则算，不依赖版本。唯一的前提是生成器没有自己重写 `MapGenBase.generate`（重写了就不能重放，只能用模组自己的定位）。热门整合包里的旧版本都检查过，生成器和实测版本一样、全部可以重放：暮色森林 3.8.689、3.10.1013，AbyssalCraft 1.9.19.1、1.10.3、1.10.4，The Aether 1.5.4.0。The Betweenlands 没有 MapGen 结构，按记录查找，和版本无关。

测试中的误判 `quark:SpeleothemGenerator`（钟乳石）和 `iceandfire:WorldGenRoostBoulder`（龙巢旁的巨石）已默认加进 `disabledGenerators`。后来测的群系模组也一样：Erebus、Thaumcraft、Advent of Ascension、The Aurorian 的树、花、蘑菇、岩石、水晶、珊瑚，The Midnight 用模板放的蘑菇和树，BetterEnd 的地形装饰，都默认排除；NetherEx 的群系特性处理器整个排除，它的神龛和猪民村庄按各自的模板名记录。小结构（Vampirism 的猎人营地是一顶帐篷加篝火，Erebus 的蝗虫神龛只有几十个方块）登记为已知结构，不管大小都记录。The Midnight（只有熔岩陨坑这种地形）、Traverse、Stygian End、BetterNether 没有结构；Tropicraft 的火山和 Koa 村庄、Lands of Icaria 的村庄和遗迹、BetterEnd 的飞船残骸和永恒传送门在测试范围里没出现。`quark:UndergroundBiomes`（地下生物群系）保留，它也算一种有意义的地点。Ruins 用自己的结构格式，目前只能按模组笼统定位。

### Recurrent Complex

ReC 的结构全是两个地形事件处理器放的，通用捕获只能叫它们 `reccomplex:RCForgeEventHandler`。但 ReC 自己会在每个维度的存档里（`data/reccomplex-structuredata.dat`）记下每个生成过的结构的 id 和包围盒，本模组直接读取它：

- id 为 `reccomplex:<ReC 结构名>`，例如 `/locate ShrineSmallFire`、`/locate reccomplex:SmallAbandonedMine`。
- ReC 从安装起就在记录，所以**在装本模组之前生成的 ReC 结构也能找到**。
- ReC 把树、蘑菇也当成“结构”生成（`BirchTree1`、`GenericTree3`……，数量占绝大多数）。只通过“生物群系装饰”或“树苗”方式生成的结构默认隐藏，可用 `compat.recurrentComplexDecorations` 打开。
- 兼容生效时，旧的笼统 id `reccomplex:RC*EventHandler` 自动停用，已有的记录也会隐藏。
- `reccomplex:*` 往往会返回某个很常见的小结构（比如 ReC 自带的石堆 `StonePlantBoulder`），建议写具体结构名。
- 通过反射读取，不需要编译依赖；ReC 内部结构对不上时只会在日志里警告，然后退回通用捕获。

### 其他模组自己的记录和规划

下面这些模组自己会记下（或者提前规划好）结构的位置，本模组直接读取。同样通过反射，不需要编译依赖，内部结构对不上时只在日志里警告，然后退回通用记录。

| 模组 | id | 未探索区域 | 说明 |
| --- | --- | --- | --- |
| Lycanites Mobs 2.0.8 | `lycanitesmobs:<地牢>`，如 `lycanitesmobs:lushtomb` | ✅ 精确 | 某个区块生成时附近没有地牢，Lycanites 会**立刻**在东南西北 170 个区块（约 2700 格）外各规划一个，把种类和布局存进存档，之后随着那些区块生成一块块建出来。读这份规划就能知道还没建的地牢的确切位置和种类。规划时找不到合适地牢的方向（比如海上）不会有。实测：规划在 (-185, -2665) 的繁茂古墓、下界 (-2713, 7) 的异变站，生成那片区域后都确实在那里开建 |
| 村庄里的模组组件 | 组件的注册名，如 Waystones 的 `waystones:village_waystone` | ✅ 精确 | 村庄的整个布局，包括其他模组通过 `VillagerRegistry` 加进去的组件，都由种子和群系决定，地形只影响高度。没生成的村庄按原版生成时完全相同的方式算出布局，看里面有没有这个组件；已生成的直接读。实测（Waystones 4.1.0）：生成前算出 ±1250 格内 7 个村庄传送石，生成后 7 处传送石全部对上，没有多也没有少 |
| Electroblob's Wizardry 4.3 | `ebwizardry:WorldGenWizardTower` 等 | ✅ 预测，见下文 | 它把生成过的每个结构存在存档里，读出来后装本模组之前生成的也能找到。按模板分的 id（`ebwizardry:wizard_tower_0`……）隐藏，统一按种类 |
| Battle Towers | `battletowers:battle_tower` | ❌ | 哪个区块离已有的塔都超过 196 格（默认）就放一座，位置完全取决于探索顺序，没法预测。读它自己的塔列表（存档里的 `BattletowerPositionsFile.txt`），装本模组之前生成的也能找到 |
| Chocolate Quest Repoured 2.8.0B | `cqrepoured:<地牢>`，如 `cqrepoured:Castle`、`cqrepoured:Outpost` | ✅ 精确，有时为高（见右） | CQR 在区块填充之后才分批建造地牢，通用记录看不到。已生成的读它自己的地牢记录（装本模组之前生成的也有）；没生成的直接调用 CQR 自己的选址方法（`WorldDungeonGenerator#getDungeonAt`）逐个区块问，和它的 `/cqr_locate_dungeon` 一样：它按种子和区块坐标的随机数、网格、群系和配置决定，不看地形。只有“每个世界限几个”或“要等另一种地牢先生成”的地牢取决于生成顺序：CQR 在每个网格格子里从这个维度允许的地牢中按权重抽一种，这种地牢一旦变得可以生成（或者到了上限），还没生成的格子就可能抽到别的种类。所以只要一个维度里还有这样的地牢，这个维度的 CQR 地牢可信度都是“高”，否则是“精确”。例如默认配置的下界浮岛要等下界城市先生成：没有下界城市之前，下界一座浮岛也不会有，下界的三种地牢都标“高”；第一座下界城市生成后变回“精确”，原来某些格子预测的浮空下界城市会变成浮岛。CQR 新生成地牢后，本模组会重新问它还没生成的格子。实测：生成前算出 70 个区块内 18 个地牢，生成后范围内的 14 个全部在那里、种类也对；下界里 2 座城市的位置也都对，但其中 1 座的种类从“浮空下界城市”变成了“下界城市”（CQR 选种类时会避开附近的下界要塞，看的是当时已经生成了哪些要塞，取决于生成顺序） |
| Astral Sorcery 1.10 | `astralsorcery:ancient_shrine`、`desert_shrine`、`small_shrine`、`treasure_shrine`、`small_ruin` | ❌ | 每个区块的几率取决于离最近的同类有多远，附近一个都没有时第一个合格的区块必定生成，同样取决于探索顺序。读它自己的结构记录，能分出具体种类（通用记录只能看到笼统的 `AstralWorldGenerator`），装本模组之前生成的也能找到 |

- 能找未探索区域的，在 `/retrolocate structure list` 里也标 `predicted`，可信度为**精确**：`/locate` 不加“可能不存在”，选“只找已生成的”时只找已经生成的。
- 兼容生效时，对应的笼统 id（`lycanitesmobs:WorldGeneratorDungeon`、`battletowers:WorldGenHandler`、`astralsorcery:AstralWorldGenerator`，以及 Waystones 沙漠村庄单独的模板 `waystones:desert_village_waystone`）自动停用。
- 配置里每项都能单独关掉（见 README 的“配置”）。

### 按种子预测

下面这些结构原本只能找到已生成的，现在也能在**未探索区域**找到。做法是照着模组自己的代码，在不生成地形的情况下重放它的选址判断：

- Forge 在每个区块调用每个模组生成器之前，都用“世界种子 + 区块坐标”重置随机数，所以生成器在某个区块里掷出的随机数可以提前算出来；群系也能只靠种子算出来。只要模组“掷骰子 + 看群系”就能决定位置，就能预测。
- 有些模组掷完骰子还要看地形（脚下是不是实心、那里是不是洞穴、有没有岩浆），这一步没法提前算，所以这类预测**可能不存在**，命中率见 [reliability.md](reliability.md)。
- 支持的结构：

| 模组 | 结构（id） | 怎么推算 |
| --- | --- | --- |
| 匠魂 | 粘液岛 `tconstruct:SlimeIslandGenerator`、岩浆岛 `tconstruct:MagmaSlimeIslandGenerator` | 抽一个种子、掷一次概率，岛的水平位置完全由这个种子决定。岩浆岛还要求起点是岩浆 |
| 冰与火 | 火/冰龙穴、火/冰龙巢、蛇发女妖神殿、塞壬岛、独眼巨人洞、小精灵村、蚁巢、陵墓、九头蛇洞（`iceandfire:WorldGen…`、`iceandfire:MapGenPixieVillage`） | 这些都在同一个生成器里按顺序掷同一个随机数，按群系决定掷不掷。把整条链按原样重放一遍，一次得出这个区块所有结构 |
| Quark | 海盗船、考古学家小屋、下界化石、地下群系（9 种，`quark:UndergroundBiomeLush` 等，也可以用 `quark:UndergroundBiomes` 找任意一种） | 海盗船、小屋、化石：掷概率、随机选一列；地下群系：每种用自己的种子选出“源点”，源点的群系对就生成，直接调用 Quark 自己的方法 |
| Mowzie's Mobs | 铁魔像房间 `mowziesmobs:MowzieWorldGenerator`、巴拉科亚村 `mowziesmobs:ServerEventHandler` | 和原版村庄一样的网格：每格用种子选一个点，再掷概率、看群系。村庄用的是区块生成器的“填充”随机数，只支持原版主世界、超平坦和 BoP 的主世界。1.5.6（DDSS 用的版本）每种生物的配置是 `ConfigHandler` 上的静态字段，没有 `MOBS` 这一层；它的铁魔像房间读的是巴拉科亚的维度名单和霜之巨兽的生成几率（后来的版本修掉了），预测照原样重放 |
| Roguelike Dungeons | 地牢 `roguelike:DungeonGenerator` | 网格 + 概率选出区块，然后在离它 40~100 格的地方随机试 50 个点，第一个群系合适、300 格内没有要塞的点就是预测位置。地形不合格时它会换下一个点，所以实际地牢可能离预测点最多 200 格；生成后罗盘会改指真正的位置 |
| Doomlike Dungeons | 地牢 `dldungeonsjbg:GenerationHandler` | 按网格（格子大小由频率配置决定）每格用“种子 + 维度 + 格子”播种的随机数选一个中心区块，排除配置里的群系和出生点附近，再按中心的群系选主题，没有合适主题的不建。都不看地形，所以是精确的；地牢随着周围最多 6 个区块生成一块块建出来。1.13.2（DDSS 用的版本）选中心的方式完全一样，只是写在 `generate` 里；地牢在中心区块填充时一次建完，主题用这个区块的随机数从同样的列表里挑，有没有合适的主题只看群系 |
| The Aurorian | 月宫 `theaurorian:MoonTempleWorldGenerator`、符石地牢 `theaurorian:RunestoneTowerWorldGenerator`、暗石地牢 `theaurorian:DarkstoneDungeonWorldGenerator` | 三个地牢都在固定的区块网格上：区块坐标加上地牢密度配置算出的偏移，能被间距（默认符石地牢 32、暗石地牢 64、月宫 128 个区块）整除的区块就是中心，不看种子也不看地形，模组自己的地牢定位器也是这么找的。直接调用模组自己的判断方法，所以跟着它的配置走。地牢以中心区块为准，随周围的区块填充一块块建出来，暗石地牢的通道最远伸出 6 个区块。2021 年 5 月的版本（MC Eternal 用的）是同一套代码换了名字：包名 `com.elseytd.theaurorian`、生成器 `TAWorldGenerator_MoonTemple` 等，结构 id 也跟着生成器类名变成 `theaurorian:TAWorldGenerator_MoonTemple` 这样，罗盘里显示的名字相同 |
| Advent of Ascension | 20 个维度的结构（`aoa3:FleshTemple`、`aoa3:LunarAtom` 等，月之村庄的每栋房子各算一种），主世界的两栖洞穴、废弃传送门框、风之符文神龛，下界的 Nethengeic 坑、火之符文神龛；树、花、蘑菇等默认排除的装饰不预测 | 每个维度的区块生成器在填充区块时决定结构：像原版一样用种子和区块坐标给随机数播种，有的维度先挖几个湖、放浮岛或路灯（用掉的随机数和地形无关，照样重放），然后按固定顺序逐个按配置的概率掷。掷中的结构在区块里随机取一点，那里的地形合适（地表方块对、上方是空气等）才建，不管建没建，同一组后面的都不再掷；之后的组因为建造时也用这个随机数，标为“未知”。主世界和下界的结构来自它的 IWorldGenerator，在矿脉之后掷，矿脉用掉的随机数也重放。预测点是结构的中心（从它的建造代码里量出来的）。Haven 的守护塔检查地形时把 x 坐标当成了 z（模组自己的问题），几乎总是不通过，所以很少建成 |
| Deeper Depths 1.1.2a | 试炼密室 `deeperdepths:WorldGenTrialChambers` | 和原版海底神殿一样的网格：每 `spawnChances`（默认 150）个区块一格，用世界的随机数加上格子坐标和固定盐值选一个区块，那个区块在海洋群系就不建。只看种子和群系图，直接调用模组自己的 `canSpawnStructureAtPos`，所以跟着它的配置走。整座密室在那个区块填充时一次建完，最远伸出约 150 格。远古城市在这个版本注册了但从不生成；晶洞是地下装饰，默认不记录 |
| Raids Backport 1.1.5b | 掠夺者前哨站 `raids:WorldGenOutpost` | 每 `maxDistance`（默认 32）个区块一格，用种子选一个区块，再看周围群系在不在它的名单里（默认平原、沙地、荒地、雪地、山地，不要森林），以及离原版**还没生成的**最近村庄够不够远（默认 160 格）。直接调用模组自己的 `canSpawnStructureAtCoords`。没探索过的地方它的回答和生成时一样；附近的村庄生成之后就不再算数，原来因为离村庄太近而“不会有”的格子之后可能会有前哨站，所以只会漏报、不会多报，标“取决于探索方式”。它自己也记着建过的每个前哨站（`WorldDataOutposts`），读出来后装本模组之前生成的也能找到 |
| Oceanic Expanse 1.2.3 | 沉船 `oe:GeneratorShipwreck` | IWorldGenerator：看区块中心的群系（默认所有海洋），用 Forge 给这个区块的随机数每次尝试掷 1/`shipwreckChancePerChunk`（默认 300），掷中就以区块中心为中心放一艘。重放时跳过它的第一项检查：区块中心最上面的实心方块之上不能是空气或岩浆，读它会生成区块。开阔海面上这一格是水，所以照常掷；但冰山（它自己的冰冻海洋生成器放的）或海里的小岛上那一格是空气，这个区块就不掷了。默认不记录它的冰山、贝壳岩露头和沉船的各个模板（沉船已经按生成器整体记录） |
| Fish's Undead Rising 1.6.2 / 1.4.2 | 小墓地 `mod_lavacow:WorldGenCemeterySmall`、沙漠墓穴 `mod_lavacow:desert_tomb` | IWorldGenerator：看区块中心的群系，用 Forge 给这个区块的随机数，先在不是丘陵的群系掷一次墓地（1/(`SpawnRate_Cemetery`+1)），掷中而且中心那里地面实心就在中心附近建几座坟；再在又热又干的沙地群系掷一次沙漠墓穴，掷中而且地面是沙子就以区块中心为中心建一座。墓地掷中的区块，建墓地时用掉多少随机数取决于地形，同区块的沙漠墓穴标为“未知”。小墓地只在 1.3.2 到 1.4.2（RotN、MC Eternal、Dregora 用的版本）预测：较新的版本（至少 1.6.2）建之前检查的是地表空气层再往上一格是不是泥土、草或沙子，那里几乎总是空气，所以一座也建不出来（模组自己的问题），这时不预测小墓地。是哪一种，启动时看它建造方法的逻辑指纹 |
| Electroblob's Wizardry | 法师塔、方尖碑、神龛、图书馆遗迹、地下图书馆遗迹（`ebwizardry:WorldGenWizardTower`、`WorldGenObelisk`、`WorldGenShrine`、`WorldGenLibraryRuins`、`WorldGenUndergroundLibraryRuins`） | 每种用 Forge 的区块随机数加上自己的常数重新播种，掷一次稀有度（地上的图书馆还要森林、丛林或沼泽），选模板、旋转、镜像，然后在区块里试 10 个点。第一个点精确预测；地形（地面平不平、水多不多，地下图书馆要旁边正好有空洞）决定 10 个点里有没有合格的 |

- 预测以和记录相同的 id 注册，`/locate`、罗盘取预测和记录里最近的一个；已经生成并记录下来的，直接用记录的真实位置。
- **只在可能生成的维度出现**：每种预测都按模组自己的配置（开关、维度黑白名单）和群系判断这个维度能不能生成，不能的就不出现在 `/retrolocate structure list` 和罗盘列表里，`/locate` 也不去找。原版下界、末地只有一种群系，判断是准确的；其他维度（比如暮色森林）只要配置允许就会列出，因为不生成地形就没法知道那里有哪些群系。
- **标明是预测**：`/locate` 的结果如果只是这种预测、那里还没生成，提示后面会加一句灰字“（预测位置，那里还没生成，可能不存在；可信度：高）”，精确的（Aurorian、Doomlike 的地牢）只说“（那里还没生成）”。这句话由服务器按玩家客户端的语言选中文或英文，所以客户端不装本模组也能看懂；控制台是英文。原版结构、MapGen 结构、已记录的结构不加。
- **可信度**：每种预测都标了一个档位，见 [reliability.md](reliability.md)。
- **被观察过的区块**：本模组会记下自己在场时填充过的每个区块（每个区块 1 比特）。如果预测的位置落在这样的区块里却没有记录到结构，说明模组最终没有生成它，`/locate` 会跳过。匠魂的岛要等周围 8 个区块也生成完才算数（见 [reliability.md](reliability.md)）。未探索区域、装本模组之前生成的区块不受影响。
- **记录**：这些模组里“只放这一种结构”的生成器，放的每个方块都计入、不看大小和密度。否则小精灵村（分散的小房子）、九头蛇洞、蚁巢（大多是“泥土类”方块）会被当成装饰丢掉。只要装了对应模组就生效，和预测是否开启、这个版本能不能预测无关，所以关掉预测或者装了不支持的版本，生成过的这些结构照样找得到。
- **可信度极低的预测**：考古学家小屋、下界化石、铁魔像房间、岩浆岛、Wizardry 的地下图书馆遗迹（要求旁边正好有洞穴，实测 36 个预测只有 5 个建成），以及冰与火 RLCraft 版的独眼巨人洞和蛇发女妖神殿（要求中心和四个角下面都是实心方块，实测 26 个预测一个都没建成）。它们**算得准**（实测真实生成的全都预测到了），但地形会否决绝大多数预测，实测不到五分之一真的存在：小屋要求随机高度上正好是洞穴，化石要求下面是岩浆，铁魔像要求地下有洞穴墙壁，岩浆岛要求起点是开阔的岩浆。直接给出这些预测，玩家多半会扑空，所以默认的搜索只找已经生成的；玩家能选搜索方式时，选“只预测”照样给出预测位置，选“全部确认”会把候选位置真的生成出来，直到确认一处真的存在，或者到了 `confirmMaxSeconds`、`confirmMaxCandidates` 的上限放弃（实测考古学家小屋：从三个未探索的地点各搜一次，第 60 个、第 34 个候选确认，第三次试满 64 个放弃，各约 2～3 秒）。想让服务器默认就用它们，把 `searchByReliability.very_low` 改成 `PREDICT` 或 `CONFIRM`；想彻底不预测某一种，放进 `disabledPredictions`。
- 搜索：从玩家所在区块一圈圈往外问“这里会不会生成”，找到最近的就停。每个区块只查一列的群系（不触发生成），冰与火还会先用 1/4 分辨率的群系图整片粗筛，结构所需的群系附近根本没有的区块直接跳过。实测冷启动（缓存为空）时每种结构都在 0.7 秒内找到；4096 格内一个都没有的（这个种子的丛林地下群系），整片 26 万个区块搜完用了 0.26 秒。
- 已经生成过的预测点交给记录（用真实位置）去比，搜索遇到它就跳过：记录按每种结构、每 512×512 格分区索引，检查一个预测点只看它附近的几个分区，所以探索得再多也不会越搜越慢。实测把考古学家小屋的 3 万个预测点全部记成“已生成”（最坏情况：近处的预测全要跳过），一次搜索从 650～750 毫秒降到 60～70 毫秒，剩下的是一圈圈走到搜索半径的开销。

### RLCraft 用的版本

RLCraft 正式版（2.9.3）用的是旧版冰与火 1.7.1 和 Fnar 版 Roguelike Dungeons 2.4.4；它的衍生整合包（Dregora 等）用的是两个分支，生成逻辑都重写过。每种都有一套单独的预测，按加载的是哪个自动选择：

- **冰与火 1.7.1**：生成器是 `StructureGenerator`（1.9.1 换成了 `WorldGenEvents`，RLCraft 分支又在 1.7.1 的基础上重写），用有没有雷龙区分它和分支。和 1.9.1 一样所有结构、生物、矿石共用一个随机数、按群系依次掷骰，区别是顺序不同，没有九头蛇洞、陵墓和游荡独眼巨人，除了龙以外没有维度名单，龙的群系条件略有不同。蛇发女妖神殿特殊：它的骰子只在区块中心地表下面是完整方块时才掷，这在生成前不知道，按群系推断（海洋、河流是水，其他地方是实地）；掷中后只再掷旋转和镜像两次，所以它后面的结构仍然算得出来，但模板要求中心和四个角下面都是实心方块，沙滩上很少满足。结构 id 用生成器类名（龙巢是复数的 `WorldGenFireDragonRoosts`），蛇发女妖神殿只有模板名 `iceandfire:gorgon_temple`。

- **I&F: RLCraft Edition 2.2.9**：生成器换成了 `StructureGenerator`，顺序全变，大多数结构**先掷骰子再看群系**，新增雷龙巢、雷龙穴，龙的种类和龙巢、龙穴的几率可以按群系名配置（通过分支自己的公开方法读取）。结构 id 也有变化：龙巢是单数的 `iceandfire:WorldGenFireDragonRoost` 等，蛇发女妖神殿只有模板 `iceandfire:gorgon_temple`。同样假设“离上一个同类够远”，以及龙穴的位置看不到天空、游荡独眼巨人不站在水里。
  - **2.0.9**（RLCraft Dregora 用的版本）：还没有陵墓，生成链里少了陵墓那一掷；游荡独眼巨人的几率多加 1，而且先掷它的变种再掷羊。“离上一个同类够远”的检查只有独眼巨人有，其余结构都没有，所以我们“假设够远”的做法在 2.0.9 上反而是准确的。按有没有陵墓的生成器类自动区分。
- **Roguelike Dungeons – Fnar's Edition 2.4.6**（`roguelike:DungeonGenerator1_12`）：区块坐标都是 3×spawnFrequency（默认 30）的倍数的区块是候选，按区块坐标掷概率，然后在区块角落周围半个间距（默认 240 格）内试 spawnAttempts（默认 10）个点。这些点用的随机数只由世界种子决定，所以每个候选区块试的相对位置都一样。不重放离原版结构的距离检查（要跑原版的林地府邸搜索，太慢），海洋、河流里的点跳过（它的地面检查反正不会通过）。实际地牢可能离预测点最多约 480 格，确认后罗盘会改指真实位置。
  - **2.4.4 及更早**（RLCraft 2.9.3、RAD、MC Eternal 用的版本，生成器还是 `Dungeon.spawnInChunk`）：候选区块和掷概率一样，但试的点用的是 Forge 给这个区块的随机数，每个候选区块各不相同；它的水检查不起作用（`isMaterialAt` 永远返回否），海洋、河流里的点也会被选中。选中的点再按群系挑地牢种类，自带的种类只认沙地、森林、雪地、丛林、恶地、山地、平原、沼泽，挑不到（海洋、河流、沙滩上）就什么都不建，也不再试别的点。所以预测取第一个点，再用模组自己的地牢设置（包括整合包自定义的）问这个点能不能建；不能就不预测这个候选区块。按加载的版本有没有 `spawnInChunk` 自动选择。

两个分支的实测见 [reliability.md](reliability.md#rlcraft-分支)。

### 冰与火 RotN 版

**1.9.1-1.2.1**（Rebirth of the Night 3.3.4 用的版本）还是 1.9.1 的生成器，只把小精灵村的群系条件换成了配置里的群系名单（默认白名单：`minecraft:roofed_forest`、`biomesoplenty:ominous_woods`、`biomesoplenty:mystic_grove`）。这个条件在掷骰之前，会影响后面结构的随机数，所以 1.9.1 的预测检测到这份配置时就照它判断，其余不变，指纹也记成“读代码确认相同”（见 reliability.md）。

**Ice and Fire: RotN Edition 2.1.0**（Rebirth of the Night 那一支的冰与火，2.0.0 一直是 alpha）把生成器 `WorldGenEvents` 在 RLCraft 分支的基础上又改写了一遍：加了墓园、恐惧遗迹（恐惧之地维度）、龙巢的地形挑选、避开村庄等，生成方法约 2800 行字节码，还有“离上一个同类够远”这类取决于探索顺序的检查。它和任何一个已预测的版本都不同，所以**不预测**，用有没有 `StructureLocatorData` 这个类认出它，原版 1.9.1 的预测不会套用到它身上。

- 已生成的照常记录，id 和 1.9.1 相同（生成器类名：`iceandfire:WorldGenFireDragonCave`、`WorldGenFireDragonRoosts`、`MapGenPixieVillage`……），另有 `iceandfire:WorldGenLightningDragonRoosts`、墓园模板 `iceandfire:graveyard`、恐惧遗迹 `iceandfire:WorldGenDreadRuin`。
- 它的三种龙巢不走 `WorldGenerator.generate`，而是自己的重载 `generate(World, Random, BlockPos, Predicate, List)`，通用记录原本看不到；现在这三个类的这个重载也被包装，龙巢按自己的类名记录。实测（种子 `12345`，连片生成 4000 个区块）：它自己记下的 4 个火龙巢位置，本模组都记录到了。
- 它自己也会记下生成的每个结构（`iceandfire_structure_locations`），但只在它的配置 `Enable Structure Locator`（给创造模式的结构传送物品用，默认关闭）打开时才记。打开的话本模组会读出来，装本模组之前生成的也能找到，id 和上面一致（`compat.iceAndFireRotN`）。

### 没做的

冰与火雪村（它用一个**没有种子**的随机数决定生不生成，每次都不一样）；冰与火 RotN 版 2.1.0 的预测（生成器重写得很多，工作量和适配 RLCraft 版相当，目前没有整合包用它，等有整合包用时再做；已生成的照常能找到）；Quark 的变种地牢（替换原版地牢，原版地牢要在地下找空腔）；Ruins（按地表形状和附近已有遗迹选址）；Battle Towers、Astral Sorcery（选址取决于探索顺序，只读它们自己的记录，见上文）；Recurrent Complex（已经有它自己的生成记录，见上文）；暮色森林的结构走原版 MapGen 体系，本来就能预测。

群系模组里：Aurorian 的本影塔（用一个不随种子的随机数掷概率，还要求地面平坦）；Vampirism 的吸血鬼地牢（和原版地牢一样在地下找空腔）和猎人营地（要平地）；Erebus 的各种地牢（放在群系装饰的最后，前面池塘、湖泊、琥珀等用掉多少随机数取决于地形，轮到地牢时已经算不出来）。

没有候选位置的结构（选址取决于探索顺序或完全看地形的）也不做“生成区块去找”：那等于替玩家跑图，代价没有上限，还会永久改变存档。
