package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.SearchPolicy;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStronghold;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets vanilla strongholds skip previously found positions across all 128 rings without a search-radius cap.
 */
@Mixin(MapGenStronghold.class)
public abstract class MixinMapGenStronghold {

    @Shadow
    private boolean ranBiomeCheck;

    @Shadow
    private ChunkPos[] structureCoords;

    @Shadow
    private void generatePositions() {
    }

    @Inject(method = "getNearestStructurePos", at = @At("HEAD"), cancellable = true)
    private void retrolocater$findNearestExcluding(World worldIn, BlockPos pos, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        if (!SearchPolicy.hasExclusion()) {
            return;
        }
        if (!this.ranBiomeCheck) {
            this.generatePositions();
            this.ranBiomeCheck = true;
        }
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (ChunkPos chunkPos : this.structureCoords) {
            if (chunkPos == null) {
                continue;
            }
            BlockPos candidate = new BlockPos((chunkPos.x << 4) + 8, 32, (chunkPos.z << 4) + 8);
            if (SearchPolicy.isExcluded(candidate)) {
                continue;
            }
            long dx = candidate.getX() - pos.getX();
            long dz = candidate.getZ() - pos.getZ();
            long distSq = dx * dx + dz * dz;
            if (distSq < bestDistance) {
                bestDistance = distSq;
                best = candidate;
            }
        }
        cir.setReturnValue(best);
    }

}
