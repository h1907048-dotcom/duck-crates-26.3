package com.duck.crates;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

public final class DuckStorage {
    public static final Map<String, Crate> crates = new LinkedHashMap<>();
    public static final Map<String, KeyDef> keys = new LinkedHashMap<>();
    /** "dimension|x|y|z" -> crate id */
    public static final Map<String, String> linkIndex = new HashMap<>();
    /** ticks of playtime since the last playtime key */
    public static final Map<UUID, Integer> playtime = new HashMap<>();

    public static String playtimeKey = null;
    public static int playtimeMinutes = 25;

    private static RegistryAccess registries;
    private static Path dir;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private DuckStorage() {}

    // ---------- linking ----------
    public static void link(Crate crate, String key) {
        String old = linkIndex.put(key, crate.id);
        if (old != null && crates.containsKey(old)) crates.get(old).links.remove(key);
        crate.links.add(key);
        save();
    }

    public static void unlink(String key) {
        String old = linkIndex.remove(key);
        if (old != null && crates.containsKey(old)) crates.get(old).links.remove(key);
        save();
    }

    public static void deleteCrate(String id) {
        Crate c = crates.remove(id);
        if (c != null) for (String k : c.links) linkIndex.remove(k);
        keys.values().removeIf(k -> k.crateId.equals(id));
        if (playtimeKey != null && !keys.containsKey(playtimeKey)) playtimeKey = null;
        save();
    }

    public static void deleteKey(String id) {
        keys.remove(id);
        if (id.equals(playtimeKey)) playtimeKey = null;
        save();
    }

    // ---------- load ----------
    public static void load(MinecraftServer server) {
        registries = server.registryAccess();
        dir = FabricLoader.getInstance().getConfigDir().resolve("duck-crates");
        crates.clear();
        keys.clear();
        linkIndex.clear();
        playtime.clear();
        playtimeKey = null;
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            DuckCrates.LOGGER.error("Could not create config dir", e);
        }

        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonObject root = readJson("data.json");
        if (root != null) {
            if (root.has("playtimeKey") && !root.get("playtimeKey").isJsonNull()) playtimeKey = root.get("playtimeKey").getAsString();
            if (root.has("playtimeMinutes")) playtimeMinutes = root.get("playtimeMinutes").getAsInt();

            for (JsonElement ce : arr(root, "crates")) {
                JsonObject co = ce.getAsJsonObject();
                Crate crate = new Crate(co.get("id").getAsString());
                if (co.has("requiresKey")) crate.requiresKey = co.get("requiresKey").getAsBoolean();
                for (JsonElement ke : co.has("items") ? arr(co, "items") : arr(co, "kits")) {
                    ItemStack.CODEC.parse(ops, ke).result().ifPresent(crate.items::add);
                }
                for (JsonElement le : arr(co, "links")) {
                    String k = le.getAsString();
                    crate.links.add(k);
                    linkIndex.put(k, crate.id);
                }
                crates.put(crate.id, crate);
            }
            for (JsonElement ke : arr(root, "keys")) {
                JsonObject ko = ke.getAsJsonObject();
                Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(ko.get("item").getAsString()));
                if (item == Items.AIR) item = Items.TRIPWIRE_HOOK;
                String id = ko.get("id").getAsString();
                keys.put(id, new KeyDef(id, ko.get("crate").getAsString(), item, ko.get("name").getAsString()));
            }
        }

        JsonObject pt = readJson("playtime.json");
        if (pt != null) {
            for (Map.Entry<String, JsonElement> e : pt.entrySet()) {
                try {
                    playtime.put(UUID.fromString(e.getKey()), e.getValue().getAsInt());
                } catch (IllegalArgumentException ignored) {}
            }
        }
        DuckCrates.LOGGER.info("Loaded {} crates and {} keys", crates.size(), keys.size());
    }

    // ---------- save ----------
    public static void save() {
        if (registries == null || dir == null) return;
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonObject root = new JsonObject();
        root.addProperty("playtimeKey", playtimeKey);
        root.addProperty("playtimeMinutes", playtimeMinutes);

        JsonArray ca = new JsonArray();
        for (Crate c : crates.values()) {
            JsonObject co = new JsonObject();
            co.addProperty("id", c.id);
            co.addProperty("requiresKey", c.requiresKey);
            JsonArray items = new JsonArray();
            for (ItemStack kit : c.items) {
                ItemStack.CODEC.encodeStart(ops, kit).result().ifPresent(items::add);
            }
            co.add("items", items);
            JsonArray links = new JsonArray();
            for (String l : c.links) links.add(l);
            co.add("links", links);
            ca.add(co);
        }
        root.add("crates", ca);

        JsonArray ka = new JsonArray();
        for (KeyDef k : keys.values()) {
            JsonObject ko = new JsonObject();
            ko.addProperty("id", k.id);
            ko.addProperty("crate", k.crateId);
            ko.addProperty("item", BuiltInRegistries.ITEM.getKey(k.item).toString());
            ko.addProperty("name", k.name);
            ka.add(ko);
        }
        root.add("keys", ka);
        writeJson("data.json", root);
    }

    public static void savePlaytime() {
        if (dir == null) return;
        JsonObject o = new JsonObject();
        for (Map.Entry<UUID, Integer> e : playtime.entrySet()) o.addProperty(e.getKey().toString(), e.getValue());
        writeJson("playtime.json", o);
    }

    // ---------- helpers ----------
    private static JsonArray arr(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static JsonObject readJson(String file) {
        Path p = dir.resolve(file);
        if (!Files.exists(p)) return null;
        try (Reader r = Files.newBufferedReader(p)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Exception e) {
            DuckCrates.LOGGER.error("Could not read " + file, e);
            return null;
        }
    }

    private static void writeJson(String file, JsonObject o) {
        try {
            Files.writeString(dir.resolve(file), GSON.toJson(o));
        } catch (IOException e) {
            DuckCrates.LOGGER.error("Could not write " + file, e);
        }
    }
}
