package com.duck.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** /duck keys create : put the key's item in the left slot, click the chest to cycle crates, click the emerald to create. */
public class KeyCreateMenu extends AbstractContainerMenu {
    private static final int ITEM = 11;
    private static final int CRATE = 15;
    private static final int CONFIRM = 22;

    private final String keyId;
    private final List<String> crateIds = new ArrayList<>(DuckStorage.crates.keySet());
    private final SimpleContainer box = new SimpleContainer(27);
    private int selected = 0;

    public KeyCreateMenu(int containerId, Inventory inv, String keyId) {
        super(MenuType.GENERIC_9x3, containerId);
        this.keyId = keyId;
        for (int i = 0; i < 27; i++) addSlot(i == ITEM ? new Slot(box, i, 0, 0) : new Gui.LockedSlot(box, i));
        Gui.addPlayerSlots(this, inv, this::addSlot);
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < 27; i++) if (i != ITEM) box.setItem(i, Gui.pane());
        box.setItem(4, Gui.named(Items.BOOK, "Create key '" + keyId + "'", ChatFormatting.YELLOW,
                "Left: put the item the key will be.", "Chest: pick which crate it opens.", "Emerald: create the key."));
        String crate = crateIds.get(selected);
        box.setItem(CRATE, Gui.named(Items.CHEST, "Crate: " + crate, ChatFormatting.GOLD,
                "Click to cycle (" + (selected + 1) + "/" + crateIds.size() + ")"));
        box.setItem(CONFIRM, Gui.named(Items.EMERALD, "Create key", ChatFormatting.GREEN));
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (slotId >= 0 && slotId < 27 && slotId != ITEM) {
            if (slotId == CRATE) {
                selected = (selected + 1) % crateIds.size();
                refresh();
            } else if (slotId == CONFIRM && player instanceof ServerPlayer sp) {
                ItemStack it = box.getItem(ITEM);
                if (it.isEmpty()) {
                    Keys.msg(sp, "Put an item in the left slot first - that's what the key will look like.", ChatFormatting.RED);
                    return;
                }
                String crate = crateIds.get(selected);
                if (!DuckStorage.crates.containsKey(crate)) {
                    Keys.msg(sp, "That crate no longer exists.", ChatFormatting.RED);
                    return;
                }
                DuckStorage.keys.put(keyId, new KeyDef(keyId, crate, it.getItem(), crate + " Key"));
                DuckStorage.save();
                sp.closeContainer(); // removed() hands the placed item back
                Keys.msg(sp, "Created key '" + keyId + "' for crate '" + crate + "'. Give it with /duck keys give " + keyId, ChatFormatting.GREEN);
            }
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 27) return ItemStack.EMPTY;
        Slot s = slots.get(index);
        if (s == null || !s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem();
        ItemStack copy = st.copy();
        if (!moveItemStackTo(st, ITEM, ITEM + 1, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY);
        else s.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        ItemStack s = box.getItem(ITEM);
        if (!s.isEmpty() && player instanceof ServerPlayer sp) {
            Keys.give(sp, s.copy());
            box.setItem(ITEM, ItemStack.EMPTY);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
