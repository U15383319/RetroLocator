package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Random;

@Mixin(MapGenStructure.class)
public abstract class MixinMapGenStructure {

    /**
     * Knowing every instance lets us find structure generators again after a restart, before they generate anything.
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void retrolocater$register(CallbackInfo ci) {
        MapGenStructureTracker.onCreated((MapGenStructure) (Object) this);
    }

    /**
     * Every MapGenStructure has to call generateStructure to place its blocks, which tells us which
     * structure generators are active in which dimension.
     */
    @Inject(method = "generateStructure", at = @At("HEAD"))
    private void retrolocater$track(World worldIn, Random randomIn, ChunkPos chunkCoord, CallbackInfoReturnable<Boolean> cir) {
        MapGenStructureTracker.track(worldIn, (MapGenStructure) (Object) this);
        WorldGenCapture.beginMapGen();
    }

    @Inject(method = "generateStructure", at = @At("RETURN"))
    private void retrolocater$endCapture(World worldIn, Random randomIn, ChunkPos chunkCoord, CallbackInfoReturnable<Boolean> cir) {
        WorldGenCapture.endMapGen();
    }

}
