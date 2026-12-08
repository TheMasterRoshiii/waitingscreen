package com.me.master.waitingscreen.client.screen;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.jetbrains.annotations.NotNull;

import java.util.List;

@OnlyIn(Dist.CLIENT)
public class WaitingScreen extends Screen {

    public WaitingScreen() {
        super(Component.translatable("waitingscreen.waiting"));
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderImage(guiGraphics);

        guiGraphics.pose().pushPose();
        float pcs = WaitingscreenClient.getPlayerCountScale();
        if (pcs <= 0) pcs = 3.0f;
        guiGraphics.pose().scale(pcs, pcs, 1);

        int centerX = (int) ((width / 2f + WaitingscreenClient.getPlayerCountX()) / pcs);
        int y = (int) ((height / 2f + WaitingscreenClient.getPlayerCountY()) / pcs);

        String a = String.valueOf(WaitingscreenClient.getCurrentPlayers());
        String b = "/";
        String c = String.valueOf(WaitingscreenClient.getRequiredPlayers());

        int wa = font.width(a);
        int wb = font.width(b);
        int wc = font.width(c);

        int left = centerX - (wa + wb + wc) / 2;

        guiGraphics.drawString(font, a, left, y, WaitingscreenClient.getPlayerCurrentColor());
        guiGraphics.drawString(font, b, left + wa, y, 0xFFFFFFFF);
        guiGraphics.drawString(font, c, left + wa + wb, y, WaitingscreenClient.getPlayerRequiredColor());

        guiGraphics.pose().popPose();

        float s = WaitingscreenClient.getWaitingTextScale();
        if (s <= 0) s = 1.0f;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(s, s, 1);

        int wtX = (int) ((width / 2f + WaitingscreenClient.getWaitingTextX()) / s);
        int wtY = (int) ((height / 2f + WaitingscreenClient.getWaitingTextY()) / s);

        guiGraphics.drawCenteredString(font,
                Component.literal(WaitingscreenClient.getWaitingText()),
                wtX, wtY, WaitingscreenClient.getWaitingTextColor());

        guiGraphics.pose().popPose();

        Component missingText = buildMissingText();
        if (missingText != null) {
            int mtX = width / 2 + WaitingscreenClient.getMissingTextX();
            int mtY = height / 2 + WaitingscreenClient.getMissingTextY();
            guiGraphics.drawCenteredString(font, missingText, mtX, mtY, 0xFFFFFFFF);
        }

        if (WaitingscreenClient.isAllowEscMenu()) {
            int etX = width / 2 + WaitingscreenClient.getEscTextX();
            int etY = WaitingscreenClient.getEscTextY() < 0 ?
                    height + WaitingscreenClient.getEscTextY() : WaitingscreenClient.getEscTextY();
            guiGraphics.drawCenteredString(font,
                    Component.translatable("waitingscreen.press_esc"),
                    etX, etY, 0xFFAAAAAA);
        }
    }

    private Component buildMissingText() {
        List<String> names = WaitingscreenClient.getMissingNames();
        int more = WaitingscreenClient.getMissingMore();

        if ((names == null || names.isEmpty()) && more <= 0) return null;

        String nameList = "";
        if (names != null && !names.isEmpty()) {
            nameList = String.join(", ", names);
        }

        if (more > 0 && !nameList.isEmpty()) {
            return Component.translatable("waitingscreen.missing_more", nameList, more);
        } else if (!nameList.isEmpty()) {
            return Component.translatable("waitingscreen.missing", nameList);
        }

        return null;
    }

    private void renderImage(GuiGraphics guiGraphics) {
        ResourceLocation tex = WaitingscreenClient.getTexture(WaitingscreenClient.getCurrentScreen());
        if (tex == null) {
            guiGraphics.fill(0, 0, width, height, 0xFF000000);
            guiGraphics.drawCenteredString(font,
                    Component.translatable("waitingscreen.loading", WaitingscreenClient.getCurrentScreen()),
                    width / 2, height / 2, 0xFFFFFFFF);
            return;
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        guiGraphics.blit(tex, 0, 0, 0, 0, width, height, width, height);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return WaitingscreenClient.isAllowEscMenu();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (WaitingscreenClient.isAllowEscMenu()) {
            Minecraft.getInstance().setScreen(new WaitingGameMenuScreen());
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Minecraft mc = Minecraft.getInstance();
        if (!WaitingscreenClient.isBlockChat()) {
            if (mc.options.keyChat.matches(keyCode, scanCode)) {
                mc.tell(() -> mc.setScreen(new ChatScreen("")));
                return true;
            }
            if (mc.options.keyCommand.matches(keyCode, scanCode)) {
                mc.tell(() -> mc.setScreen(new ChatScreen("/")));
                return true;
            }
        }
        if (keyCode == 256 && WaitingscreenClient.isAllowEscMenu()) {
            Minecraft.getInstance().setScreen(new WaitingGameMenuScreen());
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
