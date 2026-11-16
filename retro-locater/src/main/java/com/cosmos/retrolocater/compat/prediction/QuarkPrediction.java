package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.ChunkGeneratorFlat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Quark's pirate ships, archaeologist houses, nether fossils and underground biomes (Quark r1.6).
 * <ul>
 * <li>Pirate ships (PirateShipGenerator): Forge's chunk random picks a column, which must be ocean or deep ocean,
 * then rolls 1 in the rarity. The ship still needs open water there, which is left to the check once the chunk
 * generates.</li>
 * <li>Archaeologist houses (ArchaeologistHouseGenerator, recorded under its template name) and nether fossils (NetherFossilGenerator): a chance roll
 * on Forge's chunk random, then a random spot in the chunk. The house needs a cave at that spot's random height and
 * the fossil needs lava below y 40, so many predictions won't be there; they are skipped once the chunk has
 * generated.</li>
 * <li>Underground biomes (UndergroundBiomeGenerator, one per kind): each kind seeds a random per chunk from the
 * world seed mixed with its own class name and rolls 1 in its rarity for a source position; the biome at the
 * source decides whether the cave is carved there. Fully determined by the seed and biomes, Quark's own methods
 * pick the sources.</li>
 * </ul>
 */
public final class QuarkPrediction {

    public static final String PIRATE_SHIP_ID = "quark:PirateShipGenerator";
    public static final String ARCHAEOLOGIST_HOUSE_ID = "quark:archaeologist_house";
    public static final String NETHER_FOSSIL_ID = "quark:NetherFossilGenerator";
    public static final String UNDERGROUND_BIOMES_ID = "quark:UndergroundBiomes";

    private static final String MOD_ID = "quark";
    private static final String TESTED_VERSION = "r1.6-179";

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String PIRATE_LOGIC = "05c5aaea7a13294c";
    private static final String[] PIRATE_METHODS = {
            "vazkii.quark.world.world.PirateShipGenerator#generate"
    };

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String HOUSE_LOGIC = "e3583245bd341b18";
    private static final String[] HOUSE_METHODS = {
            "vazkii.quark.world.world.ArchaeologistHouseGenerator#generate"
    };

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String FOSSIL_LOGIC = "2b357f1e057eacbd";
    private static final String[] FOSSIL_METHODS = {
            "vazkii.quark.world.world.NetherFossilGenerator#generate"
    };

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String BIOME_LOGIC = "2bd85c7f40362e13";
    /**
     * Quark: RotN Edition (r1.6-190 and r1.6-191, in Rebirth of the Night and Divine Journey 2): its
     * MultiChunkFeatureGenerator#generate no longer computes a chunk seed it never used, nothing else differs
     */
    private static final String BIOME_ROTN_LOGIC = "afd9c8db97e77962";
    private static final String[] BIOME_METHODS = {
            "vazkii.quark.world.world.MultiChunkFeatureGenerator#generate",
            "vazkii.quark.world.world.UndergroundBiomeGenerator#canGenerate",
            "vazkii.quark.world.world.UndergroundBiomeGenerator#getSourcesInChunk",
            "vazkii.quark.world.world.UndergroundBiomeGenerator#modifyWorldSeed",
            "vazkii.quark.world.world.UndergroundBiomeGenerator#isSourceValid"
    };

    private static final String FEATURE_PACKAGE = "vazkii.quark.world.feature.";

    private QuarkPrediction() {
    }

