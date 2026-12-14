package com.cosmos.retrolocater.mixin;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryLargeChest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(InventoryLargeChest.class)
public interface InventoryLargeChestAccessor {

    @Accessor("upperChest")
    IInventory retrolocater$getUpperChest();

    @Accessor("lowerChest")
    IInventory retrolocater$getLowerChest();

}
