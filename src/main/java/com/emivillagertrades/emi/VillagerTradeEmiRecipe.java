package com.emivillagertrades.emi;

import com.emivillagertrades.config.ModConfig;
import com.emivillagertrades.trade.ProfessionWorkstationResolver;
import com.emivillagertrades.trade.TradeEntry;
import com.emivillagertrades.trade.TradeSpecialKind;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.Comparison;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI recipe displaying a single villager or wandering trader trade offer with workstation,
 * profession/level header, inputs, arrow, output(s), max uses, XP, and rich hover tooltips.
 */
public final class VillagerTradeEmiRecipe implements EmiRecipe {
    public static final int DISPLAY_WIDTH = 152;
    public static final int DISPLAY_HEIGHT = 40;

    private final EmiRecipeCategory category;
    private final ResourceLocation id;
    private final TradeEntry entry;

    private final EmiIngredient catalystIngredient;
    private final EmiIngredient costAIngredient;
    private final EmiIngredient costBIngredient;
    private final EmiIngredient resultIngredient;

    private final List<EmiIngredient> inputs;
    private final List<EmiIngredient> catalysts;
    private final List<EmiStack> outputs;

    public VillagerTradeEmiRecipe(EmiRecipeCategory category, ResourceLocation id, TradeEntry entry) {
        this(category, id, entry, resolveDefaultCatalyst(entry));
    }

    public VillagerTradeEmiRecipe(
            EmiRecipeCategory category,
            ResourceLocation id,
            TradeEntry entry,
            EmiIngredient catalystIngredient
    ) {
        this.category = category;
        this.id = id;
        this.entry = entry;

        List<EmiStack> costAStacks = toEmiStacks(entry.costAOptions(), false);
        List<EmiStack> costBStacks = toEmiStacks(entry.costBOptions(), false);
        List<EmiStack> resultOutputStacks = toEmiStacks(entry.resultOptions(), false);
        List<EmiStack> resultDisplayStacks = entry.resultOptions().size() > 1
                ? toEmiStacks(entry.resultOptions(), true)
                : resultOutputStacks;

        this.costAIngredient = toIngredient(costAStacks);
        this.costBIngredient = costBStacks.isEmpty() ? EmiStack.EMPTY : toIngredient(costBStacks);
        this.resultIngredient = toIngredient(resultDisplayStacks);
        this.catalystIngredient = catalystIngredient;

        List<EmiIngredient> inputList = new ArrayList<>(2);
        if (!costAIngredient.isEmpty()) {
            inputList.add(costAIngredient);
        }
        if (!costBIngredient.isEmpty()) {
            inputList.add(costBIngredient);
        }
        this.inputs = List.copyOf(inputList);
        this.catalysts = List.of(this.catalystIngredient);
        this.outputs = List.copyOf(resultOutputStacks);
    }

    private static EmiIngredient resolveDefaultCatalyst(TradeEntry entry) {
        List<ItemStack> workstationStacks = entry.wanderingTrader()
                ? List.of(ProfessionWorkstationResolver.getPrimaryIcon(entry.professionId(), true))
                : ProfessionWorkstationResolver.getWorkstationStacks(entry.professionId());
        if (workstationStacks.isEmpty()) {
            workstationStacks = List.of(ProfessionWorkstationResolver.getPrimaryIcon(entry.professionId(), false));
        }
        return toIngredient(toEmiStacks(workstationStacks, false));
    }

    public TradeEntry getTradeEntry() {
        return entry;
    }

    @Override
    public EmiRecipeCategory getCategory() {
        return category;
    }

    @Override
    public @Nullable ResourceLocation getId() {
        return id;
    }

    @Override
    public List<EmiIngredient> getInputs() {
        return inputs;
    }

    @Override
    public List<EmiIngredient> getCatalysts() {
        return catalysts;
    }

    @Override
    public List<EmiStack> getOutputs() {
        return outputs;
    }

    @Override
    public int getDisplayWidth() {
        return DISPLAY_WIDTH;
    }

    @Override
    public int getDisplayHeight() {
        return DISPLAY_HEIGHT;
    }

