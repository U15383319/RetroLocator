package com.cosmos.retrobiomecompass.item;

import com.cosmos.retrobiomecompass.BiomeNames;
import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import com.cosmos.retrobiomecompass.Tags;
import com.cosmos.retrobiomecompass.client.ClientBiomeNames;
import com.cosmos.retrobiomecompass.history.BiomeHistoryData;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BiomeStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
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
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Right-click to pick a biome, then the needle points to the nearest place with it. The list and the search both
 * come from Retro Locator Almanac on the server, from the seed, so unexplored areas count too; the needle itself is
 * client-side, see CompassAngle.
 */
public class ItemBiomeCompass extends Item {

    private static final int MAX_ID_LENGTH = 256;
    private static final String TELEPORT_COMMAND = "tp";
    private static final int TELEPORT_PERMISSION = 2;
    /**
     * How often a held/carried compass checks whether the player has arrived at its target, in ticks
     */
    private static final int RECHECK_TICKS = 40;
    /**
     * Deduplication radius when storing visited spots for the same biome
     */
    private static final int RECORD_DEDUPE_RADIUS = 64;
    /**
     * Stepping directly onto a target spot counts as arrived even for tiny sub-biomes whose edge is only a few blocks wide
     */
    private static final double DIRECT_ARRIVAL_RADIUS_SQ = 16.0 * 16.0;

