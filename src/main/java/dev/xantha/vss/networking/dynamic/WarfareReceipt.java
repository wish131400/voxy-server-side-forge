package dev.xantha.vss.networking.dynamic;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Snapshot of this viewer's recently observed remote entities. Never requests new targets. */
public record WarfareReceipt(ResourceLocation dimension, int[] ids) {

    public static void encode(WarfareReceipt receipt, FriendlyByteBuf buf) {
        buf.writeResourceLocation(receipt.dimension);
        buf.writeVarIntArray(receipt.ids);
    }

    public static WarfareReceipt decode(FriendlyByteBuf buf) {
        return new WarfareReceipt(buf.readResourceLocation(), buf.readVarIntArray(DynamicFrame.MAX_ITEMS));
    }
}
