package com.me.master.waitingscreen.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.me.master.waitingscreen.client.network.ClientPacketHandlers;
import com.me.master.waitingscreen.client.screen.WaitingScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {

    @Shadow
    public Screen currentScreen;

    @Shadow
    private boolean disconnecting;

    @WrapMethod(method = "setScreen")
    private void waitingscreen$forceWaitingScreen(Screen screen, Operation<Void> original) {
        if (this.waitingscreen$allows(screen)) {
            original.call(screen);
            return;
        }
        if (!(this.currentScreen instanceof WaitingScreen) && !ClientPacketHandlers.isAllowedScreen(this.currentScreen)) {
            original.call(new WaitingScreen());
        }
    }

    @Unique
    private boolean waitingscreen$allows(Screen screen) {
        if (this.disconnecting || !ClientPacketHandlers.shouldBlockInput()) return true;
        if (screen instanceof DeathScreen || this.currentScreen instanceof DeathScreen) return true;
        if (screen instanceof WaitingScreen) return true;
        if (screen instanceof ChatScreen) return ClientPacketHandlers.isChatAllowed();
        if (!ClientPacketHandlers.isAllowEscMenu()) return false;
        return screen == null
                || ClientPacketHandlers.isAllowedScreen(screen)
                || ClientPacketHandlers.isAllowedScreen(this.currentScreen);
    }
}
