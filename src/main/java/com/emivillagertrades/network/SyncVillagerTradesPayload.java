package com.emivillagertrades.network;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.trade.TradeSnapshot;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncVillagerTradesPayload(TradeSnapshot snapshot) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SyncVillagerTradesPayload> TYPE =
            new CustomPacketPayload.Type<>(EmiVillagerTradesMod.id("sync_villager_trades"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncVillagerTradesPayload> STREAM_CODEC =
            StreamCodec.composite(
                    TradeSnapshot.STREAM_CODEC,
                    SyncVillagerTradesPayload::snapshot,
                    SyncVillagerTradesPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleClient(SyncVillagerTradesPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientTradeCache.acceptServerSnapshot(payload.snapshot()));
    }
}