    public static void register() {
        try {
            PirateShips pirateShips = new PirateShips();
            Predictions.define(PIRATE_SHIP_ID).matchDistance(40).reliability(Reliability.HIGH).testedWith(MOD_ID, TESTED_VERSION).logic(PIRATE_LOGIC, PIRATE_METHODS)
                    .possibleIn(pirateShips::canGenerateIn).register(pirateShips);
            ArchaeologistHouses houses = new ArchaeologistHouses();
            Predictions.define(ARCHAEOLOGIST_HOUSE_ID).matchDistance(48).reliability(Reliability.VERY_LOW).testedWith(MOD_ID, TESTED_VERSION).logic(HOUSE_LOGIC, HOUSE_METHODS)
                    .possibleIn(houses::canGenerateIn).register(houses);
            NetherFossils fossils = new NetherFossils();
            Predictions.define(NETHER_FOSSIL_ID).reliability(Reliability.VERY_LOW).testedWith(MOD_ID, TESTED_VERSION).logic(FOSSIL_LOGIC, FOSSIL_METHODS)
                    .possibleIn(fossils::canGenerateIn).register(fossils);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Quark", e);
        }
        try {
            UndergroundBiomes biomes = new UndergroundBiomes();
            int largest = 0;
            for (UndergroundBiome kind : biomes.kinds) {
                largest = Math.max(largest, kind.radius);
                Predictions.define("quark:" + kind.name).recordedAs(UNDERGROUND_BIOMES_ID).matchDistance(kind.radius)
                        .reliability(Reliability.HIGH).testedWith(MOD_ID, TESTED_VERSION).logic(BIOME_LOGIC, BIOME_METHODS).sameLogicAs(BIOME_ROTN_LOGIC)
                        .possibleIn(world -> biomes.canGenerateIn(world, kind)).register((world, x, z) -> biomes.predict(world, x, z, kind));
            }
            Predictions.define(UNDERGROUND_BIOMES_ID).matchDistance(largest).reliability(Reliability.HIGH).testedWith(MOD_ID, TESTED_VERSION).logic(BIOME_LOGIC, BIOME_METHODS).sameLogicAs(BIOME_ROTN_LOGIC)
                    .possibleIn(world -> biomes.canGenerateIn(world, null))
                    .register((world, x, z) -> biomes.predict(world, x, z, null));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Quark", e);
        }
    }

    /**
     * Whether a Quark feature (module part) is switched on
     */
    private static final class FeatureSwitch {

        private final Object feature;
        private final Field enabled;

        FeatureSwitch(String featureClass, String field) throws ReflectiveOperationException {
            Map<?, ?> features = (Map<?, ?>) Class.forName("vazkii.quark.base.module.ModuleLoader").getField("featureInstances").get(null);
            feature = features.get(Class.forName(featureClass));
            enabled = Class.forName("vazkii.quark.base.module.Feature").getField(field);
        }

        boolean isOn() {
            try {
                return feature != null && enabled.getBoolean(feature);
            } catch (IllegalAccessException e) {
                return false;
            }
        }

    }

