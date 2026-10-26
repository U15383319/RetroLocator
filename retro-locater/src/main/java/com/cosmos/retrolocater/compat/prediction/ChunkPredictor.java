package com.cosmos.retrolocater.compat.prediction;

import net.minecraft.world.WorldServer;

/**
 * Replays a mod's decision of whether its structure generates in a chunk, from the seed and biomes alone.
 * Must never touch the world's blocks or chunks: that would generate them, which is exactly what predicting avoids.
 */
@FunctionalInterface
public interface ChunkPredictor {

    Prediction predict(WorldServer world, int chunkX, int chunkZ);

}
