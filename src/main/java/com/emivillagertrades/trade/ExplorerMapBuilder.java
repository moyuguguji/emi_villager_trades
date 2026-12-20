package com.emivillagertrades.trade;

import com.emivillagertrades.emi.TradeDisplayFormatter;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.StructureTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.MapItemColor;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Builds cycling explorer {@link Items#FILLED_MAP} preview stacks for structure tags
 * and explicit structure targets, with distinct localized titles, map colors, and lore.
 */
public final class ExplorerMapBuilder {
    public static final int MAX_CYCLING_MAPS = 64;

    private static final int[] FALLBACK_MAP_PALETTE = {
            0x3A7A70, // Ocean teal
            0x7A4E3B, // Terracotta brown
            0x4C7A3A, // Forest green
            0x6E4E8C, // Arcane purple
            0xB07D32, // Ochre gold
            0x3E668F, // Slate blue
            0x9C4444, // Crimson rust
            0x3A7A58, // Emerald pine
            0x876340, // Warm bronze
            0x516F85  // Steel blue
    };

    private static final Map<ResourceLocation, String> VANILLA_TAG_DISPLAY_NAMES = Map.ofEntries(
            Map.entry(StructureTags.ON_OCEAN_EXPLORER_MAPS.location(), "filled_map.monument"),
            Map.entry(StructureTags.ON_WOODLAND_EXPLORER_MAPS.location(), "filled_map.mansion"),
            Map.entry(StructureTags.ON_TRIAL_CHAMBERS_MAPS.location(), "filled_map.trial_chambers"),
            Map.entry(StructureTags.ON_JUNGLE_EXPLORER_MAPS.location(), "filled_map.jungle_temple"),
            Map.entry(StructureTags.ON_SWAMP_EXPLORER_MAPS.location(), "filled_map.swamp_hut"),
            Map.entry(StructureTags.ON_DESERT_VILLAGE_MAPS.location(), "filled_map.village_desert"),
            Map.entry(StructureTags.ON_PLAINS_VILLAGE_MAPS.location(), "filled_map.village_plains"),
            Map.entry(StructureTags.ON_SAVANNA_VILLAGE_MAPS.location(), "filled_map.village_savanna"),
            Map.entry(StructureTags.ON_SNOWY_VILLAGE_MAPS.location(), "filled_map.village_snowy"),
            Map.entry(StructureTags.ON_TAIGA_VILLAGE_MAPS.location(), "filled_map.village_taiga"),
            Map.entry(StructureTags.ON_TREASURE_MAPS.location(), "filled_map.buried_treasure")
    );

    private static final Map<ResourceLocation, Integer> VANILLA_TAG_COLORS = Map.ofEntries(
            Map.entry(StructureTags.ON_OCEAN_EXPLORER_MAPS.location(), 0x3A7A70),
            Map.entry(StructureTags.ON_WOODLAND_EXPLORER_MAPS.location(), 0x523E2A),
            Map.entry(StructureTags.ON_TRIAL_CHAMBERS_MAPS.location(), 0xA05A3B),
            Map.entry(StructureTags.ON_JUNGLE_EXPLORER_MAPS.location(), 0x3B7A3B),
            Map.entry(StructureTags.ON_SWAMP_EXPLORER_MAPS.location(), 0x4F6339),
            Map.entry(StructureTags.ON_DESERT_VILLAGE_MAPS.location(), 0xC7A652),
            Map.entry(StructureTags.ON_PLAINS_VILLAGE_MAPS.location(), 0x6D9B45),
            Map.entry(StructureTags.ON_SAVANNA_VILLAGE_MAPS.location(), 0x9E7B3B),
            Map.entry(StructureTags.ON_SNOWY_VILLAGE_MAPS.location(), 0x8CBED6),
            Map.entry(StructureTags.ON_TAIGA_VILLAGE_MAPS.location(), 0x3D6652),
            Map.entry(StructureTags.ON_TREASURE_MAPS.location(), 0xB53A3A)
    );

    private ExplorerMapBuilder() {}

    @Nullable
    public static String resolveVanillaMapNameKeyForTag(ResourceLocation tagId) {
        return VANILLA_TAG_DISPLAY_NAMES.get(tagId);
    }

    public static int colorForId(ResourceLocation id) {
        Integer known = VANILLA_TAG_COLORS.get(id);
        if (known != null) {
            return known;
        }
        int idx = Math.floorMod(id.toString().hashCode(), FALLBACK_MAP_PALETTE.length);
        return FALLBACK_MAP_PALETTE[idx];
    }

    /**
     * Builds cycling explorer map stacks for a vanilla {@link TagKey} of structures.
     */
    public static List<ItemStack> buildMapsForStructureTag(
            @Nullable TagKey<Structure> destinationTag,
            @Nullable String explicitDisplayName,
            RegistryAccess registryAccess
    ) {
        if (destinationTag == null) {
            return List.of(createFallbackMap(explicitDisplayName, null, false));
        }

        List<Holder<Structure>> holders = new ArrayList<>();
        Optional<Registry<Structure>> registryOpt = registryAccess.registry(net.minecraft.core.registries.Registries.STRUCTURE);
        if (registryOpt.isPresent()) {
            registryOpt.get().getTag(destinationTag).ifPresent(named -> named.forEach(holders::add));
        }

        if (holders.isEmpty()) {
            return List.of(createFallbackMap(explicitDisplayName, destinationTag.location(), true));
        }

        return buildCyclingMapsFromHolders(holders, explicitDisplayName);
    }

    /**
     * Builds one preview {@link Items#FILLED_MAP} per resolved structure holder so EMI cycles
     * smoothly across every structure inside a tag or multi-structure target.
     */
    public static List<ItemStack> buildCyclingMapsFromHolders(
            List<Holder<Structure>> holders,
            @Nullable String explicitDisplayName
    ) {
        List<Holder<Structure>> sorted = new ArrayList<>(holders);
        sorted.sort(Comparator.comparing(h -> h.unwrapKey().map(k -> k.location().toString()).orElse("")));

        int limit = Math.min(sorted.size(), MAX_CYCLING_MAPS);
        boolean multiple = limit > 1;
        List<ItemStack> maps = new ArrayList<>(limit);

        for (int i = 0; i < limit; i++) {
            Holder<Structure> holder = sorted.get(i);
            ResourceLocation structId = holder.unwrapKey().map(k -> k.location()).orElse(null);

            Component name = resolveNameForHolder(holder, structId, explicitDisplayName, multiple);
            int color = resolveColorForHolder(holder, structId);

            ItemStack stack = new ItemStack(Items.FILLED_MAP, 1);
            stack.set(DataComponents.ITEM_NAME, name);
            stack.set(DataComponents.MAP_COLOR, new MapItemColor(color));

            if (structId != null) {
                Component structureLine = Component.translatable(
                        "emi_villager_trades.tooltip.map_structure",
                        formatStructureDisplayName(structId)
                ).withStyle(style -> style.withColor(ChatFormatting.GRAY).withItalic(false));
                stack.set(DataComponents.LORE, new ItemLore(List.of(structureLine)));
            }
            maps.add(stack);
        }

        return maps;
    }

    public static ItemStack createFallbackMap(
            @Nullable String explicitDisplayName,
            @Nullable ResourceLocation targetId,
            boolean isTag
    ) {
        ItemStack stack = new ItemStack(Items.FILLED_MAP, 1);
        Component name;
        if (explicitDisplayName != null && !explicitDisplayName.isEmpty()) {
            name = Component.translatable(explicitDisplayName);
        } else if (targetId != null && isTag && VANILLA_TAG_DISPLAY_NAMES.containsKey(targetId)) {
            name = Component.translatable(VANILLA_TAG_DISPLAY_NAMES.get(targetId));
        } else if (targetId != null) {
            String key = "filled_map." + targetId.getPath().toLowerCase(Locale.ROOT);
            name = Component.translatableWithFallback(key, TradeDisplayFormatter.toTitleCase(targetId.getPath()) + " Map");
        } else {
            name = Component.translatable("filled_map.unknown");
        }

        stack.set(DataComponents.ITEM_NAME, name);
        if (targetId != null) {
            stack.set(DataComponents.MAP_COLOR, new MapItemColor(colorForId(targetId)));
        }
        return stack;
    }

    private static Component resolveNameForHolder(
            Holder<Structure> holder,
            @Nullable ResourceLocation structId,
            @Nullable String explicitDisplayName,
            boolean multiple
    ) {
        // When only a single structure is represented and an explicit display name is provided, honor it directly.
        if (!multiple && explicitDisplayName != null && !explicitDisplayName.isEmpty()) {
            return Component.translatable(explicitDisplayName);
        }

        String vanillaKey = detectVanillaMapNameKey(holder);
        if (vanillaKey != null) {
            return Component.translatable(vanillaKey);
        }

        if (structId != null) {
            String key = "filled_map." + structId.getPath().toLowerCase(Locale.ROOT);
            return Component.translatableWithFallback(key, TradeDisplayFormatter.toTitleCase(structId.getPath()) + " Map");
        }

        if (explicitDisplayName != null && !explicitDisplayName.isEmpty()) {
            return Component.translatable(explicitDisplayName);
        }
        return Component.translatable("filled_map.unknown");
    }

    private static int resolveColorForHolder(Holder<Structure> holder, @Nullable ResourceLocation structId) {
        if (holder.is(StructureTags.ON_OCEAN_EXPLORER_MAPS)) return 0x3A7A70;
        if (holder.is(StructureTags.ON_WOODLAND_EXPLORER_MAPS)) return 0x523E2A;
        if (holder.is(StructureTags.ON_TRIAL_CHAMBERS_MAPS)) return 0xA05A3B;
        if (holder.is(StructureTags.ON_JUNGLE_EXPLORER_MAPS)) return 0x3B7A3B;
        if (holder.is(StructureTags.ON_SWAMP_EXPLORER_MAPS)) return 0x4F6339;
        if (holder.is(StructureTags.ON_DESERT_VILLAGE_MAPS)) return 0xC7A652;
        if (holder.is(StructureTags.ON_PLAINS_VILLAGE_MAPS)) return 0x6D9B45;
        if (holder.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS)) return 0x9E7B3B;
        if (holder.is(StructureTags.ON_SNOWY_VILLAGE_MAPS)) return 0x8CBED6;
        if (holder.is(StructureTags.ON_TAIGA_VILLAGE_MAPS)) return 0x3D6652;
        if (holder.is(StructureTags.ON_TREASURE_MAPS)) return 0xB53A3A;
        return structId != null ? colorForId(structId) : FALLBACK_MAP_PALETTE[0];
    }

    @Nullable
    public static String detectVanillaMapNameKey(Holder<Structure> feature) {
        if (feature.is(StructureTags.ON_OCEAN_EXPLORER_MAPS)) return "filled_map.monument";
        if (feature.is(StructureTags.ON_WOODLAND_EXPLORER_MAPS)) return "filled_map.mansion";
        if (feature.is(StructureTags.ON_TRIAL_CHAMBERS_MAPS)) return "filled_map.trial_chambers";
        if (feature.is(StructureTags.ON_JUNGLE_EXPLORER_MAPS)) return "filled_map.jungle_temple";
        if (feature.is(StructureTags.ON_SWAMP_EXPLORER_MAPS)) return "filled_map.swamp_hut";
        if (feature.is(StructureTags.ON_DESERT_VILLAGE_MAPS)) return "filled_map.village_desert";
        if (feature.is(StructureTags.ON_PLAINS_VILLAGE_MAPS)) return "filled_map.village_plains";
        if (feature.is(StructureTags.ON_SAVANNA_VILLAGE_MAPS)) return "filled_map.village_savanna";
        if (feature.is(StructureTags.ON_SNOWY_VILLAGE_MAPS)) return "filled_map.village_snowy";
        if (feature.is(StructureTags.ON_TAIGA_VILLAGE_MAPS)) return "filled_map.village_taiga";
        if (feature.is(StructureTags.ON_TREASURE_MAPS)) return "filled_map.buried_treasure";
        return null;
    }

    public static Component formatStructureDisplayName(ResourceLocation structId) {
        String structureLangKey = "structure." + structId.getNamespace() + "." + structId.getPath();
        return Component.translatableWithFallback(structureLangKey, TradeDisplayFormatter.toTitleCase(structId.getPath()));
    }
}
