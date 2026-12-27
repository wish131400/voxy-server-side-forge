package dev.xantha.vss.networking.server.sending;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.xantha.vss.common.processing.EncodedColumnData;
import dev.xantha.vss.common.processing.LodByteCompression;
import dev.xantha.vss.networking.payloads.VoxelColumnS2CPayload;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.network.FriendlyByteBuf;

import org.junit.jupiter.api.Test;

class ColumnPayloadSplitterTest {
    @org.junit.jupiter.api.BeforeAll static void bootstrap() {
        dev.xantha.vss.testutil.TerrainPredictionFixtures.bootstrap();
    }

    @Test
    void fittingEncodedColumnDoesNotDecompressOrParseTheFrame() {
        byte[] deliberatelyInvalidZstdFrame = new byte[] {1, 2, 3, 4};
        EncodedColumnData encoded = new EncodedColumnData(
                1, 2, LodByteCompression.METHOD_ZSTD, 4096, deliberatelyInvalidZstdFrame,
                5L, EncodedColumnData.SCHEMA_VERSION, true, new int[] {-1, 0},
                EncodedColumnData.crc32c(deliberatelyInvalidZstdFrame));
        VoxelColumnS2CPayload payload = new VoxelColumnS2CPayload(7, null, encoded)
                .withTransferMetadata(1L, 0, 1, encoded.sectionYs());
        payload.setAllowZstdEncoding(true);

        var split = ColumnPayloadSplitter.splitForBandwidth(null, payload, 1_000_000L, true);

        assertEquals(1, split.size());
        assertArrayEquals(new int[] {-1, 0}, split.get(0).replacementSectionYs());
    }

    @Test
    void oversizedColumnUsesWireScannerWithoutConstructingChunkSections() {
        byte[] raw = fiveSectionWireColumn();
        VoxelColumnS2CPayload payload = new VoxelColumnS2CPayload(
                9, 2, 3, null, 6L, raw, true, 2L, 0, 1, new int[] {0, 1, 2, 3, 4});

        var split = ColumnPayloadSplitter.splitForBandwidth(null, payload, 64L * 1024L, false);

        assertTrue(split.size() > 1);
        assertArrayEquals(new int[] {0, 1, 2, 3, 4}, split.get(split.size() - 1).replacementSectionYs());
    }

    private static byte[] fiveSectionWireColumn() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buf.writeVarInt(5);
            byte[] light = new byte[2048];
            Arrays.fill(light, (byte) 1);
            for (int sectionY = 0; sectionY < 5; sectionY++) {
                buf.writeByte(sectionY);
                buf.writeShort(1);
                writeSingleValueContainer(buf);
                writeSingleValueContainer(buf);
                buf.writeBoolean(true);
                buf.writeBytes(light);
                buf.writeBoolean(true);
                buf.writeBytes(light);
            }
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return bytes;
        } finally {
            buf.release();
        }
    }

    private static void writeSingleValueContainer(FriendlyByteBuf buf) {
        buf.writeByte(0);
        buf.writeVarInt(0);
        buf.writeVarInt(0);
    }

    @Test
    void targetWireBytesShrinksBelowOldTwentyFourKilobyteFloorAtLowBandwidth() {
        int target = ColumnPayloadSplitter.targetWireBytes(64L * 1024L);

        assertTrue(target < 24 * 1024);
        assertEquals(16 * 1024, target);
    }

    @Test
    void targetWireBytesKeepsSmallFloorForVeryLowBandwidth() {
        assertEquals(8 * 1024, ColumnPayloadSplitter.targetWireBytes(4L * 1024L));
    }

    @Test
    void targetWireBytesStillCapsLargeBandwidthPayloads() {
        assertEquals(256 * 1024, ColumnPayloadSplitter.targetWireBytes(4L * 1024L * 1024L));
    }

    @Test
    void oversizedEncodedColumnUsesLengthManifestWithoutParsingSections() {
        byte[] raw = new byte[1 + 5000 + 3000 + 2000];
        raw[0] = 3;
        Arrays.fill(raw, 1, 5001, (byte) 11);
        Arrays.fill(raw, 5001, 8001, (byte) 22);
        Arrays.fill(raw, 8001, raw.length, (byte) 33);
        byte[] original = raw.clone();
        EncodedColumnData encoded = new EncodedColumnData(
                2,
                3,
                LodByteCompression.METHOD_NONE,
                raw.length,
                raw,
                9L,
                EncodedColumnData.SCHEMA_VERSION,
                true,
                new int[] {-1, 0, 2},
                new int[] {5000, 3000, 2000},
                EncodedColumnData.crc32c(raw));
        VoxelColumnS2CPayload payload = new VoxelColumnS2CPayload(5, Level.OVERWORLD, encoded)
                .withTransferMetadata(7L, 0, 1, encoded.sectionYs());

        List<VoxelColumnS2CPayload> parts = ColumnPayloadSplitter.splitForBandwidth(
                null,
                payload,
                4L * 1024L,
                false);

        assertEquals(2, parts.size());
        assertEquals(2, parts.get(0).partCount());
        byte[] first = new byte[5001];
        first[0] = 2;
        Arrays.fill(first, 1, 2001, (byte) 33);
        Arrays.fill(first, 2001, first.length, (byte) 22);
        byte[] second = new byte[5001];
        second[0] = 1;
        Arrays.fill(second, 1, second.length, (byte) 11);
        assertArrayEquals(first, parts.get(0).decompressedSections());
        assertArrayEquals(second, parts.get(1).decompressedSections());
        assertArrayEquals(original, raw);
        assertArrayEquals(new int[0], parts.get(0).replacementSectionYs());
        assertArrayEquals(new int[] {-1, 0, 2}, parts.get(1).replacementSectionYs());
    }
}
