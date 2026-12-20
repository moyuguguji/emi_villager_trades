package com.emivillagertrades.network;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.config.ModConfig;
import com.emivillagertrades.trade.TradeSnapshot;
import com.emivillagertrades.trade.VillagerTradeExtractor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.jetbrains.annotations.Nullable;

public final class TradeSyncNetworking {
    private static volatile @Nullable TradeSnapshot serverSnapshot;

    private TradeSyncNetworking() {}

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(TradeSyncNetworking::registerPayloads);
        NeoForge.EVENT_BUS.addListener(TradeSyncNetworking::onServerStarted);
        NeoForge.EVENT_BUS.addListener(TradeSyncNetworking::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(TradeSyncNetworking::onServerStopped);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToClient(
                SyncVillagerTradesPayload.TYPE,
                SyncVillagerTradesPayload.STREAM_CODEC,
                SyncVillagerTradesPayload::handleClient
        );
    }

    private static void onServerStarted(ServerStartedEvent event) {
        // Defer snapshot building until OnDatapackSyncEvent so mods running at
        // ServerStartedEvent(EventPriority.LOWEST) (e.g. Numismatic Overhaul) finish first.
        serverSnapshot = null;
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        serverSnapshot = null;
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        if (!ModConfig.COMMON.syncTradesToClients.get()) {
            return;
        }

        ServerPlayer singlePlayer = event.getPlayer();
        if (singlePlayer != null) {
            TradeSnapshot snapshot = getOrBuildSnapshot(singlePlayer.server);
            sendIfSupported(singlePlayer, snapshot);
        } else {
            // Datapack /reload: rebuild and broadcast to all connected players
            var players = event.getRelevantPlayers().toList();
            if (players.isEmpty()) {
                return;
            }
            TradeSnapshot snapshot = rebuildServerSnapshot(players.getFirst().server);
            for (ServerPlayer player : players) {
                sendIfSupported(player, snapshot);
            }
        }
    }

    private static TradeSnapshot getOrBuildSnapshot(MinecraftServer server) {
        TradeSnapshot current = serverSnapshot;
        if (current == null) {
            current = rebuildServerSnapshot(server);
        }
        return current;
    }

    private static TradeSnapshot rebuildServerSnapshot(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        int attempts = ModConfig.COMMON.customListingSampleAttempts.get();
        long slowThresholdMs = ModConfig.COMMON.customListingSlowThresholdMs.get();
        long totalBudgetMs = ModConfig.COMMON.customListingTotalBudgetMs.get();
        TradeSnapshot snapshot = VillagerTradeExtractor.extract(
                overworld, server.registryAccess(), attempts, slowThresholdMs, totalBudgetMs);
        serverSnapshot = snapshot;
        EmiVillagerTradesMod.LOGGER.debug("Extracted {} villager/wandering trader trades on server (rebalance={})",
                snapshot.entries().size(), snapshot.tradeRebalanceEnabled());
        return snapshot;
    }

    private static void sendIfSupported(ServerPlayer player, TradeSnapshot snapshot) {
        if (snapshot.isEmpty()) {
            return;
        }
        if (player.connection.hasChannel(SyncVillagerTradesPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SyncVillagerTradesPayload(snapshot));
        }
    }
}
