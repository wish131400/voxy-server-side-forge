package dev.xantha.vss.networking.server.session;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.xantha.vss.common.worldgen.DensityFunctionSnapshot;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import dev.xantha.vss.common.worldgen.DensityFunctionReferences;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DensitySnapshotEntriesTest {
    record Slice(int value) {}
    record Columns(Slice source) {}

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "vss.unboundJar", matches = ".+")
    @SuppressWarnings("unchecked")
    void unboundSliceRoundTripsAfterRuntimeMapping() throws Exception {
        dev.xantha.vss.testutil.MinecraftTestBootstrap.initialize();
        var url = java.nio.file.Path.of(System.getProperty("vss.unboundJar")).toUri().toURL();
        try (var loader = new java.net.URLClassLoader(new java.net.URL[]{url}, getClass().getClassLoader())) {
            var type = loader.loadClass("me.moltea.unbound.mc.worldgen.twin.SliceTwin");
            var source = (DensityFunction) type.getConstructor(Direction.Axis.class, int.class, DensityFunction.class)
                    .newInstance(Direction.Axis.X, 12, DensityFunctions.constant(0.5));
            var codec = ((com.mojang.serialization.MapCodec<DensityFunction>) type.getField("CODEC").get(null)).codec();
            var mapped = DensityFunctionSnapshot.applied(source);
            assertThrows(ClassCastException.class, () -> codec.encodeStart(JsonOps.INSTANCE, mapped));
            var entries = new JsonObject();
            DensitySnapshotEntries.add(entries, "unbound:miranda/slump", source, true, DensityFunctionSnapshot::applied,
                    v -> codec.encodeStart(JsonOps.INSTANCE, v).result().orElseThrow(), new DensityFunctionReferences());
            var value = entries.get("unbound:miranda/slump");
            assertEquals(codec.encodeStart(JsonOps.INSTANCE, source).result().orElseThrow(), value);
            var decoded = codec.parse(JsonOps.INSTANCE, value).result().orElseThrow();
            var pos = new DensityFunction.SinglePointContext(3, 70, 4);
            assertEquals(source.compute(pos), decoded.compute(pos));
        }
    }

    @Test void runtimeWrapperUsesItsOriginalCodecInput() {
        Object source = new Slice(42);
        var encoded = DensitySnapshotEntries.encode(source, true, v -> new Columns((Slice) v),
                v -> new JsonPrimitive(((Slice) v).value()));
        assertEquals(42, encoded.getAsInt());
    }

    @Test void appliedValuesStillTakePriorityAndDirectEncodingSkipsMapping() {
        assertEquals(7, DensitySnapshotEntries.encode(1, true, n -> 7, JsonPrimitive::new).getAsInt());
        assertEquals(1, DensitySnapshotEntries.encode(1, false, n -> fail(), JsonPrimitive::new).getAsInt());
    }

    @Test void cancellationIsNotAnOptionalEntryFailure() {
        assertThrows(CancellationException.class, () -> DensitySnapshotEntries.add(new JsonObject(), "test:id",
                1, true, n -> n, n -> { throw new CancellationException(); }, new DensityFunctionReferences()));
    }

    @Test void brokenEntriesDoNotPoisonSharedRegistries() {
        var root = JsonParser.parseString("""
                {
                  "density_functions": {
                    "test:parent": {"argument":"vss:prediction_density/abc"},
                    "vss:prediction_density/abc": {"nodes":["test:bad"]},
                    "test:safe": {"type":"test:bad","noise":"test:bad"}
                  },
                  "custom_registries": {"minecraft:worldgen/noise_settings": {
                    "test:world":{"noise_router":{"final_density":"test:parent"}},
                    "test:good":{"noise_router":{"final_density":"test:safe"}}
                  }},
                  "registry_tags": {"minecraft:worldgen/density_function":{"test:tag":["test:parent","test:safe"]}}
                }
                """).getAsJsonObject();
        var definitions = root.getAsJsonObject("density_functions");
        var refs = new DensityFunctionReferences();
        for (boolean applied : new boolean[]{true, false}) {
            DensitySnapshotEntries.add(definitions, "test:bad", 1, applied, n -> n + 1,
                    n -> { throw new ClassCastException(); }, refs);
            assertFalse(definitions.has("test:bad"));
        }
        DensitySnapshotEntries.add(definitions, "test:next", 1, true, n -> n, JsonPrimitive::new, refs);
        var tags = root.getAsJsonObject("registry_tags");
        var cached = tags.getAsJsonObject("minecraft:worldgen/density_function");
        DensitySnapshotEntries.prune(root, new HashSet<>(Set.of("test:bad")));
        assertEquals(Set.of("test:safe", "test:next"), definitions.keySet());
        assertEquals(2, cached.getAsJsonArray("test:tag").size());
        assertEquals(1, tags.getAsJsonObject("minecraft:worldgen/density_function").getAsJsonArray("test:tag").size());
        assertEquals(Set.of("test:good"), root.getAsJsonObject("custom_registries")
                .getAsJsonObject("minecraft:worldgen/noise_settings").keySet());
    }
}
