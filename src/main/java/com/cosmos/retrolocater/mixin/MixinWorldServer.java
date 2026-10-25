package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.locate.StructureLocateHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * /locate (and eyes of ender, maps...) end up here. Vanilla asks the chunk generator, which only knows its
 * own structures; when it finds nothing we ask every structure source Retro Locater knows about.
 */
@Mixin(WorldServer.class)
public abstract class MixinWorldServer {

    @Inject(method = "findNearestStructure", at = @At("RETURN"), cancellable = true)
    private void retrolocater$locateModdedStructures(String structureName, BlockPos position, boolean findUnexplored, CallbackInfoReturnable<BlockPos> cir) {
        if (cir.getReturnValue() == null) {
            BlockPos found = StructureLocateHandler.locate((WorldServer) (Object) this, structureName, position, findUnexplored);
            if (found != null) {
                cir.setReturnValue(found);
            }
        }
    }

}
