package com.cosmos.retrostructurecompass.item;

import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.api.StructureEntry;
import com.cosmos.retrostructurecompass.RetroStructureCompass;
import com.cosmos.retrostructurecompass.StructureNames;
import com.cosmos.retrostructurecompass.Tags;
import com.cosmos.retrostructurecompass.network.MessageOpenCompass;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * Right-click to pick a structure, then the needle points to the nearest one. The structure list and the search
 * both come from Retro Locater on the server; the needle itself is client-side, see CompassAngle.
 */
public class ItemStructureCompass extends Item {

    /**
     * Longer ids are not structure ids, don't search for them
     */
    private static final int MAX_ID_LENGTH = 256;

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
                entries.add(new MessageOpenCompass.Entry(structure.getId(), structure.canFindUnexplored()));
            }
            RetroStructureCompass.NETWORK.sendTo(new MessageOpenCompass(hand, entries), (EntityPlayerMP) player);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    /**
     * Runs the search the player picked on the server and points the compass in their hand at the result.
     */
    public static void locate(EntityPlayerMP player, EnumHand hand, String structure) {
        ItemStack stack = player.getHeldItem(hand);
        if (!(stack.getItem() instanceof ItemStructureCompass) || structure.isEmpty() || structure.length() > MAX_ID_LENGTH) {
            return;
        }
        WorldServer world = player.getServerWorld();
        BlockPos position = RetroLocaterAPI.locateStructure(world, structure, player.getPosition());
        CompassTarget.write(stack, structure, world.provider.getDimension(), position);
        String name = StructureNames.displayName(structure);
        if (position == null) {
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.not_found", name), true);
        } else {
            int distance = (int) Math.sqrt(player.getDistanceSq(position.getX() + 0.5, player.posY, position.getZ() + 0.5));
            player.sendStatusMessage(new TextComponentTranslation(Tags.MOD_ID + ".message.found", name, distance), true);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        CompassTarget target = CompassTarget.read(stack);
        if (target != null) {
            tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.target", StructureNames.displayName(target.getStructure())));
            if (target.getPosition() == null) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.not_found"));
            } else if (world != null && world.provider.getDimension() != target.getDimension()) {
                tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.other_dimension"));
            } else {
                tooltip.add(target.getPosition().getX() + ", " + target.getPosition().getZ());
            }
        }
        tooltip.add(I18n.format(Tags.MOD_ID + ".tooltip.use"));
    }

}
