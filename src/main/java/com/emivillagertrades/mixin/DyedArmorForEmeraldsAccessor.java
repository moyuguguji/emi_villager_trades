package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.DyedArmorForEmeralds.class)
public interface DyedArmorForEmeraldsAccessor {
    @Accessor("item")
    Item evt$getItem();

    @Accessor("value")
    int evt$getValue();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();
}
