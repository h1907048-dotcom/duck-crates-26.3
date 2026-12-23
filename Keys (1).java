package com.duck.crates;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

public final class Keys {
    private static final String KEY_TAG = "duck_key";
    private static final String LINK_TAG = "duck_link";

    private Keys() {}

    public static ItemStack makeKey(KeyDef def) {
        ItemStack s = new ItemStack(def.item, 1);
        s.set(DataComponents.CUSTOM_NAME,
                Component.literal(def.name).setStyle(Style.EMPTY.withColor(ChatFormatting.GOLD).withBold(true).withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Right-click the '" + def.crateId + "' crate to open it")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(false)))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY_TAG, def.id);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    public static ItemStack makeLinkRod(String crateId) {
        ItemStack s = new ItemStack(Items.BREEZE_ROD, 1);
        s.set(DataComponents.CUSTOM_NAME,
                Component.literal("Crate Linker (" + crateId + ")")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Right-click a block to link it to this crate")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(false)),
                Component.literal("Sneak + right-click a linked block to unlink it")
                        .setStyle(Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(false)))));
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        CompoundTag tag = new CompoundTag();
        tag.putString(LINK_TAG, crateId);
        s.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return s;
    }

    public static String keyId(ItemStack s) {
        return read(s, KEY_TAG);
    }

    public static String linkCrate(ItemStack s) {
        return read(s, LINK_TAG);
    }

    private static String read(ItemStack s, String k) {
        if (s.isEmpty()) return null;
        CustomData cd = s.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return null;
        String v = cd.copyTag().getStringOr(k, "");
        return v.isEmpty() ? null : v;
    }

    public static void give(ServerPlayer p, ItemStack stack) {
        p.getInventory().add(stack);
        if (!stack.isEmpty()) {
            ItemEntity dropped = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), stack);
            p.level().addFreshEntity(dropped);
        }
    }

    public static void msg(ServerPlayer p, String text, ChatFormatting color) {
        p.sendSystemMessage(Component.literal(text).withStyle(color));
    }
}
