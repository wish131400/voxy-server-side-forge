package dev.xantha.vss.client.prediction;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Apply production-name hooks directly to the unmodified shipped Forge JAR. */
class UltraTerraForgedSurfaceProductionMixinTest {
    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "vss.utfProductionJar", matches = ".+")
    void releasedSrgConditionsReceiveThePreviewHooks() throws Exception {
        var harness = new dev.xantha.vss.testutil.VoxyMixinHarness(System.getProperty("vss.utfProductionJar"), """
                {"required":true,"minVersion":"0.8","package":"dev.xantha.vss.mixin.client",
                 "compatibilityLevel":"JAVA_17","client":["UltraTerraForgedPredictionNearGroundMixin","UltraTerraForgedPredictionCellConditionMixin"]}
                """);
        for (String name : List.of("NearGroundCondition","CellCondition")) {
            var node=new ClassNode(); new ClassReader(harness.apply(
                    "com.pandaismyname1.ultraterraforged.world.worldgen.surface.condition."+name)).accept(node,0);
            var compute=node.methods.stream().filter(m->m.name.equals("m_183479_")).findFirst().orElseThrow();
            assertTrue(java.util.stream.StreamSupport.stream(compute.instructions.spliterator(),false)
                    .anyMatch(i->i instanceof MethodInsnNode c && c.name.contains("vss$preview")));
            assertTrue(node.methods.stream().anyMatch(m->m.name.contains("vss$previewChunk")));
        }
    }
}
