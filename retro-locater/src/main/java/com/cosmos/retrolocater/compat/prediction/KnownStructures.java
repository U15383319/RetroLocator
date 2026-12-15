package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.record.WorldGenCapture;
import cpw.mods.fml.common.Loader;

/**
 * Marks well-known 1.7.10 structure generators whose builds may be small or made of natural blocks
 * (stone circles, eldritch obelisks, witch huts, barrow hills, etc.) so WorldGenCapture always records them.
 */
public final class KnownStructures {

    private KnownStructures() {
    }

    public static void markLoadedMods() {
        if (Loader.isModLoaded("Thaumcraft")) {
            WorldGenCapture.markKnownStructure("Thaumcraft:WorldGenEldritchRing");
            WorldGenCapture.markKnownStructure("Thaumcraft:WorldGenHilltopStones");
            WorldGenCapture.markKnownStructure("Thaumcraft:WorldGenMound");
            WorldGenCapture.markKnownStructure("Thaumcraft:WorldGenTotem");
        }
        if (Loader.isModLoaded("witchery")) {
            WorldGenCapture.markKnownStructure("witchery:WorldGenWitchHut");
            WorldGenCapture.markKnownStructure("witchery:WorldGenStoneCircle");
            WorldGenCapture.markKnownStructure("witchery:WorldGenShack");
            WorldGenCapture.markKnownStructure("witchery:WorldGenWickerMan");
        }
        if (Loader.isModLoaded("etfuturum")) {
            WorldGenCapture.markKnownStructure("etfuturum:WorldGenFossil");
            WorldGenCapture.markKnownStructure("etfuturum:WorldGenGeode");
        }
        if (Loader.isModLoaded("chocolateQuest")) {
            WorldGenCapture.markKnownStructure("chocolateQuest:WorldGeneratorNew");
        }
        if (Loader.isModLoaded("appliedenergistics2")) {
            WorldGenCapture.markKnownStructure("appliedenergistics2:MeteoriteWorldGen");
        }
        if (Loader.isModLoaded("erebus")) {
            WorldGenCapture.markKnownStructure("erebus:WorldGenAntlionLair");
            WorldGenCapture.markKnownStructure("erebus:WorldGenAntlionMaze");
            WorldGenCapture.markKnownStructure("erebus:WorldGenDragonflyDungeon");
            WorldGenCapture.markKnownStructure("erebus:WorldGenPyramid");
            WorldGenCapture.markKnownStructure("erebus:WorldGenSpiderDungeons");
            WorldGenCapture.markKnownStructure("erebus:WorldGenSwampHut");
            WorldGenCapture.markKnownStructure("erebus:WorldGenUmbergolemHut");
            WorldGenCapture.markKnownStructure("erebus:WorldGenWaspDungeon");
        }
    }

}
