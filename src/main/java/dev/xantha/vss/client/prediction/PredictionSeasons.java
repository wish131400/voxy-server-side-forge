package dev.xantha.vss.client.prediction;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Only the client tick calls Ecliptic Seasons. Workers consume immutable values. */
public final class PredictionSeasons {
    record Weather(int depth, int line) {
        boolean covers(BlockPos pos) {
            return pos.getY() - 1 > line || depth > Math.abs(net.minecraft.util.Mth.getSeed(
                    pos.getX(), pos.getY() - 1, pos.getZ()) % 100L);
        }
    }
    record Tint(int grass, int foliage) {}
    record Snow(ResourceKey<Level> dimension, Map<String, Weather> values) {}
    private static final Snow NONE = new Snow(null, Map.of());
    private static volatile Snow snow = NONE;
    private static volatile Map<Biome, Tint> colors = Map.of();
    private static ClientLevel active;
    private static Iterator<Biome> pending;
    private static int delay;
    private static Map<String, Weather> weather;
    private static Map<Biome, Tint> palette;

    private record Api(Object api, Method enabled, Method depth, Method line, Method list,
                       Supplier<?> winter, ColorResolver grass, ColorResolver foliage) {
        static Api find() {
            try {
                String prefix = "com.teamtea.eclipticseasons.";
                var type = Class.forName(prefix + "api.EclipticSeasonsApi");
                var climate = Class.forName(prefix + "common.core.biome.BiomeClimateManager");
                var manager = Class.forName(prefix + "common.core.biome.WeatherManager");
                var handler = Class.forName(prefix + "client.color.season.BiomeColorsHandler");
                return new Api(type.getMethod("getInstance").invoke(null), type.getMethod("isSeasonEnabled", Level.class),
                        manager.getMethod("getSnowDepthAtBiome", Level.class, Biome.class),
                        climate.getMethod("getSnowLine", Biome.class, boolean.class), manager.getMethod("getBiomeList", Level.class),
                        (Supplier<?>) Class.forName(prefix + "config.CommonConfig$Snow").getField("snowyWinter").get(null),
                        (ColorResolver) handler.getField("GRASS_COLOR").get(null),
                        (ColorResolver) handler.getField("FOLIAGE_COLOR").get(null));
            } catch (ReflectiveOperationException | LinkageError | RuntimeException unavailable) { return null; }
        }
    }

    private static final class OptionalApi { static final Api INSTANCE = Api.find(); }

    static Snow snow(ResourceKey<Level> dimension) {
        var snapshot = snow;
        return snapshot.dimension == dimension ? snapshot : NONE;
    }

    public static int resolve(ColorResolver resolver, Biome biome, double x, double z) {
        var tint = colors.get(biome);
        if (tint != null) {
            if (resolver == BiomeColors.GRASS_COLOR_RESOLVER || resolver == OptionalApi.INSTANCE.grass) return tint.grass;
            if (resolver == BiomeColors.FOLIAGE_COLOR_RESOLVER || resolver == OptionalApi.INSTANCE.foliage) return tint.foliage;
        }
        return resolver.getColor(biome, x, z);
    }

    static void tick(ClientLevel level) {
        if (level != active) {
            active = null; delay = 0; pending = null; weather = null; palette = null;
            colors = Map.of(); snow = NONE;
        }
        if (level == null) return;
        var api = OptionalApi.INSTANCE;
        if (api == null) return;
        active = level;
        if (delay > 0) { delay--; return; }
        try {
            var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
            if (pending == null) {
                if (!(boolean) api.enabled.invoke(api.api, level)) {
                    snow = NONE; colors = Map.of(); delay = 100; return;
                }
                pending = registry.iterator();
                palette = new IdentityHashMap<>();
                weather = new HashMap<>();
            }
            boolean winter = Boolean.TRUE.equals(api.winter.get()) && api.list.invoke(null, level) != null;
            for (int i = 0; i < 16 && pending.hasNext(); i++) {
                var biome = pending.next();
                palette.put(biome, new Tint(api.grass.getColor(biome, 0, 0), api.foliage.getColor(biome, 0, 0)));
                if (winter) {
                    int depth = (int) api.depth.invoke(null, level, biome);
                    int line = (int) api.line.invoke(null, biome, false);
                    if (depth > 0 || line < level.getMaxBuildHeight())
                        weather.put(registry.getKey(biome).toString(), new Weather(depth, line));
                }
            }
            if (!pending.hasNext()) {
                var next = weather.isEmpty() ? NONE : new Snow(level.dimension(), Map.copyOf(weather));
                if (!next.equals(snow)) snow = next;
                colors = java.util.Collections.unmodifiableMap(palette);
                pending = null; delay = 100;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            pending = null; delay = 200; snow = NONE; colors = Map.of();
        }
    }
}
