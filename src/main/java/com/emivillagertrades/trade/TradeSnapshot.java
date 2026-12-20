package com.emivillagertrades.trade;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

public record TradeSnapshot(List<TradeEntry> entries, boolean tradeRebalanceEnabled) {
    public static final TradeSnapshot EMPTY = new TradeSnapshot(List.of(), false);

    public TradeSnapshot {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TradeSnapshot> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TradeSnapshot decode(RegistryFriendlyByteBuf buf) {
            boolean rebalance = buf.readBoolean();
            int count = buf.readVarInt();
            List<TradeEntry> entries = new ArrayList<>(Math.max(0, count));
            for (int i = 0; i < count; i++) {
                TradeEntry entry = TradeEntry.STREAM_CODEC.decode(buf);
                if (entry.isValid()) {
                    entries.add(entry);
                }
            }
            return new TradeSnapshot(entries, rebalance);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TradeSnapshot snapshot) {
            buf.writeBoolean(snapshot.tradeRebalanceEnabled());
            buf.writeVarInt(snapshot.entries().size());
            for (TradeEntry entry : snapshot.entries()) {
                TradeEntry.STREAM_CODEC.encode(buf, entry);
            }
        }
    };
}
