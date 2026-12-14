package com.cosmos.retrolocater.mixin;

import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStructure;
import net.minecraft.world.gen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Map;

@Mixin(MapGenStructure.class)
public interface MapGenStructureAccessor {

    @Accessor("structureMap")
    Map retrolocater$getStructureMap();

    @Invoker("canSpawnStructureAtCoords")
    boolean retrolocater$canSpawnStructureAtCoords(int chunkX, int chunkZ);

    @Invoker("getStructureStart")
    StructureStart retrolocater$getStructureStart(int chunkX, int chunkZ);

    @Invoker("func_143027_a")
    void retrolocater$initializeStructureData(World world);

    @Invoker("getCoordList")
    List retrolocater$getCoordList();

}