    @Override
    public boolean supportsRecipeTree() {
        return false;
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        List<Component> detailTooltip = buildDetailTooltip();

        // 1. Header bar: Profession name · Level [Biome]
        Component header = buildHeaderComponent();
        widgets.addText(header, 2, 3, 0x3F3F3F, false);
        widgets.addTooltipText(detailTooltip, 0, 0, DISPLAY_WIDTH, 15);

        // 2. Workstation / Trader catalyst slot
        SlotWidget catalystSlot = widgets.addSlot(catalystIngredient, 2, 19).catalyst(true);
        catalystSlot.appendTooltip(Component.translatable(
                entry.wanderingTrader()
                        ? "emi_villager_trades.tooltip.trader_entity"
                        : "emi_villager_trades.tooltip.workstation",
                TradeDisplayFormatter.getProfessionName(entry.professionId(), entry.wanderingTrader())
        ).withStyle(ChatFormatting.GRAY));

        // 3. Cost A slot
        SlotWidget costASlot = widgets.addSlot(costAIngredient, 26, 19);
        if (entry.hasVariableCostA()) {
            costASlot.appendTooltip(Component.translatable(
                    "emi_villager_trades.tooltip.price_range",
                    entry.costARange().format()
            ).withStyle(ChatFormatting.GOLD));
        }

        // 4. Cost B slot (always rendered as a slot for vanilla merchant layout clarity)
        widgets.addSlot(costBIngredient, 46, 19);

        // 5. Arrow with full trade metadata tooltip
        widgets.addTexture(EmiTexture.EMPTY_ARROW, 68, 20);
        widgets.addTooltipText(detailTooltip, 66, 18, 28, 20);

        // 6. Output slot
        SlotWidget outputSlot = widgets.addSlot(resultIngredient, 96, 19).recipeContext(this);
        appendSpecialOutputTooltip(outputSlot);

        // 7. Compact right-side uses & XP badges
        if (ModConfig.CLIENT.showTradeXpAndUses.get()) {
            Component usesText = Component.translatable("emi_villager_trades.badge.uses", entry.maxUses());
            widgets.addText(usesText, 118, 19, 0x555555, false);

            Component xpText = Component.translatable("emi_villager_trades.badge.xp", entry.villagerXp());
            int xpColor = entry.villagerXp() > 0 ? 0x2E8B57 : 0x777777;
            widgets.addText(xpText, 118, 29, xpColor, false);

            widgets.addTooltipText(detailTooltip, 116, 18, DISPLAY_WIDTH - 116, 20);
        }
    }

    private Component buildHeaderComponent() {
        Component professionName = TradeDisplayFormatter.getProfessionName(entry.professionId(), entry.wanderingTrader());
        Component levelName = TradeDisplayFormatter.getLevelName(entry.level(), entry.wanderingTrader());
        int levelColor = TradeDisplayFormatter.getLevelColor(entry.level(), entry.wanderingTrader());

        MutableComponent header = Component.empty()
                .append(professionName.copy().withStyle(s -> s.withColor(0x3F3F3F)))
                .append(Component.literal(" · ").withStyle(s -> s.withColor(0x888888)))
                .append(levelName.copy().withStyle(s -> s.withColor(levelColor)));

        if (entry.villagerTypeId().isPresent()) {
            Component biomeName = TradeDisplayFormatter.getVillagerTypeName(entry.villagerTypeId().get());
            header.append(Component.literal(" [").withStyle(s -> s.withColor(0x777777)))
                    .append(biomeName.copy().withStyle(s -> s.withColor(0x2E7D6B)))
                    .append(Component.literal("]").withStyle(s -> s.withColor(0x777777)));
        }

        // Trim softly if the full header exceeds card width
        Font font = Minecraft.getInstance().font;
        int maxWidth = DISPLAY_WIDTH - 4;
        if (font != null && font.width(header) > maxWidth) {
            String trimmed = font.plainSubstrByWidth(header.getString(), maxWidth - font.width("...")) + "...";
            return Component.literal(trimmed).withStyle(s -> s.withColor(0x3F3F3F));
        }
        return header;
    }

