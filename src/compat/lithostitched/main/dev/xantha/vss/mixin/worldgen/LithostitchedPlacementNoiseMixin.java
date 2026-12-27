package dev.xantha.vss.mixin.worldgen;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Optional targets. The plugin replaces only the complete, verified server noise lookup. */
@Pseudo
@Mixin(targets = {
        "dev.worldgen.lithostitched.worldgen.placementmodifier.NoiseSlopePlacement",
        "dev.worldgen.lithostitched.impl.worldgen.placementmodifier.NoiseSlopePlacement",
        "dev.worldgen.lithostitched.worldgen.placementcondition.PlacementCondition$Context",
        "dev.worldgen.lithostitched.api.worldgen.placementcondition.PlacementCondition$Context"
}, remap = false)
public abstract class LithostitchedPlacementNoiseMixin { }