    private static boolean canSpawnHere(Method canSpawnHere, Object dimensionConfig, World world) {
        try {
            return (Boolean) canSpawnHere.invoke(dimensionConfig, world);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static final class PirateShips implements ChunkPredictor {

        private final FeatureSwitch loaded;
        private final Field onlyHat;
        private final Field rarity;
        private final Field dims;
        private final Method canSpawnHere;

        PirateShips() throws ReflectiveOperationException {
            String name = FEATURE_PACKAGE + "PirateShips";
            // The generator is only registered when the feature is on as the game starts
            loaded = new FeatureSwitch(name, "enabledAtLoadtime");
            Class<?> type = Class.forName(name);
            onlyHat = type.getField("onlyHat");
            rarity = type.getField("rarity");
            dims = type.getField("dims");
            canSpawnHere = Class.forName("vazkii.quark.base.handler.DimensionConfig").getMethod("canSpawnHere", World.class);
        }

        boolean canGenerateIn(WorldServer world) {
            try {
                return loaded.isOn() && !onlyHat.getBoolean(null) && rarity.getInt(null) > 0 && canSpawnHere(canSpawnHere, dims.get(null), world)
                        && Predictions.mayHaveBiome(world, biome -> biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN);
            } catch (IllegalAccessException e) {
                return false;
            }
        }

        @Override
        public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
            int rarity;
            try {
                if (!canGenerateIn(world)) {
                    return Prediction.NONE;
                }
                rarity = this.rarity.getInt(null);
            } catch (IllegalAccessException e) {
                return Prediction.NONE;
            }
            // PirateShipGenerator#generate: the column, then the biome, then the roll
            ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
            int x = chunkX * 16 + random.nextInt(16);
            int z = chunkZ * 16 + random.nextInt(16);
            if (random.nextInt(rarity) != 0) {
                return Prediction.NONE;
            }
            Biome biome = Predictions.biomeAt(world, x, z);
            return biome == Biomes.OCEAN || biome == Biomes.DEEP_OCEAN ? Prediction.at(new BlockPos(x, 0, z)) : Prediction.NONE;
        }

    }

    private static final class ArchaeologistHouses implements ChunkPredictor {

        private final FeatureSwitch loaded;
        private final Field chance;
        private final Field minY;
        private final Field maxY;
        private final Field dims;
        private final Method canSpawnHere;

        ArchaeologistHouses() throws ReflectiveOperationException {
            String name = FEATURE_PACKAGE + "Archaeologist";
            loaded = new FeatureSwitch(name, "enabledAtLoadtime");
            Class<?> type = Class.forName(name);
            chance = type.getField("chance");
            minY = type.getField("minY");
            maxY = type.getField("maxY");
            dims = type.getField("dims");
            canSpawnHere = Class.forName("vazkii.quark.base.handler.DimensionConfig").getMethod("canSpawnHere", World.class);
        }

        boolean canGenerateIn(WorldServer world) {
            try {
                return loaded.isOn() && !(world.getChunkProvider().chunkGenerator instanceof ChunkGeneratorFlat) && chance.getDouble(null) > 0
                        && maxY.getInt(null) > minY.getInt(null) && canSpawnHere(canSpawnHere, dims.get(null), world);
            } catch (IllegalAccessException e) {
                return false;
            }
        }

        @Override
        public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
            double chance;
            int minY;
            int maxY;
            try {
                if (!canGenerateIn(world)) {
                    return Prediction.NONE;
                }
                chance = this.chance.getDouble(null);
                minY = this.minY.getInt(null);
                maxY = this.maxY.getInt(null);
            } catch (IllegalAccessException e) {
                return Prediction.NONE;
            }
            // ArchaeologistHouseGenerator#generate: the roll, then the spot
            ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
            if (!(random.nextDouble() < chance)) {
                return Prediction.NONE;
            }
            int x = chunkX * 16 + 8 + random.nextInt(16);
            int z = chunkZ * 16 + 8 + random.nextInt(16);
            int y = random.nextInt(maxY - minY) + minY;
            return Prediction.at(new BlockPos(x, y, z));
        }

    }

    private static final class NetherFossils implements ChunkPredictor {

        private final FeatureSwitch loaded;
        private final Field chance;

        NetherFossils() throws ReflectiveOperationException {
            String name = FEATURE_PACKAGE + "NetherFossils";
            loaded = new FeatureSwitch(name, "enabledAtLoadtime");
            chance = Class.forName(name).getField("chance");
        }

        boolean canGenerateIn(WorldServer world) {
            try {
                return loaded.isOn() && world.provider.isNether() && chance.getInt(null) > 0;
            } catch (IllegalAccessException e) {
                return false;
            }
        }

        @Override
        public Prediction predict(WorldServer world, int chunkX, int chunkZ) {
            int chance;
            try {
                if (!canGenerateIn(world)) {
                    return Prediction.NONE;
                }
                chance = this.chance.getInt(null);
            } catch (IllegalAccessException e) {
                return Prediction.NONE;
            }
            // NetherFossilGenerator#generate: the roll, then the column
            ReplayRandom random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
            if (random.nextInt(chance) != 0) {
                return Prediction.NONE;
            }
            int x = chunkX * 16 + random.nextInt(16) + 8;
            int z = chunkZ * 16 + random.nextInt(16) + 8;
            return Prediction.at(new BlockPos(x, 0, z));
        }

    }

    private static final class UndergroundBiomes {

        private final FeatureSwitch enabled;
        private final List<UndergroundBiome> kinds = new ArrayList<>();

        UndergroundBiomes() throws ReflectiveOperationException {
            String name = FEATURE_PACKAGE + "UndergroundBiomes";
            enabled = new FeatureSwitch(name, "enabled");
            Method intersect = Class.forName("vazkii.quark.base.handler.BiomeTypeConfigHandler").getMethod("biomeTypeIntersectCheck", Iterable.class, Biome.class);
            List<?> generators = (List<?>) Class.forName(name).getField("biomes").get(null);
            if (generators == null) {
                throw new NoSuchFieldException(name + ".biomes is not set");
            }
            for (Object generator : generators) {
                kinds.add(new UndergroundBiome(generator, intersect));
            }
        }

