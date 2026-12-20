package com.emivillagertrades.emi;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

/**
 * Formats localized names, tier colors, and human-readable labels for villager trades in EMI.
 */
public final class TradeDisplayFormatter {
    public static final int COLOR_NOVICE = 0x5A5A5A;
    public static final int COLOR_APPRENTICE = 0x4A6B82;
    public static final int COLOR_JOURNEYMAN = 0xA67C00;
    public static final int COLOR_EXPERT = 0x1B8A3A;
    public static final int COLOR_MASTER = 0x008099;
    public static final int COLOR_WANDERER_COMMON = 0x2962A3;
    public static final int COLOR_WANDERER_RARE = 0x7B2CBF;

    private TradeDisplayFormatter() {}

    public static Component getProfessionName(ResourceLocation professionId, boolean wanderingTrader) {
        if (wanderingTrader) {
            return Component.translatable("entity.minecraft.wandering_trader");
        }

        Language lang = Language.getInstance();
        String path = professionId.getPath();
        String namespace = professionId.getNamespace();

        if ("minecraft".equals(namespace)) {
            String vanillaKey = "entity.minecraft.villager." + path;
            if (lang.has(vanillaKey)) {
                return Component.translatable(vanillaKey);
            }
        } else {
            String[] candidateKeys = {
                    "entity.minecraft.villager." + namespace + "." + path,
                    "entity." + namespace + ".villager." + path,
                    "entity.minecraft.villager." + path,
                    "profession." + namespace + "." + path
            };
            for (String key : candidateKeys) {
                if (lang.has(key)) {
                    return Component.translatable(key);
                }
            }
        }
        return Component.literal(toTitleCase(path));
    }

    public static Component getLevelName(int level, boolean wanderingTrader) {
        if (wanderingTrader) {
            return level <= 1
                    ? Component.translatable("emi_villager_trades.tier.common")
                    : Component.translatable("emi_villager_trades.tier.rare");
        }
        if (level >= 1 && level <= 5) {
            return Component.translatable("merchant.level." + level);
        }
        return Component.translatable("emi_villager_trades.tier.generic", level);
    }

    public static int getLevelColor(int level, boolean wanderingTrader) {
        if (wanderingTrader) {
            return level <= 1 ? COLOR_WANDERER_COMMON : COLOR_WANDERER_RARE;
        }
        return switch (level) {
            case 1 -> COLOR_NOVICE;
            case 2 -> COLOR_APPRENTICE;
            case 3 -> COLOR_JOURNEYMAN;
            case 4 -> COLOR_EXPERT;
            case 5 -> COLOR_MASTER;
            default -> COLOR_NOVICE;
        };
    }

    public static Component getVillagerTypeName(ResourceLocation villagerTypeId) {
        Language lang = Language.getInstance();
        String customKey = "emi_villager_trades.villager_type." + villagerTypeId.getPath();
        if (lang.has(customKey)) {
            return Component.translatable(customKey);
        }
        String biomeKey = "biome." + villagerTypeId.getNamespace() + "." + villagerTypeId.getPath();
        if (lang.has(biomeKey)) {
            return Component.translatable(biomeKey);
        }
        return Component.literal(toTitleCase(villagerTypeId.getPath()));
    }

    public static String formatPriceMultiplier(float multiplier) {
        return String.format(Locale.ROOT, "%.2f", multiplier);
    }

    public static String toTitleCase(String snakeCase) {
        if (snakeCase == null || snakeCase.isEmpty()) {
            return "";
        }
        String[] parts = snakeCase.replace('/', '_').split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1).toLowerCase(Locale.ROOT));
            }
        }
        return sb.toString();
    }
}
