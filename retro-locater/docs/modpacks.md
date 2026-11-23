## 热门整合包里的模组版本

[← 返回 README](../README.md) · 各模组怎么定位见 [compatibility.md](compatibility.md) · 实测数据见 [reliability.md](reliability.md)

整合包用的往往不是模组的最新版。按种子预测和读取模组自己数据的兼容都和模组的代码有关，所以分析过热门 1.12.2 整合包实际用的版本，逐个确认在这些版本上是否还对。这里记下分析了哪些包、每个包里我们支持的模组是什么版本、结论是什么，以后有包更新或想加新的包时，照着“怎么复查”重做即可。

分析日期：2026 年 11 月 15～17 日。

### 分析了哪些整合包

每个包取的是当时 CurseForge 上最新的 1.12.2 正式版（下载量也是当时的）。

| 整合包 | 分析的文件 | CurseForge 项目 / 文件 id | 下载量 |
| --- | --- | --- | --- |
| RLCraft | RLCraft 1.12.2 - Release v2.9.3.zip | 285109 / 4612979 | 3060 万 |
| Roguelike Adventures and Dungeons（RAD） | RAD 1.56.zip | 289267 / 8091170 | 765 万 |
| SevTech: Ages | SevTech_Ages_3.2.3.zip | 268208 / 3569915 | 721 万 |
| MC Eternal | MC_Eternal-1.6.2.3.zip | 349129 / 5555417 | 486 万 |
| Project Ozone 3（PO3） | PO3-3.4.11F.zip | 256289 / 4345063 | 320 万 |
| All the Mods 3（ATM3） | All+the+Mods+3+-+ATM3-v6.1.1.zip | 269708 / 3615258 | 315 万 |
| Dungeons, Dragons and Space Shuttles（DDSS） | DDSS-8.0_R1.zip | 301717 / 3074829 | 304 万 |
| RLCraft Dregora | RLCraft Dregora v1.1.2b.zip | 1003933 / 7285701 | 210 万 |
| Enigmatica 2: Expert（E2E） | Enigmatica2Expert-1.93a.zip | 282744 / 9088147 | 174 万 |
| Rebirth of the Night（RotN） | Rebirth of the Night (RotN) 3.3.4.zip | 338901 / 7564531 | 129 万 |
| Enigmatica 2（E2） | Enigmatica2-1.79.zip | 269353 / 3375332 | 107 万 |
| Divine Journey 2（DJ2） | Divine_Journey_2.23.4.zip | 370666 / 8203808 | 97 万 |

### 结论标记

- **实测版本**：就是我们实测时用的那个版本。
- **逻辑相同**：版本不同，但被重放的方法逻辑指纹和实测版本相同，自动沿用实测的档位（见 [reliability.md](reliability.md) 的“可信度档位”）。
- **读代码确认相同**：指纹不同，但逐行比对过、决定方式没变，指纹登记成“相同”（`sameLogicAs`），沿用档位。
- **单独适配**：决定方式确实不同，写了对应这个版本的预测并单独实测、定档。
- **不受版本影响**：用的是模组自己的方法或数据，装哪个版本就照哪个版本算；或者只按生成时的记录查找。

