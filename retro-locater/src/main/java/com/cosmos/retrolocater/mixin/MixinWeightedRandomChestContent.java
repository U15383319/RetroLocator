package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraft.inventory.IInventory;
import net.minecraft.tileentity.TileEntityDispenser;
import net.minecraft.util.WeightedRandomChestContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(WeightedRandomChestContent.class)
public abstract class MixinWeightedRandomChestContent {

    @Inject(method = "generateChestContents", at = @At("RETURN"))
    private static void retrolocater$trackChestLoot(Random random, WeightedRandomChestContent[] items, IInventory inventory, int max, CallbackInfo ci) {
        PoiTracker.onLootGenerated(inventory);
    }

    @Inject(method = "generateDispenserContents", at = @At("RETURN"))
    private static void retrolocater$trackDispenserLoot(Random random, WeightedRandomChestContent[] items, TileEntityDispenser dispenser, int max, CallbackInfo ci) {
        PoiTracker.onLootGenerated(dispenser);
    }

}
