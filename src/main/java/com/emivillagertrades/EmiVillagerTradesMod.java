package com.emivillagertrades;

import com.emivillagertrades.config.ModConfig;
import com.emivillagertrades.network.TradeSyncNetworking;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import org.slf4j.Logger;

@Mod(EmiVillagerTradesMod.MOD_ID)
public final class EmiVillagerTradesMod {
    public static final String MOD_ID = "emi_villager_trades";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final ResourceLocation WANDERING_TRADER_PROFESSION_ID = id("wandering_trader");

    public EmiVillagerTradesMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(Type.CLIENT, ModConfig.CLIENT_SPEC);
        modContainer.registerConfig(Type.COMMON, ModConfig.COMMON_SPEC);
        TradeSyncNetworking.register(modEventBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
