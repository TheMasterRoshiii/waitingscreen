package com.me.master.waitingscreen.client.network;

import com.me.master.waitingscreen.Waitingscreen;
import com.me.master.waitingscreen.network.payload.*;
import lombok.extern.slf4j.Slf4j;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsScreen;
import net.minecraft.client.gui.screen.option.*;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureManager;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.BitSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Environment(EnvType.CLIENT)
public class ClientPacketHandlers {

    private static final Set<Class<? extends Screen>> ALLOWED_SCREENS = Set.of(
            OptionsScreen.class,
            ControlsOptionsScreen.class,
            KeybindsScreen.class,
            VideoOptionsScreen.class,
            SoundOptionsScreen.class,
            LanguageOptionsScreen.class,
            AccessibilityOptionsScreen.class,
            MouseOptionsScreen.class,
            ChatOptionsScreen.class,
            SkinOptionsScreen.class,
            TelemetryInfoScreen.class,
            OnlineOptionsScreen.class,
            PackScreen.class,
            SocialInteractionsScreen.class,
            AdvancementsScreen.class,
            StatsScreen.class,
            DeathScreen.class
    );

    private static volatile boolean waitingActive = false;
    private static volatile int currentPlayers = 0;
    private static volatile int requiredPlayers = 4;
    private static volatile String currentScreen = "default";
    private static volatile boolean allowEscMenu = true;
    private static volatile boolean exempt = false;
    private static volatile boolean blockChat = false;

    private static volatile String waitingText = "Esperando jugadores...";
    private static volatile int waitingTextColor = 0xFFFFFFFF;
    private static volatile float waitingTextScale = 1.0f;
    private static volatile int playerCurrentColor = 0xFFFFFFFF;
    private static volatile int playerRequiredColor = 0xFFFFFFFF;

    private static volatile List<String> missingNames = List.of();
    private static volatile int missingMore = 0;

    private static volatile int waitingTextX = 0;
    private static volatile int waitingTextY = 100;
    private static volatile int playerCountX = 0;
    private static volatile int playerCountY = 20;
    private static volatile int missingTextX = 0;
    private static volatile int missingTextY = 120;
    private static volatile int escTextX = 0;
    private static volatile int escTextY = -30;

