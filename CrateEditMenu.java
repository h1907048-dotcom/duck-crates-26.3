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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** /duck crates create|edit : 5 rows of prize slots + a control row (key toggle, link paper). */
public class CrateEditMenu extends AbstractContainerMenu {
    public static final int CONTENT = 45;
    public static final int TOGGLE = 48;
    public static final int LINK = 50;
    public static final int CHANCES = 52;

    private final Crate crate;
    private final SimpleContainer box = new SimpleContainer(54);

    public CrateEditMenu(int containerId, Inventory inv, Crate crate) {
        super(MenuType.GENERIC_9x6, containerId);
        this.crate = crate;
        for (int i = 0; i < CONTENT && i < crate.items.size(); i++) box.setItem(i, crate.items.get(i).copy());
        for (int i = 0; i < 54; i++) addSlot(i < CONTENT ? new Slot(box, i, 0, 0) : new Gui.LockedSlot(box, i));
        Gui.addPlayerSlots(this, inv, this::addSlot);
        refresh();
    }

    private void refresh() {
        for (int i = CONTENT; i < 54; i++) box.setItem(i, Gui.pane());
        if (crate.requiresKey) {
            box.setItem(TOGGLE, Gui.named(Items.TRIPWIRE_HOOK, "Requires key: YES", ChatFormatting.GREEN,
                    "Players need a key linked to this crate.", "Click to turn off."));
        } else {
            box.setItem(TOGGLE, Gui.named(Items.BARRIER, "Requires key: NO", ChatFormatting.RED,
                    "Anyone can open this crate.", "Click to require a key."));
        }
        box.setItem(CHANCES, Gui.named(Items.BOOK, "Chances", ChatFormatting.YELLOW,
                "Set how likely each prize is."));
        box.setItem(LINK, Gui.named(Items.PAPER, "Link", ChatFormatting.AQUA,
                "Click to get a breeze rod, then", "right-click the block to link to '" + crate.id + "'."));
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput type, Player player) {
        if (slotId >= CONTENT && slotId < 54) {
            if (slotId == TOGGLE) {
                crate.requiresKey = !crate.requiresKey;
                refresh();
            } else if (slotId == CHANCES && player instanceof ServerPlayer sp) {
                sp.openMenu(new SimpleMenuProvider((cid, inv, p) -> new CrateChanceMenu(cid, inv, crate),
                        Component.literal("Chances: " + crate.id))); // closing this menu saves the prizes first
            } else if (slotId == LINK && player instanceof ServerPlayer sp) {
                sp.closeContainer(); // saves via removed()
                Keys.give(sp, Keys.makeLinkRod(crate.id));
                Keys.msg(sp, "Right-click the block you want to link to crate '" + crate.id + "' with the breeze rod.", ChatFormatting.AQUA);
            }
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= CONTENT && index < 54) return ItemStack.EMPTY;
        Slot s = slots.get(index);
        if (s == null || !s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem();
        ItemStack copy = st.copy();
        if (index < CONTENT) {
            if (!moveItemStackTo(st, 54, 90, true)) return ItemStack.EMPTY;
        } else {
            if (!moveItemStackTo(st, 0, CONTENT, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY);
        else s.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        crate.items.clear();
        for (int i = 0; i < CONTENT; i++) {
            ItemStack st = box.getItem(i);
            if (!st.isEmpty()) crate.items.add(st.copy());
        }
        DuckStorage.save();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
