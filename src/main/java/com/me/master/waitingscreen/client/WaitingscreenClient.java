package com.me.master.waitingscreen.client;

import com.me.master.waitingscreen.Waitingscreen;
import com.me.master.waitingscreen.client.screen.WaitingScreen;
import com.me.master.waitingscreen.network.packet.*;
import com.me.master.waitingscreen.util.ScreenUtils;
import com.me.master.waitingscreen.util.NetworkLimits;
import com.mojang.blaze3d.platform.NativeImage;
import lombok.Getter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Waitingscreen.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class WaitingscreenClient {

    @Getter
    private static boolean waitingActive = false;

    @Getter
    private static int currentPlayers = 0;

    @Getter
    private static int requiredPlayers = 4;

    @Getter
    private static String currentScreen = "default";

    @Getter
    private static boolean allowEscMenu = true;

    @Getter
    private static boolean exempt = false;

    @Getter
    private static boolean blockChat = false;

    @Getter
    private static String waitingText = "Esperando jugadores...";

    @Getter
    private static int waitingTextColor = 0xFFFFFFFF;

    @Getter
    private static float waitingTextScale = 1.0f;

    @Getter
    private static float playerCountScale = 3.0f;

    @Getter
    private static int playerCurrentColor = 0xFFFFFFFF;

    @Getter
    private static int playerRequiredColor = 0xFFFFFFFF;

    @Getter
    private static volatile List<String> missingNames = List.of();

    @Getter
    private static volatile int missingMore = 0;

    @Getter
    private static int waitingTextX = 0;

    @Getter
    private static int waitingTextY = 100;

    @Getter
    private static int playerCountX = 0;

    @Getter
    private static int playerCountY = 20;

    @Getter
    private static int missingTextX = 0;

    @Getter
    private static int missingTextY = 120;

    @Getter
    private static int escTextX = 0;

    @Getter
    private static int escTextY = -30;

    private static volatile boolean wasInWaiting = false;
    private static int session = 0;
    private static final Map<String, ResourceLocation> loadedTextures = new HashMap<>();
    private static final Map<String, ImageAssembly> pendingImages = new HashMap<>();
    private static final int MAX_PENDING_IMAGES = Math.max(1,
            NetworkLimits.MAX_IMAGE_BYTES / NetworkLimits.IMAGE_CHUNK_BYTES);
    private static final ThreadPoolExecutor IMAGE_DECODER = new ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(MAX_PENDING_IMAGES),
            (runnable) -> {
                Thread thread = new Thread(runnable, "waitingscreen-image-decoder");
                thread.setDaemon(true);
                return thread;
            },
            new ThreadPoolExecutor.AbortPolicy()
    );

    public static void init() {
        MinecraftForge.EVENT_BUS.register(WaitingscreenClient.class);
        Waitingscreen.LOGGER.info("Client initialized");
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof DeathScreen) return;

        boolean shouldShow = shouldShowWaitingScreen();

        if (shouldShow) {
            if (!wasInWaiting) {
                wasInWaiting = true;
                Waitingscreen.LOGGER.debug("Showing waiting screen - exempt: {}, waitingActive: {}", exempt, waitingActive);
            }

            if (mc.screen == null) {
                mc.setScreen(new WaitingScreen());
            } else if (!(mc.screen instanceof WaitingScreen)) {
                if (!ScreenUtils.isChatAllowed(mc.screen) && (!allowEscMenu || !ScreenUtils.isAllowedScreen(mc.screen))) {
                    mc.setScreen(new WaitingScreen());
                }
            }
        } else {
            if (wasInWaiting) {
                if (mc.screen instanceof WaitingScreen) {
                    mc.setScreen(null);
                }
                wasInWaiting = false;
                Waitingscreen.LOGGER.debug("Hiding waiting screen - exempt: {}, waitingActive: {}", exempt, waitingActive);
            }
        }
    }

    private static boolean shouldShowWaitingScreen() {
        if (!waitingActive) return false;
        if (exempt) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;

        return true;
    }

    @SubscribeEvent
    public static void onPlayerLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) {
            mc.execute(WaitingscreenClient::resetState);
            return;
        }
        resetState();
    }

    private static void resetState() {
        session++;
        waitingActive = false;
        blockChat = false;
        wasInWaiting = false;
        exempt = false;
        currentPlayers = 0;
        requiredPlayers = 4;
        currentScreen = "default";
        allowEscMenu = true;
        missingNames = List.of();
        missingMore = 0;
        playerCountScale = 3.0f;
        pendingImages.clear();
        cleanupTextures();
    }

    public static void handleWaitingState(WaitingStatePacket packet) {
        boolean oldExempt = exempt;
        boolean oldWaiting = waitingActive;

        waitingActive = packet.isWaiting();
        currentPlayers = packet.currentPlayers();
        requiredPlayers = packet.requiredPlayers();
        currentScreen = packet.screenName();
        allowEscMenu = packet.allowEscMenu();
        exempt = packet.exempt();
        blockChat = packet.blockChat();

        Waitingscreen.LOGGER.info("Waiting state updated - waiting: {}, exempt: {}, players: {}/{}",
                waitingActive, exempt, currentPlayers, requiredPlayers);

        if (oldExempt != exempt || oldWaiting != waitingActive) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                boolean shouldShow = shouldShowWaitingScreen();

                if (!shouldShow && mc.screen instanceof WaitingScreen) {
                    mc.execute(() -> mc.setScreen(null));
                    wasInWaiting = false;
                } else if (shouldShow && !(mc.screen instanceof WaitingScreen)) {
                    mc.execute(() -> mc.setScreen(new WaitingScreen()));
                    wasInWaiting = true;
                }
            }
        }
    }

    public static void handleImageData(ImageDataPacket packet) {
        String screenName = packet.screenName();
        int totalLength = packet.totalLength();
        int chunkIndex = packet.chunkIndex();
        int chunkCount = packet.chunkCount();
        int expectedChunks = totalLength / NetworkLimits.IMAGE_CHUNK_BYTES +
                (totalLength % NetworkLimits.IMAGE_CHUNK_BYTES == 0 ? 0 : 1);
        if (totalLength <= 0 || totalLength > NetworkLimits.MAX_IMAGE_BYTES || chunkCount != expectedChunks ||
                chunkIndex < 0 || chunkIndex >= chunkCount) {
            pendingImages.remove(screenName);
            Waitingscreen.LOGGER.error("Invalid image chunk metadata for {}", screenName);
            return;
        }

        ImageAssembly assembly = pendingImages.get(screenName);
        if (chunkIndex == 0) {
            pendingImages.clear();
            assembly = new ImageAssembly(totalLength, chunkCount);
            pendingImages.put(screenName, assembly);
        } else if (assembly == null || assembly.buffer.length != totalLength || assembly.receivedChunks.length != chunkCount) {
            pendingImages.remove(screenName);
            Waitingscreen.LOGGER.error("Image transfer out of sequence: {}", screenName);
            return;
        }

        int offset = chunkIndex * NetworkLimits.IMAGE_CHUNK_BYTES;
        int expectedLength = Math.min(NetworkLimits.IMAGE_CHUNK_BYTES, assembly.buffer.length - offset);
        if (offset < 0 || expectedLength <= 0 || packet.imageData().length != expectedLength ||
                offset + expectedLength > assembly.buffer.length) {
            pendingImages.remove(screenName);
            Waitingscreen.LOGGER.error("Invalid image chunk bounds for {}", screenName);
            return;
        }

        if (assembly.receivedChunks[chunkIndex]) {
            return;
        }
        System.arraycopy(packet.imageData(), 0, assembly.buffer, offset, expectedLength);
        assembly.receivedChunks[chunkIndex] = true;
        assembly.received++;

        if (assembly.received == assembly.receivedChunks.length) {
            pendingImages.remove(screenName);
            decodeImage(screenName, assembly.buffer);
        }
    }

    public static void handleScreenChange(ScreenChangePacket packet) {
        currentScreen = packet.screenName();

        ResourceLocation tex = loadedTextures.get(currentScreen);
        if (tex == null) {
            Waitingscreen.LOGGER.warn("Texture not loaded for screen: {}", currentScreen);
        }
    }

    public static void handleMissingNames(MissingNamesPacket packet) {
        missingNames = List.copyOf(packet.names());
        missingMore = packet.more();
    }

    public static void handleUiConfig(UiConfigPacket packet) {
        waitingText = packet.text();
        waitingTextColor = packet.color();
        waitingTextScale = packet.scale();
        playerCountScale = packet.playerCountScale();

        waitingTextX = packet.waitingTextX();
        waitingTextY = packet.waitingTextY();

        playerCountX = packet.playerCountX();
        playerCountY = packet.playerCountY();

        missingTextX = packet.missingTextX();
        missingTextY = packet.missingTextY();

        escTextX = packet.escTextX();
        escTextY = packet.escTextY();

        playerCurrentColor = packet.playerCurrentColor();
        playerRequiredColor = packet.playerRequiredColor();
    }

    public static ResourceLocation getTexture(String screenName) {
        return loadedTextures.get(screenName);
    }

    public static boolean shouldBlockInput() {
        return shouldShowWaitingScreen();
    }

    public static void cleanupTextures() {
        Minecraft minecraft = Minecraft.getInstance();
        for (ResourceLocation location : loadedTextures.values()) {
            minecraft.getTextureManager().release(location);
        }
        loadedTextures.clear();
    }

    private static ResourceLocation textureLocation(String screenName) {
        return ResourceLocation.tryBuild(Waitingscreen.MOD_ID,
                "screen/" + HexFormat.of().formatHex(screenName.getBytes(StandardCharsets.UTF_8)));
    }

    private static void decodeImage(String screenName, byte[] imageData) {
        ResourceLocation location = textureLocation(screenName);
        int expectedSession = session;
        try {
            IMAGE_DECODER.execute(() -> {
                NativeImage image;
                try (ByteArrayInputStream input = new ByteArrayInputStream(imageData)) {
                    image = NativeImage.read(input);
                } catch (IOException | RuntimeException exception) {
                    Waitingscreen.LOGGER.error("Failed to decode image: {}", screenName, exception);
                    return;
                }
                try {
                    Minecraft.getInstance().execute(() -> registerTexture(expectedSession, screenName, location, image));
                } catch (RuntimeException exception) {
                    image.close();
                    Waitingscreen.LOGGER.error("Failed to schedule texture registration: {}", screenName, exception);
                }
            });
        } catch (RejectedExecutionException exception) {
            Waitingscreen.LOGGER.error("Image decoder queue is full: {}", screenName, exception);
        }
    }

    private static void registerTexture(int expectedSession, String screenName, ResourceLocation location, NativeImage image) {
        if (expectedSession != session) {
            image.close();
            return;
        }
        try {
            Minecraft.getInstance().getTextureManager().register(location, new DynamicTexture(image));
            loadedTextures.put(screenName, location);
        } catch (RuntimeException exception) {
            image.close();
            Waitingscreen.LOGGER.error("Failed to register texture: {}", screenName, exception);
        }
    }

    private static final class ImageAssembly {
        private final byte[] buffer;
        private final boolean[] receivedChunks;
        private int received;

        private ImageAssembly(int totalLength, int chunkCount) {
            this.buffer = new byte[totalLength];
            this.receivedChunks = new boolean[chunkCount];
        }
    }
}
