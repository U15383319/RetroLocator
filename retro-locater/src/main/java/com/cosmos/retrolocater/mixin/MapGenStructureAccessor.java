package com.cosmos.retrolocater.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * What it takes to work out a structure's layout in a chunk that hasn't generated, the way MapGenStructure would
 */
@Mixin(MapGenStructure.class)
public interface MapGenStructureAccessor {

    @Accessor("structureMap")
    Long2ObjectMap<StructureStart> retrolocater$getStructureMap();

    @Invoker("initializeStructureData")
    void retrolocater$initializeStructureData(World world);

    @Invoker("canSpawnStructureAtCoords")
    boolean retrolocater$canSpawnStructureAtCoords(int chunkX, int chunkZ);

    @Invoker("getStructureStart")
    StructureStart retrolocater$getStructureStart(int chunkX, int chunkZ);

}
