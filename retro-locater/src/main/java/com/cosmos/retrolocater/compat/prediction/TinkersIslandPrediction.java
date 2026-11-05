package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;

/**
 * Tinkers' Construct slime islands (SlimeIslandGenerator, surface worlds) and magma islands
 * (MagmaSlimeIslandGenerator, the nether). Per chunk the generator draws a seed from Forge's chunk random, then
 * rolls 1 in the island rate; the island's x and z come from that seed alone. A slime island's height depends on
 * terrain, so only the horizontal position is exact; a magma island also needs lava where it starts.
 * Until the chunks around it exist the island waits, so it only settles once they have generated too.
 */
public final class TinkersIslandPrediction implements ChunkPredictor {

    public static final String SLIME_ID = "tconstruct:SlimeIslandGenerator";
    public static final String MAGMA_ID = "tconstruct:MagmaSlimeIslandGenerator";

    private static final String MOD_ID = "tconstruct";
    private static final String TESTED_VERSION = "1.12.2-2.13.0.183";

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String SLIME_LOGIC = "1edeabc73bb3aa2d";
    private static final String[] SLIME_METHODS = {
            "slimeknights.tconstruct.world.worldgen.SlimeIslandGenerator#generate",
            "slimeknights.tconstruct.world.worldgen.SlimeIslandGenerator#markChunkForIslandGenerationAndGenerateMarked",
            "slimeknights.tconstruct.world.worldgen.SlimeIslandGenerator#generateIslandInChunk",
            "slimeknights.tconstruct.world.worldgen.SlimeIslandGenerator#getGenerationChance"
    };

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String MAGMA_LOGIC = "94a4e378ab07f946";
    private static final String[] MAGMA_METHODS = {
            "slimeknights.tconstruct.world.worldgen.MagmaSlimeIslandGenerator#generate",
            "slimeknights.tconstruct.world.worldgen.MagmaSlimeIslandGenerator#generateIslandInChunk",
            "slimeknights.tconstruct.world.worldgen.MagmaSlimeIslandGenerator#getGenerationChance",
            "slimeknights.tconstruct.world.worldgen.SlimeIslandGenerator#markChunkForIslandGenerationAndGenerateMarked"
    };

    private final Reflect config;
    private final boolean magma;
    private volatile Settings settings;
    private volatile long settingsTime;

    private TinkersIslandPrediction(boolean magma) throws ReflectiveOperationException {
        this.magma = magma;
        config = Reflect.statics("slimeknights.tconstruct.common.config.Config");
        settings = new Settings(config);
        settingsTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            TinkersIslandPrediction slime = new TinkersIslandPrediction(false);
            Predictions.define(SLIME_ID).settleRadius(1).reliability(Reliability.MEDIUM).dependsOnExploration().testedWith(MOD_ID, TESTED_VERSION).logic(SLIME_LOGIC, SLIME_METHODS)
                    .possibleIn(slime::canGenerateIn).register(slime);
            TinkersIslandPrediction magma = new TinkersIslandPrediction(true);
            Predictions.define(MAGMA_ID).settleRadius(1).reliability(Reliability.VERY_LOW).dependsOnExploration().testedWith(MOD_ID, TESTED_VERSION).logic(MAGMA_LOGIC, MAGMA_METHODS)
                    .possibleIn(magma::canGenerateIn).register(magma);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Tinkers' Construct", e);
        }
    }

    /**
     * The world conditions of SlimeIslandGenerator#generate and MagmaSlimeIslandGenerator#generate. As written in
     * Tinkers, slimeIslandsOnlyGenerateInSurfaceWorlds = true lets slime islands generate in any dimension.
     */
    private boolean canGenerateIn(WorldServer world) {
        Settings settings = settings();
        if (!settings.enabled || world.getWorldType() == WorldType.FLAT && !settings.inSuperflat || (magma ? settings.magmaRate : settings.rate) <= 0) {
            return false;
        }
        return magma ? world.provider instanceof WorldProviderHell
                : (settings.onlySurfaceWorlds || world.provider.isSurfaceWorld()) && !settings.isBlacklisted(world.provider.getDimension());
    }

    @Override
    public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
        if (!canGenerateIn(world)) {
            return Prediction.NONE;
        }
        int rate = magma ? settings().magmaRate : settings().rate;
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        long islandSeed = random.nextLong();
        if (random.nextInt(rate) > 0) {
            return Prediction.NONE;
        }
        // generateIslandInChunk: a slime island rolls its type first, then the position
        ReplayRandom island = new ReplayRandom(islandSeed);
        if (!magma) {
            island.nextInt(10);
        }
        int x = chunkX * 16 + 4 + island.nextInt(8);
        int z = chunkZ * 16 + 4 + island.nextInt(8);
        return Prediction.at(new BlockPos(x, magma ? 32 : 0, z));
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
        final int magmaRate;
        final int[] blacklist;

        Settings(Reflect config) throws ReflectiveOperationException {
            enabled = config.bool("genSlimeIslands");
            inSuperflat = config.bool("genIslandsInSuperflat");
            onlySurfaceWorlds = config.bool("slimeIslandsOnlyGenerateInSurfaceWorlds");
            rate = config.integer("slimeIslandsRate");
            magmaRate = config.integer("magmaIslandsRate");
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
