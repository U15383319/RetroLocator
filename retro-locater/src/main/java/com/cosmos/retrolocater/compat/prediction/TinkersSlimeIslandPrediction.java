package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

/**
 * Tinkers' Construct slime islands (SlimeIslandGenerator, overworld). Per chunk the generator draws a seed from
 * Forge's chunk random, then rolls 1 in slimeIslandsRate; the island's x and z come from that seed alone. Only its
 * height depends on terrain, so the horizontal position is exact. Neighbouring chunks only delay the island.
 */
public final class TinkersSlimeIslandPrediction implements ChunkPredictor {

    public static final String ID = "tconstruct:SlimeIslandGenerator";

    private final Reflect config;
    private volatile Settings settings;
    private volatile long settingsTime;

    private TinkersSlimeIslandPrediction() throws ReflectiveOperationException {
        config = Reflect.statics("slimeknights.tconstruct.common.config.Config");
        settings = new Settings(config);
        settingsTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            Predictions.register(ID, new TinkersSlimeIslandPrediction());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            Predictions.warnUnsupported("Tinkers' Construct", e);
        }
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        Settings settings = settings();
        // Conditions of SlimeIslandGenerator#generate, in order
        if (!settings.enabled || world.getWorldType() == WorldType.FLAT && !settings.inSuperflat
                || !(settings.onlySurfaceWorlds || world.provider.isSurfaceWorld()) || settings.isBlacklisted(world.provider.getDimension())
                || settings.rate <= 0) {
            return Prediction.NONE;
        }
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        long islandSeed = random.nextLong();
        if (random.nextInt(settings.rate) > 0) {
            return Prediction.NONE;
        }
        // SlimeIslandGenerator#generateIslandInChunk: the island type, then its position
        ReplayRandom island = new ReplayRandom(islandSeed);
        island.nextInt(10);
        int x = chunkX * 16 + 4 + island.nextInt(8);
        int z = chunkZ * 16 + 4 + island.nextInt(8);
        return Prediction.at(new BlockPos(x, 0, z));
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(config);
            } catch (ReflectiveOperationException e) {
                // Keep the last settings that could be read
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    private static final class Settings {

        final boolean enabled;
        final boolean inSuperflat;
        final boolean onlySurfaceWorlds;
        final int rate;
        final int[] blacklist;

        Settings(Reflect config) throws ReflectiveOperationException {
            enabled = config.bool("genSlimeIslands");
            inSuperflat = config.bool("genIslandsInSuperflat");
            onlySurfaceWorlds = config.bool("slimeIslandsOnlyGenerateInSurfaceWorlds");
            rate = config.integer("slimeIslandsRate");
            blacklist = config.ints("slimeIslandBlacklist");
        }

        boolean isBlacklisted(int dimension) {
            for (int blacklisted : blacklist) {
                if (blacklisted == dimension) {
                    return true;
                }
            }
            return false;
        }

    }

}
