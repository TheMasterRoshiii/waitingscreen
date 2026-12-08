package com.me.master.waitingscreen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.me.master.waitingscreen.command.WaitingScreenCommands;
import com.me.master.waitingscreen.mixin.StoredUserEntryAccessor;
import com.me.master.waitingscreen.network.NetworkHandler;
import com.me.master.waitingscreen.util.NetworkLimits;
import com.me.master.waitingscreen.util.WaitingScreenUtil;
import com.mojang.authlib.GameProfile;
import lombok.Getter;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.UserWhiteListEntry;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.CommandEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod("waitingscreen")
public class Waitingscreen {
    public static final String MOD_ID = "waitingscreen";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final int SETTINGS_SCHEMA_VERSION = 1;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    @Getter
    private static Waitingscreen instance;

    @Getter
    private volatile boolean waitingActive = false;

    @Getter
    private int requiredPlayers = 4;

    @Getter
    private int configuredRequiredPlayers = 4;

    @Getter
    private int currentPlayers = 0;

    @Getter
    private String currentScreen = "default";

    @Getter
    private boolean allowEscMenu = true;

    @Getter
    private boolean blockChat = false;

    @Getter
    private boolean protectPlayers = true;

    @Getter
    private boolean blockInteractions = true;

    @Getter
    private boolean freezeHunger = true;

    @Getter
    private boolean whitelistMode = true;

    @Getter
    private int showNamesWhenMissingAtMost = 5;

    @Getter
    private int maxNamesToShow = 3;

    @Getter
    private String waitingText = "Esperando jugadores...";

    @Getter
    private int waitingTextColor = 0xFFFFFFFF;

    @Getter
    private float waitingTextScale = 1.0f;

    @Getter
    private float playerCountScale = 3.0f;

    @Getter
    private int waitingTextX = 0;

    @Getter
    private int waitingTextY = 100;

    @Getter
    private int playerCountX = 0;

    @Getter
    private int playerCountY = 20;

    @Getter
    private int missingTextX = 0;

    @Getter
    private int missingTextY = 120;

    @Getter
    private int escTextX = 0;

    @Getter
    private int escTextY = -30;

    @Getter
    private int playerCurrentColor = 0xFFFFFFFF;

    @Getter
    private int playerRequiredColor = 0xFFFFFFFF;

    private final Set<UUID> exemptPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> opsBypassExemption = ConcurrentHashMap.newKeySet();
    private final Map<String, byte[]> serverImageCache = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> lastKnownOpStatus = new ConcurrentHashMap<>();
    private final Map<UUID, Anchor> anchors = new HashMap<>();
    private final JsonObject defaultSettings;
    private volatile MinecraftServer currentServer = null;
    private int tickCounter = 0;
    private static final int UPDATE_INTERVAL = 20;

    private volatile Map<UUID, String> cachedExpected = Map.of();

    private volatile List<String> lastShownMissing = List.of();
    private volatile int lastMissingMore = 0;

