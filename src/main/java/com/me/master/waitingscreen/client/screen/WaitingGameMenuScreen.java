package com.me.master.waitingscreen.client.screen;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class WaitingGameMenuScreen extends PauseScreen {
    public WaitingGameMenuScreen() {
        super(true);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics) {
        ResourceLocation texture = WaitingscreenClient.getTexture(WaitingscreenClient.getCurrentScreen());
        if (texture == null) {
            guiGraphics.fill(0, 0, width, height, 0xFF000000);
            return;
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(texture, 0, 0, 0, 0, width, height, width, height);
    }
}
