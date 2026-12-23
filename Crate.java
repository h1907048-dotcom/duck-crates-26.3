package com.duck.crates;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Crate {
    public final String id;
    public boolean requiresKey = true;
    /** Each entry is a possible prize (any item, shulker kits included). Opening gives one at random. */
    public final List<ItemStack> items = new ArrayList<>();
    /** Linked blocks, as "dimension|x|y|z". */
    public final Set<String> links = new LinkedHashSet<>();

    public Crate(String id) {
        this.id = id;
    }

    public static String linkKey(Level level, BlockPos pos) {
        return level.dimension().identifier() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }
}
