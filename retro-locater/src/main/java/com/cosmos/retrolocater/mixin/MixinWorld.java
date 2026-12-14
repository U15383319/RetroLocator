package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.block.Block;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(World.class)
public abstract class MixinWorld {

    @Inject(method = "setBlock(IIILnet/minecraft/block/Block;II)Z", at = @At("HEAD"))
    private void retrolocater$captureWorldGen(int x, int y, int z, Block block, int meta, int flags, CallbackInfoReturnable<Boolean> cir) {
        WorldGenCapture.onSetBlock((World) (Object) this, x, y, z, block, meta);
    }

}
