package com.emivillagertrades.compat;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.trade.ExplorerMapBuilder;
import com.emivillagertrades.trade.TradeEntry;
import com.emivillagertrades.trade.TradeSpecialKind;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Reflection-based optional compatibility layer for Numismatic Overhaul (NeoForge 1.21.1).
 * Accurately extracts {@code SellMapAdapter$Factory} (including structure tags, multi-targets,
 * custom names, and non-overworld structures without triggering worldgen searches),
 * {@code RemappingTradeWrapper}, and other Numismatic Overhaul trade factories.
 */
public final class NumismaticOverhaulCompat {
    private static final String CLASS_SELL_MAP_FACTORY =
            "notsosig.numismaticoverhaul.villagers.json.adapters.SellMapAdapter$Factory";
    private static final String CLASS_REMAPPING_WRAPPER =
            "notsosig.numismaticoverhaul.villagers.data.RemappingTradeWrapper";
    private static final String CLASS_DIMENSION_SELL_FACTORY =
            "notsosig.numismaticoverhaul.villagers.json.adapters.DimensionAwareSellStackAdapter$Factory";
    private static final String CLASS_SELL_TAG_FACTORY =
            "notsosig.numismaticoverhaul.villagers.json.adapters.SellTagAdapter$Factory";
    private static final String CLASS_SELL_POTION_CONTAINER_FACTORY =
            "notsosig.numismaticoverhaul.villagers.json.adapters.SellPotionContainerItemAdapter$Factory";
    private static final String CLASS_SELL_SINGLE_ENCHANTMENT_FACTORY =
            "notsosig.numismaticoverhaul.villagers.json.adapters.SellSingleEnchantmentAdapter$Factory";
    private static final String CLASS_CURRENCY_HELPER =
            "notsosig.numismaticoverhaul.currency.CurrencyHelper";

    private static volatile boolean currencyMethodResolved = false;
    private static volatile @Nullable Method getClosestMethod;

    public record StructureTargetSpec(ResourceLocation id, boolean isTag) {
        public String formatReference() {
            return isTag ? ("#" + id) : id.toString();
        }
    }

    @FunctionalInterface
    public interface DelegateExtractor {
        void extract(VillagerTrades.ItemListing delegate, List<TradeEntry> sink);
    }

    private NumismaticOverhaulCompat() {}

    /**
     * Attempts to extract a Numismatic Overhaul trade listing directly.
     *
     * @return {@code true} if the listing was recognized and handled by this compatibility layer.
     */
    public static boolean tryExtract(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            @Nullable Level level,
            RegistryAccess registryAccess,
            DelegateExtractor delegateExtractor,
            Consumer<TradeEntry> output
    ) {
        String className = listing.getClass().getName();
        if (!className.startsWith("notsosig.numismaticoverhaul.")) {
            return false;
        }

        try {
            return switch (className) {
                case CLASS_SELL_MAP_FACTORY -> {
                    extractSellMap(listing, professionId, wanderingTrader, tradeLevel, villagerTypeId, registryAccess, output);
                    yield true;
                }
                case CLASS_REMAPPING_WRAPPER -> {
                    extractRemappingWrapper(listing, delegateExtractor, output);
                    yield true;
                }
                case CLASS_DIMENSION_SELL_FACTORY -> {
                    extractDimensionSellStack(listing, professionId, wanderingTrader, tradeLevel, villagerTypeId, output);
                    yield true;
                }
                case CLASS_SELL_TAG_FACTORY -> {
                    extractSellTag(listing, professionId, wanderingTrader, tradeLevel, villagerTypeId, output);
                    yield true;
                }
                case CLASS_SELL_POTION_CONTAINER_FACTORY -> {
                    extractSellPotionContainer(listing, professionId, wanderingTrader, tradeLevel, villagerTypeId, level, output);
                    yield true;
                }
                case CLASS_SELL_SINGLE_ENCHANTMENT_FACTORY -> {
                    extractSellSingleEnchantment(listing, professionId, wanderingTrader, tradeLevel, villagerTypeId, registryAccess, output);
                    yield true;
                }
                default -> false;
            };
        } catch (Throwable t) {
            EmiVillagerTradesMod.LOGGER.debug("Failed to extract Numismatic Overhaul listing {}: {}", className, t.getMessage());
            return false;
        }
    }

