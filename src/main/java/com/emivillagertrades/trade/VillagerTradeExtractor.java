package com.emivillagertrades.trade;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.compat.NumismaticOverhaulCompat;
import com.emivillagertrades.mixin.DyedArmorForEmeraldsAccessor;
import com.emivillagertrades.mixin.EmeraldForItemsAccessor;
import com.emivillagertrades.mixin.EmeraldsForVillagerTypeItemAccessor;
import com.emivillagertrades.mixin.EnchantBookForEmeraldsAccessor;
import com.emivillagertrades.mixin.EnchantedItemForEmeraldsAccessor;
import com.emivillagertrades.mixin.ItemsAndEmeraldsToItemsAccessor;
import com.emivillagertrades.mixin.ItemsForEmeraldsAccessor;
import com.emivillagertrades.mixin.SuspiciousStewForEmeraldAccessor;
import com.emivillagertrades.mixin.TippedArrowForItemsAndEmeraldsAccessor;
import com.emivillagertrades.mixin.TreasureMapForEmeraldsAccessor;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.providers.EnchantmentProvider;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.BasicItemListing;
import org.apache.commons.lang3.tuple.Pair;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Extracts villager and wandering trader trades from {@link VillagerTrades},
 * handling all vanilla {@link VillagerTrades.ItemListing} types via Mixin accessors,
 * NeoForge {@link BasicItemListing} fast-path, optional Numismatic Overhaul compatibility,
 * and safe budgeted simulation fallback for unknown modded {@code ItemListing} implementations.
 */
public final class VillagerTradeExtractor {
    private static final DyeColor[] PREVIEW_DYE_COLORS = {
            DyeColor.RED,
            DyeColor.BLUE,
            DyeColor.LIME,
            DyeColor.YELLOW,
            DyeColor.PURPLE
    };

    private VillagerTradeExtractor() {}

    public static TradeSnapshot extract(@Nullable Level level, RegistryAccess registryAccess, int customSampleAttempts) {
        return extract(level, registryAccess, customSampleAttempts, 50L, 1500L);
    }

    public static TradeSnapshot extract(
            @Nullable Level level,
            RegistryAccess registryAccess,
            int customSampleAttempts,
            long slowThresholdMs,
            long totalBudgetMs
    ) {
        boolean tradeRebalance = level != null && level.enabledFeatures().contains(FeatureFlags.TRADE_REBALANCE);
        ExtractionContext ctx = new ExtractionContext(
                level,
                registryAccess,
                new CustomSamplingBudget(customSampleAttempts, slowThresholdMs, totalBudgetMs)
        );
        List<TradeEntry> entries = new ArrayList<>();

        extractVillagerTrades(ctx, tradeRebalance, entries);
        extractWanderingTraderTrades(ctx, tradeRebalance, entries);

        return new TradeSnapshot(TradeEntryPostProcessor.deduplicateEntries(entries), tradeRebalance);
    }

