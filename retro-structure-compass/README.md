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
   - “排序”按钮在“按名称”和“按模组”之间切换；
   - 选中后点“寻找”（或双击、回车）。
3. 服务器查找最近的该结构，快捷栏上方提示“找到了……，距离 N 格”，之后指针一直指向它。
4. 手持罗盘时左上角显示目标结构和当前距离（配置 `client.showHud` 可关闭）。物品提示里也有目标和坐标。

- 没有目标、目标在其他维度、或者没找到时，指针像在下界的普通指南针一样乱转。
- 列表里标着“仅限已探索区域”的结构是 Retro Locater 在生成时记录下来的，只能找到已经生成过的区块里的；没有这个标记的是按种子推算的，没去过的地方也能找到。
- 结构名是从 id 推出来的可读名称，例如 `iceandfire:WorldGenFireDragonCave` 显示为 “Fire Dragon Cave”，下面一行灰字是模组名和完整 id。

### 实现

- 结构列表和查找都在服务端，通过 `RetroLocaterAPI.listStructures` / `locateStructure` 调用 Retro Locater（和 `/locate structure` 完全相同的逻辑）。
- 网络：右键时服务端把当前维度的结构列表发给客户端并打开界面；客户端选好后把结构 id 发回服务端，服务端查找后把目标写进物品 NBT，随物品同步到客户端。
- 指针：和原版指南针相同的 `angle` 物品属性和摆动算法，只是把目标从出生点换成了结构坐标。模型的 32 帧直接引用原版指南针贴图，再叠一层本模组自己的贴图（顶部的绿宝石和底部的苔藓），不包含原版贴图文件。

### 构建

在仓库根目录：

```bash
./gradlew :retro-structure-compass:build
```

产物：`retro-structure-compass/build/libs/retrostructurecompass-<版本>.jar`。开发环境的 `runClient` / `runServer` 会自动带上 Retro Locater。
