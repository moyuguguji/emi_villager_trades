package com.emivillagertrades.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.providers.EnchantmentProvider;
import net.minecraft.world.item.trading.ItemCost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(VillagerTrades.ItemsAndEmeraldsToItems.class)
public interface ItemsAndEmeraldsToItemsAccessor {
    @Accessor("fromItem")
    ItemCost evt$getFromItem();

    @Accessor("emeraldCost")
    int evt$getEmeraldCost();

    @Accessor("toItem")
    ItemStack evt$getToItem();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();

    @Accessor("priceMultiplier")
    float evt$getPriceMultiplier();

    @Accessor("enchantmentProvider")
    Optional<ResourceKey<EnchantmentProvider>> evt$getEnchantmentProvider();
}
