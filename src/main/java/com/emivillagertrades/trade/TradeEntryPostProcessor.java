package com.emivillagertrades.trade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Applies client display preferences (filtering, semantic deduplication, grouping enchanted books,
 * expanding tipped arrows, and deterministic sorting) to a {@link TradeSnapshot}.
 */
public final class TradeEntryPostProcessor {
    private TradeEntryPostProcessor() {}

    public static List<TradeEntry> process(
            TradeSnapshot snapshot,
            boolean showVillagerTrades,
            boolean showWanderingTraderTrades,
            boolean expandEnchantedBooks,
            boolean expandTippedArrows
    ) {
        if (snapshot == null || snapshot.isEmpty()) {
            return List.of();
        }

        List<TradeEntry> filtered = new ArrayList<>();
        for (TradeEntry entry : snapshot.entries()) {
            if (!entry.isValid()) {
                continue;
            }
            if (entry.wanderingTrader() && !showWanderingTraderTrades) {
                continue;
            }
            if (!entry.wanderingTrader() && !showVillagerTrades) {
                continue;
            }
            filtered.add(entry);
        }

        List<TradeEntry> deduplicated = deduplicateEntries(filtered);
        List<TradeEntry> afterBooks = expandEnchantedBooks ? deduplicated : mergeEnchantedBookEntries(deduplicated);
        List<TradeEntry> afterArrows = expandTippedArrows ? expandTippedArrowEntries(afterBooks) : afterBooks;

        List<TradeEntry> sorted = new ArrayList<>(afterArrows);
        sorted.sort(entryComparator());
        return sorted;
    }

    /**
     * Removes duplicate trades that have identical profession, tier, biome restriction, inputs, outputs,
     * max uses, XP, and price multiplier (e.g. when vanilla + modded/datapack loaders register identical offers).
     */
    public static List<TradeEntry> deduplicateEntries(List<TradeEntry> entries) {
        if (entries.size() <= 1) {
            return entries;
        }

        Map<TradeSemanticKey, TradeEntry> unique = new LinkedHashMap<>(entries.size());
        for (TradeEntry candidate : entries) {
            TradeSemanticKey key = TradeSemanticKey.from(candidate);
            TradeEntry existing = unique.get(key);
            if (existing == null || isBetterEntry(candidate, existing)) {
                unique.put(key, candidate);
            }
        }
        return new ArrayList<>(unique.values());
    }

    private static boolean isBetterEntry(TradeEntry candidate, TradeEntry existing) {
        // Prefer specifically parsed kinds (NORMAL, TREASURE_MAP, etc.) over generic MODDED_CUSTOM fallback
        if (existing.specialKind() == TradeSpecialKind.MODDED_CUSTOM
                && candidate.specialKind() != TradeSpecialKind.MODDED_CUSTOM) {
            return true;
        }
        if (existing.extraNote().isEmpty() && !candidate.extraNote().isEmpty()) {
            return true;
        }
        return false;
    }

    private static List<TradeEntry> mergeEnchantedBookEntries(List<TradeEntry> entries) {
        List<TradeEntry> result = new ArrayList<>(entries.size());
        Map<String, List<TradeEntry>> bookGroups = new LinkedHashMap<>();
        List<String> insertionOrder = new ArrayList<>();
        Map<String, Integer> firstIndexMap = new LinkedHashMap<>();

        for (TradeEntry entry : entries) {
            if (entry.specialKind() == TradeSpecialKind.ENCHANTED_BOOK) {
                String key = entry.professionId() + "|" + entry.wanderingTrader() + "|" + entry.level()
                        + "|" + entry.villagerTypeId().map(Object::toString).orElse("");
                if (!bookGroups.containsKey(key)) {
                    bookGroups.put(key, new ArrayList<>());
                    insertionOrder.add(key);
                    firstIndexMap.put(key, result.size());
                    result.add(null); // placeholder
                }
                bookGroups.get(key).add(entry);
            } else {
                result.add(entry);
            }
        }

        for (String key : insertionOrder) {
            List<TradeEntry> group = bookGroups.get(key);
            TradeEntry first = group.getFirst();
            int minPrice = Integer.MAX_VALUE;
            int maxPrice = 0;
            List<ItemStack> allBooks = new ArrayList<>();
            List<ItemStack> mergedCostA = new ArrayList<>();
            boolean singleCurrencyItem = true;
            ItemStack primaryCurrency = first.costAOptions().isEmpty()
                    ? new ItemStack(Items.EMERALD, 1)
                    : first.costAOptions().getFirst();

            for (TradeEntry item : group) {
                minPrice = Math.min(minPrice, item.costAMinCount());
                maxPrice = Math.max(maxPrice, item.costAMaxCount());
                allBooks.addAll(item.resultOptions());
                for (ItemStack cost : item.costAOptions()) {
                    if (!ItemStack.isSameItemSameComponents(cost, primaryCurrency)) {
                        singleCurrencyItem = false;
                    }
                    if (mergedCostA.stream().noneMatch(e -> ItemStack.isSameItemSameComponents(e, cost) && e.getCount() == cost.getCount())) {
                        mergedCostA.add(cost.copy());
                    }
                }
            }

            List<ItemStack> finalCostA;
            int finalMin;
            int finalMax;
            if (singleCurrencyItem) {
                finalMin = Math.max(1, minPrice);
                finalMax = Math.max(finalMin, maxPrice);
                ItemStack stack = primaryCurrency.copy();
                stack.setCount(finalMin);
                finalCostA = List.of(stack);
            } else {
                finalCostA = mergedCostA.isEmpty() ? first.costAOptions() : mergedCostA;
                finalMin = finalCostA.getFirst().getCount();
                finalMax = finalMin;
            }

            TradeEntry merged = new TradeEntry(
                    first.professionId(),
                    first.wanderingTrader(),
                    first.level(),
                    first.villagerTypeId(),
                    finalCostA,
                    finalMin,
                    finalMax,
                    first.costBOptions(),
                    allBooks,
                    first.maxUses(),
                    first.villagerXp(),
                    first.priceMultiplier(),
                    TradeSpecialKind.ENCHANTED_BOOK,
                    ""
            );
            result.set(firstIndexMap.get(key), merged);
        }

        return result;
    }

