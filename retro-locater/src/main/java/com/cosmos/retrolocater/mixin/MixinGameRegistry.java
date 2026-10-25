package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.record.WorldGenCapture;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(value = GameRegistry.class, remap = false)
public abstract class MixinGameRegistry {

    /**
     * Remember which mod registered each generator while the registering mod is still active.
     */
    @Inject(method = "registerWorldGenerator", at = @At("HEAD"))
    private static void retrolocater$attribute(IWorldGenerator generator, int modGenerationWeight, CallbackInfo ci) {
        WorldGenCapture.onRegister(generator);
    }

    @WrapOperation(method = "generateWorld", at = @At(value = "INVOKE", target = "Lnet/minecraftforge/fml/common/IWorldGenerator;generate(Ljava/util/Random;IILnet/minecraft/world/World;Lnet/minecraft/world/gen/IChunkGenerator;Lnet/minecraft/world/chunk/IChunkProvider;)V"))
    private static void retrolocater$capture(IWorldGenerator generator, Random random, int chunkX, int chunkZ, World world, IChunkGenerator chunkGenerator, IChunkProvider chunkProvider, Operation<Void> original) {
        WorldGenCapture.generate(generator, world, () -> original.call(generator, random, chunkX, chunkZ, world, chunkGenerator, chunkProvider));
    }

}
