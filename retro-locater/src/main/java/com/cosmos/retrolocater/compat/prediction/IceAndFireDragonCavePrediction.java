package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

/**
 * Ice and Fire fire and ice dragon caves. Replays WorldGenEvents#generate (Ice and Fire 1.9.1) up to the caves:
 * every structure and mob in it rolls on the same random, each only when its biome matches, so the cave roll
 * depends on the chunk's biome and the rolls before it, all predictable. Known limits:
 * <ul>
 * <li>when an earlier structure (gorgon temple, roost...) actually generates in the chunk, it rolls depending on
 * terrain, and the chunk is reported unknown</li>
 * <li>"far enough from the last structure of this kind" checks depend on generation order and are assumed true</li>
 * <li>the fire cave's "can't see the sky" check is assumed true; caves are 20 to 39 blocks deep</li>
 * </ul>
 */
public final class IceAndFireDragonCavePrediction {

    public static final String FIRE_ID = "iceandfire:WorldGenFireDragonCave";
    public static final String ICE_ID = "iceandfire:WorldGenIceDragonCave";

    /**
     * The cave roll is at most this many rolls into the chunk's random when nothing before it fired
     */
    private static final int MAX_ROLLS_BEFORE_CAVE = 8;

    private final Reflect config;
    private volatile Settings settings;
    private volatile long settingsTime;

    private IceAndFireDragonCavePrediction() throws ReflectiveOperationException {
        config = Reflect.staticObject("com.github.alexthe666.iceandfire.IceAndFire", "CONFIG");
        settings = new Settings(config);
        settingsTime = System.currentTimeMillis();
    }

    public static void register() {
        try {
            IceAndFireDragonCavePrediction caves = new IceAndFireDragonCavePrediction();
            Predictions.register(FIRE_ID, (world, x, z) -> caves.predict(world, x, z, true));
            Predictions.register(ICE_ID, (world, x, z) -> caves.predict(world, x, z, false));
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            Predictions.warnUnsupported("Ice and Fire", e);
        }
    }

    private Prediction predict(WorldServer world, int chunkX, int chunkZ, boolean fire) {
        Settings s = settings();
        if (!s.dens || world.getWorldType() == WorldType.FLAT && !s.onSuperflat || s.isBlacklisted(world.provider.getDimension(), true)) {
            return Prediction.NONE;
        }
        ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        if (!mayRollCave(random, s)) {
            return Prediction.NONE;
        }

        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        BlockPos height = new BlockPos(x, 0, z);
        Biome biome = world.getBiome(height);
        int dimension = world.provider.getDimension();
        boolean far = isFarEnoughFromSpawn(world, height, s);

        // From here on: WorldGenEvents#generate, in order. "Far from the last one" checks are assumed true
        if (s.gorgons && !s.isBlacklisted(dimension, false) && has(biome, Type.BEACH) && random.nextInt(s.gorgonsChance + 1) == 0) {
            return Prediction.UNKNOWN;
        }
        if (s.sirens && far && has(biome, Type.OCEAN) && !has(biome, Type.COLD) && random.nextInt(s.sirenChance + 1) == 0
                && !s.isBlacklisted(dimension, false)) {
            return Prediction.UNKNOWN;
        }
        if (s.cyclopsCaves && far && has(biome, Type.BEACH) && random.nextInt(s.cyclopsCaveChance + 1) == 0
                && !s.isBlacklisted(dimension, false)) {
            // Whether it generates depends on the block below the surface
            return Prediction.UNKNOWN;
        }
        if (s.wanderingCyclops && far && has(biome, Type.PLAINS) && random.nextInt(s.wanderingCyclopsChance + 1) == 0) {
            random.nextInt(3);
            // The loop bound is rolled again on every iteration
            for (int i = 0; i < 3 + random.nextInt(3); i++) {
                EntitySheep.getRandomSheepColor(random);
            }
        }
        if (s.pixies && far && !s.isBlacklisted(dimension, false)) {
            boolean spookyForest = has(biome, Type.FOREST) && (has(biome, Type.SPOOKY) || has(biome, Type.MAGICAL));
            if (spookyForest && random.nextInt(s.pixiesChance + 1) == 0) {
                return Prediction.UNKNOWN;
            }
        }
        if (s.roosts && far && !s.isBlacklisted(dimension, true)) {
            boolean hills = has(biome, Type.HILLS) || has(biome, Type.MOUNTAIN) && !has(biome, Type.SNOWY);
            int chance = (hills ? s.roostChance : s.roostChance * 2) + 1;
            if (isWarm(biome) && biome != Biomes.ICE_PLAINS && !has(biome, Type.RIVER) && random.nextInt(chance) == 0) {
                return Prediction.UNKNOWN;
            }
            if (has(biome, Type.COLD) && has(biome, Type.SNOWY) && random.nextInt(chance) == 0) {
                return Prediction.UNKNOWN;
            }
        }
        if (s.skeletons && !s.isBlacklisted(dimension, true)) {
            if (has(biome, Type.DRY) && has(biome, Type.SANDY) && random.nextInt(s.skeletonChance + 1) == 0) {
                random.nextInt(100);
                random.nextInt(360);
            }
            if (has(biome, Type.COLD) && has(biome, Type.SNOWY) && random.nextInt(s.skeletonChance + 1) == 0) {
                random.nextInt(100);
                random.nextInt(360);
            }
        }
        if (s.hippocampus && has(biome, Type.OCEAN) && random.nextInt(s.hippocampusChance + 1) == 0) {
            // Rolls depend on where the water is
            return Prediction.UNKNOWN;
        }
        if (s.seaSerpents && has(biome, Type.OCEAN) && random.nextInt(s.seaSerpentChance + 1) == 0) {
            return Prediction.UNKNOWN;
        }
        if (s.birds && far && has(biome, Type.SWAMP) && random.nextInt(s.birdChance + 1) == 0) {
            for (int i = 0; i < 4 + random.nextInt(4); i++) {
                random.nextInt(10);
                random.nextInt(10);
            }
        }
        if (!far) {
            return Prediction.NONE;
        }
        boolean hills = has(biome, Type.HILLS) || has(biome, Type.MOUNTAIN);
        int chance = (hills ? s.denChance : s.denChance * 2) + 1;
        if (isWarm(biome) && !has(biome, Type.BEACH) && random.nextInt(chance) == 0) {
            int y = 20 + random.nextInt(20);
            return fire ? Prediction.at(new BlockPos(x, y, z)) : Prediction.NONE;
        }
        if (has(biome, Type.COLD) && has(biome, Type.SNOWY) && !has(biome, Type.BEACH) && random.nextInt(chance) == 0) {
            int y = 20 + random.nextInt(20);
            return fire ? Prediction.NONE : Prediction.at(new BlockPos(x, y, z));
        }
        return Prediction.NONE;
    }