### 按种子预测的模组

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| 冰与火 | 1.9.1 → RAD、DDSS、MC Eternal、E2E | 实测版本 |
| | 1.7.1 → RLCraft | 单独适配（`IceAndFireLegacyPrediction`） |
| 冰与火 RotN 版 | 1.9.1-1.2.1 → RotN | 读代码确认：除小精灵村的群系改成配置名单外和 1.9.1 相同，预测照它的名单判断，沿用 1.9.1 的档位（之前整理时漏了这一项：它在 CurseForge 上是另一个项目） |
| | 2.1.0 → 这些包都没用 | 生成器重写，不预测，只找已生成的（见 compatibility.md） |
| 冰与火 RLCraft 版 | 2.2.9 → 这些包都没用 | 实测版本 |
| | 2.0.9 → Dregora | 单独适配（没有陵墓，游荡独眼巨人的掷骰不同），各结构单独定档 |
| Quark | r1.6-179 → RLCraft、Dregora、RAD、DDSS、MC Eternal、PO3、ATM3、E2、E2E | 实测版本 |
| | r1.5-158 → SevTech | 海盗船、下界化石、地下群系逻辑相同；考古学家小屋逻辑不同，显示为未知（它本来就是极低档，默认只找已生成的） |
| Quark: RotN Edition | r1.6-190 → RotN；r1.6-191 → DJ2 | 海盗船、考古学家小屋、下界化石逻辑相同；地下群系读代码确认相同（只删了一个没用的变量） |
| Mowzie's Mobs | 1.5.8 → RAD、RotN、MC Eternal | 实测版本 |
| | 1.5.6 → DDSS | 单独适配（配置结构不同，锻铁巨人房间读别的生物的配置） |
| Roguelike Dungeons | 1.8.0 → RotN、DDSS | 实测版本 |
| Roguelike Dungeons Fnar 版 | 2.4.6 → Dregora | 实测版本 |
| | 2.4.4 → RLCraft、RAD、MC Eternal | 单独适配（Forge 的区块随机数，水面不排除，按地牢种类判断） |
| 匠魂 | 2.13.0.183 → DDSS、MC Eternal、PO3、ATM3、E2、E2E、DJ2 | 实测版本 |
| | 2.12.0.135 → SevTech | 逻辑相同 |
| Electroblob's Wizardry | 4.3.19 → 这些包都没用 | 实测版本 |
| | 4.3.15 → RAD；4.3.11 → MC Eternal | 逻辑相同 |
| Doomlike Dungeons | 1.14.17 → 这些包都没用 | 实测版本 |
| | 1.14.16 → RAD；1.14.12 → RLCraft、Dregora；1.14.10 → ATM3 | 逻辑相同 |
| | 1.13.2 → DDSS | 单独适配（选中心的方式相同，没有 `SpatialHash`） |
| The Aurorian | 1.2（报 `1.12.2-Release`）→ 这些包都没用 | 实测版本 |
| | 2021 年 5 月版（也报 `1.12.2-Release`）→ MC Eternal | 单独适配（同一套代码换了包名和类名，结构 id 跟着变） |
| Advent of Ascension | 3.3.6 → 这些包都没用 | 实测版本 |
| Fish's Undead Rising | 1.6.2 → 这些包都没用 | 沙漠墓穴的实测版本；小墓地在这个版本建不出来（模组自己的问题），不预测 |
| | 1.4.2 → Dregora | 小墓地的实测版本；沙漠墓穴读代码确认相同（只多了水生怪的一种皮肤，不掷随机数） |
| | 1.4.0 → MC Eternal；1.3.2 → RotN | 小墓地逻辑相同；沙漠墓穴读代码确认相同 |

### 精确定位和读取模组自己数据的模组（MapGen 重放、模组自己的记录和规划）

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| 暮色森林 | 3.11.1021 → RAD、MC Eternal、PO3、ATM3、E2、E2E | 实测版本 |
| | 3.10.1013 → DDSS；3.8.689 → SevTech | 不受版本影响：MapGen 重放调用模组自己的方法，这两个版本的生成器都检查过可以重放 |
| AbyssalCraft | 1.11.3 → 这些包都没用 | 实测版本 |
| | 1.10.4 → PO3、DJ2；1.10.3 → ATM3；1.9.19.1 → SevTech | 不受版本影响（同上，包括 Dreadlands 矿井和 Omothol） |
| The Aether | 1.5.4.1 → RAD、DJ2 | 实测版本 |
| | 1.5.4.0 → RotN | 不受版本影响（同上） |
| Atum 2 | 2.0.20 → RAD、MC Eternal、DJ2 | 实测版本 |
| Chocolate Quest Repoured | 2.8.0B → 这些包都没用 | 实测版本 |
| | 2.6.15B → MC Eternal | 我们读的类和成员都还在，读的是它自己的规划数据；没在游戏里实测 |
| Lycanites Mobs | 2.0.8.10 → Dregora | 实测版本 |
| | 2.0.8.9 → RLCraft | 我们读的类和成员都还在；没在游戏里实测 |
| Waystones | 4.1.0 → RLCraft、Dregora、RAD、MC Eternal、PO3、ATM3 | 实测版本 |
| Recurrent Complex | 1.4.8.7 → E2E | 实测版本 |
| | 1.4.8.6 → Dregora、RAD、RotN、DJ2；1.4.8.4 → RLCraft；1.4.8.2 → MC Eternal、SevTech、E2 | 读它自己的生成记录：用到的类、字段类型、方法签名和 1.4.8.7 完全相同 |
| Astral Sorcery | 1.10.27 → MC Eternal、PO3、ATM3、E2、E2E、DJ2 | 实测版本 |
| | 1.10.25 → DDSS；1.10.21 → SevTech | 读它自己的神龛记录：用到的方法、字段类型和五种结构类型名都和 1.10.27 相同 |

### 按记录查找的模组

