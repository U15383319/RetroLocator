package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.PredictionReliability;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.api.PredictionStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.SearchMode;
import com.cosmos.retrolocater.api.StructureEntry;
import com.cosmos.retrostructurecompass.ReliabilityCodec;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.StructureNames;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.client.ClientReliability;
import com.cosmos.retrostructurecompass.client.ClientStructureNames;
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

/**
 * Right-click to pick a structure, then the needle points to the nearest one. The structure list and the search
 * both come from Retro Locater on the server; the needle itself is client-side, see CompassAngle.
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
            List<MessageOpenCompass.Entry> entries = new ArrayList<>();
            for (StructureEntry structure : RetroLocaterAPI.listStructures((WorldServer) world)) {
                entries.add(new MessageOpenCompass.Entry(structure.getId(), structure.canFindUnexplored(), structure.getReliability()));
            }
            RetroStructureCompass.NETWORK.sendTo(new MessageOpenCompass(hand, entries, RetroLocaterAPI.canChooseSearchMode(player)), (EntityPlayerMP) player);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /**
     * Runs the search the player picked on the server and points the compass in their hand at the result.
     *
     * @param teleport then teleport there, if the player may: once the search is done, which with predictions
     *                 being confirmed is a few ticks later
     */
    public static void locate(EntityPlayerMP player, EnumHand hand, String structure, SearchMode mode, boolean teleport) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemStructureCompass) || structure.isEmpty() || structure.length() > MAX_ID_LENGTH) {
            return;
        }
        if (RetroLocaterAPI.canChooseSearchMode(player)) {
            CompassSearchMode.set(stack, mode);
        }
        point(player, stack, structure, ".message.found", ".message.found_predicted", teleport);
    }

    /**
     * Searches from the player's position and stores the result, then tells the player with one of two messages
     * depending on whether the result is certain or only predicted.
     */
    private static void point(EntityPlayerMP player, ItemStack stack, String structure, String foundKey, String predictedKey, boolean teleport) {
        WorldServer world = player.getServerWorld();
        int dimension = world.provider.getDimension();
        // Predictions may first be settled by generating their area, or left out (Retro Locater's compat.searchByReliability)
        boolean later = RetroLocaterAPI.locateStructureConfirmed(world, structure, player.getPosition(), stack, player, CompassSearchMode.get(stack),
                (position, status, ruledOut) -> {
                    show(player, stack, structure, dimension, position, status, ruledOut, foundKey, predictedKey);
                    // Not if the player left the dimension or the game while the prediction was being confirmed
                    if (teleport && position != null && !player.hasDisconnected() && player.dimension == dimension) {
                        teleportTo(player, position);
                    }
                });
        if (later) {
            CompassTarget.writeConfirming(stack, structure, dimension);
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.confirming", StructureNames.component(structure)), true);
        }
    }

    private static void show(EntityPlayerMP player, ItemStack stack, String structure, int dimension, @Nullable BlockPos position, PredictionStatus status,
                             int ruledOut, String foundKey, String predictedKey) {
        WorldServer world = player.getServerWorld();
        boolean predicted = position != null && status == PredictionStatus.UNCONFIRMED;
        PredictionReliability reliability = predicted ? RetroLocaterAPI.predictionReliability(world, structure, position) : null;
        CompassTarget.write(stack, structure, dimension, position, predicted, reliability, ruledOut);
        ITextComponent name = StructureNames.component(structure);
        if (position == null) {
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.not_found", name), true);
        } else {
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            if (predicted && reliability != null && reliability.getReliability() == Reliability.EXACT) {
                // There for sure, it just hasn't generated yet
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.found_unexplored", name, distance), true);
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
     * Every couple of seconds, a compass pointing at a predicted position checks whether the chunks there have
     * generated meanwhile: if the structure appeared the target is confirmed, if it didn't the compass moves on
     * to the next nearest one. It also moves on when the position stopped being predicted at all, e.g. a myrmex
     * hive ruled out because another one generated nearby meanwhile.
     */
    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isSelected) {
        if (world.isRemote || !(entity instanceof EntityPlayerMP) || world.getTotalWorldTime() % RECHECK_TICKS != 0) {
            return;
        }
        CompassTarget target = CompassTarget.read(stack);
        EntityPlayerMP player = (EntityPlayerMP) entity;
        if (target != null && target.isConfirming() && !RetroLocaterAPI.isConfirming(stack) && target.getDimension() == world.provider.getDimension()) {
            // Left busy by a search that no longer runs, e.g. across a restart
            point(player, stack, target.getStructure(), ".message.found", ".message.found_predicted", false);
            return;
        }
        if (target == null || !target.isPredicted() || target.getPosition() == null || target.getDimension() != world.provider.getDimension()) {
            return;
        }
        PredictionStatus status = RetroLocaterAPI.predictionStatus((WorldServer) world, target.getStructure(), target.getPosition());
        if (status == PredictionStatus.CONTRADICTED || status == PredictionStatus.NOT_PREDICTED) {
            point(player, stack, target.getStructure(), ".message.moved_on", ".message.moved_on_predicted", false);
        } else if (status == PredictionStatus.CONFIRMED) {
            BlockPos position = target.getPosition();
            // The structure that generated is the one nearest to the prediction; point at where it really is
            BlockPos recorded = RetroLocaterAPI.locateStructure((WorldServer) world, target.getStructure(), position);
            if (recorded != null && recorded.distanceSq(position.getX(), recorded.getY(), position.getZ()) <= CONFIRMED_DISTANCE * CONFIRMED_DISTANCE) {
                position = recorded;
            }
            CompassTarget.write(stack, target.getStructure(), target.getDimension(), position, false, null);
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.confirmed", StructureNames.component(target.getStructure())), true);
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
        teleportTo(player, target.getPosition());
    }

    private static void teleportTo(EntityPlayerMP player, BlockPos position) {
        WorldServer world = player.getServerWorld();
        if (!canTeleport(player)) {
            return;
        }
        int x = position.getX();
        int z = position.getZ();
        String command = String.format(Locale.ROOT, "%s %.1f %d %.1f", TELEPORT_COMMAND, x + 0.5, safeY(world, x, z), z + 0.5);
        world.getMinecraftServer().getCommandManager().executeCommand(player, command);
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
            if (target.isPredicted() && target.getReliability() != null && target.getReliability().getReliability() == Reliability.EXACT) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.unexplored"));
            } else if (target.isPredicted()) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.predicted"));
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
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.not_found"));
            } else if (world != null && world.provider.getDimension() != target.getDimension()) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.other_dimension"));
            } else {
                tooltip.add(I18n.format(Tags.MOD_ID + ".hud.position", target.getPosition().getX(), target.getPosition().getZ()));
            }
        }
        tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.use"));
    }

}
