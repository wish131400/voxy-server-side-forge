package dev.xantha.vss.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Only adapters that actually invoke ColorResolver are patched. */
@Pseudo
@Mixin(remap = false, targets = {
    "me.cortex.voxy.client.core.model.ModelFactory$1",
    "me.cortex.voxy.client.core.model.ModelFactory$2"
})
abstract class SeasonalBiomeTintMixin {}
