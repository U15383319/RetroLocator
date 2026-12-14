package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.record.WorldGenCapture;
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

    @Inject(method = "<init>", at = @At("RETURN"))
    private void retrolocater$register(CallbackInfo ci) {
        MapGenStructureTracker.onCreated((MapGenStructure) (Object) this);
    }

    @Inject(method = "generateStructuresInChunk", at = @At("HEAD"))
    private void retrolocater$track(World world, Random random, int chunkX, int chunkZ, CallbackInfoReturnable<Boolean> cir) {
        MapGenStructureTracker.track(world, (MapGenStructure) (Object) this);
        WorldGenCapture.beginMapGen();
    }

    @Inject(method = "generateStructuresInChunk", at = @At("RETURN"))
    private void retrolocater$endCapture(World world, Random random, int chunkX, int chunkZ, CallbackInfoReturnable<Boolean> cir) {
        WorldGenCapture.endMapGen();
    }

}
