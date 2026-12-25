package com.duck.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Set how likely each prize is: left-click +1, right-click -1, hold Shift for 10. */
public class CrateChanceMenu extends AbstractContainerMenu {
    private static final int ITEMS = 45;
    private static final int BACK = 49;

    private final Crate crate;
    private final SimpleContainer box = new SimpleContainer(54);

    public CrateChanceMenu(int containerId, Inventory inv, Crate crate) {
        super(MenuType.GENERIC_9x6, containerId);
        this.crate = crate;
        for (int i = 0; i < 54; i++) addSlot(new Gui.LockedSlot(box, i));
        Gui.addPlayerSlots(this, inv, this::addSlot);
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < ITEMS; i++) {
            box.setItem(i, i < crate.items.size() ? Gui.chanceDisplay(crate, crate.items.get(i), true) : ItemStack.EMPTY);
        }
        for (int i = ITEMS; i < 54; i++) box.setItem(i, Gui.pane());
        box.setItem(BACK, Gui.named(Items.BARRIER, "Back to crate", ChatFormatting.RED,
                "Chances are saved automatically."));
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (slotId >= 0 && slotId < 54) {
            if (slotId == BACK && player instanceof ServerPlayer sp) {
                sp.openMenu(new SimpleMenuProvider((cid, inv, p) -> new CrateEditMenu(cid, inv, crate),
                        Component.literal("Crate: " + crate.id)));
            } else if (slotId < ITEMS && slotId < crate.items.size()) {
                int step = player.isShiftKeyDown() ? 10 : 1;
                ItemStack st = crate.items.get(slotId);
                int w = Crate.getWeight(st) + (button == 0 ? step : -step);
                Crate.setWeight(st, Math.max(1, Math.min(100000, w)));
                refresh();
            }
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        DuckStorage.save();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
