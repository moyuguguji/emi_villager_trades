package com.emivillagertrades.trade;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves and caches workstation blocks/items associated with any vanilla or modded
 * {@link VillagerProfession} by inspecting matching {@link PoiType} holders.
 */
public final class ProfessionWorkstationResolver {
    private static final Map<ResourceLocation, List<Item>> WORKSTATION_ITEM_CACHE = new ConcurrentHashMap<>();

    private ProfessionWorkstationResolver() {}

    public static List<ItemStack> getWorkstationStacks(ResourceLocation professionId) {
        List<Item> cachedItems = WORKSTATION_ITEM_CACHE.computeIfAbsent(professionId, id -> {
            VillagerProfession profession = BuiltInRegistries.VILLAGER_PROFESSION.get(id);
            if (profession == null || profession == VillagerProfession.NONE || profession == VillagerProfession.NITWIT) {
                return List.of();
            }
            return resolveWorkstationItems(profession);
        });
        return toItemStacks(cachedItems);
    }

    public static List<ItemStack> getWorkstationStacks(VillagerProfession profession) {
        ResourceLocation id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession);
        if (id != null) {
            return getWorkstationStacks(id);
        }
        return toItemStacks(resolveWorkstationItems(profession));
    }

    public static ItemStack getPrimaryIcon(ResourceLocation professionId, boolean wanderingTrader) {
        if (wanderingTrader) {
            return new ItemStack(Items.WANDERING_TRADER_SPAWN_EGG);
        }
        List<ItemStack> workstations = getWorkstationStacks(professionId);
        if (!workstations.isEmpty()) {
            return workstations.getFirst();
        }
        return new ItemStack(Items.VILLAGER_SPAWN_EGG);
    }

    public static void clearCache() {
        WORKSTATION_ITEM_CACHE.clear();
    }

    private static List<Item> resolveWorkstationItems(VillagerProfession profession) {
        if (profession == VillagerProfession.NONE || profession == VillagerProfession.NITWIT) {
            return List.of();
        }
        Set<Item> items = new LinkedHashSet<>();
        for (Holder.Reference<PoiType> poiHolder : BuiltInRegistries.POINT_OF_INTEREST_TYPE.holders().toList()) {
            if (matchesProfession(profession, poiHolder)) {
                for (BlockState state : poiHolder.value().matchingStates()) {
                    Block block = state.getBlock();
                    Item item = block.asItem();
                    if (item != Items.AIR) {
                        items.add(item);
                    }
                }
            }
        }
        return items.isEmpty() ? List.of() : List.copyOf(items);
    }

    private static List<ItemStack> toItemStacks(List<Item> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        List<ItemStack> result = new ArrayList<>(items.size());
        for (Item item : items) {
            result.add(new ItemStack(item));
        }
        return result;
    }

    private static boolean matchesProfession(VillagerProfession profession, Holder<PoiType> poiHolder) {
        try {
            return profession.heldJobSite().test(poiHolder) || profession.acquirableJobSite().test(poiHolder);
        } catch (Exception ignored) {
            return false;
        }
    }
}
