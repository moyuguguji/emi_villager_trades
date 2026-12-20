package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(VillagerTrades.EmeraldsForVillagerTypeItem.class)
public interface EmeraldsForVillagerTypeItemAccessor {
    @Accessor("trades")
    Map<VillagerType, Item> evt$getTrades();

    @Accessor("cost")
    int evt$getCost();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();
}
