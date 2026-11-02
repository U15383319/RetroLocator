## Retro Biome Compass

Minecraft 1.12.2 的群系罗盘：选一种群系，指针就指向离你最近的那片，**包括其他模组添加的群系，未探索的区域也能找到**。设计参考了 [Nature's Compass](https://www.curseforge.com/minecraft/mc-mods/natures-compass)（自然罗盘）。

**前置**：[Retro Locater](../retro-locater)（查找由它的 `/locate biome` 完成）和 MixinBooter。罗盘是物品，服务端和客户端都要装这三个模组。

### 使用

1. 合成：指南针放中间，四角放树苗，上下左右放树叶（任意种类，按矿物词典）。
   ```
   苗 叶 苗
   叶 罗 叶
   苗 叶 苗
   ```
   和自然罗盘的摆法一样，只是把原木换成了树叶，两个模组一起装时配方不冲突。
2. 手持罗盘右键，打开群系列表（半透明，像打开背包时一样能看到周围；游戏不会暂停）：
   - 每行写着群系所属的模组和气候（寒冷 / 温和 / 炎热 / 海洋，降雨 / 降雪 / 无降水）；按 F3+H 打开高级提示后，还会显示群系的注册名；
   - 顶部搜索框按名字（中文名和英文原名都行）、注册名或模组名过滤；
   - “排序”按钮在“按名称”和“按模组”之间切换，选择会记住（客户端配置 `client.sortByMod`）；
   - 选中后点“寻找”（或双击、回车）。
3. 服务器按种子查找最近的这种群系，快捷栏上方提示“找到了平原，距离 N 格”，之后指针一直指向它。
4. 手持罗盘时左上角显示目标群系、坐标和当前距离（客户端配置 `client.showHud` 可关闭）。物品提示里也有目标和坐标。
5. 有 `/tp` 权限的玩家（管理员）在列表里会看到“传送”按钮：选中了一个群系时，先找它（罗盘也改为指向它）再传送过去；没选中时，传送到罗盘当前指向的地方。落点：有天空的维度落在地表（水面也算），下界这种有顶的维度落在顶层基岩下最高的空洞里。

### 查找

- 和 `/locate biome` 完全相同：按种子直接计算群系分布，不生成区块，未探索区域也能找到；模组群系、模组维度的群系都一样。
- 范围是 Retro Locater 的 `biomes.searchRadius`（默认 6400 格）。附近就有的群系几毫秒；很远或者整个范围内都没有时要 1 秒左右，期间服务器会卡这么久。
- 列表里有哪些群系：由 Retro Locater 判断，见它的[群系属于哪个维度](../retro-locater/docs/how-it-works.md#群系属于哪个维度)。下界、末地这种只有一种群系的维度只列这一种；原版和热门模组（暮色森林、BOP、Betweenlands、Atum、Aether、AbyssalCraft、BetterNether、BetterEnd Forge Backport、Thaumcraft、Traverse、NetherEx、The Erebus、Defiled Lands、Vampirism、The Midnight、Advent of Ascension、Tropicraft、Lands of Icaria、The Aurorian、Stygian End）的群系只出现在它们所属的维度，比如暮色森林里只列暮色森林的群系，没选 Biomes O' Plenty 世界类型时主世界不列 BOP 的群系。没登记过的模组群系在各个维度都会列出，第二行模组名后面标着黄色的“未确认维度”；选了不在这里的，会提示“6400 格内没有找到”。在没登记过的模组维度里，每个群系都标“未确认维度”。注册了但从不生成的群系（比如 Thaumcraft 的 eerie）照样列在所属维度，标红色的“不生成”；会生成但在地下、按种子找不到的（BetterEnd 的洞穴群系）标红色的“无法定位”。颜色和结构罗盘的可信度一样：黄色是可能找不到，红色是找不到。
- 配置 `biomeBlacklist`（服务端）：不列出、也不让找的群系，按注册名，比如 `minecraft:ocean`。

### 群系名称

1.12 的群系只有英文名，没有翻译。本模组的语言文件里放了原版群系（取自高版本的官方译名）和已兼容维度的热门模组群系（共 266 个）的中文名，键是 `biome.<注册名>`，比如 `biome.minecraft:plains=平原`、`biome.traverse:autumnal_woods=秋树林`。模组群系的译名优先用模组自己的：Biomes O' Plenty、暮色森林、BetterEnd、BetterNether、Traverse、Tropicraft、Vampirism 和 Advent of Ascension 用它们新版本的官方中文；AbyssalCraft、Atum、Betweenlands 用它们 1.12 版自己文本里的地名；其余按同样的风格翻译。资源包可以照样补充或改写。没有翻译的群系显示它自己的英文名，缺空格的会补上（`ForestHills` 显示成 `Forest Hills`）。

### 开发环境

`use_dev_test_mods = true`（默认）时，`runClient` / `runServer` 会额外加载 Biomes O' Plenty（大量模组群系可以试）和 JEI，都不会打进罗盘的 jar。
