package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks the span where a chunk is populated (chunk generator decoration, structures and IWorldGenerators), and
 * tells /locate poi about block changes.
 */
@Mixin(Chunk.class)
public abstract class MixinChunk {

    /**
     * Every block change goes through here, and it returns what the block was (null if nothing changed)
     */
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void retrolocater$trackPoi(BlockPos pos, IBlockState state, CallbackInfoReturnable<IBlockState> cir) {
        PoiTracker.onBlockChanged((Chunk) (Object) this, pos, state, cir.getReturnValue());
    }

    @Inject(method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V", at = @At("HEAD"))
    private void retrolocater$beginPopulate(IChunkGenerator generator, CallbackInfo ci) {
        WorldGenCapture.beginPopulate();
    }

    @Inject(method = "populate(Lnet/minecraft/world/gen/IChunkGenerator;)V", at = @At("RETURN"))
    private void retrolocater$endPopulate(IChunkGenerator generator, CallbackInfo ci) {
        WorldGenCapture.endPopulate();
        Chunk chunk = (Chunk) (Object) this;
        if (!chunk.getWorld().isRemote) {
            StructureRecordData.get(chunk.getWorld()).markWatched(chunk.x, chunk.z);
        }
    }

}
