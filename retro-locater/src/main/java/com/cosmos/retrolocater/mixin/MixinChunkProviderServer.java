package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.poi.PoiTracker;
import com.cosmos.retrolocater.record.StructureRecordData;
import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkProviderServer.class)
public abstract class MixinChunkProviderServer {

    @Shadow
    public WorldServer worldObj;

    @Inject(method = "populate",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/IChunkProvider;populate(Lnet/minecraft/world/chunk/IChunkProvider;II)V"))
    private void retrolocater$beginPopulate(IChunkProvider provider, int chunkX, int chunkZ, CallbackInfo ci) {
        WorldGenCapture.beginPopulate();
    }

    @Inject(method = "populate",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/chunk/Chunk;setChunkModified()V", shift = At.Shift.AFTER))
    private void retrolocater$endPopulate(IChunkProvider provider, int chunkX, int chunkZ, CallbackInfo ci) {
        WorldGenCapture.endPopulate();
        if (this.worldObj != null && !this.worldObj.isRemote) {
            StructureRecordData.get(this.worldObj).markWatched(chunkX, chunkZ);
            PoiTracker.onChunkPopulated(this.worldObj, chunkX, chunkZ);
        }
    }

}
