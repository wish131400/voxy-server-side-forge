package dev.xantha.vss.client;

import com.google.common.collect.ImmutableList;
import dev.xantha.vss.common.VSSLogger;
import dev.xantha.vss.config.VSSClientConfig;
import dev.xantha.vss.config.VSSServerConfig;
import dev.xantha.vss.networking.client.VSSClientNetworking;
import dev.xantha.vss.networking.server.VSSServerNetworking;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import me.jellysquid.mods.sodium.client.gui.options.OptionGroup;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpact;
import me.jellysquid.mods.sodium.client.gui.options.OptionImpl;
import me.jellysquid.mods.sodium.client.gui.options.OptionPage;
import me.jellysquid.mods.sodium.client.gui.options.control.CyclingControl;
import me.jellysquid.mods.sodium.client.gui.options.control.SliderControl;
import me.jellysquid.mods.sodium.client.gui.options.control.TickBoxControl;
import me.jellysquid.mods.sodium.client.gui.options.storage.OptionStorage;
import dev.xantha.vss.client.prediction.PredictionPerformanceProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class VSSVoxyOptionsIntegration {
    private VSSVoxyOptionsIntegration() {
    }

    public static Screen createSodiumConfigScreen(Screen parent) {
        try {
            Class<?> screenClass = Class.forName("me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI");
            List<OptionPage> pages = createPages();
            Object screen = screenClass.getConstructor(Screen.class).newInstance(parent);
            // Register both pages so the tab strip lists them, then open the sync page.
            Field pagesField = findPagesField(screenClass);
            if (pagesField != null) {
                pagesField.setAccessible(true);
                Object value = pagesField.get(screen);
                if (value instanceof List<?> existing) {
                    @SuppressWarnings("unchecked")
                    List<OptionPage> typed = (List<OptionPage>) existing;
                    addPages(typed, pages);
                }
            }
            // setPage rebuilds widgets and needs the font supplied by Screen.init.
            Field currentPage = screenClass.getDeclaredField("currentPage");
            currentPage.setAccessible(true);
            currentPage.set(screen, pages.get(0));
            return screen instanceof Screen sodiumScreen ? sodiumScreen : null;
        } catch (Throwable failure) {
            VSSLogger.warn("Failed to open VSS Embeddium options screen", failure);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    public static void addPage(Object sodiumOptionsScreen) {
        try {
            Field pagesField = findPagesField(sodiumOptionsScreen.getClass());
            if (pagesField == null) {
                return;
            }
            pagesField.setAccessible(true);
            List<OptionPage> pages = (List<OptionPage>) pagesField.get(sodiumOptionsScreen);
            addPage(pages);
        } catch (Throwable e) {
            VSSLogger.warn("Failed to add VSS options page to Embeddium/Sodium options", e);
        }
    }

    public static void addPage(List<OptionPage> pages) {
        if (pages == null) {
            return;
        }
        try {
            if (addPages(pages, createPages())) {
                VSSLogger.info("Added Voxy Server Side options pages to Embeddium/Sodium options");
            }
        } catch (Throwable e) {
            VSSLogger.warn("Failed to build VSS options page; leaving video settings unchanged", e);
        }
    }

    private static boolean addPages(List<OptionPage> pages, List<OptionPage> additions) {
        boolean added = false;
        for (OptionPage page : additions) {
            if (containsPageNamed(pages, page.getName().getString())) {
                continue;
            }
            int insertAt = findVoxyPageIndex(pages) + 1;
            if (insertAt <= 0) {
                insertAt = pages.size();
            }
            pages.add(insertAt, page);
            added = true;
        }
        return added;
    }

    private static boolean containsPageNamed(List<OptionPage> pages, String name) {
        for (OptionPage existing : pages) {
            if (name.equals(existing.getName().getString())) {
                return true;
            }
        }
        return false;
    }

    private static int findVoxyPageIndex(List<OptionPage> pages) {
        OptionPage voxyPage = getVoxyOptionPage();
        if (voxyPage != null) {
            int index = pages.indexOf(voxyPage);
            if (index >= 0) {
                return index;
            }
        }

        for (int i = 0; i < pages.size(); i++) {
            String pageName = pages.get(i).getName().getString();
            if ("Voxy".equals(pageName)) {
                return i;
            }
        }
        return -1;
    }

    private static OptionPage getVoxyOptionPage() {
        try {
            Class<?> pagesClass = Class.forName("me.cortex.voxy.client.config.VoxyConfigScreenPages");
            Field pageField = pagesClass.getField("voxyOptionPage");
            Object value = pageField.get(null);
            return value instanceof OptionPage page ? page : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field findPagesField(Class<?> type) {
        Class<?> cursor = type;
        while (cursor != null) {
            try {
                return cursor.getDeclaredField("pages");
            } catch (NoSuchFieldException ignored) {
                cursor = cursor.getSuperclass();
            }
        }
        return null;
    }

    private static List<OptionPage> createPages() {
        return Boolean.TRUE.equals(dev.xantha.vss.client.prediction.PredictionCoreAffinity.diagnostics().get("supported"))
                ? ImmutableList.of(createSyncPage(), createCpuPage(), createPredictionPage())
                : ImmutableList.of(createSyncPage(), createPredictionPage());
    }

    private static OptionPage createSyncPage() {
        List<OptionGroup> groups = new ArrayList<>();
        ClientStorage clientStorage = new ClientStorage();
        ServerStorage serverStorage = new ServerStorage();

        groups.add(OptionGroup.createBuilder()
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.receive_server_lods"))
                        .setTooltip(Component.translatable("vss.voxy_options.receive_server_lods.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.receiveServerLods = value, config -> config.receiveServerLods)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.local_chunk_ingestion"))
                        .setTooltip(Component.translatable("vss.voxy_options.local_chunk_ingestion.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enableLocalChunkIngestion = value, config -> config.enableLocalChunkIngestion)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.off_thread_processing"))
                        .setTooltip(Component.translatable("vss.voxy_options.off_thread_processing.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.offThreadSectionProcessing = value, config -> config.offThreadSectionProcessing)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.xaero_map_bridge"))
                        .setTooltip(Component.translatable("vss.voxy_options.xaero_map_bridge.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enableXaeroMapBridge = value, config -> config.enableXaeroMapBridge)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .build());

        groups.add(OptionGroup.createBuilder()
                .add(OptionImpl.createBuilder(int.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.client_lod_distance"))
                        .setTooltip(Component.translatable("vss.voxy_options.client_lod_distance.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                0,
                                VSSClientConfig.MAX_LOD_DISTANCE_CHUNKS,
                                16,
                                VSSVoxyOptionsIntegration::formatChunksAuto))
                        .setBinding((config, value) -> config.lodDistanceChunks = value, config -> config.lodDistanceChunks)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .add(OptionImpl.createBuilder(int.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.desired_bandwidth"))
                        .setTooltip(Component.translatable("vss.voxy_options.desired_bandwidth.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, VSSClientConfig.MAX_DESIRED_BANDWIDTH_KBPS, 1, VSSVoxyOptionsIntegration::formatKbpsAuto))
                        .setBinding((config, value) -> {
                            config.desiredBandwidthKbps = value;
                            Minecraft.getInstance().execute(VSSClientNetworking::sendBandwidthPreference);
                        }, config -> config.desiredBandwidthKbps)
                        .setImpact(OptionImpact.LOW)
                        .build())
                .build());

        if (canEditLocalServerConfig()) {
            groups.add(OptionGroup.createBuilder()
                    .add(OptionImpl.createBuilder(boolean.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.server_sync"))
                        .setTooltip(Component.translatable("vss.voxy_options.server_sync.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enabled = value, config -> config.enabled)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .add(OptionImpl.createBuilder(boolean.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.generation"))
                        .setTooltip(Component.translatable("vss.voxy_options.generation.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enableChunkGeneration = value, config -> config.enableChunkGeneration)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .build());

            groups.add(OptionGroup.createBuilder()
                    .add(OptionImpl.createBuilder(boolean.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.far_player_sync"))
                        .setTooltip(Component.translatable("vss.voxy_options.far_player_sync.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.farPlayerSyncEnabled = value, config -> config.farPlayerSyncEnabled)
                        .setImpact(OptionImpact.LOW)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.far_player_sync_interval"))
                        .setTooltip(Component.translatable("vss.voxy_options.far_player_sync_interval.tooltip"))
                        .setControl(option -> new SliderControl(option, 1, 100, 1, VSSVoxyOptionsIntegration::formatTicks))
                        .setBinding((config, value) -> config.farPlayerSyncIntervalTicks = value, config -> config.farPlayerSyncIntervalTicks)
                        .setImpact(OptionImpact.LOW)
                        .build())
                    .build());

            groups.add(OptionGroup.createBuilder()
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.server_lod_distance"))
                        .setTooltip(Component.translatable("vss.voxy_options.server_lod_distance.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                VSSServerConfig.MIN_LOD_DISTANCE_CHUNKS,
                                VSSServerConfig.MAX_LOD_DISTANCE_CHUNKS,
                                1,
                                VSSVoxyOptionsIntegration::formatChunks))
                        .setBinding((config, value) -> config.lodDistanceChunks = value, config -> config.lodDistanceChunks)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.server_bandwidth"))
                        .setTooltip(Component.translatable("vss.voxy_options.server_bandwidth.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                VSSServerConfig.MIN_TOTAL_BANDWIDTH_KBPS,
                                VSSServerConfig.MAX_TOTAL_BANDWIDTH_KBPS,
                                1,
                                VSSVoxyOptionsIntegration::formatKbps))
                        .setBinding(
                                VSSServerConfig::setTotalBandwidthKbpsUnsaved,
                                VSSServerConfig::getTotalBandwidthKbpsRounded)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.server_queue_count"))
                        .setTooltip(Component.translatable("vss.voxy_options.server_queue_count.tooltip"))
                        .setControl(option -> new SliderControl(option,
                                VSSServerConfig.MIN_SEND_QUEUE_LIMIT_PER_PLAYER,
                                VSSServerConfig.MAX_SEND_QUEUE_LIMIT_PER_PLAYER,
                                1, VSSVoxyOptionsIntegration::formatColumns))
                        .setBinding((config, value) -> config.sendQueueLimitPerPlayer = value, config -> config.sendQueueLimitPerPlayer)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.server_queue_memory"))
                        .setTooltip(Component.translatable("vss.voxy_options.server_queue_memory.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                VSSServerConfig.MIN_SEND_QUEUE_BYTES_PER_PLAYER / VSSServerConfig.BYTES_PER_MIB,
                                VSSServerConfig.MAX_SEND_QUEUE_BYTES_PER_PLAYER / VSSServerConfig.BYTES_PER_MIB,
                                4,
                                VSSVoxyOptionsIntegration::formatMiB))
                        .setBinding(
                                (config, value) -> config.sendQueueBytesLimitPerPlayer = Math.multiplyExact(value, VSSServerConfig.BYTES_PER_MIB),
                                VSSServerConfig::getSendQueueBytesMiBRounded)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.sync_near_rate"))
                        .setTooltip(Component.translatable("vss.voxy_options.sync_near_rate.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_SYNC_RATE_LIMIT_PER_TICK,
                                VSSServerConfig.MAX_SYNC_RATE_LIMIT_PER_TICK, 1, VSSVoxyOptionsIntegration::formatNearRequestsPerTick))
                        .setBinding((config, value) -> config.nearSyncRateLimitPerTick = value, config -> config.nearSyncRateLimitPerTick)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.sync_mid_rate"))
                        .setTooltip(Component.translatable("vss.voxy_options.sync_mid_rate.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_SYNC_RATE_LIMIT_PER_TICK,
                                VSSServerConfig.MAX_SYNC_RATE_LIMIT_PER_TICK, 1, VSSVoxyOptionsIntegration::formatRequestsPerTick))
                        .setBinding((config, value) -> config.midSyncRateLimitPerTick = value, config -> config.midSyncRateLimitPerTick)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.sync_far_rate"))
                        .setTooltip(Component.translatable("vss.voxy_options.sync_far_rate.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_SYNC_RATE_LIMIT_PER_TICK,
                                VSSServerConfig.MAX_SYNC_RATE_LIMIT_PER_TICK, 1, VSSVoxyOptionsIntegration::formatRequestsPerTick))
                        .setBinding((config, value) -> config.farSyncRateLimitPerTick = value, config -> config.farSyncRateLimitPerTick)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.sync_distant_rate"))
                        .setTooltip(Component.translatable("vss.voxy_options.sync_distant_rate.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_SYNC_RATE_LIMIT_PER_TICK,
                                VSSServerConfig.MAX_SYNC_RATE_LIMIT_PER_TICK, 1, VSSVoxyOptionsIntegration::formatRequestsPerTick))
                        .setBinding((config, value) -> config.distantSyncRateLimitPerTick = value, config -> config.distantSyncRateLimitPerTick)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.dirty_broadcast_interval"))
                        .setTooltip(Component.translatable("vss.voxy_options.dirty_broadcast_interval.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                VSSServerConfig.MIN_DIRTY_BROADCAST_INTERVAL_TICKS,
                                VSSServerConfig.MAX_DIRTY_BROADCAST_INTERVAL_TICKS,
                                1,
                                VSSVoxyOptionsIntegration::formatTicks))
                        .setBinding((config, value) -> config.dirtyBroadcastIntervalTicks = value, config -> config.dirtyBroadcastIntervalTicks)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.disk_reader_threads"))
                        .setTooltip(Component.translatable("vss.voxy_options.disk_reader_threads.tooltip"))
                        .setControl(option -> new SliderControl(
                                option,
                                VSSServerConfig.MIN_DISK_READER_THREADS,
                                VSSServerConfig.MAX_DISK_READER_THREADS,
                                1,
                                VSSVoxyOptionsIntegration::formatThreads))
                        .setBinding((config, value) -> config.diskReaderThreads = value, config -> config.diskReaderThreads)
                        .setImpact(OptionImpact.MEDIUM)
                        .build())
                    .build());

            groups.add(OptionGroup.createBuilder()
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.singleplayer_generation_concurrency"))
                        .setTooltip(Component.translatable("vss.voxy_options.singleplayer_generation_concurrency.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_GENERATION_LIMIT,
                                VSSServerConfig.MAX_GENERATION_CONCURRENCY_LIMIT_PER_PLAYER, 1, VSSVoxyOptionsIntegration::formatColumns))
                        .setBinding((config, value) -> config.singleplayerGenerationConcurrencyLimit = value, config -> config.singleplayerGenerationConcurrencyLimit)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.generation_player_concurrency"))
                        .setTooltip(Component.translatable("vss.voxy_options.generation_player_concurrency.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_GENERATION_LIMIT,
                                VSSServerConfig.MAX_GENERATION_CONCURRENCY_LIMIT_PER_PLAYER, 1, VSSVoxyOptionsIntegration::formatColumns))
                        .setBinding((config, value) -> config.generationConcurrencyLimitPerPlayer = value, config -> config.generationConcurrencyLimitPerPlayer)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .add(OptionImpl.createBuilder(int.class, serverStorage)
                        .setName(Component.translatable("vss.voxy_options.generation_global_concurrency"))
                        .setTooltip(Component.translatable("vss.voxy_options.generation_global_concurrency.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSServerConfig.MIN_GENERATION_LIMIT,
                                VSSServerConfig.MAX_GENERATION_CONCURRENCY_LIMIT_GLOBAL, 1, VSSVoxyOptionsIntegration::formatColumns))
                        .setBinding((config, value) -> config.generationConcurrencyLimitGlobal = value, config -> config.generationConcurrencyLimitGlobal)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                    .build());
        }

        return new OptionPage(Component.translatable("vss.voxy_options.sync_title"), ImmutableList.copyOf(groups));
    }

    private static OptionPage createPredictionPage() {
        List<OptionGroup> groups = new ArrayList<>();
        ClientStorage clientStorage = new ClientStorage();

        if (canEditLocalServerConfig()) {
            ServerStorage serverStorage = new ServerStorage();
            groups.add(OptionGroup.createBuilder()
                    .add(OptionImpl.createBuilder(boolean.class, serverStorage)
                            .setName(Component.translatable("vss.voxy_options.prediction_sync"))
                            .setTooltip(Component.translatable("vss.voxy_options.prediction_sync.tooltip"))
                            .setControl(TickBoxControl::new)
                            .setBinding((config, value) -> config.enablePredictionSync = value, config -> config.enablePredictionSync)
                            .setImpact(OptionImpact.HIGH).build())
                    .build());
        }

        var tierOption = OptionImpl.createBuilder(PredictionPerformanceProfile.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.performance_tier"))
                        .setTooltip(Component.translatable("vss.voxy_options.performance_tier.tooltip"))
                        .setControl(option -> new CyclingControl<>(option, PredictionPerformanceProfile.class,
                                new Component[]{
                                        formatTier(PredictionPerformanceProfile.LOW),
                                        formatTier(PredictionPerformanceProfile.MEDIUM),
                                        formatTier(PredictionPerformanceProfile.HIGH),
                                        formatTier(PredictionPerformanceProfile.CUSTOM)}))
                        .setBinding((config, value) -> config.performanceTier = value.configName(),
                                config -> PredictionPerformanceProfile.fromName(config.performanceTier))
                        .setImpact(OptionImpact.HIGH).build();
        var threadOption = OptionImpl.createBuilder(int.class, clientStorage)
                .setName(Component.translatable("vss.voxy_options.prediction_worker_threads"))
                .setTooltip(Component.translatable("vss.voxy_options.prediction_worker_threads.tooltip"))
                .setControl(option -> new SliderControl(option, 1, PredictionPerformanceProfile.maximumWorkers(), 1,
                        value -> Component.translatable("vss.voxy_options.threads_of_max", value,
                                PredictionPerformanceProfile.maximumWorkers())))
                .setBinding((config, value) -> config.predictionWorkerThreads = value,
                        config -> PredictionPerformanceProfile.workers(config, PredictionPerformanceProfile.maximumWorkers()))
                .setImpact(OptionImpact.HIGH).build();
        VSSPredictionThreadOptions.registerPair(tierOption, threadOption);

        groups.add(OptionGroup.createBuilder()
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enablePrediction = value, config -> config.enablePrediction)
                        .setImpact(OptionImpact.HIGH).build())
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction_loading"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction_loading.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.enablePredictionLoading = value, config -> config.enablePredictionLoading)
                        .setImpact(OptionImpact.HIGH).build())
                .add(tierOption)
                .add(threadOption)
                .build());

        groups.add(OptionGroup.createBuilder()

                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction_decorations"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction_decorations.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.predictionDecorations = value, config -> config.predictionDecorations)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                .add(OptionImpl.createBuilder(int.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction_decoration_distance"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction_decoration_distance.tooltip"))
                        .setControl(option -> new SliderControl(option, 0, VSSClientConfig.MAX_LOD_DISTANCE_CHUNKS,
                                1, VSSVoxyOptionsIntegration::formatDecorationDistance))
                        .setBinding((config, value) -> config.predictionDecorationDistanceChunks = value,
                                config -> config.predictionDecorationDistanceChunks)
                        .setImpact(OptionImpact.HIGH)
                        .build())
                .add(OptionImpl.createBuilder(boolean.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction_spyglass_loading"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction_spyglass_loading.tooltip"))
                        .setControl(TickBoxControl::new)
                        .setBinding((config, value) -> config.predictionSpyglassLoading = value,
                                config -> config.predictionSpyglassLoading)
                        .setImpact(OptionImpact.HIGH).build())

                .build());

        groups.add(OptionGroup.createBuilder()
                .add(OptionImpl.createBuilder(int.class, clientStorage)
                        .setName(Component.translatable("vss.voxy_options.prediction_distance_blocks"))
                        .setTooltip(Component.translatable("vss.voxy_options.prediction_distance_blocks.tooltip"))
                        .setControl(option -> new SliderControl(option, VSSClientConfig.MIN_PREDICTION_DISTANCE_BLOCKS / 16,
                                VSSClientConfig.MAX_LOD_DISTANCE_CHUNKS, 64, VSSVoxyOptionsIntegration::formatChunks))
                        .setBinding((config, value) -> config.setPredictionDistanceChunks(value),
                                VSSClientConfig::getPredictionDistanceChunks)
                        .setImpact(OptionImpact.HIGH).build())

                .build());

        return new OptionPage(Component.translatable("vss.voxy_options.prediction_title"), ImmutableList.copyOf(groups));
    }
    private static dev.xantha.vss.client.prediction.PredictionCoreAffinity.Mode coreMode(int index) {
         return dev.xantha.vss.client.prediction.PredictionCoreAffinity.Mode.values()[Math.max(0, Math.min(3, index))];
     }

    private static OptionPage createCpuPage() {
        ClientStorage clientStorage = new ClientStorage();
        var mode = OptionImpl.createBuilder(int.class, clientStorage)
                .setName(Component.translatable("vss.voxy_options.prediction_core_mode"))
                .setTooltip(coreTooltip())
                .setControl(option -> new SliderControl(option, 0, maxCoreMode(), 1, VSSVoxyOptionsIntegration::formatCoreMode))
                .setBinding((config, value) -> config.predictionCoreMode = coreMode(value).configName(),
                        VSSVoxyOptionsIntegration::configuredCoreMode)
                .setImpact(OptionImpact.HIGH).build();
        var reserve = OptionImpl.createBuilder(int.class, clientStorage)
                .setName(Component.translatable("vss.voxy_options.prediction_reserved_cores"))
                .setTooltip(Component.translatable("vss.voxy_options.prediction_reserved_cores.tooltip"))
                .setEnabledPredicate(() -> usesReserve(mode.getValue()))
                .setControl(option -> new SliderControl(option, 0, PredictionPerformanceProfile.maximumWorkers(), 1, VSSVoxyOptionsIntegration::formatReservedCores))
                .setBinding((config, value) -> config.predictionReservedCores = value, config -> config.predictionReservedCores)
                .setImpact(OptionImpact.HIGH).build();
        return new OptionPage(Component.translatable("vss.voxy_options.advanced_cpu"),
                ImmutableList.of(OptionGroup.createBuilder().add(mode).add(reserve).build()));
    }

    private static int maxCoreMode() {
        return Boolean.TRUE.equals(dev.xantha.vss.client.prediction.PredictionCoreAffinity.diagnostics().get("hybrid")) ? 3 : 2;
    }

    private static int configuredCoreMode(VSSClientConfig config) {
        int mode = dev.xantha.vss.client.prediction.PredictionCoreAffinity.Mode.fromName(config.predictionCoreMode).ordinal();
        return mode <= maxCoreMode() ? mode : 0;
    }

    private static boolean usesReserve(int mode) {
        return mode == 1 || mode == 2;
    }

    private static Component coreTooltip() {
        var info = dev.xantha.vss.client.prediction.PredictionCoreAffinity.diagnostics();
        return Component.translatable("vss.voxy_options.core_mode_topology",
                Component.translatable("vss.voxy_options.prediction_core_mode.tooltip"),
                info.get("performanceCores"), info.get("efficiencyCores"));
    }

    private static Component formatCoreMode(int value) {
        return Component.translatable("vss.voxy_options.core_mode_" + coreMode(value).configName());
    }

     private static Component formatReservedCores(int value) {
         return Component.translatable("vss.voxy_options.reserved_cores", value);
     }

     private static Component formatTier(PredictionPerformanceProfile profile) {
        return Component.translatable("vss.voxy_options.tier_" + profile.configName());
    }

    private static Component formatDecorationDistance(int value) {
        return value == 0 ? Component.translatable("vss.voxy_options.decoration_distance_auto") : formatChunks(value);
    }

    private static Component formatChunksAuto(int value) {
        return value == 0
                ? Component.translatable("vss.voxy_options.auto")
                : Component.translatable("vss.voxy_options.chunks", value);
    }

    private static Component formatChunks(int value) {
        return Component.translatable("vss.voxy_options.chunks", value);
    }

    private static Component formatKbpsAuto(int value) {
        return value == 0
                ? Component.translatable("vss.voxy_options.server_limit")
                : formatKbps(value);
    }

    private static Component formatKbps(int value) {
        if (value >= VSSServerConfig.KBPS_PER_MBPS) {
            return Component.translatable("vss.voxy_options.mbps", String.format("%.2f", value / (float) VSSServerConfig.KBPS_PER_MBPS));
        }
        return Component.translatable("vss.voxy_options.kbps", value);
    }

    private static Component formatMiB(int value) {
        return Component.translatable("vss.voxy_options.mib", value);
    }

    private static Component formatNearRequestsPerTick(int value) {
        return value <= 0
                ? Component.translatable("vss.voxy_options.unlimited")
                : formatRequestsPerTick(value);
    }

    private static Component formatRequestsPerTick(int value) {
        return Component.translatable("vss.voxy_options.requests_per_tick", value);
    }

    private static Component formatColumns(int value) {
        return Component.translatable("vss.voxy_options.columns", value);
    }

    private static Component formatThreads(int value) {
        return Component.translatable("vss.voxy_options.threads", value);
    }

    private static Component formatSeconds(int value) {
        return Component.translatable("vss.voxy_options.seconds", value);
    }

    private static Component formatTicks(int value) {
        return Component.translatable("vss.voxy_options.ticks", value);
    }

    private static boolean canEditLocalServerConfig() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null || minecraft.getSingleplayerServer() != null;
    }

    private static final class ClientStorage implements OptionStorage<VSSClientConfig> {
        @Override
        public VSSClientConfig getData() {
            return VSSClientConfig.CONFIG;
        }

        @Override
        public void save() {
            VSSClientConfig.CONFIG.normalizeAndSave();
        }
    }

    private static final class ServerStorage implements OptionStorage<VSSServerConfig> {
        @Override
        public VSSServerConfig getData() {
            return VSSServerConfig.CONFIG;
        }

        @Override
        public void save() {
            if (!canEditLocalServerConfig()) {
                return;
            }
            VSSServerConfig.CONFIG.normalizeAndSave();
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.getSingleplayerServer() != null) {
                VSSServerNetworking.bumpAndRefreshSessionConfigs(minecraft.getSingleplayerServer());
            }
        }
    }
}
