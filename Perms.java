package com.duck.crates;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/** Only place that touches the 1.21.11 permission API. */
public final class Perms {
    private Perms() {}

    public static boolean isAdmin(ServerPlayer player) {
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