        /**
         * Whether one kind of underground biome, or any kind, can generate in this world
         */
        boolean canGenerateIn(WorldServer world, UndergroundBiome only) {
            if (!enabled.isOn()) {
                return false;
            }
            for (UndergroundBiome kind : kinds) {
                if ((only == null || kind == only) && kind.canGenerateIn(world)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * The source in this chunk of one kind of underground biome, or of any kind
         */
        Prediction predict(WorldServer world, int chunkX, int chunkZ, UndergroundBiome only) {
            if (!enabled.isOn()) {
                return Prediction.NONE;
            }
            for (UndergroundBiome kind : kinds) {
                if (only != null && kind != only) {
                    continue;
                }
                BlockPos source = kind.source(world, chunkX, chunkZ);
                if (source != null) {
                    return Prediction.at(source);
                }
            }
            return Prediction.NONE;
        }

    }

    /**
     * One UndergroundBiomeGenerator
     */
    private static final class UndergroundBiome {

        final String name;
        final int radius;
        private final Object generator;
        private final Object biome;
        private final Object types;
        private final Method canGenerate;
        private final Method modifyWorldSeed;
        private final Method getSourcesInChunk;
        private final Method isValidBiome;
        private final Method intersect;
        /**
         * For the last world seed: that seed, this kind's world seed, and its x and z multipliers
         */
        private volatile long[] seeds;

        UndergroundBiome(Object generator, Method intersect) throws ReflectiveOperationException {
            this.generator = generator;
            this.intersect = intersect;
            Class<?> type = generator.getClass();
            Object info = type.getField("info").get(generator);
            biome = info.getClass().getField("biome").get(info);
            types = info.getClass().getField("types").get(info);
            name = biome.getClass().getSimpleName();
            radius = (Integer) type.getMethod("getFeatureRadius").invoke(generator);
            canGenerate = type.getMethod("canGenerate", World.class);
            modifyWorldSeed = type.getMethod("modifyWorldSeed", long.class);
            getSourcesInChunk = type.getMethod("getSourcesInChunk", Random.class, int.class, int.class);
            isValidBiome = biome.getClass().getMethod("isValidBiome", Biome.class);
        }

        /**
         * UndergroundBiomeGenerator#canGenerate (enabled, dimension list), and a biome in the dimension it takes
         */
        boolean canGenerateIn(WorldServer world) {
            try {
                return (Boolean) canGenerate.invoke(generator, world) && Predictions.mayHaveBiome(world, this::takes);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }

        /**
         * UndergroundBiomeGenerator#isSourceValid
         */
        private boolean takes(Biome biome) {
            try {
                return (Boolean) intersect.invoke(null, types, biome) && (Boolean) isValidBiome.invoke(this.biome, biome);
            } catch (ReflectiveOperationException e) {
                return false;
            }
        }

        /**
         * MultiChunkFeatureGenerator#generate for the chunk itself: its seed, its sources, and whether the biome
         * at a source takes it (UndergroundBiomeGenerator#isSourceValid)
         */
        BlockPos source(WorldServer world, int chunkX, int chunkZ) {
            try {
                if (!(Boolean) canGenerate.invoke(generator, world)) {
                    return null;
                }
                long[] seeds = seeds(world.getSeed());
                Random random = new Random(seeds[2] * chunkX + seeds[3] * chunkZ ^ seeds[1]);
                for (BlockPos source : (BlockPos[]) getSourcesInChunk.invoke(generator, random, chunkX, chunkZ)) {
                    if (source == null) {
                        continue;
                    }
                    if (takes(Predictions.biomeAt(world, source.getX(), source.getZ()))) {
                        return source;
                    }
                }
            } catch (ReflectiveOperationException e) {
                // Treated as no source
            }
            return null;
        }

        private long[] seeds(long seed) throws ReflectiveOperationException {
            long[] seeds = this.seeds;
            if (seeds == null || seeds[0] != seed) {
                long worldSeed = (Long) modifyWorldSeed.invoke(generator, seed);
                Random random = new Random(worldSeed);
                seeds = new long[]{seed, worldSeed, random.nextLong() >> 3, random.nextLong() >> 3};
                this.seeds = seeds;
            }
            return seeds;
        }

    }

}