    public ItemBiomeCompass() {
        setRegistryName(Tags.MOD_ID, "biome_compass");
        setTranslationKey(Tags.MOD_ID + ".biome_compass");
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
     * Sends the current dimension's locatable biomes and visited counts to open or refresh the selection screen.
     */
    public static void openScreen(EntityPlayerMP player, EnumHand hand) {
        WorldServer world = player.getServerWorld();
        boolean historyEnabled = RetroBiomeCompassConfig.history.enabled;
        BiomeHistoryData history = historyEnabled ? BiomeHistoryData.get(world) : null;
        Map<String, Integer> counts = history != null ? history.counts(player.getUniqueID()) : Collections.emptyMap();
        int totalVisited = history != null ? history.totalCount(player.getUniqueID()) : 0;
        List<MessageOpenCompass.Entry> entries = new ArrayList<>();
        for (Biome biome : RetroLocaterAPI.listBiomes(world)) {
            ResourceLocation id = biome.getRegistryName();
            if (id != null && !RetroBiomeCompassConfig.isBlacklisted(id.toString())) {
                String biomeId = id.toString();
                BiomeStatus status = RetroLocaterAPI.biomeStatus(world, biome);
                int visited = counts.getOrDefault(BiomeHistoryData.normalize(biomeId), 0);
                entries.add(new MessageOpenCompass.Entry(biomeId, status, visited));
            }
        }
        RetroBiomeCompass.NETWORK.sendTo(new MessageOpenCompass(hand, entries, historyEnabled, totalVisited), player);
    }

    /**
     * Shift-right-click shortcut: if the compass already has a target in this dimension, actively skip it (when
     * history is enabled) and search for the next patch of that biome without opening the GUI.
     */
    private static boolean tryQuickNext(EntityPlayerMP player, EnumHand hand) {
        if (!RetroBiomeCompassConfig.history.enabled) {
            return false;
        }
        ItemStack stack = player.getHeldItem(hand);
        CompassTarget target = stack.getItem() instanceof ItemBiomeCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerWorld();
        int dimension = world.provider.getDimension();
        if (target == null || target.getDimension() != dimension) {
            return false;
        }
        if (target.getPosition() == null && target.getSkipped() <= 0) {
            return false;
        }
        String id = target.getBiome();
        Biome biome = ForgeRegistries.BIOMES.getValue(new ResourceLocation(id));
        if (biome == null || RetroBiomeCompassConfig.isBlacklisted(id)) {
            return false;
        }
        CompassSkipVisited.set(stack, true);
        if (target.getPosition() != null) {
            BiomeHistoryData.get(world).record(player.getUniqueID(), id, target.getPosition(), RECORD_DEDUPE_RADIUS);
        }
        point(player, stack, id, biome, ".message.next", true, false, false);
        return true;
    }

    /**
     * Runs the search the player picked on the server and points the compass in their hand at the result.
     *
     * @param skipVisited whether to skip biome patches the player already visited or actively skipped
     * @param teleport    then teleport there, if the player may
     */
    public static void locate(EntityPlayerMP player, EnumHand hand, String id, boolean skipVisited, boolean teleport) {
        ItemStack stack = player.getHeldItem(hand);
        Biome biome = ForgeRegistries.BIOMES.getValue(new ResourceLocation(id));
        if (!(stack.getItem() instanceof ItemBiomeCompass) || biome == null || RetroBiomeCompassConfig.isBlacklisted(id)) {
            return;
        }
        boolean useHistory = RetroBiomeCompassConfig.history.enabled && skipVisited;
        if (RetroBiomeCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
        WorldServer world = player.getServerWorld();
        boolean advancing = false;
        if (useHistory) {
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getPosition() != null
                    && current.getDimension() == world.provider.getDimension()
                    && BiomeHistoryData.normalize(current.getBiome()).equals(BiomeHistoryData.normalize(id))) {
                if (teleport && !current.isVisited()) {
                    // Teleporting to the unvisited current target goes there instead of skipping it
                    teleportTo(player, stack, current.getPosition());
                    return;
                }
                // Explicitly re-locating the current target advances to the next patch
                BiomeHistoryData.get(world).record(player.getUniqueID(), id, current.getPosition(), RECORD_DEDUPE_RADIUS);
                advancing = true;
            }
        }
        point(player, stack, id, biome, advancing ? ".message.next" : ".message.found", useHistory, teleport, false);
    }

    /**
     * Clears this player's visited history for one biome (or the whole dimension when {@code biome} is empty),
     * then sends an updated biome list so an open compass screen refreshes in place.
     */
    public static void clearHistory(EntityPlayerMP player, EnumHand hand, String biome) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemBiomeCompass) || !RetroBiomeCompassConfig.history.enabled) {
            return;
        }
        WorldServer world = player.getServerWorld();
        BiomeHistoryData history = BiomeHistoryData.get(world);
        int dimension = world.provider.getDimension();
        if (biome.isEmpty()) {
            int cleared = history.clearAll(player.getUniqueID());
            if (cleared > 0) {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.history_cleared_all", cleared), true);
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0) {
                CompassTarget.write(stack, current.getBiome(), dimension, null);
            }
        } else if (biome.length() <= MAX_ID_LENGTH) {
            int cleared = history.clear(player.getUniqueID(), biome);
            if (cleared > 0) {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.history_cleared", BiomeNames.component(biome), cleared), true);
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0
                    && BiomeHistoryData.normalize(current.getBiome()).equals(BiomeHistoryData.normalize(biome))) {
                CompassTarget.write(stack, current.getBiome(), dimension, null);
            }
        }
        openScreen(player, hand);
    }

    private static void point(EntityPlayerMP player, ItemStack stack, String id, Biome biome, String foundKey,
                              boolean skipVisited, boolean teleport, boolean wrappedReset) {
        WorldServer world = player.getServerWorld();
        int dimension = world.provider.getDimension();
        List<BlockPos> excludedSeeds = Collections.emptyList();
        if (skipVisited && RetroBiomeCompassConfig.history.enabled) {
            excludedSeeds = BiomeHistoryData.get(world).positions(player.getUniqueID(), id);
        }
        int skippedCount = excludedSeeds.size();
        BlockPos position = skippedCount > 0
                ? RetroLocaterAPI.locateBiome(world, biome, player.getPosition(), excludedSeeds,
                RetroBiomeCompassConfig.history.minSpacing, RetroBiomeCompassConfig.history.maxRegionRadius)
                : RetroLocaterAPI.locateBiome(world, biome, player.getPosition());
        ITextComponent name = BiomeNames.component(id);
        if (position == null) {
            if (skippedCount > 0 && !wrappedReset && RetroBiomeCompassConfig.history.autoResetWhenExhausted) {
                BiomeHistoryData.get(world).clear(player.getUniqueID(), id);
                point(player, stack, id, biome, ".message.exhausted_reset", false, teleport, true);
                return;
            }
            if (skippedCount > 0) {
                CompassTarget.writeExhausted(stack, id, dimension, skippedCount);
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.exhausted", name, skippedCount), true);
            } else {
                CompassTarget.write(stack, id, dimension, null);
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.not_found", name, RetroLocaterConfig.biomes.searchRadius), true);
            }
        } else {
            CompassTarget.write(stack, id, dimension, position);
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + foundKey, name, distance), true);
            if (teleport) {
                teleportTo(player, stack, position);
            }
        }
    }

    /**
     * Every couple of seconds, records arrival once the player enters the target biome within
     * {@code history.visitRadius} (or steps directly onto the target spot).
     */
    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isSelected) {
        if (world.isRemote || !(entity instanceof EntityPlayerMP) || world.getTotalWorldTime() % RECHECK_TICKS != 0) {
            return;
        }
        if (!RetroBiomeCompassConfig.history.enabled) {
            return;
        }
        CompassTarget target = CompassTarget.read(stack);
        if (target == null || target.getPosition() == null || target.isVisited() || target.getDimension() != world.provider.getDimension()) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) entity;
        double dx = target.getPosition().getX() + 0.5 - player.posX;
        double dz = target.getPosition().getZ() + 0.5 - player.posZ;
        double distSq = dx * dx + dz * dz;
        double visitRadius = RetroBiomeCompassConfig.history.visitRadius;
        if (distSq > visitRadius * visitRadius) {
            return;
        }
        Biome targetBiome = ForgeRegistries.BIOMES.getValue(new ResourceLocation(target.getBiome()));
        boolean inTargetBiome = targetBiome != null && world.getBiome(player.getPosition()) == targetBiome;
        if (inTargetBiome || distSq <= DIRECT_ARRIVAL_RADIUS_SQ) {
            BiomeHistoryData.get((WorldServer) world).record(player.getUniqueID(), target.getBiome(), target.getPosition(), RECORD_DEDUPE_RADIUS);
            CompassTarget.markVisited(stack);
            if (isSelected || player.getHeldItemOffhand() == stack) {
                player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.arrived", BiomeNames.component(target.getBiome())), true);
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
     * Teleports the player to where the compass in their hand points, by running /tp as the player, so permissions,
     * feedback and the op log behave exactly like typing the command.
     */
    public static void teleport(EntityPlayerMP player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        CompassTarget target = stack.getItem() instanceof ItemBiomeCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerWorld();
        if (target == null || target.getPosition() == null || target.getDimension() != world.provider.getDimension() || !canTeleport(player)) {
            return;
        }
        teleportTo(player, stack, target.getPosition());
    }

    private static void teleportTo(EntityPlayerMP player, ItemStack stack, BlockPos position) {
        if (!canTeleport(player)) {
            return;
        }
        WorldServer world = player.getServerWorld();
        int x = position.getX();
        int z = position.getZ();
        String command = String.format(Locale.ROOT, "%s %.1f %d %.1f", TELEPORT_COMMAND, x + 0.5, safeY(world, x, z), z + 0.5);
        world.getMinecraftServer().getCommandManager().executeCommand(player, command);
        if (RetroBiomeCompassConfig.history.enabled) {
            CompassTarget target = CompassTarget.read(stack);
            if (target != null && target.getDimension() == world.provider.getDimension()) {
                BiomeHistoryData.get(world).record(player.getUniqueID(), target.getBiome(), position, RECORD_DEDUPE_RADIUS);
                CompassTarget.markVisited(stack);
            }
        }
    }

    /**
     * Biome positions have no height. Under a sky, stand on the surface, which is the top of the water over an
     * ocean; without one (the nether's bedrock roof), stand in the highest pocket of air below the roof.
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
            tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.target", ClientBiomeNames.displayName(target.getBiome())));
            if (target.getPosition() == null) {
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
