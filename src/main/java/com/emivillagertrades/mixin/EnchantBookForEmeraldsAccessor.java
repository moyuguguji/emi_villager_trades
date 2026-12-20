package com.emivillagertrades.mixin;

import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.EnchantBookForEmeralds.class)
public interface EnchantBookForEmeraldsAccessor {
    @Accessor("villagerXp")
    int evt$getVillagerXp();

    @Accessor("tradeableEnchantments")
    TagKey<Enchantment> evt$getTradeableEnchantments();

    @Accessor("minLevel")
    int evt$getMinLevel();

    @Accessor("maxLevel")
    int evt$getMaxLevel();
}
