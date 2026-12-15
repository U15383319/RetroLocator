package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.api.StructureEntry;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.RetroStructureCompassConfig;
import com.cosmos.retrostructurecompass.StructureNames;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.client.ClientReliability;
import com.cosmos.retrostructurecompass.client.ClientStructureNames;
import com.cosmos.retrostructurecompass.client.CompassAngle;
import com.cosmos.retrostructurecompass.history.StructureHistoryData;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Right-click to pick a structure, then the needle points to the nearest one.
 * Shift-right-click advances directly to the next unvisited instance when history is enabled.
 */
public class ItemStructureCompass extends Item {

    private static final int MAX_ID_LENGTH = 256;
    private static final String TELEPORT_COMMAND = "tp";
    private static final int TELEPORT_PERMISSION = 2;
    private static final int RECHECK_TICKS = 40;
    private static final int CONFIRMED_DISTANCE = 256;

    /**
     * Ephemeral per-player skip list for unconfirmed predictions that the player manually skipped ("Next"),
     * so skipping an unverified prediction advances without falsely incrementing persistent visited counts.
     */
    private static final Map<UUID, Map<String, List<BlockPos>>> SKIPPED_PREDICTIONS = new HashMap<>();

    @SideOnly(Side.CLIENT)
    private IIcon[] frames;

