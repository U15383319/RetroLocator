package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.BlockPos;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import cpw.mods.fml.common.Loader;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * AtomicStryker's Battle Towers (1.7.10): reads live static towerPositions when the queried world
 * is the active BattleTowers world, or falls back to parsing BattletowerPositionsFile.txt in the
 * dimension save directory. Covers towers generated before Retro Locator Almanac was installed.
 */
public final class BattleTowersCompat extends ModRecordSource {

    private static final String MOD_ID = "BattleTowers";
    public static final String ID = "battletowers:battle_tower";

    private final Field towerPositionsField;
    private final Field lastWorldField;
    private final Method getWorldSaveDir;
    private final Field x;
    private final Field y;
    private final Field z;
    private final Field type;

    private BattleTowersCompat() throws ReflectiveOperationException {
        super("Battle Towers");
        Class<?> handler = Class.forName("atomicstryker.battletowers.common.WorldGenHandler");
        towerPositionsField = accessible(handler, "towerPositions");
        lastWorldField = accessible(handler, "lastWorld");
        getWorldSaveDir = handler.getDeclaredMethod("getWorldSaveDir", World.class);
        getWorldSaveDir.setAccessible(true);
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
        if (!RetroLocaterConfig.compat.battleTowers || !(Loader.isModLoaded(MOD_ID) || Loader.isModLoaded("battletowers"))) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new BattleTowersCompat());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Battle Towers version, its towers are only recorded as they generate", e);
            return;
        }
        RetroLocaterConfig.disableForCompat("BattleTowers:WorldGenHandler");
        RetroLocaterConfig.disableForCompat("battletowers:WorldGenHandler");
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        List<BlockPos> towers = new ArrayList<>();
        Object lastWorld = lastWorldField.get(null);
        if (lastWorld == world) {
            Collection<?> positions = (Collection<?>) towerPositionsField.get(null);
            if (positions != null) {
                for (Object tower : new ArrayList<>(positions)) {
                    // Type 0 is TowerTypes.Null (deleted/placeholder tower)
                    if (type.getInt(tower) != 0) {
                        towers.add(new BlockPos(x.getInt(tower), y.getInt(tower), z.getInt(tower)));
                    }
                }
            }
            return Collections.singletonMap(ID, towers);
        }
        File saveDir = (File) getWorldSaveDir.invoke(null, world);
        if (saveDir != null) {
            File file = new File(saveDir, "BattletowerPositionsFile.txt");
            if (file.isFile()) {
                readPositionsFile(file, towers);
            }
        }
        return Collections.singletonMap(ID, towers);
    }

    private static void readPositionsFile(File file, List<BlockPos> out) {
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts.length >= 4) {
                    int towerType = Integer.parseInt(parts[3]);
                    if (towerType != 0) {
                        out.add(new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])));
                    }
                }
            }
        } catch (IOException | NumberFormatException e) {
            RetroLocater.LOGGER.debug("Could not read Battle Towers positions file {}", file, e);
        }
    }

}
