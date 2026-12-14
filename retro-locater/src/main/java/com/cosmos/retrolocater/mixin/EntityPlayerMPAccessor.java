package com.cosmos.retrolocater.mixin;

import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(EntityPlayerMP.class)
public interface EntityPlayerMPAccessor {

    @Accessor("translator")
    String retrolocater$getTranslator();

}
