package com.duck.crates;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public final class CrateEvents {
    private static int saveTimer = 0;

    private CrateEvents() {}

    public static void register() {
        UseBlockCallback.EVENT.register(CrateEvents::onUse);

        AttackBlockCallback.EVENT.register((player, level, hand, pos, dir) -> {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            String crateId = DuckStorage.linkIndex.get(Crate.linkKey(level, pos));
            if (crateId == null) return InteractionResult.PASS;
            Crate crate = DuckStorage.crates.get(crateId);
            if (crate == null) return InteractionResult.PASS;
            // admins can sneak + left-click to break a linked block
            if (Perms.isAdmin(sp) && sp.isShiftKeyDown()) return InteractionResult.PASS;
            sp.openMenu(new SimpleMenuProvider((cid, inv, p) -> new CratePreviewMenu(cid, inv, crate),
                    Component.literal("Crate: " + crate.id)));
            return InteractionResult.FAIL;
        });

        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> {
            if (!DuckStorage.linkIndex.containsKey(Crate.linkKey(world, pos))) return true;
            return player instanceof ServerPlayer sp && Perms.isAdmin(sp) && sp.isShiftKeyDown();
        });
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> {
            String k = Crate.linkKey(world, pos);
            if (DuckStorage.linkIndex.containsKey(k)) DuckStorage.unlink(k);
        });

        ServerTickEvents.END_SERVER_TICK.register(CrateEvents::onTick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DuckStorage.savePlaytime());
    }

    private static InteractionResult onUse(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        String lk = Crate.linkKey(level, pos);
        ItemStack held = sp.getItemInHand(hand);

        // ----- breeze rod: link / unlink -----
        String rodCrate = Keys.linkCrate(held);
        if (rodCrate != null) {
            if (!Perms.isAdmin(sp)) {
                Keys.msg(sp, "Only admins can link crates.", ChatFormatting.RED);
                return InteractionResult.FAIL;
            }
            Crate c = DuckStorage.crates.get(rodCrate);
            if (c == null) {
                Keys.msg(sp, "Crate '" + rodCrate + "' no longer exists.", ChatFormatting.RED);
                held.shrink(1);
                return InteractionResult.SUCCESS;
            }
            if (sp.isShiftKeyDown() && DuckStorage.linkIndex.containsKey(lk)) {
                DuckStorage.unlink(lk);
                Keys.msg(sp, "Unlinked that block.", ChatFormatting.YELLOW);
                return InteractionResult.SUCCESS;
            }
            DuckStorage.link(c, lk);
            held.shrink(1);
            Keys.msg(sp, "Linked " + level.getBlockState(pos).getBlock().getName().getString() + " at "
                    + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " to crate '" + c.id + "'"
                    + (c.requiresKey ? " (key required)." : " (no key needed)."), ChatFormatting.GREEN);
            return InteractionResult.SUCCESS;
        }

        // ----- opening a linked crate -----
        String crateId = DuckStorage.linkIndex.get(lk);
        if (crateId == null) return InteractionResult.PASS;
        Crate crate = DuckStorage.crates.get(crateId);
        if (crate == null) return InteractionResult.PASS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.FAIL;

        if (crate.items.isEmpty()) {
            Keys.msg(sp, "This crate is empty.", ChatFormatting.RED);
            return InteractionResult.SUCCESS;
        }

        if (crate.requiresKey) {
            String kid = Keys.keyId(held);
            KeyDef kd = kid == null ? null : DuckStorage.keys.get(kid);
            if (kd == null || !kd.crateId.equals(crate.id)) {
                Keys.msg(sp, "You need a key for this crate to open it.", ChatFormatting.RED);
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1f, 1f);
                return InteractionResult.SUCCESS; // swallow the click: the shulker never opens
            }
            held.shrink(1);
        }

        CrateAnimations.start(sp, crate);
        return InteractionResult.SUCCESS;
    }

    private static void onTick(MinecraftServer server) {
        CrateAnimations.tick();
        long interval = DuckStorage.playtimeMinutes * 60L * 20L;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            int t = DuckStorage.playtime.merge(p.getUUID(), 1, Integer::sum);
            if (t < interval) continue;
            KeyDef def = DuckStorage.playtimeKey == null ? null : DuckStorage.keys.get(DuckStorage.playtimeKey);
            if (def == null) continue; // nothing configured: keep waiting
            DuckStorage.playtime.put(p.getUUID(), 0);
            Keys.give(p, Keys.makeKey(def));
            p.sendSystemMessage(Component.literal("You played for " + DuckStorage.playtimeMinutes
                    + " minutes and earned a ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(def.name).withStyle(ChatFormatting.GOLD)).append(Component.literal("!").withStyle(ChatFormatting.GREEN)));
        }
        if (++saveTimer >= 6000) { // every 5 minutes
            saveTimer = 0;
            DuckStorage.savePlaytime();
        }
    }
}
