package dev.xantha.vss.mixin.voxy;

import dev.xantha.vss.compat.VoxyPredictionBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.hierachical.AsyncNodeManager", remap = false)
public abstract class PredictionVoxyNodeDispatchMixin implements VoxyPredictionBridge.NodeCommitDispatch {
    @Redirect(method = "run()V", at = @At(value = "INVOKE", target =
            "Lme/cortex/voxy/client/core/rendering/hierachical/NodeManager;processGeometryResult(Lme/cortex/voxy/client/core/rendering/building/BuiltSection;)V"))
    private void vss$commitPredictionMesh(@Coerce Object nodes, @Coerce Object mesh) {
        VoxyPredictionBridge.dispatchGeometryResult(nodes, mesh);
    }
}
