package com.duck.crates;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Runs the crate-opening roll. Speed: fast at first, slowing down (about 8 seconds in total). */
public final class CrateAnimations {
    /** How many times the strip scrolls. Raise for a longer roll. */
    private static final int STEPS = 36;
    /** Ticks to wait after the prize lands before the GUI closes by itself. */
    private static final int HOLD_TICKS = 40;

    private static final List<Roll> ROLLS = new ArrayList<>();

    private static final class Roll {
        final ServerPlayer player;
        final CrateRollMenu menu;
        int step = 0;
        int ticks = 0;
        int hold = 0;

        Roll(ServerPlayer player, CrateRollMenu menu) {
            this.player = player;
            this.menu = menu;
        }
    }

    private CrateAnimations() {}

    /** Ticks between scrolls at a given step: 1 at the start, about 11 at the end. */
    private static int interval(int step) {
        return 1 + (step * step) / 120;
    }

    public static void start(ServerPlayer sp, Crate crate) {
        List<ItemStack> pool = crate.items;
        RandomSource rnd = sp.getRandom();
        ItemStack reward = crate.pick(rnd); // weighted chance

        ItemStack[] strip = new ItemStack[STEPS + 9];
        for (int i = 0; i < strip.length; i++) strip[i] = Crate.clean(pool.get(rnd.nextInt(pool.size())).copy());
        strip[STEPS + 4] = reward.copy(); // lands on the centre slot at the last step

        CrateRollMenu[] made = new CrateRollMenu[1];
        sp.openMenu(new SimpleMenuProvider((cid, inv, p) -> {
            made[0] = new CrateRollMenu(cid, inv, crate.id, strip, reward);
            return made[0];
        }, Component.literal("Opening " + crate.id + "...")));

        if (made[0] != null) ROLLS.add(new Roll(sp, made[0]));
        else Keys.give(sp, reward); // GUI could not open: don't lose the prize
    }

    public static void tick() {
        Iterator<Roll> it = ROLLS.iterator();
        while (it.hasNext()) {
            Roll r = it.next();
            if (r.menu.isClosed()) {
                it.remove();
                continue;
            }
            if (r.step < STEPS) {
                if (++r.ticks >= interval(r.step)) {
                    r.ticks = 0;
                    r.step++;
                    r.menu.show(r.step);
                    float pitch = 0.6f + 0.8f * r.step / STEPS;
                    r.player.level().playSound(null, r.player.blockPosition(),
                            SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4f, pitch);
                    if (r.step >= STEPS) r.menu.finish(r.player);
                }
            } else if (++r.hold >= HOLD_TICKS) {
                r.player.closeContainer();
                it.remove();
            }
        }
    }
}
