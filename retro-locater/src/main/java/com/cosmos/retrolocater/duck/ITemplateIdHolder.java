package com.cosmos.retrolocater.duck;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;

/**
 * Mixed into Template: the id the TemplateManager loaded it from.
 */
public interface ITemplateIdHolder {

    @Nullable
    ResourceLocation retrolocater$getId();

    void retrolocater$setId(ResourceLocation id);

}
