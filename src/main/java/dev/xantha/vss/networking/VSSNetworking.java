package dev.xantha.vss.networking;

import dev.xantha.vss.networking.payloads.TerrainDemandC2SPayload;
import dev.xantha.vss.networking.payloads.TerrainBatchS2CPayload;
import dev.xantha.vss.networking.payloads.TerrainRegionC2SPayload;
import dev.xantha.vss.networking.payloads.TerrainRegionS2CPayload;
import dev.xantha.vss.networking.payloads.TerrainHintS2CPayload;
import dev.xantha.vss.networking.payloads.LodAnchorS2CPayload;
import dev.xantha.vss.common.VSSConstants;
import dev.xantha.vss.networking.payloads.WorldgenProfileS2CPayload;
import dev.xantha.vss.networking.payloads.WorldgenProfileFragmentS2CPayload;
import dev.xantha.vss.networking.payloads.BandwidthUpdateC2SPayload;
import dev.xantha.vss.networking.payloads.BatchChunkRequestC2SPayload;
import dev.xantha.vss.networking.payloads.BatchResponseS2CPayload;
import dev.xantha.vss.networking.payloads.CancelRequestC2SPayload;
import dev.xantha.vss.networking.payloads.DirtyColumnsS2CPayload;
import dev.xantha.vss.networking.dynamic.DynamicFrame;
import dev.xantha.vss.networking.dynamic.DynamicSync;
import dev.xantha.vss.networking.dynamic.WarfareReceipt;
import dev.xantha.vss.networking.payloads.FarPlayersS2CPayload;
import dev.xantha.vss.networking.payloads.HandshakeC2SPayload;
import dev.xantha.vss.networking.payloads.HandshakeRequestS2CPayload;
import dev.xantha.vss.networking.payloads.LostCityHintsC2SPayload;
import dev.xantha.vss.networking.payloads.LostCityHintsS2CPayload;
import dev.xantha.vss.networking.payloads.StructureTemplateRequestC2SPayload;
import dev.xantha.vss.networking.payloads.StructureTemplateFragmentS2CPayload;
import dev.xantha.vss.networking.payloads.RegionPresenceC2SPayload;
import dev.xantha.vss.networking.payloads.ServerIdentityS2CPayload;
import dev.xantha.vss.networking.payloads.SessionConfigS2CPayload;
import dev.xantha.vss.networking.payloads.VoxelColumnS2CPayload;
import dev.xantha.vss.networking.server.VSSServerNetworking;
import dev.xantha.vss.compat.BandwidthOptimizerCompat;
import io.netty.channel.Channel;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.SimpleChannel;
import org.apache.commons.lang3.tuple.Pair;

