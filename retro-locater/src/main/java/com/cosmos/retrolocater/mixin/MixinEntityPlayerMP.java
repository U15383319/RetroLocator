package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.TileEntityDispenser;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityPlayerMP.class)
public abstract class MixinEntityPlayerMP {

    @Inject(method = "displayGUIChest", at = @At("HEAD"))
    private void retrolocater$onChestOpened(IInventory inventory, CallbackInfo ci) {
        EntityPlayerMP self = (EntityPlayerMP) (Object) this;
        PoiTracker.onInventoryOpened(self.worldObj, inventory);
    }

    @Inject(method = "func_146102_a", at = @At("HEAD"))
    private void retrolocater$onDispenserOpened(TileEntityDispenser dispenser, CallbackInfo ci) {
        EntityPlayerMP self = (EntityPlayerMP) (Object) this;
        PoiTracker.onInventoryOpened(self.worldObj, dispenser);
    }

}
