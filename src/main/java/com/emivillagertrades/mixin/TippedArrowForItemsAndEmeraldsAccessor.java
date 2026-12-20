package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.TippedArrowForItemsAndEmeralds.class)
public interface TippedArrowForItemsAndEmeraldsAccessor {
    @Accessor("toItem")
    ItemStack evt$getToItem();

    @Accessor("toCount")
    int evt$getToCount();

    @Accessor("emeraldCost")
    int evt$getEmeraldCost();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();

    @Accessor("fromItem")
    Item evt$getFromItem();

    @Accessor("fromCount")
    int evt$getFromCount();

    @Accessor("priceMultiplier")
    float evt$getPriceMultiplier();
}
