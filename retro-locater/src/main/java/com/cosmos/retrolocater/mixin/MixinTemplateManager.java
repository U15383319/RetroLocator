package com.cosmos.retrolocater.mixin;

import com.cosmos.retrolocater.duck.ITemplateIdHolder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraft.world.gen.structure.template.TemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

/**
 * Templates don't know their own name, so tag them when the manager hands them out.
 */
@Mixin(TemplateManager.class)
public abstract class MixinTemplateManager {

    @Inject(method = "get", at = @At("RETURN"))
    private void retrolocater$tagTemplate(@Nullable MinecraftServer server, ResourceLocation templatePath, CallbackInfoReturnable<Template> cir) {
        Template template = cir.getReturnValue();
        if (template != null) {
            ITemplateIdHolder holder = (ITemplateIdHolder) template;
            if (holder.retrolocater$getId() == null) {
                holder.retrolocater$setId(templatePath);
            }
        }
    }

}
