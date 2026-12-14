package com.cosmos.retrolocater.poi;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.mixin.InventoryLargeChestAccessor;
import com.cosmos.retrolocater.util.ChunkStatus;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityMinecartContainer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryLargeChest;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBrewingStand;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.tileentity.TileEntityHopper;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.ChestGenHooks;
import net.minecraftforge.event.entity.player.EntityInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ChunkDataEvent;
import net.minecraftforge.event.world.ChunkEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tracks 1.7.10 POIs: nether portals, mob spawners, and unopened loot containers (Option A).
 *
 * Option A loot tracking:
 * - Hooks ChestGenHooks#getItems to remember the active loot category on the thread.
 * - Hooks WeightedRandomChestContent#generateChestContents / generateDispenserContents to record generated loot chests & minecarts.
 * - Fallback scan after ChunkProviderServer#populate records non-empty chests placed by mods that bypass ChestGenHooks.
 * - Removes containers as soon as a player opens them (EntityPlayerMP#displayGUIChest, dispenser open, right-click events) or breaks them.
 */
public final class PoiTracker {

    public static final PoiTracker INSTANCE = new PoiTracker();

    public static final String NETHER_PORTAL = "minecraft:nether_portal";
    public static final String SPAWNER = "minecraft:spawner";
    public static final String LOOT_CHEST = "loot_chest";

    private static final String MINECART_LOOT_TAG = "retrolocater_unopened_loot";
    private static final String MINECART_CATEGORY_TAG = "retrolocater_loot_category";
    private static final String FALLBACK_CATEGORY = "worldgen";

    private static final ThreadLocal<String> ACTIVE_LOOT_CATEGORY = new ThreadLocal<>();
    private static final Set<String> SEEN_CATEGORIES = Collections.synchronizedSet(new TreeSet<>(Arrays.asList(
            ChestGenHooks.MINESHAFT_CORRIDOR,
            ChestGenHooks.PYRAMID_DESERT_CHEST,
            ChestGenHooks.PYRAMID_JUNGLE_CHEST,
            ChestGenHooks.PYRAMID_JUNGLE_DISPENSER,
            ChestGenHooks.STRONGHOLD_CORRIDOR,
            ChestGenHooks.STRONGHOLD_LIBRARY,
            ChestGenHooks.STRONGHOLD_CROSSING,
            ChestGenHooks.VILLAGE_BLACKSMITH,
            ChestGenHooks.BONUS_CHEST,
            ChestGenHooks.DUNGEON_CHEST,
            FALLBACK_CATEGORY
    )));

    private PoiTracker() {
    }

    public static List<String> availableTypes() {
        return Arrays.asList(NETHER_PORTAL, SPAWNER, LOOT_CHEST);
    }

    public static List<String> knownLootCategories() {
        synchronized (SEEN_CATEGORIES) {
            return new ArrayList<>(SEEN_CATEGORIES);
        }
    }

    public static void noteActiveLootCategory(@Nullable String category) {
        if (category != null && !category.isEmpty()) {
            ACTIVE_LOOT_CATEGORY.set(category);
            SEEN_CATEGORIES.add(category);
        }
    }

    /**
     * Called from MixinWeightedRandomChestContent when vanilla or a mod populates a loot chest / dispenser / chest minecart.
     */
    public static void onLootGenerated(@Nullable IInventory inventory) {
        if (!RetroLocaterConfig.poi.enabled || inventory == null) {
            ACTIVE_LOOT_CATEGORY.remove();
            return;
        }
        String category = ACTIVE_LOOT_CATEGORY.get();
        ACTIVE_LOOT_CATEGORY.remove();
        if (category == null || category.isEmpty()) {
            category = "chest";
        }
        SEEN_CATEGORIES.add(category);
        if (inventory instanceof TileEntity) {
            TileEntity te = (TileEntity) inventory;
            World world = te.getWorldObj();
            if (world != null && !world.isRemote) {
                PoiIndex.get(world).putLoot(new BlockPos(te.xCoord, te.yCoord, te.zCoord), new PoiIndex.LootEntry(category, false));
            }
        } else if (inventory instanceof Entity) {
            Entity entity = (Entity) inventory;
            World world = entity.worldObj;
            if (world != null && !world.isRemote) {
                NBTTagCompound data = entity.getEntityData();
                data.setBoolean(MINECART_LOOT_TAG, true);
                data.setString(MINECART_CATEGORY_TAG, category);
                BlockPos pos = new BlockPos(entity.posX, entity.posY, entity.posZ);
                PoiIndex.get(world).putLoot(pos, new PoiIndex.LootEntry(category, true));
            }
        }
    }

    /**
     * Fallback called right after ChunkProviderServer#populate finishes for a newly populated chunk:
     * catches mods that place and fill chests directly without using WeightedRandomChestContent.
     */
    public static void onChunkPopulated(World world, int chunkX, int chunkZ) {
        if (!RetroLocaterConfig.poi.enabled || !RetroLocaterConfig.poi.trackWorldGenChests || world == null || world.isRemote) {
            return;
        }
        Chunk chunk = ChunkStatus.getLoadedChunk(world, chunkX, chunkZ);
        if (chunk == null) {
            return;
        }
        PoiIndex index = PoiIndex.get(world);
        for (Object value : chunk.chunkTileEntityMap.values()) {
            if (!(value instanceof TileEntity)) {
                continue;
            }
            TileEntity te = (TileEntity) value;
            if (te.isInvalid() || !isFallbackLootChest(te)) {
                continue;
            }
            BlockPos pos = new BlockPos(te.xCoord, te.yCoord, te.zCoord);
            if (!index.hasLoot(pos) && hasAnyItem((IInventory) te)) {
                index.putLoot(pos, new PoiIndex.LootEntry(FALLBACK_CATEGORY, false));
            }
        }
    }

    private static boolean isFallbackLootChest(TileEntity te) {
        if (!(te instanceof IInventory)) {
            return false;
        }
        if (te instanceof TileEntityChest) {
            return true;
        }
        if (te instanceof TileEntityFurnace || te instanceof TileEntityHopper || te instanceof TileEntityBrewingStand || te instanceof TileEntityDispenser) {
            return false;
        }
        String name = te.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        return name.contains("chest") || name.contains("crate") || name.contains("loot");
    }

    private static boolean hasAnyItem(IInventory inventory) {
        int size = inventory.getSizeInventory();
        for (int i = 0; i < size; i++) {
            if (inventory.getStackInSlot(i) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Called from MixinEntityPlayerMP when a player opens a chest, double chest, chest minecart, or dispenser.
     */
    public static void onInventoryOpened(World world, @Nullable IInventory inventory) {
        if (!RetroLocaterConfig.poi.enabled || world == null || world.isRemote || inventory == null) {
            return;
        }
        if (inventory instanceof InventoryLargeChest) {
            InventoryLargeChestAccessor large = (InventoryLargeChestAccessor) inventory;
            onInventoryOpened(world, large.retrolocater$getUpperChest());
            onInventoryOpened(world, large.retrolocater$getLowerChest());
            return;
        }
        if (inventory instanceof TileEntity) {
            TileEntity te = (TileEntity) inventory;
            markBlockLootOpened(world, new BlockPos(te.xCoord, te.yCoord, te.zCoord));
        } else if (inventory instanceof Entity) {
            markEntityLootOpened(world, (Entity) inventory);
        }
    }

    private static void markBlockLootOpened(World world, BlockPos pos) {
        PoiIndex index = PoiIndex.get(world);
        index.removeLoot(pos);
        // If this is half of a vanilla double chest, also clear any adjacent chest half
        Block block = world.getBlock(pos.getX(), pos.getY(), pos.getZ());
        if (block == Blocks.chest || block == Blocks.trapped_chest) {
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                int nx = pos.getX() + d[0];
                int nz = pos.getZ() + d[1];
                if (world.getBlock(nx, pos.getY(), nz) == block) {
                    index.removeLoot(new BlockPos(nx, pos.getY(), nz));
                }
            }
        }
    }

    private static void markEntityLootOpened(World world, Entity entity) {
        NBTTagCompound data = entity.getEntityData();
        if (data.getBoolean(MINECART_LOOT_TAG)) {
            data.removeTag(MINECART_LOOT_TAG);
            data.removeTag(MINECART_CATEGORY_TAG);
        }
        BlockPos pos = new BlockPos(entity.posX, entity.posY, entity.posZ);
        PoiIndex.get(world).removeLoot(pos);
    }

    public static void onBlockChanged(Chunk chunk, int localX, int y, int localZ, @Nullable Block before, @Nullable Block after) {
        if (!RetroLocaterConfig.poi.enabled || chunk.worldObj == null || chunk.worldObj.isRemote || before == after) {
            return;
        }
        BlockPos pos = new BlockPos((chunk.xPosition << 4) + localX, y, (chunk.zPosition << 4) + localZ);
        PoiIndex index = PoiIndex.get(chunk.worldObj);
        if (before == Blocks.portal) {
            index.removePortal(pos);
        } else if (before == Blocks.mob_spawner) {
            index.removeSpawner(pos);
        } else if (before != null && before != Blocks.air) {
            index.removeLoot(pos);
        }
        if (after == Blocks.portal) {
            index.addPortal(pos);
        } else if (after == Blocks.mob_spawner) {
            index.putSpawner(pos, new PoiIndex.Entry(SPAWNER, null));
        }
    }

    @SubscribeEvent
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (!RetroLocaterConfig.poi.enabled || event.world == null || event.world.isRemote
                || event.action != PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        BlockPos pos = new BlockPos(event.x, event.y, event.z);
        if (PoiIndex.get(event.world).hasLoot(pos)) {
            markBlockLootOpened(event.world, pos);
        }
    }

    @SubscribeEvent
    public void onEntityInteract(EntityInteractEvent event) {
        if (!RetroLocaterConfig.poi.enabled || event.entityPlayer == null || event.entityPlayer.worldObj.isRemote || event.target == null) {
            return;
        }
        if (event.target instanceof EntityMinecartContainer || event.target.getEntityData().getBoolean(MINECART_LOOT_TAG)) {
            markEntityLootOpened(event.entityPlayer.worldObj, event.target);
        }
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!RetroLocaterConfig.poi.enabled || event.world == null || event.world.isRemote) {
            return;
        }
        BlockPos pos = new BlockPos(event.x, event.y, event.z);
        PoiIndex.get(event.world).removeLoot(pos);
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        Chunk chunk = event.getChunk();
        if (!RetroLocaterConfig.poi.enabled || chunk.worldObj == null || chunk.worldObj.isRemote) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.worldObj);
        if (!index.isScanned(chunk.xPosition, chunk.zPosition)) {
            scanPortals(chunk, index);
            index.markScanned(chunk.xPosition, chunk.zPosition);
        }
        index.setSpawners(chunk.xPosition, chunk.zPosition, spawnersIn(chunk));
        syncMinecartLoot(chunk, index);
    }

    @SubscribeEvent
    public void onChunkSave(ChunkDataEvent.Save event) {
        Chunk chunk = event.getChunk();
        if (!RetroLocaterConfig.poi.enabled || chunk.worldObj == null || chunk.worldObj.isRemote) {
            return;
        }
        PoiIndex index = PoiIndex.get(chunk.worldObj);
        index.setSpawners(chunk.xPosition, chunk.zPosition, spawnersIn(chunk));
        syncMinecartLoot(chunk, index);
    }

    private static void scanPortals(Chunk chunk, PoiIndex index) {
        for (ExtendedBlockStorage section : chunk.getBlockStorageArray()) {
            if (section == null || section.isEmpty()) {
                continue;
            }
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        if (section.getBlockByExtId(x, y, z) == Blocks.portal) {
                            index.addPortal(new BlockPos((chunk.xPosition << 4) + x, section.getYLocation() + y, (chunk.zPosition << 4) + z));
                        }
                    }
                }
            }
        }
    }

    private static Map<Long, PoiIndex.Entry> spawnersIn(Chunk chunk) {
        Map<Long, PoiIndex.Entry> found = new LinkedHashMap<>();
        for (Object value : chunk.chunkTileEntityMap.values()) {
            if (value instanceof TileEntityMobSpawner) {
                TileEntityMobSpawner spawner = (TileEntityMobSpawner) value;
                if (!spawner.isInvalid()) {
                    BlockPos pos = new BlockPos(spawner.xCoord, spawner.yCoord, spawner.zCoord);
                    found.put(pos.toLong(), new PoiIndex.Entry(SPAWNER, mobOf(spawner)));
                }
            }
        }
        return found;
    }

    private static void syncMinecartLoot(Chunk chunk, PoiIndex index) {
        Map<Long, PoiIndex.LootEntry> minecarts = new LinkedHashMap<>();
        for (List list : chunk.entityLists) {
            for (Object obj : list) {
                if (obj instanceof Entity) {
                    Entity entity = (Entity) obj;
                    if (!entity.isDead && entity.getEntityData().getBoolean(MINECART_LOOT_TAG)) {
                        String cat = entity.getEntityData().getString(MINECART_CATEGORY_TAG);
                        BlockPos pos = new BlockPos(entity.posX, entity.posY, entity.posZ);
                        minecarts.put(pos.toLong(), new PoiIndex.LootEntry(cat, true));
                    }
                }
            }
        }
        index.replaceMinecartLootInChunk(chunk.xPosition, chunk.zPosition, minecarts);
    }

    private static String mobOf(TileEntityMobSpawner spawner) {
        String name = spawner.func_145881_a().getEntityNameToSpawn();
        return name == null ? "" : name;
    }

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
            // Check loaded minecarts live so moving carts are always accurate
            for (Object obj : new ArrayList<>(world.loadedEntityList)) {
                if (obj instanceof Entity) {
                    Entity entity = (Entity) obj;
                    if (!entity.isDead && entity.getEntityData().getBoolean(MINECART_LOOT_TAG)) {
                        String category = entity.getEntityData().getString(MINECART_CATEGORY_TAG);
                        if (matches(filterQuery, category)) {
                            best = closer(best, new BlockPos(entity.posX, entity.posY, entity.posZ), detailOf(category), true, origin, radiusSq);
                        }
                    }
                }
            }
            for (Map<Long, PoiIndex.LootEntry> inChunk : index.lootByChunk().values()) {
                for (Map.Entry<Long, PoiIndex.LootEntry> entry : inChunk.entrySet()) {
                    PoiIndex.LootEntry loot = entry.getValue();
                    BlockPos pos = BlockPos.fromLong(entry.getKey());
                    boolean loaded = ChunkStatus.isChunkLoaded(world, pos.getX() >> 4, pos.getZ() >> 4);
                    if (loot.minecart) {
                        if (!loaded && matches(filterQuery, loot.category)) {
                            best = closer(best, pos, detailOf(loot.category), true, origin, radiusSq);
                        }
                        continue;
                    }
                    if (loaded) {
                        TileEntity te = world.getTileEntity(pos.getX(), pos.getY(), pos.getZ());
                        if (te == null || te.isInvalid() || !(te instanceof IInventory)) {
                            index.removeLoot(pos);
                            continue;
                        }
                    }
                    if (matches(filterQuery, loot.category)) {
                        best = closer(best, pos, detailOf(loot.category), false, origin, radiusSq);
                    }
                }
            }
        } else if (SPAWNER.equals(type)) {
            for (Map<Long, PoiIndex.Entry> inChunk : index.spawnersByChunk().values()) {
                for (Map.Entry<Long, PoiIndex.Entry> entry : inChunk.entrySet()) {
                    BlockPos pos = BlockPos.fromLong(entry.getKey());
                    String mob = currentMob(world, pos, entry.getValue().detail);
                    if (filterQuery == null || !mob.isEmpty() && filterQuery.matches(mob)) {
                        best = closer(best, pos, mob.isEmpty() ? null : mob, false, origin, radiusSq);
                    }
                }
            }
        }
        return best;
    }

    private static String currentMob(World world, BlockPos pos, String known) {
        if (ChunkStatus.isChunkLoaded(world, pos.getX() >> 4, pos.getZ() >> 4)) {
            TileEntity te = world.getTileEntity(pos.getX(), pos.getY(), pos.getZ());
            if (te instanceof TileEntityMobSpawner) {
                return mobOf((TileEntityMobSpawner) te);
            }
        }
        return known;
    }

    private static boolean matches(@Nullable StructureQuery filter, @Nullable String value) {
        return filter == null || value != null && !value.isEmpty() && filter.matches(value);
    }

    @Nullable
    private static String detailOf(@Nullable String value) {
        return value == null || value.isEmpty() ? null : value;
    }

    @Nullable
    public static Found findNearestLoot(WorldServer world, @Nullable String filter, BlockPos origin, int radius, int maxVerticalDistance) {
        PoiIndex index = PoiIndex.get(world);
        StructureQuery filterQuery = filter == null ? null : StructureQuery.parse(filter);
        long radiusSq = (long) radius * radius;
        Found best = null;
        for (Object obj : new ArrayList<>(world.loadedEntityList)) {
            if (obj instanceof Entity) {
                Entity entity = (Entity) obj;
                if (!entity.isDead && entity.getEntityData().getBoolean(MINECART_LOOT_TAG)) {
                    String category = entity.getEntityData().getString(MINECART_CATEGORY_TAG);
                    if (matches(filterQuery, category)) {
                        best = closer3D(best, new BlockPos(entity.posX, entity.posY, entity.posZ), detailOf(category), true, origin, radiusSq, maxVerticalDistance);
                    }
                }
            }
        }
        for (Map<Long, PoiIndex.LootEntry> inChunk : index.lootByChunk().values()) {
            for (Map.Entry<Long, PoiIndex.LootEntry> entry : inChunk.entrySet()) {
                PoiIndex.LootEntry loot = entry.getValue();
                BlockPos pos = BlockPos.fromLong(entry.getKey());
                boolean loaded = ChunkStatus.isChunkLoaded(world, pos.getX() >> 4, pos.getZ() >> 4);
                if (loot.minecart) {
                    if (!loaded && matches(filterQuery, loot.category)) {
                        best = closer3D(best, pos, detailOf(loot.category), true, origin, radiusSq, maxVerticalDistance);
                    }
                    continue;
                }
                if (loaded) {
                    TileEntity te = world.getTileEntity(pos.getX(), pos.getY(), pos.getZ());
                    if (te == null || te.isInvalid() || !(te instanceof IInventory)) {
                        index.removeLoot(pos);
                        continue;
                    }
                }
                if (matches(filterQuery, loot.category)) {
                    best = closer3D(best, pos, detailOf(loot.category), false, origin, radiusSq, maxVerticalDistance);
                }
            }
        }
        return best;
    }

    private static Found closer3D(@Nullable Found best, BlockPos pos, @Nullable String detail, boolean minecart, BlockPos origin, long radiusSq, int maxVerticalDistance) {
        long dx = (long) pos.getX() - origin.getX();
        long dy = (long) pos.getY() - origin.getY();
        long dz = (long) pos.getZ() - origin.getZ();
        if (dx * dx + dz * dz > radiusSq || Math.abs(dy) > maxVerticalDistance) {
            return best;
        }
        long distanceSq = dx * dx + dy * dy + dz * dz;
        if (best != null && distanceSq >= best.distanceSq) {
            return best;
        }
        return new Found(pos, detail, minecart, distanceSq);
    }

    private static Found closer(@Nullable Found best, BlockPos pos, @Nullable String detail, boolean minecart, BlockPos origin, long radiusSq) {
        long dx = (long) pos.getX() - origin.getX();
        long dz = (long) pos.getZ() - origin.getZ();
        long distanceSq = dx * dx + dz * dz;
        if (distanceSq > radiusSq || best != null && distanceSq >= best.distanceSq) {
            return best;
        }
        return new Found(pos, detail, minecart, distanceSq);
    }

    public static final class Found {

        public final BlockPos pos;
        @Nullable
        public final String detail;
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
