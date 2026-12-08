package com.me.master.waitingscreen.util;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.achievement.StatsScreen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.controls.ControlsScreen;
import net.minecraft.client.gui.screens.controls.KeyBindsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ScreenUtils {

    public static boolean isChatAllowed(Screen screen) {
        return screen instanceof ChatScreen && !WaitingscreenClient.isBlockChat();
    }

    public static boolean isAllowedScreen(Screen screen) {
        if (screen == null || screen instanceof AbstractContainerScreen) return false;

        String screenName = screen.getClass().getName();

        return screen instanceof PauseScreen ||
                screen instanceof DeathScreen ||
                screen instanceof ControlsScreen ||
                screen instanceof KeyBindsScreen ||
                screen instanceof VideoSettingsScreen ||
                screen instanceof SoundOptionsScreen ||
                screen instanceof LanguageSelectScreen ||
                screen instanceof AccessibilityOptionsScreen ||
                screen instanceof MouseSettingsScreen ||
                screen instanceof ChatOptionsScreen ||
                screen instanceof SkinCustomizationScreen ||
                screen instanceof TelemetryInfoScreen ||
                screen instanceof OnlineOptionsScreen ||
                screen instanceof PackSelectionScreen ||
                screen instanceof SocialInteractionsScreen ||
                screen instanceof AdvancementsScreen ||
                screen instanceof StatsScreen ||
                screenName.contains("Option") ||
                screenName.contains("Setting") ||
                screenName.contains("Config") ||
                screenName.contains("Keybind") ||
                screenName.contains("Control") ||
                screenName.contains("Video") ||
                screenName.contains("Sound") ||
                screenName.contains("Pack") ||
                screenName.contains("Gui") ||
                screenName.contains("GUI") ||
                screenName.contains("Mod") ||
                screenName.contains("Menu");
    }
}
