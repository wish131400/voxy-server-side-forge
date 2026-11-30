package dev.xantha.vss.mixin.client;

import dev.xantha.vss.client.prediction.feature.FeatureStampLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSimulatedReader;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skip RoadWeaver's server-level lookup where its road query would return false for the dimension. */
@Pseudo
@Mixin(targets = "net.shiroha233.roadweaver.persistence.RoadSpatialIndex", remap = false)
public abstract class RoadWeaverPredictionRoadQueryMixin {
    @Inject(method = "isNearRoad(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vss$predictionWorldGenLevel(WorldGenLevel level, BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (vss$isNonOverworldPrediction(level)) result.setReturnValue(false);
    }

    @Inject(method = "isNearRoad(Lnet/minecraft/world/level/LevelSimulatedReader;Lnet/minecraft/core/BlockPos;)Z",
            at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void vss$predictionSimulatedReader(LevelSimulatedReader level, BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (vss$isNonOverworldPrediction(level)) result.setReturnValue(false);
    }

    @Unique
    private static boolean vss$isNonOverworldPrediction(LevelSimulatedReader level) {
        if (!(level instanceof FeatureStampLevel prediction)) return false;
        var dimension = prediction.predictionDimension();
        return dimension != null && !Level.OVERWORLD.location().equals(dimension);
    }
}
