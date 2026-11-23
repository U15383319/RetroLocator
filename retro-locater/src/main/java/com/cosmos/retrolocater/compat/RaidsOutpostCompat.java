package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.RetroLocaterConfig;
import com.cosmos.retrolocater.api.RetroLocaterAPI;
import com.cosmos.retrolocater.compat.prediction.PillagerOutpostPrediction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Loader;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Raids Backport keeps every pillager outpost it built (WorldDataOutposts, in the dimension's data folder), which
 * also covers outposts from before Retro Locator Almanac was installed. Read under the id they are recorded and
 * predicted under, so all three agree.
 */
public final class RaidsOutpostCompat extends ModRecordSource {

    private static final String MOD_ID = "raids";

    private final Method getData;
    private final Field outposts;
    private final Method center;

    private RaidsOutpostCompat() throws ReflectiveOperationException {
        super("Raids Backport");
        Class<?> data = Class.forName("net.smileycorp.raids.common.world.WorldDataOutposts");
        getData = data.getMethod("getData", WorldServer.class);
        outposts = data.getDeclaredField("outposts");
        outposts.setAccessible(true);
        center = Class.forName("net.smileycorp.raids.common.world.WorldGenOutpost$OutpostStart").getMethod("getCenter");
    }

    public static void init() {
        if (!RetroLocaterConfig.compat.raidsOutposts || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            RetroLocaterAPI.registerSource(new RaidsOutpostCompat());
        } catch (ReflectiveOperationException | LinkageError | ClassCastException e) {
            RetroLocater.LOGGER.warn("Unsupported Raids Backport version, its outposts are only recorded as they generate", e);
        }
    }

    @Override
    protected Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException {
        Object data = getData.invoke(null, world);
        Map<?, ?> starts = data == null ? null : (Map<?, ?>) outposts.get(data);
        if (starts == null || starts.isEmpty()) {
            return Collections.emptyMap();
        }
        List<BlockPos> positions = new ArrayList<>();
        // Outposts loaded from the save have no bounding box, only their centre
        for (Object start : new ArrayList<>(starts.values())) {
            BlockPos position = (BlockPos) center.invoke(start);
            if (position != null) {
                positions.add(position);
            }
        }
        return Collections.singletonMap(PillagerOutpostPrediction.ID, positions);
    }

}
