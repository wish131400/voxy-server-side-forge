package dev.xantha.vss.compat;

import static org.junit.jupiter.api.Assertions.*;
import dev.xantha.vss.testutil.VoxyMixinHarness;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.tree.analysis.Analyzer;
import org.objectweb.asm.tree.analysis.BasicVerifier;

// Sponge allows only one transformer per test JVM. Keep the node fixture isolated.
class VoxyNodeCommitMixinApplicationTest {
    @Test void actualAsyncNodeManagerRoutesGeometryThroughTheCommitHook() throws Exception {
        var config = """
            {"required":true,"minVersion":"0.8","package":"dev.xantha.vss.mixin",
             "plugin":"dev.xantha.vss.mixin.voxy.VoxyPredictionPlugin",
             "compatibilityLevel":"JAVA_17","client":["voxy.PredictionVoxyNodeCommitMixin",
             "voxy.PredictionVoxyNodeDispatchMixin"],"injectors":{"defaultRequire":1}}
            """;
        var harness = new VoxyMixinHarness(System.getProperty("vss.voxyJar"), config);
        assertTrue(dev.xantha.vss.mixin.voxy.VoxyPredictionPlugin.supportsNodeCommit(harness::getClassNode));
        String hierarchy = "me.cortex.voxy.client.core.rendering.hierachical.";
        var async = new ClassNode();
        var nodes = new ClassNode();
        new ClassReader(harness.apply(hierarchy + "AsyncNodeManager")).accept(async, 0);
        new ClassReader(harness.apply(hierarchy + "NodeManager")).accept(nodes, 0);
        assertTrue(nodes.interfaces.contains("dev/xantha/vss/compat/VoxyPredictionBridge$NodeCommit"));
        for (var method : nodes.methods) {
            if (!(method.name.equals("updateChildSectionsInner") && method.desc.equals("(JIB)V")
                    || method.name.equals("finishRequest") && method.desc.equals(
                    "(ILme/cortex/voxy/client/core/rendering/hierachical/NodeChildRequest;)V"))) continue;
            new Analyzer<>(new BasicVerifier()).analyze(nodes.name, method);
            var calls = java.util.stream.StreamSupport.stream(method.instructions.spliterator(), false)
                    .filter(MethodInsnNode.class::isInstance).map(MethodInsnNode.class::cast).toList();
            long warnings = calls.stream().filter(c -> c.getOpcode() == Opcodes.INVOKESTATIC
                    && c.owner.equals("me/cortex/voxy/common/Logger") && c.name.equals("warn")
                    && c.desc.equals("([Ljava/lang/Object;)V")).count();
            assertEquals(warnings, calls.stream().filter(c -> c.name.equals("allowNodeWarning")).count(), method.name);
        }
        assertTrue(async.interfaces.contains("dev/xantha/vss/compat/VoxyPredictionBridge$NodeCommitDispatch"));
        assertTrue(async.methods.stream().flatMap(m -> java.util.stream.StreamSupport.stream(m.instructions.spliterator(), false))
                .anyMatch(i -> i instanceof MethodInsnNode c && c.owner.equals("dev/xantha/vss/compat/VoxyPredictionBridge")
                        && c.name.equals("dispatchGeometryResult")));
        for (MethodNode method : async.methods) new Analyzer<>(new BasicVerifier()).analyze(async.name, method);
    }
}
