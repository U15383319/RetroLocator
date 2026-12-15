package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Watches blocks placed by world generation steps (IWorldGenerator, Forge terrain event listeners,
 * and mod WorldGenerator#generate patched by WorldGeneratorTransformer) and records dense clusters
 * of structural blocks as structures named "modid:ClassName".
 */
public final class WorldGenCapture {

    private static final ThreadLocal<ArrayDeque<Frame>> STACK = ThreadLocal.withInitial(ArrayDeque::new);
    private static final AtomicInteger ACTIVE = new AtomicInteger();

    private static final Map<IWorldGenerator, String> GENERATOR_IDS = new IdentityHashMap<>();
    private static final Map<Class<?>, String> CLASS_IDS = new ConcurrentHashMap<>();
    private static final Map<Long, Boolean> NATURAL_CACHE = new ConcurrentHashMap<>();
    private static final Set<String> KNOWN_STRUCTURES = ConcurrentHashMap.newKeySet();

    private WorldGenCapture() {
    }

    public static void markKnownStructure(String id) {
        KNOWN_STRUCTURES.add(id);
    }

    public static void beginPopulate() {
        push(new Frame(null, null));
    }

    public static void endPopulate() {
        ArrayDeque<Frame> stack = STACK.get();
        while (!stack.isEmpty()) {
            Frame popped = stack.pop();
            ACTIVE.decrementAndGet();
            if (popped.isBarrier()) {
                return;
            }
        }
    }

    public static boolean isPopulating() {
        return ACTIVE.get() > 0 && !STACK.get().isEmpty();
    }

    public static void onRegister(IWorldGenerator generator) {
        ModContainer active = Loader.instance().activeModContainer();
        if (active != null) {
            synchronized (GENERATOR_IDS) {
                GENERATOR_IDS.put(generator, StructureQuery.toId(active.getModId(), simpleName(generator.getClass())));
            }
        }
    }

    public static void generate(IWorldGenerator generator, World world, Runnable original) {
        Frame frame = push(newFrame(world, idOf(generator), generator.getClass()));
        try {
            original.run();
        } finally {
            finish(frame);
        }
    }

    public static void beginListener(String modId, Class<?> listenerClass, World world) {
        push(newFrame(world, StructureQuery.toId(modId, simpleName(listenerClass)), listenerClass));
    }

    public static void endListener() {
        finishTop();
    }

    public static void beginFeature(Object generator, World world) {
        Frame top = STACK.get().peek();
        if (!isPopulating() || top == Frame.SKIP || top == Frame.MAPGEN) {
            push(Frame.SKIP);
            return;
        }
        push(newFrame(world, CLASS_IDS.computeIfAbsent(generator.getClass(), WorldGenCapture::classId), generator.getClass()));
    }

    public static void endFeature() {
        finishTop();
    }

    public static void beginMapGen() {
        push(Frame.MAPGEN);
    }

    public static void endMapGen() {
        finish(Frame.MAPGEN);
    }

    public static void onSetBlock(World world, int x, int y, int z, Block block, int meta) {
        if (ACTIVE.get() == 0 || block == null) {
            return;
        }
        Frame frame = STACK.get().peek();
        if (frame == null || frame.world != world || y < 0 || y > 255
                || (frame.countAll ? block.getMaterial() == Material.air : isNatural(block, meta))) {
            return;
        }
        frame.add(x, y, z);
    }

    private static Frame newFrame(World world, String id, Class<?> source) {
        if (world == null || world.isRemote || !RetroLocaterConfig.worldGenerators.enabled) {
            return Frame.SKIP;
        }
        if (RetroLocaterConfig.isGeneratorDisabled(id, source.getName())) {
            return Frame.DISABLED;
        }
        Frame frame = new Frame(world, id);
        frame.known = KNOWN_STRUCTURES.contains(id);
        frame.countAll = frame.known || RetroLocaterConfig.isGeneratorForced(id, source.getName());
        return frame;
    }

    private static Frame push(Frame frame) {
        STACK.get().push(frame);
        ACTIVE.incrementAndGet();
        return frame;
    }

    private static void finishTop() {
        ArrayDeque<Frame> stack = STACK.get();
        if (!stack.isEmpty() && !stack.peek().isBarrier()) {
            finish(stack.peek());
        }
    }

    private static void finish(Frame frame) {
        ArrayDeque<Frame> stack = STACK.get();
        if (!stack.contains(frame)) {
            return;
        }
        Frame popped;
        do {
            popped = stack.pop();
            ACTIVE.decrementAndGet();
        } while (popped != frame);
        if (frame.world == null) {
            return;
        }
        if (frame.count > 0 && frame.recordIfStructure()) {
            return;
        }
        Frame parent = stack.peek();
        if (parent != null && parent.isRecording(frame.world) && frame.count > 0) {
            parent.merge(frame);
        }
    }

    private static String idOf(IWorldGenerator generator) {
        synchronized (GENERATOR_IDS) {
            String id = GENERATOR_IDS.get(generator);
            if (id == null) {
                id = classId(generator.getClass());
                GENERATOR_IDS.put(generator, id);
            }
            return id;
        }
    }

    private static String classId(Class<?> clazz) {
        return StructureQuery.toId(ModOwnerLookup.ownerOf(clazz), simpleName(clazz));
    }

    private static String simpleName(Class<?> clazz) {
        String name = clazz.getName();
        return name.substring(name.lastIndexOf('.') + 1);
    }

    private static boolean isNatural(Block block, int meta) {
        Material material = block.getMaterial();
        if (material == Material.air || material.isLiquid() || material == Material.leaves || material == Material.plants
                || material == Material.vine || material == Material.cactus || material == Material.gourd
                || material == Material.snow || material == Material.ground || material == Material.sand
                || material == Material.grass || material == Material.clay) {
            return true;
        }
        long key = ((long) Block.getIdFromBlock(block) << 16) | (meta & 0xFFFFL);
        Boolean cached = NATURAL_CACHE.get(key);
        if (cached == null) {
            cached = computeNatural(block, meta);
            NATURAL_CACHE.put(key, cached);
        }
        return cached;
    }

    private static boolean computeNatural(Block block, int meta) {
        if (block instanceof BlockOre || block instanceof BlockRedstoneOre) {
            return true;
        }
        try {
            Item item = Item.getItemFromBlock(block);
            if (item == null) {
                return false;
            }
            ItemStack stack = new ItemStack(item, 1, block.damageDropped(meta));
            for (int oreId : OreDictionary.getOreIDs(stack)) {
                String oreName = OreDictionary.getOreName(oreId);
                if (oreName.startsWith("ore") || oreName.startsWith("stone") && !oreName.startsWith("stoneBrick")) {
                    return true;
                }
            }
        } catch (Exception e) {
            RetroLocater.LOGGER.debug("Could not check ore dictionary for {}:{}", block, meta, e);
        }
        return false;
    }

    private static final class Frame {

        static final Frame SKIP = new Frame(null, "");
        static final Frame DISABLED = new Frame(null, "");
        static final Frame MAPGEN = new Frame(null, "");

        final World world;
        final String id;
        boolean countAll;
        boolean known;
        int count;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        Frame(World world, String id) {
            this.world = world;
            this.id = id;
        }

        boolean isBarrier() {
            return id == null;
        }

        boolean isRecording(World world) {
            return this.world != null && this.world == world;
        }

        void add(int x, int y, int z) {
            count++;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
        }

        void merge(Frame child) {
            count += child.count;
            minX = Math.min(minX, child.minX);
            minY = Math.min(minY, child.minY);
            minZ = Math.min(minZ, child.minZ);
            maxX = Math.max(maxX, child.maxX);
            maxY = Math.max(maxY, child.maxY);
            maxZ = Math.max(maxZ, child.maxZ);
        }

        boolean recordIfStructure() {
            long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
            double density = (double) count / volume;
            boolean structure = known || count >= RetroLocaterConfig.worldGenerators.largeStructureBlocks
                    || count >= RetroLocaterConfig.worldGenerators.minBlocks && density >= RetroLocaterConfig.worldGenerators.minDensity;
            if (RetroLocaterConfig.worldGenerators.logCandidates) {
                RetroLocater.LOGGER.info("{} placed {} blocks in {}x{}x{} around ({}, {}, {}), density {} -> {}", id, count,
                        maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1, (minX + maxX) >> 1, minY, (minZ + maxZ) >> 1,
                        String.format("%.3f", density), structure ? "recorded" : "not a structure");
            }
            if (structure) {
                StructureRecorder.record(world, id, new StructureBoundingBox(minX, minY, minZ, maxX, maxY, maxZ));
            }
            return structure;
        }

    }

}
