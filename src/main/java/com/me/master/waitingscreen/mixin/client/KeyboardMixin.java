package com.me.master.waitingscreen.mixin.client;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardMixin {

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void blockKeys(long window, int key, int scancode, int action, int modifiers, CallbackInfo ci) {
        if (!WaitingscreenClient.shouldBlockInput()) return;

        if (action == 1 || action == 2) {
            if (key == 256) {
                if (!WaitingscreenClient.isAllowEscMenu() && !(Minecraft.getInstance().screen instanceof ChatScreen)) {
                    ci.cancel();
                }
                return;
            }

            if (key == 290 || key == 292) {
                ci.cancel();
            }
        }
    }
}
