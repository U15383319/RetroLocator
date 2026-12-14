package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.record.WorldGenCapture;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Random;

@Mixin(value = GameRegistry.class, remap = false)
public abstract class MixinGameRegistry {

    @Inject(method = "registerWorldGenerator", at = @At("HEAD"))
    private static void retrolocater$attribute(IWorldGenerator generator, int modGenerationWeight, CallbackInfo ci) {
        WorldGenCapture.onRegister(generator);
    }

    @WrapOperation(method = "generateWorld",
            at = @At(value = "INVOKE", target = "Lcpw/mods/fml/common/IWorldGenerator;generate(Ljava/util/Random;IILnet/minecraft/world/World;Lnet/minecraft/world/chunk/IChunkProvider;Lnet/minecraft/world/chunk/IChunkProvider;)V"))
    private static void retrolocater$capture(IWorldGenerator generator, Random random, int chunkX, int chunkZ, World world,
                                             IChunkProvider chunkGenerator, IChunkProvider chunkProvider, Operation<Void> original) {
        WorldGenCapture.generate(generator, world, () -> original.call(generator, random, chunkX, chunkZ, world, chunkGenerator, chunkProvider));
    }

}
