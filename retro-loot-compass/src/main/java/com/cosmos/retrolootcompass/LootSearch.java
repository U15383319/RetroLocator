package com.cosmos.retrolootcompass;

import com.cosmos.retrolootcompass.compat.LootrCompat;
import com.cosmos.retrolootcompass.network.MessageTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ClassInheritanceMultiMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.storage.loot.ILootContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Runs on the server, since only the server knows which containers still have their loot: every so often, for each
 * player carrying a loot compass, finds the nearest container in range they haven't opened and tells their client.
 */
@Mod.EventBusSubscriber(modid = Tags.MOD_ID)
public final class LootSearch {

    /**
     * What each player's client was last told
     */
    private static final Map<UUID, Target> SENT = new HashMap<>();

    private LootSearch() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)
                || event.player.ticksExisted % RetroLootCompassConfig.searchIntervalTicks != 0) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (!carriesCompass(player)) {
            SENT.remove(player.getUniqueID());
            return;
        }
        Target target = nearestUnopened(player);
        if (!target.equals(SENT.get(player.getUniqueID()))) {
            SENT.put(player.getUniqueID(), target);
            RetroLootCompass.NETWORK.sendTo(new MessageTarget(target.position, target.minecart, target.dimension), player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.player.getUniqueID());
    }

    private static boolean carriesCompass(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack.getItem() == ModItems.LOOT_COMPASS) {
                return true;
            }
        }
        return player.getHeldItemOffhand().getItem() == ModItems.LOOT_COMPASS;
    }

    private static Target nearestUnopened(EntityPlayerMP player) {
        WorldServer world = player.getServerWorld();
        BlockPos origin = new BlockPos(player);
        int radius = RetroLootCompassConfig.searchRadius;
        int height = RetroLootCompassConfig.searchHeight;
        UUID uuid = player.getUniqueID();
        BlockPos best = null;
        boolean bestMinecart = false;
        long bestDistance = Long.MAX_VALUE;
        for (int chunkX = (origin.getX() - radius) >> 4; chunkX <= (origin.getX() + radius) >> 4; chunkX++) {
            for (int chunkZ = (origin.getZ() - radius) >> 4; chunkZ <= (origin.getZ() + radius) >> 4; chunkZ++) {
                // Only what is loaded: the compass never generates or loads anything
                Chunk chunk = world.getChunkProvider().getLoadedChunk(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (TileEntity tileEntity : chunk.getTileEntityMap().values()) {
                    BlockPos pos = tileEntity.getPos();
                    long distance = distanceSq(origin, pos, radius, height);
                    if (distance < bestDistance && !tileEntity.isInvalid() && isUnopened(tileEntity, uuid)) {
                        best = pos;
                        bestMinecart = false;
                        bestDistance = distance;
                    }
                }
                for (ClassInheritanceMultiMap<Entity> entities : chunk.getEntityLists()) {
                    for (Entity entity : entities) {
                        BlockPos pos = new BlockPos(entity);
                        long distance = distanceSq(origin, pos, radius, height);
                        if (distance < bestDistance && !entity.isDead && isUnopened(entity, uuid)) {
                            best = pos;
                            bestMinecart = true;
                            bestDistance = distance;
                        }
                    }
                }
            }
        }
        return new Target(best, best != null && bestMinecart, player.dimension);
    }

    /**
     * Squared distance, or Long.MAX_VALUE out of range: further than the radius horizontally (like /locate poi), or
     * than the height up or down
     */
    private static long distanceSq(BlockPos origin, BlockPos pos, int radius, int height) {
        long dx = pos.getX() - origin.getX();
        long dy = pos.getY() - origin.getY();
        long dz = pos.getZ() - origin.getZ();
        if (dx * dx + dz * dz > (long) radius * radius || Math.abs(dy) > height) {
            return Long.MAX_VALUE;
        }
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * A vanilla (or modded) container still has its loot table until someone first opens it; a Lootr one is
     * unopened for each player until they open it themselves.
     */
    private static boolean isUnopened(Object container, UUID player) {
        Boolean lootr = LootrCompat.isUnopenedBy(container, player);
        if (lootr != null) {
            return lootr;
        }
        return container instanceof ILootContainer && ((ILootContainer) container).getLootTable() != null;
    }

    private static final class Target {

        @Nullable
        final BlockPos position;
        final boolean minecart;
        final int dimension;

        Target(@Nullable BlockPos position, boolean minecart, int dimension) {
            this.position = position;
            this.minecart = minecart;
            this.dimension = dimension;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Target)) {
                return false;
            }
            Target that = (Target) other;
            return Objects.equals(position, that.position) && minecart == that.minecart && dimension == that.dimension;
        }

        @Override
        public int hashCode() {
            return Objects.hash(position, minecart, dimension);
        }

    }

}