    private static void extractVillagerTrades(
            ExtractionContext ctx,
            boolean tradeRebalance,
            List<TradeEntry> output
    ) {
        List<Map.Entry<ResourceKey<VillagerProfession>, VillagerProfession>> professions =
                new ArrayList<>(BuiltInRegistries.VILLAGER_PROFESSION.entrySet());
        professions.sort(Comparator.comparing(e -> e.getKey().location().toString()));

        Villager dummyVillager = createDummyVillager(ctx.level);

        for (Map.Entry<ResourceKey<VillagerProfession>, VillagerProfession> entry : professions) {
            ResourceLocation professionId = entry.getKey().location();
            VillagerProfession profession = entry.getValue();
            if (profession == VillagerProfession.NONE || profession == VillagerProfession.NITWIT) {
                continue;
            }

            Int2ObjectMap<VillagerTrades.ItemListing[]> levelMap = null;
            if (tradeRebalance) {
                levelMap = VillagerTrades.EXPERIMENTAL_TRADES.get(profession);
            }
            if (levelMap == null) {
                levelMap = VillagerTrades.TRADES.get(profession);
            }
            if (levelMap == null || levelMap.isEmpty()) {
                continue;
            }

            List<Integer> levels = new ArrayList<>(levelMap.keySet());
            levels.sort(Integer::compareTo);

            for (int tradeLevel : levels) {
                VillagerTrades.ItemListing[] listings = levelMap.get(tradeLevel);
                if (listings == null) {
                    continue;
                }
                Set<VillagerTrades.ItemListing> seenListings = Collections.newSetFromMap(new IdentityHashMap<>());
                for (VillagerTrades.ItemListing listing : listings) {
                    if (listing == null || listing instanceof VillagerTrades.FailureItemListing || !seenListings.add(listing)) {
                        continue;
                    }
                    extractListing(
                            listing,
                            professionId,
                            profession,
                            false,
                            tradeLevel,
                            Optional.empty(),
                            ctx,
                            dummyVillager,
                            output
                    );
                }
            }
        }
    }

    private static void extractWanderingTraderTrades(
            ExtractionContext ctx,
            boolean tradeRebalance,
            List<TradeEntry> output
    ) {
        WanderingTrader dummyTrader = createDummyWanderingTrader(ctx.level);
        ResourceLocation traderId = EmiVillagerTradesMod.WANDERING_TRADER_PROFESSION_ID;

        if (tradeRebalance && !VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES.isEmpty()) {
            int poolIndex = 0;
            for (Pair<VillagerTrades.ItemListing[], Integer> pool : VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES) {
                poolIndex++;
                int tier = poolIndex <= 2 ? 1 : 2;
                VillagerTrades.ItemListing[] listings = pool.getLeft();
                if (listings == null) {
                    continue;
                }
                for (VillagerTrades.ItemListing listing : listings) {
                    if (listing == null || listing instanceof VillagerTrades.FailureItemListing) {
                        continue;
                    }
                    extractListing(
                            listing,
                            traderId,
                            null,
                            true,
                            tier,
                            Optional.empty(),
                            ctx,
                            dummyTrader,
                            output
                    );
                }
            }
            return;
        }

        List<Integer> tiers = new ArrayList<>(VillagerTrades.WANDERING_TRADER_TRADES.keySet());
        tiers.sort(Integer::compareTo);
        for (int tier : tiers) {
            VillagerTrades.ItemListing[] listings = VillagerTrades.WANDERING_TRADER_TRADES.get(tier);
            if (listings == null) {
                continue;
            }
            Set<VillagerTrades.ItemListing> seenListings = Collections.newSetFromMap(new IdentityHashMap<>());
            for (VillagerTrades.ItemListing listing : listings) {
                if (listing == null || listing instanceof VillagerTrades.FailureItemListing || !seenListings.add(listing)) {
                    continue;
                }
                extractListing(
                        listing,
                        traderId,
                        null,
                        true,
                        tier,
                        Optional.empty(),
                        ctx,
                        dummyTrader,
                        output
                );
            }
        }
    }

