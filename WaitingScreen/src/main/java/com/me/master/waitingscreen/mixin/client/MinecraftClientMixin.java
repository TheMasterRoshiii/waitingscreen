package com.me.master.waitingscreen.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.me.master.waitingscreen.client.screen.WaitingScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Shadow public Screen currentScreen;
    @Shadow private boolean disconnecting;

    @WrapMethod(method = "setScreen")
    private void waitingscreen$forceWaitingScreen(Screen screen, Operation<Void> original) {
        if (disconnecting || screen instanceof WaitingScreen || currentScreen instanceof DeathScreen
                || !WaitingscreenClient.shouldBlockInput() || WaitingscreenClient.isAllowedScreen(screen)
                || (screen == null && WaitingscreenClient.isAllowedScreen(currentScreen))) {
            original.call(screen);
            return;
        }
        if (!(currentScreen instanceof WaitingScreen) && !WaitingscreenClient.isAllowedScreen(currentScreen)) {
            original.call(new WaitingScreen());
        }
    }
}
