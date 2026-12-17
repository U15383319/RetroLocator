package com.cosmos.retrolocater;

import com.cosmos.retrolocater.command.CommandRetroLocate;
import com.cosmos.retrolocater.compat.AstralSorceryCompat;
import com.cosmos.retrolocater.compat.BattleTowersCompat;
import com.cosmos.retrolocater.compat.ChocolateQuestCompat;
import com.cosmos.retrolocater.compat.IceAndFireRotNCompat;
import com.cosmos.retrolocater.compat.LycanitesDungeonCompat;
import com.cosmos.retrolocater.compat.RaidsOutpostCompat;
import com.cosmos.retrolocater.compat.RecurrentComplexCompat;
import com.cosmos.retrolocater.compat.VillageComponentSource;
import com.cosmos.retrolocater.compat.WizardryCompat;
import com.cosmos.retrolocater.compat.prediction.AoAStructurePrediction;
import com.cosmos.retrolocater.compat.prediction.AurorianDungeonPrediction;
import com.cosmos.retrolocater.compat.prediction.DoomlikePrediction;
import com.cosmos.retrolocater.compat.prediction.IceAndFireLegacyPrediction;
import com.cosmos.retrolocater.compat.prediction.IceAndFirePrediction;
import com.cosmos.retrolocater.compat.prediction.IceAndFireRLCraftPrediction;
import com.cosmos.retrolocater.compat.prediction.KnownStructures;
import com.cosmos.retrolocater.compat.prediction.MowziesMobsPrediction;
import com.cosmos.retrolocater.compat.prediction.PillagerOutpostPrediction;
import com.cosmos.retrolocater.compat.prediction.PredictionConfirmer;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.compat.prediction.QuarkPrediction;
import com.cosmos.retrolocater.compat.prediction.RoguelikeDungeonPrediction;
import com.cosmos.retrolocater.compat.prediction.RoguelikeFnarPrediction;
import com.cosmos.retrolocater.compat.prediction.ShipwreckPrediction;
import com.cosmos.retrolocater.compat.prediction.TrialChamberPrediction;
import com.cosmos.retrolocater.compat.prediction.UndeadRisingPrediction;
import com.cosmos.retrolocater.compat.prediction.TinkersIslandPrediction;
import com.cosmos.retrolocater.compat.prediction.WizardryPrediction;
import com.cosmos.retrolocater.locate.BiomeHomes;
import com.cosmos.retrolocater.locate.MapGenReplay;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.poi.PoiTracker;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, acceptableRemoteVersions = "*")
public class RetroLocater {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        BiomeHomes.initConfigDir(event.getModConfigurationDirectory());
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(PredictionConfirmer.class);
        MinecraftForge.EVENT_BUS.register(PoiTracker.class);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        RecurrentComplexCompat.init();
        LycanitesDungeonCompat.init();
        WizardryCompat.init();
        BattleTowersCompat.init();
        RaidsOutpostCompat.init();
        IceAndFireRotNCompat.init();
        AstralSorceryCompat.init();
        VillageComponentSource.init();
        ChocolateQuestCompat.init();
        KnownStructures.markLoadedMods();
        if (RetroLocaterConfig.compat.predictStructures) {
            if (Loader.isModLoaded("tconstruct")) {
                TinkersIslandPrediction.register();
            }
            // The RotN edition's rewritten generator matches none of the predicted versions; its own records are read instead
            if (Loader.isModLoaded("iceandfire") && !IceAndFireRotNCompat.isPresent()) {
                if (IceAndFireRLCraftPrediction.isPresent()) {
                    IceAndFireRLCraftPrediction.register();
                } else if (IceAndFireLegacyPrediction.isPresent()) {
                    IceAndFireLegacyPrediction.register();
                } else {
                    IceAndFirePrediction.register();
                }
            }
            if (Loader.isModLoaded("quark")) {
                QuarkPrediction.register();
            }
            if (Loader.isModLoaded("mowziesmobs")) {
                MowziesMobsPrediction.register();
            }
            if (Loader.isModLoaded("dldungeonsjbg")) {
                DoomlikePrediction.register();
            }
            if (Loader.isModLoaded("ebwizardry")) {
                WizardryPrediction.register();
            }
            if (Loader.isModLoaded("theaurorian")) {
                AurorianDungeonPrediction.register();
            }
            if (Loader.isModLoaded("aoa3")) {
                AoAStructurePrediction.register();
            }
            if (Loader.isModLoaded("deeperdepths")) {
                TrialChamberPrediction.register();
            }
            if (Loader.isModLoaded("raids")) {
                PillagerOutpostPrediction.register();
            }
            if (Loader.isModLoaded("oe")) {
                ShipwreckPrediction.register();
            }
            if (Loader.isModLoaded("mod_lavacow")) {
                UndeadRisingPrediction.register();
            }
            if (Loader.isModLoaded("roguelike")) {
                if (RoguelikeFnarPrediction.isPresent()) {
                    RoguelikeFnarPrediction.register();
                } else {
                    RoguelikeDungeonPrediction.register();
                }
            }
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        BiomeHomes.reloadOverrides();
        event.registerServerCommand(new CommandRetroLocate());
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        // MapGenStructure instances belong to the save that was just closed
        MapGenStructureTracker.clear();
        MapGenReplay.clear();
        RecurrentComplexCompat.clearCaches();
        VillageComponentSource.clearCaches();
        ChocolateQuestCompat.clearCaches();
        Predictions.clearCaches();
        PredictionConfirmer.clear();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.getModID())) {
            ConfigManager.sync(Tags.MOD_ID, Config.Type.INSTANCE);
            RetroLocaterConfig.invalidateCaches();
            BiomeHomes.reloadOverrides();
        }
    }

}
