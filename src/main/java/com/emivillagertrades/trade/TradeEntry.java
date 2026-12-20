package com.emivillagertrades.trade;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record TradeEntry(
        ResourceLocation professionId,
        boolean wanderingTrader,
        int level,
        Optional<ResourceLocation> villagerTypeId,
        List<ItemStack> costAOptions,
        int costAMinCount,
        int costAMaxCount,
        List<ItemStack> costBOptions,
        List<ItemStack> resultOptions,
        int maxUses,
        int villagerXp,
        float priceMultiplier,
        TradeSpecialKind specialKind,
        String extraNote
) {
    public TradeEntry {
        Objects.requireNonNull(professionId, "professionId");
        villagerTypeId = villagerTypeId == null ? Optional.empty() : villagerTypeId;
        costAOptions = copyNonEmpty(costAOptions);
        costBOptions = copyNonEmpty(costBOptions);
        resultOptions = copyNonEmpty(resultOptions);
        costAMinCount = Math.max(1, costAMinCount);
        costAMaxCount = Math.max(costAMinCount, costAMaxCount);
        maxUses = Math.max(1, maxUses);
        villagerXp = Math.max(0, villagerXp);
        specialKind = specialKind == null ? TradeSpecialKind.NORMAL : specialKind;
        extraNote = extraNote == null ? "" : extraNote;
    }

    public boolean isValid() {
        return !costAOptions.isEmpty() && !resultOptions.isEmpty();
    }

    public boolean hasVariableCostA() {
        return costAMaxCount > costAMinCount;
    }

    public PriceRange costARange() {
        return new PriceRange(costAMinCount, costAMaxCount);
    }

    private static List<ItemStack> copyNonEmpty(@Nullable List<ItemStack> stacks) {
        if (stacks == null || stacks.isEmpty()) {
            return List.of();
        }
        List<ItemStack> copy = new ArrayList<>(stacks.size());
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty()) {
                copy.add(stack.copy());
            }
        }
        return List.copyOf(copy);
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, TradeEntry> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TradeEntry decode(RegistryFriendlyByteBuf buf) {
            ResourceLocation professionId = buf.readResourceLocation();
            boolean wanderingTrader = buf.readBoolean();
            int level = buf.readVarInt();
            Optional<ResourceLocation> villagerTypeId = buf.readOptional(FriendlyByteBuf::readResourceLocation);
            List<ItemStack> costA = readStackList(buf);
            int costAMin = buf.readVarInt();
            int costAMax = buf.readVarInt();
            List<ItemStack> costB = readStackList(buf);
            List<ItemStack> result = readStackList(buf);
            int maxUses = buf.readVarInt();
            int villagerXp = buf.readVarInt();
            float priceMultiplier = buf.readFloat();
            TradeSpecialKind specialKind = TradeSpecialKind.byOrdinal(buf.readVarInt());
            String extraNote = buf.readUtf(512);
            return new TradeEntry(
                    professionId,
                    wanderingTrader,
                    level,
                    villagerTypeId,
                    costA,
                    costAMin,
                    costAMax,
                    costB,
                    result,
                    maxUses,
                    villagerXp,
                    priceMultiplier,
                    specialKind,
                    extraNote
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TradeEntry entry) {
            buf.writeResourceLocation(entry.professionId());
            buf.writeBoolean(entry.wanderingTrader());
            buf.writeVarInt(entry.level());
            buf.writeOptional(entry.villagerTypeId(), FriendlyByteBuf::writeResourceLocation);
            writeStackList(buf, entry.costAOptions());
            buf.writeVarInt(entry.costAMinCount());
            buf.writeVarInt(entry.costAMaxCount());
            writeStackList(buf, entry.costBOptions());
            writeStackList(buf, entry.resultOptions());
            buf.writeVarInt(entry.maxUses());
            buf.writeVarInt(entry.villagerXp());
            buf.writeFloat(entry.priceMultiplier());
            buf.writeVarInt(entry.specialKind().ordinal());
            buf.writeUtf(entry.extraNote(), 512);
        }

        private static List<ItemStack> readStackList(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            if (size <= 0) {
                return List.of();
            }
            List<ItemStack> list = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                if (!stack.isEmpty()) {
                    list.add(stack);
                }
            }
            return list;
        }

        private static void writeStackList(RegistryFriendlyByteBuf buf, List<ItemStack> stacks) {
            buf.writeVarInt(stacks.size());
            for (ItemStack stack : stacks) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
            }
        }
    };
}
