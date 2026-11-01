package com.cosmos.retrolootcompass.item;

import com.cosmos.retrolootcompass.RetroLootCompass;
import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.client.ClientTarget;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Points to the nearest loot container its holder hasn't opened (see LootSearch). Right-click outlines the target
 * through walls and says how far and how deep it is.
 */
public class ItemLootCompass extends Item {

    public ItemLootCompass() {
        setRegistryName(Tags.MOD_ID, "loot_compass");
        setTranslationKey(Tags.MOD_ID + ".loot_compass");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.TOOLS);
    }

    @Override
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.UNCOMMON;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (world.isRemote) {
            RetroLootCompass.proxy.onCompassUsed(player);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, player.getHeldItem(hand));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(TextFormatting.GRAY + I18n.format(Tags.MOD_ID + ".tooltip.description"));
        String where = ClientTarget.describe();
        if (where != null) {
            tooltip.add(TextFormatting.GOLD + where);
        }
    }

}
