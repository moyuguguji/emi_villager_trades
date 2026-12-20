package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.trading.ItemCost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.EmeraldForItems.class)
public interface EmeraldForItemsAccessor {
    @Accessor("itemStack")
    ItemCost evt$getItemCost();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();

    @Accessor("emeraldAmount")
    int evt$getEmeraldAmount();

    @Accessor("priceMultiplier")
    float evt$getPriceMultiplier();
}
