package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.SearchPolicy;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenNetherBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets vanilla nether fortresses skip previously found positions cleanly.
 */
@Mixin(MapGenNetherBridge.class)
public abstract class MixinMapGenNetherBridge {

    @Shadow
    protected abstract boolean canSpawnStructureAtCoords(int chunkX, int chunkZ);

    @Inject(method = "getNearestStructurePos", at = @At("HEAD"), cancellable = true)
    private void retrolocater$findNearestExcluding(World worldIn, BlockPos pos, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        if (!SearchPolicy.hasExclusion()) {
            return;
        }
        int originChunkX = pos.getX() >> 4;
        int originChunkZ = pos.getZ() >> 4;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= 1000; ++ring) {
            for (int dx = -ring; dx <= ring; ++dx) {
                boolean onXEdge = dx == -ring || dx == ring;
                for (int dz = -ring; dz <= ring; ++dz) {
                    boolean onZEdge = dz == -ring || dz == ring;
                    if (onXEdge || onZEdge) {
                        int chunkX = originChunkX + dx;
                        int chunkZ = originChunkZ + dz;
                        if (this.canSpawnStructureAtCoords(chunkX, chunkZ)
                                && (!findUnexplored || !worldIn.isChunkGeneratedAt(chunkX, chunkZ))) {
                            BlockPos candidate = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                            if (!SearchPolicy.isExcluded(candidate)) {
                                long distX = candidate.getX() - pos.getX();
                                long distZ = candidate.getZ() - pos.getZ();
                                long distSq = distX * distX + distZ * distZ;
                                if (distSq < bestDistance) {
                                    bestDistance = distSq;
                                    best = candidate;
                                }
                            }
                        }
                    }
                }
            }
            if (best != null) {
                cir.setReturnValue(best);
                return;
            }
        }
        cir.setReturnValue(null);
    }

}
