package com.cosmos.retrolocater.poi;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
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
 * Keeps {@link PoiIndex} up to date and answers /locate poi: nether portals, mob spawners and Future MC's bee nests
 * and beehives in chunks that have loaded since Retro Locater was installed.
 */
public final class PoiTracker {

    public static final String NETHER_PORTAL = "minecraft:nether_portal";
    public static final String SPAWNER = "minecraft:spawner";
    public static final String BEE_NEST = "futuremc:bee_nest";
    public static final String BEEHIVE = "futuremc:beehive";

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
        if (before != Blocks.PORTAL && after != Blocks.PORTAL && typeBefore == null && typeAfter == null) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.getWorld());
        if (before == Blocks.PORTAL) {
            index.removePortal(pos);
        } else if (typeBefore != null) {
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
        index.setTileEntities(chunk.x, chunk.z, tileEntitiesIn(chunk));
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save event) {
        Chunk chunk = event.getChunk();
        if (RetroLocaterConfig.poi.enabled && !chunk.getWorld().isRemote) {
            PoiIndex.get(chunk.getWorld()).setTileEntities(chunk.x, chunk.z, tileEntitiesIn(chunk));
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

    private static Map<Long, PoiIndex.Entry> tileEntitiesIn(Chunk chunk) {
        Map<Block, String> types = tileEntityTypes();
        Map<Long, PoiIndex.Entry> found = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, TileEntity> entry : chunk.getTileEntityMap().entrySet()) {
            TileEntity tileEntity = entry.getValue();
            String type = tileEntity.isInvalid() ? null : types.get(chunk.getBlockState(entry.getKey()).getBlock());
            if (type != null) {
                String detail = tileEntity instanceof TileEntityMobSpawner ? mobOf((TileEntityMobSpawner) tileEntity) : null;
                found.put(entry.getKey().toLong(), new PoiIndex.Entry(type, detail));
            }
        }
        return found;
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
     * @param mob for spawners, a mob id or name ("blaze"); null for any
     */
    @Nullable
    public static Found findNearest(WorldServer world, String type, @Nullable String mob, BlockPos origin, int radius) {
        PoiIndex index = PoiIndex.get(world);
        StructureQuery mobQuery = mob == null ? null : StructureQuery.parse(mob);
        long radiusSq = (long) radius * radius;
        Found best = null;
        if (NETHER_PORTAL.equals(type)) {
            for (Set<Long> inChunk : index.portalsByChunk().values()) {
                for (long packed : inChunk) {
                    best = closer(best, BlockPos.fromLong(packed), null, origin, radiusSq);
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
                        best = closer(best, pos, null, origin, radiusSq);
                        continue;
                    }
                    String id = currentMob(world, pos, entry.getValue().detail);
                    if (mobQuery == null || !id.isEmpty() && mobQuery.matches(id)) {
                        best = closer(best, pos, id.isEmpty() ? null : id, origin, radiusSq);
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

    private static Found closer(@Nullable Found best, BlockPos pos, @Nullable String mob, BlockPos origin, long radiusSq) {
        long dx = pos.getX() - origin.getX();
        long dz = pos.getZ() - origin.getZ();
        long distanceSq = dx * dx + dz * dz;
        if (distanceSq > radiusSq || best != null && distanceSq >= best.distanceSq) {
            return best;
        }
        return new Found(pos, mob, distanceSq);
    }

    public static final class Found {

        public final BlockPos pos;
        /**
         * The spawner's mob, null for portals or while unknown
         */
        @Nullable
        public final String mob;
        final long distanceSq;

        Found(BlockPos pos, @Nullable String mob, long distanceSq) {
            this.pos = pos;
            this.mob = mob;
            this.distanceSq = distanceSq;
        }

        public int distance() {
            return (int) Math.round(Math.sqrt(distanceSq));
        }

    }

}
