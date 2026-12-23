package com.duck.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;

public final class Gui {
    private Gui() {}

    public static ItemStack named(Item item, String name, ChatFormatting color, String... lore) {
        ItemStack s = new ItemStack(item, 1);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name).setStyle(Style.EMPTY.withColor(color).withItalic(false)));
        if (lore.length > 0) {
            List<Component> l = new ArrayList<>();
            for (String line : lore) l.add(Component.literal(line).setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(false)));
            s.set(DataComponents.LORE, new ItemLore(l));
        }
        return s;
    }

    public static ItemStack pane() {
        return named(Items.GRAY_STAINED_GLASS_PANE, " ", ChatFormatting.GRAY);
    }

    /** Adds the 27 player-inventory + 9 hotbar slots in the same order the client's chest menu expects. */
    public static void addPlayerSlots(AbstractContainerMenu menu, Inventory inv, java.util.function.Consumer<Slot> adder) {
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                adder.accept(new Slot(inv, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++)
            adder.accept(new Slot(inv, col, 8 + col * 18, 142));
    }

    /** A slot nobody can put things into or take things out of (buttons and decoration). */
    public static class LockedSlot extends Slot {
        public LockedSlot(Container c, int i) {
            super(c, i, 0, 0);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(net.minecraft.world.entity.player.Player player) {
            return false;
        }
    }

}
