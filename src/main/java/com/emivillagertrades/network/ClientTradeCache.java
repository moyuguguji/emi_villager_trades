package com.emivillagertrades.network;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.emi.EmiReloadBridge;
import com.emivillagertrades.trade.TradeEntry;
import com.emivillagertrades.trade.TradeSnapshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Holds the latest villager trade snapshot synchronized from the server on the client side,
 * and avoids triggering redundant EMI reloads when an identical snapshot is already registered.
 */
public final class ClientTradeCache {
    private static volatile @Nullable TradeSnapshot syncedSnapshot;
    private static volatile long syncedFingerprint = 0L;
    private static volatile long lastRegisteredFingerprint = Long.MIN_VALUE;
    private static volatile boolean registeredFromServerSync = false;

    private ClientTradeCache() {}

    public static void acceptServerSnapshot(TradeSnapshot snapshot) {
        long fingerprint = computeFingerprint(snapshot);
        syncedSnapshot = snapshot;
        syncedFingerprint = fingerprint;
        EmiVillagerTradesMod.LOGGER.debug("Received {} villager trades from server (fingerprint={})",
                snapshot.entries().size(), fingerprint);

        if (registeredFromServerSync && lastRegisteredFingerprint == fingerprint) {
            EmiVillagerTradesMod.LOGGER.debug("Skipping redundant EMI reload: identical trade snapshot already registered.");
            return;
        }
        EmiReloadBridge.triggerReloadIfLoaded();
    }

    @Nullable
    public static TradeSnapshot getSyncedSnapshot() {
        return syncedSnapshot;
    }

    public static void markRegisteredSyncedSnapshot() {
        lastRegisteredFingerprint = syncedFingerprint;
        registeredFromServerSync = true;
    }

    public static void markRegisteredClientFallback() {
        registeredFromServerSync = false;
        lastRegisteredFingerprint = Long.MIN_VALUE;
    }

    public static void clear() {
        syncedSnapshot = null;
        syncedFingerprint = 0L;
        lastRegisteredFingerprint = Long.MIN_VALUE;
        registeredFromServerSync = false;
    }

    static long computeFingerprint(TradeSnapshot snapshot) {
        if (snapshot == null || snapshot.isEmpty()) {
            return 0L;
        }
        long hash = snapshot.tradeRebalanceEnabled() ? 0x9E3779B97F4A7C15L : 0x517CC1B727220A95L;
        hash = mix(hash, snapshot.entries().size());
        for (TradeEntry entry : snapshot.entries()) {
            hash = mix(hash, entry.professionId().hashCode());
            hash = mix(hash, entry.wanderingTrader() ? 1L : 0L);
            hash = mix(hash, entry.level());
            hash = mix(hash, entry.villagerTypeId().map(Object::hashCode).orElse(0));
            hash = mix(hash, entry.costAMinCount());
            hash = mix(hash, entry.costAMaxCount());
            hash = mix(hash, entry.maxUses());
            hash = mix(hash, entry.villagerXp());
            hash = mix(hash, Float.floatToIntBits(entry.priceMultiplier()));
            hash = mix(hash, entry.specialKind().ordinal());
            hash = mix(hash, entry.extraNote().hashCode());
            hash = mixStacks(hash, entry.costAOptions());
            hash = mixStacks(hash, entry.costBOptions());
            hash = mixStacks(hash, entry.resultOptions());
        }
        return hash;
    }

    private static long mixStacks(long hash, List<ItemStack> stacks) {
        hash = mix(hash, stacks.size());
        for (ItemStack stack : stacks) {
            hash = mix(hash, BuiltInRegistries.ITEM.getKey(stack.getItem()).hashCode());
            hash = mix(hash, stack.getCount());
            hash = mix(hash, stack.getComponents().hashCode());
        }
        return hash;
    }

    private static long mix(long h, long value) {
        h ^= value + 0x9E3779B97F4A7C15L + (h << 6) + (h >>> 2);
        return h;
    }
}
