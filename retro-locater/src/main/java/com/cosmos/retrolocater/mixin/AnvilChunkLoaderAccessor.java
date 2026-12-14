package com.cosmos.retrolocater.mixin;

import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Set;

@Mixin(AnvilChunkLoader.class)
public interface AnvilChunkLoaderAccessor {

    @Accessor("pendingAnvilChunksCoordinates")
    Set retrolocater$getPendingChunks();

    @Accessor("syncLockObject")
    Object retrolocater$getSyncLock();

}