    public ItemStructureCompass() {
        setUnlocalizedName(Tags.MOD_ID + ".structure_compass");
        setTextureName(Tags.MOD_ID + ":structure_compass_16");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        frames = new IIcon[32];
        for (int i = 0; i < 32; i++) {
            frames[i] = register.registerIcon(String.format(Locale.ROOT, "%s:structure_compass_%02d", Tags.MOD_ID, i));
        }
        itemIcon = frames[16];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconIndex(ItemStack stack) {
        if (frames == null) {
            return super.getIconIndex(stack);
        }
        return frames[CompassAngle.frameFor(stack)];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int pass) {
        return getIconIndex(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int renderPass, EntityPlayer player, ItemStack usingItem, int useRemaining) {
        return getIconIndex(stack);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote && player instanceof EntityPlayerMP) {
            EntityPlayerMP mp = (EntityPlayerMP) player;
            if (mp.isSneaking() && tryQuickNext(mp)) {
                return stack;
            }
            openScreen(mp);
        }
        return stack;
    }

    public static void openScreen(EntityPlayerMP player) {
        WorldServer world = player.getServerForPlayer();
        boolean historyEnabled = RetroStructureCompassConfig.history.enabled;
        StructureHistoryData history = historyEnabled ? StructureHistoryData.get(world) : null;
        Map<String, Integer> counts = history != null ? history.counts(player.getUniqueID()) : Collections.emptyMap();
        int totalVisited = history != null ? history.totalCount(player.getUniqueID()) : 0;
        List<MessageOpenCompass.Entry> entries = new ArrayList<>();
        for (StructureEntry structure : RetroLocaterAPI.listStructures(world)) {
            int visited = counts.getOrDefault(StructureHistoryData.normalize(structure.getId()), 0);
            entries.add(new MessageOpenCompass.Entry(structure.getId(), structure.canFindUnexplored(), structure.getReliability(), visited));
        }
        RetroStructureCompass.NETWORK.sendTo(new MessageOpenCompass(entries, RetroLocaterAPI.canChooseSearchMode(player),
                canTeleport(player), historyEnabled, totalVisited), player);
    }

    public static void setOptions(EntityPlayerMP player, SearchMode mode, boolean skipVisited) {
        ItemStack stack = player.getHeldItem();
        if (stack == null || !(stack.getItem() instanceof ItemStructureCompass)) {
            return;
        }
        if (RetroLocaterAPI.canChooseSearchMode(player)) {
            CompassSearchMode.set(stack, mode);
        }
        if (RetroStructureCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
    }

    public static void clearSkippedPredictions(UUID playerId) {
        synchronized (SKIPPED_PREDICTIONS) {
            SKIPPED_PREDICTIONS.remove(playerId);
        }
    }

    public static void clearAllSkippedPredictions() {
        synchronized (SKIPPED_PREDICTIONS) {
            SKIPPED_PREDICTIONS.clear();
        }
    }

    private static String skipKey(int dimension, String structure) {
        return dimension + "|" + StructureHistoryData.normalize(structure);
    }

    private static void skipUnconfirmed(UUID playerId, int dimension, String structure, BlockPos pos) {
        synchronized (SKIPPED_PREDICTIONS) {
            List<BlockPos> list = SKIPPED_PREDICTIONS
                    .computeIfAbsent(playerId, k -> new HashMap<>())
                    .computeIfAbsent(skipKey(dimension, structure), k -> new ArrayList<>());
            if (!list.contains(pos)) {
                list.add(pos);
            }
        }
    }

    private static List<BlockPos> skippedUnconfirmed(UUID playerId, int dimension, String structure) {
        synchronized (SKIPPED_PREDICTIONS) {
            Map<String, List<BlockPos>> byStructure = SKIPPED_PREDICTIONS.get(playerId);
            if (byStructure == null) {
                return Collections.emptyList();
            }
            List<BlockPos> list = byStructure.get(skipKey(dimension, structure));
            return list == null ? Collections.emptyList() : new ArrayList<>(list);
        }
    }

    private static void clearSkipped(UUID playerId, int dimension, String structure) {
        synchronized (SKIPPED_PREDICTIONS) {
            Map<String, List<BlockPos>> byStructure = SKIPPED_PREDICTIONS.get(playerId);
            if (byStructure == null) {
                return;
            }
            if (structure.isEmpty()) {
                String prefix = dimension + "|";
                byStructure.keySet().removeIf(k -> k.startsWith(prefix));
            } else {
                byStructure.remove(skipKey(dimension, structure));
            }
        }
    }

    private static boolean tryQuickNext(EntityPlayerMP player) {
        if (!RetroStructureCompassConfig.history.enabled) {
            return false;
        }
        ItemStack stack = player.getHeldItem();
        CompassTarget target = stack != null && stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerForPlayer();
        int dimension = world.provider.dimensionId;
        if (target == null || target.isConfirming() || target.getDimension() != dimension) {
            return false;
        }
        if (target.getPosition() == null && target.getSkipped() <= 0) {
            return false;
        }
        CompassSkipVisited.set(stack, true);
        if (target.getPosition() != null) {
            if (!target.isPredicted() || target.isExactUnexplored()) {
                int matchRadius = RetroLocaterAPI.structureMatchRadius(target.getStructure());
                StructureHistoryData.get(world).record(player.getUniqueID(), target.getStructure(), target.getPosition(), matchRadius);
            } else if (RetroLocaterAPI.predictionStatus(world, target.getStructure(), target.getPosition()) == PredictionStatus.UNCONFIRMED) {
                skipUnconfirmed(player.getUniqueID(), dimension, target.getStructure(), target.getPosition());
            }
        }
        point(player, stack, target.getStructure(), ".message.next", ".message.next_predicted", ".message.next_unexplored", true, false, false);
        return true;
    }

    public static void locate(EntityPlayerMP player, String structure, SearchMode mode, boolean skipVisited, boolean teleport) {
        ItemStack stack = player.getHeldItem();
        if (stack == null || !(stack.getItem() instanceof ItemStructureCompass) || structure.isEmpty() || structure.length() > MAX_ID_LENGTH) {
            return;
        }
        if (RetroLocaterAPI.canChooseSearchMode(player)) {
            CompassSearchMode.set(stack, mode);
        }
        boolean useHistory = RetroStructureCompassConfig.history.enabled && skipVisited;
        if (RetroStructureCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
        WorldServer world = player.getServerForPlayer();
        boolean advancing = false;
        if (useHistory) {
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && !current.isConfirming() && current.getPosition() != null
                    && current.getDimension() == world.provider.dimensionId
                    && StructureHistoryData.normalize(current.getStructure()).equals(StructureHistoryData.normalize(structure))) {
                if (teleport && !current.isVisited()) {
                    teleportTo(player, stack, current.getPosition());
                    return;
                }
                if (!current.isPredicted() || current.isExactUnexplored()) {
                    int matchRadius = RetroLocaterAPI.structureMatchRadius(structure);
                    StructureHistoryData.get(world).record(player.getUniqueID(), structure, current.getPosition(), matchRadius);
                } else if (RetroLocaterAPI.predictionStatus(world, structure, current.getPosition()) == PredictionStatus.UNCONFIRMED) {
                    skipUnconfirmed(player.getUniqueID(), world.provider.dimensionId, structure, current.getPosition());
                }
                advancing = true;
            }
        }
        String foundKey = advancing ? ".message.next" : ".message.found";
        String predictedKey = advancing ? ".message.next_predicted" : ".message.found_predicted";
        String unexploredKey = advancing ? ".message.next_unexplored" : ".message.found_unexplored";
        point(player, stack, structure, foundKey, predictedKey, unexploredKey, useHistory, teleport, false);
    }

    public static void clearHistory(EntityPlayerMP player, String structure) {
        ItemStack stack = player.getHeldItem();
        if (stack == null || !(stack.getItem() instanceof ItemStructureCompass) || !RetroStructureCompassConfig.history.enabled) {
            return;
        }
        WorldServer world = player.getServerForPlayer();
        StructureHistoryData history = StructureHistoryData.get(world);
        int dimension = world.provider.dimensionId;
        if (structure.isEmpty()) {
            clearSkipped(player.getUniqueID(), dimension, "");
            int cleared = history.clearAll(player.getUniqueID());
            if (cleared > 0) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.history_cleared_all", cleared));
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0) {
                CompassTarget.write(stack, current.getStructure(), dimension, null, false, null);
            }
        } else if (structure.length() <= MAX_ID_LENGTH) {
            clearSkipped(player.getUniqueID(), dimension, structure);
            int cleared = history.clear(player.getUniqueID(), structure);
            if (cleared > 0) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.history_cleared", StructureNames.component(structure), cleared));
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0
                    && StructureHistoryData.normalize(current.getStructure()).equals(StructureHistoryData.normalize(structure))) {
                CompassTarget.write(stack, current.getStructure(), dimension, null, false, null);
            }
        }
        openScreen(player);
    }

