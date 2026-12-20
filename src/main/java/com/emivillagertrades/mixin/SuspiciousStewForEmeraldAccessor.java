package com.emivillagertrades.mixin;

import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.SuspiciousStewForEmerald.class)
public interface SuspiciousStewForEmeraldAccessor {
    @Accessor("effects")
    SuspiciousStewEffects evt$getEffects();

    @Accessor("xp")
    int evt$getXp();

    @Accessor("priceMultiplier")
    float evt$getPriceMultiplier();
}
