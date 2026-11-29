package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.MapGenBase;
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

    /**
     * When the search skips previously found positions, replay vanilla's grid-spacing scan while filtering out
     * excluded candidates, keeping its O(rings^2) speed even for distant structures such as woodland mansions.
     */
    @Inject(method = "findNearestStructurePosBySpacing", at = @At("HEAD"), cancellable = true)
    private static void retrolocater$findNearestExcluding(World worldIn, MapGenStructure structureType, BlockPos startPos, int distanceStep, int stepOffset,
                                                          int randomSeedZ, boolean addExtraRandomness, int maxAttempts, boolean findUnexplored,
                                                          CallbackInfoReturnable<BlockPos> cir) {
        if (!SearchPolicy.hasExclusion()) {
            return;
        }
        int originChunkX = startPos.getX() >> 4;
        int originChunkZ = startPos.getZ() >> 4;
        Random random = new Random();
        MapGenStructureAccessor accessor = (MapGenStructureAccessor) structureType;
        BlockPos best = null;
        long bestDistance = Long.MAX_VALUE;
        for (int ring = 0; ring <= maxAttempts; ++ring) {
            for (int dx = -ring; dx <= ring; ++dx) {
                boolean onXEdge = dx == -ring || dx == ring;
                for (int dz = -ring; dz <= ring; ++dz) {
                    boolean onZEdge = dz == -ring || dz == ring;
                    if (onXEdge || onZEdge) {
                        int cellX = originChunkX + distanceStep * dx;
                        int cellZ = originChunkZ + distanceStep * dz;
                        if (cellX < 0) {
                            cellX -= distanceStep - 1;
                        }
                        if (cellZ < 0) {
                            cellZ -= distanceStep - 1;
                        }
                        int regionX = cellX / distanceStep;
                        int regionZ = cellZ / distanceStep;
                        Random cellRandom = worldIn.setRandomSeed(regionX, regionZ, randomSeedZ);
                        int chunkX = regionX * distanceStep;
                        int chunkZ = regionZ * distanceStep;
                        if (addExtraRandomness) {
                            chunkX += (cellRandom.nextInt(distanceStep - stepOffset) + cellRandom.nextInt(distanceStep - stepOffset)) / 2;
                            chunkZ += (cellRandom.nextInt(distanceStep - stepOffset) + cellRandom.nextInt(distanceStep - stepOffset)) / 2;
                        } else {
                            chunkX += cellRandom.nextInt(distanceStep - stepOffset);
                            chunkZ += cellRandom.nextInt(distanceStep - stepOffset);
                        }
                        MapGenBase.setupChunkSeed(worldIn.getSeed(), random, chunkX, chunkZ);
                        random.nextInt();
                        if (accessor.retrolocater$canSpawnStructureAtCoords(chunkX, chunkZ)
                                && (!findUnexplored || !worldIn.isChunkGeneratedAt(chunkX, chunkZ))) {
                            BlockPos candidate = new BlockPos((chunkX << 4) + 8, 64, (chunkZ << 4) + 8);
                            if (!SearchPolicy.isExcluded(candidate)) {
                                long distX = candidate.getX() - startPos.getX();
                                long distZ = candidate.getZ() - startPos.getZ();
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