    private static void point(EntityPlayerMP player, ItemStack stack, String structure, String foundKey, String predictedKey, String unexploredKey,
                              boolean skipVisited, boolean teleport, boolean wrappedReset) {
        WorldServer world = player.getServerForPlayer();
        int dimension = world.provider.dimensionId;
        Predicate<BlockPos> excluded = null;
        int visitedCount = 0;
        int matchRadius = RetroLocaterAPI.structureMatchRadius(structure);
        if (skipVisited && RetroStructureCompassConfig.history.enabled) {
            StructureHistoryData history = StructureHistoryData.get(world);
            visitedCount = history.count(player.getUniqueID(), structure);
            if (visitedCount > 0) {
                excluded = history.exclusionPredicate(player.getUniqueID(), structure, matchRadius);
            }
            List<BlockPos> ephemeral = skippedUnconfirmed(player.getUniqueID(), dimension, structure);
            if (!ephemeral.isEmpty()) {
                long radiusSq = (long) matchRadius * matchRadius;
                Predicate<BlockPos> ephemeralPred = pos -> {
                    for (BlockPos skipped : ephemeral) {
                        long dx = (long) pos.getX() - skipped.getX();
                        long dz = (long) pos.getZ() - skipped.getZ();
                        if (dx * dx + dz * dz <= radiusSq) {
                            return true;
                        }
                    }
                    return false;
                };
                excluded = excluded == null ? ephemeralPred : excluded.or(ephemeralPred);
            }
        }
        final int skippedCount = visitedCount;
        BlockPos origin = new BlockPos(player.posX, player.posY, player.posZ);
        boolean later = RetroLocaterAPI.locateStructureConfirmed(world, structure, origin, stack, player, CompassSearchMode.get(stack),
                excluded, (position, status, ruledOut) -> {
                    if (position == null && skippedCount > 0 && !wrappedReset && RetroStructureCompassConfig.history.autoResetWhenExhausted) {
                        StructureHistoryData.get(world).clear(player.getUniqueID(), structure);
                        point(player, stack, structure, ".message.exhausted_reset", ".message.exhausted_reset_predicted", ".message.exhausted_reset",
                                false, teleport, true);
                        return;
                    }
                    show(player, stack, structure, dimension, position, status, ruledOut, skippedCount, foundKey, predictedKey, unexploredKey);
                    boolean connected = player.playerNetServerHandler != null && player.playerNetServerHandler.netManager.isChannelOpen();
                    if (teleport && position != null && connected && player.dimension == dimension) {
                        teleportTo(player, stack, position);
                    }
                });
        if (later) {
            CompassTarget.writeConfirming(stack, structure, dimension);
            player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.confirming", StructureNames.component(structure)));
        }
    }

