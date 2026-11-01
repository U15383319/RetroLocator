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

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Keeps {@link PoiIndex} up to date and answers /locate poi: nether portals and mob spawners in chunks that
 * have loaded since Retro Locater was installed.
 */
public final class PoiTracker {

    public static final String NETHER_PORTAL = "minecraft:nether_portal";
    public static final String SPAWNER = "minecraft:spawner";

    private PoiTracker() {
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
        if (before == after || !isTracked(before) && !isTracked(after)) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.getWorld());
        if (before == Blocks.PORTAL) {
            index.removePortal(pos);
        } else if (before == Blocks.MOB_SPAWNER) {
            index.removeSpawner(pos);
        }
        if (after == Blocks.PORTAL) {
            index.addPortal(pos);
        } else if (after == Blocks.MOB_SPAWNER) {
            // Whoever placed it sets the mob next; the chunk's next save picks it up
            index.putSpawner(pos, null);
        }
    }

    private static boolean isTracked(Block block) {
        return block == Blocks.PORTAL || block == Blocks.MOB_SPAWNER;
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
        index.setSpawners(chunk.x, chunk.z, spawnersIn(chunk));
    }

    @SubscribeEvent
    public static void onChunkSave(ChunkDataEvent.Save event) {
        Chunk chunk = event.getChunk();
        if (RetroLocaterConfig.poi.enabled && !chunk.getWorld().isRemote) {
            PoiIndex.get(chunk.getWorld()).setSpawners(chunk.x, chunk.z, spawnersIn(chunk));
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

    private static Map<Long, String> spawnersIn(Chunk chunk) {
        Map<Long, String> found = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, TileEntity> entry : chunk.getTileEntityMap().entrySet()) {
            if (entry.getValue() instanceof TileEntityMobSpawner && !entry.getValue().isInvalid()) {
                found.put(entry.getKey().toLong(), mobOf((TileEntityMobSpawner) entry.getValue()));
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
        } else if (SPAWNER.equals(type)) {
            for (Map.Entry<Long, Map<Long, String>> chunk : index.spawnersByChunk().entrySet()) {
                for (Map.Entry<Long, String> spawner : chunk.getValue().entrySet()) {
                    BlockPos pos = BlockPos.fromLong(spawner.getKey());
                    String id = currentMob(world, pos, spawner.getValue());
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
