package com.duck.crates;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DuckCrates implements ModInitializer {
    public static final String MOD_ID = "duckcrates";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> DuckCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTED.register(DuckStorage::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            DuckStorage.save();
            DuckStorage.savePlaytime();
        });
        CrateEvents.register();
        LOGGER.info("Duck Crates loaded");
    }
}
