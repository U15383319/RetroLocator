package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.locate.SearchPolicy;
import com.cosmos.retrolocater.locate.StructureLocateHandler;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * /locate (and eyes of ender, maps...) end up here. Vanilla asks the chunk generator, which only knows its
 * own structures; when it finds nothing we ask every structure source Retro Locator Almanac knows about.
 */
@Mixin(WorldServer.class)
public abstract class MixinWorldServer {

    @Inject(method = "findNearestStructure", at = @At("HEAD"))
    private void retrolocater$bindStructureGenerators(String structureName, BlockPos position, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        try {
            MapGenStructureTracker.bindWorld((WorldServer) (Object) this);
        } catch (Exception e) {
            RetroLocater.LOGGER.debug("Could not prepare structure generators", e);
        }
    }

    /**
     * A modded structure whose generation Retro Locator Almanac replays is answered before vanilla asks the chunk generator,
     * which would only pass on the structure's own, possibly wrong, answer (see MapGenReplay). So is every structure
     * when the search only wants exact positions where they already generated: vanilla's answer may be anywhere.
     */
    @Inject(method = "findNearestStructure", at = @At(value = "HEAD"), cancellable = true)
    private void retrolocater$replayModdedStructures(String structureName, BlockPos position, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        if (structureName == null || structureName.trim().isEmpty()) {
            return;
        }
        try {
            WorldServer world = (WorldServer) (Object) this;
            if (SearchPolicy.exactOnlyGenerated()) {
                cir.setReturnValue(StructureLocateHandler.locate(world, structureName, position, findUnexplored));
            } else if (MapGenStructureTracker.replaysQuery(world, StructureQuery.parse(structureName))) {
                BlockPos found = StructureLocateHandler.locate(world, structureName, position, findUnexplored);
                if (found != null) {
                    cir.setReturnValue(found);
                }
            }
        } catch (Exception e) {
            RetroLocater.LOGGER.warn("Could not locate {}", structureName, e);
        }
    }

    @Inject(method = "findNearestStructure", at = @At("RETURN"), cancellable = true)
    private void retrolocater$locateModdedStructures(String structureName, BlockPos position, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos vanilla = cir.getReturnValue();
        if (vanilla != null && SearchPolicy.isExcluded(vanilla)) {
            cir.setReturnValue(null);
            vanilla = null;
        }
        if (vanilla == null) {
            BlockPos found = StructureLocateHandler.locate((WorldServer) (Object) this, structureName, position, findUnexplored);
            if (found != null) {
                cir.setReturnValue(found);
            }
        }
    }

}
