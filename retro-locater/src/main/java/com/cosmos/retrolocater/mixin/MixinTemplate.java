package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.duck.ITemplateIdHolder;
import com.cosmos.retrolocater.record.StructureRecorder;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.template.ITemplateProcessor;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

@Mixin(Template.class)
public abstract class MixinTemplate implements ITemplateIdHolder {

    @Unique
    @Nullable
    private ResourceLocation retrolocater$id;

    @Nullable
    @Override
    public ResourceLocation retrolocater$getId() {
        return retrolocater$id;
    }

    @Override
    public void retrolocater$setId(ResourceLocation id) {
        retrolocater$id = id;
    }

    /**
     * All addBlocksToWorld overloads end up in this one.
     */
    @Inject(method = "addBlocksToWorld(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/world/gen/structure/template/ITemplateProcessor;Lnet/minecraft/world/gen/structure/template/PlacementSettings;I)V", at = @At("HEAD"))
    private void retrolocater$recordPlacement(World worldIn, BlockPos pos, @Nullable ITemplateProcessor templateProcessor, PlacementSettings placementIn, int flags, CallbackInfo ci) {
        StructureRecorder.onTemplatePlaced(worldIn, retrolocater$id, (Template) (Object) this, pos, placementIn);
    }

}
