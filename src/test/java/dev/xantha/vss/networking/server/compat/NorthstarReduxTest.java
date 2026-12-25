package dev.xantha.vss.networking.server.compat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NorthstarReduxTest {
    enum Status { LANDING }
    public record Sync(int id, int countdown, float velocity, Status status, boolean thrust) {}
    public record Seats(int id, Map<UUID, Vec3> seats) {}
    public static class Rocket {
        final Map<UUID, Vec3> seats = new HashMap<>();
        public float getVelocity() { return -1.5f; }
        public int getCountdown() { return 7; }
        public Status getStatus() { return Status.LANDING; }
        public boolean areThrustersEnabled() { return true; }
        public Map<UUID, Vec3> getVirtualSeats() { return seats; }
        public static Object getChannel() { return null; }
    }

    @Test void seatsAreWholeImmutableSnapshotsIncludingProxyIdsAndDismount() throws Exception {
        var rocket = new Rocket();
        UUID one = UUID.randomUUID(), two = UUID.randomUUID();
        rocket.seats.put(one, Vec3.ZERO);
        rocket.seats.put(two, new Vec3(1, 2, 3));
        var api = NorthstarRedux.resolve(Rocket.class, Sync.class, Seats.class, Rocket.class);
        var state = api.read(rocket);
        assertEquals(-1.5f, api.velocity(rocket));
        assertEquals(Status.LANDING, state.status());
        assertTrue(state.thrust());
        assertEquals(7, state.countdown());
        assertEquals(4, state.seats().size());
        for (var id : rocket.seats.keySet())
            assertEquals(rocket.seats.get(id), state.seats().get(NorthstarRocketCompat.farPlayerSyntheticUuid(id)));
        rocket.seats.clear();
        assertTrue(api.read(rocket).seats().isEmpty());
        assertEquals(4, state.seats().size());
        assertThrows(UnsupportedOperationException.class, state.seats()::clear);
    }

    @Test void absenceOfReduxPacketsLeavesLegacyPathAvailable() {
        assertNull(NorthstarRedux.forRocket(Rocket.class));
        assertThrows(NoSuchMethodException.class,
                () -> NorthstarRedux.resolve(Rocket.class, Seats.class, Sync.class, Rocket.class));
    }
}
