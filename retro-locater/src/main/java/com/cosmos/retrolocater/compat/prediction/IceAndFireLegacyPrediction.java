package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.util.ChunkCache;
import net.minecraft.init.Biomes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Ice and Fire up to 1.7.1, still shipped by RLCraft 2.9.3: its structures come from StructureGenerator#generate,
 * before WorldGenEvents took over in later versions (and before the RLCraft edition rewrote it). Like 1.9.1, every
 * structure, mob and ore rolls on the same random, each only when its biome matches, so the chain is replayed once
 * per chunk for all structures. What differs from 1.9.1: the order, no hydra caves, mausoleums or wandering cyclopes,
 * no dimension lists for anything but dragons, slightly different biome rules for dragons, and the gorgon temple:
 * <ul>
 * <li>its roll only happens where the block under the chunk's surface is a full block. That isn't known before the
 * chunk generates, so it is taken from the biome: water in oceans and rivers, solid ground elsewhere (a lake or a
 * shore at the very center gets it wrong, and everything after it in that chunk too)</li>
 * <li>after the roll it only rotates and mirrors the template, two rolls whatever the terrain, so unlike other
 * structures the rolls after it are still known; the temple itself is only placed where the ground under its center
 * and four corners is solid, which is rarely the case on a beach</li>
 * </ul>
 * The other limits are 1.9.1's: once another structure generates in a chunk the rolls after it depend on terrain;
 * so do those after hippocampi and sea serpents; cyclops caves need solid ground and fire dragon caves can't see the
 * sky, assumed to hold; snow villages roll on an unseeded random and are assumed not to generate.
 */
public final class IceAndFireLegacyPrediction {

    /**
     * In StructureGenerator order. Recorded ids: the generators' class names, and the gorgon temple's template.
     */
    private enum Kind {
        GORGON_TEMPLE("gorgon_temple", 56, Reliability.VERY_LOW),
        SIREN_ISLAND("WorldGenSirenIsland", 40, Reliability.HIGH),
        CYCLOPS_CAVE("WorldGenCyclopsCave", 40, Reliability.LOW),
        PIXIE_VILLAGE("MapGenPixieVillage", 48, Reliability.HIGH),
        FIRE_DRAGON_ROOST("WorldGenFireDragonRoosts", 40, Reliability.MEDIUM),
        ICE_DRAGON_ROOST("WorldGenIceDragonRoosts", 40, Reliability.HIGH),
        FIRE_DRAGON_CAVE("WorldGenFireDragonCave", Predictions.MATCH_DISTANCE, Reliability.HIGH),
        ICE_DRAGON_CAVE("WorldGenIceDragonCave", Predictions.MATCH_DISTANCE, Reliability.HIGH),
        MYRMEX_HIVE("WorldGenMyrmexHive", 48, Reliability.MEDIUM, true);

        final String id;
        final int matchDistance;
        /**
         * How often predictions were really there in testing, see docs/reliability.md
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
    private static final String TESTED_LOGIC = "c20cf1e490b7d16a";
    private static final String[] TESTED_METHODS = {
            "com.github.alexthe666.iceandfire.event.StructureGenerator#generate",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isDimensionBlacklisted",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isFarEnoughFromSpawn"
    };

    private static final String MOD_ID = "iceandfire";
    private static final String TESTED_VERSION = "1.7.1";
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

    private IceAndFireLegacyPrediction() throws ReflectiveOperationException {
        config = Reflect.staticObject("com.github.alexthe666.iceandfire.IceAndFire", "CONFIG");
        settings = new Settings(config);
        settingsTime = System.currentTimeMillis();
        Class<?> data = Class.forName("com.github.alexthe666.iceandfire.world.MyrmexWorldData");
        myrmexData = data.getMethod("get", World.class);
        nearestHive = data.getMethod("getNearestHive", BlockPos.class, int.class);
    }

    /**
     * Whether the loaded Ice and Fire places its structures from StructureGenerator without being the RLCraft
     * edition
     */
    public static boolean isPresent() {
        return IceAndFireRLCraftPrediction.hasClass(IceAndFireRLCraftPrediction.GENERATOR)
                && !IceAndFireRLCraftPrediction.hasClass(IceAndFireRLCraftPrediction.LIGHTNING_CAVE);
    }

    public static void register() {
        try {
            IceAndFireLegacyPrediction prediction = new IceAndFireLegacyPrediction();
            for (Kind kind : KINDS) {
                Predictions.Builder builder = Predictions.define(kind.id).matchDistance(kind.matchDistance).reliability(kind.reliability)
                        .testedWith(MOD_ID, TESTED_VERSION).logic(TESTED_LOGIC, TESTED_METHODS).possibleIn(world -> prediction.canGenerateIn(world, kind));
                if (kind.dependsOnExploration) {
                    builder.dependsOnExploration();
                }
                builder.register((world, x, z) -> prediction.predict(world, x, z, kind));
            }
            Predictions.onClearCaches(prediction::clearCache);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            Predictions.warnUnsupported("Ice and Fire", e);
        }
    }