    private static void show(EntityPlayerMP player, ItemStack stack, String structure, int dimension, @Nullable BlockPos position, PredictionStatus status,
                             int ruledOut, int skippedCount, String foundKey, String predictedKey, String unexploredKey) {
        WorldServer world = player.getServerForPlayer();
        boolean predicted = position != null && status == PredictionStatus.UNCONFIRMED;
        PredictionReliability reliability = predicted ? RetroLocaterAPI.predictionReliability(world, structure, position) : null;
        IChatComponent name = StructureNames.component(structure);
        if (position == null) {
            if (skippedCount > 0) {
                CompassTarget.writeExhausted(stack, structure, dimension, skippedCount);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.exhausted", name, skippedCount));
            } else {
                CompassTarget.write(stack, structure, dimension, null, false, null, ruledOut);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.not_found", name));
            }
        } else {
            CompassTarget.write(stack, structure, dimension, position, predicted, reliability, ruledOut);
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            if (predicted && reliability != null && reliability.getReliability() == Reliability.EXACT) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + unexploredKey, name, distance));
            } else if (predicted) {
                IChatComponent trust = reliability != null ? ReliabilityCodec.component(reliability) : new ChatComponentText("");
                if (ruledOut > 0) {
                    player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.gave_up", name, ruledOut, distance, trust));
                } else {
                    player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + predictedKey, name, distance, trust));
                }
            } else {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + foundKey, name, distance));
            }
        }
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isSelected) {
        if (world.isRemote || !(entity instanceof EntityPlayerMP) || world.getTotalWorldTime() % RECHECK_TICKS != 0) {
            return;
        }
        CompassTarget target = CompassTarget.read(stack);
        EntityPlayerMP player = (EntityPlayerMP) entity;
        WorldServer serverWorld = (WorldServer) world;
        int dimension = world.provider.dimensionId;
        boolean useHistory = RetroStructureCompassConfig.history.enabled && CompassSkipVisited.isEnabled(stack);
        if (target != null && target.isConfirming() && !RetroLocaterAPI.isConfirming(stack) && target.getDimension() == dimension) {
            point(player, stack, target.getStructure(), ".message.found", ".message.found_predicted", ".message.found_unexplored", useHistory, false, false);
            return;
        }
        if (target == null || target.getPosition() == null || target.getDimension() != dimension) {
            return;
        }
        if (target.isPredicted()) {
            PredictionStatus status = RetroLocaterAPI.predictionStatus(serverWorld, target.getStructure(), target.getPosition());
            if (status == PredictionStatus.CONTRADICTED || status == PredictionStatus.NOT_PREDICTED) {
                point(player, stack, target.getStructure(), ".message.moved_on", ".message.moved_on_predicted", ".message.found_unexplored",
                        useHistory, false, false);
                return;
            } else if (status == PredictionStatus.CONFIRMED) {
                BlockPos position = target.getPosition();
                BlockPos recorded = RetroLocaterAPI.locateStructure(serverWorld, target.getStructure(), position);
                if (recorded != null) {
                    long dx = (long) recorded.getX() - position.getX();
                    long dz = (long) recorded.getZ() - position.getZ();
                    if (dx * dx + dz * dz <= (long) CONFIRMED_DISTANCE * CONFIRMED_DISTANCE) {
                        position = recorded;
                    }
                }
                CompassTarget.write(stack, target.getStructure(), target.getDimension(), position, false, null);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.confirmed", StructureNames.component(target.getStructure())));
                target = CompassTarget.read(stack);
            }
        }
        if (RetroStructureCompassConfig.history.enabled && target != null && target.getPosition() != null && !target.isVisited()
                && (!target.isPredicted() || target.isExactUnexplored())) {
            int visitRadius = RetroStructureCompassConfig.history.visitRadius;
            double dx = player.posX - (target.getPosition().getX() + 0.5);
            double dz = player.posZ - (target.getPosition().getZ() + 0.5);
            if (dx * dx + dz * dz <= (double) visitRadius * visitRadius) {
                int matchRadius = RetroLocaterAPI.structureMatchRadius(target.getStructure());
                StructureHistoryData.get(serverWorld).record(player.getUniqueID(), target.getStructure(), target.getPosition(), matchRadius);
                CompassTarget.markVisited(stack, target);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.arrived", StructureNames.component(target.getStructure())));
            }
        }
    }

    public static boolean canTeleport(EntityPlayer player) {
        return player.canCommandSenderUseCommand(TELEPORT_PERMISSION, TELEPORT_COMMAND);
    }

    public static void teleport(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItem();
        CompassTarget target = stack != null && stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerForPlayer();
        if (target == null || target.getPosition() == null || target.getDimension() != world.provider.dimensionId) {
            return;
        }
        teleportTo(player, stack, target.getPosition());
    }

    private static void teleportTo(EntityPlayerMP player, ItemStack stack, BlockPos position) {
        WorldServer world = player.getServerForPlayer();
        if (!canTeleport(player)) {
            return;
        }
        int x = position.getX();
        int z = position.getZ();
        String command = String.format(Locale.ROOT, "%s %s %.1f %d %.1f", TELEPORT_COMMAND, player.getCommandSenderName(), x + 0.5, safeY(world, x, z), z + 0.5);
        MinecraftServer.getServer().getCommandManager().executeCommand(player, command);
        CompassTarget target = CompassTarget.read(stack);
        if (RetroStructureCompassConfig.history.enabled && target != null && target.getPosition() != null && !target.isVisited()
                && target.getDimension() == world.provider.dimensionId
                && (!target.isPredicted() || target.isExactUnexplored())) {
            int matchRadius = RetroLocaterAPI.structureMatchRadius(target.getStructure());
            StructureHistoryData.get(world).record(player.getUniqueID(), target.getStructure(), target.getPosition(), matchRadius);
            CompassTarget.markVisited(stack, target);
        }
    }

    private static int safeY(WorldServer world, int x, int z) {
        Chunk chunk = world.theChunkProviderServer.provideChunk(x >> 4, z >> 4);
        if (!world.provider.hasNoSky) {
            int height = world.getHeightValue(x, z);
            if (height > 1) {
                return height;
            }
            int top = Math.min(world.getActualHeight() - 2, chunk.getTopFilledSegment() + 15);
            for (int y = top; y > 1; y--) {
                Block block = world.getBlock(x, y - 1, z);
                if (!block.isAir(world, x, y - 1, z)
                        && (block.getMaterial().blocksMovement() || block.getMaterial().isLiquid())) {
                    return y;
                }
            }
            return Math.max(64, world.provider.getAverageGroundLevel());
        }
        for (int y = world.getActualHeight() - 2; y > 1; y--) {
            if (world.isAirBlock(x, y, z) && world.isAirBlock(x, y + 1, z)
                    && world.getBlock(x, y - 1, z).getMaterial().blocksMovement()) {
                return y;
            }
        }
        return world.getActualHeight() / 2;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        CompassTarget target = CompassTarget.read(stack);
        if (target != null) {
            tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.target", ClientStructureNames.displayName(target.getStructure())));
            if (target.isPredicted()) {
                tooltip.add(I18n.format(Tags.MOD_ID + (target.isExactUnexplored() ? ".tooltip.unexplored" : ".tooltip.predicted")));
                if (target.getRuledOut() > 0) {
                    tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.ruled_out", target.getRuledOut()));
                }
                if (target.getReliability() != null) {
                    tooltip.add(ClientReliability.format(target.getReliability()));
                }
            }
            if (target.isConfirming()) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.confirming"));
            } else if (target.getPosition() == null) {
                if (target.getSkipped() > 0) {
                    tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.exhausted", target.getSkipped()));
                } else {
                    tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.not_found"));
                }
            } else if (player != null && player.worldObj != null && player.worldObj.provider.dimensionId != target.getDimension()) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.other_dimension"));
            } else {
                tooltip.add(I18n.format(Tags.MOD_ID + ".hud.position", target.getPosition().getX(), target.getPosition().getZ()));
                if (target.isVisited()) {
                    tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.visited"));
                }
            }
        }
        tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.use"));
    }

}