    private static void extractSellMap(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            RegistryAccess registryAccess,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        int price = readIntField(listing, "price");
        int maxUses = readIntField(listing, "maxUses");
        int experience = readIntField(listing, "experience");
        float multiplier = readFloatField(listing, "multiplier");
        String displayName = (String) readField(listing, "displayName");
        List<?> rawTargets = (List<?>) readField(listing, "targets");

        List<StructureTargetSpec> targets = new ArrayList<>();
        if (rawTargets != null) {
            for (Object rawTarget : rawTargets) {
                if (rawTarget == null) {
                    continue;
                }
                ResourceLocation id = (ResourceLocation) readField(rawTarget, "id");
                boolean isTag = readBooleanField(rawTarget, "isTag");
                if (id != null) {
                    targets.add(new StructureTargetSpec(id, isTag));
                }
            }
        }

        List<Holder<Structure>> resolvedHolders = resolveStructureHolders(targets, registryAccess);

        List<ItemStack> mapStacks;
        if (!resolvedHolders.isEmpty()) {
            // Build one map per structure in the tag/targets so EMI cycles through each structure map.
            mapStacks = ExplorerMapBuilder.buildCyclingMapsFromHolders(resolvedHolders, displayName);
        } else if (!targets.isEmpty()) {
            mapStacks = new ArrayList<>(targets.size());
            for (StructureTargetSpec target : targets) {
                mapStacks.add(ExplorerMapBuilder.createFallbackMap(displayName, target.id(), target.isTag()));
            }
        } else {
            mapStacks = List.of(ExplorerMapBuilder.createFallbackMap(displayName, null, false));
        }

        ItemStack costA = currencyStackOrFallback(price);
        ItemStack costB = new ItemStack(Items.MAP, 1);

        String summary = buildTargetSummary(targets);

        TradeEntry entry = new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                costA.getCount(),
                costA.getCount(),
                List.of(costB),
                mapStacks,
                maxUses,
                experience,
                multiplier,
                TradeSpecialKind.TREASURE_MAP,
                summary
        );
        if (entry.isValid()) {
            output.accept(entry);
        }
    }

    private static void extractRemappingWrapper(
            VillagerTrades.ItemListing listing,
            DelegateExtractor delegateExtractor,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        VillagerTrades.ItemListing delegate = (VillagerTrades.ItemListing) readField(listing, "delegate");
        if (delegate == null) {
            return;
        }
        List<TradeEntry> rawEntries = new ArrayList<>();
        delegateExtractor.extract(delegate, rawEntries);
        for (TradeEntry raw : rawEntries) {
            TradeEntry remapped = remapEntryEmeraldsToCoins(raw);
            if (remapped.isValid()) {
                output.accept(remapped);
            }
        }
    }

    private static TradeEntry remapEntryEmeraldsToCoins(TradeEntry raw) {
        List<ItemStack> remappedCostA;
        int minCount = raw.costAMinCount();
        int maxCount = raw.costAMaxCount();

        boolean costAIsSingleEmerald = raw.costAOptions().size() == 1
                && raw.costAOptions().getFirst().is(Items.EMERALD);
        if (costAIsSingleEmerald) {
            ItemStack minCoin = currencyStackOrFallback((long) raw.costAMinCount() * 125L);
            if (raw.hasVariableCostA()) {
                ItemStack maxCoin = currencyStackOrFallback((long) raw.costAMaxCount() * 125L);
                if (ItemStack.isSameItemSameComponents(minCoin, maxCoin)) {
                    remappedCostA = List.of(minCoin);
                    minCount = minCoin.getCount();
                    maxCount = maxCoin.getCount();
                } else {
                    // Spans currency denominations (e.g. silver -> gold): cycle min & max stacks
                    remappedCostA = List.of(minCoin, maxCoin);
                    minCount = minCoin.getCount();
                    maxCount = minCoin.getCount();
                }
            } else {
                remappedCostA = List.of(minCoin);
                minCount = minCoin.getCount();
                maxCount = minCoin.getCount();
            }
        } else {
            remappedCostA = remapEmeraldList(raw.costAOptions());
        }

        List<ItemStack> remappedCostB = remapEmeraldList(raw.costBOptions());
        List<ItemStack> remappedResults = remapEmeraldList(raw.resultOptions());

        return new TradeEntry(
                raw.professionId(),
                raw.wanderingTrader(),
                raw.level(),
                raw.villagerTypeId(),
                remappedCostA,
                minCount,
                maxCount,
                remappedCostB,
                remappedResults,
                raw.maxUses(),
                raw.villagerXp(),
                raw.priceMultiplier(),
                raw.specialKind(),
                raw.extraNote()
        );
    }

    private static List<ItemStack> remapEmeraldList(List<ItemStack> stacks) {
        if (stacks.isEmpty()) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (stack.is(Items.EMERALD)) {
                result.add(currencyStackOrFallback((long) stack.getCount() * 125L));
            } else {
                result.add(stack.copy());
            }
        }
        return result;
    }

    private static void extractDimensionSellStack(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        ItemStack sell = (ItemStack) readField(listing, "sell");
        int price = readIntField(listing, "price");
        String targetDimensionId = (String) readField(listing, "targetDimensionId");
        int maxUses = readIntField(listing, "maxUses");
        int experience = readIntField(listing, "experience");
        float multiplier = readFloatField(listing, "multiplier");

        if (sell == null || sell.isEmpty()) {
            return;
        }
        ItemStack costA = currencyStackOrFallback(price);
        TradeEntry entry = new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                costA.getCount(),
                costA.getCount(),
                List.of(),
                List.of(sell.copy()),
                maxUses,
                experience,
                multiplier,
                TradeSpecialKind.DIMENSION_LOCKED,
                targetDimensionId == null ? "" : targetDimensionId
        );
        if (entry.isValid()) {
            output.accept(entry);
        }
    }

    private static void extractSellTag(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        ResourceLocation sellTag = (ResourceLocation) readField(listing, "sellTag");
        int count = Math.max(1, readIntField(listing, "count"));
        int price = readIntField(listing, "price");
        int maxUses = readIntField(listing, "maxUses");
        int experience = readIntField(listing, "experience");
        float multiplier = readFloatField(listing, "multiplier");

        if (sellTag == null) {
            return;
        }
        Optional<HolderSet.Named<net.minecraft.world.item.Item>> tagOpt =
                BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, sellTag));
        if (tagOpt.isEmpty() || tagOpt.get().size() == 0) {
            return;
        }

        List<ItemStack> results = new ArrayList<>();
        tagOpt.get().forEach(holder -> results.add(new ItemStack(holder.value(), count)));
        ItemStack costA = currencyStackOrFallback(price);

        TradeEntry entry = new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                costA.getCount(),
                costA.getCount(),
                List.of(),
                results,
                maxUses,
                experience,
                multiplier,
                TradeSpecialKind.NORMAL,
                "#" + sellTag
        );
        if (entry.isValid()) {
            output.accept(entry);
        }
    }

    private static void extractSellPotionContainer(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            @Nullable Level level,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        ItemStack containerItem = (ItemStack) readField(listing, "containerItem");
        ItemStack buyItem = (ItemStack) readField(listing, "buyItem");
        int price = readIntField(listing, "price");
        int maxUses = readIntField(listing, "maxUses");
        int experience = readIntField(listing, "experience");
        float priceMultiplier = readFloatField(listing, "priceMultiplier");

        if (containerItem == null || containerItem.isEmpty()) {
            return;
        }

        List<ItemStack> results = new ArrayList<>();
        BuiltInRegistries.POTION.holders()
                .filter(h -> !h.value().getEffects().isEmpty())
                .filter(h -> level == null || level.potionBrewing().isBrewablePotion(h))
                .sorted(Comparator.comparing(h -> h.key().location().toString()))
                .forEach(h -> {
                    ItemStack stack = PotionContents.createItemStack(containerItem.getItem(), h);
                    stack.setCount(Math.max(1, containerItem.getCount()));
                    results.add(stack);
                });

        if (results.isEmpty()) {
            results.add(containerItem.copy());
        }

        ItemStack costA = currencyStackOrFallback(price);
        List<ItemStack> costB = (buyItem == null || buyItem.isEmpty()) ? List.of() : List.of(buyItem.copy());

        TradeEntry entry = new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                costA.getCount(),
                costA.getCount(),
                costB,
                results,
                maxUses,
                experience,
                priceMultiplier,
                TradeSpecialKind.TIPPED_ARROW,
                ""
        );
        if (entry.isValid()) {
            output.accept(entry);
        }
    }

    private static void extractSellSingleEnchantment(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            RegistryAccess registryAccess,
            Consumer<TradeEntry> output
    ) throws ReflectiveOperationException {
        int maxUses = readIntField(listing, "maxUses");
        int experience = readIntField(listing, "experience");
        float multiplier = readFloatField(listing, "multiplier");

        Optional<Registry<Enchantment>> registryOpt = registryAccess.registry(Registries.ENCHANTMENT);
        if (registryOpt.isEmpty()) {
            return;
        }
        Optional<HolderSet.Named<Enchantment>> tagOpt = registryOpt.get().getTag(EnchantmentTags.TRADEABLE);
        if (tagOpt.isEmpty()) {
            return;
        }

        List<Holder<Enchantment>> holders = new ArrayList<>();
        tagOpt.get().forEach(holders::add);
        holders.sort(Comparator.comparing(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("")));

        for (Holder<Enchantment> holder : holders) {
            Enchantment ench = holder.value();
            int minLvl = Math.max(1, ench.getMinLevel());
            int maxLvl = Math.max(minLvl, ench.getMaxLevel());
            int weightFactor = Math.max(1, 10 / Math.max(1, ench.getWeight()));
            int doubleMult = holder.is(EnchantmentTags.DOUBLE_TRADE_PRICE) ? 2 : 1;

            long minBronze = (100L * weightFactor + (long) minLvl * minLvl * minLvl * weightFactor) * doubleMult;
            long maxBronze = (100L * weightFactor + (49L + maxLvl) * maxLvl * maxLvl * weightFactor) * doubleMult;

            ItemStack minCoin = currencyStackOrFallback(minBronze);
            ItemStack maxCoin = currencyStackOrFallback(maxBronze);

            List<ItemStack> costAOptions;
            int minCount;
            int maxCount;
            if (ItemStack.isSameItemSameComponents(minCoin, maxCoin)) {
                costAOptions = List.of(minCoin);
                minCount = minCoin.getCount();
                maxCount = maxCoin.getCount();
            } else {
                costAOptions = List.of(minCoin, maxCoin);
                minCount = minCoin.getCount();
                maxCount = minCoin.getCount();
            }

            List<ItemStack> books = new ArrayList<>(maxLvl - minLvl + 1);
            for (int lvl = minLvl; lvl <= maxLvl; lvl++) {
                books.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, lvl)));
            }

            String enchId = holder.unwrapKey().map(k -> k.location().toString()).orElse("");
            TradeEntry entry = new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    costAOptions,
                    minCount,
                    maxCount,
                    List.of(new ItemStack(Items.BOOK, 1)),
                    books,
                    maxUses,
                    experience,
                    multiplier,
                    TradeSpecialKind.ENCHANTED_BOOK,
                    enchId
            );
            if (entry.isValid()) {
                output.accept(entry);
            }
        }
    }

    private static List<Holder<Structure>> resolveStructureHolders(
            List<StructureTargetSpec> targets,
            RegistryAccess registryAccess
    ) {
        if (targets.isEmpty()) {
            return List.of();
        }
        Optional<Registry<Structure>> registryOpt = registryAccess.registry(Registries.STRUCTURE);
        if (registryOpt.isEmpty()) {
            return List.of();
        }
        Registry<Structure> registry = registryOpt.get();
        Set<Holder<Structure>> resolved = new LinkedHashSet<>();
        for (StructureTargetSpec target : targets) {
            if (target.isTag()) {
                TagKey<Structure> tagKey = TagKey.create(Registries.STRUCTURE, target.id());
                registry.getTag(tagKey).ifPresent(named -> named.forEach(resolved::add));
            } else {
                registry.getHolder(ResourceKey.create(Registries.STRUCTURE, target.id())).ifPresent(resolved::add);
            }
        }
        return new ArrayList<>(resolved);
    }

    public static @Nullable String resolveVanillaMapNameKeyForTag(ResourceLocation tagId) {
        return ExplorerMapBuilder.resolveVanillaMapNameKeyForTag(tagId);
    }

    /**
     * Formats only the configured target tags/structures concisely for tooltip context,
     * leaving individual structure previews to the cycling output map slot.
     */
    public static String buildTargetSummary(List<StructureTargetSpec> targets) {
        if (targets.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < targets.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(targets.get(i).formatReference());
        }

        String summary = sb.toString();
        if (summary.length() > 480) {
            return summary.substring(0, 477) + "...";
        }
        return summary;
    }

    private static ItemStack currencyStackOrFallback(long bronzeValue) {
        long clampedValue = Math.max(1L, bronzeValue);
        try {
            Method method = resolveCurrencyGetClosestMethod();
            if (method != null) {
                Object result = method.invoke(null, clampedValue);
                if (result instanceof ItemStack stack && !stack.isEmpty()) {
                    return stack.copy();
                }
            }
        } catch (Throwable t) {
            EmiVillagerTradesMod.LOGGER.debug("CurrencyHelper.getClosest failed for value {}: {}", clampedValue, t.getMessage());
        }
        int emeraldFallback = (int) Math.max(1L, Math.min(64L, Math.round(clampedValue / 125.0)));
        return new ItemStack(Items.EMERALD, emeraldFallback);
    }

    @Nullable
    private static Method resolveCurrencyGetClosestMethod() {
        if (!currencyMethodResolved) {
            currencyMethodResolved = true;
            try {
                Class<?> helperClass = Class.forName(CLASS_CURRENCY_HELPER);
                getClosestMethod = helperClass.getMethod("getClosest", long.class);
            } catch (Throwable ignored) {
                getClosestMethod = null;
            }
        }
        return getClosestMethod;
    }

    private static Object readField(Object target, String fieldName) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        return field.get(target);
    }

    private static int readIntField(Object target, String fieldName) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        return field.getInt(target);
    }

    private static float readFloatField(Object target, String fieldName) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        return field.getFloat(target);
    }

    private static boolean readBooleanField(Object target, String fieldName) throws ReflectiveOperationException {
        Field field = findField(target.getClass(), fieldName);
        field.setAccessible(true);
        return field.getBoolean(target);
    }

    private static Field findField(Class<?> clazz, String fieldName) throws NoSuchFieldException {
        Class<?> current = clazz;
        while (current != null) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(fieldName + " in " + clazz.getName());
    }
}
