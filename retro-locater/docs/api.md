## Retro Locater API

[← 返回 README](../README.md)

其他模组通过 `RetroLocaterAPI` 注册自己的结构，或者查询本模组能找到的结构。

```java
// 能按种子预测位置的结构
RetroLocaterAPI.registerLocator("mymod:castle", (world, origin, findUnexplored) -> findCastle(world, origin));

// 只在某些维度生成的，覆盖 canGenerateIn，其他维度的列表和 /locate 就不会出现它
RetroLocaterAPI.registerLocator("mymod:nether_keep", new IStructureLocator() {
    public BlockPos locate(WorldServer world, BlockPos origin, boolean findUnexplored) { return findKeep(world, origin); }
    public boolean canGenerateIn(WorldServer world) { return world.provider.isNether(); }
});

// 生成时主动登记
RetroLocaterAPI.recordStructure(world, "mymod:castle", boundingBox);

// 运行时才知道有哪些 id 的结构来源（Recurrent Complex、Lycanites 等兼容就是这样实现的）；
// 能知道还没生成的结构时（比如模组提前规划好的），让 findsUnexplored() 返回 true
RetroLocaterAPI.registerSource(new IStructureSource() { ... });

// 群系：这个维度可能有的群系（只有一种群系的维度只返回它），以及和 /locate biome 相同的查找
List<Biome> biomes = RetroLocaterAPI.listBiomes(worldServer);
// 每个群系的状态：CONFIRMED 确定在这个维度、UNCONFIRMED 不知道属于哪个维度（表里没有的模组维度里全是）、
// NEVER_GENERATES 属于这里但从不生成、UNLOCATABLE 会生成但按种子找不到
BiomeStatus status = RetroLocaterAPI.biomeStatus(worldServer, biome);
BlockPos plains = RetroLocaterAPI.locateBiome(worldServer, Biomes.PLAINS, player.getPosition());

// 查询：当前维度能定位的所有结构（id、来源、能否找到未探索区域），以及和 /locate structure 相同的查找
List<StructureEntry> structures = RetroLocaterAPI.listStructures(worldServer);
BlockPos nearest = RetroLocaterAPI.locateStructure(worldServer, "iceandfire:WorldGenFireDragonCave", player.getPosition());

// 和 /locate 一样查找，按服务器的 confirmMode（以及玩家能选时玩家选的 SearchMode）先生成区块确认预测；
// 回调在服务器线程上，可能立刻、也可能几个 tick 后
RetroLocaterAPI.locateStructureConfirmed(worldServer, "iceandfire:WorldGenHydraCave", player.getPosition(), owner, player, SearchMode.CONFIRM,
        (pos, status, ruledOut) -> { /* pos 为 null 表示没找到；ruledOut：途中生成确认后排除了几个预测 */ });
boolean canChoose = RetroLocaterAPI.canChooseSearchMode(player);

// 查到的位置有多确定：NOT_PREDICTED（记录或可靠来源）、UNCONFIRMED（预测，还没生成）、CONFIRMED（预测并已生成）、CONTRADICTED（预测但没生成）
PredictionStatus status = RetroLocaterAPI.predictionStatus(worldServer, "iceandfire:WorldGenFireDragonCave", nearest);

// 预测的可信度（见 reliability.md）
PredictionReliability reliability = RetroLocaterAPI.predictionReliability(worldServer, "iceandfire:WorldGenFireDragonCave", nearest);
```

- `StructureEntry` 还提供 `canFindUnexplored()`、`canFindUnexploredWhenConfirmingAll()`（只在“全部确认”时预测的结构）和 `getReliability()`。

[Retro Structure Compass](../../retro-structure-compass) 就是只通过这些查询方法使用本模组的。
