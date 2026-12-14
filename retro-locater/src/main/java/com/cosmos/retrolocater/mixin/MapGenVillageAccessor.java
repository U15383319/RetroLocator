package com.cosmos.retrolocater.mixin;

import net.minecraft.world.gen.structure.MapGenVillage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MapGenVillage.class)
public interface MapGenVillageAccessor {

    @Accessor("field_82665_g")
    int retrolocater$getDistance();

    @Accessor("field_82666_h")
    int retrolocater$getMinDistance();

}
