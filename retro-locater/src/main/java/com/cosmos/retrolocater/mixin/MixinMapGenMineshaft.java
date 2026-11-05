package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.MapGenReplay;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.locate.SearchPolicy;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla's mineshaft search seeds its random as (x ^ z) ^ seed, but generation seeds it as MapGenBase#generate
 * does, so /locate Mineshaft points at chunks without one. Replays generation instead (also for subclasses that
 * keep this search, such as YUNG's Better Mineshafts).
 */
@Mixin(MapGenMineshaft.class)
public abstract class MixinMapGenMineshaft {

    @Inject(method = "getNearestStructurePos", at = @At("HEAD"), cancellable = true)
    private void retrolocater$replay(World worldIn, BlockPos pos, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        MapGenStructure self = (MapGenStructure) (Object) this;
        if (MapGenReplay.canReplay(self)) {
            cir.setReturnValue(MapGenReplay.nearest(self, worldIn, pos, findUnexplored, SearchPolicy.exactOnlyGenerated(), MapGenStructureTracker.replayRadius()));
        }
    }

}
