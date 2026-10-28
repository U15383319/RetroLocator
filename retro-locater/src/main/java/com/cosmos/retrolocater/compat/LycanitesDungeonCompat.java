package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.locate.StructureQuery;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lycanites Mobs dungeons. When a chunk generates with no dungeon anywhere near, Lycanites plans the next ones right
 * away, 170 chunks off in each direction: it picks the dungeon (its schematic), lays it out and saves it with the
 * world (ExtendedWorld#dungeons), then builds it bit by bit as its chunks generate. Reading those plans gives every
 * dungeon's exact position and kind, also where nothing has generated yet. Ids are "lycanitesmobs:&lt;schematic&gt;",
 * e.g. lycanitesmobs:ashenmausoleum.
 */
public final class LycanitesDungeonCompat extends ModRecordSource {

    private static final String MOD_ID = "lycanitesmobs";

    private final Method getForWorld;
    private final Field dungeons;
    private final Field schematic;
    private final Field originPos;
    private final Field schematicName;

    private LycanitesDungeonCompat() throws ReflectiveOperationException {
        super("Lycanites Mobs");
        Class<?> extendedWorld = Class.forName("com.lycanitesmobs.ExtendedWorld");
        getForWorld = extendedWorld.getMethod("getForWorld", World.class);
        dungeons = extendedWorld.getField("dungeons");
        Class<?> instance = Class.forName("com.lycanitesmobs.core.dungeon.instance.DungeonInstance");
        schematic = instance.getField("schematic");
        originPos = instance.getField("originPos");
        schematicName = Class.forName("com.lycanitesmobs.core.dungeon.definition.DungeonSchematic").getField("name");
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.lycanitesMobs || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new LycanitesDungeonCompat());
        } catch (ReflectiveOperationException | LinkageError e) {
            RetroLocater.LOGGER.warn("Unsupported Lycanites Mobs version, its dungeons are only recorded as they generate", e);
            return;
        }
        // Built a chunk at a time, which the generic capture only sees in pieces
        RetroLocaterConfig.disableForCompat(MOD_ID + ":WorldGeneratorDungeon");
    }

    @Override
    public boolean findsUnexplored() {
        return true;
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Map<String, List<BlockPos>> found = new HashMap<>();
        Object extended = getForWorld.invoke(null, world);
        if (extended == null) {
            return found;
        }
        for (Object dungeon : new ArrayList<>(((Map<?, ?>) dungeons.get(extended)).values())) {
            Object planned = schematic.get(dungeon);
            BlockPos origin = (BlockPos) originPos.get(dungeon);
            // A dungeon no schematic suits is never built
            if (planned != null && origin != null) {
                String id = StructureQuery.toId(MOD_ID, (String) schematicName.get(planned));
                found.computeIfAbsent(id, k -> new ArrayList<>()).add(origin);
            }
        }
        return found;
    }

}
