package com.cosmos.retrolocater.mixin;

import net.minecraft.entity.player.EntityPlayerMP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The client's language setting, for messages that can't rely on the client having this mod's translations
 */
@Mixin(EntityPlayerMP.class)
public interface EntityPlayerMPAccessor {

    @Accessor("language")
    String retrolocater$getLanguage();

}
