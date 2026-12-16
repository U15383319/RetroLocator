package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.record.WorldGenCapture;
import net.minecraftforge.fml.common.Loader;

/**
 * Generators of supported mods that only ever place one structure, recorded in full whatever their density (see
 * {@link WorldGenCapture#markKnownStructure}). Marked whenever the mod is loaded, so their structures are still
 * found once generated when a version can't be predicted or predictions are switched off. Ids of every supported
 * version are listed; ids a version doesn't have are never seen.
 */
public final class KnownStructures {

    private static final String[][] BY_MOD = {
            {"tconstruct", "SlimeIslandGenerator", "MagmaSlimeIslandGenerator"},
            {"iceandfire", "WorldGenGorgonTemple", "WorldGenSirenIsland", "WorldGenCyclopsCave", "MapGenPixieVillage", "WorldGenMyrmexHive",
                    "WorldGenMausoleum", "WorldGenHydraCave", "WorldGenFireDragonCave", "WorldGenIceDragonCave", "WorldGenLightningDragonCave",
                    // 1.9.1 names its roost generators in the plural, the RLCraft edition in the singular
                    "WorldGenFireDragonRoosts", "WorldGenIceDragonRoosts", "WorldGenFireDragonRoost", "WorldGenIceDragonRoost",
                    "WorldGenLightningDragonRoost",
                    // The RotN edition: lightning roosts in the plural too, and dread ruins
                    "WorldGenLightningDragonRoosts", "WorldGenDreadRuin"},
            {"quark", "PirateShipGenerator", "archaeologist_house", "NetherFossilGenerator", "UndergroundBiomes"},
            {"mowziesmobs", "MowzieWorldGenerator", "ServerEventHandler"},
            // Roguelike Dungeons 1.8.0, and Fnar's Edition
            {"roguelike", "DungeonGenerator", "DungeonGenerator1_12"},
            // Doomlike Dungeons builds each dungeon a chunk at a time from this generator
            {"dldungeonsjbg", "GenerationHandler"},
            {"ebwizardry", "WorldGenWizardTower", "WorldGenObelisk", "WorldGenShrine", "WorldGenLibraryRuins", "WorldGenUndergroundLibraryRuins"},
            // Small ones too: the hunter camp is a tent and a campfire, the locust shrine a few dozen blocks
            {"vampirism", "WorldGenVampireDungeon", "WorldGenHunterCamp"},
            {"erebus", "WorldGenAntlionDungeon", "WorldGenAntlionLair", "WorldGenDragonflyDungeon", "WorldGenLocustShrine", "WorldGenSpiderDungeons",
                    "WorldGenWaspDungeon"},
            {"thaumcraft", "WorldGenMound"},
            {"defiledlands", "WorldGenConjuringAltar", "WorldGenDungeonsDefiled"},
            {"theaurorian", "RuinsWorldGenerator", "GraveyardWorldGenerator", "MoonTempleWorldGenerator", "UmbraTowerWorldGenerator",
                    "DarkstoneDungeonWorldGenerator", "RunestoneTowerWorldGenerator",
                    // The same generators in the May 2021 release (MC Eternal)
                    "TAWorldGenerator_Ruins", "TAWorldGenerator_Graveyard", "TAWorldGenerator_MoonTemple", "TAWorldGenerator_UmbraTower",
                    "TAWorldGenerator_DarkstoneDungeon", "TAWorldGenerator_Runestone_Tower"},
            {"deeperdepths", "WorldGenTrialChambers", "WorldGenAncientCities"},
            {"raids", "WorldGenOutpost"},
            {"oe", "GeneratorShipwreck"},
            {"suikecherry", "OceanRuinsGen", "TrailRuinsGen", "DesertWellGen", "DesertPyramidTreasureRoomGen"},
            {"nb", "WorldGenBastion", "WorldGenRuinedPortals", "WorldGenRuinedPortalsGiant", "WorldGenNetherPortal"},
            {"fd", "ModLushCaveGen"},
            // A small cemetery is a few graves, under the block count structures need
            {"mod_lavacow", "WorldGenCemeterySmall"},
    };

    private KnownStructures() {
    }

    public static void markLoadedMods() {
        for (String[] mod : BY_MOD) {
            if (Loader.isModLoaded(mod[0])) {
                for (int i = 1; i < mod.length; i++) {
                    WorldGenCapture.markKnownStructure(mod[0] + ":" + mod[i]);
                }
            }
        }
    }

}
