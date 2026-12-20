package com.emivillagertrades.emi;

import com.emivillagertrades.EmiVillagerTradesMod;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Safely invokes EMI's reload manager when server trade data arrives after EMI has already initialized,
 * without introducing a compile-time dependency on internal EMI classes outside the public API jar.
 */
public final class EmiReloadBridge {
    private static boolean resolved = false;
    private static Method isLoadedMethod;
    private static Method reloadMethod;

    private EmiReloadBridge() {}

    public static void triggerReloadIfLoaded() {
        if (!ModList.get().isLoaded("emi")) {
            return;
        }
        try {
            if (!resolved) {
                resolved = true;
                Class<?> managerClass = Class.forName("dev.emi.emi.runtime.EmiReloadManager");
                isLoadedMethod = managerClass.getMethod("isLoaded");
                reloadMethod = managerClass.getMethod("reload");
            }
            if (isLoadedMethod != null && reloadMethod != null) {
                Object loaded = isLoadedMethod.invoke(null);
                if (Boolean.TRUE.equals(loaded)) {
                    reloadMethod.invoke(null);
                }
            }
        } catch (Throwable t) {
            EmiVillagerTradesMod.LOGGER.debug("Unable to trigger EMI reload after trade sync: {}", t.getMessage());
        }
    }
}
