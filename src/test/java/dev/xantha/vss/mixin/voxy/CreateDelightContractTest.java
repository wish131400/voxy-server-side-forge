package dev.xantha.vss.mixin.voxy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import static org.junit.jupiter.api.Assertions.*;

class CreateDelightContractTest {
    private static ClassNode read(String prefix, String name) throws Exception {
        try (var files = Files.list(Path.of(System.getProperty("vss.cdrMods")));
             var jar = new ZipFile(files.filter(f -> f.getFileName().toString().startsWith(prefix)
                     && f.toString().endsWith(".jar")).findFirst().orElseThrow().toFile())) {
            var node = new ClassNode();
            new ClassReader(jar.getInputStream(jar.getEntry(name + ".class"))).accept(node, 0);
            return node;
        }
    }

    private static void api(ClassNode type, String name, String desc) {
        assertTrue(type.methods.stream().anyMatch(m -> m.name.equals(name) && m.desc.equals(desc)
                && (m.access & Opcodes.ACC_PUBLIC) != 0), type.name + "." + name + desc);
    }

    @Test @EnabledIfSystemProperty(named="vss.cdrMods",matches=".+")
    void rocketPacketsMatchReleasedApi() throws Exception {
        String pkg = "com/lightning/northstar/contraption/rocket/";
        var rocket = read("Northstar-0.", pkg + "RocketContraptionEntity");
        api(rocket, "getVelocity", "()F");
        api(rocket, "getCountdown", "()I");
        api(rocket, "getStatus", "()L" + pkg + "LaunchStatus;");
        api(rocket, "areThrustersEnabled", "()Z");
        api(rocket, "getVirtualSeats", "()Ljava/util/Map;");
        api(read("Northstar-0.",pkg + "packet/RocketSyncPacket"), "<init>", "(IIFL" + pkg + "LaunchStatus;Z)V");
        api(read("Northstar-0.",pkg + "packet/RocketSeatsPacket"), "<init>", "(ILjava/util/Map;)V");
        api(read("Northstar-0.","com/lightning/northstar/content/NorthstarPackets"), "getChannel",
                "()Lnet/minecraftforge/network/simple/SimpleChannel;");
    }

    @Test @EnabledIfSystemProperty(named="vss.cdrMods",matches=".+")
    void bumblezoneScopesRegistryAndCacheReadsOnly() throws Exception {
        String pkg = "com/telepathicgrunt/the_bumblezone/worldgen/dimension/";
        for (String name : new String[]{"BiomeRegistryHolder","BzChunkGenerator$BiomeNoise", "layer/BzBiomeBlobLayer",
                "layer/vanilla/Layer", "BiomeInfluencedNoiseSampler"}) {
            var node = read("the_bumblezone-", pkg + name);
            VoxyPredictionPlugin.scopeBumblezone(node);
            int hits = 0;
            for (var method : node.methods) for (var op : method.instructions) {
                if (op instanceof MethodInsnNode m && m.owner.endsWith("/BumblezoneContext")) {
                    assertEquals(Opcodes.GETSTATIC, op.getPrevious().getOpcode());
                    assertEquals(name.equals("BiomeInfluencedNoiseSampler") ? "cache" : "registry", m.name);
                    hits++;
                }
            }
            assertTrue(hits > 0, name);
        }
        api(read("the_bumblezone-",pkg + "NoVerticalBlendBiomeManager"), "<init>",
                "(Lnet/minecraft/world/level/biome/BiomeManager;Lnet/minecraft/world/level/biome/BiomeManager$NoiseBiomeSource;)V");
    }

    @Test @EnabledIfSystemProperty(named="vss.cdrMods",matches=".+")
    void seasonAndReplacementApisMatch() throws Exception {
        var pkg = "com/teamtea/eclipticseasons/";
        api(read("EclipticSeasons-",pkg + "api/EclipticSeasonsApi"),"isSeasonEnabled","(Lnet/minecraft/world/level/Level;)Z");
        api(read("EclipticSeasons-",pkg + "common/core/biome/WeatherManager"), "getSnowDepthAtBiome",
                "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/biome/Biome;)I");
        api(read("EclipticSeasons-",pkg + "common/core/biome/BiomeClimateManager"), "getSnowLine",
                "(Lnet/minecraft/world/level/biome/Biome;Z)I");
        api(read("biomereplacer-","net/werdei/biome_replacer/replacer/TerraBlenderReplacer"),
                "modifyPairList","(Ljava/util/List;Lnet/minecraft/core/Registry;)Ljava/util/List;");
        api(read("biomereplacer-","net/werdei/biome_replacer/replacer/BlueprintReplacer"),
                "adjustBiome","(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/biome/BiomeSource;)Lnet/minecraft/core/Holder;");
    }

    @Test void seasonAdapterPreservesStackAndIgnoresOtherResolvers() {
        var type = new ClassNode();
        var method = new MethodNode();
        type.methods.add(method);
        var call = new MethodInsnNode(Opcodes.INVOKEINTERFACE,"net/minecraft/world/level/ColorResolver",
                "getColor","(Lnet/minecraft/world/level/biome/Biome;DD)I",true);
        method.instructions.add(call);
        var unrelated = new MethodInsnNode(Opcodes.INVOKEINTERFACE,"example/Resolver",call.name,call.desc,true);
        method.instructions.add(unrelated);
        VoxyPredictionPlugin.seasonalTints(type);
        var adapted = (MethodInsnNode)method.instructions.getFirst();
        assertEquals(Opcodes.INVOKESTATIC, adapted.getOpcode());
        assertEquals("(Lnet/minecraft/world/level/ColorResolver;Lnet/minecraft/world/level/biome/Biome;DD)I", adapted.desc);
        assertSame(unrelated,method.instructions.getLast());
    }
}
