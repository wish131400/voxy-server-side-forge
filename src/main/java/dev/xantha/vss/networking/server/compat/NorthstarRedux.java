package dev.xantha.vss.networking.server.compat;

import dev.xantha.vss.common.VSSLogger;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Optional public packet API. Resolve against the actual rocket class loader once. */
record NorthstarRedux(Method speed, Method countdown, Method status, Method thrust, Method seats,
                       Method channel, Constructor<?> syncPacket, Constructor<?> seatsPacket) {
    private static final ClassValue<Optional<NorthstarRedux>> APIS = new ClassValue<>() {
        @Override protected Optional<NorthstarRedux> computeValue(Class<?> type) {
            try {
                var loader = type.getClassLoader();
                String packets = type.getPackageName() + ".packet.";
                return Optional.of(resolve(type, loader.loadClass(packets + "RocketSyncPacket"),
                        loader.loadClass(packets + "RocketSeatsPacket"),
                        loader.loadClass("com.lightning.northstar.content.NorthstarPackets")));
            } catch (ReflectiveOperationException | LinkageError missing) {
                return Optional.empty();
            }
        }
    };

    static NorthstarRedux forRocket(Class<?> type) { return APIS.get(type).orElse(null); }

    static NorthstarRedux resolve(Class<?> type, Class<?> sync, Class<?> offsets, Class<?> packets)
            throws ReflectiveOperationException {
        Method status = type.getMethod("getStatus");
        return new NorthstarRedux(type.getMethod("getVelocity"), type.getMethod("getCountdown"),
                status, type.getMethod("areThrustersEnabled"), type.getMethod("getVirtualSeats"),
                packets.getMethod("getChannel"),
                sync.getConstructor(int.class, int.class, float.class, status.getReturnType(), boolean.class),
                offsets.getConstructor(int.class, Map.class));
    }

    record State(int countdown, float speed, Object status, boolean thrust, Map<UUID, Vec3> seats) {}

    float velocity(Object rocket) {
        try { return (float) speed.invoke(rocket); }
        catch (ReflectiveOperationException | RuntimeException failure) { return 0; }
    }

    State read(Object rocket) {
        try {
            Map<UUID, Vec3> copy = new HashMap<>();
            ((Map<?, ?>) seats.invoke(rocket)).forEach((key, value) -> {
                if (key instanceof UUID id && value instanceof Vec3 offset) {
                    copy.put(id, offset);
                    copy.put(NorthstarRocketCompat.farPlayerSyntheticUuid(id), offset);
                }
            });
            return new State((int) countdown.invoke(rocket), (float) speed.invoke(rocket),
                    status.invoke(rocket), (boolean) thrust.invoke(rocket), Map.copyOf(copy));
        } catch (ReflectiveOperationException | RuntimeException failure) {
            VSSLogger.warn("Unable to capture Northstar flight state", failure);
            return null;
        }
    }

    boolean send(ServerPlayer viewer, int id, State state, boolean refreshSeats) {
        try {
            var network = (SimpleChannel) channel.invoke(null);
            var target = PacketDistributor.PLAYER.with(() -> viewer);
            network.send(target, syncPacket.newInstance(id, state.countdown, state.speed, state.status, state.thrust));
            if (refreshSeats) network.send(target, seatsPacket.newInstance(id, state.seats));
            return true;
        } catch (ReflectiveOperationException | RuntimeException failure) {
            VSSLogger.warn("Unable to send Northstar flight state", failure);
            return false;
        }
    }
}
