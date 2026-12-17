package com.cosmos.retrolocater;

import com.cosmos.retrolocater.command.CommandLocate;
import com.cosmos.retrolocater.command.CommandRetroLocate;
import com.cosmos.retrolocater.compat.AE2MeteoriteCompat;
import com.cosmos.retrolocater.compat.AncientWarfareCompat;
import com.cosmos.retrolocater.compat.BattleTowersCompat;
import com.cosmos.retrolocater.compat.EtFuturumCompat;
import com.cosmos.retrolocater.compat.GalacticraftCompat;
import com.cosmos.retrolocater.compat.RecurrentComplexCompat;
import com.cosmos.retrolocater.compat.RuinsCompat;
import com.cosmos.retrolocater.compat.TwilightForestCompat;
import com.cosmos.retrolocater.compat.VillageComponentSource;
import com.cosmos.retrolocater.compat.prediction.AE2MeteoritePrediction;
import com.cosmos.retrolocater.compat.prediction.DoomlikePrediction;
import com.cosmos.retrolocater.compat.prediction.KnownStructures;
import com.cosmos.retrolocater.compat.prediction.PredictionConfirmer;
import com.cosmos.retrolocater.compat.prediction.Predictions;
import com.cosmos.retrolocater.compat.prediction.RoguelikeDungeonPrediction;
import com.cosmos.retrolocater.compat.prediction.TinkersIslandPrediction;
import com.cosmos.retrolocater.locate.BiomeHomes;
import com.cosmos.retrolocater.locate.MapGenReplay;
import com.cosmos.retrolocater.locate.MapGenStructureTracker;
import com.cosmos.retrolocater.poi.PoiTracker;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.common.MinecraftForge;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Tags.MOD_ID, name = Tags.MOD_NAME, version = Tags.VERSION, acceptableRemoteVersions = "*",
        guiFactory = "com.cosmos.retrolocater.client.RetroLocaterGuiFactory")
public class RetroLocater {

    public static final Logger LOGGER = LogManager.getLogger(Tags.MOD_NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        RetroLocaterConfig.load(event.getSuggestedConfigurationFile());
        BiomeHomes.initConfigDir(event.getModConfigurationDirectory());
        FMLCommonHandler.instance().bus().register(this);
        FMLCommonHandler.instance().bus().register(PredictionConfirmer.INSTANCE);
        MinecraftForge.EVENT_BUS.register(PoiTracker.INSTANCE);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        TwilightForestCompat.init();
        BattleTowersCompat.init();
        RuinsCompat.init();
        AncientWarfareCompat.init();
        RecurrentComplexCompat.init();
        AE2MeteoriteCompat.init();
        EtFuturumCompat.init();
        GalacticraftCompat.init();
        VillageComponentSource.init();
        KnownStructures.markLoadedMods();
        if (RetroLocaterConfig.compat.predictStructures) {
            if (Loader.isModLoaded("TConstruct")) {
                TinkersIslandPrediction.register();
            }
            if (Loader.isModLoaded("Roguelike") || Loader.isModLoaded("roguelike")) {
                RoguelikeDungeonPrediction.register();
            }
            if (Loader.isModLoaded("dldungeonsjdg") || Loader.isModLoaded("dldungeonsjbg")) {
                DoomlikePrediction.register();
            }
            if (Loader.isModLoaded("appliedenergistics2")) {
                AE2MeteoritePrediction.register();
            }
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        BiomeHomes.reloadOverrides();
        event.registerServerCommand(new CommandLocate());
        event.registerServerCommand(new CommandRetroLocate());
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        MapGenStructureTracker.clear();
        MapGenReplay.clear();
        VillageComponentSource.clearCaches();
        Predictions.clearCaches();
        PredictionConfirmer.clear();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (Tags.MOD_ID.equals(event.modID)) {
            RetroLocaterConfig.sync();
            BiomeHomes.reloadOverrides();
        }
    }

}
