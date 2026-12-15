package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * AtomicStryker's Battle Towers. A tower goes into any chunk that is far enough from every tower so far, so where
 * towers end up depends on the order chunks generate in and can't be predicted. Battle Towers keeps every tower it
 * placed (WorldGenHandler, saved as BattletowerPositionsFile.txt next to the world), which also covers towers from
 * before Retro Locator Almanac was installed.
 */
public final class BattleTowersCompat extends ModRecordSource {

    private static final String MOD_ID = "battletowers";
    public static final String ID = MOD_ID + ":battle_tower";

    private final Map<?, ?> worldHandles;
    private final Field towerPositions;
    private final Field x;
    private final Field y;
    private final Field z;
    private final Field type;

    private BattleTowersCompat() throws ReflectiveOperationException {
        super("Battle Towers");
        Field worldMap = Class.forName("atomicstryker.battletowers.common.WorldGenHandler").getDeclaredField("worldMap");
        worldMap.setAccessible(true);
        worldHandles = (Map<?, ?>) worldMap.get(null);
        towerPositions = accessible(Class.forName("atomicstryker.battletowers.common.WorldGenHandler$WorldHandle"), "towerPositions");
        Class<?> position = Class.forName("atomicstryker.battletowers.common.WorldGenHandler$TowerPosition");
        x = accessible(position, "x");
        y = accessible(position, "y");
        z = accessible(position, "z");
        type = accessible(position, "type");
    }

    private static Field accessible(Class<?> owner, String name) throws NoSuchFieldException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.battleTowers || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new BattleTowersCompat());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Battle Towers version, its towers are only recorded as they generate", e);
            return;
        }
        RetroLocaterConfig.disableForCompat(MOD_ID + ":WorldGenHandler");
        RetroLocaterConfig.disableForCompat("rltweaker:BattleTowersHandler*");
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Object handle = worldHandles.get(world.provider.getDimension());
        if (handle == null) {
            return Collections.emptyMap();
        }
        List<BlockPos> towers = new ArrayList<>();
        for (Object tower : new ArrayList<>((List<?>) towerPositions.get(handle))) {
            // Type 0 is the "null" tower a deleted one is replaced with
            if (type.getInt(tower) != 0) {
                towers.add(new BlockPos(x.getInt(tower), y.getInt(tower), z.getInt(tower)));
            }
        }
        return Collections.singletonMap(ID, towers);
    }

}
