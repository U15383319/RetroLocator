package com.cosmos.retrolocater.compat;

import com.cosmos.retrolocater.RetroLocater;
import com.cosmos.retrolocater.api.IStructureSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A structure source backed by a mod's own list of where its structures are, read through reflection so there is no
 * build dependency on the mod. A version with different internals only turns the source off, with a warning.
 */
abstract class ModRecordSource implements IStructureSource {

    private final String modName;
    private volatile boolean failed;

    ModRecordSource(String modName) {
        this.modName = modName;
    }

    @Override
    public String getName() {
        return modName;
    }

    /**
     * Every instance the mod knows of in this world, by structure id
     */
    protected abstract Map<String, List<BlockPos>> read(WorldServer world) throws ReflectiveOperationException;

    @Override
    public void collectIds(WorldServer world, Consumer<String> ids) {
        for (Map.Entry<String, List<BlockPos>> entry : positions(world).entrySet()) {
            if (!entry.getValue().isEmpty()) {
                ids.accept(entry.getKey());
            }
        }
    }

    @Override
    public void locate(WorldServer world, Predicate<String> matches, BlockPos origin, boolean findUnexplored, Consumer<BlockPos> candidates) {
        for (Map.Entry<String, List<BlockPos>> entry : positions(world).entrySet()) {
            if (matches.test(entry.getKey())) {
                entry.getValue().forEach(candidates);
            }
        }
    }

    private Map<String, List<BlockPos>> positions(WorldServer world) {
        if (failed) {
            return Collections.emptyMap();
        }
        try {
            return read(world);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            failed = true;
            RetroLocater.LOGGER.warn("Could not read {}'s structures, this version is not supported; they are only recorded as they generate", modName, e);
            return Collections.emptyMap();
        }
    }

}
