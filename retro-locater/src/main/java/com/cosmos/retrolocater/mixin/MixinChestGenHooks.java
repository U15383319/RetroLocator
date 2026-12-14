package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraft.util.WeightedRandomChestContent;
import net.minecraftforge.common.ChestGenHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

@Mixin(value = ChestGenHooks.class, remap = false)
public abstract class MixinChestGenHooks {

    @Shadow
    private String category;

    @Inject(method = "getItems(Ljava/util/Random;)[Lnet/minecraft/util/WeightedRandomChestContent;", at = @At("HEAD"))
    private void retrolocater$noteCategory(Random rnd, CallbackInfoReturnable<WeightedRandomChestContent[]> cir) {
        PoiTracker.noteActiveLootCategory(this.category);
    }

}
