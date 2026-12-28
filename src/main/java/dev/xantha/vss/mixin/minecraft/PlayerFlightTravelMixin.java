package dev.xantha.vss.mixin.minecraft;

import org.spongepowered.asm.mixin.injection.Redirect;
import dev.xantha.vss.networking.server.hints.PlayerFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Let higher-priority redirects own contested calls on Forge without MixinExtras.
@Mixin(priority = 800, value = LivingEntity.class)
abstract class PlayerFlightTravelMixin {
    // Keep vanilla movement, collision resolution and validation. Only missing cells read as air.
    @Redirect(require = 0, method = {"travel"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState vss$flightBlock(Level level, BlockPos pos) {
        if ((Object)this instanceof ServerPlayer player && PlayerFlight.skipping(player)
                && !level.hasChunkAt(pos)) return Blocks.AIR.defaultBlockState();
        return level.getBlockState(pos);
    }

    @Redirect(require = 0, method = {"travel"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;"))
    private FluidState vss$flightFluid(Level level, BlockPos pos) {
        if ((Object)this instanceof ServerPlayer player && PlayerFlight.skipping(player)
                && !level.hasChunkAt(pos)) return Fluids.EMPTY.defaultFluidState();
        return level.getFluidState(pos);
    }
}
