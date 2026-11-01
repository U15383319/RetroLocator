package com.cosmos.retrolocater.poi;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.loot.ILootContainer;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps {@link PoiIndex} up to date and answers /locate poi: nether portals, mob spawners, unopened loot containers and
 * Future MC's bee nests and beehives in chunks that have loaded since Retro Locater was installed.
 */
public final class PoiTracker {

    public static final String NETHER_PORTAL = "minecraft:nether_portal";
    public static final String SPAWNER = "minecraft:spawner";
    public static final String BEE_NEST = "futuremc:bee_nest";
    public static final String BEEHIVE = "futuremc:beehive";
    /**
     * Not a block: any container that hasn't been opened since it generated, so it still has its loot table
     */
    public static final String LOOT_CHEST = "loot_chest";
    /**
     * How the index stores unopened chest minecarts; /locate poi loot_chest finds them too
     */
    private static final String LOOT_MINECART = "loot_chest/minecart";

    /**
     * Blocks with a tile entity that are points of interest, and their type; filled once blocks are registered
     */
    @Nullable
    private static Map<Block, String> tileEntityTypes;

    private PoiTracker() {
    }

    private static Map<Block, String> tileEntityTypes() {
        if (tileEntityTypes == null) {
            Map<Block, String> types = new IdentityHashMap<>();
            types.put(Blocks.MOB_SPAWNER, SPAWNER);
            // Future MC's bee nests and beehives are both its BeeHiveBlock with a BeeHiveTile
            for (String id : new String[]{BEE_NEST, BEEHIVE}) {
                ResourceLocation name = new ResourceLocation(id);
                if (ForgeRegistries.BLOCKS.containsKey(name)) {
                    types.put(ForgeRegistries.BLOCKS.getValue(name), id);
                }
            }
            tileEntityTypes = types;
        }
        return tileEntityTypes;
    }

    /**
     * The types /locate poi can find with the mods that are installed
     */
    public static List<String> availableTypes() {
        List<String> types = new ArrayList<>();
        types.add(NETHER_PORTAL);
        for (String type : tileEntityTypes().values()) {
            if (!types.contains(type)) {
                types.add(type);
            }
        }
        types.add(LOOT_CHEST);
        return types;
    }

