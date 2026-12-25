package dev.xantha.vss.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/** Field reads are scoped by the plugin, including both static and instance methods. */
@Pseudo
@Mixin(remap = false, targets = {
    "com.telepathicgrunt.the_bumblezone.worldgen.dimension.BiomeRegistryHolder",
    "com.telepathicgrunt.the_bumblezone.worldgen.dimension.BzChunkGenerator$BiomeNoise",
    "com.telepathicgrunt.the_bumblezone.worldgen.dimension.layer.BzBiomeBlobLayer",
    "com.telepathicgrunt.the_bumblezone.worldgen.dimension.layer.vanilla.Layer",
    "com.telepathicgrunt.the_bumblezone.worldgen.dimension.BiomeInfluencedNoiseSampler"
})
abstract class BumblezoneRegistryMixin {}
