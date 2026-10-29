## Retro Structure Compass

Minecraft 1.12.2 的结构罗盘：选一种结构，指针就指向离你最近的那一个，**包括其他模组添加的结构**。

**前置**：[Retro Locater](../retro-locater)（结构的查找全部由它完成）和 MixinBooter。罗盘是物品，所以服务端和客户端都要安装这三个模组。

### 使用

1. 合成：指南针放中间，上下左右各一块苔石砖。
   ```
     苔
   苔 罗 苔
     苔
   ```
2. 手持罗盘右键，打开结构列表：
   - 顶部搜索框按名字、id 或模组名过滤；
   - “排序”按钮在“按名称”和“按模组”之间切换，选择会记住（存在客户端配置 `client.sortByMod` 里），下次打开、重启游戏后仍然按它排序；
   - 选中后点“寻找”（或双击、回车）。
3. 服务器查找最近的该结构，快捷栏上方提示“找到了……，距离 N 格”，之后指针一直指向它。
4. 手持罗盘时左上角显示目标结构、坐标和当前距离（配置 `client.showHud` 可关闭）。物品提示里也有目标和坐标。
5. **传送**（仅限有 `/tp` 权限的玩家，即 OP 等级 2）：界面底部多一个“传送”按钮，传送到罗盘**当前指向**的结构（所以要先寻找一次）。目标不在当前维度或没找到时按钮不可用。
   - 服务端会重新检查权限，并以该玩家的身份执行真正的 `/tp`，所以权限、提示信息、管理员日志都和手打指令一样。
   - 高度：有天空的维度落在地表（海上落在水面，不会沉到海底）；没有天空的维度（下界）落在顶层基岩下面最高的一处“两格空气、脚下是实心方块”的位置，不会卡在基岩顶上。

- **预测的目标**：有些结构的位置是按种子推算的（匠魂、冰与火、Quark、Mowzie's Mobs、Roguelike Dungeons 的结构，详见 Retro Locater 的说明），那里还没生成时，模组最后可能决定不生成。这时快捷栏提示、物品提示和左上角都会注明“预测位置，那里还没生成，可能不存在”。
  - 同时显示这种预测的**可信度**（高 / 中 / 低 / 未知，按颜色区分），列表里预测类结构的灰字行末尾也有。模组版本和实测版本不同时显示“可信度未知”并注明两个版本（列表里行短，只写“版本与实测不同”，两个版本在物品提示和左上角看）。档位的含义和依据见 Retro Locater 的说明。
  - Retro Locater 开启了“生成来确认”（`confirmMode`，默认关）时，预测会先在服务器上生成那片区域确认，罗盘这期间显示“正在确认预测位置……”、指针乱转，确认后直接指向真实的结构。确认了 `confirmMaxCandidates` 处（默认 8）都没有时，会指向下一个未确认的预测，并在提示、左上角和物品提示里注明“生成确认了 8 处预测位置都没有”。
  - 服务器设为 `PLAYER_CHOICE` 时，结构列表右上角多一个按钮，在“只预测 / 按服务器设置 / 全部确认”之间切换（鼠标悬停有说明），选择记在这个罗盘上。服务器只允许管理员选时，其他玩家看不到这个按钮。命中率太低的几种预测（Retro Locater 的 `confirmOnlyPredictions`）只在选“全部确认”时使用，列表里注明“选‘全部确认’时才找未探索区域”。
  - 罗盘每 2 秒检查一次：那片区域生成后，结构真的出现了就改为“已确认”，并改指它真正的位置（Roguelike 地牢的实际位置可能离预测点上百格）；没出现（或者模组的规则已经排除了它，比如附近另一个蚁巢先生成了）就**自动改指下一个**，并提示“没有在那里生成，已改为指向下一个”。
