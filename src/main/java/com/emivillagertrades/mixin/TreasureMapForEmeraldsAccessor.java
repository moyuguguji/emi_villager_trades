package com.emivillagertrades.mixin;

import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(VillagerTrades.TreasureMapForEmeralds.class)
public interface TreasureMapForEmeraldsAccessor {
    @Accessor("emeraldCost")
    int evt$getEmeraldCost();

    @Accessor("destination")
    TagKey<Structure> evt$getDestination();

    @Accessor("displayName")
    String evt$getDisplayName();

    @Accessor("destinationType")
    Holder<MapDecorationType> evt$getDestinationType();

    @Accessor("maxUses")
    int evt$getMaxUses();

    @Accessor("villagerXp")
    int evt$getVillagerXp();
}
