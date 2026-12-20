package com.emivillagertrades.emi;

import com.emivillagertrades.trade.TradeSpecialKind;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TradeDisplayFormatterTest {

    @Test
    void toTitleCaseHandlesSnakeAndPathNames() {
        assertEquals("Toolsmith", TradeDisplayFormatter.toTitleCase("toolsmith"));
        assertEquals("Beekeeper Master", TradeDisplayFormatter.toTitleCase("beekeeper_master"));
        assertEquals("Ice Mage", TradeDisplayFormatter.toTitleCase("ice/mage"));
        assertEquals("", TradeDisplayFormatter.toTitleCase(""));
    }

    @Test
    void levelColorsMatchExpectedTiers() {
        assertEquals(TradeDisplayFormatter.COLOR_NOVICE, TradeDisplayFormatter.getLevelColor(1, false));
        assertEquals(TradeDisplayFormatter.COLOR_APPRENTICE, TradeDisplayFormatter.getLevelColor(2, false));
        assertEquals(TradeDisplayFormatter.COLOR_JOURNEYMAN, TradeDisplayFormatter.getLevelColor(3, false));
        assertEquals(TradeDisplayFormatter.COLOR_EXPERT, TradeDisplayFormatter.getLevelColor(4, false));
        assertEquals(TradeDisplayFormatter.COLOR_MASTER, TradeDisplayFormatter.getLevelColor(5, false));
        assertEquals(TradeDisplayFormatter.COLOR_WANDERER_COMMON, TradeDisplayFormatter.getLevelColor(1, true));
        assertEquals(TradeDisplayFormatter.COLOR_WANDERER_RARE, TradeDisplayFormatter.getLevelColor(2, true));
    }

    @Test
    void priceMultiplierFormatsWithTwoDecimals() {
        assertEquals("0.05", TradeDisplayFormatter.formatPriceMultiplier(0.05f));
        assertEquals("0.20", TradeDisplayFormatter.formatPriceMultiplier(0.2f));
    }

    @Test
    void specialKindFallbackHandlesOutOfBoundsOrdinals() {
        assertEquals(TradeSpecialKind.NORMAL, TradeSpecialKind.byOrdinal(-1));
        assertEquals(TradeSpecialKind.NORMAL, TradeSpecialKind.byOrdinal(999));
        assertEquals(TradeSpecialKind.TREASURE_MAP, TradeSpecialKind.byOrdinal(TradeSpecialKind.TREASURE_MAP.ordinal()));
    }
}
