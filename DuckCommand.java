package com.duck.crates;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

import java.util.Collection;
import java.util.List;

public final class DuckCommand {
    private static final SuggestionProvider<CommandSourceStack> CRATE_IDS =
            (c, b) -> SharedSuggestionProvider.suggest(DuckStorage.crates.keySet(), b);
    private static final SuggestionProvider<CommandSourceStack> KEY_IDS =
            (c, b) -> SharedSuggestionProvider.suggest(DuckStorage.keys.keySet(), b);

    private DuckCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("duck")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(DuckCommand::help)
                .then(Commands.literal("crates")
                        .then(Commands.literal("create")
                                .executes(c -> openCrate(c, null, true))
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .executes(c -> openCrate(c, StringArgumentType.getString(c, "id"), true))))
                        .then(Commands.literal("edit")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(CRATE_IDS)
                                        .executes(c -> openCrate(c, StringArgumentType.getString(c, "id"), false))))
                        .then(Commands.literal("list").executes(DuckCommand::listCrates))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(CRATE_IDS)
                                        .executes(DuckCommand::deleteCrate))))
                .then(Commands.literal("keys")
                        .then(Commands.literal("create")
                                .executes(c -> openKey(c, null))
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .executes(c -> openKey(c, StringArgumentType.getString(c, "id")))))
                        .then(Commands.literal("give")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(KEY_IDS)
                                        .executes(c -> give(c, 0))
                                        .then(Commands.argument("targets", EntityArgument.players())
                                                .executes(c -> give(c, 1))
                                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 64))
                                                        .executes(c -> give(c, 2))))))
                        .then(Commands.literal("list").executes(DuckCommand::listKeys))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(KEY_IDS)
                                        .executes(DuckCommand::deleteKey))))
                .then(Commands.literal("playtime")
                        .then(Commands.literal("set")
                                .then(Commands.argument("id", StringArgumentType.word()).suggests(KEY_IDS)
                                        .executes(DuckCommand::playtimeSet)))
                        .then(Commands.literal("off").executes(c -> {
                            DuckStorage.playtimeKey = null;
                            DuckStorage.save();
                            ok(c, "Playtime keys turned off.");
                            return 1;
                        }))
                        .then(Commands.literal("minutes")
                                .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 1440))
                                        .executes(c -> {
                                            DuckStorage.playtimeMinutes = IntegerArgumentType.getInteger(c, "minutes");
                                            DuckStorage.save();
                                            ok(c, "Players now earn a key every " + DuckStorage.playtimeMinutes + " minutes.");
                                            return 1;
                                        })))));
    }

    private static void ok(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendSuccess(() -> Component.literal(msg).withStyle(ChatFormatting.GREEN), false);
    }

    private static int fail(CommandContext<CommandSourceStack> c, String msg) {
        c.getSource().sendFailure(Component.literal(msg));
        return 0;
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        String[] lines = {
                "/duck crates create [id]  - open the crate GUI",
                "/duck crates edit <id> | list | delete <id>",
                "/duck keys create [id]  - open the key GUI",
                "/duck keys give <id> [players] [amount] | list | delete <id>",
                "/duck playtime set <keyId> | off | minutes <n>  - key earned from playtime (now every "
                        + DuckStorage.playtimeMinutes + " min)"
        };
        for (String l : lines) ok(c, l);
        return 1;
    }

    // ---------- crates ----------
    private static int openCrate(CommandContext<CommandSourceStack> c, String id, boolean create) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (id == null) {
            int n = DuckStorage.crates.size() + 1;
            while (DuckStorage.crates.containsKey("crate_" + n)) n++;
            id = "crate_" + n;
        }
        Crate crate = DuckStorage.crates.get(id);
        if (crate == null) {
            if (!create) return fail(c, "No crate named '" + id + "'.");
            crate = new Crate(id);
            DuckStorage.crates.put(id, crate);
            DuckStorage.save();
        }
        final Crate target = crate;
        p.openMenu(new SimpleMenuProvider((cid, inv, pl) -> new CrateEditMenu(cid, inv, target),
                Component.literal("Crate: " + target.id)));
        return 1;
    }

    private static int listCrates(CommandContext<CommandSourceStack> c) {
        if (DuckStorage.crates.isEmpty()) return fail(c, "No crates yet. Use /duck crates create");
        for (Crate cr : DuckStorage.crates.values())
            ok(c, cr.id + ": " + cr.items.size() + " items, " + cr.links.size() + " linked blocks, "
                    + (cr.requiresKey ? "key required" : "no key"));
        return 1;
    }

    private static int deleteCrate(CommandContext<CommandSourceStack> c) {
        String id = StringArgumentType.getString(c, "id");
        if (!DuckStorage.crates.containsKey(id)) return fail(c, "No crate named '" + id + "'.");
        DuckStorage.deleteCrate(id);
        ok(c, "Deleted crate '" + id + "' (and its keys and links).");
        return 1;
    }

    // ---------- keys ----------
    private static int openKey(CommandContext<CommandSourceStack> c, String id) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (DuckStorage.crates.isEmpty()) return fail(c, "Make a crate first: /duck crates create");
        if (id == null) {
            int n = DuckStorage.keys.size() + 1;
            while (DuckStorage.keys.containsKey("key_" + n)) n++;
            id = "key_" + n;
        } else if (DuckStorage.keys.containsKey(id)) {
            return fail(c, "A key named '" + id + "' already exists. Delete it first or pick another id.");
        }
        final String keyId = id;
        p.openMenu(new SimpleMenuProvider((cid, inv, pl) -> new KeyCreateMenu(cid, inv, keyId),
                Component.literal("Create key: " + keyId)));
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> c, int mode) throws CommandSyntaxException {
        String id = StringArgumentType.getString(c, "id");
        KeyDef def = DuckStorage.keys.get(id);
        if (def == null) return fail(c, "No key named '" + id + "'.");
        Collection<ServerPlayer> targets = mode == 0
                ? List.of(c.getSource().getPlayerOrException())
                : EntityArgument.getPlayers(c, "targets");
        int amount = mode == 2 ? IntegerArgumentType.getInteger(c, "amount") : 1;
        for (ServerPlayer t : targets) {
            for (int i = 0; i < amount; i++) Keys.give(t, Keys.makeKey(def));
        }
        ok(c, "Gave " + amount + " x " + def.name + " to " + targets.size() + " player(s).");
        return targets.size();
    }

    private static int listKeys(CommandContext<CommandSourceStack> c) {
        if (DuckStorage.keys.isEmpty()) return fail(c, "No keys yet. Use /duck keys create");
        for (KeyDef k : DuckStorage.keys.values())
            ok(c, k.id + " -> opens crate '" + k.crateId + "'" + (k.id.equals(DuckStorage.playtimeKey) ? "  [playtime reward]" : ""));
        return 1;
    }

    private static int deleteKey(CommandContext<CommandSourceStack> c) {
        String id = StringArgumentType.getString(c, "id");
        if (!DuckStorage.keys.containsKey(id)) return fail(c, "No key named '" + id + "'.");
        DuckStorage.deleteKey(id);
        ok(c, "Deleted key '" + id + "'. Existing copies stop working.");
        return 1;
    }

    private static int playtimeSet(CommandContext<CommandSourceStack> c) {
        String id = StringArgumentType.getString(c, "id");
        if (!DuckStorage.keys.containsKey(id)) return fail(c, "No key named '" + id + "'.");
        DuckStorage.playtimeKey = id;
        DuckStorage.save();
        ok(c, "Players now earn key '" + id + "' every " + DuckStorage.playtimeMinutes + " minutes of playtime.");
        return 1;
    }
}
