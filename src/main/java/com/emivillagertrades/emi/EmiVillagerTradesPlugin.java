package com.emivillagertrades.emi;

import com.emivillagertrades.EmiVillagerTradesMod;
import com.emivillagertrades.config.ModConfig;
import com.emivillagertrades.network.ClientTradeCache;
import com.emivillagertrades.trade.ProfessionWorkstationResolver;
import com.emivillagertrades.trade.TradeEntry;
import com.emivillagertrades.trade.TradeEntryPostProcessor;
import com.emivillagertrades.trade.TradeSnapshot;
import com.emivillagertrades.trade.VillagerTradeExtractor;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@EmiEntrypoint
public final class EmiVillagerTradesPlugin implements EmiPlugin {
    public static final ResourceLocation VILLAGER_TRADES_CATEGORY_ID = EmiVillagerTradesMod.id("villager_trades");
    public static final ResourceLocation WANDERING_TRADER_CATEGORY_ID = EmiVillagerTradesMod.id("wandering_trader");

    public static final Comparator<EmiRecipe> TRADE_RECIPE_SORTER = (a, b) -> {
        if (a instanceof VillagerTradeEmiRecipe ra && b instanceof VillagerTradeEmiRecipe rb) {
            return TradeEntryPostProcessor.entryComparator().compare(ra.getTradeEntry(), rb.getTradeEntry());
        }
        return 0;
    };

    public static final EmiRecipeCategory VILLAGER_TRADES_CATEGORY = new VillagerTradeCategory(
            VILLAGER_TRADES_CATEGORY_ID,
            EmiStack.of(Items.EMERALD),
            () -> Component.translatable("emi.category.emi_villager_trades.villager_trades"),
            TRADE_RECIPE_SORTER
    );

    public static final EmiRecipeCategory WANDERING_TRADER_CATEGORY = new VillagerTradeCategory(
            WANDERING_TRADER_CATEGORY_ID,
            EmiStack.of(Items.WANDERING_TRADER_SPAWN_EGG),
            () -> Component.translatable("emi.category.emi_villager_trades.wandering_trader"),
            TRADE_RECIPE_SORTER
    );

    @Override
    public void register(EmiRegistry registry) {
        boolean showVillager = ModConfig.CLIENT.showVillagerTrades.get();
        boolean showWanderer = ModConfig.CLIENT.showWanderingTraderTrades.get();
        if (!showVillager && !showWanderer) {
            return;
        }

        TradeSnapshot snapshot = resolveTradeSnapshot();
        if (snapshot.isEmpty()) {
            EmiVillagerTradesMod.LOGGER.debug("No villager trades available during EMI registration.");
            return;
        }

        List<TradeEntry> entries = TradeEntryPostProcessor.process(
                snapshot,
                showVillager,
                showWanderer,
                ModConfig.CLIENT.expandEnchantedBooks.get(),
                ModConfig.CLIENT.expandTippedArrows.get()
        );
        if (entries.isEmpty()) {
            return;
        }

        boolean separateCategories = ModConfig.CLIENT.separateCategoryPerProfession.get();
        boolean hasVillagerEntries = entries.stream().anyMatch(e -> !e.wanderingTrader());
        boolean hasWandererEntries = entries.stream().anyMatch(TradeEntry::wanderingTrader);

        Map<ResourceLocation, EmiRecipeCategory> professionCategories = new LinkedHashMap<>();
        Map<ResourceLocation, EmiIngredient> professionCatalysts = new LinkedHashMap<>();
        EmiIngredient wandererCatalyst = EmiStack.of(Items.WANDERING_TRADER_SPAWN_EGG);

        if (hasVillagerEntries && !separateCategories) {
            registry.addCategory(VILLAGER_TRADES_CATEGORY);
            // Only bind the villager spawn egg at the combined-category level.
            // Individual job-site blocks are attached as per-recipe catalysts so pressing
            // "Uses" (U) on a workstation block only shows trades for that workstation's profession.
            registry.addWorkstation(VILLAGER_TRADES_CATEGORY, EmiStack.of(Items.VILLAGER_SPAWN_EGG));
        }

        if (hasWandererEntries) {
            registry.addCategory(WANDERING_TRADER_CATEGORY);
            registry.addWorkstation(WANDERING_TRADER_CATEGORY, wandererCatalyst);
        }

        int index = 0;
        for (TradeEntry entry : entries) {
            EmiRecipeCategory targetCategory;
            EmiIngredient catalyst;
            if (entry.wanderingTrader()) {
                targetCategory = WANDERING_TRADER_CATEGORY;
                catalyst = wandererCatalyst;
            } else {
                catalyst = professionCatalysts.computeIfAbsent(entry.professionId(), EmiVillagerTradesPlugin::buildProfessionCatalyst);
                if (separateCategories) {
                    targetCategory = professionCategories.computeIfAbsent(entry.professionId(), profId -> {
                        EmiRecipeCategory cat = createProfessionCategory(profId);
                        registry.addCategory(cat);
                        registerProfessionWorkstations(registry, cat, profId);
                        return cat;
                    });
                } else {
                    targetCategory = VILLAGER_TRADES_CATEGORY;
                }
            }

            ResourceLocation recipeId = buildRecipeId(entry, index++);
            registry.addRecipe(new VillagerTradeEmiRecipe(targetCategory, recipeId, entry, catalyst));
        }

        EmiVillagerTradesMod.LOGGER.info("Registered {} villager/wandering trader trades into EMI.", entries.size());
    }

