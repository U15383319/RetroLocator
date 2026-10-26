package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the span where a chunk is populated (chunk generator decoration, structures and IWorldGenerators).
 */
@Mixin(Chunk.class)
public abstract class MixinChunk {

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
