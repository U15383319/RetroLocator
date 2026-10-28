package com.cosmos.retrolocater.record;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.locate.StructureQuery;
import com.cosmos.retrolocater.util.ModOwnerLookup;
import net.minecraft.block.Block;
import net.minecraft.block.BlockOre;
import net.minecraft.block.BlockRedstoneOre;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Watches the blocks placed by each world generation step, and records dense clusters of "built" blocks as
 * structures named after the code that placed them ("modid:ClassName"). Steps that are watched:
 * <ul>
 * <li>each IWorldGenerator call ({@link #generate})</li>
 * <li>each listener of a Forge terrain generation event ({@link #beginListener})</li>
 * <li>each mod WorldGenerator#generate call, patched in by {@code WorldGeneratorTransformer} ({@link #beginFeature})</li>
 * </ul>
 * Steps nest: blocks go to the innermost step, and a step too small to count as a structure on its own hands its
 * blocks to the step around it. Chunk population pushes a barrier, so blocks placed by a neighbouring chunk that
 * gets populated as a side effect are not blamed on the step that triggered it.
 */
public final class WorldGenCapture {

    private static final ThreadLocal<ArrayDeque<Frame>> STACK = ThreadLocal.withInitial(ArrayDeque::new);
    /**
     * Frames across all threads, lets World#setBlockState skip the ThreadLocal when nothing is generating.
     */
    private static final AtomicInteger ACTIVE = new AtomicInteger();

    private static final Map<IWorldGenerator, String> GENERATOR_IDS = new IdentityHashMap<>();
    private static final Map<Class<?>, String> CLASS_IDS = new ConcurrentHashMap<>();
    private static final Map<IBlockState, Boolean> NATURAL_CACHE = new ConcurrentHashMap<>();
    /**
     * Generators known to place a structure whenever they place anything, see {@link #markKnownStructure}
     */
    private static final Set<String> KNOWN_STRUCTURES = ConcurrentHashMap.newKeySet();

    private WorldGenCapture() {
    }

    /**
     * A generator id that only ever places one kind of structure, e.g. one whose positions are predicted: every
     * block it places counts, and it is recorded whatever its size and density. Sprawling or terrain-like structures
     * (villages of scattered huts, caves dug into the ground) would otherwise look like decoration.
     */
    public static void markKnownStructure(String id) {
        KNOWN_STRUCTURES.add(id);
    }

    // Population context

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

    // IWorldGenerator capture

    public static void onRegister(IWorldGenerator generator) {
        ModContainer active = Loader.instance().activeModContainer();
        if (active != null) {
            synchronized (GENERATOR_IDS) {
                GENERATOR_IDS.put(generator, StructureQuery.toId(active.getModId(), simpleName(generator.getClass())));
            }
        }
    }

    /**
     * @param original runs the generator (and whatever other mods wrapped around that call)
     */
    public static void generate(IWorldGenerator generator, World world, Runnable original) {
        Frame frame = push(newFrame(world, idOf(generator), generator.getClass()));
        try {
            original.run();
        } finally {
            finish(frame);
        }
    }

    // Forge terrain event listeners (PopulateChunkEvent, DecorateBiomeEvent, ...)

    public static void beginListener(String modId, Class<?> listenerClass, World world) {
        push(newFrame(world, StructureQuery.toId(modId, simpleName(listenerClass)), listenerClass));
    }

    public static void endListener() {
        finishTop();
    }

    // Mod WorldGenerator#generate, called from bytecode patched in by WorldGeneratorTransformer

    public static void beginFeature(Object generator, World world) {
        // Outside population it's saplings, commands, items... not world generation.
        // Inside a disabled generator, stay disabled.
        if (!isPopulating() || STACK.get().peek() == Frame.SKIP) {
            push(Frame.SKIP);
            return;
        }
        push(newFrame(world, CLASS_IDS.computeIfAbsent(generator.getClass(), WorldGenCapture::classId), generator.getClass()));
    }

    public static void endFeature() {
        finishTop();
    }

    public static void onSetBlockState(World world, BlockPos pos, IBlockState state) {
        if (ACTIVE.get() == 0) {
            return;
        }
        Frame frame = STACK.get().peek();
        if (frame == null || frame.world != world || pos.getY() < 0 || pos.getY() > 255
                || (frame.countAll ? state.getMaterial() == Material.AIR : isNatural(state))) {
            return;
        }
        frame.add(pos);
    }

    private static Frame newFrame(World world, String id, Class<?> source) {
        if (world == null || world.isRemote || !RetroLocaterConfig.worldGenerators.enabled
                || RetroLocaterConfig.isGeneratorDisabled(id, source.getName())) {
            // Still pushed, so whatever it places isn't blamed on the step around it
            return Frame.SKIP;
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

    /**
     * Pops everything down to and including the frame (frames left behind by an exception included), then either
     * records it or hands its blocks to the enclosing frame.
     */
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
        if (frame.id == null || frame.count == 0 || frame.recordIfStructure()) {
            return;
        }
        Frame parent = stack.peek();
        if (parent != null && parent.id != null && parent.world == frame.world) {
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

    /**
     * Blocks that ore, tree, lake and terrain decorators place. They never make a placement look like a building.
     */
    private static boolean isNatural(IBlockState state) {
        Material material = state.getMaterial();
        if (material == Material.AIR || material.isLiquid() || material == Material.LEAVES || material == Material.PLANTS
                || material == Material.VINE || material == Material.CACTUS || material == Material.GOURD
                || material == Material.SNOW || material == Material.GROUND || material == Material.SAND
                || material == Material.GRASS || material == Material.CLAY) {
            return true;
        }
        Boolean cached = NATURAL_CACHE.get(state);
        if (cached == null) {
            cached = computeNatural(state);
            NATURAL_CACHE.put(state, cached);
        }
        return cached;
    }

    private static boolean computeNatural(IBlockState state) {
        Block block = state.getBlock();
        if (block instanceof BlockOre || block instanceof BlockRedstoneOre) {
            return true;
        }
        try {
            Item item = Item.getItemFromBlock(block);
            if (item == null || item == Items.AIR) {
                return false;
            }
            ItemStack stack = new ItemStack(item, 1, block.damageDropped(state));
            if (stack.isEmpty()) {
                return false;
            }
            for (int oreId : OreDictionary.getOreIDs(stack)) {
                String oreName = OreDictionary.getOreName(oreId);
                if (oreName.startsWith("ore") || oreName.startsWith("stone") && !oreName.startsWith("stoneBrick")) {
                    return true;
                }
            }
        } catch (Exception e) {
            RetroLocater.LOGGER.debug("Could not check ore dictionary for {}", state, e);
        }
        return false;
    }

    private static final class Frame {

        /**
         * Swallows blocks without recording them
         */
        static final Frame SKIP = new Frame(null, "");

        /**
         * Null for barriers and skip frames
         */
        final World world;
        /**
         * Null for barriers
         */
        final String id;
        /**
         * Count terrain-like blocks too, see forcedGenerators
         */
        boolean countAll;
        /**
         * See markKnownStructure
         */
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

        void add(BlockPos pos) {
            count++;
            minX = Math.min(minX, pos.getX());
            minY = Math.min(minY, pos.getY());
            minZ = Math.min(minZ, pos.getZ());
            maxX = Math.max(maxX, pos.getX());
            maxY = Math.max(maxY, pos.getY());
            maxZ = Math.max(maxZ, pos.getZ());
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
            // A known structure's generator places nothing else, however small (some Wizardry obelisks are a few dozen blocks)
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
