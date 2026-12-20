package com.emivillagertrades.client;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.network.ClientTradeCache;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = EmiVillagerTradesMod.MOD_ID, value = Dist.CLIENT)
public final class ClientLifecycleHandler {
    private ClientLifecycleHandler() {}

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientTradeCache.clear();
    }
}
