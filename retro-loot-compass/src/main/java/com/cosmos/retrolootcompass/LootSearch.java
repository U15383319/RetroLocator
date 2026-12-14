package com.cosmos.retrolootcompass;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.poi.PoiTracker;
import com.cosmos.retrolootcompass.network.MessageTarget;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Server-side periodic lookup powered by Retro Locator Almanac's Option A unopened-loot index:
 * notifies each player carrying a Loot Compass whenever the nearest unopened loot container changes.
 */
public final class LootSearch {

    public static final LootSearch INSTANCE = new LootSearch();

    private static final Map<UUID, Target> SENT = new HashMap<>();

    private LootSearch() {
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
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
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.player.getUniqueID());
    }

    private static boolean carriesCompass(EntityPlayer player) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == ModItems.LOOT_COMPASS) {
                return true;
            }
        }
        return false;
    }

    private static Target nearestUnopened(EntityPlayerMP player) {
        WorldServer world = player.getServerForPlayer();
        BlockPos origin = new BlockPos(player.posX, player.posY, player.posZ);
        PoiTracker.Found found = RetroLocaterAPI.locateUnopenedLoot(world, null, origin,
                RetroLootCompassConfig.searchRadius, RetroLootCompassConfig.searchHeight);
        if (found == null) {
            return new Target(null, false, player.dimension);
        }
        return new Target(found.pos, found.minecart, player.dimension);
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