    private List<Component> buildDetailTooltip() {
        List<Component> lines = new ArrayList<>();
        Component professionName = TradeDisplayFormatter.getProfessionName(entry.professionId(), entry.wanderingTrader());
        Component levelName = TradeDisplayFormatter.getLevelName(entry.level(), entry.wanderingTrader());

        lines.add(Component.translatable("emi_villager_trades.tooltip.profession", professionName)
                .withStyle(ChatFormatting.WHITE));

        if (entry.wanderingTrader()) {
            lines.add(Component.translatable("emi_villager_trades.tooltip.tier", levelName)
                    .withStyle(ChatFormatting.AQUA));
        } else {
            lines.add(Component.translatable("emi_villager_trades.tooltip.level", entry.level(), levelName)
                    .withStyle(ChatFormatting.YELLOW));
        }

        if (entry.villagerTypeId().isPresent()) {
            Component typeName = TradeDisplayFormatter.getVillagerTypeName(entry.villagerTypeId().get());
            lines.add(Component.translatable("emi_villager_trades.tooltip.biome", typeName)
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        if (entry.hasVariableCostA()) {
            lines.add(Component.translatable("emi_villager_trades.tooltip.price_range", entry.costARange().format())
                    .withStyle(ChatFormatting.GOLD));
        }

        lines.add(Component.translatable("emi_villager_trades.tooltip.max_uses", entry.maxUses())
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("emi_villager_trades.tooltip.villager_xp", entry.villagerXp())
                .withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("emi_villager_trades.tooltip.price_multiplier",
                        TradeDisplayFormatter.formatPriceMultiplier(entry.priceMultiplier()))
                .withStyle(ChatFormatting.DARK_GRAY));

        Component specialNote = buildSpecialNote();
        if (specialNote != null) {
            lines.add(specialNote);
        }

        return lines;
    }

    private void appendSpecialOutputTooltip(SlotWidget outputSlot) {
        Component specialNote = buildSpecialNote();
        if (specialNote != null) {
            outputSlot.appendTooltip(specialNote);
        }
    }

    @Nullable
    private Component buildSpecialNote() {
        return switch (entry.specialKind()) {
            case ENCHANTED_BOOK -> Component.translatable("emi_villager_trades.tooltip.special.enchanted_book")
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            case ENCHANTED_ITEM -> Component.translatable("emi_villager_trades.tooltip.special.enchanted_item")
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            case TIPPED_ARROW -> Component.translatable("emi_villager_trades.tooltip.special.tipped_arrow")
                    .withStyle(ChatFormatting.BLUE);
            case TREASURE_MAP -> entry.extraNote().isEmpty()
                    ? Component.translatable("emi_villager_trades.tooltip.special.treasure_map")
                    .withStyle(ChatFormatting.AQUA)
                    : Component.translatable("emi_villager_trades.tooltip.special.treasure_map_target", entry.extraNote())
                    .withStyle(ChatFormatting.AQUA);
            case DYED_ARMOR -> Component.translatable("emi_villager_trades.tooltip.special.dyed_armor")
                    .withStyle(ChatFormatting.LIGHT_PURPLE);
            case SUSPICIOUS_STEW -> Component.translatable("emi_villager_trades.tooltip.special.suspicious_stew")
                    .withStyle(ChatFormatting.GOLD);
            case DIMENSION_LOCKED -> entry.extraNote().isEmpty()
                    ? null
                    : Component.translatable("emi_villager_trades.tooltip.special.dimension", entry.extraNote())
                    .withStyle(ChatFormatting.DARK_PURPLE);
            case MODDED_CUSTOM -> Component.translatable("emi_villager_trades.tooltip.special.modded")
                    .withStyle(ChatFormatting.GRAY);
            case NORMAL -> null;
        };
    }

    private static List<EmiStack> toEmiStacks(List<ItemStack> stacks, boolean compareComponents) {
        List<EmiStack> result = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                EmiStack emiStack = EmiStack.of(stack);
                if (compareComponents) {
                    // Preserve distinct component variants (e.g. structure-tag maps, dyed armor)
                    // so EmiIngredient.of(...) builds a cycling ListEmiIngredient instead of
                    // collapsing same-Item stacks under EMI's default item-only comparison.
                    emiStack = emiStack.comparison(Comparison.compareComponents());
                }
                result.add(emiStack);
            }
        }
        return result;
    }

    private static EmiIngredient toIngredient(List<EmiStack> stacks) {
        if (stacks.isEmpty()) {
            return EmiStack.EMPTY;
        }
        if (stacks.size() == 1) {
            return stacks.getFirst();
        }
        return EmiIngredient.of(stacks);
    }
}
