package com.emivillagertrades.trade;

public record PriceRange(int min, int max) {
    public static final int MAX_STACK_PRICE = 64;

    public PriceRange {
        min = Math.max(1, Math.min(min, MAX_STACK_PRICE));
        max = Math.max(min, Math.min(max, MAX_STACK_PRICE));
    }

    public static PriceRange exact(int count) {
        int clamped = Math.max(1, Math.min(count, MAX_STACK_PRICE));
        return new PriceRange(clamped, clamped);
    }

    /**
     * Computes vanilla emerald price range for {@code EnchantBookForEmeralds}.
     * Vanilla formula: {@code price = 2 + random.nextInt(5 + level * 10) + 3 * level},
     * doubled if tagged {@code DOUBLE_TRADE_PRICE}, capped at 64.
     */
    public static PriceRange forEnchantedBook(int minLevel, int maxLevel, boolean doublePrice) {
        int safeMinLevel = Math.max(1, minLevel);
        int safeMaxLevel = Math.max(safeMinLevel, maxLevel);
        int multiplier = doublePrice ? 2 : 1;

        int minPrice = (2 + 3 * safeMinLevel) * multiplier;
        int maxPrice = (2 + (4 + safeMaxLevel * 10) + 3 * safeMaxLevel) * multiplier;
        return new PriceRange(Math.min(minPrice, MAX_STACK_PRICE), Math.min(maxPrice, MAX_STACK_PRICE));
    }

    /**
     * Computes vanilla emerald price range for {@code EnchantedItemForEmeralds}.
     * Vanilla formula: {@code enchantCost = 5 + random.nextInt(15)}, {@code price = min(base + enchantCost, 64)}.
     */
    public static PriceRange forEnchantedItem(int baseEmeraldCost) {
        int minPrice = Math.min(baseEmeraldCost + 5, MAX_STACK_PRICE);
        int maxPrice = Math.min(baseEmeraldCost + 19, MAX_STACK_PRICE);
        return new PriceRange(minPrice, maxPrice);
    }

    public boolean isVariable() {
        return max > min;
    }

    public String format() {
        return isVariable() ? (min + "-" + max) : Integer.toString(min);
    }
}