    public Waitingscreen() {
        instance = this;
        defaultSettings = settingsJson();
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        modEventBus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("Initializing Waiting Screen Mod");
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            NetworkHandler.registerPackets();
            LOGGER.info("Waiting Screen Mod initialized");
        });
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        WaitingScreenCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        this.currentServer = event.getServer();
        loadSettings();
        LOGGER.info("Server starting - loading images");
        loadServerImages();
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        this.currentServer = null;
        this.waitingActive = false;
        this.currentPlayers = 0;
        this.lastKnownOpStatus.clear();
        this.serverImageCache.clear();
        this.anchors.clear();
        this.cachedExpected = Map.of();
        this.lastShownMissing = List.of();
        this.lastMissingMore = 0;
        LOGGER.info("Server stopped");
    }

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        sendAllImagesToPlayer(player);
        sendFullStateToPlayer(player);

        if (waitingActive) {
            anchorPlayer(player);
            updatePlayerCount();
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            lastKnownOpStatus.remove(player.getUUID());
            anchors.remove(player.getUUID());
        }
        if (waitingActive) {
            updatePlayerCount();
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!waitingActive) return;

        anchorPlayer(player);
        sendFullStateToPlayer(player);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (waitingActive && event.getEntity() instanceof ServerPlayer player) {
            anchorPlayer(player);
        }
    }

    @SubscribeEvent
    public void onServerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        if (blockChat && WaitingScreenUtil.shouldRestrictPlayer(player)) {
            player.sendSystemMessage(Component.translatable("waitingscreen.chat_blocked").withStyle(ChatFormatting.RED));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onCommand(CommandEvent event) {
        CommandSourceStack source = event.getParseResults().getContext().getSource();
        if (source.getEntity() instanceof ServerPlayer player && !player.hasPermissions(2)
                && WaitingScreenUtil.shouldRestrictPlayer(player)) {
            source.sendFailure(Component.translatable("waitingscreen.commands_blocked"));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = currentServer;
        if (!waitingActive || server == null) return;

        enforceAnchors(server);

        tickCounter++;
        if (tickCounter >= UPDATE_INTERVAL) {
            tickCounter = 0;
            updatePlayerCount();
            checkOpStatusChanges();
        }
    }

    private void sendFullStateToPlayer(ServerPlayer player) {
        sendWaitingStateToPlayer(player);
        NetworkHandler.sendMissingNames(player, lastShownMissing, lastMissingMore);
        NetworkHandler.sendUiConfig(
                player,
                waitingText, waitingTextColor, waitingTextScale, playerCountScale,
                waitingTextX, waitingTextY, playerCountX, playerCountY,
                missingTextX, missingTextY, escTextX, escTextY,
                playerCurrentColor, playerRequiredColor
        );
    }

    private void anchorPlayer(ServerPlayer player) {
        anchors.put(player.getUUID(), new Anchor(player.level().dimension(), player.getX(), player.getZ()));
    }

    private void enforceAnchors(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!WaitingScreenUtil.shouldRestrictPlayer(player)) {
                anchors.remove(player.getUUID());
                continue;
            }
            if (player.isDeadOrDying()) continue;
            if (player.isPassenger()) {
                player.stopRiding();
            }
            Anchor anchor = anchors.get(player.getUUID());
            if (anchor == null || !anchor.dimension().equals(player.level().dimension())) {
                anchorPlayer(player);
                continue;
            }
            double dx = player.getX() - anchor.x();
            double dz = player.getZ() - anchor.z();
            if (dx * dx + dz * dz > 1.0D) {
                player.connection.teleport(anchor.x(), player.getY(), anchor.z(), player.getYRot(), player.getXRot());
            }
        }
    }

    private void checkOpStatusChanges() {
        if (!waitingActive || currentServer == null) return;

        for (ServerPlayer player : currentServer.getPlayerList().getPlayers()) {
            UUID id = player.getUUID();
            boolean currentOp = player.hasPermissions(2);
            Boolean lastOp = lastKnownOpStatus.get(id);

            if (lastOp == null || lastOp != currentOp) {
                lastKnownOpStatus.put(id, currentOp);
                sendFullStateToPlayer(player);
                LOGGER.debug("OP status changed for {}: {} -> {}", player.getName().getString(), lastOp, currentOp);
            }
        }
    }

    private void loadServerImages() {
        File dir = new File("config/waitingscreens/");
        if (!dir.exists()) {
            boolean created = dir.mkdirs();
            if (created) {
                LOGGER.info("Created config/waitingscreens/ directory");
            } else {
                LOGGER.error("Failed to create config/waitingscreens/ directory");
                return;
            }
        }

        File[] files = dir.listFiles((d, name) -> {
            String lower = name.toLowerCase();
            return lower.endsWith(".png") || lower.endsWith(".jpg") ||
                    lower.endsWith(".jpeg") || lower.endsWith(".webp") ||
                    lower.endsWith(".bmp") || lower.endsWith(".gif");
        });

        serverImageCache.clear();

        if (files == null || files.length == 0) {
            LOGGER.error("=================================================");
            LOGGER.error("NO IMAGES FOUND IN config/waitingscreens/");
            LOGGER.error("Example: config/waitingscreens/default.png");
            LOGGER.error("=================================================");
            return;
        }

        int successCount = 0;
        int failCount = 0;

        for (File file : files) {
            try {
                String name = file.getName().substring(0, file.getName().lastIndexOf('.'));
                BufferedImage image = ImageIO.read(file);

                if (image == null) {
                    LOGGER.error("Failed to read image: {} - Unsupported format or corrupted", file.getName());
                    failCount++;
                    continue;
                }

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "PNG", baos);
                byte[] imageData = baos.toByteArray();

                if (imageData.length == 0) {
                    LOGGER.error("Image {} converted to 0 bytes - Skipping", file.getName());
                    failCount++;
                    continue;
                }
                if (imageData.length > NetworkLimits.MAX_IMAGE_BYTES) {
                    LOGGER.error("Image {} exceeds the configured maximum of {} bytes",
                            file.getName(), NetworkLimits.MAX_IMAGE_BYTES);
                    failCount++;
                    continue;
                }

                serverImageCache.put(name, imageData);
                successCount++;

                if (successCount == 1) {
                    LOGGER.info("✓ Loaded image: {} ({}x{}, {} KB)", name, image.getWidth(), image.getHeight(), imageData.length / 1024);
                }

            } catch (IOException e) {
                LOGGER.error("Failed to load/convert image: {}", file.getName(), e);
                failCount++;
            } catch (Exception e) {
                LOGGER.error("Unexpected error processing image: {}", file.getName(), e);
                failCount++;
            }
        }

        if (successCount > 1) {
            LOGGER.info("✓ Loaded {} more images", successCount - 1);
        }

        if (failCount > 0) {
            LOGGER.warn("Failed to load {} image(s)", failCount);
        }
    }

    private void sendAllImagesToPlayer(ServerPlayer player) {
        serverImageCache.forEach((name, data) ->
                NetworkHandler.sendImageData(player, name, data));
    }

    private MinecraftServer getServerOrWarn(String operation) {
        MinecraftServer server = this.currentServer;
        if (server == null) LOGGER.warn("Attempted to {} while server is null", operation);
        return server;
    }

    private void broadcastAllImages() {
        MinecraftServer server = getServerOrWarn("broadcast images");
        if (server == null) return;
        serverImageCache.forEach((name, data) -> NetworkHandler.broadcastImageData(server, name, data));
    }

    public void startWaiting(int required) {
        try {
            configuredRequiredPlayers = Math.max(0, required);
            requiredPlayers = configuredRequiredPlayers;
            waitingActive = true;
            currentPlayers = 0;
            saveSettings();

            MinecraftServer server = this.currentServer;
            anchors.clear();
            if (server != null) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    if (WaitingScreenUtil.shouldRestrictPlayer(player)) {
                        anchorPlayer(player);
                    }
                }
            }

            updatePlayerCount();
            broadcastWaitingState();
            broadcastUiConfig();

            LOGGER.info("Waiting started - required: {}, mode: {}", requiredPlayers, whitelistMode ? "whitelist" : "count");
        } catch (RuntimeException e) {
            waitingActive = false;
            anchors.clear();
            LOGGER.error("Failed to start waiting, reverting state", e);
            throw e;
        }
    }

    public void stopWaiting() {
        waitingActive = false;
        currentPlayers = 0;
        lastShownMissing = List.of();
        lastMissingMore = 0;
        anchors.clear();

        boolean wasEscDisabled = !allowEscMenu;
        if (wasEscDisabled) {
            allowEscMenu = true;
            saveSettings();
            LOGGER.info("ESC menu re-enabled automatically after stopping");
        }

        broadcastWaitingState();

        MinecraftServer server = this.currentServer;
        if (server != null) {
            NetworkHandler.broadcastMissingNames(server, List.of(), 0);
        }
    }

    public boolean changeScreen(String name) {
        if (!serverImageCache.containsKey(name)) return false;
        currentScreen = name;
        saveSettings();
        broadcastScreenChange();
        return true;
    }

    public void reloadScreens() {
        loadServerImages();
        broadcastAllImages();
    }

    public String[] getAvailableScreens() {
        return serverImageCache.keySet().toArray(new String[0]);
    }

    public void setRequiredPlayers(int count) {
        this.configuredRequiredPlayers = Math.max(0, count);
        this.requiredPlayers = this.configuredRequiredPlayers;
        saveSettings();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public void setAllowEscMenu(boolean allow) {
        this.allowEscMenu = allow;
        saveSettings();
        broadcastWaitingState();
    }

    public void setBlockChat(boolean blockChat) {
        this.blockChat = blockChat;
        saveSettings();
        broadcastWaitingState();
    }

    public void setProtectPlayers(boolean protectPlayers) {
        this.protectPlayers = protectPlayers;
        saveSettings();
    }

    public void setBlockInteractions(boolean blockInteractions) {
        this.blockInteractions = blockInteractions;
        saveSettings();
    }

    public void setFreezeHunger(boolean freezeHunger) {
        this.freezeHunger = freezeHunger;
        saveSettings();
    }

    public void setWhitelistMode(boolean whitelistMode) {
        this.whitelistMode = whitelistMode;
        saveSettings();
        if (waitingActive) updatePlayerCount();
    }

    public void setShowNamesWhenMissingAtMost(int v) {
        this.showNamesWhenMissingAtMost = Math.max(0, v);
        saveSettings();
        if (waitingActive) updatePlayerCount();
    }

    public void setMaxNamesToShow(int v) {
        this.maxNamesToShow = Math.max(0, v);
        saveSettings();
        if (waitingActive) updatePlayerCount();
    }

    public void setWaitingText(String text) {
        this.waitingText = text;
        broadcastUiConfig();
    }

    public void setWaitingTextColor(int color) {
        this.waitingTextColor = color;
        broadcastUiConfig();
    }

    public void setWaitingTextScale(float scale) {
        this.waitingTextScale = scale;
        broadcastUiConfig();
    }

    public void setPlayerCountScale(float scale) {
        this.playerCountScale = scale;
        broadcastUiConfig();
    }

    public void setWaitingTextPosition(int x, int y) {
        this.waitingTextX = x;
        this.waitingTextY = y;
        broadcastUiConfig();
    }

    public void setPlayerCountPosition(int x, int y) {
        this.playerCountX = x;
        this.playerCountY = y;
        broadcastUiConfig();
    }

    public void setMissingTextPosition(int x, int y) {
        this.missingTextX = x;
        this.missingTextY = y;
        broadcastUiConfig();
    }

    public void setEscTextPosition(int x, int y) {
        this.escTextX = x;
        this.escTextY = y;
        broadcastUiConfig();
    }

    public void setPlayerCountColors(int currentColor, int requiredColor) {
        this.playerCurrentColor = currentColor;
        this.playerRequiredColor = requiredColor;
        broadcastUiConfig();
    }

    public void addExemptPlayer(UUID id) {
        exemptPlayers.add(id);
        saveSettings();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public void removeExemptPlayer(UUID id) {
        exemptPlayers.remove(id);
        saveSettings();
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
        saveSettings();
        if (waitingActive) {
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public Set<UUID> getExemptPlayers() {
        return new HashSet<>(exemptPlayers);
    }

    public void addOpBypass(UUID id) {
        opsBypassExemption.add(id);
        saveSettings();
        refreshPlayerState(id);
    }

    public void removeOpBypass(UUID id) {
        opsBypassExemption.remove(id);
        saveSettings();
        refreshPlayerState(id);
    }

    private void refreshPlayerState(UUID id) {
        if (!waitingActive) return;
        MinecraftServer server = this.currentServer;
        if (server == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) {
            sendWaitingStateToPlayer(player);
        }
        updatePlayerCount();
    }

    public boolean hasOpBypass(UUID id) {
        return opsBypassExemption.contains(id);
    }

    public Set<UUID> getOpsBypassExemption() {
        return new HashSet<>(opsBypassExemption);
    }

    private Map<UUID, String> resolveExpectedPlayers(MinecraftServer server) {
        try {
            Map<UUID, String> expected = new LinkedHashMap<>();
            for (UserWhiteListEntry entry : server.getPlayerList().getWhiteList().getEntries()) {
                if (!(((StoredUserEntryAccessor) (Object) entry).waitingscreen$getUser() instanceof GameProfile profile)) continue;
                UUID id = profile.getId();
                if (id == null) continue;
                boolean operatorExempt = server.getProfilePermissions(profile) >= 2 && !hasOpBypass(id);
                if (operatorExempt || isPlayerExempt(id)) continue;
                expected.put(id, Objects.requireNonNullElse(profile.getName(), id.toString()));
            }
            cachedExpected = Map.copyOf(expected);
        } catch (RuntimeException e) {
            LOGGER.error("Failed to read the server whitelist, keeping the previous one", e);
        }
        return cachedExpected;
    }

    private void updatePlayerCount() {
        if (!waitingActive) return;

        MinecraftServer server = getServerOrWarn("update player count");
        if (server == null) return;

        List<ServerPlayer> online = server.getPlayerList().getPlayers().stream()
                .filter(player -> !player.hasDisconnected())
                .toList();
        Map<UUID, String> expected = whitelistMode ? resolveExpectedPlayers(server) : Map.of();

        int count;
        int required;
        List<String> missing = new ArrayList<>();

        if (expected.isEmpty()) {
            count = (int) online.stream().filter(player -> !WaitingScreenUtil.isExempt(player)).count();
            required = configuredRequiredPlayers;
        } else {
            Set<UUID> present = new HashSet<>();
            for (ServerPlayer player : online) {
                if (expected.containsKey(player.getUUID())) {
                    present.add(player.getUUID());
                }
            }
            count = present.size();
            expected.forEach((id, name) -> {
                if (!present.contains(id)) missing.add(name);
            });
            missing.sort(String.CASE_INSENSITIVE_ORDER);
            required = configuredRequiredPlayers == 0 ? 0 : expected.size();
        }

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

        if (count != currentPlayers || required != requiredPlayers) {
            currentPlayers = count;
            requiredPlayers = required;
            broadcastWaitingState();
        }

        if (requiredPlayers > 0 && currentPlayers >= requiredPlayers) {
            stopWaiting();
        }
    }

    private void broadcastUiConfig() {
        saveSettings();
        MinecraftServer server = getServerOrWarn("broadcast UI config");
        if (server == null) return;

        NetworkHandler.broadcastUiConfig(
                server,
                waitingText, waitingTextColor, waitingTextScale, playerCountScale,
                waitingTextX, waitingTextY, playerCountX, playerCountY,
                missingTextX, missingTextY, escTextX, escTextY,
                playerCurrentColor, playerRequiredColor
        );
    }

    private void broadcastWaitingState() {
        MinecraftServer server = getServerOrWarn("broadcast waiting state");
        if (server == null) return;

        NetworkHandler.broadcastWaitingState(
                server,
                waitingActive,
                currentPlayers,
                requiredPlayers,
                currentScreen,
                allowEscMenu,
                blockChat,
                WaitingScreenUtil::isExempt
        );
    }

    private void broadcastScreenChange() {
        MinecraftServer server = getServerOrWarn("broadcast screen change");
        if (server == null) return;

        NetworkHandler.broadcastScreenChange(server, currentScreen);
    }

    public void sendWaitingStateToPlayer(ServerPlayer player) {
        NetworkHandler.sendWaitingState(
                player,
                waitingActive,
                currentPlayers,
                requiredPlayers,
                currentScreen,
                allowEscMenu,
                WaitingScreenUtil.isExempt(player),
                blockChat
        );
    }

    private Path settingsPath() {
        return FMLPaths.CONFIGDIR.get().resolve(MOD_ID + ".json");
    }

    private JsonObject settingsJson() {
        JsonObject json = new JsonObject();
        json.addProperty("schemaVersion", SETTINGS_SCHEMA_VERSION);
        json.addProperty("requiredPlayers", configuredRequiredPlayers);
        json.addProperty("currentScreen", currentScreen);
        json.addProperty("allowEscMenu", allowEscMenu);
        json.addProperty("blockChat", blockChat);
        json.addProperty("protectPlayers", protectPlayers);
        json.addProperty("blockInteractions", blockInteractions);
        json.addProperty("freezeHunger", freezeHunger);
        json.addProperty("whitelistMode", whitelistMode);
        json.addProperty("showNamesWhenMissingAtMost", showNamesWhenMissingAtMost);
        json.addProperty("maxNamesToShow", maxNamesToShow);
        json.addProperty("waitingText", waitingText);
        json.addProperty("waitingTextColor", waitingTextColor);
        json.addProperty("waitingTextScale", waitingTextScale);
        json.addProperty("playerCountScale", playerCountScale);
        json.addProperty("waitingTextX", waitingTextX);
        json.addProperty("waitingTextY", waitingTextY);
        json.addProperty("playerCountX", playerCountX);
        json.addProperty("playerCountY", playerCountY);
        json.addProperty("missingTextX", missingTextX);
        json.addProperty("missingTextY", missingTextY);
        json.addProperty("escTextX", escTextX);
        json.addProperty("escTextY", escTextY);
        json.addProperty("playerCurrentColor", playerCurrentColor);
        json.addProperty("playerRequiredColor", playerRequiredColor);
        json.add("exemptPlayers", uuidArray(exemptPlayers));
        json.add("opBypass", uuidArray(opsBypassExemption));
        return json;
    }

    private static JsonArray uuidArray(Set<UUID> ids) {
        JsonArray array = new JsonArray();
        ids.forEach(id -> array.add(id.toString()));
        return array;
    }

    private static void readUuids(JsonObject json, String key, Set<UUID> target) {
        target.clear();
        for (JsonElement element : json.getAsJsonArray(key)) {
            target.add(UUID.fromString(element.getAsString()));
        }
    }

    private void applySettings(JsonObject json) {
        if (json.get("schemaVersion").getAsInt() != SETTINGS_SCHEMA_VERSION) {
            throw new IllegalStateException("Unsupported settings schema version");
        }
        configuredRequiredPlayers = Math.max(0, json.get("requiredPlayers").getAsInt());
        requiredPlayers = configuredRequiredPlayers;
        currentScreen = json.get("currentScreen").getAsString();
        allowEscMenu = json.get("allowEscMenu").getAsBoolean();
        blockChat = json.get("blockChat").getAsBoolean();
        protectPlayers = json.get("protectPlayers").getAsBoolean();
        blockInteractions = json.get("blockInteractions").getAsBoolean();
        freezeHunger = json.get("freezeHunger").getAsBoolean();
        whitelistMode = json.get("whitelistMode").getAsBoolean();
        showNamesWhenMissingAtMost = Math.max(0, json.get("showNamesWhenMissingAtMost").getAsInt());
        maxNamesToShow = Math.max(0, json.get("maxNamesToShow").getAsInt());
        waitingText = json.get("waitingText").getAsString();
        waitingTextColor = json.get("waitingTextColor").getAsInt();
        waitingTextScale = json.get("waitingTextScale").getAsFloat();
        playerCountScale = json.get("playerCountScale").getAsFloat();
        waitingTextX = json.get("waitingTextX").getAsInt();
        waitingTextY = json.get("waitingTextY").getAsInt();
        playerCountX = json.get("playerCountX").getAsInt();
        playerCountY = json.get("playerCountY").getAsInt();
        missingTextX = json.get("missingTextX").getAsInt();
        missingTextY = json.get("missingTextY").getAsInt();
        escTextX = json.get("escTextX").getAsInt();
        escTextY = json.get("escTextY").getAsInt();
        playerCurrentColor = json.get("playerCurrentColor").getAsInt();
        playerRequiredColor = json.get("playerRequiredColor").getAsInt();
        readUuids(json, "exemptPlayers", exemptPlayers);
        readUuids(json, "opBypass", opsBypassExemption);
    }

    private void loadSettings() {
        Path path = settingsPath();
        if (Files.exists(path)) {
            try {
                applySettings(JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject());
                return;
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Invalid settings file {}, restoring defaults", path, exception);
                try {
                    Files.copy(path, path.resolveSibling(path.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException copyException) {
                    LOGGER.error("Failed to back up settings file {}", path, copyException);
                }
                applySettings(defaultSettings);
            }
        }
        saveSettings();
    }

    private void saveSettings() {
        Path path = settingsPath();
        Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
        try {
            Files.createDirectories(path.getParent());
            Files.writeString(temporary, GSON.toJson(settingsJson()), StandardCharsets.UTF_8);
            Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            LOGGER.error("Failed to save settings to {}", path, exception);
        }
    }

    private record Anchor(ResourceKey<Level> dimension, double x, double z) {
    }
}
