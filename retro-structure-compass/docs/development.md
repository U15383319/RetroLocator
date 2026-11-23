## 开发环境里的测试模组

[← 返回 README](../README.md)

`gradle.properties` 里 `use_dev_test_mods = true`（默认）时，`runClient` / `runServer` 会额外加载一批带结构的热门模组，方便直接看罗盘在模组世界里的效果：暮色森林、冰与火（RLCraft 版 2.2.9）、Quark、Recurrent Complex、Roguelike Dungeons（Fnar 版 2.4.6）、Mowzie's Mobs、匠魂、Biomes O' Plenty、Lycanites Mobs、Electroblob's Wizardry、Battle Towers、Waystones、Astral Sorcery，维度类的 The Aether、Atum 2、The Betweenlands、AbyssalCraft 和 YUNG's Better Mineshafts，冒险包的 Chocolate Quest Repoured 和 Doomlike Dungeons，带蜂巢的 Future MC，以及它们的前置（LLibrary、AutoRegLib、IvToolkit、Mantle、XaeroLib、Baubles、GeckoLib、ReachFix、Forgelin-Continuous）、JEI、Xaero 的世界地图（方便对照结构在地图上的位置）、JourneyMap 5.7.1 和 Xaero 小地图 26.6.0（罗盘目标显示成路径点），Deeper Depths、Raids Backport、Oceanic Expanse 和它们的前置 Atlas Lib，以及 Into The Maelstrom、TofuCraftReload、Fish's Undead Rising 和前置 Mysterious Mountain Lib。

- 只影响开发环境，**不会打进罗盘的 jar**。设为 `false` 回到干净的环境。
- 第一次运行要下载并反混淆约 500 MB 的模组，之后有缓存。
- LLibrary 和 The Betweenlands 把自己的核心模组嵌在 jar 里，开发环境不会自动解开，`unpackNestedDevMods` 任务负责把它们解出来放进运行时。
- 暮色森林和匠魂会在日志里报几个缺失的物品模型（`trans_door`、龙钢流体），是这些版本自身的问题，不影响使用。
- 换过测试模组后最好新建世界：旧世界是用别的版本生成的，客户端打开时会弹窗询问缺失的方块/物品。`runServer` 会自动确认（`-Dfml.queryResult=confirm`，删掉缺失模组的方块和物品后继续启动），不会卡在等控制台输入上。
- 试罗盘：新建一个开启作弊的创造世界，从 JEI 里拿“结构罗盘”，先探索一会儿再右键（记录类结构只有生成过才找得到）。
