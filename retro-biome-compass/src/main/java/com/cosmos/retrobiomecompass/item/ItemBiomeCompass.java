package com.cosmos.retrobiomecompass.item;

import com.cosmos.retrobiomecompass.BiomeNames;
import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import com.cosmos.retrobiomecompass.Tags;
import com.cosmos.retrobiomecompass.client.ClientBiomeNames;
import com.cosmos.retrobiomecompass.client.CompassAngle;
import com.cosmos.retrobiomecompass.history.BiomeHistoryData;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BiomeStatus;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.BiomeLocator;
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
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.IIcon;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Right-click to pick a biome, then the needle points to the nearest place with it.
 * Shift-right-click advances directly to the next unvisited patch when history is enabled.
 */
public class ItemBiomeCompass extends Item {

    private static final int MAX_ID_LENGTH = 256;
    private static final String TELEPORT_COMMAND = "tp";
    private static final int TELEPORT_PERMISSION = 2;
    private static final int RECHECK_TICKS = 40;
    private static final int RECORD_DEDUPE_RADIUS = 64;
    private static final double DIRECT_ARRIVAL_RADIUS_SQ = 16.0 * 16.0;

    @SideOnly(Side.CLIENT)
    private IIcon[] frames;

    public ItemBiomeCompass() {
        setUnlocalizedName(Tags.MOD_ID + ".biome_compass");
        setTextureName(Tags.MOD_ID + ":biome_compass_16");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        frames = new IIcon[32];
        for (int i = 0; i < 32; i++) {
            frames[i] = register.registerIcon(String.format(Locale.ROOT, "%s:biome_compass_%02d", Tags.MOD_ID, i));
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
        boolean historyEnabled = RetroBiomeCompassConfig.history.enabled;
        BiomeHistoryData history = historyEnabled ? BiomeHistoryData.get(world) : null;
        Map<String, Integer> counts = history != null ? history.counts(player.getUniqueID()) : Collections.emptyMap();
        int totalVisited = history != null ? history.totalCount(player.getUniqueID()) : 0;
        List<MessageOpenCompass.Entry> entries = new ArrayList<>();
        for (BiomeGenBase biome : RetroLocaterAPI.listBiomes(world)) {
            String biomeId = BiomeLocator.biomeId(biome);
            if (!RetroBiomeCompassConfig.isBlacklisted(biomeId)) {
                BiomeStatus status = RetroLocaterAPI.biomeStatus(world, biome);
                int visited = counts.getOrDefault(BiomeHistoryData.normalize(biomeId), 0);
                entries.add(new MessageOpenCompass.Entry(biomeId, status, visited));
            }
        }
        RetroBiomeCompass.NETWORK.sendTo(new MessageOpenCompass(entries, canTeleport(player), historyEnabled, totalVisited), player);
    }

    public static void setOptions(EntityPlayerMP player, boolean skipVisited) {
        ItemStack stack = player.getHeldItem();
        if (stack != null && stack.getItem() instanceof ItemBiomeCompass && RetroBiomeCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
    }

    private static boolean tryQuickNext(EntityPlayerMP player) {
        if (!RetroBiomeCompassConfig.history.enabled) {
            return false;
        }
        ItemStack stack = player.getHeldItem();
        CompassTarget target = stack != null && stack.getItem() instanceof ItemBiomeCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerForPlayer();
        int dimension = world.provider.dimensionId;
        if (target == null || target.getDimension() != dimension) {
            return false;
        }
        if (target.getPosition() == null && target.getSkipped() <= 0) {
            return false;
        }
        String id = target.getBiome();
        BiomeGenBase biome = BiomeLocator.findById(id);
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

    public static void locate(EntityPlayerMP player, String id, boolean skipVisited, boolean teleport) {
        ItemStack stack = player.getHeldItem();
        BiomeGenBase biome = BiomeLocator.findById(id);
        if (stack == null || !(stack.getItem() instanceof ItemBiomeCompass) || biome == null || RetroBiomeCompassConfig.isBlacklisted(id)) {
            return;
        }
        boolean useHistory = RetroBiomeCompassConfig.history.enabled && skipVisited;
        if (RetroBiomeCompassConfig.history.enabled) {
            CompassSkipVisited.set(stack, skipVisited);
        }
        WorldServer world = player.getServerForPlayer();
        boolean advancing = false;
        if (useHistory) {
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getPosition() != null
                    && current.getDimension() == world.provider.dimensionId
                    && BiomeHistoryData.normalize(current.getBiome()).equals(BiomeHistoryData.normalize(id))) {
                if (teleport && !current.isVisited()) {
                    teleportTo(player, stack, current.getPosition());
                    return;
                }
                BiomeHistoryData.get(world).record(player.getUniqueID(), id, current.getPosition(), RECORD_DEDUPE_RADIUS);
                advancing = true;
            }
        }
        point(player, stack, id, biome, advancing ? ".message.next" : ".message.found", useHistory, teleport, false);
    }

    public static void clearHistory(EntityPlayerMP player, String biome) {
        ItemStack stack = player.getHeldItem();
        if (stack == null || !(stack.getItem() instanceof ItemBiomeCompass) || !RetroBiomeCompassConfig.history.enabled) {
            return;
        }
        WorldServer world = player.getServerForPlayer();
        BiomeHistoryData history = BiomeHistoryData.get(world);
        int dimension = world.provider.dimensionId;
        if (biome.isEmpty()) {
            int cleared = history.clearAll(player.getUniqueID());
            if (cleared > 0) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.history_cleared_all", cleared));
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0) {
                CompassTarget.write(stack, current.getBiome(), dimension, null);
            }
        } else if (biome.length() <= MAX_ID_LENGTH) {
            int cleared = history.clear(player.getUniqueID(), biome);
            if (cleared > 0) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.history_cleared", BiomeNames.component(biome), cleared));
            }
            CompassTarget current = CompassTarget.read(stack);
            if (current != null && current.getDimension() == dimension && current.getPosition() == null && current.getSkipped() > 0
                    && BiomeHistoryData.normalize(current.getBiome()).equals(BiomeHistoryData.normalize(biome))) {
                CompassTarget.write(stack, current.getBiome(), dimension, null);
            }
        }
        openScreen(player);
    }

