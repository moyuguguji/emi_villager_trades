package com.emivillagertrades.trade;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PriceRangeTest {

    @Test
    void exactPriceRangeIsNotVariable() {
        PriceRange range = PriceRange.exact(12);
        assertEquals(12, range.min());
        assertEquals(12, range.max());
        assertFalse(range.isVariable());
        assertEquals("12", range.format());
    }

    @Test
    void enchantedBookPriceRangeFollowsVanillaFormula() {
        // Level 1 non-treasure: min = 2 + 3*1 = 5, max = 2 + (4 + 10) + 3 = 19
        PriceRange lvl1 = PriceRange.forEnchantedBook(1, 1, false);
        assertEquals(5, lvl1.min());
        assertEquals(19, lvl1.max());
        assertTrue(lvl1.isVariable());
        assertEquals("5-19", lvl1.format());

        // Level 1 treasure (double price): min = 10, max = 38
        PriceRange treasureLvl1 = PriceRange.forEnchantedBook(1, 1, true);
        assertEquals(10, treasureLvl1.min());
        assertEquals(38, treasureLvl1.max());

        // Level 1..5 non-treasure: min = 5, max = min(64, 2 + 54 + 15 = 71) -> 64
        PriceRange lvl1To5 = PriceRange.forEnchantedBook(1, 5, false);
        assertEquals(5, lvl1To5.min());
        assertEquals(64, lvl1To5.max());
    }

    @Test
    void enchantedItemPriceRangeClampsAtStackLimit() {
        PriceRange low = PriceRange.forEnchantedItem(10);
        assertEquals(15, low.min());
        assertEquals(29, low.max());

        PriceRange capped = PriceRange.forEnchantedItem(55);
        assertEquals(60, capped.min());
        assertEquals(64, capped.max());
    }
}
