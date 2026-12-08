package com.me.master.waitingscreen;

import com.me.master.waitingscreen.config.WaitingScreenConfig;
import com.me.master.waitingscreen.mixin.ServerConfigEntryAccessor;
import com.me.master.waitingscreen.network.NetworkHandler;
import com.me.master.waitingscreen.network.payload.ImageDataPayload;
import com.me.master.waitingscreen.server.ServerEventHandlers;
import com.mojang.authlib.GameProfile;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import net.fabricmc.api.ModInitializer;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WhitelistEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class Waitingscreen implements ModInitializer {
    public static final String MOD_ID = "waitingscreen";

    @Getter private static Waitingscreen instance;

    @Getter private boolean waitingActive = false;
    @Getter private int requiredPlayers = 4;
    @Getter private int currentPlayers = 0;
    @Getter private String currentScreen = "default";
    @Getter private boolean keepScreenOnFull = false;
    @Getter private boolean allowEscMenu = true;

    @Getter private boolean blockChat = false;
    @Getter private boolean protectPlayers = true;
    @Getter private boolean blockInteractions = true;
    @Getter private boolean freezeHunger = true;

    @Getter private boolean whitelistMode = true;
    @Getter private int showNamesWhenMissingAtMost = 5;
    @Getter private int maxNamesToShow = 3;

    @Getter private String waitingText = "Esperando jugadores...";
    @Getter private int waitingTextColor = 0xFFFFFFFF;
    @Getter private float waitingTextScale = 1.0f;

    @Getter private int waitingTextX = 0;
    @Getter private int waitingTextY = 100;
    @Getter private int playerCountX = 0;
    @Getter private int playerCountY = 20;
    @Getter private int missingTextX = 0;
    @Getter private int missingTextY = 120;
    @Getter private int escTextX = 0;
    @Getter private int escTextY = -30;

    @Getter private int playerCurrentColor = 0xFFFFFFFF;
    @Getter private int playerRequiredColor = 0xFFFFFFFF;

    private final Set<UUID> exemptPlayers = ConcurrentHashMap.newKeySet();
    private final Map<String, byte[]> serverImageCache = new ConcurrentHashMap<>();

    @Setter private volatile MinecraftServer currentServer = null;
    private int tickCounter = 0;
    private static final int UPDATE_INTERVAL = 20;
    private static final double MAX_ANCHOR_DRIFT_SQ = 1.0;

    private volatile boolean recountRequested = false;
    private final Map<UUID, Anchor> anchors = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> sentExempt = new ConcurrentHashMap<>();

    private volatile List<String> lastShownMissing = List.of();
    private volatile int lastMissingMore = 0;

    @Override
    public void onInitialize() {
        instance = this;
        NetworkHandler.registerPackets();
        ServerEventHandlers.register();
    }

    public void onServerStopped() {
        this.waitingActive = false;
        this.currentPlayers = 0;
        this.serverImageCache.clear();
        this.lastShownMissing = List.of();
        this.lastMissingMore = 0;
        this.anchors.clear();
        this.sentExempt.clear();
        this.recountRequested = false;
        this.tickCounter = 0;
    }

    public void loadConfig() {
        applyConfig(WaitingScreenConfig.load());
        saveConfig();
    }

    public void reloadConfig() {
        loadConfig();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
            broadcastUiConfig();
        }
    }

    private void applyConfig(WaitingScreenConfig.Settings settings) {
        this.requiredPlayers = settings.requiredPlayers();
        this.currentScreen = settings.currentScreen();
        this.keepScreenOnFull = settings.keepScreenOnFull();
        this.allowEscMenu = settings.allowEscMenu();
        this.blockChat = settings.blockChat();
        this.protectPlayers = settings.protectPlayers();
        this.blockInteractions = settings.blockInteractions();
        this.freezeHunger = settings.freezeHunger();
        this.whitelistMode = settings.whitelistMode();
        this.showNamesWhenMissingAtMost = settings.showNamesWhenMissingAtMost();
        this.maxNamesToShow = settings.maxNamesToShow();
        this.waitingText = settings.waitingText();
        this.waitingTextColor = settings.waitingTextColor();
        this.waitingTextScale = settings.waitingTextScale();
        this.waitingTextX = settings.waitingTextX();
        this.waitingTextY = settings.waitingTextY();
        this.playerCountX = settings.playerCountX();
        this.playerCountY = settings.playerCountY();
        this.missingTextX = settings.missingTextX();
        this.missingTextY = settings.missingTextY();
        this.escTextX = settings.escTextX();
        this.escTextY = settings.escTextY();
        this.playerCurrentColor = settings.playerCurrentColor();
        this.playerRequiredColor = settings.playerRequiredColor();

        this.exemptPlayers.clear();
        this.exemptPlayers.addAll(settings.exemptPlayers());
    }

    private void saveConfig() {
        WaitingScreenConfig.save(new WaitingScreenConfig.Settings(
                requiredPlayers,
                currentScreen,
                keepScreenOnFull,
                allowEscMenu,
                blockChat,
                protectPlayers,
                blockInteractions,
                freezeHunger,
                whitelistMode,
                showNamesWhenMissingAtMost,
                maxNamesToShow,
                waitingText,
                waitingTextColor,
                waitingTextScale,
                waitingTextX,
                waitingTextY,
                playerCountX,
                playerCountY,
                missingTextX,
                missingTextY,
                escTextX,
                escTextY,
                playerCurrentColor,
                playerRequiredColor,
                Set.copyOf(exemptPlayers)
        ));
    }

    public void onPlayerJoin(ServerPlayerEntity player) {
        sendAllImagesToPlayer(player);
        sendWaitingStateToPlayer(player);

        if (waitingActive) {
            NetworkHandler.sendMissingNames(player, lastShownMissing, lastMissingMore);
            NetworkHandler.sendUiConfig(
                    player,
                    waitingText, waitingTextColor, waitingTextScale,
                    waitingTextX, waitingTextY, playerCountX, playerCountY,
                    missingTextX, missingTextY, escTextX, escTextY,
                    playerCurrentColor, playerRequiredColor
            );
            updatePlayerCount();
        }
    }

    public void onPlayerRespawn(ServerPlayerEntity player) {
        anchors.remove(player.getUuid());
        if (!waitingActive) return;

        sendWaitingStateToPlayer(player);
        NetworkHandler.sendMissingNames(player, lastShownMissing, lastMissingMore);
        NetworkHandler.sendUiConfig(
                player,
                waitingText, waitingTextColor, waitingTextScale,
                waitingTextX, waitingTextY, playerCountX, playerCountY,
                missingTextX, missingTextY, escTextX, escTextY,
                playerCurrentColor, playerRequiredColor
        );
    }

    public void onPlayerLeave(UUID id) {
        anchors.remove(id);
        sentExempt.remove(id);
        recountRequested = true;
    }

    public void onServerTick(MinecraftServer server) {
        if (!waitingActive) return;

        tickCounter++;
        if (recountRequested || tickCounter >= UPDATE_INTERVAL) {
            recountRequested = false;
            tickCounter = 0;
            updatePlayerCount();
        }

        if (waitingActive) enforceAnchors(server);
    }

    private void enforceAnchors(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            UUID id = player.getUuid();
            if (isExemptForClient(player)) {
                anchors.remove(id);
                continue;
            }
            if (player.hasVehicle()) player.stopRiding();

            RegistryKey<World> world = player.getWorld().getRegistryKey();
            Anchor anchor = anchors.get(id);
            if (anchor == null || !anchor.world().equals(world)) {
                anchors.put(id, new Anchor(world, player.getX(), player.getZ()));
                continue;
            }

            double dx = player.getX() - anchor.x();
            double dz = player.getZ() - anchor.z();
            if (dx * dx + dz * dz > MAX_ANCHOR_DRIFT_SQ) {
                player.networkHandler.requestTeleport(anchor.x(), player.getY(), anchor.z(), player.getYaw(), player.getPitch());
            }
        }
    }

    public void loadServerImages() {
        File dir = new File("config/waitingscreens/");
        if (!dir.exists() && !dir.mkdirs()) return;

        File[] files = dir.listFiles((parent, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".png") || lower.endsWith(".jpg") ||
                    lower.endsWith(".jpeg") || lower.endsWith(".webp") ||
                    lower.endsWith(".bmp") || lower.endsWith(".gif");
        });

        serverImageCache.clear();

        if (files == null || files.length == 0) {
            log.error("=================================================");
            log.error("NO IMAGES FOUND IN config/waitingscreens/");
            log.error("Example: config/waitingscreens/default.png");
            log.error("=================================================");
            return;
        }

        Arrays.sort(files, Comparator.comparing(File::getName));
        for (File file : files) {
            try {
                processImageFile(file);
            } catch (IOException e) {
                log.error("Failed to load image: {}", file.getName(), e);
            } catch (IllegalArgumentException e) {
                log.error("Invalid image format: {}", file.getName(), e);
            }
        }
    }

    private void processImageFile(File file) throws IOException {
        String name = file.getName();
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex <= 0) throw new IOException("Invalid filename: " + name);

        String baseName = name.substring(0, dotIndex);

        BufferedImage image = ImageIO.read(file);
        if (image == null) throw new IOException("Unsupported format or corrupted");

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "PNG", baos)) throw new IOException("Failed to convert image to PNG");
            byte[] imageData = baos.toByteArray();
            if (imageData.length == 0) throw new IOException("Image converted to 0 bytes");
            if (imageData.length > ImageDataPayload.MAX_IMAGE_BYTES) {
                throw new IOException("Image is " + imageData.length + " bytes as PNG, max " + ImageDataPayload.MAX_IMAGE_BYTES);
            }
            if (serverImageCache.putIfAbsent(baseName, imageData) != null) {
                log.warn("Duplicate screen name '{}', ignoring {}", baseName, name);
            }
        }
    }

    private void sendAllImagesToPlayer(ServerPlayerEntity player) {
        serverImageCache.forEach((name, data) -> NetworkHandler.sendImageData(player, name, data));
    }

    private MinecraftServer getServerOrWarn(String operation) {
        MinecraftServer server = this.currentServer;
        if (server == null) log.warn("Attempted to {} while server is null", operation);
        return server;
    }

    private void broadcastAllImages() {
        MinecraftServer server = getServerOrWarn("broadcast images");
        if (server == null) return;
        serverImageCache.forEach((name, data) -> NetworkHandler.broadcastImageData(server, name, data));
    }

    public void startWaiting(int required) {
        requiredPlayers = Math.max(0, required);
        saveConfig();

        waitingActive = true;
        currentPlayers = 0;
        anchors.clear();

        updatePlayerCount();
        broadcastWaitingState();
        broadcastUiConfig();
    }

    public void stopWaiting() {
        waitingActive = false;
        currentPlayers = 0;
        lastShownMissing = List.of();
        lastMissingMore = 0;
        anchors.clear();

        broadcastWaitingState();

        MinecraftServer server = this.currentServer;
        if (server != null) {
            NetworkHandler.broadcastMissingNames(server, List.of(), 0);
        }
    }

    public boolean changeScreen(String name) {
        if (!serverImageCache.containsKey(name)) return false;
        currentScreen = name;
        saveConfig();
        broadcastScreenChange();
        return true;
    }

    public void reloadScreens() {
        loadServerImages();
        broadcastAllImages();
        ensureCurrentScreenAvailable();
    }

    public void ensureCurrentScreenAvailable() {
        if (serverImageCache.isEmpty() || serverImageCache.containsKey(currentScreen)) return;
        String fallback = serverImageCache.containsKey("default")
                ? "default"
                : serverImageCache.keySet().stream().sorted().findFirst().orElseThrow();
        log.warn("Screen '{}' not found, switching to '{}'", currentScreen, fallback);
        currentScreen = fallback;
        saveConfig();
        broadcastScreenChange();
    }

    public String[] getAvailableScreens() {
        return serverImageCache.keySet().toArray(new String[0]);
    }

    public void setRequiredPlayers(int count) {
        this.requiredPlayers = Math.max(0, count);
        saveConfig();
        if (waitingActive) {
            broadcastWaitingState();
            if (count > 0) updatePlayerCount();
        }
    }

    public void setAllowEscMenu(boolean allow) {
        this.allowEscMenu = allow;
        saveConfig();
        broadcastWaitingState();
    }

    public void setKeepScreenOnFull(boolean keep) {
        this.keepScreenOnFull = keep;
        saveConfig();
        if (waitingActive) updatePlayerCount();
    }

    public void setBlockChat(boolean block) {
        this.blockChat = block;
        saveConfig();
        broadcastWaitingState();
    }

    public void setProtectPlayers(boolean protect) {
        this.protectPlayers = protect;
        saveConfig();
    }

    public void setBlockInteractions(boolean block) {
        this.blockInteractions = block;
        saveConfig();
    }

    public void setFreezeHunger(boolean freeze) {
        this.freezeHunger = freeze;
        saveConfig();
    }

    public void setWhitelistMode(boolean whitelistMode) {
        this.whitelistMode = whitelistMode;
        saveConfig();
        if (waitingActive) updatePlayerCount();
    }

    public void setShowNamesWhenMissingAtMost(int v) {
        this.showNamesWhenMissingAtMost = Math.max(0, v);
        saveConfig();
        if (waitingActive) updatePlayerCount();
    }

    public void setMaxNamesToShow(int v) {
        this.maxNamesToShow = Math.max(0, v);
        saveConfig();
        if (waitingActive) updatePlayerCount();
    }

    public void setWaitingText(String text) {
        this.waitingText = text == null || text.isBlank() ? "Esperando jugadores..." : text;
        saveConfig();
        broadcastUiConfig();
    }

    public void setWaitingTextColor(int color) {
        this.waitingTextColor = color;
        saveConfig();
        broadcastUiConfig();
    }

    public void setWaitingTextScale(float scale) {
        this.waitingTextScale = Float.isFinite(scale) && scale > 0.0f ? scale : 1.0f;
        saveConfig();
        broadcastUiConfig();
    }

    public void setWaitingTextPosition(int x, int y) {
        this.waitingTextX = x;
        this.waitingTextY = y;
        saveConfig();
        broadcastUiConfig();
    }

    public void setPlayerCountPosition(int x, int y) {
        this.playerCountX = x;
        this.playerCountY = y;
        saveConfig();
        broadcastUiConfig();
    }

    public void setMissingTextPosition(int x, int y) {
        this.missingTextX = x;
        this.missingTextY = y;
        saveConfig();
        broadcastUiConfig();
    }

    public void setEscTextPosition(int x, int y) {
        this.escTextX = x;
        this.escTextY = y;
        saveConfig();
        broadcastUiConfig();
    }

    public void setPlayerCountColors(int currentColor, int requiredColor) {
        this.playerCurrentColor = currentColor;
        this.playerRequiredColor = requiredColor;
        saveConfig();
        broadcastUiConfig();
    }

    public void addExemptPlayer(UUID id) {
        exemptPlayers.add(id);
        saveConfig();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public void removeExemptPlayer(UUID id) {
        exemptPlayers.remove(id);
        saveConfig();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public boolean isPlayerExempt(UUID id) {
        return exemptPlayers.contains(id);
    }

    public void clearExemptPlayers() {
        exemptPlayers.clear();
        saveConfig();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public Set<UUID> getExemptPlayers() {
        return Set.copyOf(exemptPlayers);
    }

    private Map<UUID, String> expectedWhitelistPlayers(MinecraftServer server) {
        Map<UUID, String> expected = new HashMap<>();
        for (WhitelistEntry entry : server.getPlayerManager().getWhitelist().values()) {
            if (!(((ServerConfigEntryAccessor) entry).waitingscreen$getKey() instanceof GameProfile profile)) continue;
            UUID id = profile.getId();
            if (id == null || isPlayerExempt(id) || server.getPermissionLevel(profile) >= 2) continue;
            String name = profile.getName();
            expected.put(id, name == null || name.isBlank() ? id.toString() : name);
        }
        return expected;
    }

    private void updatePlayerCount() {
        if (!waitingActive) return;

        MinecraftServer server = getServerOrWarn("update player count");
        if (server == null) return;

        Map<UUID, String> expected = whitelistMode ? expectedWhitelistPlayers(server) : Map.of();
        boolean useWhitelist = !expected.isEmpty();
        boolean requiredChanged = false;

        if (useWhitelist && requiredPlayers > 0 && expected.size() != requiredPlayers) {
            requiredPlayers = expected.size();
            requiredChanged = true;
        }

        int count = 0;
        Set<UUID> present = new HashSet<>();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (isExemptForClient(p)) continue;
            if (useWhitelist && !expected.containsKey(p.getUuid())) continue;
            present.add(p.getUuid());
            count++;
        }

        List<String> missing = new ArrayList<>();
        for (Map.Entry<UUID, String> e : expected.entrySet()) {
            if (!present.contains(e.getKey())) missing.add(e.getValue());
        }
        missing.sort(String.CASE_INSENSITIVE_ORDER);

        List<String> shown;
        int more;
        if (!missing.isEmpty() && missing.size() <= showNamesWhenMissingAtMost && maxNamesToShow > 0) {
            int s = Math.min(maxNamesToShow, missing.size());
            shown = List.copyOf(missing.subList(0, s));
            more = missing.size() - s;
        } else {
            shown = List.of();
            more = 0;
        }

        if (!shown.equals(lastShownMissing) || more != lastMissingMore) {
            lastShownMissing = shown;
            lastMissingMore = more;
            NetworkHandler.broadcastMissingNames(server, shown, more);
        }

        if (count != currentPlayers || requiredChanged) {
            currentPlayers = count;
            broadcastWaitingState();
        } else {
            resendChangedExemptStates(server);
        }

        stopWaitingIfFull();
    }

    private void resendChangedExemptStates(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            if (!Boolean.valueOf(isExemptForClient(p)).equals(sentExempt.get(p.getUuid()))) {
                sendWaitingStateToPlayer(p);
            }
        }
    }

    private void stopWaitingIfFull() {
        if (!keepScreenOnFull && requiredPlayers > 0 && currentPlayers >= requiredPlayers) {
            stopWaiting();
        }
    }

    private void broadcastUiConfig() {
        MinecraftServer server = getServerOrWarn("broadcast UI config");
        if (server == null) return;

        NetworkHandler.broadcastUiConfig(
                server,
                waitingText, waitingTextColor, waitingTextScale,
                waitingTextX, waitingTextY, playerCountX, playerCountY,
                missingTextX, missingTextY, escTextX, escTextY,
                playerCurrentColor, playerRequiredColor
        );
    }

    private void broadcastWaitingState() {
        MinecraftServer server = getServerOrWarn("broadcast waiting state");
        if (server == null) return;

        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            sendWaitingStateToPlayer(player);
        }
    }

    private void broadcastScreenChange() {
        MinecraftServer server = getServerOrWarn("broadcast screen change");
        if (server == null) return;

        NetworkHandler.broadcastScreenChange(server, currentScreen);
    }

    public void sendWaitingStateToPlayer(ServerPlayerEntity player) {
        boolean exempt = isExemptForClient(player);
        sentExempt.put(player.getUuid(), exempt);

        NetworkHandler.sendWaitingState(
                player,
                waitingActive,
                currentPlayers,
                requiredPlayers,
                currentScreen,
                allowEscMenu,
                exempt,
                blockChat
        );
    }

    private boolean isExemptForClient(ServerPlayerEntity player) {
        return player.hasPermissionLevel(2) || isPlayerExempt(player.getUuid());
    }

    private record Anchor(RegistryKey<World> world, double x, double z) {
    }
}
