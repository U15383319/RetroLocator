package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ice and Fire: RotN Edition 2.1.0 and later. Its rewritten generator (WorldGenEvents, from the RLCraft branch, with
 * graveyards, dread ruins, roost terrain and village avoidance) places structures differently from every version
 * that is predicted, so none of those predictions is used for it. It keeps every structure it placed instead
 * (StructureLocatorData, the "iceandfire_structure_locations" file in the dimension's data folder), read here under
 * the ids the recorder gives the same structures, so both agree. That also covers structures from before Retro
 * Locator Almanac was installed.
 */
public final class IceAndFireRotNCompat extends ModRecordSource {

    private static final String LOCATIONS = "com.github.alexthe666.iceandfire.world.StructureLocatorData";
    private static final String KINDS = "com.github.alexthe666.iceandfire.world.LocatableStructure";
    /**
     * Its kinds by name, and the ids they are recorded under
     */
    private static final String[][] IDS = {
            {"GORGON_TEMPLE", "WorldGenGorgonTemple"}, {"GRAVEYARD", "graveyard"}, {"SIREN_ISLAND", "WorldGenSirenIsland"},
            {"CYCLOPS_CAVE", "WorldGenCyclopsCave"}, {"PIXIE_VILLAGE", "MapGenPixieVillage"},
            {"FIRE_DRAGON_ROOST", "WorldGenFireDragonRoosts"}, {"ICE_DRAGON_ROOST", "WorldGenIceDragonRoosts"},
            {"LIGHTNING_DRAGON_ROOST", "WorldGenLightningDragonRoosts"}, {"FIRE_DRAGON_DEN", "WorldGenFireDragonCave"},
            {"ICE_DRAGON_DEN", "WorldGenIceDragonCave"}, {"LIGHTNING_DRAGON_DEN", "WorldGenLightningDragonCave"},
            {"SNOW_VILLAGE", "MapGenSnowVillage"}, {"JUNGLE_MYRMEX_HIVE", "WorldGenMyrmexHive"}, {"DESERT_MYRMEX_HIVE", "WorldGenMyrmexHive"},
            {"MAUSOLEUM", "WorldGenMausoleum"}, {"HYDRA_CAVE", "WorldGenHydraCave"}, {"DREAD_RUIN", "WorldGenDreadRuin"}};

    private final Method getKnown;
    private final Map<Object, String> ids = new HashMap<>();

    private IceAndFireRotNCompat() throws ReflectiveOperationException {
        super("Ice and Fire");
        Class<?> kinds = Class.forName(KINDS);
        getKnown = Class.forName(LOCATIONS).getMethod("getKnown", World.class, kinds);
        for (Object kind : kinds.getEnumConstants()) {
            String name = ((Enum<?>) kind).name();
            for (String[] entry : IDS) {
                if (entry[0].equals(name)) {
                    ids.put(kind, "iceandfire:" + entry[1]);
                }
            }
        }
    }

    /**
     * Whether the loaded Ice and Fire is the RotN edition with its own structure records
     */
    public static boolean isPresent() {
        try {
            Class.forName(LOCATIONS, false, IceAndFireRotNCompat.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.iceAndFireRotN || !isPresent()) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new IceAndFireRotNCompat());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Ice and Fire: RotN Edition version, its structures are only recorded as they generate", e);
        }
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Map<String, List<BlockPos>> positions = new HashMap<>();
        for (Map.Entry<Object, String> kind : ids.entrySet()) {
            Collection<?> known = (Collection<?>) getKnown.invoke(null, world, kind.getKey());
            if (known != null && !known.isEmpty()) {
                List<BlockPos> list = positions.computeIfAbsent(kind.getValue(), id -> new ArrayList<>());
                for (Object position : known) {
                    list.add((BlockPos) position);
                }
            }
        }
        return positions;
    }

}
