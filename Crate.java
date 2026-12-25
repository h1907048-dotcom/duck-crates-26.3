package com.duck.crates;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Crate {
    public static final int DEFAULT_WEIGHT = 10;
    private static final String WEIGHT_TAG = "duck_weight";

    public final String id;
    public boolean requiresKey = true;
    /** Possible prizes (any item, shulker kits included). Each stack carries its own chance weight. */
    public final List<ItemStack> items = new ArrayList<>();
    /** Linked blocks, as "dimension|x|y|z". */
    public final Set<String> links = new LinkedHashSet<>();

    public Crate(String id) {
        this.id = id;
    }

    public static String linkKey(Level level, BlockPos pos) {
        return level.dimension().identifier() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    // ---------- chances ----------
    public static int getWeight(ItemStack s) {
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return DEFAULT_WEIGHT;
        return Math.max(1, cd.copyTag().getIntOr(WEIGHT_TAG, DEFAULT_WEIGHT));
    }

    public static void setWeight(ItemStack s, int weight) {
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = cd == null ? new CompoundTag() : cd.copyTag();
        tag.putInt(WEIGHT_TAG, weight);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Removes the weight marker so the item handed to a player is a normal item. */
    public static ItemStack clean(ItemStack s) {
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return s;
        CompoundTag tag = cd.copyTag();
        tag.remove(WEIGHT_TAG);
        if (tag.isEmpty()) s.remove(DataComponents.CUSTOM_DATA);
        else s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    public int totalWeight() {
        int total = 0;
        for (ItemStack s : items) total += getWeight(s);
        return total;
    }

    /** Weighted random prize (a clean copy). */
    public ItemStack pick(RandomSource rnd) {
        int total = Math.max(1, totalWeight());
        int roll = rnd.nextInt(total);
        for (ItemStack s : items) {
            roll -= getWeight(s);
            if (roll < 0) return clean(s.copy());
        }
        return clean(items.get(items.size() - 1).copy());
    }
}
