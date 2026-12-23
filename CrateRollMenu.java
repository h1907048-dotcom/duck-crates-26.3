package com.duck.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The opening animation: a 3-row chest whose middle row scrolls like a slot machine and
 * slows down until the prize lands on the centre slot. Nothing in it can be taken.
 * The prize is picked up front, so closing early (or disconnecting) still gives it.
 */
public class CrateRollMenu extends AbstractContainerMenu {
    private static final int ROW = 9;      // middle row = slots 9..17
    private static final int CENTER = 13;

    private final SimpleContainer box = new SimpleContainer(27);
    private final ItemStack[] strip;
    private final ItemStack reward;
    private final String crateId;
    private boolean rewarded = false;
    private boolean closed = false;

    public CrateRollMenu(int containerId, Inventory inv, String crateId, ItemStack[] strip, ItemStack reward) {
        super(MenuType.GENERIC_9x3, containerId);
        this.crateId = crateId;
        this.strip = strip;
        this.reward = reward;
        for (int i = 0; i < 27; i++) addSlot(new Gui.LockedSlot(box, i));
        Gui.addPlayerSlots(this, inv, this::addSlot);
        for (int i = 0; i < 27; i++) {
            if (i < ROW || i > ROW + 8) box.setItem(i, Gui.pane());
        }
        box.setItem(4, Gui.named(Items.YELLOW_STAINED_GLASS_PANE, "Your prize", ChatFormatting.YELLOW));
        box.setItem(22, Gui.named(Items.YELLOW_STAINED_GLASS_PANE, "Your prize", ChatFormatting.YELLOW));
        show(0);
    }

    /** Show the 9 strip entries starting at {@code step}; the one landing on CENTER is strip[step + 4]. */
    public void show(int step) {
        for (int c = 0; c < 9; c++) box.setItem(ROW + c, strip[step + c].copy());
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isRewarded() {
        return rewarded;
    }

    public void finish(ServerPlayer p) {
        if (rewarded) return;
        rewarded = true;
        ItemStack give = reward.copy();
        Component name = give.getHoverName();
        int count = give.getCount();
        Keys.give(p, give);
        Component msg = Component.literal("You opened crate '" + crateId + "' and won ").withStyle(ChatFormatting.GREEN)
                .append(name);
        if (count > 1) msg = msg.copy().append(Component.literal(" x" + count).withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(msg);
        p.level().playSound(null, p.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < 27) return;
        super.clicked(slotId, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        closed = true;
        if (!rewarded && player instanceof ServerPlayer sp) finish(sp);
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
