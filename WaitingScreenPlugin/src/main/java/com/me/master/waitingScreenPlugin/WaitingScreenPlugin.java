package com.me.master.waitingScreenPlugin;

import com.me.master.waitingScreenPlugin.command.WaitingScreenCommands;
import com.me.master.waitingScreenPlugin.listener.PlayerEventListener;
import lombok.Getter;
import org.bukkit.plugin.java.JavaPlugin;

public final class WaitingScreenPlugin extends JavaPlugin {

    @Getter private static WaitingScreenPlugin instance;
    @Getter private WaitingStateManager stateManager;

    @Override
    public void onEnable() {
        instance = this;
        stateManager = new WaitingStateManager(this);
        getServer().getPluginManager().registerEvents(new PlayerEventListener(stateManager), this);
        registerChannels();
        WaitingScreenCommands.register(this, stateManager);
        stateManager.startTicker();
    }

    private void registerChannels() {
        var m = getServer().getMessenger();
        m.registerOutgoingPluginChannel(this, "waitingscreen:waiting_state");
        m.registerOutgoingPluginChannel(this, "waitingscreen:img_start");
        m.registerOutgoingPluginChannel(this, "waitingscreen:img_chunk");
        m.registerOutgoingPluginChannel(this, "waitingscreen:screen_change");
        m.registerOutgoingPluginChannel(this, "waitingscreen:missing_names");
        m.registerOutgoingPluginChannel(this, "waitingscreen:ui_config");
    }

    @Override
    public void onDisable() {
        if (stateManager != null) stateManager.shutdown();
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }
}