    /**
     * From Chunk#setBlockState, which tells what the block was
     *
     * @param previous null when nothing changed
     */
    public static void onBlockChanged(Chunk chunk, BlockPos pos, IBlockState state, @Nullable IBlockState previous) {
        if (previous == null || !RetroLocaterConfig.poi.enabled || chunk.getWorld().isRemote) {
            return;
        }
        Block before = previous.getBlock();
        Block after = state.getBlock();
        if (before == after) {
            return;
        }
        Map<Block, String> types = tileEntityTypes();
        String typeBefore = types.get(before);
        String typeAfter = types.get(after);
        // Could have been a loot chest; new ones are picked up when their chunk saves, loot tables are set after placing
        boolean otherTileEntityBefore = typeBefore == null && before.hasTileEntity(previous);
        if (before != Blocks.PORTAL && after != Blocks.PORTAL && typeBefore == null && typeAfter == null && !otherTileEntityBefore) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.getWorld());
        if (before == Blocks.PORTAL) {
            index.removePortal(pos);
        } else if (typeBefore != null || otherTileEntityBefore) {
            index.removeTileEntity(pos);
        }
        if (after == Blocks.PORTAL) {
            index.addPortal(pos);
        } else if (typeAfter != null) {
            // A spawner gets its mob from whoever placed it, right after; the chunk's next save picks it up
            index.putTileEntity(pos, new PoiIndex.Entry(typeAfter, null));
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        Chunk chunk = event.getChunk();
        if (!RetroLocaterConfig.poi.enabled || chunk.getWorld().isRemote) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.getWorld());
        if (!index.isScanned(chunk.x, chunk.z)) {
            // Portals are plain blocks, so a chunk is searched once; later changes come through onBlockChanged
            scanPortals(chunk, index);
            index.markScanned(chunk.x, chunk.z);
        }
        index.setTileEntities(chunk.x, chunk.z, entriesIn(chunk));
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save event) {
        Chunk chunk = event.getChunk();
        if (RetroLocaterConfig.poi.enabled && !chunk.getWorld().isRemote) {
            PoiIndex.get(chunk.getWorld()).setTileEntities(chunk.x, chunk.z, entriesIn(chunk));
        }
    }

    private static void scanPortals(Chunk chunk, PoiIndex index) {
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty()) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (section.get(x, y, z).getBlock() == Blocks.PORTAL) {
                            index.addPortal(new BlockPos((chunk.x << 4) + x, section.getYLocation() + y, (chunk.z << 4) + z));
                        }
                    }
                }
            }
        }
    }

    /**
     * The points of interest with a tile entity in a chunk, and its unopened loot containers (chests, chest minecarts
     * and modded ones: anything that still has a loot table, which it loses when first opened)
     */
    private static Map<Long, PoiIndex.Entry> entriesIn(Chunk chunk) {
        Map<Block, String> types = tileEntityTypes();
        Map<Long, PoiIndex.Entry> found = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, TileEntity> entry : chunk.getTileEntityMap().entrySet()) {
            TileEntity tileEntity = entry.getValue();
            if (tileEntity.isInvalid()) {
                continue;
            }
            String type = types.get(chunk.getBlockState(entry.getKey()).getBlock());
            String lootTable = lootTableOf(tileEntity);
            if (type != null) {
                String detail = tileEntity instanceof TileEntityMobSpawner ? mobOf((TileEntityMobSpawner) tileEntity) : null;
                found.put(entry.getKey().toLong(), new PoiIndex.Entry(type, detail));
            } else if (lootTable != null) {
                found.put(entry.getKey().toLong(), new PoiIndex.Entry(LOOT_CHEST, lootTable));
            }
        }
        for (ClassInheritanceMultiMap<Entity> entities : chunk.getEntityLists()) {
            for (Entity entity : entities) {
                String lootTable = entity.isDead ? null : lootTableOf(entity);
                if (lootTable != null) {
                    found.put(new BlockPos(entity).toLong(), new PoiIndex.Entry(LOOT_MINECART, lootTable));
                }
            }
        }
        return found;
    }

    @Nullable
    private static String lootTableOf(Object container) {
        ResourceLocation table = container instanceof ILootContainer ? ((ILootContainer) container).getLootTable() : null;
        return table == null ? null : table.toString();
    }

    private static String mobOf(TileEntityMobSpawner spawner) {
        // MobSpawnerBaseLogic#getEntityId is private; what it saves holds the same id
        String id = spawner.getSpawnerBaseLogic().writeToNBT(new NBTTagCompound()).getCompoundTag("SpawnData").getString("id");
        ResourceLocation mob = id.isEmpty() ? null : new ResourceLocation(id);
        return mob == null ? "" : mob.toString();
    }

    /**
     * The nearest one by horizontal distance within the radius, null if none
     *
     * @param filter for spawners a mob id or name ("blaze"), for loot chests a loot table ("desert_pyramid"); null for any
     */
    @Nullable
    public static Found findNearest(WorldServer world, String type, @Nullable String filter, BlockPos origin, int radius) {
        PoiIndex index = PoiIndex.get(world);
        StructureQuery filterQuery = filter == null ? null : StructureQuery.parse(filter);
        long radiusSq = (long) radius * radius;
        Found best = null;
        if (NETHER_PORTAL.equals(type)) {
            for (Set<Long> inChunk : index.portalsByChunk().values()) {
                for (long packed : inChunk) {
                    best = closer(best, BlockPos.fromLong(packed), null, false, origin, radiusSq);
                }
            }
        } else if (LOOT_CHEST.equals(type)) {
            // Loaded areas as they are now, so a chest opened since its chunk last saved doesn't count
            for (TileEntity tileEntity : new ArrayList<>(world.loadedTileEntityList)) {
                String table = tileEntity.isInvalid() ? null : lootTableOf(tileEntity);
                if (table != null && (filterQuery == null || filterQuery.matches(table))) {
                    best = closer(best, tileEntity.getPos(), table, false, origin, radiusSq);
                }
            }
            for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
                String table = entity.isDead ? null : lootTableOf(entity);
                if (table != null && (filterQuery == null || filterQuery.matches(table))) {
                    best = closer(best, new BlockPos(entity), table, true, origin, radiusSq);
                }
            }
            for (Map<Long, PoiIndex.Entry> inChunk : index.tileEntitiesByChunk().values()) {
                for (Map.Entry<Long, PoiIndex.Entry> entry : inChunk.entrySet()) {
                    PoiIndex.Entry loot = entry.getValue();
                    BlockPos pos = BlockPos.fromLong(entry.getKey());
                    boolean minecart = LOOT_MINECART.equals(loot.type);
                    if ((minecart || LOOT_CHEST.equals(loot.type)) && world.getChunkProvider().getLoadedChunk(pos.getX() >> 4, pos.getZ() >> 4) == null
                            && (filterQuery == null || filterQuery.matches(loot.detail))) {
                        best = closer(best, pos, loot.detail, minecart, origin, radiusSq);
                    }
                }
            }
        } else {
            for (Map<Long, PoiIndex.Entry> inChunk : index.tileEntitiesByChunk().values()) {
                for (Map.Entry<Long, PoiIndex.Entry> entry : inChunk.entrySet()) {
                    if (!entry.getValue().type.equals(type)) {
                        continue;
                    }
                    BlockPos pos = BlockPos.fromLong(entry.getKey());
                    if (!SPAWNER.equals(type)) {
                        best = closer(best, pos, null, false, origin, radiusSq);
                        continue;
                    }
                    String id = currentMob(world, pos, entry.getValue().detail);
                    if (filterQuery == null || !id.isEmpty() && filterQuery.matches(id)) {
                        best = closer(best, pos, id.isEmpty() ? null : id, false, origin, radiusSq);
                    }
                }
            }
        }
        return best;
    }

    /**
     * What a loaded spawner holds now, otherwise what it held when its chunk was last saved
     */
    private static String currentMob(World world, BlockPos pos, String known) {
        if (world.isBlockLoaded(pos)) {
            TileEntity tileEntity = world.getTileEntity(pos);
            if (tileEntity instanceof TileEntityMobSpawner) {
                return mobOf((TileEntityMobSpawner) tileEntity);
            }
        }
        return known;
    }

    private static Found closer(@Nullable Found best, BlockPos pos, @Nullable String detail, boolean minecart, BlockPos origin, long radiusSq) {
        long dx = pos.getX() - origin.getX();
        long dz = pos.getZ() - origin.getZ();
        long distanceSq = dx * dx + dz * dz;
        if (distanceSq > radiusSq || best != null && distanceSq >= best.distanceSq) {
            return best;
        }
        return new Found(pos, detail, minecart, distanceSq);
    }

    public static final class Found {

        public final BlockPos pos;
        /**
         * A spawner's mob (null while unknown) or a loot chest's loot table, null for the others
         */
        @Nullable
        public final String detail;
        /**
         * The loot is in a chest minecart (abandoned mineshafts), not a block
         */
        public final boolean minecart;
        final long distanceSq;

        Found(BlockPos pos, @Nullable String detail, boolean minecart, long distanceSq) {
            this.pos = pos;
            this.detail = detail;
            this.minecart = minecart;
            this.distanceSq = distanceSq;
        }

        public int distance() {
            return (int) Math.round(Math.sqrt(distanceSq));
        }

    }

}
