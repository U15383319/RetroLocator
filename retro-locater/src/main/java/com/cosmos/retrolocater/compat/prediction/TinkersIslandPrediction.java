package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

import java.lang.reflect.Method;

/**
 * Tinkers' Construct (1.7.10) floating slime islands (tconstruct.world.gen.SlimeIslandGen).
 * Per chunk, SlimeIslandGen receives Forge's chunk random and rolls random.nextInt(PHConstruct.islandRarity) == 0.
 * Dimension eligibility comes from DimensionBlacklist.isDimInBlacklist(dim) (which despite its name returns true
 * for allowed dimensions in 1.7.10 TConstruct).
 */
public final class TinkersIslandPrediction implements ChunkPredictor {

    public static final String ID = "TConstruct:SlimeIslandGen";

    private final Reflect phConstruct;
    private final Method isDimAllowed;
    private volatile int rarity;
    private volatile boolean genFlat;
    private volatile long settingsTime;

    private TinkersIslandPrediction() throws ReflectiveOperationException {
        phConstruct = Reflect.statics("tconstruct.util.config.PHConstruct");
        Class<?> blacklist = Class.forName("tconstruct.util.config.DimensionBlacklist");
        isDimAllowed = blacklist.getMethod("isDimInBlacklist", int.class);
        refreshSettings();
    }

    public static void register() {
        try {
            TinkersIslandPrediction predictor = new TinkersIslandPrediction();
            Predictions.define(ID)
                    .matchDistance(40)
                    .reliability(Reliability.EXACT)
                    .testedWith("TConstruct", "1.7.10-1.8.8.build988")
                    .logic("5c07121017d335d5", "tconstruct.world.gen.SlimeIslandGen#generate")
                    .possibleIn(predictor::canGenerateIn)
                    .register(predictor);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Tinkers' Construct", e);
        }
    }

    private void refreshSettings() throws ReflectiveOperationException {
        rarity = phConstruct.integer("islandRarity");
        genFlat = phConstruct.bool("genIslandsFlat");
        settingsTime = System.currentTimeMillis();
    }

    private void ensureFreshSettings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                refreshSettings();
            } catch (ReflectiveOperationException ignored) {
            }
        }
    }

    private boolean canGenerateIn(WorldServer world) {
        ensureFreshSettings();
        if (rarity <= 0) {
            return false;
        }
        if (world.provider.terrainType == WorldType.FLAT && !genFlat) {
            return false;
        }
        try {
            return (Boolean) isDimAllowed.invoke(null, world.provider.dimensionId);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        if (!canGenerateIn(world)) {
            return Prediction.NONE;
        }
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        if (random.nextInt(rarity) != 0) {
            return Prediction.NONE;
        }
        // SlimeIslandGen builds an ellipse starting at (chunkX * 16, chunkZ * 16) with xRange/zRange in [20..32]
        return Prediction.at(new BlockPos(chunkX * 16 + 13, 130, chunkZ * 16 + 13));
    }

}