    /**
     * Whether the structure can generate anywhere in this world: its config, the dragons' dimension list, and a
     * biome it needs in the dimension
     */
    private boolean canGenerateIn(WorldServer world, Kind kind) {
        Settings s = settings();
        return isAllowed(s, kind, true, s.isDragonBlacklisted(world.provider.getDimension()))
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
        if (!isAllowed(s, kind, isFarEnoughFromSpawn(world, x, z, s), s.isDragonBlacklisted(world.provider.getDimension()))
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
     * StructureGenerator#generate for one chunk, in order
     */
    private Prediction[] replay(WorldServer world, int chunkX, int chunkZ) {
        Settings s = settings();
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        Context c = new Context(s, Predictions.biomeAt(world, x, z), s.isDragonBlacklisted(world.provider.getDimension()),
                isFarEnoughFromSpawn(world, x, z, s));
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

        // Rolled only on a full block with air above, before the biome is looked at
        if (s.gorgons && c.far && c.isSurfaceSolid() && random.nextInt(s.gorgonsChance + 1) == 0 && c.has(Type.BEACH)) {
            // Rotation and mirror, then the template is placed (if the ground under it is solid) without rolling
            random.nextInt(4);
            random.nextInt(3);
            result[Kind.GORGON_TEMPLE.ordinal()] = Prediction.at(surface);
        }
        if (s.sirens && c.far && c.has(Type.OCEAN) && !c.has(Type.COLD) && random.nextInt(s.sirenChance + 1) == 0) {
            return c.generated(result, Kind.SIREN_ISLAND, surface);
        }
        if (s.cyclopsCaves && c.far && c.has(Type.BEACH) && random.nextInt(s.cyclopsChance + 1) == 0) {
            // Needs solid ground at the surface
            return c.generated(result, Kind.CYCLOPS_CAVE, surface);
        }
        if (s.pixies && c.far && c.isSpookyForest() && random.nextInt(s.pixiesChance + 1) == 0) {
            return c.generated(result, Kind.PIXIE_VILLAGE, surface);
        }
        if (s.roosts && c.far && !c.dragonsBlacklisted) {
            boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN) && !c.has(Type.SNOWY);
            int chance = (hills ? s.roostChance : s.roostChance * 2) + 1;
            if (isFireRoostBiome(c.biome) && random.nextInt(chance) == 0) {
                return c.generated(result, Kind.FIRE_DRAGON_ROOST, surface);
            }
            if (c.isSnowy() && random.nextInt(chance) == 0) {
                return c.generated(result, Kind.ICE_DRAGON_ROOST, surface);
            }
        }
        if (s.skeletons) {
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
            // The loop bound is rolled again on every iteration
            for (int i = 0; i < 4 + random.nextInt(4); i++) {
                random.nextInt(10);
                random.nextInt(10);
            }
        }
        if (s.dens && c.far && !c.dragonsBlacklisted) {
            boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN);
            int chance = (hills ? s.denChance : s.denChance * 2) + 1;
            if (isFireCaveBiome(c.biome) && random.nextInt(chance) == 0) {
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
                && (c.has(Type.JUNGLE) || c.has(Type.HOT) && c.has(Type.DRY) && c.has(Type.SANDY))) {
            return c.generated(result, Kind.MYRMEX_HIVE, surface);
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

    /**
     * StructureGenerator#isFarEnoughFromSpawn
     */
    private static boolean isFarEnoughFromSpawn(WorldServer world, int x, int z, Settings s) {
        if (s.spawnDistance == 0) {
            return true;
        }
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
    private static boolean isAllowed(Settings s, Kind kind, boolean far, boolean dragonsBlacklisted) {
        switch (kind) {
            case GORGON_TEMPLE:
                return s.gorgons && far;
            case SIREN_ISLAND:
                return s.sirens && far;
            case CYCLOPS_CAVE:
                return s.cyclopsCaves && far;
            case PIXIE_VILLAGE:
                return s.pixies && far;
            case FIRE_DRAGON_ROOST:
            case ICE_DRAGON_ROOST:
                return s.roosts && far && !dragonsBlacklisted;
            case FIRE_DRAGON_CAVE:
            case ICE_DRAGON_CAVE:
                return s.dens && far && !dragonsBlacklisted;
            case MYRMEX_HIVE:
                return s.myrmex && far;
            default:
                return false;
        }
    }

    /**
     * The biome conditions of a structure
     */
    private static boolean biomeAllows(Kind kind, Biome biome) {
        switch (kind) {
            case GORGON_TEMPLE:
                return has(biome, Type.BEACH) && isSurfaceSolid(biome);
            case CYCLOPS_CAVE:
                return has(biome, Type.BEACH);
            case SIREN_ISLAND:
                return has(biome, Type.OCEAN) && !has(biome, Type.COLD);
            case PIXIE_VILLAGE:
                return has(biome, Type.FOREST) && (has(biome, Type.SPOOKY) || has(biome, Type.MAGICAL));
            case FIRE_DRAGON_ROOST:
                return isFireRoostBiome(biome);
            case ICE_DRAGON_ROOST:
                return isSnowy(biome);
            case FIRE_DRAGON_CAVE:
                return isFireCaveBiome(biome);
            case ICE_DRAGON_CAVE:
                return isSnowy(biome) && !has(biome, Type.BEACH);
            case MYRMEX_HIVE:
                return has(biome, Type.JUNGLE) || has(biome, Type.HOT) && has(biome, Type.DRY) && has(biome, Type.SANDY);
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
     * Whether the block under the surface at the chunk's center is a full one, as far as the biome tells: water (or
     * ice) in oceans and rivers isn't
     */
    private static boolean isSurfaceSolid(Biome biome) {
        return !has(biome, Type.OCEAN) && !has(biome, Type.RIVER);
    }

    private static boolean isFireRoostBiome(Biome biome) {
        return !biome.getEnableSnow() && biome.getDefaultTemperature() > -0.5F && biome != Biomes.ICE_PLAINS && !has(biome, Type.SNOWY)
                && !has(biome, Type.WET) && !has(biome, Type.OCEAN) && !has(biome, Type.RIVER);
    }

    private static boolean isFireCaveBiome(Biome biome) {
        return !biome.getEnableSnow() && biome.getDefaultTemperature() > -0.5F && !has(biome, Type.COLD) && !has(biome, Type.SNOWY)
                && !has(biome, Type.WET) && !has(biome, Type.OCEAN) && !has(biome, Type.RIVER) && !has(biome, Type.BEACH);
    }

    /**
     * What the chain depends on in one chunk besides the random: the biome, the dimension and the spawn distance
     */
    private static final class Context {

        final Settings s;
        final Biome biome;
        final boolean far;
        final boolean dragonsBlacklisted;

        Context(Settings s, Biome biome, boolean dragonsBlacklisted, boolean far) {
            this.s = s;
            this.biome = biome;
            this.far = far;
            this.dragonsBlacklisted = dragonsBlacklisted;
        }

        boolean has(Type type) {
            return IceAndFireLegacyPrediction.has(biome, type);
        }

        boolean isSnowy() {
            return IceAndFireLegacyPrediction.isSnowy(biome);
        }

        boolean isSpookyForest() {
            return biomeAllows(Kind.PIXIE_VILLAGE, biome);
        }

        boolean isSurfaceSolid() {
            return IceAndFireLegacyPrediction.isSurfaceSolid(biome);
        }

        /**
         * Whether the structure can generate in this chunk at all, whatever the rolls
         */
        boolean possible(Kind kind) {
            return isAllowed(s, kind, far, dragonsBlacklisted) && biomeAllows(kind, biome);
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

        final int spawnDistance;
        final boolean useBlacklist;
        final int[] dragonBlacklist, dragonWhitelist;
        final boolean gorgons, sirens, cyclopsCaves, pixies, roosts, skeletons, hippocampus, seaSerpents, birds, dens, silverOre, sapphireOre,
                myrmex;
        final int gorgonsChance, sirenChance, cyclopsChance, pixiesChance, roostChance, skeletonChance, hippocampusChance, seaSerpentChance,
                birdChance, denChance, myrmexChance;

        Settings(Reflect c) throws ReflectiveOperationException {
            spawnDistance = c.integer("dangerousWorldGenDistanceLimit");
            useBlacklist = c.bool("useDimensionBlackList");
            dragonBlacklist = c.ints("dragonBlacklistedDimensions");
            dragonWhitelist = c.ints("dragonWhitelistedDimensions");
            gorgons = c.bool("spawnGorgons");
            gorgonsChance = c.integer("spawnGorgonsChance");
            sirens = c.bool("generateSirenIslands");
            sirenChance = c.integer("generateSirenChance");
            cyclopsCaves = c.bool("generateCyclopsCaves");
            cyclopsChance = c.integer("spawnCyclopsChance");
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
        }

        /**
         * StructureGenerator#isDimensionBlacklisted for dragons
         */
        boolean isDragonBlacklisted(int dimension) {
            int[] list = useBlacklist ? dragonBlacklist : dragonWhitelist;
            for (int listed : list) {
                if (listed == dimension) {
                    return useBlacklist;
                }
            }
            return !useBlacklist;
        }

    }

}
