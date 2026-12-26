package dev.xantha.vss.testutil;

import com.google.gson.JsonObject;
import com.mojang.serialization.Lifecycle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

public final class TerrainPredictionFixtures {
    private static RegistryAccess access;
    private static HolderLookup.Provider sourceLookup;
    private TerrainPredictionFixtures() { }
    public static void bootstrap() {
        if (net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get() == null)
            net.minecraftforge.fml.loading.FMLPaths.loadAbsolutePaths(java.nio.file.Path.of("build/tmp/terrain-capability-tests"));
        net.minecraftforge.fml.loading.LoadingModList.of(List.of(), List.of(), null);
        dev.xantha.vss.client.prediction.ForgeTestBootstrap.prepare();
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        // Forge initializes state caches during loader startup, outside vanilla Bootstrap.
        // Standalone tests must do the same before querying liquid block states.
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
            for (var state : block.getStateDefinition().getPossibleStates()) state.initCache();
    }
    public static synchronized RegistryAccess access() {
        if (access == null) {
            var lookup = net.minecraft.data.registries.VanillaRegistries.createLookup();
            sourceLookup = lookup;
            var values = new ArrayList<Registry<?>>();
            net.minecraft.resources.RegistryDataLoader.WORLDGEN_REGISTRIES.forEach(data -> values.add(copy(lookup.lookupOrThrow(data.key()))));
            access = new RegistryAccess.ImmutableRegistryAccess(values);
        }
        return access;
    }
    public static synchronized HolderLookup.Provider sourceLookup() { access(); return sourceLookup; }
    public static RegistryAccess loadServerAccess() {
        var fallback = RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);
        try (var resources = new net.minecraft.server.packs.resources.MultiPackResourceManager(
                net.minecraft.server.packs.PackType.SERVER_DATA,
                List.of(net.minecraft.server.packs.repository.ServerPacksSource.createVanillaPackSource()))) {
            var values = new java.util.LinkedHashMap<net.minecraft.resources.ResourceKey<? extends Registry<?>>, Registry<?>>();
            fallback.registries().forEach(entry -> values.put(entry.key(), entry.value()));
            net.minecraft.resources.RegistryDataLoader.load(resources, fallback, net.minecraft.resources.RegistryDataLoader.WORLDGEN_REGISTRIES)
                    .registries().forEach(entry -> values.put(entry.key(), entry.value()));
            return new RegistryAccess.ImmutableRegistryAccess(values);
        }
    }
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T> Registry<T> copy(HolderLookup.RegistryLookup<T> source) {
        var result = new MappedRegistry<T>((net.minecraft.resources.ResourceKey) source.key(), Lifecycle.stable());
        source.listElements().forEach(holder -> result.register(holder.key(), holder.value(), com.mojang.serialization.Lifecycle.stable()));
        return result.freeze();
    }
    public static NoiseBasedChunkGenerator noise() {
        var registries = access();
        var original = sourceLookup.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD).value();
        // Datagen holders retain their lookup owner. Rebind to runtime registries
        // through the same strict codec contract used by the actual client decoder.
        var encoded = NoiseGeneratorSettings.DIRECT_CODEC.encodeStart(
                net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, sourceLookup), original)
                .getOrThrow(false, message -> { throw new IllegalArgumentException(message); });
        var rebound = NoiseGeneratorSettings.DIRECT_CODEC.parse(
                net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, registries), encoded)
                .getOrThrow(false, message -> { throw new IllegalArgumentException(message); });
        return new NoiseBasedChunkGenerator(new FixedBiomeSource(registries.registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS)),
                net.minecraft.core.Holder.direct(rebound));
    }
    public static JsonObject emptyRegistries() {
        var result = new JsonObject();
        for (String name : List.of("noises", "density_functions", "biomes", "configured_features", "placed_features"))
            result.add(name, new JsonObject());
        return result;
    }
}
