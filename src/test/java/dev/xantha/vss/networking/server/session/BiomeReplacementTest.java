package dev.xantha.vss.networking.server.session;

import com.google.gson.JsonParser;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BiomeReplacementTest {
    @Test void providerOutputsChangeOnceAndMatchSelectorsRemainIntact() {
        var provider = JsonParser.parseString("""
            {"overlays":[{"matches_biomes":["test:a"],"biome_source":{"biome":"test:a"}}],
             "biomes":[{"biome":"test:sky","parameters":{}},{"biome":"test:d"}]}
            """).getAsJsonObject();
        BlueprintBiomeSnapshot.replaceOutputs(provider, Map.of("test:a","test:b", "test:b","test:c",
                "test:sky","blueprint:original_source_marker"));
        var overlay = provider.getAsJsonArray("overlays").get(0).getAsJsonObject();
        assertEquals("test:a", overlay.getAsJsonArray("matches_biomes").get(0).getAsString());
        assertEquals("test:b", overlay.getAsJsonObject("biome_source").get("biome").getAsString());
        var biomes = provider.getAsJsonArray("biomes");
        assertEquals("blueprint:original_source_marker", biomes.get(0).getAsJsonObject().get("biome").getAsString());
        assertEquals("test:d", biomes.get(1).getAsJsonObject().get("biome").getAsString());
    }
}