    /**
     * Cheap pre-check before looking up the biome: could the cave roll pass at any position the rolls before it
     * can leave it at? Most chunks fail here.
     */
    private static boolean mayRollCave(ReplayRandom random, Settings s) {
        ReplayRandom ahead = random.copy();
        for (int skipped = 0; skipped <= MAX_ROLLS_BEFORE_CAVE; skipped++) {
            if (ahead.copy().nextInt(s.denChance + 1) == 0 || ahead.copy().nextInt(s.denChance * 2 + 1) == 0) {
                return true;
            }
            ahead.skip();
        }
        return false;
    }

    /**
     * The biome conditions shared by fire roosts and fire caves
     */
    private static boolean isWarm(Biome biome) {
        return !biome.getEnableSnow() && biome.getDefaultTemperature() > 0.0F && !has(biome, Type.COLD) && !has(biome, Type.SNOWY)
                && !has(biome, Type.WET) && !has(biome, Type.OCEAN) && !has(biome, Type.RIVER);
    }

    private static boolean has(Biome biome, Type type) {
        return BiomeDictionary.hasType(biome, type);
    }

    private static boolean isFarEnoughFromSpawn(WorldServer world, BlockPos pos, Settings s) {
        BlockPos spawn = world.getSpawnPoint();
        double dx = spawn.getX() - pos.getX();
        double dz = spawn.getZ() - pos.getZ();
        return dx * dx + dz * dz > (double) s.spawnDistance * s.spawnDistance;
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

        final boolean onSuperflat;
        final int spawnDistance;
        final int dreadlands;
        final boolean useBlacklist;
        final int[] dragonBlacklist, dragonWhitelist, structureBlacklist, structureWhitelist;
        final boolean gorgons, sirens, cyclopsCaves, wanderingCyclops, pixies, roosts, skeletons, hippocampus, seaSerpents, birds, dens;
        final int gorgonsChance, sirenChance, cyclopsCaveChance, wanderingCyclopsChance, pixiesChance, roostChance, skeletonChance,
                hippocampusChance, seaSerpentChance, birdChance, denChance;

        Settings(Reflect c) throws ReflectiveOperationException {
            onSuperflat = c.bool("spawnStructuresOnSuperflat");
            spawnDistance = c.integer("dangerousWorldGenDistanceLimit");
            dreadlands = c.integer("dreadlandsDimensionId");
            useBlacklist = c.bool("useDimensionBlackList");
            dragonBlacklist = c.ints("dragonBlacklistedDimensions");
            dragonWhitelist = c.ints("dragonWhitelistedDimensions");
            structureBlacklist = c.ints("structureBlacklistedDimensions");
            structureWhitelist = c.ints("structureWhitelistedDimensions");
            gorgons = c.bool("spawnGorgons");
            gorgonsChance = c.integer("spawnGorgonsChance");
            sirens = c.bool("generateSirenIslands");
            sirenChance = c.integer("generateSirenChance");
            cyclopsCaves = c.bool("generateCyclopsCaves");
            cyclopsCaveChance = c.integer("spawnCyclopsCaveChance");
            wanderingCyclops = c.bool("generateWanderingCyclops");
            wanderingCyclopsChance = c.integer("spawnWanderingCyclopsChance");
            pixies = c.bool("spawnPixies");
            pixiesChance = c.integer("spawnPixiesChance");
            roosts = c.bool("generateDragonRoosts");
            roostChance = c.integer("generateDragonRoostChance");
            skeletons = c.bool("generateDragonSkeletons");
            skeletonChance = c.integer("generateDragonSkeletonChance");
            hippocampus = c.bool("spawnHippocampus");
            hippocampusChance = c.integer("hippocampusSpawnChance");
            seaSerpents = c.bool("spawnSeaSerpents");
            seaSerpentChance = c.integer("seaSerpentSpawnChance");
            birds = c.bool("spawnStymphalianBirds");
            birdChance = c.integer("stymphalianBirdSpawnChance");
            dens = c.bool("generateDragonDens");
            denChance = c.integer("generateDragonDenChance");
        }

        /**
         * WorldGenEvents#isDimensionBlacklisted
         */
        boolean isBlacklisted(int dimension, boolean dragons) {
            if (dimension == dreadlands) {
                return true;
            }
            int[] list = useBlacklist ? (dragons ? dragonBlacklist : structureBlacklist) : (dragons ? dragonWhitelist : structureWhitelist);
            for (int listed : list) {
                if (listed == dimension) {
                    return useBlacklist;
                }
            }
            return !useBlacklist;
        }

    }

}
