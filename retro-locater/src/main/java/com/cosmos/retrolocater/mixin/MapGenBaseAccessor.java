package com.cosmos.retrolocater.mixin;

import net.minecraft.world.World;
import net.minecraft.world.gen.MapGenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Random;

@Mixin(MapGenBase.class)
public interface MapGenBaseAccessor {

    @Accessor("rand")
    Random retrolocater$getRand();

    @Accessor("worldObj")
    World retrolocater$getWorld();

    @Accessor("worldObj")
    void retrolocater$setWorld(World world);

}