    private static void extractListing(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            @Nullable VillagerProfession profession,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            ExtractionContext ctx,
            @Nullable Entity dummyEntity,
            List<TradeEntry> output
    ) {
        // 1. Optional Numismatic Overhaul compatibility (SellMapAdapter structure tags, RemappingTradeWrapper, etc.)
        if (NumismaticOverhaulCompat.tryExtract(
                listing,
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                ctx.level,
                ctx.registryAccess,
                (delegate, sink) -> extractListing(
                        delegate,
                        professionId,
                        profession,
                        wanderingTrader,
                        tradeLevel,
                        villagerTypeId,
                        ctx,
                        dummyEntity,
                        sink
                ),
                entry -> addIfValid(output, entry)
        )) {
            return;
        }

        // 2. Recursive biome-specific wrapper (1.21.1 Trade Rebalance / modded)
        if (listing instanceof VillagerTrades.TypeSpecificTrade typeSpecific) {
            Map<VillagerType, VillagerTrades.ItemListing> byType = typeSpecific.trades();
            List<Map.Entry<VillagerType, VillagerTrades.ItemListing>> sorted = new ArrayList<>(byType.entrySet());
            sorted.sort(Comparator.comparing(e -> String.valueOf(BuiltInRegistries.VILLAGER_TYPE.getKey(e.getKey()))));
            for (Map.Entry<VillagerType, VillagerTrades.ItemListing> sub : sorted) {
                if (sub.getValue() == null || sub.getValue() instanceof VillagerTrades.FailureItemListing) {
                    continue;
                }
                ResourceLocation typeKey = BuiltInRegistries.VILLAGER_TYPE.getKey(sub.getKey());
                extractListing(
                        sub.getValue(),
                        professionId,
                        profession,
                        wanderingTrader,
                        tradeLevel,
                        Optional.ofNullable(typeKey),
                        ctx,
                        dummyEntity,
                        output
                );
            }
            return;
        }

        // 3. Fast path for NeoForge BasicItemListing (deterministic, zero world access, single call)
        if (listing.getClass() == BasicItemListing.class) {
            MerchantOffer offer = listing.getOffer(dummyEntity, RandomSource.create(42L));
            if (offer != null && !offer.getBaseCostA().isEmpty() && !offer.getResult().isEmpty()) {
                ItemStack costA = offer.getBaseCostA().copy();
                ItemStack costB = offer.getCostB().copy();
                ItemStack result = offer.getResult().copy();
                addIfValid(output, new TradeEntry(
                        professionId,
                        wanderingTrader,
                        tradeLevel,
                        villagerTypeId,
                        List.of(costA),
                        costA.getCount(),
                        costA.getCount(),
                        costB.isEmpty() ? List.of() : List.of(costB),
                        List.of(result),
                        offer.getMaxUses(),
                        offer.getXp(),
                        offer.getPriceMultiplier(),
                        TradeSpecialKind.NORMAL,
                        ""
                ));
            }
            return;
        }

        // 4. EmeraldForItems
        if (listing instanceof EmeraldForItemsAccessor accessor) {
            ItemCost cost = accessor.evt$getItemCost();
            ItemStack costStack = cost.itemStack().copy();
            ItemStack result = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getEmeraldAmount()));
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costStack),
                    costStack.getCount(),
                    costStack.getCount(),
                    List.of(),
                    List.of(result),
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    accessor.evt$getPriceMultiplier(),
                    TradeSpecialKind.NORMAL,
                    ""
            ));
            return;
        }

        // 5. ItemsForEmeralds
        if (listing instanceof ItemsForEmeraldsAccessor accessor) {
            ItemStack costA = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getEmeraldCost()));
            ItemStack result = accessor.evt$getItemStack().copy();
            TradeSpecialKind kind = TradeSpecialKind.NORMAL;
            String note = "";
            Optional<ResourceKey<EnchantmentProvider>> providerOpt = accessor.evt$getEnchantmentProvider();
            if (providerOpt.isPresent()) {
                applyEnchantmentProviderPreview(result, ctx.registryAccess, providerOpt.get());
                kind = TradeSpecialKind.ENCHANTED_ITEM;
                note = providerOpt.get().location().toString();
            }
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    costA.getCount(),
                    costA.getCount(),
                    List.of(),
                    List.of(result),
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    accessor.evt$getPriceMultiplier(),
                    kind,
                    note
            ));
            return;
        }

        // 6. ItemsAndEmeraldsToItems
        if (listing instanceof ItemsAndEmeraldsToItemsAccessor accessor) {
            ItemStack costA = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getEmeraldCost()));
            ItemStack costB = accessor.evt$getFromItem().itemStack().copy();
            ItemStack result = accessor.evt$getToItem().copy();
            TradeSpecialKind kind = TradeSpecialKind.NORMAL;
            String note = "";
            Optional<ResourceKey<EnchantmentProvider>> providerOpt = accessor.evt$getEnchantmentProvider();
            if (providerOpt.isPresent()) {
                applyEnchantmentProviderPreview(result, ctx.registryAccess, providerOpt.get());
                kind = TradeSpecialKind.ENCHANTED_ITEM;
                note = providerOpt.get().location().toString();
            }
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    costA.getCount(),
                    costA.getCount(),
                    List.of(costB),
                    List.of(result),
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    accessor.evt$getPriceMultiplier(),
                    kind,
                    note
            ));
            return;
        }

        // 7. EnchantBookForEmeralds
        if (listing instanceof EnchantBookForEmeraldsAccessor accessor) {
            extractEnchantedBookTrades(
                    accessor,
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    ctx.registryAccess,
                    output
            );
            return;
        }

        // 8. EnchantedItemForEmeralds
        if (listing instanceof EnchantedItemForEmeraldsAccessor accessor) {
            PriceRange range = PriceRange.forEnchantedItem(accessor.evt$getBaseEmeraldCost());
            ItemStack costA = new ItemStack(Items.EMERALD, range.min());
            ItemStack result = accessor.evt$getItemStack().copy();
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    range.min(),
                    range.max(),
                    List.of(),
                    List.of(result),
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    accessor.evt$getPriceMultiplier(),
                    TradeSpecialKind.ENCHANTED_ITEM,
                    ""
            ));
            return;
        }

        // 9. TippedArrowForItemsAndEmeralds
        if (listing instanceof TippedArrowForItemsAndEmeraldsAccessor accessor) {
            extractTippedArrowTrade(
                    accessor,
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    ctx,
                    output
            );
            return;
        }

        // 10. TreasureMapForEmeralds
        if (listing instanceof TreasureMapForEmeraldsAccessor accessor) {
            ItemStack costA = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getEmeraldCost()));
            ItemStack costB = new ItemStack(Items.COMPASS, 1);
            List<ItemStack> mapStacks = ExplorerMapBuilder.buildMapsForStructureTag(
                    accessor.evt$getDestination(),
                    accessor.evt$getDisplayName(),
                    ctx.registryAccess
            );
            String destId = accessor.evt$getDestination() != null
                    ? "#" + accessor.evt$getDestination().location()
                    : "";
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    costA.getCount(),
                    costA.getCount(),
                    List.of(costB),
                    mapStacks,
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    0.2F,
                    TradeSpecialKind.TREASURE_MAP,
                    destId
            ));
            return;
        }

        // 11. DyedArmorForEmeralds
        if (listing instanceof DyedArmorForEmeraldsAccessor accessor) {
            ItemStack costA = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getValue()));
            Item armorItem = accessor.evt$getItem();
            List<ItemStack> variants = buildDyedArmorVariants(armorItem);
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    costA.getCount(),
                    costA.getCount(),
                    List.of(),
                    variants,
                    accessor.evt$getMaxUses(),
                    accessor.evt$getVillagerXp(),
                    0.2F,
                    TradeSpecialKind.DYED_ARMOR,
                    ""
            ));
            return;
        }

        // 12. SuspiciousStewForEmerald
        if (listing instanceof SuspiciousStewForEmeraldAccessor accessor) {
            ItemStack costA = new ItemStack(Items.EMERALD, 1);
            ItemStack stew = new ItemStack(Items.SUSPICIOUS_STEW, 1);
            stew.set(DataComponents.SUSPICIOUS_STEW_EFFECTS, accessor.evt$getEffects());
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(costA),
                    1,
                    1,
                    List.of(),
                    List.of(stew),
                    12,
                    accessor.evt$getXp(),
                    accessor.evt$getPriceMultiplier(),
                    TradeSpecialKind.SUSPICIOUS_STEW,
                    ""
            ));
            return;
        }

        // 13. EmeraldsForVillagerTypeItem
        if (listing instanceof EmeraldsForVillagerTypeItemAccessor accessor) {
            Map<VillagerType, Item> byType = accessor.evt$getTrades();
            List<Map.Entry<VillagerType, Item>> sorted = new ArrayList<>(byType.entrySet());
            sorted.sort(Comparator.comparing(e -> String.valueOf(BuiltInRegistries.VILLAGER_TYPE.getKey(e.getKey()))));
            for (Map.Entry<VillagerType, Item> sub : sorted) {
                Item item = sub.getValue();
                if (item == null || item == Items.AIR) {
                    continue;
                }
                ResourceLocation typeKey = BuiltInRegistries.VILLAGER_TYPE.getKey(sub.getKey());
                ItemStack costA = new ItemStack(item, Math.max(1, accessor.evt$getCost()));
                ItemStack result = new ItemStack(Items.EMERALD, 1);
                addIfValid(output, new TradeEntry(
                        professionId,
                        wanderingTrader,
                        tradeLevel,
                        Optional.ofNullable(typeKey),
                        List.of(costA),
                        costA.getCount(),
                        costA.getCount(),
                        List.of(),
                        List.of(result),
                        accessor.evt$getMaxUses(),
                        accessor.evt$getVillagerXp(),
                        0.05F,
                        TradeSpecialKind.NORMAL,
                        ""
                ));
            }
            return;
        }

        // 14. Fallback: budgeted simulation for unknown third-party modded ItemListings
        extractCustomListing(
                listing,
                professionId,
                profession,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                dummyEntity,
                ctx.samplingBudget,
                output
        );
    }

    private static void extractEnchantedBookTrades(
            EnchantBookForEmeraldsAccessor accessor,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            RegistryAccess registryAccess,
            List<TradeEntry> output
    ) {
        Optional<Registry<Enchantment>> registryOpt = registryAccess.registry(Registries.ENCHANTMENT);
        if (registryOpt.isEmpty()) {
            return;
        }

        Optional<HolderSet.Named<Enchantment>> tagOpt = registryOpt.get().getTag(accessor.evt$getTradeableEnchantments());
        if (tagOpt.isEmpty()) {
            return;
        }

        List<Holder<Enchantment>> holders = new ArrayList<>();
        tagOpt.get().forEach(holders::add);
        holders.sort(Comparator.comparing(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("")));

        int cfgMin = accessor.evt$getMinLevel();
        int cfgMax = accessor.evt$getMaxLevel();

        for (Holder<Enchantment> holder : holders) {
            Enchantment enchantment = holder.value();
            int minLvl = Math.max(enchantment.getMinLevel(), cfgMin);
            int maxLvl = Math.min(enchantment.getMaxLevel(), cfgMax);
            if (minLvl > maxLvl) {
                continue;
            }

            boolean doublePrice = holder.is(EnchantmentTags.DOUBLE_TRADE_PRICE);
            PriceRange priceRange = PriceRange.forEnchantedBook(minLvl, maxLvl, doublePrice);

            List<ItemStack> books = new ArrayList<>(maxLvl - minLvl + 1);
            for (int lvl = minLvl; lvl <= maxLvl; lvl++) {
                books.add(EnchantedBookItem.createForEnchantment(new EnchantmentInstance(holder, lvl)));
            }

            String enchId = holder.unwrapKey().map(k -> k.location().toString()).orElse("");
            addIfValid(output, new TradeEntry(
                    professionId,
                    wanderingTrader,
                    tradeLevel,
                    villagerTypeId,
                    List.of(new ItemStack(Items.EMERALD, priceRange.min())),
                    priceRange.min(),
                    priceRange.max(),
                    List.of(new ItemStack(Items.BOOK, 1)),
                    books,
                    12,
                    accessor.evt$getVillagerXp(),
                    0.2F,
                    TradeSpecialKind.ENCHANTED_BOOK,
                    enchId
            ));
        }
    }

    private static void extractTippedArrowTrade(
            TippedArrowForItemsAndEmeraldsAccessor accessor,
            ResourceLocation professionId,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            ExtractionContext ctx,
            List<TradeEntry> output
    ) {
        List<ItemStack> arrows = new ArrayList<>();
        Item arrowItem = accessor.evt$getToItem().getItem();
        int toCount = Math.max(1, accessor.evt$getToCount());

        for (Holder<Potion> holder : ctx.getBrewablePotions()) {
            ItemStack arrow = new ItemStack(arrowItem, toCount);
            arrow.set(DataComponents.POTION_CONTENTS, new PotionContents(holder));
            arrows.add(arrow);
        }

        if (arrows.isEmpty()) {
            arrows.add(new ItemStack(arrowItem, toCount));
        }

        ItemStack costA = new ItemStack(Items.EMERALD, Math.max(1, accessor.evt$getEmeraldCost()));
        ItemStack costB = new ItemStack(accessor.evt$getFromItem(), Math.max(1, accessor.evt$getFromCount()));

        addIfValid(output, new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                costA.getCount(),
                costA.getCount(),
                List.of(costB),
                arrows,
                accessor.evt$getMaxUses(),
                accessor.evt$getVillagerXp(),
                accessor.evt$getPriceMultiplier(),
                TradeSpecialKind.TIPPED_ARROW,
                ""
        ));
    }

    private static List<ItemStack> buildDyedArmorVariants(Item armorItem) {
        ItemStack base = new ItemStack(armorItem);
        if (!base.is(ItemTags.DYEABLE)) {
            return List.of(base);
        }
        List<ItemStack> variants = new ArrayList<>(PREVIEW_DYE_COLORS.length + 1);
        variants.add(base);
        for (DyeColor color : PREVIEW_DYE_COLORS) {
            variants.add(DyedItemColor.applyDyes(new ItemStack(armorItem), List.of(DyeItem.byColor(color))));
        }
        return variants;
    }

    private static void applyEnchantmentProviderPreview(
            ItemStack stack,
            RegistryAccess registryAccess,
            ResourceKey<EnchantmentProvider> providerKey
    ) {
        try {
            DifficultyInstance difficulty = new DifficultyInstance(Difficulty.NORMAL, 0L, 0L, 0.0F);
            EnchantmentHelper.enchantItemFromProvider(stack, registryAccess, providerKey, difficulty, RandomSource.create(42L));
        } catch (Throwable ignored) {
            // Provider may not exist in minimal client registries; leave base stack intact.
        }
    }

    private static void extractCustomListing(
            VillagerTrades.ItemListing listing,
            ResourceLocation professionId,
            @Nullable VillagerProfession profession,
            boolean wanderingTrader,
            int tradeLevel,
            Optional<ResourceLocation> villagerTypeId,
            @Nullable Entity dummyEntity,
            CustomSamplingBudget budget,
            List<TradeEntry> output
    ) {
        if (dummyEntity == null) {
            return;
        }

        Class<?> listingClass = listing.getClass();
        if (budget.isBudgetExhausted()) {
            if (budget.markBudgetWarnedOnce()) {
                EmiVillagerTradesMod.LOGGER.warn(
                        "Custom modded ItemListing sampling reached its time budget ({} ms); skipping remaining unknown listings to protect load time.",
                        budget.getSpentMillis()
                );
            }
            return;
        }

        int attempts = budget.allowedAttemptsFor(listingClass);
        if (attempts <= 0) {
            return;
        }

        if (dummyEntity instanceof Villager villager && profession != null) {
            VillagerType initialType = villagerTypeId
                    .map(BuiltInRegistries.VILLAGER_TYPE::get)
                    .orElse(VillagerType.PLAINS);
            villager.setVillagerData(villager.getVillagerData()
                    .setProfession(profession)
                    .setType(initialType)
                    .setLevel(tradeLevel));
        }

        Map<String, MerchantOffer> uniqueOffers = new LinkedHashMap<>();
        int minCostA = Integer.MAX_VALUE;
        int maxCostA = 0;

        for (int i = 0; i < attempts; i++) {
            if (budget.isBudgetExhausted()) {
                break;
            }
            SampleOutcome outcome = timedSafeGetOffer(listing, dummyEntity, RandomSource.create(1000L + i * 97L), budget);
            MerchantOffer offer = outcome.offer();
            if (offer != null && !offer.getBaseCostA().isEmpty() && !offer.getResult().isEmpty()) {
                int countA = offer.getBaseCostA().getCount();
                minCostA = Math.min(minCostA, countA);
                maxCostA = Math.max(maxCostA, countA);
                String key = offerSignature(offer);
                uniqueOffers.putIfAbsent(key, offer);
            }
            if (outcome.shouldStopRetrying()) {
                break;
            }
        }

        // If nothing returned for PLAINS, probe other villager types only when class is fast and healthy
        if (uniqueOffers.isEmpty()
                && dummyEntity instanceof Villager villager
                && profession != null
                && villagerTypeId.isEmpty()
                && budget.allowBiomeProbe(listingClass)) {
            for (Holder.Reference<VillagerType> typeRef : BuiltInRegistries.VILLAGER_TYPE.holders().toList()) {
                if (!budget.allowBiomeProbe(listingClass)) {
                    break;
                }
                VillagerType type = typeRef.value();
                if (type == VillagerType.PLAINS) {
                    continue;
                }
                villager.setVillagerData(villager.getVillagerData()
                        .setProfession(profession)
                        .setType(type)
                        .setLevel(tradeLevel));
                SampleOutcome outcome = timedSafeGetOffer(listing, villager, RandomSource.create(42L), budget);
                MerchantOffer offer = outcome.offer();
                if (offer != null && !offer.getBaseCostA().isEmpty() && !offer.getResult().isEmpty()) {
                    ItemStack costA = offer.getBaseCostA().copy();
                    ItemStack costB = offer.getCostB().copy();
                    ItemStack result = offer.getResult().copy();
                    addIfValid(output, new TradeEntry(
                            professionId,
                            false,
                            tradeLevel,
                            Optional.of(typeRef.key().location()),
                            List.of(costA),
                            costA.getCount(),
                            costA.getCount(),
                            costB.isEmpty() ? List.of() : List.of(costB),
                            List.of(result),
                            offer.getMaxUses(),
                            offer.getXp(),
                            offer.getPriceMultiplier(),
                            TradeSpecialKind.MODDED_CUSTOM,
                            ""
                    ));
                }
                if (outcome.shouldStopRetrying()) {
                    break;
                }
            }
            return;
        }

        if (uniqueOffers.isEmpty()) {
            return;
        }

        MerchantOffer primary = uniqueOffers.values().iterator().next();
        List<ItemStack> resultOptions = new ArrayList<>();
        for (MerchantOffer offer : uniqueOffers.values()) {
            ItemStack candidate = offer.getResult().copy();
            if (resultOptions.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, candidate) && existing.getCount() == candidate.getCount())) {
                resultOptions.add(candidate);
            }
        }

        ItemStack costA = primary.getBaseCostA().copy();
        costA.setCount(Math.max(1, minCostA));
        ItemStack costB = primary.getCostB().copy();

        addIfValid(output, new TradeEntry(
                professionId,
                wanderingTrader,
                tradeLevel,
                villagerTypeId,
                List.of(costA),
                Math.max(1, minCostA),
                Math.max(minCostA, maxCostA),
                costB.isEmpty() ? List.of() : List.of(costB),
                resultOptions,
                primary.getMaxUses(),
                primary.getXp(),
                primary.getPriceMultiplier(),
                TradeSpecialKind.MODDED_CUSTOM,
                ""
        ));
    }

    private record SampleOutcome(@Nullable MerchantOffer offer, boolean shouldStopRetrying) {}

    private static SampleOutcome timedSafeGetOffer(
            VillagerTrades.ItemListing listing,
            Entity entity,
            RandomSource random,
            CustomSamplingBudget budget
    ) {
        long start = System.nanoTime();
        boolean threw = false;
        MerchantOffer offer = null;
        try {
            offer = listing.getOffer(entity, random);
        } catch (Throwable t) {
            threw = true;
            EmiVillagerTradesMod.LOGGER.debug("Skipping custom ItemListing {} due to exception during extraction: {}",
                    listing.getClass().getName(), t.getMessage());
        }
        long elapsed = System.nanoTime() - start;
        boolean slowOrFailed = budget.recordSample(listing.getClass(), elapsed, threw);
        if (slowOrFailed && !threw) {
            EmiVillagerTradesMod.LOGGER.debug(
                    "Marked custom ItemListing {} as slow ({} ms); skipping redundant retries.",
                    listing.getClass().getName(), elapsed / 1_000_000L
            );
        }
        return new SampleOutcome(offer, slowOrFailed);
    }

    private static String offerSignature(MerchantOffer offer) {
        ItemStack a = offer.getBaseCostA();
        ItemStack b = offer.getCostB();
        ItemStack r = offer.getResult();
        return BuiltInRegistries.ITEM.getKey(a.getItem()) + "*" + a.getCount()
                + "+" + BuiltInRegistries.ITEM.getKey(b.getItem()) + "*" + b.getCount()
                + "->" + BuiltInRegistries.ITEM.getKey(r.getItem()) + "*" + r.getCount()
                + "#" + r.getComponents().hashCode();
    }

    @Nullable
    private static Villager createDummyVillager(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        try {
            return EntityType.VILLAGER.create(level);
        } catch (Throwable t) {
            EmiVillagerTradesMod.LOGGER.debug("Could not create dummy villager for custom trade extraction: {}", t.getMessage());
            return null;
        }
    }

    @Nullable
    private static WanderingTrader createDummyWanderingTrader(@Nullable Level level) {
        if (level == null) {
            return null;
        }
        try {
            return EntityType.WANDERING_TRADER.create(level);
        } catch (Throwable t) {
            EmiVillagerTradesMod.LOGGER.debug("Could not create dummy wandering trader for custom trade extraction: {}", t.getMessage());
            return null;
        }
    }

    private static void addIfValid(List<TradeEntry> output, TradeEntry entry) {
        if (entry.isValid()) {
            output.add(entry);
        }
    }

    private static final class ExtractionContext {
        final @Nullable Level level;
        final RegistryAccess registryAccess;
        final CustomSamplingBudget samplingBudget;
        private @Nullable List<Holder<Potion>> cachedBrewablePotions;

        ExtractionContext(@Nullable Level level, RegistryAccess registryAccess, CustomSamplingBudget samplingBudget) {
            this.level = level;
            this.registryAccess = registryAccess;
            this.samplingBudget = samplingBudget;
        }

        List<Holder<Potion>> getBrewablePotions() {
            if (cachedBrewablePotions == null) {
                List<Holder<Potion>> list = new ArrayList<>();
                BuiltInRegistries.POTION.holders()
                        .filter(holder -> !holder.value().getEffects().isEmpty())
                        .filter(holder -> level == null || level.potionBrewing().isBrewablePotion(holder))
                        .sorted(Comparator.comparing(holder -> holder.key().location().toString()))
                        .forEach(list::add);
                cachedBrewablePotions = List.copyOf(list);
            }
            return cachedBrewablePotions;
        }
    }
}
