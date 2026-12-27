package dev.xantha.vss.compat.transform;

import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Only replace a full, adjacent server-state read. Named and SRG names both occur in Forge. */
public final class LithostitchedNoiseTransformer {
    private LithostitchedNoiseTransformer() { }

    private record Lookup(String level, String server, String source, String state, String getLevel,
                          String getSource, String getState) {
        boolean matches(MethodInsnNode a, MethodInsnNode b, MethodInsnNode c) {
            return a.getOpcode() == Opcodes.INVOKEINTERFACE && a.owner.equals(level)
                    && a.name.equals(getLevel) && a.desc.equals("()L" + server + ";")
                    && b.getOpcode() == Opcodes.INVOKEVIRTUAL && b.owner.equals(server)
                    && b.name.equals(getSource) && b.desc.equals("()L" + source + ";")
                    && c.getOpcode() == Opcodes.INVOKEVIRTUAL && c.owner.equals(source)
                    && c.name.equals(getState) && c.desc.equals("()L" + state + ";");
        }
    }

    private static final Lookup NAMED = new Lookup("net/minecraft/world/level/WorldGenLevel",
            "net/minecraft/server/level/ServerLevel", "net/minecraft/server/level/ServerChunkCache",
            "net/minecraft/world/level/levelgen/RandomState", "getLevel", "getChunkSource", "randomState");
    private static final Lookup SRG = new Lookup(NAMED.level, NAMED.server, NAMED.source, NAMED.state,
            "m_6018_", "m_7726_", "m_214994_");

    public static int instrument(ClassNode node) {
        if (!node.name.startsWith("dev/worldgen/lithostitched/")) return 0;
        String method = node.name.endsWith("/NoiseSlopePlacement") ? "count"
                : node.name.endsWith("/PlacementCondition$Context") ? "create" : null;
        int changes = 0;
        for (var m : node.methods) {
            if (!m.name.equals(method)) continue;
            for (var i : m.instructions.toArray()) {
                if (!(i instanceof MethodInsnNode a) || !(a.getNext() instanceof MethodInsnNode b)
                        || !(b.getNext() instanceof MethodInsnNode c)) continue;
                var lookup = NAMED.matches(a, b, c) ? NAMED : SRG.matches(a, b, c) ? SRG : null;
                if (lookup == null) continue;
                m.instructions.set(a, new MethodInsnNode(Opcodes.INVOKESTATIC,
                        "dev/xantha/vss/client/prediction/feature/PredictionLevelNoise", "placementState",
                        "(L" + lookup.level + ";)L" + lookup.state + ";", false));
                m.instructions.remove(b);
                m.instructions.remove(c);
                changes++;
            }
        }
        return changes;
    }
}
