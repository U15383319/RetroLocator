## Retro Loot Compass

Minecraft 1.12.2 的战利品罗盘：指针指向离你最近的、**你还没打开过**的战利品箱，兼容 [Lootr](https://modrinth.com/mod/lootr)。设计参考了 1.20.1 的 [Looter's Compass](https://www.curseforge.com/minecraft/mc-mods/looters-compass)。

**前置**：无（Lootr 可选）。罗盘是物品，服务端和客户端都要装。不想要它带来的便利，不装这个模组就行，和 Retro Locater、结构罗盘互不依赖。

### 使用

1. 合成（配置 `enableRecipe` 可以关掉，改用任务奖励等方式发放）：
   ```
   金 末影箱 金
   金  指南针 金
   金  钻石  金
   ```
   Looter's Compass 底下是回响碎片，1.12 没有，换成了钻石。
2. 放在背包里（任意格子或副手），指针就指向附近最近的未开过的战利品箱；附近没有时指针乱转。
3. 手持右键：目标会隔着墙用金色方框标出几秒，快捷栏上方提示“约 12 格远，下方 8 格”（在运输矿车里的会注明）。物品提示里也有这句。

### 什么算“没打开过”

- **原版规则**：战利品箱生成时只带着一张战利品表，第一次被打开（或被漏斗抽、被放进东西）时才按表生成物品。还带着表的就是没开过，对所有玩家都一样，被别人开了也就不算了。箱子、发射器、漏斗、废弃矿井的运输矿车，以及其他模组用同样机制的容器都算。
- **装了 Lootr**：Lootr 让每个玩家打开同一个箱子都各得一份，并记住谁打开过。这时按“你自己开过没有”判断：别人开过的箱子，对你仍然算没开过。Lootr 的箱子、陷阱箱、潜影盒、运输矿车都支持；Lootr 把生成时直接塞了物品、没用战利品表的箱子也转成了它的箱子，这些同样算。Lootr 的箱子会一直带着战利品表，所以不按原版规则判断。

### 范围和开销

- 查找在服务器上进行（1.12 的客户端不知道箱子里还有没有战利品表），每 `searchIntervalTicks`（默认 20 tick，1 秒）给背包里有罗盘的玩家找一次，结果变了才发给客户端。
- 范围和 Retro Locater 的 `/locate poi` 一样：水平距离 `searchRadius`（默认 256 格）以内，高度不限（`searchHeight` 默认 256；改小了就只找上下这么多格以内的）。只看已经加载的区域，不会生成或加载区块，所以实际上找到的是玩家周围已加载范围里的箱子。
- 每次只遍历范围内已加载区块的方块实体和实体，开销很小。

### 配置

`config/retrolootcompass.cfg`：

- `searchRadius`（默认 256）/ `searchHeight`（默认 256，即不限高度）/ `searchIntervalTicks`（默认 20）：查找范围和频率，以服务器的为准
- `highlightSeconds`（默认 5，0 关闭）：右键标出目标的时长，以客户端的为准
- `enableRecipe`（默认开，改动需重启）

### 已知情况

- 和 Lootr 一起装在服务器上时，如果 MixinBooter 的文件名排在 Lootr 后面（比如 `mixinbooter-11.18.jar` 在 `lootr-1.12.2-0.6.2.jar` 之后），服务器会启动失败（`NoClassDefFoundError: zone/rong/mixinbooter/IEarlyMixinLoader`）。这是 Lootr 和 MixinBooter 之间的加载顺序问题，和本模组无关；把 MixinBooter 改名成 `!mixinbooter-11.18.jar` 之类让它排在前面即可。

### 开发环境

`use_dev_test_mods = true`（默认）时，`runClient` / `runServer` 会额外加载 Lootr 0.6.2 和 Retro Locater（用 `/locate poi loot_chest` 找箱子来试罗盘），都不会打进罗盘的 jar。
