package dev.xantha.vss.mixin.client;

import dev.xantha.vss.client.prediction.feature.FeatureStampLevel;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.CappedProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(CappedProcessor.class)
public abstract class CappedProcessorPredictionSeedMixin {
    // A prediction level has no ServerLevel. The next call reads the seed from the prediction level itself.
    @Redirect(method = "finalizeProcessing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/ServerLevelAccessor;getLevel()Lnet/minecraft/server/level/ServerLevel;"))
    private ServerLevel vss$predictionServerLevel(ServerLevelAccessor level) {
        return level instanceof FeatureStampLevel ? null : level.getLevel();
    }

    @Redirect(method = "finalizeProcessing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;getSeed()J"))
    private long vss$predictionSeed(ServerLevel server, ServerLevelAccessor level, BlockPos offset, BlockPos pivot,
                                    List<StructureBlockInfo> original, List<StructureBlockInfo> processed,
                                    StructurePlaceSettings settings) {
        return server == null && level instanceof FeatureStampLevel prediction ? prediction.getSeed() : server.getSeed();
    }
}
