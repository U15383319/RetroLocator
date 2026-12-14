package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.world.WorldServer;

/**
 * Replays a mod's decision of whether its structure generates in a chunk, from seed and biomes alone.
 */
@FunctionalInterface
public interface ChunkPredictor {

    Prediction predict(WorldServer world, int chunkX, int chunkZ);

}
