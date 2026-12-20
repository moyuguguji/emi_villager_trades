package com.emivillagertrades.emi;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiRenderable;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.function.Supplier;

/**
 * Custom {@link EmiRecipeCategory} supporting dynamic localized category names
 * (especially useful for modded villager professions when per-profession tabs are enabled).
 */
public final class VillagerTradeCategory extends EmiRecipeCategory {
    private final Supplier<Component> nameSupplier;

    public VillagerTradeCategory(
            ResourceLocation id,
            EmiRenderable icon,
            Supplier<Component> nameSupplier,
            Comparator<EmiRecipe> sorter
    ) {
        super(id, icon, icon, sorter);
        this.nameSupplier = nameSupplier;
    }

    @Override
    public Component getName() {
        return nameSupplier.get();
    }
}
