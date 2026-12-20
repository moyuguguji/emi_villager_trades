package com.emivillagertrades.trade;

public enum TradeSpecialKind {
    NORMAL,
    ENCHANTED_BOOK,
    ENCHANTED_ITEM,
    TIPPED_ARROW,
    TREASURE_MAP,
    DYED_ARMOR,
    SUSPICIOUS_STEW,
    DIMENSION_LOCKED,
    MODDED_CUSTOM;

    public static TradeSpecialKind byOrdinal(int ordinal) {
        TradeSpecialKind[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            return NORMAL;
        }
        return values[ordinal];
    }
}
