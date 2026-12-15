## Retro Biome Compass: Verdant (1.7.10)

A biome compass for **Minecraft 1.7.10**: pick any vanilla or modded biome and the needle points to the nearest patch, including unexplored chunks.

**Requires** [Retro Locator Almanac](../retro-locater) and UniMixins. Install on both client and server.

### Usage

1. Craft with a compass surrounded by any ore-dictionary saplings (`treeSapling`) in the corners and leaves (`treeLeaves`) on the sides:
   ```
   S L S
   L C L
   S L S
   ```
2. Right-click to open the translucent biome picker showing each biome's mod, dimension status, climate (temperature + precipitation), and visited count.
3. **Next biome & visited history**: entering the target biome within `history.visitRadius` (64 blocks by default) or teleporting records it per player and dimension. **Shift-right-click** (or press **Next**) flood-fills and skips the connected biome region (up to `history.maxRegionRadius`, 2048 blocks, plus `history.minSpacing`, 256 blocks) to find the next distinct patch.
4. **HUD & Operator Teleport**: displays target coordinates and distance while held; operators with `/tp` permission get a Teleport button.
5. Configure `biomeBlacklist`, `history.*`, and `client.*` in `config/retrobiomecompass.cfg`.
