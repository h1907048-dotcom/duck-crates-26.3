package com.duck.crates;

import net.minecraft.world.item.Item;

public class KeyDef {
    public final String id;
    public final String crateId;
    public final Item item;
    public final String name;

    public KeyDef(String id, String crateId, Item item, String name) {
        this.id = id;
        this.crateId = crateId;
        this.item = item;
        this.name = name;
    }
}