    private static final Map<String, Identifier> loadedTextures = new ConcurrentHashMap<>();
    private static final Map<String, ImageAssembly> pendingImages = new ConcurrentHashMap<>();

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WaitingStatePayload.ID,
                (payload, context) -> context.client().execute(() -> applyWaitingState(payload)));

        ClientPlayNetworking.registerGlobalReceiver(ImageDataPayload.ID,
                (payload, context) -> context.client().execute(() -> receiveImageChunk(payload)));

        ClientPlayNetworking.registerGlobalReceiver(ScreenChangePayload.ID,
                (payload, context) -> context.client().execute(() -> currentScreen = payload.screenName()));

        ClientPlayNetworking.registerGlobalReceiver(MissingNamesPayload.ID,
                (payload, context) -> context.client().execute(() -> {
                    missingNames = List.copyOf(payload.names());
                    missingMore = payload.more();
                }));

        ClientPlayNetworking.registerGlobalReceiver(UiConfigPayload.ID,
                (payload, context) -> context.client().execute(() -> applyUiConfig(payload)));
    }

    public static void deactivate() {
        waitingActive = false;
    }

    public static void reset() {
        waitingActive = false;
        exempt = false;
        blockChat = false;
        allowEscMenu = true;
        currentPlayers = 0;
        requiredPlayers = 4;
        currentScreen = "default";
        missingNames = List.of();
        missingMore = 0;
        pendingImages.clear();
    }

    public static boolean isPermittedScreen(Screen screen) {
        return isAllowedScreen(screen) || (screen instanceof ChatScreen && isChatAllowed());
    }

    public static boolean isChatAllowed() {
        return !blockChat;
    }

    public static boolean isAllowedScreen(Screen screen) {
        if (screen == null) return false;
        if (screen instanceof GameMenuScreen) return true;
        if (screen instanceof GameOptionsScreen) return true;
        if (ALLOWED_SCREENS.contains(screen.getClass())) return true;
        if (screen instanceof HandledScreen<?> || screen instanceof ChatScreen) return false;
        String name = screen.getClass().getName();
        return name.contains("Option")
                || name.contains("Setting")
                || name.contains("Config")
                || name.contains("Keybind")
                || name.contains("Control")
                || name.contains("Video")
                || name.contains("Sound")
                || name.contains("Pack")
                || name.contains("Gui")
                || name.contains("GUI")
                || name.contains("Mod")
                || name.contains("Menu");
    }

    public static boolean shouldBlockInput() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return false;
        if (mc.currentScreen instanceof DeathScreen) return false;
        return waitingActive && !exempt;
    }

    public static void cleanupTextures() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        TextureManager textureManager = mc.getTextureManager();
        loadedTextures.values().forEach(textureManager::destroyTexture);
        loadedTextures.clear();
    }

    private static void applyWaitingState(WaitingStatePayload payload) {
        waitingActive = payload.waiting();
        currentPlayers = payload.current();
        requiredPlayers = payload.required();
        currentScreen = payload.screenName();
        allowEscMenu = payload.allowEsc();
        exempt = payload.exempt();
        blockChat = payload.blockChat();
    }

    private static void applyUiConfig(UiConfigPayload payload) {
        waitingText = payload.waitingText();
        waitingTextColor = payload.waitingTextColor();
        waitingTextScale = payload.waitingTextScale();
        waitingTextX = payload.waitingTextPos().x();
        waitingTextY = payload.waitingTextPos().y();
        playerCountX = payload.playerCountPos().x();
        playerCountY = payload.playerCountPos().y();
        missingTextX = payload.missingTextPos().x();
        missingTextY = payload.missingTextPos().y();
        escTextX = payload.escTextPos().x();
        escTextY = payload.escTextPos().y();
        playerCurrentColor = payload.playerCurrentColor();
        playerRequiredColor = payload.playerRequiredColor();
    }

    private static void receiveImageChunk(ImageDataPayload payload) {
        String screenName = payload.screenName();
        int total = payload.totalLength();
        int count = payload.chunkCount();
        int index = payload.chunkIndex();
        int expectedCount = (int) ((total + (long) ImageDataPayload.CHUNK_SIZE - 1) / ImageDataPayload.CHUNK_SIZE);
        if (total <= 0 || total > ImageDataPayload.MAX_IMAGE_BYTES || count != expectedCount || index < 0 || index >= count) {
            pendingImages.remove(screenName);
            log.error("Invalid image chunk header for {}: total={} index={} count={}", screenName, total, index, count);
            return;
        }

        ImageAssembly assembly = pendingImages.get(screenName);
        if (index == 0 || assembly == null || assembly.buffer.length != total || assembly.chunkCount != count) {
            assembly = new ImageAssembly(total, count);
            pendingImages.put(screenName, assembly);
        }

        byte[] chunk = payload.data();
        int offset = index * ImageDataPayload.CHUNK_SIZE;
        if (chunk.length != Math.min(ImageDataPayload.CHUNK_SIZE, total - offset)) {
            pendingImages.remove(screenName);
            log.error("Invalid image chunk length for {}: index={} length={}", screenName, index, chunk.length);
            return;
        }
        if (assembly.received.get(index)) return;

        System.arraycopy(chunk, 0, assembly.buffer, offset, chunk.length);
        assembly.received.set(index);

        if (assembly.received.cardinality() == assembly.chunkCount) {
            pendingImages.remove(screenName);
            uploadTexture(screenName, assembly.buffer);
        }
    }

    private static Identifier textureId(String screenName) {
        return Identifier.of(Waitingscreen.MOD_ID,
                "screen/" + HexFormat.of().formatHex(screenName.getBytes(StandardCharsets.UTF_8)));
    }

    private static void uploadTexture(String screenName, byte[] imageData) {
        Identifier location = textureId(screenName);
        NativeImage image;
        try (ByteArrayInputStream in = new ByteArrayInputStream(imageData)) {
            image = NativeImage.read(in);
        } catch (IOException e) {
            log.error("Failed to load image: {}", screenName, e);
            return;
        }

        TextureManager textureManager = MinecraftClient.getInstance().getTextureManager();
        if (loadedTextures.put(screenName, location) != null) textureManager.destroyTexture(location);
        textureManager.registerTexture(location, new NativeImageBackedTexture(image));
    }

    public static Identifier getTexture(String screenName)  { return loadedTextures.get(screenName); }
    public static boolean isWaitingActive()                 { return waitingActive; }
    public static int getCurrentPlayers()                   { return currentPlayers; }
    public static int getRequiredPlayers()                  { return requiredPlayers; }
    public static String getCurrentScreen()                 { return currentScreen; }
    public static boolean isAllowEscMenu()                  { return allowEscMenu; }
    public static boolean isExempt()                        { return exempt; }
    public static String getWaitingText()                   { return waitingText; }
    public static int getWaitingTextColor()                 { return waitingTextColor; }
    public static float getWaitingTextScale()               { return waitingTextScale; }
    public static int getPlayerCurrentColor()               { return playerCurrentColor; }
    public static int getPlayerRequiredColor()              { return playerRequiredColor; }
    public static List<String> getMissingNames()            { return missingNames; }
    public static int getMissingMore()                      { return missingMore; }
    public static int getWaitingTextX()                     { return waitingTextX; }
    public static int getWaitingTextY()                     { return waitingTextY; }
    public static int getPlayerCountX()                     { return playerCountX; }
    public static int getPlayerCountY()                     { return playerCountY; }
    public static int getMissingTextX()                     { return missingTextX; }
    public static int getMissingTextY()                     { return missingTextY; }
    public static int getEscTextX()                         { return escTextX; }
    public static int getEscTextY()                         { return escTextY; }

    private static final class ImageAssembly {
        final byte[] buffer;
        final int chunkCount;
        final BitSet received;

        ImageAssembly(int totalLength, int chunkCount) {
            this.buffer = new byte[totalLength];
            this.chunkCount = chunkCount;
            this.received = new BitSet(chunkCount);
        }
    }
}
