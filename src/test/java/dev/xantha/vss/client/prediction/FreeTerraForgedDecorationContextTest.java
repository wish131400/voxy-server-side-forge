package dev.xantha.vss.client.prediction;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.google.gson.JsonObject;
import dev.xantha.vss.common.worldgen.WorldgenTemplateResources;
import dev.xantha.vss.networking.payloads.WorldgenProfileS2CPayload.DimensionProfile;
import dev.xantha.vss.testutil.TerrainPredictionFixtures;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarFile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.RandomState;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

class FreeTerraForgedDecorationContextTest {
    @BeforeAll static void bootstrap() { ClientTerrainSamplerTest.bootstrapMinecraft(); }

    @Test void predictionStateDoesNotReadServerWorldAndOrdinaryWorldRetainsItsServer() {
        var sampler = sampler(new JsonObject());
        var state = mock(RandomState.class);when(sampler.randomStateContext()).thenReturn(state);
        var level = new PredictionDecorationLevel(sampler, sampler, TerrainPredictionFixtures.access(), 0, 0);
        assertSame(state, FreeTerraForgedDecorationContext.randomState(level));
        assertThrows(UnsupportedOperationException.class, level::getLevel);
        assertThrows(UnsupportedOperationException.class, level::getServer);
        var world = mock(WorldGenLevel.class);var server = mock(MinecraftServer.class);
        when(world.getServer()).thenReturn(server);
        assertSame(server, FreeTerraForgedDecorationContext.templateServer(world, Runnable.class));
        assertThrows(IllegalArgumentException.class, () -> FreeTerraForgedDecorationContext.templateServer(level, Runnable.class));
    }

    @Test
    @EnabledIfSystemProperty(named="vss.freeTerraForgedJar",matches=".+")
    void originalReleasedTemplateManagerLoadsAuthoritativeNbtThroughReadOnlyInterface() throws Exception {
        Path path = Path.of(System.getProperty("vss.freeTerraForgedJar"));
        var encoded = new JsonObject();var changes = new HashMap<String,byte[]>();
        ResourceLocation resource = new ResourceLocation("freeterraforged:structures/trees/oak/small/oak_bush_1.nbt");
        String apiName = "etcodehome.freeterraforged.server.FTFMinecraftServer";
        try (var jar = new JarFile(path.toFile())) {
            if (jar.getJarEntry("data/" + resource.getNamespace() + "/" + resource.getPath()) == null) {
                resource = new ResourceLocation("reterraforged:structures/trees/oak/small/oak_bush_1.nbt");
                apiName = "raccoonman.reterraforged.server.RTFMinecraftServer";
            }
            var entry = jar.getJarEntry("data/" + resource.getNamespace() + "/" + resource.getPath());
            assertNotNull(entry);
            encoded.addProperty(WorldgenTemplateResources.key(resource).toString(), Base64.getEncoder().encodeToString(
                    jar.getInputStream(entry).readAllBytes()));
            for (var clazz : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                var node = new ClassNode();new ClassReader(jar.getInputStream(clazz)).accept(node, 0);
                if (dev.xantha.vss.compat.transform.FreeTerraForgedDecorationTransformer.instrument(node) == 0) continue;
                var writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);node.accept(writer);
                changes.put(node.name.replace('/','.'),writer.toByteArray());
            }
        }
        try (var loader = new java.net.URLClassLoader(new java.net.URL[]{path.toUri().toURL()},getClass().getClassLoader()) {
            @Override protected Class<?> findClass(String name) throws ClassNotFoundException {
                byte[] replacement=changes.get(name);
                return replacement==null?super.findClass(name):defineClass(name,replacement,0,replacement.length);
            }
        }) {
            var sampler = sampler(encoded);
            var level = new PredictionDecorationLevel(sampler, sampler, TerrainPredictionFixtures.access(), 0, 0);
            Class<?> api = loader.loadClass(apiName);
            Object proxy = FreeTerraForgedDecorationContext.templateServer(level, api);
            assertTrue(api.isInstance(proxy));assertFalse(proxy instanceof MinecraftServer);
            assertSame(proxy, FreeTerraForgedDecorationContext.templateServer(level, api));
            var neighbor = new PredictionDecorationLevel(sampler, sampler, TerrainPredictionFixtures.access(), 1, 0);
            assertSame(proxy, FreeTerraForgedDecorationContext.templateServer(neighbor, api), "one sampler shares parsed templates across chunks");
            Object manager = api.getMethod("getFeatureTemplateManager").invoke(proxy);
            Object template = manager.getClass().getMethod("load", ResourceLocation.class).invoke(manager, resource);
            assertNotNull(template, "the released parser must load the exact server template bytes");
            assertSame(template, manager.getClass().getMethod("load", ResourceLocation.class).invoke(manager, resource));
            String featureName = apiName.substring(0, apiName.indexOf("server.")) + "world.worldgen.feature.template.TemplateFeature";
            var feature = loader.loadClass(featureName);
            var mirror = feature.getDeclaredMethod("nextMirror", net.minecraft.util.RandomSource.class);mirror.setAccessible(true);
            assertNotNull(mirror.invoke(null, net.minecraft.util.RandomSource.create(1)));
            assertThrows(UnsupportedOperationException.class, () -> level.featureTemplateBytes(new ResourceLocation("other:structures/tree.nbt")));
        }
    }

    private static ClientTerrainSampler sampler(JsonObject templates) {
        var sampler = mock(ClientTerrainSampler.class);
        when(sampler.profile()).thenReturn(new DimensionProfile(new ResourceLocation("minecraft:overworld"),
                1,-64,384,"noise","minecraft:overworld",1));
        when(sampler.structureTemplates()).thenReturn(templates);
        return sampler;
    }
}
