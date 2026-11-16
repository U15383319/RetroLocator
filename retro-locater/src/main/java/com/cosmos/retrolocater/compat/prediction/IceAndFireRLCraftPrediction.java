package com.cosmos.retrolocater.compat.prediction;

import com.cosmos.retrolocater.api.Reliability;
import com.cosmos.retrolocater.util.ChunkCache;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Ice and Fire: RLCraft Edition (2.2.9), the fork RLCraft ships. Its StructureGenerator rewrote 1.9.1's chain:
 * a different order, most structures roll before their biome is checked, lightning dragons, and dragon biomes,
 * types and chances set in the config by biome name. Replayed the same way as {@link IceAndFirePrediction}, with
 * the same limits: structures after one that generates in a chunk are unknown, "far from the last one" checks are
 * assumed true, and so are terrain checks that only decide whether rolls are used (a dragon cave's spot can't see
 * the sky, a wandering cyclops doesn't stand in water).
 * <p>
 * Before mausoleums were added (2.0.9, in RLCraft Dregora) the chain lacks their roll, and the wandering cyclops
 * rolls its chance plus one and its variant before its sheep; the "far from the last one" checks, assumed true
 * anyway, only exist for cyclopes. Told apart by the mausoleum's generator class.
 */
public final class IceAndFireRLCraftPrediction {

    static final String GENERATOR = "com.github.alexthe666.iceandfire.event.StructureGenerator";
    static final String LIGHTNING_CAVE = "com.github.alexthe666.iceandfire.structures.WorldGenLightningDragonCave";
    private static final String MAUSOLEUM = "com.github.alexthe666.iceandfire.structures.WorldGenMausoleum";
    private static final String CONFIG = "com.github.alexthe666.iceandfire.IceAndFireConfig";
    private static final String TESTED_VERSION = "2.2.9";
    /**
     * The same methods in the version before mausoleums, tested with 2.0.9
     */
    private static final String EARLY_VERSION = "2.0.9";
    private static final String EARLY_LOGIC = "589b841dad5a6b2c";

    /**
     * The methods replayed below and their fingerprint in the tested version, see LogicFingerprint
     */
    private static final String TESTED_LOGIC = "88558cabca7f6923";
    private static final String[] TESTED_METHODS = {
            "com.github.alexthe666.iceandfire.event.StructureGenerator#generate",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isFarEnoughFromSpawn",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#genAllowedInDim",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isDragonGenAllowedInDim",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isMyrmexGenAllowedInBiome",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#isDragonGenAllowedInBiome",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#doesBiomeMatchTypeInSet",
            "com.github.alexthe666.iceandfire.event.StructureGenerator#getDragonGenType"
    };

    private static final int CACHED_REGIONS = 4096;

    private enum Dragon {
        FIRE, ICE, LIGHTNING
    }

    /**
     * In StructureGenerator order
     */
    private enum Kind {
        GORGON_TEMPLE("gorgon_temple", 56, Reliability.VERY_LOW, Reliability.VERY_LOW),
        MAUSOLEUM("WorldGenMausoleum", 48, Reliability.MEDIUM, Reliability.MEDIUM),
        SIREN_ISLAND("WorldGenSirenIsland", 40, Reliability.MEDIUM, Reliability.HIGH),
        CYCLOPS_CAVE("WorldGenCyclopsCave", 40, Reliability.VERY_LOW, Reliability.VERY_LOW),
        PIXIE_VILLAGE("MapGenPixieVillage", 48, Reliability.HIGH, Reliability.HIGH),
        HYDRA_CAVE("WorldGenHydraCave", 40, Reliability.LOW, Reliability.VERY_LOW),
        FIRE_DRAGON_ROOST("WorldGenFireDragonRoost", 40, Reliability.MEDIUM, Reliability.HIGH),
        ICE_DRAGON_ROOST("WorldGenIceDragonRoost", 40, Reliability.HIGH, Reliability.HIGH),
        LIGHTNING_DRAGON_ROOST("WorldGenLightningDragonRoost", 40, Reliability.HIGH, Reliability.HIGH),
        FIRE_DRAGON_CAVE("WorldGenFireDragonCave", Predictions.MATCH_DISTANCE, Reliability.MEDIUM, Reliability.HIGH),
        ICE_DRAGON_CAVE("WorldGenIceDragonCave", Predictions.MATCH_DISTANCE, Reliability.HIGH, Reliability.HIGH),
        LIGHTNING_DRAGON_CAVE("WorldGenLightningDragonCave", Predictions.MATCH_DISTANCE, Reliability.MEDIUM, Reliability.HIGH),
        MYRMEX_HIVE("WorldGenMyrmexHive", 48, Reliability.MEDIUM, Reliability.MEDIUM, true);

        final String id;
        final int matchDistance;
        /**
         * How often predictions were really there in testing, see the README
         */
        final Reliability reliability;
        /**
         * The same in 2.0.9, which has none of the "far from the last one" checks the replay assumes true, so
         * several structures come out more often there
         */
        final Reliability earlyReliability;
        /**
         * Myrmex hives: only the first of the candidates within 500 blocks of each other generates
         */
        final boolean dependsOnExploration;

        Kind(String name, int matchDistance, Reliability reliability, Reliability earlyReliability) {
            this(name, matchDistance, reliability, earlyReliability, false);
        }

        Kind(String name, int matchDistance, Reliability reliability, Reliability earlyReliability, boolean dependsOnExploration) {
            this.id = "iceandfire:" + name;
            this.matchDistance = matchDistance;
            this.reliability = reliability;
            this.earlyReliability = earlyReliability;
            this.dependsOnExploration = dependsOnExploration;
        }
    }

    private static final Kind[] KINDS = Kind.values();
    private static final Kind[] ROOSTS = {Kind.FIRE_DRAGON_ROOST, Kind.ICE_DRAGON_ROOST, Kind.LIGHTNING_DRAGON_ROOST};
    private static final Kind[] CAVES = {Kind.FIRE_DRAGON_CAVE, Kind.ICE_DRAGON_CAVE, Kind.LIGHTNING_DRAGON_CAVE};
    private static final Prediction[] NOTHING = new Prediction[KINDS.length];

    static {
        Arrays.fill(NOTHING, Prediction.NONE);
    }

    /**
     * Whether the loaded version has mausoleums (2.2.9) or not (2.0.9)
     */
    private final boolean hasMausoleums;
    private final Reflect worldGen;
    private final Reflect spawning;
    private final Map<String, Method> getters = new HashMap<>();
    private final Method myrmexData;
    private final Method nearestHive;
    private volatile Settings settings;
    private volatile long settingsTime;
    private final Map<Integer, ChunkCache<Prediction[]>> chains = new HashMap<>();

    private IceAndFireRLCraftPrediction() throws ReflectiveOperationException {
        hasMausoleums = hasClass(MAUSOLEUM);
        worldGen = Reflect.staticObject(CONFIG, "WORLDGEN");
        spawning = Reflect.staticObject(CONFIG, "ENTITY_SPAWNING");
        Class<?> config = Class.forName(CONFIG);
        for (String getter : new String[]{"getDragonDisabledNames", "getDragonDisabledTypes", "getFireDragonEnabledNames", "getIceDragonEnabledNames",
                "getLightningDragonEnabledNames", "getFireDragonEnabledTypes", "getIceDragonEnabledTypes", "getLightningDragonEnabledTypes",
                "getFireDragonDisabledTypes", "getIceDragonDisabledTypes", "getLightningDragonDisabledTypes", "getDragonRoostChance",
                "getDragonDenChance", "getMyrmexDisabledNames", "getMyrmexDisabledTypes"}) {
            getters.put(getter, config.getMethod(getter));
        }
        Class<?> data = Class.forName("com.github.alexthe666.iceandfire.world.MyrmexWorldData");
        myrmexData = data.getMethod("get", World.class);
        nearestHive = data.getMethod("getNearestHive", BlockPos.class, int.class);
        settings = new Settings(this);
        settingsTime = System.currentTimeMillis();
    }

    /**
     * Whether the loaded Ice and Fire is the RLCraft edition: its StructureGenerator and lightning dragons. Ice and
     * Fire up to 1.7.1 has a StructureGenerator too, but no lightning dragons, see IceAndFireLegacyPrediction.
     */
    public static boolean isPresent() {
        return hasClass(GENERATOR) && hasClass(LIGHTNING_CAVE);
    }

    static boolean hasClass(String name) {
        try {
            Class.forName(name, false, IceAndFireRLCraftPrediction.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void register() {
        try {
            IceAndFireRLCraftPrediction prediction = new IceAndFireRLCraftPrediction();
            for (Kind kind : KINDS) {
                if (kind == Kind.MAUSOLEUM && !prediction.hasMausoleums) {
                    continue;
                }
                Predictions.Builder builder = Predictions.define(kind.id).matchDistance(kind.matchDistance)
                        .reliability(prediction.hasMausoleums ? kind.reliability : kind.earlyReliability)
                        .testedWith("iceandfire", prediction.hasMausoleums ? TESTED_VERSION : EARLY_VERSION)
                        .logic(prediction.hasMausoleums ? TESTED_LOGIC : EARLY_LOGIC, TESTED_METHODS)
                        .possibleIn(world -> prediction.canGenerateIn(world, kind));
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

    private synchronized void clearCache() {
        chains.clear();
    }

    private boolean canGenerateIn(WorldServer world, Kind kind) {
        Settings s = settings();
        int dimension = world.provider.getDimension();
        return s.chunkGenAllowed(dimension) && s.isEnabled(kind) && (!isDragon(kind) || s.dragonDimensionAllowed(dimension))
                && Predictions.mayHaveBiome(world, biome -> s.biomeAllows(kind, biome));
    }

    private Prediction predict(WorldServer world, int chunkX, int chunkZ, Kind kind) {
        Settings s = settings();
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        if (!canGenerateIn(world, kind) || !isFarEnoughFromSpawn(world, x, z, s) || !CoarseBiomes.mayBe(world, x, z, biome -> s.biomeAllows(kind, biome))) {
            return Prediction.NONE;
        }
        ChunkCache<Prediction[]> cache;
        synchronized (this) {
            cache = chains.computeIfAbsent(world.provider.getDimension(), k -> new ChunkCache<>(NOTHING, CACHED_REGIONS));
        }
        Prediction[] chain = cache.get(chunkX, chunkZ);
        if (chain == null) {
            chain = replay(world, chunkX, chunkZ, s);
            cache.put(chunkX, chunkZ, chain);
        }
        return chain[kind.ordinal()];
    }

    /**
     * StructureGenerator#generate for one chunk, in order, up to the last structure in it (myrmex hives)
     */
    private Prediction[] replay(WorldServer world, int chunkX, int chunkZ, Settings s) {
        int x = chunkX * 16 + 8;
        int z = chunkZ * 16 + 8;
        if (!s.chunkGenAllowed(world.provider.getDimension()) || !isFarEnoughFromSpawn(world, x, z, s)) {
            return NOTHING;
        }
        Biome biome = Predictions.biomeAt(world, x, z);
        Context c = new Context(s, biome, s.dragonDimensionAllowed(world.provider.getDimension()));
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

        if (s.gorgons && random.nextInt(s.gorgonChance) == 0 && c.has(Type.BEACH)) {
            // Needs solid ground, then rolls its rotation and mirroring
            return c.generated(result, Kind.GORGON_TEMPLE, surface);
        }
        if (s.mausoleums && c.cold && c.snowy && random.nextInt(s.mausoleumChance) == 0) {
            return c.generated(result, Kind.MAUSOLEUM, surface);
        }
        if (s.sirens && random.nextInt(s.sirenChance) == 0 && c.has(Type.OCEAN) && !c.cold) {
            return c.generated(result, Kind.SIREN_ISLAND, surface);
        }
        if (s.cyclopsCaves && random.nextInt(s.cyclopsChance) == 0 && c.has(Type.BEACH)) {
            return c.generated(result, Kind.CYCLOPS_CAVE, surface);
        }
        if (s.wanderingCyclops && c.has(Type.PLAINS) && !c.snowy && !c.cold
                && random.nextInt(hasMausoleums ? s.wanderingCyclopsChance : s.wanderingCyclopsChance + 1) == 0) {
            // Assumed not to stand in water; sheep first, then the cyclops' variant (the other way round in 2.0.9)
            if (!hasMausoleums) {
                random.nextInt(3);
            }
            for (int i = 0; i < 3 + random.nextInt(3); i++) {
                EntitySheep.getRandomSheepColor(random);
            }
            if (hasMausoleums) {
                random.nextInt(3);
            }
        }
        if (s.pixies && random.nextInt(s.pixieChance) == 0 && c.has(Type.FOREST) && (c.has(Type.SPOOKY) || c.has(Type.MAGICAL))) {
            return c.generated(result, Kind.PIXIE_VILLAGE, surface);
        }
        if (s.hydras && random.nextInt(s.hydraChance) == 0 && c.has(Type.SWAMP)) {
            return c.generated(result, Kind.HYDRA_CAVE, surface);
        }
        if ((s.roosts || s.dens) && c.dragonsHere()) {
            Dragon dragon = c.dragon;
            if (s.roosts) {
                Integer chance = s.roostChances.get(c.name);
                if (chance == null) {
                    boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN) && !c.snowy;
                    chance = hills ? s.roostChance : s.roostChance * 2;
                }
                if (random.nextInt(chance) == 0) {
                    return c.generated(result, ROOSTS[dragon.ordinal()], surface);
                }
            }
            if (s.dens && !c.has(Type.BEACH) && !c.has(Type.OCEAN)) {
                int y = 20 + random.nextInt(20);
                // The spot is assumed not to see the sky
                Integer chance = s.denChances.get(c.name);
                if (chance == null) {
                    boolean hills = c.has(Type.HILLS) || c.has(Type.MOUNTAIN);
                    chance = hills ? s.denChance : s.denChance * 2;
                }
                if (random.nextInt(chance) == 0) {
                    return c.generated(result, CAVES[dragon.ordinal()], new BlockPos(x, y, z));
                }
            }
        }
        if (s.skeletons) {
            if (random.nextInt(s.skeletonChance) == 0 && c.has(Type.DRY) && c.has(Type.SANDY)) {
                random.nextInt(s.skeletonMaximumStage);
                random.nextInt(360);
            } else if (random.nextInt(s.skeletonChance) == 0 && c.cold && c.snowy) {
                random.nextInt(s.skeletonMaximumStage);
                random.nextInt(360);
            }
        }
        if (s.seaSerpents && random.nextInt(s.seaSerpentChance) == 0 && c.has(Type.OCEAN)) {
            // How many more rolls depends on where the water is
            return c.unknownFrom(result, Kind.MYRMEX_HIVE.ordinal());
        }
        if (s.birds && random.nextInt(s.birdChance) == 0 && c.has(Type.SWAMP)) {
            for (int i = 0; i < 4 + random.nextInt(4); i++) {
                random.nextInt(11);
                random.nextInt(11);
            }
        }
        if (s.myrmex && s.myrmexAllowed(c.types, c.name) && random.nextInt(s.myrmexChance) == 0
                && (c.has(Type.JUNGLE) || c.has(Type.HOT) && c.has(Type.DRY) && c.has(Type.SANDY)) && !hasHiveNear(world, surface)) {
            return c.generated(result, Kind.MYRMEX_HIVE, surface);
        }
        return result;
    }

    private boolean hasHiveNear(WorldServer world, BlockPos pos) {
        try {
            return nearestHive.invoke(myrmexData.invoke(null, world), pos, 500) != null;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static boolean isFarEnoughFromSpawn(WorldServer world, int x, int z, Settings s) {
        if (s.spawnDistance == 0) {
            return true;
        }
        BlockPos spawn = world.getSpawnPoint();
        double dx = spawn.getX() - x;
        double dz = spawn.getZ() - z;
        return dx * dx + dz * dz > (double) s.spawnDistance * s.spawnDistance;
    }

    private static boolean isDragon(Kind kind) {
        return kind.ordinal() >= Kind.FIRE_DRAGON_ROOST.ordinal() && kind.ordinal() <= Kind.LIGHTNING_DRAGON_CAVE.ordinal();
    }

    private static String name(Biome biome) {
        ResourceLocation id = biome.getRegistryName();
        return id != null ? id.toString() : "";
    }

    private static boolean anyOf(Set<Type> types, Set<Type> listed) {
        for (Type type : listed) {
            if (types.contains(type)) {
                return true;
            }
        }
        return false;
    }

    private Settings settings() {
        if (System.currentTimeMillis() - settingsTime > 1000) {
            try {
                settings = new Settings(this);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Keep the last settings that could be read
            }
            settingsTime = System.currentTimeMillis();
        }
        return settings;
    }

    /**
     * What the chain depends on in one chunk besides the random
     */
    private static final class Context {

        final Settings s;
        final Biome biome;
        final String name;
        final Set<Type> types;
        final boolean cold;
        final boolean snowy;
        final boolean dragonDimension;
        final Dragon dragon;

        Context(Settings s, Biome biome, boolean dragonDimension) {
            this.s = s;
            this.biome = biome;
            name = name(biome);
            types = BiomeDictionary.getTypes(biome);
            cold = types.contains(Type.COLD);
            snowy = types.contains(Type.SNOWY);
            this.dragonDimension = dragonDimension;
            dragon = s.dragonType(types, biome, name, cold, snowy);
        }

        boolean has(Type type) {
            return types.contains(type);
        }

        /**
         * The dragon roost and cave conditions shared by all kinds of dragons
         */
        boolean dragonsHere() {
            return dragonDimension && s.dragonBiomeAllowed(types, name) && dragon != null;
        }

        boolean possible(Kind kind) {
            return s.isEnabled(kind) && (!isDragon(kind) || dragonDimension) && s.biomeAllows(kind, biome);
        }

        Prediction[] generated(Prediction[] result, Kind kind, BlockPos position) {
            result[kind.ordinal()] = Prediction.at(position);
            return unknownFrom(result, kind.ordinal() + 1);
        }

        Prediction[] unknownFrom(Prediction[] result, int from) {
            for (int i = from; i < KINDS.length; i++) {
                result[i] = possible(KINDS[i]) ? Prediction.UNKNOWN : Prediction.NONE;
            }
            return result;
        }

    }

    private static final class Settings {

        final int[] chunkGenList;
        final boolean chunkGenWhitelist;
        final int[] dragonDimensionList;
        final boolean dragonDimensionWhitelist;
        final int spawnDistance;
        final boolean gorgons, mausoleums, sirens, cyclopsCaves, wanderingCyclops, pixies, hydras, roosts, dens, skeletons, myrmex, seaSerpents,
                birds;
        final int gorgonChance, mausoleumChance, sirenChance, cyclopsChance, wanderingCyclopsChance, pixieChance, hydraChance, roostChance, denChance,
                skeletonChance, skeletonMaximumStage, myrmexChance, seaSerpentChance, birdChance;
        final Set<String> dragonDisabledNames, fireNames, iceNames, lightningNames, myrmexDisabledNames;
        final Set<Type> dragonDisabledTypes, fireEnabledTypes, iceEnabledTypes, lightningEnabledTypes, fireDisabledTypes, iceDisabledTypes,
                lightningDisabledTypes, myrmexDisabledTypes;
        final Map<String, Integer> roostChances, denChances;

        Settings(IceAndFireRLCraftPrediction p) throws ReflectiveOperationException {
            Reflect w = p.worldGen;
            chunkGenList = w.ints("chunkGenBlacklist");
            chunkGenWhitelist = w.bool("chunkGenWhitelist");
            dragonDimensionList = w.ints("dragonDimensionBlacklistedDimensions");
            dragonDimensionWhitelist = w.bool("dragonDimensionWhitelist");
            spawnDistance = w.integer("dangerousWorldGenDistanceLimit");
            // A chance below 1 would crash Ice and Fire itself, so it can't be configured that way
            gorgons = w.bool("generateGorgonTemple") && w.integer("generateGorgonChance") > 0;
            gorgonChance = w.integer("generateGorgonChance");
            mausoleums = p.hasMausoleums && w.bool("generateMausoleums") && w.integer("generateMausoleumChance") > 0;
            mausoleumChance = p.hasMausoleums ? w.integer("generateMausoleumChance") : 0;
            sirens = w.bool("generateSirenIslands") && w.integer("generateSirenChance") > 0;
            sirenChance = w.integer("generateSirenChance");
            cyclopsCaves = w.bool("generateCyclopsCaves") && w.integer("generateCyclopsChance") > 0;
            cyclopsChance = w.integer("generateCyclopsChance");
            wanderingCyclops = w.bool("generateWanderingCyclops") && w.integer("generateWanderingCyclopsChance") > 0;
            wanderingCyclopsChance = w.integer("generateWanderingCyclopsChance");
            pixies = w.bool("generatePixieVillages") && w.integer("generatePixieChance") > 0;
            pixieChance = w.integer("generatePixieChance");
            hydras = w.bool("generateHydraCaves") && w.integer("generateHydrasChance") > 0;
            hydraChance = w.integer("generateHydrasChance");
            roosts = w.bool("generateDragonRoosts") && w.integer("generateDragonRoostChance") > 0;
            roostChance = w.integer("generateDragonRoostChance");
            dens = w.bool("generateDragonDens") && w.integer("generateDragonDenChance") > 0;
            denChance = w.integer("generateDragonDenChance");
            skeletons = w.bool("generateDragonSkeletons") && w.integer("generateDragonSkeletonChance") > 0 && w.integer("generateDragonSkeletonMaximumStage") > 0;
            skeletonChance = w.integer("generateDragonSkeletonChance");
            skeletonMaximumStage = w.integer("generateDragonSkeletonMaximumStage");
            myrmex = w.bool("generateMyrmexColonies") && w.integer("myrmexColonyGenChance") > 0;
            myrmexChance = w.integer("myrmexColonyGenChance");
            Reflect e = p.spawning;
            seaSerpents = e.bool("spawnSeaSerpents") && e.integer("seaSerpentSpawnChance") > 0;
            seaSerpentChance = e.integer("seaSerpentSpawnChance");
            birds = e.bool("spawnStymphalianBirds") && e.integer("stymphalianBirdSpawnChance") > 0;
            birdChance = e.integer("stymphalianBirdSpawnChance");
            dragonDisabledNames = strings(p, "getDragonDisabledNames");
            fireNames = strings(p, "getFireDragonEnabledNames");
            iceNames = strings(p, "getIceDragonEnabledNames");
            lightningNames = strings(p, "getLightningDragonEnabledNames");
            myrmexDisabledNames = strings(p, "getMyrmexDisabledNames");
            dragonDisabledTypes = types(p, "getDragonDisabledTypes");
            fireEnabledTypes = types(p, "getFireDragonEnabledTypes");
            iceEnabledTypes = types(p, "getIceDragonEnabledTypes");
            lightningEnabledTypes = types(p, "getLightningDragonEnabledTypes");
            fireDisabledTypes = types(p, "getFireDragonDisabledTypes");
            iceDisabledTypes = types(p, "getIceDragonDisabledTypes");
            lightningDisabledTypes = types(p, "getLightningDragonDisabledTypes");
            myrmexDisabledTypes = types(p, "getMyrmexDisabledTypes");
            roostChances = chances(p, "getDragonRoostChance");
            denChances = chances(p, "getDragonDenChance");
        }

        @SuppressWarnings("unchecked")
        private static Set<String> strings(IceAndFireRLCraftPrediction p, String getter) throws ReflectiveOperationException {
            Object value = p.getters.get(getter).invoke(null);
            return value == null ? Collections.emptySet() : (Set<String>) value;
        }

        @SuppressWarnings("unchecked")
        private static Set<Type> types(IceAndFireRLCraftPrediction p, String getter) throws ReflectiveOperationException {
            Object value = p.getters.get(getter).invoke(null);
            return value == null ? Collections.emptySet() : (Set<Type>) value;
        }

        @SuppressWarnings("unchecked")
        private static Map<String, Integer> chances(IceAndFireRLCraftPrediction p, String getter) throws ReflectiveOperationException {
            Object value = p.getters.get(getter).invoke(null);
            return value == null ? Collections.emptyMap() : (Map<String, Integer>) value;
        }

        /**
         * StructureGenerator#genAllowedInDim
         */
        boolean chunkGenAllowed(int dimension) {
            return listed(chunkGenList, dimension) == chunkGenWhitelist;
        }

        /**
         * StructureGenerator#isDragonGenAllowedInDim
         */
        boolean dragonDimensionAllowed(int dimension) {
            return listed(dragonDimensionList, dimension) == dragonDimensionWhitelist;
        }

        private static boolean listed(int[] list, int dimension) {
            for (int listed : list) {
                if (listed == dimension) {
                    return true;
                }
            }
            return false;
        }

        boolean dragonBiomeAllowed(Set<Type> types, String name) {
            return !dragonDisabledNames.contains(name) && !anyOf(types, dragonDisabledTypes);
        }

        boolean myrmexAllowed(Set<Type> types, String name) {
            return !myrmexDisabledNames.contains(name) && !anyOf(types, myrmexDisabledTypes);
        }

        /**
         * StructureGenerator#getDragonGenType
         */
        Dragon dragonType(Set<Type> types, Biome biome, String name, boolean cold, boolean snowy) {
            if (fireNames.contains(name)) {
                return Dragon.FIRE;
            }
            if (iceNames.contains(name)) {
                return Dragon.ICE;
            }
            if (lightningNames.contains(name)) {
                return Dragon.LIGHTNING;
            }
            if (!anyOf(types, lightningDisabledTypes) && anyOf(types, lightningEnabledTypes)) {
                return Dragon.LIGHTNING;
            }
            if ((anyOf(types, fireDisabledTypes) || biome.getEnableSnow() || !(biome.getDefaultTemperature() > -0.5F)) && !anyOf(types, fireEnabledTypes)) {
                return anyOf(types, iceDisabledTypes) || (!cold || !snowy) && !anyOf(types, iceEnabledTypes) ? null : Dragon.ICE;
            }
            return Dragon.FIRE;
        }

        boolean isEnabled(Kind kind) {
            switch (kind) {
                case GORGON_TEMPLE:
                    return gorgons;
                case MAUSOLEUM:
                    return mausoleums;
                case SIREN_ISLAND:
                    return sirens;
                case CYCLOPS_CAVE:
                    return cyclopsCaves;
                case PIXIE_VILLAGE:
                    return pixies;
                case HYDRA_CAVE:
                    return hydras;
                case FIRE_DRAGON_ROOST:
                case ICE_DRAGON_ROOST:
                case LIGHTNING_DRAGON_ROOST:
                    return roosts;
                case FIRE_DRAGON_CAVE:
                case ICE_DRAGON_CAVE:
                case LIGHTNING_DRAGON_CAVE:
                    return dens;
                case MYRMEX_HIVE:
                    return myrmex;
                default:
                    return false;
            }
        }

        /**
         * The biome conditions of a structure
         */
        boolean biomeAllows(Kind kind, Biome biome) {
            Set<Type> types = BiomeDictionary.getTypes(biome);
            boolean cold = types.contains(Type.COLD);
            boolean snowy = types.contains(Type.SNOWY);
            switch (kind) {
                case GORGON_TEMPLE:
                case CYCLOPS_CAVE:
                    return types.contains(Type.BEACH);
                case MAUSOLEUM:
                    return cold && snowy;
                case SIREN_ISLAND:
                    return types.contains(Type.OCEAN) && !cold;
                case PIXIE_VILLAGE:
                    return types.contains(Type.FOREST) && (types.contains(Type.SPOOKY) || types.contains(Type.MAGICAL));
                case HYDRA_CAVE:
                    return types.contains(Type.SWAMP);
                case MYRMEX_HIVE:
                    return myrmexAllowed(types, name(biome))
                            && (types.contains(Type.JUNGLE) || types.contains(Type.HOT) && types.contains(Type.DRY) && types.contains(Type.SANDY));
                default:
                    break;
            }
            String name = name(biome);
            Dragon dragon = dragonBiomeAllowed(types, name) ? dragonType(types, biome, name, cold, snowy) : null;
            if (dragon == null) {
                return false;
            }
            boolean cave = kind.ordinal() >= Kind.FIRE_DRAGON_CAVE.ordinal();
            if (cave && (types.contains(Type.BEACH) || types.contains(Type.OCEAN))) {
                return false;
            }
            return (cave ? CAVES : ROOSTS)[dragon.ordinal()] == kind;
        }

    }

}