- 没有目标、目标在其他维度、或者没找到时，指针像在下界的普通指南针一样乱转。
- 列表里标着“仅限已探索区域”的结构是 Retro Locater 在生成时记录下来的，只能找到已经生成过的区块里的；没有这个标记的是按种子推算的，没去过的地方也能找到。
- 能精确找到的结构（原版结构、按生成过程重放的 MapGen 结构、Lycanites 地牢、村庄里的模组组件、CQR 地牢等）标着“精确位置，未探索区域也能找到”；按种子预测的标可信度；只在“全部确认”时预测的另有注明。
- **结构名**：列表、物品提示、左上角和快捷栏提示都显示可读的名称。列表里名称下面的灰字是模组名和说明（“仅限已探索区域”或可信度）；按 F3+H 打开高级提示框后，每一行再多一行显示完整的结构 id，和原版物品显示 id 的方式一样。
  - 名称来自语言文件里的 `structure.<结构 id>` 键，跟着游戏语言走。已经收录了原版、冰与火、Quark、Mowzie's Mobs、Roguelike Dungeons、匠魂、暮色森林、Ruins、Recurrent Complex、Lycanites Mobs、Electroblob's Wizardry、Battle Towers、Astral Sorcery、Waystones、AbyssalCraft、The Aether、Atum 2、YUNG's Better Mineshafts、The Betweenlands、Chocolate Quest Repoured 和 Doomlike Dungeons 自带结构的中英文名称，例如 `structure.iceandfire:WorldGenFireDragonCave=火龙洞穴`。
  - 没有收录的结构，名称从 id 推出来：去掉 `WorldGen`、`Generator` 这类词，再按大小写拆成单词，例如 `somemod:WorldGenRuinedTower` 显示为 “Ruined Tower”。
  - 搜索框同时匹配显示的名称、推出来的英文名称、模组名和 id，所以中文界面下输入英文也能搜到。
  - **自己起名或改名**：做一个资源包，在 `assets/retrostructurecompass/lang/zh_cn.lang`（或 `en_us.lang`）里写需要的 `structure.<id>=名称` 行即可，只写要改的那几行，游戏会和自带的合并，资源包里的优先。结构 id 可以按 F3+H 后在列表里看到，或用 `/retrolocate structure list` 查到。
  - 快捷栏提示是服务器发的：服务器自带的英文语言文件里有这个键时，发给客户端的是键，由每个玩家按自己的语言显示；没有时（比如只在客户端资源包里起的名字）发推出来的名称。

### 实现

- 结构列表和查找都在服务端，通过 `RetroLocaterAPI.listStructures` / `locateStructure` 调用 Retro Locater（和 `/locate structure` 完全相同的逻辑）。
- 网络：右键时服务端把当前维度的结构列表发给客户端并打开界面；客户端选好后把结构 id 发回服务端，服务端查找后把目标写进物品 NBT，随物品同步到客户端。传送按钮只发送“哪只手的罗盘”，坐标和权限都以服务端为准。
- 指针：和原版指南针相同的 `angle` 物品属性和摆动算法，只是把目标从出生点换成了结构坐标。模型的 32 帧直接引用原版指南针贴图，再叠一层本模组自己的贴图（顶部的绿宝石和底部的苔藓），不包含原版贴图文件。

### 构建

在仓库根目录：

```bash
./gradlew :retro-structure-compass:build
```

产物：`retro-structure-compass/build/libs/retrostructurecompass-<版本>.jar`。开发环境的 `runClient` / `runServer` 会自动带上 Retro Locater。

#### 开发环境里的测试模组

`gradle.properties` 里 `use_dev_test_mods = true`（默认）时，`runClient` / `runServer` 会额外加载一批带结构的热门模组，方便直接看罗盘在模组世界里的效果：暮色森林、冰与火（RLCraft 版 2.2.9）、Quark、Recurrent Complex、Roguelike Dungeons（Fnar 版 2.4.6）、Mowzie's Mobs、匠魂、Biomes O' Plenty、Lycanites Mobs、Electroblob's Wizardry、Battle Towers、Waystones、Astral Sorcery，维度类的 The Aether、Atum 2、The Betweenlands、AbyssalCraft 和 YUNG's Better Mineshafts，冒险包的 Chocolate Quest Repoured 和 Doomlike Dungeons，以及它们的前置（LLibrary、AutoRegLib、IvToolkit、Mantle、XaeroLib、Baubles、GeckoLib、ReachFix）、JEI 和 Xaero 的世界地图（方便对照结构在地图上的位置）。

- 只影响开发环境，**不会打进罗盘的 jar**。设为 `false` 回到干净的环境。
- 第一次运行要下载并反混淆约 470 MB 的模组，之后有缓存。
- LLibrary 和 The Betweenlands 把自己的核心模组嵌在 jar 里，开发环境不会自动解开，`unpackNestedDevMods` 任务负责把它们解出来放进运行时。
- 暮色森林和匠魂会在日志里报几个缺失的物品模型（`trans_door`、龙钢流体），是这些版本自身的问题，不影响使用。
- 换过测试模组后要新建世界：旧世界是用别的版本生成的，Forge 打开时会询问缺失的方块/物品。
- 试罗盘：新建一个开启作弊的创造世界，从 JEI 里拿“结构罗盘”，先探索一会儿再右键（记录类结构只有生成过才找得到）。