    private static List<TradeEntry> expandTippedArrowEntries(List<TradeEntry> entries) {
        List<TradeEntry> result = new ArrayList<>(entries.size());
        for (TradeEntry entry : entries) {
            if (entry.specialKind() == TradeSpecialKind.TIPPED_ARROW && entry.resultOptions().size() > 1) {
                for (ItemStack arrow : entry.resultOptions()) {
                    result.add(new TradeEntry(
                            entry.professionId(),
                            entry.wanderingTrader(),
                            entry.level(),
                            entry.villagerTypeId(),
                            entry.costAOptions(),
                            entry.costAMinCount(),
                            entry.costAMaxCount(),
                            entry.costBOptions(),
                            List.of(arrow),
                            entry.maxUses(),
                            entry.villagerXp(),
                            entry.priceMultiplier(),
                            entry.specialKind(),
                            entry.extraNote()
                    ));
                }
            } else {
                result.add(entry);
            }
        }
        return result;
    }

    public static Comparator<TradeEntry> entryComparator() {
        return Comparator
                .comparing(TradeEntry::wanderingTrader)
                .thenComparing(e -> e.professionId().toString())
                .thenComparingInt(TradeEntry::level)
                .thenComparing(e -> e.villagerTypeId().map(Object::toString).orElse(""))
                .thenComparing(e -> firstStackKey(e.resultOptions()))
                .thenComparing(e -> firstStackKey(e.costAOptions()))
                .thenComparingInt(TradeEntry::costAMinCount);
    }

    private static String firstStackKey(List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return "";
        }
        ItemStack first = stacks.getFirst();
        return BuiltInRegistries.ITEM.getKey(first.getItem()).toString();
    }

    private static final class TradeSemanticKey {
        private final TradeEntry entry;
        private final int hashCode;

        private TradeSemanticKey(TradeEntry entry) {
            this.entry = entry;
            this.hashCode = computeHash(entry);
        }

        static TradeSemanticKey from(TradeEntry entry) {
            return new TradeSemanticKey(entry);
        }

        @Override
        public int hashCode() {
            return hashCode;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof TradeSemanticKey other)) {
                return false;
            }
            TradeEntry a = this.entry;
            TradeEntry b = other.entry;
            return a.wanderingTrader() == b.wanderingTrader()
                    && a.level() == b.level()
                    && a.costAMinCount() == b.costAMinCount()
                    && a.costAMaxCount() == b.costAMaxCount()
                    && a.maxUses() == b.maxUses()
                    && a.villagerXp() == b.villagerXp()
                    && Math.round(a.priceMultiplier() * 1000f) == Math.round(b.priceMultiplier() * 1000f)
                    && Objects.equals(a.professionId(), b.professionId())
                    && Objects.equals(a.villagerTypeId(), b.villagerTypeId())
                    && stackListsEqual(a.costAOptions(), b.costAOptions())
                    && stackListsEqual(a.costBOptions(), b.costBOptions())
                    && stackListsEqual(a.resultOptions(), b.resultOptions());
        }

        private static int computeHash(TradeEntry e) {
            int h = Objects.hash(
                    e.professionId(),
                    e.wanderingTrader(),
                    e.level(),
                    e.villagerTypeId(),
                    e.costAMinCount(),
                    e.costAMaxCount(),
                    e.maxUses(),
                    e.villagerXp(),
                    Math.round(e.priceMultiplier() * 1000f)
            );
            h = 31 * h + stackListHash(e.costAOptions());
            h = 31 * h + stackListHash(e.costBOptions());
            h = 31 * h + stackListHash(e.resultOptions());
            return h;
        }

        private static int stackListHash(List<ItemStack> stacks) {
            int h = stacks.size();
            for (ItemStack s : stacks) {
                h = 31 * h + s.getItem().hashCode();
                h = 31 * h + s.getCount();
                h = 31 * h + s.getComponents().hashCode();
            }
            return h;
        }

        private static boolean stackListsEqual(List<ItemStack> a, List<ItemStack> b) {
            if (a.size() != b.size()) {
                return false;
            }
            for (int i = 0; i < a.size(); i++) {
                ItemStack sa = a.get(i);
                ItemStack sb = b.get(i);
                if (sa.getCount() != sb.getCount() || !ItemStack.isSameItemSameComponents(sa, sb)) {
                    return false;
                }
            }
            return true;
        }
    }
}