    private static void point(EntityPlayerMP player, ItemStack stack, String id, BiomeGenBase biome, String foundKey,
                              boolean skipVisited, boolean teleport, boolean wrappedReset) {
        WorldServer world = player.getServerForPlayer();
        int dimension = world.provider.dimensionId;
        List<BlockPos> excludedSeeds = Collections.emptyList();
        if (skipVisited && RetroBiomeCompassConfig.history.enabled) {
            excludedSeeds = BiomeHistoryData.get(world).positions(player.getUniqueID(), id);
        }
        int skippedCount = excludedSeeds.size();
        BlockPos origin = new BlockPos(player.posX, player.posY, player.posZ);
        BlockPos position = skippedCount > 0
                ? RetroLocaterAPI.locateBiome(world, biome, origin, excludedSeeds,
                RetroBiomeCompassConfig.history.minSpacing, RetroBiomeCompassConfig.history.maxRegionRadius)
                : RetroLocaterAPI.locateBiome(world, biome, origin);
        IChatComponent name = BiomeNames.component(id);
        if (position == null) {
            if (skippedCount > 0 && !wrappedReset && RetroBiomeCompassConfig.history.autoResetWhenExhausted) {
                BiomeHistoryData.get(world).clear(player.getUniqueID(), id);
                point(player, stack, id, biome, ".message.exhausted_reset", false, teleport, true);
                return;
            }
            if (skippedCount > 0) {
                CompassTarget.writeExhausted(stack, id, dimension, skippedCount);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.exhausted", name, skippedCount));
            } else {
                CompassTarget.write(stack, id, dimension, null);
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.not_found", name, RetroLocaterConfig.biomes.searchRadius));
            }
        } else {
            CompassTarget.write(stack, id, dimension, position);
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + foundKey, name, distance));
            if (teleport) {
                teleportTo(player, stack, position);
            }
        }
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean isSelected) {
        if (world.isRemote || !(entity instanceof EntityPlayerMP) || world.getTotalWorldTime() % RECHECK_TICKS != 0) {
            return;
        }
        if (!RetroBiomeCompassConfig.history.enabled) {
            return;
        }
        CompassTarget target = CompassTarget.read(stack);
        if (target == null || target.getPosition() == null || target.isVisited() || target.getDimension() != world.provider.dimensionId) {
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
        BiomeGenBase targetBiome = BiomeLocator.findById(target.getBiome());
        boolean inTargetBiome = targetBiome != null
                && world.getBiomeGenForCoords(MathHelper.floor_double(player.posX), MathHelper.floor_double(player.posZ)) == targetBiome;
        if (inTargetBiome || distSq <= DIRECT_ARRIVAL_RADIUS_SQ) {
            BiomeHistoryData.get((WorldServer) world).record(player.getUniqueID(), target.getBiome(), target.getPosition(), RECORD_DEDUPE_RADIUS);
            CompassTarget.markVisited(stack);
            if (isSelected) {
                player.addChatComponentMessage(new ChatComponentTranslation(Tags.MOD_ID + ".message.arrived", BiomeNames.component(target.getBiome())));
            }
        }
    }

    public static boolean canTeleport(EntityPlayer player) {
        return player.canCommandSenderUseCommand(TELEPORT_PERMISSION, TELEPORT_COMMAND);
    }

    public static void teleport(EntityPlayerMP player) {
        ItemStack stack = player.getHeldItem();
        CompassTarget target = stack != null && stack.getItem() instanceof ItemBiomeCompass ? CompassTarget.read(stack) : null;
        WorldServer world = player.getServerForPlayer();
        if (target == null || target.getPosition() == null || target.getDimension() != world.provider.dimensionId || !canTeleport(player)) {
            return;
        }
        teleportTo(player, stack, target.getPosition());
    }

    private static void teleportTo(EntityPlayerMP player, ItemStack stack, BlockPos position) {
        if (!canTeleport(player)) {
            return;
        }
        WorldServer world = player.getServerForPlayer();
        int x = position.getX();
        int z = position.getZ();
        String command = String.format(Locale.ROOT, "%s %s %.1f %d %.1f", TELEPORT_COMMAND, player.getCommandSenderName(), x + 0.5, safeY(world, x, z), z + 0.5);
        MinecraftServer.getServer().getCommandManager().executeCommand(player, command);
        if (RetroBiomeCompassConfig.history.enabled) {
            CompassTarget target = CompassTarget.read(stack);
            if (target != null && target.getDimension() == world.provider.dimensionId) {
                BiomeHistoryData.get(world).record(player.getUniqueID(), target.getBiome(), position, RECORD_DEDUPE_RADIUS);
                CompassTarget.markVisited(stack);
            }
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
            tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.target", ClientBiomeNames.displayName(target.getBiome())));
            if (target.getPosition() == null) {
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
