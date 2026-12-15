package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.util.ChunkCache;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Ice and Fire's structures. Replays WorldGenEvents#generate (Ice and Fire 1.9.1): every structure, mob and ore in
 * it rolls on the same random, each only when its biome matches, so each structure's roll depends on the chunk's
 * biome and the rolls before it, all predictable. The whole chain is replayed once per chunk for all structures.
 * Known limits:
 * <ul>
 * <li>once a structure generates in a chunk it rolls depending on terrain, so the structures after it in the same
 * chunk are unknown; so are those after hippocampi and sea serpents, which roll depending on where the water is</li>
 * <li>"far enough from the last structure of this kind" checks depend on generation order and are assumed true</li>
 * <li>terrain checks after a roll (cyclops and hydra caves need solid ground, fire dragon caves can't see the sky)
 * are assumed to pass</li>
 * <li>snow villages roll on an unseeded random; in snowy biomes the rolls after one are assumed not to have
 * been moved by it</li>
 * </ul>
 */
public final class IceAndFirePrediction {

    /**
     * In WorldGenEvents order. Match distances cover how far the recorded center of each structure can be from
     * the point it is generated at.
     */
    private enum Kind {
        GORGON_TEMPLE("WorldGenGorgonTemple", 48, Reliability.HIGH),
        SIREN_ISLAND("WorldGenSirenIsland", 40, Reliability.HIGH),
        CYCLOPS_CAVE("WorldGenCyclopsCave", 40, Reliability.LOW),
        PIXIE_VILLAGE("MapGenPixieVillage", 48, Reliability.HIGH),
        FIRE_DRAGON_ROOST("WorldGenFireDragonRoosts", 40, Reliability.HIGH),
        ICE_DRAGON_ROOST("WorldGenIceDragonRoosts", 40, Reliability.HIGH),
        FIRE_DRAGON_CAVE("WorldGenFireDragonCave", Predictions.MATCH_DISTANCE, Reliability.MEDIUM),
        ICE_DRAGON_CAVE("WorldGenIceDragonCave", Predictions.MATCH_DISTANCE, Reliability.HIGH),
        MYRMEX_HIVE("WorldGenMyrmexHive", 48, Reliability.LOW, true),
        MAUSOLEUM("WorldGenMausoleum", 48, Reliability.HIGH),
        HYDRA_CAVE("WorldGenHydraCave", 40, Reliability.LOW);

        final String id;
        final int matchDistance;
        /**
         * How often predictions were really there in testing, see the README
         */
        final Reliability reliability;
        /**
         * Myrmex hives: only the first of the candidates within 500 blocks of each other generates
         */
        final boolean dependsOnExploration;

        Kind(String name, int matchDistance, Reliability reliability) {
            this(name, matchDistance, reliability, false);
        }

        Kind(String name, int matchDistance, Reliability reliability, boolean dependsOnExploration) {
            this.id = "iceandfire:" + name;
            this.matchDistance = matchDistance;
            this.reliability = reliability;
            this.dependsOnExploration = dependsOnExploration;
        }
    }

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String TESTED_LOGIC = "43a7a2633d0ed5c5";
    private static final String[] TESTED_METHODS = {
            "com.github.alexthe666.iceandfire.event.WorldGenEvents#generate",
            "com.github.alexthe666.iceandfire.event.WorldGenEvents#isDimensionBlacklisted",
            "com.github.alexthe666.iceandfire.event.WorldGenEvents#isFarEnoughFromSpawn"
    };
    /**
     * Ice and Fire: RotN Edition 1.9.1-1.2.1, which Rebirth of the Night ships: read and found to decide as 1.9.1 does
     * but for the pixie village's biomes, which come from its config list (see PixieBiomes), replayed here
     */
    private static final String ROTN_1_2_1_LOGIC = "079f24a93f6970cb";

    private static final String MOD_ID = "iceandfire";
    private static final String TESTED_VERSION = "1.9.1";
    private static final Kind[] KINDS = Kind.values();
    private static final Prediction[] NOTHING = new Prediction[KINDS.length];
    private static final int CACHED_REGIONS = 4096;

    static {
        Arrays.fill(NOTHING, Prediction.NONE);
    }

    private final Reflect config;
    private volatile Settings settings;
    private volatile long settingsTime;
    private final Method myrmexData;
    private final Method nearestHive;
    private final Map<Integer, ChunkCache<Prediction[]>> chains = new HashMap<>();

    private IceAndFirePrediction() throws ReflectiveOperationException {
        config = Reflect.staticObject("com.github.alexthe666.iceandfire.IceAndFire", "CONFIG");
        settings = new Settings(config);
        settingsTime = System.currentTimeMillis();
        Class<?> data = Class.forName("com.github.alexthe666.iceandfire.world.MyrmexWorldData");
        myrmexData = data.getMethod("get", World.class);
        nearestHive = data.getMethod("getNearestHive", BlockPos.class, int.class);
    }

    public static void register() {
        try {
            IceAndFirePrediction prediction = new IceAndFirePrediction();
            for (Kind kind : KINDS) {
                Predictions.Builder builder = Predictions.define(kind.id).matchDistance(kind.matchDistance).reliability(kind.reliability)
                        .testedWith(MOD_ID, TESTED_VERSION).logic(TESTED_LOGIC, TESTED_METHODS).sameLogicAs(ROTN_1_2_1_LOGIC).possibleIn(world -> prediction.canGenerateIn(world, kind));
                if (kind.dependsOnExploration) {
                    builder.dependsOnExploration();
                }
                builder.register((world, x, z) -> prediction.predict(world, x, z, kind));
            }
            Predictions.onClearCaches(prediction::clearCache);
            // Ice and Fire 1.9.1 records gorgon temples under WorldGenGorgonTemple; hide the duplicate template id
            RetroLocaterConfig.disableForCompat(MOD_ID + ":gorgon_temple");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Ice and Fire", e);
        }
    }

    /**
     * Whether the structure can generate anywhere in this world: its config and dimension lists, and a biome it
     * needs in the dimension
     */
    private boolean canGenerateIn(WorldServer world, Kind kind) {
        Settings s = settings();
        int dimension = world.provider.getDimension();
        return !(world.getWorldType() == WorldType.FLAT && !s.onSuperflat)
                && isAllowed(s, kind, true, s.isBlacklisted(dimension, false), s.isBlacklisted(dimension, true))
                && Predictions.mayHaveBiome(world, biome -> biomeAllows(kind, biome));
    }

    /**
     * The whole chain is only replayed where the structure's own conditions may hold; most chunks are ruled out
     * by the quarter-resolution biomes
     */
    private Prediction predict(WorldServer world, int chunkX, int chunkZ, Kind kind) {
        Settings s = settings();
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        int dimension = world.provider.getDimension();
        if (world.getWorldType() == WorldType.FLAT && !s.onSuperflat
                || !isAllowed(s, kind, isFarEnoughFromSpawn(world, x, z, s), s.isBlacklisted(dimension, false), s.isBlacklisted(dimension, true))
                || !CoarseBiomes.mayBe(world, x, z, biome -> biomeAllows(kind, biome))) {
            return Prediction.NONE;
        }
        return chain(world, chunkX, chunkZ)[kind.ordinal()];
    }

    private synchronized void clearCache() {
        chains.clear();
    }

    private Prediction[] chain(WorldServer world, int chunkX, int chunkZ) {
        ChunkCache<Prediction[]> cache;
        synchronized (this) {
            cache = chains.computeIfAbsent(world.provider.getDimension(), k -> new ChunkCache<>(NOTHING, CACHED_REGIONS));
        }
        Prediction[] chain = cache.get(chunkX, chunkZ);
        if (chain == null) {
            chain = replay(world, chunkX, chunkZ);
            cache.put(chunkX, chunkZ, chain);
        }
        return chain;
    }

    /**
     * WorldGenEvents#generate for one chunk, in order
     */
    private Prediction[] replay(WorldServer world, int chunkX, int chunkZ) {
        Settings s = settings();
        if (world.getWorldType() == WorldType.FLAT && !s.onSuperflat) {
            return NOTHING;
        }
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        Context c = new Context(s, Predictions.biomeAt(world, x, z), world.provider.getDimension(), isFarEnoughFromSpawn(world, x, z, s));
        boolean anyPossible = false;
        for (Kind kind : KINDS) {
            anyPossible |= c.possible(kind);
        }
        if (!anyPossible) {
            return NOTHING;
        }
        BlockPos surface = new BlockPos(x, 0, z);
        Random random = ForgeChunkRandom.forChunk(world.getSeed(), chunkX, chunkZ);
        Prediction[] result = NOTHING.clone();

        if (s.gorgons && !c.structuresBlacklisted && c.has(Type.BEACH) && random.nextInt(s.gorgonsChance + 1) == 0) {
            return c.generated(result, Kind.GORGON_TEMPLE, surface);
        }
        if (s.sirens && c.far && c.has(Type.OCEAN) && !c.has(Type.COLD) && random.nextInt(s.sirenChance + 1) == 0 && !c.structuresBlacklisted) {
            return c.generated(result, Kind.SIREN_ISLAND, surface);
        }
        if (s.cyclopsCaves && c.far && c.has(Type.BEACH) && random.nextInt(s.cyclopsCaveChance + 1) == 0 && !c.structuresBlacklisted) {
            // Needs solid ground at the surface
            return c.generated(result, Kind.CYCLOPS_CAVE, surface);
        }
        if (s.wanderingCyclops && c.far && c.has(Type.PLAINS) && random.nextInt(s.wanderingCyclopsChance + 1) == 0) {
            random.nextInt(3);
            // The loop bound is rolled again on every iteration
            for (int i = 0; i < 3 + random.nextInt(3); i++) {
                EntitySheep.getRandomSheepColor(random);
            }
        }
        if (s.pixies && c.far && !c.structuresBlacklisted && c.isSpookyForest() && random.nextInt(s.pixiesChance + 1) == 0) {
            return c.generated(result, Kind.PIXIE_VILLAGE, surface);
        }
        if (s.roosts && c.far && !c.dragonsBlacklisted) {
            boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN) && !c.has(Type.SNOWY);
            int chance = (hills ? s.roostChance : s.roostChance * 2) + 1;
            if (c.isWarm() && c.biome != Biomes.ICE_PLAINS && random.nextInt(chance) == 0) {
                return c.generated(result, Kind.FIRE_DRAGON_ROOST, surface);
            }
            if (c.isSnowy() && random.nextInt(chance) == 0) {
                return c.generated(result, Kind.ICE_DRAGON_ROOST, surface);
            }
        }
        if (s.skeletons && !c.dragonsBlacklisted) {
            if (c.has(Type.DRY) && c.has(Type.SANDY) && random.nextInt(s.skeletonChance + 1) == 0) {
                random.nextInt(100);
                random.nextInt(360);
            }
            if (c.isSnowy() && random.nextInt(s.skeletonChance + 1) == 0) {
                random.nextInt(100);
                random.nextInt(360);
            }
        }
        if (s.hippocampus && c.has(Type.OCEAN) && random.nextInt(s.hippocampusChance + 1) == 0
                || s.seaSerpents && c.has(Type.OCEAN) && random.nextInt(s.seaSerpentChance + 1) == 0) {
            // How many more rolls depends on where the water is
            return c.unknownFrom(result, Kind.FIRE_DRAGON_CAVE);
        }
        if (s.birds && c.far && c.has(Type.SWAMP) && random.nextInt(s.birdChance + 1) == 0) {
            for (int i = 0; i < 4 + random.nextInt(4); i++) {
                random.nextInt(10);
                random.nextInt(10);
            }
        }
        if (s.dens && c.far && !c.dragonsBlacklisted) {
            boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN);
            int chance = (hills ? s.denChance : s.denChance * 2) + 1;
            if (c.isWarm() && !c.has(Type.BEACH) && random.nextInt(chance) == 0) {
                // Generates unless it can see the sky
                return c.generated(result, Kind.FIRE_DRAGON_CAVE, new BlockPos(x, 20 + random.nextInt(20), z));
            }
            if (c.isSnowy() && !c.has(Type.BEACH) && random.nextInt(chance) == 0) {
                return c.generated(result, Kind.ICE_DRAGON_CAVE, new BlockPos(x, 20 + random.nextInt(20), z));
            }
        }
        if (s.silverOre) {
            for (int i = 0; i < 2; i++) {
                random.nextInt(32);
                random.nextInt(16);
                random.nextInt(16);
                skipMinable(random, 4 + random.nextInt(4));
            }
        }
        if (s.sapphireOre && c.has(Type.SNOWY)) {
            int count = 3 + random.nextInt(6);
            for (int i = 0; i < count; i++) {
                random.nextInt(28);
                random.nextInt(16);
                random.nextInt(16);
            }
        }
        // Snow villages: assumed not to generate, see above
        if (s.myrmex && random.nextInt(s.myrmexChance) == 0 && c.far && !hasHiveNear(world, surface)
                && (c.has(Type.JUNGLE) || c.has(Type.HOT) && c.has(Type.DRY) && c.has(Type.SANDY)) && !c.structuresBlacklisted) {
            return c.generated(result, Kind.MYRMEX_HIVE, surface);
        }
        if (!c.structuresBlacklisted) {
            // Frost and fire lilies
            if (c.isSnowy()) {
                random.nextInt(15);
            }
            if (c.has(Type.HOT) && c.has(Type.SANDY)) {
                random.nextInt(15);
            }
            if (c.has(Type.NETHER)) {
                random.nextInt(15);
            }
        }
        if (s.mausoleums && !c.structuresBlacklisted && c.isSnowy() && random.nextInt(s.mausoleumChance + 1) == 0) {
            return c.generated(result, Kind.MAUSOLEUM, surface);
        }
        if (s.hydraCaves && c.far && c.has(Type.SWAMP) && random.nextInt(s.hydraChance + 1) == 0 && !c.structuresBlacklisted) {
            // Needs solid ground at the surface
            return c.generated(result, Kind.HYDRA_CAVE, surface);
        }
        return result;
    }

    /**
     * The rolls of WorldGenMinable#generate, which don't depend on the terrain
     */
    private static void skipMinable(Random random, int blocks) {
        random.nextFloat();
        random.nextInt(3);
        random.nextInt(3);
        for (int i = 0; i < blocks; i++) {
            random.nextDouble();
        }
    }

    /**
     * A myrmex colony needs to be 500 blocks from the known ones
     */
    private boolean hasHiveNear(WorldServer world, BlockPos pos) {
        try {
            return nearestHive.invoke(myrmexData.invoke(null, world), pos, 500) != null;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static boolean isFarEnoughFromSpawn(WorldServer world, int x, int z, Settings s) {
        BlockPos spawn = world.getSpawnPoint();
        double dx = spawn.getX() - x;
        double dz = spawn.getZ() - z;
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

    /**
     * The config, spawn distance and dimension conditions of a structure
     */
    private static boolean isAllowed(Settings s, Kind kind, boolean far, boolean structuresBlacklisted, boolean dragonsBlacklisted) {
        switch (kind) {
            case GORGON_TEMPLE:
                return s.gorgons && !structuresBlacklisted;
            case SIREN_ISLAND:
                return s.sirens && far && !structuresBlacklisted;
            case CYCLOPS_CAVE:
                return s.cyclopsCaves && far && !structuresBlacklisted;
            case PIXIE_VILLAGE:
                return s.pixies && far && !structuresBlacklisted;
            case FIRE_DRAGON_ROOST:
            case ICE_DRAGON_ROOST:
                return s.roosts && far && !dragonsBlacklisted;
            case FIRE_DRAGON_CAVE:
            case ICE_DRAGON_CAVE:
                return s.dens && far && !dragonsBlacklisted;
            case MYRMEX_HIVE:
                return s.myrmex && far && !structuresBlacklisted;
            case MAUSOLEUM:
                return s.mausoleums && !structuresBlacklisted;
            case HYDRA_CAVE:
                return s.hydraCaves && far && !structuresBlacklisted;
            default:
                return false;
        }
    }

    /**
     * The biome conditions of a structure
     */
    /**
     * The RotN edition's list of biomes for pixie villages, null in versions without one
     */
    private static volatile PixieBiomes pixieBiomes;

    /**
     * The RotN edition replaces 1.9.1's spooky or magical forests with a config list of biome names, a whitelist or
     * a blacklist (by default a whitelist of roofed forests and Biomes O' Plenty's ominous woods and mystic grove),
     * as IceAndFireCoreUtils#blackOrWhitelistCheck reads it
     */
    private static final class PixieBiomes {

        final ResourceLocation[] names;
        final boolean whitelist;

        PixieBiomes(String[] names, boolean whitelist) {
            this.names = new ResourceLocation[names == null ? 0 : names.length];
            for (int i = 0; i < this.names.length; i++) {
                this.names[i] = new ResourceLocation(names[i]);
            }
            this.whitelist = whitelist;
        }

        boolean allows(Biome biome) {
            ResourceLocation name = biome.getRegistryName();
            for (ResourceLocation listed : names) {
                if (listed.equals(name)) {
                    return whitelist;
                }
            }
            return !whitelist;
        }

    }

    private static boolean biomeAllows(Kind kind, Biome biome) {
        switch (kind) {
            case GORGON_TEMPLE:
            case CYCLOPS_CAVE:
                return has(biome, Type.BEACH);
            case SIREN_ISLAND:
                return has(biome, Type.OCEAN) && !has(biome, Type.COLD);
            case PIXIE_VILLAGE:
                return pixieBiomes != null ? pixieBiomes.allows(biome) : has(biome, Type.FOREST) && (has(biome, Type.SPOOKY) || has(biome, Type.MAGICAL));
            case FIRE_DRAGON_ROOST:
                return isWarm(biome) && biome != Biomes.ICE_PLAINS;
            case ICE_DRAGON_ROOST:
            case MAUSOLEUM:
                return isSnowy(biome);
            case FIRE_DRAGON_CAVE:
                return isWarm(biome) && !has(biome, Type.BEACH);
            case ICE_DRAGON_CAVE:
                return isSnowy(biome) && !has(biome, Type.BEACH);
            case MYRMEX_HIVE:
                return has(biome, Type.JUNGLE) || has(biome, Type.HOT) && has(biome, Type.DRY) && has(biome, Type.SANDY);
            case HYDRA_CAVE:
                return has(biome, Type.SWAMP);
            default:
                return false;
        }
    }

    private static boolean has(Biome biome, Type type) {
        return BiomeDictionary.hasType(biome, type);
    }

    private static boolean isSnowy(Biome biome) {
        return has(biome, Type.COLD) && has(biome, Type.SNOWY);
    }

    /**
     * The biome conditions shared by fire roosts and fire caves
     */
    private static boolean isWarm(Biome biome) {
        return !biome.getEnableSnow() && biome.getDefaultTemperature() > 0.0F && !has(biome, Type.COLD) && !has(biome, Type.SNOWY)
                && !has(biome, Type.WET) && !has(biome, Type.OCEAN) && !has(biome, Type.RIVER);
    }

    /**
     * What the chain depends on in one chunk besides the random: the biome, the dimension and the spawn distance
     */
    private static final class Context {

        final Settings s;
        final Biome biome;
        final boolean far;
        final boolean structuresBlacklisted;
        final boolean dragonsBlacklisted;

        Context(Settings s, Biome biome, int dimension, boolean far) {
            this.s = s;
            this.biome = biome;
            this.far = far;
            structuresBlacklisted = s.isBlacklisted(dimension, false);
            dragonsBlacklisted = s.isBlacklisted(dimension, true);
        }

        boolean has(Type type) {
            return IceAndFirePrediction.has(biome, type);
        }

        boolean isSnowy() {
            return IceAndFirePrediction.isSnowy(biome);
        }

        boolean isSpookyForest() {
            return biomeAllows(Kind.PIXIE_VILLAGE, biome);
        }

        boolean isWarm() {
            return IceAndFirePrediction.isWarm(biome);
        }

        /**
         * Whether the structure can generate in this chunk at all, whatever the rolls
         */
        boolean possible(Kind kind) {
            return isAllowed(s, kind, far, structuresBlacklisted, dragonsBlacklisted) && biomeAllows(kind, biome);
        }

        /**
         * The structure generates here; what it rolls depends on terrain, so whatever comes after it is unknown
         */
        Prediction[] generated(Prediction[] result, Kind kind, BlockPos position) {
            result[kind.ordinal()] = Prediction.at(position);
            return unknownFrom(result, kind.ordinal() + 1);
        }

        Prediction[] unknownFrom(Prediction[] result, Kind first) {
            return unknownFrom(result, first.ordinal());
        }

        private Prediction[] unknownFrom(Prediction[] result, int from) {
            for (int i = from; i < KINDS.length; i++) {
                result[i] = possible(KINDS[i]) ? Prediction.UNKNOWN : Prediction.NONE;
            }
            return result;
        }

    }

    private static final class Settings {

        final boolean onSuperflat;
        final int spawnDistance;
        final int dreadlands;
        final boolean useBlacklist;
        final int[] dragonBlacklist, dragonWhitelist, structureBlacklist, structureWhitelist;
        final boolean gorgons, sirens, cyclopsCaves, wanderingCyclops, pixies, roosts, skeletons, hippocampus, seaSerpents, birds, dens,
                silverOre, sapphireOre, myrmex, mausoleums, hydraCaves;
        final int gorgonsChance, sirenChance, cyclopsCaveChance, wanderingCyclopsChance, pixiesChance, roostChance, skeletonChance,
                hippocampusChance, seaSerpentChance, birdChance, denChance, myrmexChance, mausoleumChance, hydraChance;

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
            silverOre = c.bool("generateSilverOre");
            sapphireOre = c.bool("generateSapphireOre");
            // Ice and Fire itself would crash on a chance below 1
            myrmex = c.bool("generateMyrmexColonies") && c.integer("myrmexColonyGenChance") > 0;
            myrmexChance = Math.max(1, c.integer("myrmexColonyGenChance"));
            mausoleums = c.bool("generateMausoleums");
            mausoleumChance = c.integer("generateMausoleumChance");
            hydraCaves = c.bool("generateHydraCaves");
            hydraChance = c.integer("generateHydraChance");
            pixieBiomes = c.has("pixieVillageBiomeBlacklist")
                    ? new PixieBiomes(c.strings("pixieVillageBiomeBlacklist"), c.bool("pixieVillageBiomeBlacklistIsWhitelist")) : null;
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
