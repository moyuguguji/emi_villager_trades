package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.EnchantedItemForEmeralds.class)
public interface EnchantedItemForEmeraldsAccessor {
    @Accessor("itemStack")
    ItemStack evt$getItemStack();

    @Accessor("baseEmeraldCost")
    int evt$getBaseEmeraldCost();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();

    @Accessor("priceMultiplier")
    float evt$getPriceMultiplier();
}
