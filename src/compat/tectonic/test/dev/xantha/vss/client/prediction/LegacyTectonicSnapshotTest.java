package dev.xantha.vss.client.prediction;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import dev.xantha.vss.common.worldgen.DensityFunctionSnapshot;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Collections;
import java.util.zip.ZipFile;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/** Supply the legacy Tectonic jar in the test runtime's Minecraft mappings. */
@EnabledIfSystemProperty(named = "vss.legacyTectonicJar", matches = ".+")
class LegacyTectonicSnapshotTest {
    @Test @SuppressWarnings("unchecked")
    void serverOptionsAndErosionReachNativeTerrainWithoutRebindingRawShifts() throws Exception {
        ClientTerrainSamplerTest.bootstrapMinecraft();
        var jar = Path.of(System.getProperty("vss.legacyTectonicJar"));
        try (var loader = new URLClassLoader(new java.net.URL[]{jar.toUri().toURL()}, getClass().getClassLoader());
             var zip = new ZipFile(jar.toFile())) {
            var doc = LithostitchedNativeTest.document();
            var nodes = new JsonObject();
            String prefix = "resourcepacks/tectonic/data/";
            for (var entry : Collections.list(zip.entries())) {
                String path = entry.getName();
                if (!path.startsWith(prefix) || !path.endsWith(".json")) continue;
                String[] parts = path.substring(prefix.length()).split("/", 4);
                if (parts.length != 4 || !parts[1].equals("worldgen")) continue;
                try (var reader = new java.io.InputStreamReader(zip.getInputStream(entry), java.nio.charset.StandardCharsets.UTF_8)) {
                    var json = JsonParser.parseReader(reader);
                    String id = parts[0] + ":" + parts[3].replaceFirst("\\.json$", "");
                    if (id.equals("minecraft:overworld") && parts[2].equals("noise_settings")) doc.add("settings", json);
                    if (parts[2].equals("noise")) doc.getAsJsonObject("noises").add(id, json);
                    if (parts[2].equals("density_function")) nodes.add(id, json);
                }
            }
            var registries = ClientWorldgenRegistries.decode(doc, RegistryAccess.EMPTY);
            var config = loader.loadClass("dev.worldgen.tectonic.config.ConfigHandler");
            var options = config.getMethod("getConfig").invoke(null);
            var optionCodec = (com.mojang.serialization.Codec<Object>) options.getClass().getField("CODEC").get(null);
            var values = optionCodec.encodeStart(JsonOps.INSTANCE, options).result().orElseThrow().getAsJsonObject();
            values.getAsJsonObject("experimental").addProperty("terrain_scale", 0.55);
            values.getAsJsonObject("experimental").addProperty("horizontal_mountain_scale", 0.25);
            values.getAsJsonObject("features").addProperty("desert_dunes", false);
            values.getAsJsonObject("features").addProperty("deeper_oceans", true);
            var field = config.getDeclaredField("LOADED_CONFIG");
            field.setAccessible(true);
            field.set(null, optionCodec.parse(JsonOps.INSTANCE, values).result().orElseThrow());
            int configs = 0, erosion = 0;
            for (var e : nodes.entrySet()) {
                var json = e.getValue();
                String kind = json.isJsonObject() && json.getAsJsonObject().has("type")
                        ? json.getAsJsonObject().get("type").getAsString() : "";
                if (kind.equals("tectonic:config") || kind.equals("tectonic:erosion_noise")) {
                    boolean scale = kind.equals("tectonic:config");
                    if (scale) configs++; else erosion++;
                    var type = loader.loadClass("dev.worldgen.tectonic.worldgen."
                            + (scale ? "ConfigDensityFunction" : "ErosionNoiseDensityFunction"));
                    var codec = (MapCodec<DensityFunction>) type.getField("DATA_CODEC").get(null);
                    var raw = codec.codec().parse(registries.ops(), json).result().orElseThrow();
                    var applied = DensityFunctionSnapshot.applied(raw);
                    assertNotEquals(raw.getClass(), applied.getClass());
                    var wiring = new DensityFunction.Visitor() {
                        public DensityFunction apply(DensityFunction f) { return f; }
                        public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder n) {
                            return new DensityFunction.NoiseHolder(n.noiseData(),
                                    NormalNoise.create(new XoroshiroRandomSource(731), n.noiseData().value()));
                        }
                    };
                    var expected = raw.mapAll(wiring);
                    var actual = applied.mapAll(wiring);
                    for (int i = -32; i < 32; i++) {
                        var point = new DensityFunction.SinglePointContext(i * 129, i * 3, 197 - i * 67);
                        assertEquals(expected.compute(point), actual.compute(point), 0.0, e.getKey());
                    }
                    json = DensityFunction.DIRECT_CODEC.encodeStart(registries.ops(), applied).result().orElseThrow();
                }
                doc.getAsJsonObject("density_functions").add(e.getKey(), json);
            }
            assertTrue(configs > 0 && erosion > 0);
            var generator = new JsonObject();
            generator.add("settings", doc.get("settings"));
            generator.add("biome_source", doc.get("biome_source"));
            assertNull(PredictionWorldgenCapabilities.nativeTerrainRejection(generator, doc));
            assertTrue(RustTerrainSampler.available());
            TerrainParityTest.check(doc, "legacy-tectonic");
        }
    }
}
