package com.me.master.waitingscreen.client;

import com.me.master.waitingscreen.client.network.ClientNetworkHandler;
import com.me.master.waitingscreen.client.screen.WaitingScreen;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.StatsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.ingame.AbstractSignEditScreen;
import net.minecraft.client.gui.screen.ingame.BookScreen;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.screen.multiplayer.SocialInteractionsScreen;
import net.minecraft.client.gui.screen.option.*;
import net.minecraft.client.gui.screen.pack.PackScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Environment(EnvType.CLIENT)
public class WaitingscreenClient implements ClientModInitializer {

    @Getter private static boolean waitingActive = false;
    @Getter private static int currentPlayers = 0;
    @Getter private static int requiredPlayers = 4;
    @Getter private static String currentScreen = "default";
    @Getter private static boolean allowEscMenu = true;
    @Getter private static boolean exempt = false;

    @Getter private static String waitingText = "Esperando jugadores...";
    @Getter private static int waitingTextColor = 0xFFFFFFFF;
    @Getter private static float waitingTextScale = 1.0f;

    @Getter private static int playerCurrentColor = 0xFFFFFFFF;
    @Getter private static int playerRequiredColor = 0xFFFFFFFF;

    @Getter private static volatile List<String> missingNames = List.of();
    @Getter private static volatile int missingMore = 0;

    @Getter private static int waitingTextX = 0;
    @Getter private static int waitingTextY = 100;
    @Getter private static int playerCountX = 0;
    @Getter private static int playerCountY = 20;
    @Getter private static int missingTextX = 0;
    @Getter private static int missingTextY = 120;
    @Getter private static int escTextX = 0;
    @Getter private static int escTextY = -30;

    private static boolean wasInWaiting = false;
    private static final Map<String, Identifier> loadedTextures = new ConcurrentHashMap<>();

    @Override
    public void onInitializeClient() {
        ClientNetworkHandler.register();

        ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
            cleanupTextures();
            ClientNetworkHandler.clearPendingImages();
            wasInWaiting = false;
            waitingActive = false;
            exempt = false;
            currentPlayers = 0;
            requiredPlayers = 4;
            currentScreen = "default";
        }));
    }

    private void onClientTick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        if (mc.currentScreen instanceof DeathScreen) return;

        boolean shouldShow = waitingActive && !exempt;

        if (shouldShow) {
            if (!wasInWaiting) wasInWaiting = true;
            if (mc.currentScreen == null) {
                mc.setScreen(new WaitingScreen());
            } else if (!(mc.currentScreen instanceof WaitingScreen) && !isAllowedScreen(mc.currentScreen)) {
                mc.setScreen(new WaitingScreen());
            }
        } else {
            if (wasInWaiting) {
                if (mc.currentScreen instanceof WaitingScreen) mc.setScreen(null);
                wasInWaiting = false;
            }
        }
    }

    private static final Set<Class<? extends Screen>> MENU_SCREENS = Set.of(
            GameMenuScreen.class,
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
            CreditsAndAttributionScreen.class
    );

    public static boolean isAllowedScreen(Screen screen) {
        if (screen == null) return false;
        if (isServerScreen(screen)) return true;
        return allowEscMenu && (screen instanceof GameOptionsScreen || MENU_SCREENS.contains(screen.getClass()));
    }

    private static boolean isServerScreen(Screen screen) {
        if (screen instanceof InventoryScreen || screen instanceof CreativeInventoryScreen) return false;
        return screen instanceof DeathScreen || screen instanceof HandledScreen<?> || screen instanceof BookScreen
                || screen instanceof AbstractSignEditScreen || screen instanceof ConfirmScreen;
    }

    public static void applyWaitingState(boolean waiting, int current, int required,
                                         String screen, boolean esc, boolean isExempt) {
        waitingActive = waiting;
        currentPlayers = current;
        requiredPlayers = required;
        currentScreen = screen;
        allowEscMenu = esc;
        exempt = isExempt;
    }

    public static void applyScreenChange(String screen) {
        currentScreen = screen;
    }

    public static void applyMissingNames(List<String> names, int more) {
        missingNames = List.copyOf(names);
        missingMore = more;
    }

    public static void applyUiConfig(String text, int color, float scale,
                                     int wtX, int wtY, int pcX, int pcY,
                                     int mtX, int mtY, int etX, int etY,
                                     int curColor, int reqColor) {
        waitingText = text;
        waitingTextColor = color;
        waitingTextScale = scale;
        waitingTextX = wtX; waitingTextY = wtY;
        playerCountX = pcX; playerCountY = pcY;
        missingTextX = mtX; missingTextY = mtY;
        escTextX = etX; escTextY = etY;
        playerCurrentColor = curColor;
        playerRequiredColor = reqColor;
    }

    public static void registerTexture(String screenName, byte[] imageData) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            Identifier location = Identifier.of("waitingscreen", "screen/" + HexFormat.of().formatHex(screenName.getBytes(StandardCharsets.UTF_8)));
            NativeImage image = null;
            try (ByteArrayInputStream bais = new ByteArrayInputStream(imageData)) {
                image = NativeImage.read(bais);
                Identifier old = loadedTextures.remove(screenName);
                if (old != null) mc.getTextureManager().destroyTexture(old);
                mc.getTextureManager().registerTexture(location, new NativeImageBackedTexture(() -> "waitingscreen_" + screenName, image));
                image = null;
                loadedTextures.put(screenName, location);
            } catch (IOException | RuntimeException e) {
                if (image != null) image.close();
                log.error("Failed to register texture: {}", screenName, e);
            }
        });
    }

    public static void cleanupTextures() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        loadedTextures.forEach((name, id) -> {
            try { mc.getTextureManager().destroyTexture(id); } catch (Exception ignored) {}
        });
        loadedTextures.clear();
    }

    public static Identifier getTexture(String screenName) {
        return loadedTextures.get(screenName);
    }

    public static boolean shouldBlockInput() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return false;
        if (mc.currentScreen instanceof DeathScreen) return false;
        return waitingActive && !exempt;
    }
}