public final class VSSNetworking {
    private static final String PROTOCOL = Integer.toString(VSSConstants.PROTOCOL_VERSION);
    // Accept peers without VSS while keeping the protocol exact when it is installed.
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(VSSConstants.MOD_ID, "main"),
            () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL),
            NetworkRegistry.acceptMissingOr(PROTOCOL));

    private VSSNetworking() {
    }


    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(HandshakeC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(HandshakeC2SPayload::encode)
                .decoder(HandshakeC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleHandshake)
                .add();
        CHANNEL.messageBuilder(BatchChunkRequestC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BatchChunkRequestC2SPayload::encode)
                .decoder(BatchChunkRequestC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleBatchRequest)
                .add();
        CHANNEL.messageBuilder(CancelRequestC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(CancelRequestC2SPayload::encode)
                .decoder(CancelRequestC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleCancel)
                .add();
        CHANNEL.messageBuilder(BandwidthUpdateC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(BandwidthUpdateC2SPayload::encode)
                .decoder(BandwidthUpdateC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleBandwidthUpdate)
                .add();
        CHANNEL.messageBuilder(RegionPresenceC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(RegionPresenceC2SPayload::encode)
                .decoder(RegionPresenceC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleRegionPresence)
                .add();
        CHANNEL.messageBuilder(SessionConfigS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(SessionConfigS2CPayload::encode)
                .decoder(SessionConfigS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleSessionConfig)
                .add();
        CHANNEL.messageBuilder(BatchResponseS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BatchResponseS2CPayload::encode)
                .decoder(BatchResponseS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleBatchResponse)
                .add();
        CHANNEL.messageBuilder(DirtyColumnsS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DirtyColumnsS2CPayload::encode)
                .decoder(DirtyColumnsS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleDirtyColumns)
                .add();
        CHANNEL.messageBuilder(VoxelColumnS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(VoxelColumnS2CPayload::encode)
                .decoder(VoxelColumnS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleVoxelColumn)
                .add();
        CHANNEL.messageBuilder(FarPlayersS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(FarPlayersS2CPayload::encode)
                .decoder(FarPlayersS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleFarPlayers)
                .add();
        CHANNEL.messageBuilder(HandshakeRequestS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(HandshakeRequestS2CPayload::encode)
                .decoder(HandshakeRequestS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleHandshakeRequest)
                .add();
        CHANNEL.messageBuilder(WorldgenProfileFragmentS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WorldgenProfileFragmentS2CPayload::encode)
                .decoder(WorldgenProfileFragmentS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> dev.xantha.vss.networking.client.VSSClientNetworking.handleWorldgenFragment(payload)))
                .add();
        CHANNEL.messageBuilder(ServerIdentityS2CPayload.class, id++, NetworkDirection.LOGIN_TO_CLIENT)
                .encoder(ServerIdentityS2CPayload::encode)
                .decoder(ServerIdentityS2CPayload::decode)
                .loginIndex(ServerIdentityS2CPayload::getAsInt, ServerIdentityS2CPayload::setLoginIndex)
                .buildLoginPacketList(isLocal -> java.util.List.of(Pair.of(
                        VSSConstants.MOD_ID + ":server_identity",
                        ServerIdentityS2CPayload.fromConfig(dev.xantha.vss.api.column.ColumnFilters.snapshot().cacheKey()))))
                .consumerNetworkThread(VSSNetworking::handleServerIdentity)
                .noResponse()
                .add();
        CHANNEL.messageBuilder(LostCityHintsC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(LostCityHintsC2SPayload::encode)
                .decoder(LostCityHintsC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleLostCityHints)
                .add();
        CHANNEL.messageBuilder(LostCityHintsS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LostCityHintsS2CPayload::encode)
                .decoder(LostCityHintsS2CPayload::decode)
                .consumerMainThread(VSSNetworking::handleLostCityHints)
                .add();
        CHANNEL.messageBuilder(StructureTemplateRequestC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(StructureTemplateRequestC2SPayload::encode)
                .decoder(StructureTemplateRequestC2SPayload::decode)
                .consumerMainThread(VSSServerNetworking::handleStructureTemplateRequest)
                .add();
        CHANNEL.messageBuilder(StructureTemplateFragmentS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StructureTemplateFragmentS2CPayload::encode)
                .decoder(StructureTemplateFragmentS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> dev.xantha.vss.client.prediction.PredictionTemplateRepository.receive(payload)))
                .add();
        CHANNEL.messageBuilder(TerrainDemandC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TerrainDemandC2SPayload::encode)
                .decoder(TerrainDemandC2SPayload::decode)
                .consumerMainThread((payload, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) dev.xantha.vss.networking.server.hints.TerrainHintService.demand(player, payload);
                })
                .add();
        CHANNEL.messageBuilder(TerrainBatchS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TerrainBatchS2CPayload::encode)
                .decoder(TerrainBatchS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleTerrainBatch(payload)))
                .add();
        CHANNEL.messageBuilder(TerrainHintS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TerrainHintS2CPayload::encode)
                .decoder(TerrainHintS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleTerrainHint(payload)))
                .add();
        CHANNEL.messageBuilder(LodAnchorS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LodAnchorS2CPayload::encode)
                .decoder(LodAnchorS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleLodAnchor(payload)))
                .add();
        CHANNEL.messageBuilder(TerrainRegionC2SPayload.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(TerrainRegionC2SPayload::encode)
                .decoder(TerrainRegionC2SPayload::decode)
                .consumerMainThread((payload, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null && supportsTerrainRegions(player)) dev.xantha.vss.networking.server.hints.TerrainHintService.region(player, payload);
                })
                .add();
        CHANNEL.messageBuilder(TerrainRegionS2CPayload.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(TerrainRegionS2CPayload::encode)
                .decoder(TerrainRegionS2CPayload::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleTerrainRegion(payload)))
                .add();
        CHANNEL.messageBuilder(DynamicFrame.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(DynamicFrame::encode)
                .decoder(DynamicFrame::decode)
                .consumerMainThread((payload, context) -> DistExecutor.safeRunWhenOn(Dist.CLIENT,
                        () -> () -> ClientPacketHandlers.handleDynamic(payload)))
                .add();
        CHANNEL.messageBuilder(WarfareReceipt.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(WarfareReceipt::encode)
                .decoder(WarfareReceipt::decode)
                .consumerMainThread((payload, context) -> DynamicSync.receipt(context.get().getSender(), payload))
                .add();
    }

    public static void sendToServer(Object payload) {
        CHANNEL.sendToServer(payload);
    }

    private static boolean supportsWideTerrainRegions(ServerPlayer player) {
        var state = VSSServerNetworking.terrainHintSession(player);
        return state != null && state.supportsWideTerrainRegions();
    }

    private static boolean supportsTerrainRegions(ServerPlayer player) {
        var state = VSSServerNetworking.terrainHintSession(player);
        return state != null && state.supportsTerrainRegions() && CHANNEL.isRemotePresent(player.connection.connection);
    }

    public static void sendToPlayer(ServerPlayer player, Object payload) {
        if (payload instanceof SessionConfigS2CPayload config)
            payload = config.negotiateTerrainRegions(supportsTerrainRegions(player), supportsWideTerrainRegions(player));
        if (payload instanceof WorldgenProfileS2CPayload profile) {
            WorldgenProfileTransfer.send(profile, part ->
                    CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), part));
        } else {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
        }
    }

    public static boolean canSendQueuedToPlayer(ServerPlayer player) {
        Channel channel = player.connection.connection.channel();
        return channel != null && channel.isActive() && channel.isWritable()
                && !BandwidthOptimizerCompat.isWaitingForClient(channel);
    }

    public static void sendQueuedToPlayer(ServerPlayer player, Object payload, Runnable encoded) {
        try {
            sendToPlayer(player, payload);
            // Connection schedules encoding on this event loop. Release our
            // reservation only after that work, without changing BO's batching.
            player.connection.connection.channel().eventLoop().execute(encoded);
        } catch (RuntimeException | Error e) {
            encoded.run();
            throw e;
        }
    }

    private static void handleSessionConfig(SessionConfigS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSessionConfig(payload, contextSupplier));
    }

    private static void handleBatchResponse(BatchResponseS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleBatchResponse(payload, contextSupplier));
    }

    private static void handleDirtyColumns(DirtyColumnsS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleDirtyColumns(payload, contextSupplier));
    }

    private static void handleVoxelColumn(VoxelColumnS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleVoxelColumn(payload, contextSupplier));
    }

    private static void handleFarPlayers(FarPlayersS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleFarPlayers(payload, contextSupplier));
    }

    private static void handleHandshakeRequest(HandshakeRequestS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> ClientPacketHandlers.handleHandshakeRequest(payload, contextSupplier));
    }

    private static void handleLostCityHints(LostCityHintsS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleLostCityHints(payload));
    }

    private static boolean handleServerIdentity(ServerIdentityS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleServerIdentity(payload));
        return true;
    }

    private static final class ClientPacketHandlers {
        private static void handleTerrainRegion(TerrainRegionS2CPayload payload) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleTerrainRegion(payload);
        }

        private static void handleTerrainBatch(TerrainBatchS2CPayload payload) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleTerrainBatch(payload);
        }

        private static void handleTerrainHint(TerrainHintS2CPayload payload) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleTerrainHint(payload);
        }

        private static void handleLodAnchor(LodAnchorS2CPayload payload) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleLodAnchor(payload);
        }

        private static void handleSessionConfig(SessionConfigS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleSessionConfig(payload, contextSupplier);
        }

        private static void handleBatchResponse(BatchResponseS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleBatchResponse(payload, contextSupplier);
        }

        private static void handleDirtyColumns(DirtyColumnsS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleDirtyColumns(payload, contextSupplier);
        }

        private static void handleVoxelColumn(VoxelColumnS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleVoxelColumn(payload, contextSupplier);
        }

        private static void handleDynamic(DynamicFrame frame) {
            dev.xantha.vss.networking.client.DynamicRenderer.accept(frame);
        }

        private static void handleFarPlayers(FarPlayersS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.FarPlayerClientRenderer.handleFarPlayers(payload, contextSupplier);
        }

        private static void handleHandshakeRequest(HandshakeRequestS2CPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
            dev.xantha.vss.networking.client.VSSClientNetworking.handleHandshakeRequest(payload, contextSupplier);
        }

        private static void handleServerIdentity(ServerIdentityS2CPayload payload) {
            dev.xantha.vss.networking.client.ClientConnectionIdentity.acceptServerIdentity(payload);
        }

        private static void handleLostCityHints(LostCityHintsS2CPayload payload) {
            dev.xantha.vss.client.prediction.ClientPredictionState.onLostCityHints(payload);
        }
    }
}