    private static TradeSnapshot resolveTradeSnapshot() {
        TradeSnapshot synced = ClientTradeCache.getSyncedSnapshot();
        if (synced != null && !synced.isEmpty()) {
            ClientTradeCache.markRegisteredSyncedSnapshot();
            return synced;
        }

        // Client fallback when connected to a vanilla/unmodded server or before sync arrives
        ClientTradeCache.markRegisteredClientFallback();
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return TradeSnapshot.EMPTY;
        }
        RegistryAccess registryAccess = level.registryAccess();
        int attempts = ModConfig.COMMON.customListingSampleAttempts.get();
        long slowThresholdMs = ModConfig.COMMON.customListingSlowThresholdMs.get();
        long totalBudgetMs = ModConfig.COMMON.customListingTotalBudgetMs.get();
        return VillagerTradeExtractor.extract(level, registryAccess, attempts, slowThresholdMs, totalBudgetMs);
    }

    private static EmiIngredient buildProfessionCatalyst(ResourceLocation professionId) {
        List<ItemStack> workstations = ProfessionWorkstationResolver.getWorkstationStacks(professionId);
        if (workstations.isEmpty()) {
            return EmiStack.of(ProfessionWorkstationResolver.getPrimaryIcon(professionId, false));
        }
        if (workstations.size() == 1) {
            return EmiStack.of(workstations.getFirst());
        }
        return EmiIngredient.of(workstations.stream().map(EmiStack::of).toList());
    }

    private static EmiRecipeCategory createProfessionCategory(ResourceLocation professionId) {
        String safePath = "profession/" + sanitizePath(professionId.getNamespace()) + "_" + sanitizePath(professionId.getPath());
        ResourceLocation categoryId = EmiVillagerTradesMod.id(safePath);
        ItemStack iconStack = ProfessionWorkstationResolver.getPrimaryIcon(professionId, false);
        return new VillagerTradeCategory(
                categoryId,
                EmiStack.of(iconStack),
                () -> TradeDisplayFormatter.getProfessionName(professionId, false),
                TRADE_RECIPE_SORTER
        );
    }

    private static void registerProfessionWorkstations(
            EmiRegistry registry,
            EmiRecipeCategory category,
            ResourceLocation professionId
    ) {
        List<ItemStack> workstations = ProfessionWorkstationResolver.getWorkstationStacks(professionId);
        for (ItemStack workstation : workstations) {
            registry.addWorkstation(category, EmiStack.of(workstation));
        }
    }

    private static ResourceLocation buildRecipeId(TradeEntry entry, int index) {
        String kind = entry.wanderingTrader() ? "wanderer" : "villager";
        String prof = sanitizePath(entry.professionId().getNamespace()) + "_" + sanitizePath(entry.professionId().getPath());
        String biomeSuffix = entry.villagerTypeId()
                .map(id -> "/" + sanitizePath(id.getPath()))
                .orElse("");
        return EmiVillagerTradesMod.id("/" + kind + "/" + prof + "/lv" + entry.level() + biomeSuffix + "/" + index);
    }

    private static String sanitizePath(String raw) {
        StringBuilder sb = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = Character.toLowerCase(raw.charAt(i));
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.toString();
    }
}
