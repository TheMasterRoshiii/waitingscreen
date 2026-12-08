package com.me.master.waitingscreen.mixin.client;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.me.master.waitingscreen.client.screen.WaitingScreen;
import com.me.master.waitingscreen.util.ScreenUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow
    public Screen screen;

    @Shadow
    public abstract void setScreen(Screen screen);

    @Unique
    private static final ThreadLocal<Boolean> SETTING_SCREEN = ThreadLocal.withInitial(() -> false);

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void forceWaitingScreen(Screen screen, CallbackInfo ci) {
        if (SETTING_SCREEN.get()) return;
        if (screen instanceof DeathScreen || this.screen instanceof DeathScreen) return;

        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null || mc.player == null) {
            return;
        }

        if (!WaitingscreenClient.isWaitingActive()) {
            return;
        }

        if (WaitingscreenClient.isExempt()) {
            return;
        }

        if (screen instanceof WaitingScreen) {
            return;
        }

        if (ScreenUtils.isChatAllowed(screen)) {
            return;
        }

        if (WaitingscreenClient.isAllowEscMenu()) {
            if (ScreenUtils.isAllowedScreen(screen)) {
                return;
            }
            if (!(screen instanceof AbstractContainerScreen) && ScreenUtils.isAllowedScreen(this.screen)) {
                return;
            }
            if (screen == null) {
                return;
            }
        }

        ci.cancel();

        if (!(this.screen instanceof WaitingScreen)) {
            try {
                SETTING_SCREEN.set(true);
                setScreen(new WaitingScreen());
            } finally {
                SETTING_SCREEN.set(false);
            }
        }
    }
}
