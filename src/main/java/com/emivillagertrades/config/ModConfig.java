package com.emivillagertrades.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ModConfig {
    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    public static final ModConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();

        ModConfigSpec.Builder commonBuilder = new ModConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();
    }

    private ModConfig() {}

    public static final class Client {
        public final ModConfigSpec.BooleanValue showVillagerTrades;
        public final ModConfigSpec.BooleanValue showWanderingTraderTrades;
        public final ModConfigSpec.BooleanValue separateCategoryPerProfession;
        public final ModConfigSpec.BooleanValue showTradeXpAndUses;
        public final ModConfigSpec.BooleanValue expandEnchantedBooks;
        public final ModConfigSpec.BooleanValue expandTippedArrows;

        Client(ModConfigSpec.Builder builder) {
            builder.push("display");

            showVillagerTrades = builder
                    .comment("Whether to register villager trades in EMI.")
                    .define("showVillagerTrades", true);

            showWanderingTraderTrades = builder
                    .comment("Whether to register wandering trader trades in EMI.")
                    .define("showWanderingTraderTrades", true);

            separateCategoryPerProfession = builder
                    .comment("If true, creates a separate EMI recipe category tab for each villager profession instead of a single combined Villager Trades category.")
                    .define("separateCategoryPerProfession", false);

            showTradeXpAndUses = builder
                    .comment("Whether to display trade max uses and villager XP badges on the recipe card.")
                    .define("showTradeXpAndUses", true);

            expandEnchantedBooks = builder
                    .comment("If true, expands librarian enchanted book trades into one entry per enchantment so players can search specific enchantments easily.")
                    .define("expandEnchantedBooks", true);

            expandTippedArrows = builder
                    .comment("If true, expands fletcher tipped arrow trades into one entry per brewable potion instead of cycling them in one slot.")
                    .define("expandTippedArrows", false);

            builder.pop();
        }
    }

    public static final class Common {
        public final ModConfigSpec.BooleanValue syncTradesToClients;
        public final ModConfigSpec.IntValue customListingSampleAttempts;
        public final ModConfigSpec.IntValue customListingSlowThresholdMs;
        public final ModConfigSpec.IntValue customListingTotalBudgetMs;

        Common(ModConfigSpec.Builder builder) {
            builder.push("sync");

            syncTradesToClients = builder
                    .comment("Whether the server extracts and syncs villager/wandering trader trades to clients that have this mod installed.")
                    .define("syncTradesToClients", true);

            customListingSampleAttempts = builder
                    .comment("Number of sample attempts when extracting unknown modded ItemListing implementations.")
                    .defineInRange("customListingSampleAttempts", 3, 1, 16);

            customListingSlowThresholdMs = builder
                    .comment("If a single unknown modded ItemListing.getOffer() call takes longer than this threshold (ms), it is marked slow and will not be repeatedly sampled or biome-probed.")
                    .defineInRange("customListingSlowThresholdMs", 50, 5, 5000);

            customListingTotalBudgetMs = builder
                    .comment("Maximum cumulative time budget (ms) spent simulating unknown modded ItemListings during a single extraction pass. Set to 0 to disable the cap.")
                    .defineInRange("customListingTotalBudgetMs", 1500, 0, 30000);

            builder.pop();
        }
    }
}
