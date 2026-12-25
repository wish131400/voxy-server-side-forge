package dev.xantha.vss.client.prediction;

import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;

/** Only active on the thread sampling an isolated Bumblezone generator. */
public final class BumblezoneContext {
    private static final ThreadLocal<BumblezoneContext> ACTIVE = new ThreadLocal<>();
    private final Registry<Biome> biomes;
    private final Map<Long, Float> influences = new HashMap<>();
    private final Constructor<? extends BiomeManager> manager;

    BumblezoneContext(Registry<Biome> biomes, Class<?> generator) {
        this.biomes = biomes;
        try {
            manager = generator.getClassLoader().loadClass(generator.getPackageName() + ".NoVerticalBlendBiomeManager")
                    .asSubclass(BiomeManager.class).getConstructor(BiomeManager.class, BiomeManager.NoiseBiomeSource.class);
        } catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    BiomeManager surface(BiomeManager base, Object source) {
        try { return manager.newInstance(base, source); }
        catch (ReflectiveOperationException failure) { throw new IllegalStateException(failure); }
    }

    interface Scope extends AutoCloseable { @Override void close(); }

    Scope enter() {
        var prior = ACTIVE.get();
        if (prior == this) return () -> {};
        ACTIVE.set(this);
        return () -> { if (prior == null) ACTIVE.remove(); else ACTIVE.set(prior); };
    }

    public static Registry<Biome> registry(Registry<Biome> original) {
        var context = ACTIVE.get();
        return context == null ? original : context.biomes;
    }

    public static Map<Long, Float> cache(Map<Long, Float> original) {
        var context = ACTIVE.get();
        if (context == null) return original;
        if (context.influences.size() > 65536) context.influences.clear();
        return context.influences;
    }
}
