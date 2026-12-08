package com.me.master.waitingscreen.mixin.client;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.client.Keyboard;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public class KeyboardMixin {

    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void blockKeys(long window, int action, KeyInput input, CallbackInfo ci) {
        if (!WaitingscreenClient.shouldBlockInput()) return;
        if (action == 1 || action == 2) {
            if (input.getKeycode() == 256) {
                if (!WaitingscreenClient.isAllowEscMenu()) ci.cancel();
                return;
            }
            if (input.getKeycode() == 290 || input.getKeycode() == 292) ci.cancel();
        }
    }
}