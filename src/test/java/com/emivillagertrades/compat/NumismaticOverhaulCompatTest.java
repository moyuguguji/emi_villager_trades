package com.emivillagertrades.compat;

import com.emivillagertrades.trade.ExplorerMapBuilder;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NumismaticOverhaulCompatTest {

    @Test
    void vanillaStructureTagsResolveExpectedMapTranslationKeys() {
        assertEquals(
                "filled_map.monument",
                NumismaticOverhaulCompat.resolveVanillaMapNameKeyForTag(
                        ResourceLocation.withDefaultNamespace("on_ocean_explorer_maps"))
        );
        assertEquals(
                "filled_map.mansion",
                NumismaticOverhaulCompat.resolveVanillaMapNameKeyForTag(
                        ResourceLocation.withDefaultNamespace("on_woodland_explorer_maps"))
        );
        assertEquals(
                "filled_map.trial_chambers",
                NumismaticOverhaulCompat.resolveVanillaMapNameKeyForTag(
                        ResourceLocation.withDefaultNamespace("on_trial_chambers_maps"))
        );
        assertNull(NumismaticOverhaulCompat.resolveVanillaMapNameKeyForTag(
                ResourceLocation.fromNamespaceAndPath("custommod", "custom_dungeons")));
    }

    @Test
    void targetSummaryFormatsTargetsConciselyWithoutListingMemberIds() {
        var single = List.of(
                new NumismaticOverhaulCompat.StructureTargetSpec(ResourceLocation.withDefaultNamespace("end_city"), false)
        );
        assertEquals("minecraft:end_city", NumismaticOverhaulCompat.buildTargetSummary(single));

        var multi = List.of(
                new NumismaticOverhaulCompat.StructureTargetSpec(ResourceLocation.fromNamespaceAndPath("mod", "dungeons"), true),
                new NumismaticOverhaulCompat.StructureTargetSpec(ResourceLocation.withDefaultNamespace("end_city"), false)
        );
        assertEquals("#mod:dungeons, minecraft:end_city", NumismaticOverhaulCompat.buildTargetSummary(multi));
    }

    @Test
    void explorerMapBuilderAssignsDistinctColorsForKnownTags() {
        int ocean = ExplorerMapBuilder.colorForId(ResourceLocation.withDefaultNamespace("on_ocean_explorer_maps"));
        int mansion = ExplorerMapBuilder.colorForId(ResourceLocation.withDefaultNamespace("on_woodland_explorer_maps"));
        int trial = ExplorerMapBuilder.colorForId(ResourceLocation.withDefaultNamespace("on_trial_chambers_maps"));

        assertNotEquals(ocean, mansion);
        assertNotEquals(ocean, trial);
        assertNotEquals(mansion, trial);
    }
}
