package dev.xantha.vss.common.worldgen;

import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** The Forge 1.20.1 Twilight generator owns terrain, and delegates vanilla surface settings. */
public final class LegacyTwilightTerrain {
    private static final String WRAPPER = "twilightforest.world.components.chunkgenerators.ChunkGeneratorTwilight";

    private LegacyTwilightTerrain() { }

    public static NoiseBasedChunkGenerator noiseDelegate(ChunkGenerator generator) {
        if (!generator.getClass().getName().equals(WRAPPER)) return null;
        try {
            Object delegate = generator.getClass().getField("delegate").get(generator);
            return delegate instanceof NoiseBasedChunkGenerator noise ? noise : null;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            return null;
        }
    }
}
