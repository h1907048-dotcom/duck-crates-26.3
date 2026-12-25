package com.duck.crates;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** Read-only view of a crate's items (left-click a linked crate). */
public class CratePreviewMenu extends AbstractContainerMenu {
    public CratePreviewMenu(int containerId, Inventory inv, Crate crate) {
        super(MenuType.GENERIC_9x6, containerId);
        SimpleContainer box = new SimpleContainer(54);
        for (int i = 0; i < 54 && i < crate.items.size(); i++) box.setItem(i, Gui.chanceDisplay(crate, crate.items.get(i), false));
        for (int i = 0; i < 54; i++) addSlot(new Gui.LockedSlot(box, i));
        Gui.addPlayerSlots(this, inv, this::addSlot);
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (slotId >= 0 && slotId < 54) return;
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
