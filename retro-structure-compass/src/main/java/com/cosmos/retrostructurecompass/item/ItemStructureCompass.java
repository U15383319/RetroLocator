package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.PredictionStatus;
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
import com.cosmos.retrostructurecompass.history.StructureHistoryData;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Right-click to pick a structure, then the needle points to the nearest one. The structure list and the search
 * both come from Retro Locator Almanac on the server; the needle itself is client-side, see CompassAngle.
 */
public class ItemStructureCompass extends Item {

    /**
     * Longer ids are not structure ids, don't search for them
     */
    private static final int MAX_ID_LENGTH = 256;
    private static final String TELEPORT_COMMAND = "tp";
    private static final int TELEPORT_PERMISSION = 2;
    /**
     * How often a predicted target is checked against the world, in ticks
     */
    private static final int RECHECK_TICKS = 40;
    /**
     * A confirmed prediction can be this far from the structure that confirmed it, in blocks
     */
    private static final int CONFIRMED_DISTANCE = 256;

    public ItemStructureCompass() {
        setRegistryName(Tags.MOD_ID, "structure_compass");
        setTranslationKey(Tags.MOD_ID + ".structure_compass");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.TOOLS);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote && player instanceof EntityPlayerMP) {
            EntityPlayerMP mp = (EntityPlayerMP) player;
            if (mp.isSneaking() && tryQuickNext(mp, hand)) {
                return new ActionResult<>(EnumActionResult.SUCCESS, stack);
            }
            openScreen(mp, hand);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /**
     * Sends the current dimension's locatable structures and visited counts to open or refresh the selection screen.
     */
    public static void openScreen(EntityPlayerMP player, EnumHand hand) {
        WorldServer world = player.getServerWorld();
        boolean historyEnabled = RetroStructureCompassConfig.history.enabled;
        StructureHistoryData history = historyEnabled ? StructureHistoryData.get(world) : null;
        Map<String, Integer> counts = history != null ? history.counts(player.getUniqueID()) : java.util.Collections.emptyMap();
        int totalVisited = history != null ? history.totalCount(player.getUniqueID()) : 0;
        List<MessageOpenCompass.Entry> entries = new ArrayList<>();
        for (StructureEntry structure : RetroLocaterAPI.listStructures(world)) {
            int visited = counts.getOrDefault(StructureHistoryData.normalize(structure.getId()), 0);
            entries.add(new MessageOpenCompass.Entry(structure.getId(), structure.canFindUnexplored(), structure.getReliability(), visited));
        }
        RetroStructureCompass.NETWORK.sendTo(new MessageOpenCompass(hand, entries, RetroLocaterAPI.canChooseSearchMode(player), historyEnabled, totalVisited),
                player);
    }

    /**
     * Shift-right-click shortcut: if the compass already has a target in this dimension, actively skip it (when
     * history is enabled) and search for the next instance without opening the GUI.
     */
    private static boolean tryQuickNext(EntityPlayerMP player, EnumHand hand) {
        if (!RetroStructureCompassConfig.history.enabled) {
            return false;
        }
        ItemStack stack = player.getHeldItem(hand);
        CompassTarget target = stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerWorld();
        int dimension = world.provider.getDimension();
        if (target == null || target.isConfirming() || target.getDimension() != dimension) {
            return false;
        }
        if (target.getPosition() == null && target.getSkipped() <= 0) {
            return false;
        }
        CompassSkipVisited.set(stack, true);
        if (target.getPosition() != null) {
            int matchRadius = RetroLocaterAPI.structureMatchRadius(target.getStructure());
            StructureHistoryData.get(world).record(player.getUniqueID(), target.getStructure(), target.getPosition(), matchRadius);
        }
        point(player, stack, target.getStructure(), ".message.next", ".message.next_predicted", ".message.next_unexplored", true, false, false);
        return true;
    }

    /**
     * Runs the search the player picked on the server and points the compass in their hand at the result.
     *
     * @param skipVisited whether to skip structures the player already visited or actively skipped
     * @param teleport    then teleport there, if the player may: once the search is done, which with predictions
     *                    being confirmed is a few ticks later
     */
    public static void locate(EntityPlayerMP player, EnumHand hand, String structure, SearchMode mode, boolean skipVisited, boolean teleport) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemStructureCompass) || structure.isEmpty() || structure.length() > MAX_ID_LENGTH) {
            return;
        }
        if (RetroLocaterAPI.canChooseSearchMode(player)) {
            CompassSearchMode.set(stack, mode);
        }
        boolean useHistory = RetroStructureCompassConfig.history.enabled && skipVisited;
        if (RetroStructureCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
        WorldServer world = player.getServerWorld();
        boolean advancing = false;
        if (useHistory) {
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && !current.isConfirming() && current.getPosition() != null
                    && current.getDimension() == world.provider.getDimension()
                    && StructureHistoryData.normalize(current.getStructure()).equals(StructureHistoryData.normalize(structure))) {
                if (teleport && !current.isVisited()) {
                    // Teleporting to the unvisited current target goes there instead of skipping it
                    teleportTo(player, stack, current.getPosition());
                    return;
                }
                // Explicitly re-locating the current target advances to the next instance
                int matchRadius = RetroLocaterAPI.structureMatchRadius(structure);
                StructureHistoryData.get(world).record(player.getUniqueID(), structure, current.getPosition(), matchRadius);
                advancing = true;
            }
        }
        String foundKey = advancing ? ".message.next" : ".message.found";
        String predictedKey = advancing ? ".message.next_predicted" : ".message.found_predicted";
        String unexploredKey = advancing ? ".message.next_unexplored" : ".message.found_unexplored";
        point(player, stack, structure, foundKey, predictedKey, unexploredKey, useHistory, teleport, false);
    }

    /**
     * Clears this player's visited history for one structure (or the whole dimension when {@code structure} is empty),
     * then sends an updated structure list so an open compass screen refreshes in place.
     */
    public static void clearHistory(EntityPlayerMP player, EnumHand hand, String structure) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemStructureCompass) || !RetroStructureCompassConfig.history.enabled) {
            return;
        }
        WorldServer world = player.getServerWorld();
        StructureHistoryData history = StructureHistoryData.get(world);
        int dimension = world.provider.getDimension();
        if (structure.isEmpty()) {
            int cleared = history.clearAll(player.getUniqueID());
            if (cleared > 0) {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.history_cleared_all", cleared), true);
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0) {
                CompassTarget.write(stack, current.getStructure(), dimension, null, false, null);
            }
        } else if (structure.length() <= MAX_ID_LENGTH) {
            int cleared = history.clear(player.getUniqueID(), structure);
            if (cleared > 0) {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.history_cleared", StructureNames.component(structure), cleared), true);
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0
                    && StructureHistoryData.normalize(current.getStructure()).equals(StructureHistoryData.normalize(structure))) {
                CompassTarget.write(stack, current.getStructure(), dimension, null, false, null);
            }
        }
        openScreen(player, hand);
    }

    /**
     * Searches from the player's position and stores the result, then tells the player with one of the status messages
     * depending on whether the result is certain, exact unexplored, or only predicted.
     */
    private static void point(EntityPlayerMP player, ItemStack stack, String structure, String foundKey, String predictedKey, String unexploredKey,
                              boolean skipVisited, boolean teleport, boolean wrappedReset) {
        WorldServer world = player.getServerWorld();
        int dimension = world.provider.getDimension();
        Predicate<BlockPos> excluded = null;
        int visitedCount = 0;
        if (skipVisited && RetroStructureCompassConfig.history.enabled) {
            StructureHistoryData history = StructureHistoryData.get(world);
            visitedCount = history.count(player.getUniqueID(), structure);
            if (visitedCount > 0) {
                int matchRadius = RetroLocaterAPI.structureMatchRadius(structure);
                excluded = history.exclusionPredicate(player.getUniqueID(), structure, matchRadius);
            }
        }
        final int skippedCount = visitedCount;
        // Predictions may first be settled by generating their area, or left out (Retro Locator Almanac's compat.searchByReliability)
        boolean later = RetroLocaterAPI.locateStructureConfirmed(world, structure, player.getPosition(), stack, player, CompassSearchMode.get(stack),
                excluded, (position, status, ruledOut) -> {
                    if (position == null && skippedCount > 0 && !wrappedReset && RetroStructureCompassConfig.history.autoResetWhenExhausted) {
                        StructureHistoryData.get(world).clear(player.getUniqueID(), structure);
                        point(player, stack, structure, ".message.exhausted_reset", ".message.exhausted_reset_predicted", ".message.exhausted_reset",
                                false, teleport, true);
                        return;
                    }
                    show(player, stack, structure, dimension, position, status, ruledOut, skippedCount, foundKey, predictedKey, unexploredKey);
                    // Not if the player left the dimension or the game while the prediction was being confirmed
                    if (teleport && position != null && !player.hasDisconnected() && player.dimension == dimension) {
                        teleportTo(player, stack, position);
                    }
                });
        if (later) {
            CompassTarget.writeConfirming(stack, structure, dimension);
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.confirming", StructureNames.component(structure)), true);
        }
    }

    private static void show(EntityPlayerMP player, ItemStack stack, String structure, int dimension, @Nullable BlockPos position, PredictionStatus status,
                             int ruledOut, int skippedCount, String foundKey, String predictedKey, String unexploredKey) {
        WorldServer world = player.getServerWorld();
        boolean predicted = position != null && status == PredictionStatus.UNCONFIRMED;
        PredictionReliability reliability = predicted ? RetroLocaterAPI.predictionReliability(world, structure, position) : null;
        ITextComponent name = StructureNames.component(structure);
        if (position == null) {
            if (skippedCount > 0) {
                CompassTarget.writeExhausted(stack, structure, dimension, skippedCount);
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.exhausted", name, skippedCount), true);
            } else {
                CompassTarget.write(stack, structure, dimension, null, false, null, ruledOut);
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.not_found", name), true);
            }
        } else {
            CompassTarget.write(stack, structure, dimension, position, predicted, reliability, ruledOut);
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            if (predicted && reliability != null && reliability.getReliability() == Reliability.EXACT) {
                // There for sure, it just hasn't generated yet
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + unexploredKey, name, distance), true);
            } else if (predicted) {
                ITextComponent trust = reliability != null ? ReliabilityCodec.component(reliability) : new TextComponentString("");
                if (ruledOut > 0) {
                    // Confirming gave up: say so, or it reads like any prediction
                    player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.gave_up", name, ruledOut, distance, trust), true);
                } else {
                    player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + predictedKey, name, distance, trust), true);
                }
            } else {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + foundKey, name, distance), true);
            }
        }
    }

    /**
     * Every couple of seconds, checks predicted targets against the world (confirming or moving on when contradicted),
     * and records arrival once the player approaches a confirmed or exact target within {@code history.visitRadius}.
     */
    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isSelected) {
        if (world.isRemote || !(entity instanceof EntityPlayerMP) || world.getTotalWorldTime() % RECHECK_TICKS != 0) {
            return;
        }
        CompassTarget target = CompassTarget.read(stack);
        EntityPlayerMP player = (EntityPlayerMP) entity;
        WorldServer serverWorld = (WorldServer) world;
        int dimension = world.provider.getDimension();
        boolean useHistory = RetroStructureCompassConfig.history.enabled && CompassSkipVisited.isEnabled(stack);
        if (target != null && target.isConfirming() && !RetroLocaterAPI.isConfirming(stack) && target.getDimension() == dimension) {
            // Left busy by a search that no longer runs, e.g. across a restart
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
                // The structure that generated is the one nearest to the prediction; point at where it really is
                BlockPos recorded = RetroLocaterAPI.locateStructure(serverWorld, target.getStructure(), position);
                if (recorded != null && recorded.distanceSq(position.getX(), recorded.getY(), position.getZ()) <= CONFIRMED_DISTANCE * CONFIRMED_DISTANCE) {
                    position = recorded;
                }
                CompassTarget.write(stack, target.getStructure(), target.getDimension(), position, false, null);
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.confirmed", StructureNames.component(target.getStructure())), true);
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
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.arrived", StructureNames.component(target.getStructure())), true);
            }
        }
    }

    /**
     * Whether the player may use the teleport button: the same permission as /tp. The client uses it to show the
     * button, the server checks it again.
     */
    public static boolean canTeleport(EntityPlayer player) {
        return player.canUseCommand(TELEPORT_PERMISSION, TELEPORT_COMMAND);
    }

    /**
     * Teleports the player to the structure the compass in their hand points at, by running /tp as the player,
     * so permissions, feedback and the op log behave exactly like typing the command.
     */
    public static void teleport(EntityPlayerMP player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        CompassTarget target = stack.getItem() instanceof ItemStructureCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerWorld();
        if (target == null || target.getPosition() == null || target.getDimension() != world.provider.getDimension()) {
            return;
        }
        teleportTo(player, stack, target.getPosition());
    }

    private static void teleportTo(EntityPlayerMP player, ItemStack stack, BlockPos position) {
        WorldServer world = player.getServerWorld();
        if (!canTeleport(player)) {
            return;
        }
        int x = position.getX();
        int z = position.getZ();
        String command = String.format(Locale.ROOT, "%s %.1f %d %.1f", TELEPORT_COMMAND, x + 0.5, safeY(world, x, z), z + 0.5);
        world.getMinecraftServer().getCommandManager().executeCommand(player, command);
        // Mark confirmed/exact targets visited immediately on arrival so re-opening the compass right away reflects it
        CompassTarget target = CompassTarget.read(stack);
        if (RetroStructureCompassConfig.history.enabled && target != null && target.getPosition() != null && !target.isVisited()
                && target.getDimension() == world.provider.getDimension()
                && (!target.isPredicted() || target.isExactUnexplored())) {
            int matchRadius = RetroLocaterAPI.structureMatchRadius(target.getStructure());
            StructureHistoryData.get(world).record(player.getUniqueID(), target.getStructure(), target.getPosition(), matchRadius);
            CompassTarget.markVisited(stack, target);
        }
    }

    /**
     * Structure positions have no meaningful height. Under a sky, stand on the surface, which is the top of the
     * water over an ocean; without one (the nether's bedrock roof), stand in the highest pocket of air below the roof.
     */
    private static int safeY(WorldServer world, int x, int z) {
        BlockPos column = new BlockPos(x, 0, z);
        // Generates the column if needed: heights of unloaded chunks read as 0
        world.getChunk(column);
        if (world.provider.hasSkyLight()) {
            return world.getHeight(column).getY();
        }
        for (int y = world.getActualHeight() - 2; y > 1; y--) {
            BlockPos feet = column.up(y);
            if (world.isAirBlock(feet) && world.isAirBlock(feet.up()) && world.getBlockState(feet.down()).getMaterial().blocksMovement()) {
                return y;
            }
        }
        return world.getActualHeight() / 2;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        CompassTarget target = CompassTarget.read(stack);
        if (target != null) {
            tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.target", ClientStructureNames.displayName(target.getStructure())));
            if (target.isPredicted()) {
                // An exact position is there for sure, it only hasn't generated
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
            } else if (world != null && world.provider.getDimension() != target.getDimension()) {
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
