package com.cosmos.retrobiomecompass.item;

import com.cosmos.retrobiomecompass.BiomeNames;
import com.cosmos.retrobiomecompass.RetroBiomeCompass;
import com.cosmos.retrobiomecompass.RetroBiomeCompassConfig;
import com.cosmos.retrobiomecompass.Tags;
import com.cosmos.retrobiomecompass.client.ClientBiomeNames;
import com.cosmos.retrobiomecompass.network.MessageOpenCompass;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BiomeStatus;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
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
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Right-click to pick a biome, then the needle points to the nearest place with it. The list and the search both
 * come from Retro Locator Almanac on the server, from the seed, so unexplored areas count too; the needle itself is
 * client-side, see CompassAngle.
 */
public class ItemBiomeCompass extends Item {

    private static final String TELEPORT_COMMAND = "tp";
    private static final int TELEPORT_PERMISSION = 2;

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
            List<String> biomes = new ArrayList<>();
            Map<String, BiomeStatus> statuses = new HashMap<>();
            for (Biome biome : RetroLocaterAPI.listBiomes((WorldServer) world)) {
                ResourceLocation id = biome.getRegistryName();
                if (id != null && !RetroBiomeCompassConfig.isBlacklisted(id.toString())) {
                    biomes.add(id.toString());
                    statuses.put(id.toString(), RetroLocaterAPI.biomeStatus((WorldServer) world, biome));
                }
            }
            RetroBiomeCompass.NETWORK.sendTo(new MessageOpenCompass(hand, biomes, statuses), (EntityPlayerMP) player);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /**
     * Runs the search the player picked on the server and points the compass in their hand at the result.
     *
     * @param teleport then teleport there, if the player may
     */
    public static void locate(EntityPlayerMP player, EnumHand hand, String id, boolean teleport) {
        ItemStack stack = player.getHeldItem(hand);
        Biome biome = ForgeRegistries.BIOMES.getValue(new ResourceLocation(id));
        if (!(stack.getItem() instanceof ItemBiomeCompass) || biome == null || RetroBiomeCompassConfig.isBlacklisted(id)) {
            return;
        }
        WorldServer world = player.getServerWorld();
        BlockPos position = RetroLocaterAPI.locateBiome(world, biome, player.getPosition());
        CompassTarget.write(stack, id, world.provider.getDimension(), position);
        ITextComponent name = BiomeNames.component(id);
        if (position == null) {
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.not_found", name, RetroLocaterConfig.biomes.searchRadius), true);
        } else {
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.found", name, distance), true);
            if (teleport) {
                teleport(player, hand);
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
        int x = target.getPosition().getX();
        int z = target.getPosition().getZ();
        String command = String.format(Locale.ROOT, "%s %.1f %d %.1f", TELEPORT_COMMAND, x + 0.5, safeY(world, x, z), z + 0.5);
        world.getMinecraftServer().getCommandManager().executeCommand(player, command);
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