只记下生成时真的放了的结构，和版本无关（只要生成器的类名不变；Aurorian 换了类名，已经补上）：

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| The Betweenlands | 3.9.6 → RAD、MC Eternal；3.8.1 → ATM3；3.5.10 → SevTech | 不受版本影响（没有 MapGen 结构） |
| Battle Towers | 1.12.2 → RLCraft、Dregora、MC Eternal | 实测版本 |
| Defiled Lands | 1.4.3 → RLCraft、Dregora、RotN | 实测版本 |
| YUNG's Better Mineshafts | 2.2.1 → RLCraft、Dregora、RotN | 实测版本 |
| The Erebus 1.0.32、Vampirism 1.6.2、Ruins | 都是各自的最新版 | 实测版本 |

### 群系

| 模组 | 版本 → 用它的整合包 | 结论 |
| --- | --- | --- |
| Biomes O' Plenty | 7.0.1.2445 → Dregora、RAD、RotN、ATM3、E2E | 实测版本 |
| | 7.0.1.2444 → E2 | 世界生成的类和 2445 逐字节相同，群系注册名、世界类型名 `BIOMESOP` 也相同 |
| | 7.0.1.2441 → MC Eternal | 群系注册名、世界类型名、我们用到的类名都相同；世界生成的类只有 `BOPWorldSettings` 不同（保存设置时转小写改用了英文区域，和群系生成无关） |

### 加载 Mixin 的方式

本模组依赖 MixinBooter。这些包里各自用的 Mixin 加载模组（也从 `manifest.json` 读出）：

| 整合包 | MixinBooter | FermiumBooter | MixinBootstrap | 其他 |
| --- | --- | --- | --- | --- |
| RLCraft | | | ✓ | Phosphor |
| RLCraft Dregora | | ✓ | | Phosphor、Phosphor Crash Fix |
| RAD | ✓ | | ✓ | Phosphor |
| RotN | ✓ | ✓ | ✓ | |
| MC Eternal | ✓ | | | Phosphor |
| E2E | ✓ | | ✓ | |
| DJ2 | ✓ | ✓ | | |
| DDSS、E2、PO3 | | | | Phosphor |
| ATM3、SevTech | | | | |

- 已经有 MixinBooter 的包直接能用；什么都没有的包加上 MixinBooter 即可。
- 只有 FermiumBooter 的（Dregora）：保留 FermiumBooter，用 [MixinBooter2FermiumBooter](https://www.curseforge.com/minecraft/mc-mods/mixinbooter2fermiumbooter) 代替 MixinBooter。看过它的源码：它实现了 MixinBooter 的 `IEarlyMixinLoader`（把早期 mixin 配置交给 FermiumBooter 加载），并内置 MixinExtras 0.5.0，本模组用到的正是这两样；还没在游戏里实测。
- 只有 MixinBootstrap 的（RLCraft，通常还配 MixinCompat）：把它们换成 MixinBooter。代价是为旧版 Mixin 写的模组可能出问题，目前明确的是 Phosphor（光照）；有专门修它在新版 Mixin 下崩溃的 [Phosphor Crash Fix](https://www.curseforge.com/minecraft/mc-mods/phosphorcrashfix)，没和本模组一起测过。

### 怎么复查

1. **拿到整合包的模组清单**：CurseForge 整合包压缩包里的 `manifest.json` 按项目 id 和文件 id 列出了每个模组的确切版本。不用下载整个包：用 HTTP 范围请求只读压缩包末尾的目录，再读其中的 `manifest.json`，一个包几十 KB 到几 MB。整合包和模组的文件列表（文件 id、文件名、大小）可以从 `https://api.cfwidget.com/<项目 id>` 查到，下载地址是 `https://mediafilez.forgecdn.net/files/<文件 id 除以 1000 的商>/<余数>/<文件名>`（余数不补零，文件名要做 URL 编码）。
2. **比对版本**：拿清单里的项目 id 和文件 id，对照上面的表；新出现的版本才需要检查。
3. **检查逻辑**：
   - 预测：同样用范围请求只读被重放的那几个类，按 `LogicFingerprint` 的算法算出逻辑指纹（离线算要读 jar 里原样的字节码，和正式安装时一样），和代码里记的实测指纹比；也可以在装了这个版本的正式环境里用 `/retrolocate structure predictions` 直接看当前指纹。指纹不同时，反编译出来逐行比对，再决定是“读代码确认相同”还是“单独适配”。
   - 反射读取的类名、成员名：检查代码里用到的名字在新版本里还在不在。
   - MapGen 重放：检查模组的每个 `MapGenStructure` 子类有没有自己重写 `MapGenBase.generate`。
4. **实测**：单独适配的版本，在开发服务器上换成那个版本，用固定种子连片生成一片区域后 `/retrolocate structure verify`，再对最近的若干个预测定点生成后 `/retrolocate structure predictions`，按命中比例定档（做法见 [reliability.md](reliability.md) 的“测试方法”）。
