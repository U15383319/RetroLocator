package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraft.block.Block;
import net.minecraft.world.chunk.Chunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Chunk.class)
public abstract class MixinChunk {

    @Shadow
    public abstract Block getBlock(int x, int y, int z);

    /**
     * Right before ExtendedBlockStorage overwrites the block id, this.getBlock(x, y, z) still holds
     * the previous block, and the method has already confirmed that the block or metadata changed.
     */
    @Inject(method = "func_150807_a",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/storage/ExtendedBlockStorage;func_150818_a(IIILnet/minecraft/block/Block;)V"))
    private void retrolocater$trackPoi(int x, int y, int z, Block block, int meta, CallbackInfoReturnable<Boolean> cir) {
        Block before = this.getBlock(x, y, z);
        PoiTracker.onBlockChanged((Chunk) (Object) this, x, y, z, before, block);
    }

}
