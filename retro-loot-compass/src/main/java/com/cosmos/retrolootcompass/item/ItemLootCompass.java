package com.cosmos.retrolootcompass.item;

import com.cosmos.retrolootcompass.RetroLootCompass;
import com.cosmos.retrolootcompass.Tags;
import com.cosmos.retrolootcompass.client.ClientTarget;
import com.cosmos.retrolootcompass.client.CompassAngle;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.client.resources.I18n;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import java.util.List;
import java.util.Locale;

/**
 * Points to the nearest unopened loot chest or minecart tracked by Retro Locator Almanac.
 * Right-click outlines the target through walls and reports its distance and height.
 */
public class ItemLootCompass extends Item {

    @SideOnly(Side.CLIENT)
    private IIcon[] frames;

    public ItemLootCompass() {
        setUnlocalizedName(Tags.MOD_ID + ".loot_compass");
        setTextureName(Tags.MOD_ID + ":loot_compass_16");
        setMaxStackSize(1);
        setCreativeTab(CreativeTabs.tabTools);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        frames = new IIcon[32];
        for (int i = 0; i < 32; i++) {
            frames[i] = register.registerIcon(String.format(Locale.ROOT, "%s:loot_compass_%02d", Tags.MOD_ID, i));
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
    public EnumRarity getRarity(ItemStack stack) {
        return EnumRarity.uncommon;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) {
            RetroLootCompass.proxy.onCompassUsed(player);
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        tooltip.add(EnumChatFormatting.GRAY + I18n.format(Tags.MOD_ID + ".tooltip.description"));
        String where = ClientTarget.describe();
        if (where != null) {
            tooltip.add(EnumChatFormatting.GOLD + where);
        }
    }

}
