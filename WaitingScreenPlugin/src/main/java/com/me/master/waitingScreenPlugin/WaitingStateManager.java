package com.me.master.waitingScreenPlugin;

import com.me.master.waitingScreenPlugin.network.NetworkHandler;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class WaitingStateManager {

    public static final String ADMIN_PERMISSION = "waitingscreen.admin";
    private static final int SCHEMA_VERSION = 1;
    private static final double MAX_DRIFT_SQ = 1.0;

    private final WaitingScreenPlugin plugin;
    private final Path configPath;

    @Getter private volatile boolean waitingActive = false;
    @Getter private int requiredPlayers = 4;
    @Getter private int effectiveRequired = 4;
    @Getter private int currentPlayers = 0;
    @Getter private String currentScreen = "default";
    @Getter private boolean allowEscMenu = true;

    @Getter private volatile boolean blockChat = false;
    @Getter private volatile boolean protectPlayers = true;
    @Getter private volatile boolean blockInteractions = true;
    @Getter private volatile boolean freezeHunger = true;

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
    private final Set<UUID> imagesSent = new HashSet<>();
    private final Map<UUID, Boolean> sentExempt = new HashMap<>();
    private final Map<UUID, Location> anchors = new HashMap<>();
    private Map<UUID, String> whitelistCache = Map.of();
    private int tickCounter = 0;

    private volatile List<String> lastShownMissing = List.of();
    private volatile int lastMissingMore = 0;

    public WaitingStateManager(WaitingScreenPlugin plugin) {
        this.plugin = plugin;
        this.configPath = plugin.getDataFolder().toPath().resolve("config.yml");
        loadConfig();
        loadImages();
    }

    public void startTicker() {
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    private void tick() {
        if (!waitingActive) return;
        enforceAnchors();
        if (++tickCounter % 20 != 0) return;
        updatePlayerCount();
        syncExemptFlags();
    }

    public void shutdown() {
        if (waitingActive) stopWaiting();
        saveConfig();
    }

    private void loadConfig() {
        if (!Files.exists(configPath)) {
            saveConfig();
            return;
        }
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.loadFromString(Files.readString(configPath, StandardCharsets.UTF_8));
            int schema = y.getInt("schema-version", -1);
            if (schema < 1 || schema > SCHEMA_VERSION) throw new InvalidConfigurationException("Unsupported schema-version " + schema);
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            log.error("Invalid config {}, resetting to defaults", configPath, e);
            try {
                Files.copy(configPath, configPath.resolveSibling(configPath.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                log.error("Failed to back up broken config", ex);
            }
            saveConfig();
            return;
        }
        requiredPlayers = Math.max(0, y.getInt("required-players", requiredPlayers));
        currentScreen = y.getString("current-screen", currentScreen);
        allowEscMenu = y.getBoolean("allow-esc-menu", allowEscMenu);
        blockChat = y.getBoolean("block-chat", blockChat);
        protectPlayers = y.getBoolean("protect-players", protectPlayers);
        blockInteractions = y.getBoolean("block-interactions", blockInteractions);
        freezeHunger = y.getBoolean("freeze-hunger", freezeHunger);
        whitelistMode = y.getBoolean("whitelist-mode", whitelistMode);
        showNamesWhenMissingAtMost = Math.max(0, y.getInt("missing-names.show-at-most", showNamesWhenMissingAtMost));
        maxNamesToShow = Math.max(0, y.getInt("missing-names.max", maxNamesToShow));
        waitingText = y.getString("ui.text", waitingText);
        waitingTextColor = y.getInt("ui.color", waitingTextColor);
        float scale = (float) y.getDouble("ui.scale", waitingTextScale);
        if (Float.isFinite(scale) && scale >= 0.05f && scale <= 20.0f) waitingTextScale = scale;
        waitingTextX = y.getInt("ui.pos.waitingtext.x", waitingTextX);
        waitingTextY = y.getInt("ui.pos.waitingtext.y", waitingTextY);
        playerCountX = y.getInt("ui.pos.playercount.x", playerCountX);
        playerCountY = y.getInt("ui.pos.playercount.y", playerCountY);
        missingTextX = y.getInt("ui.pos.missing.x", missingTextX);
        missingTextY = y.getInt("ui.pos.missing.y", missingTextY);
        escTextX = y.getInt("ui.pos.esc.x", escTextX);
        escTextY = y.getInt("ui.pos.esc.y", escTextY);
        playerCurrentColor = y.getInt("ui.player-current-color", playerCurrentColor);
        playerRequiredColor = y.getInt("ui.player-required-color", playerRequiredColor);
        exemptPlayers.clear();
        for (String s : y.getStringList("exempt-players")) {
            try {
                exemptPlayers.add(UUID.fromString(s));
            } catch (IllegalArgumentException e) {
                log.warn("Ignoring invalid exempt UUID: {}", s);
            }
        }
    }

    private void saveConfig() {
        YamlConfiguration y = new YamlConfiguration();
        y.set("schema-version", SCHEMA_VERSION);
        y.set("required-players", requiredPlayers);
        y.set("current-screen", currentScreen);
        y.set("allow-esc-menu", allowEscMenu);
        y.set("block-chat", blockChat);
        y.set("protect-players", protectPlayers);
        y.set("block-interactions", blockInteractions);
        y.set("freeze-hunger", freezeHunger);
        y.set("whitelist-mode", whitelistMode);
        y.set("missing-names.show-at-most", showNamesWhenMissingAtMost);
        y.set("missing-names.max", maxNamesToShow);
        y.set("ui.text", waitingText);
        y.set("ui.color", waitingTextColor);
        y.set("ui.scale", (double) waitingTextScale);
        y.set("ui.pos.waitingtext.x", waitingTextX);
        y.set("ui.pos.waitingtext.y", waitingTextY);
        y.set("ui.pos.playercount.x", playerCountX);
        y.set("ui.pos.playercount.y", playerCountY);
        y.set("ui.pos.missing.x", missingTextX);
        y.set("ui.pos.missing.y", missingTextY);
        y.set("ui.pos.esc.x", escTextX);
        y.set("ui.pos.esc.y", escTextY);
        y.set("ui.player-current-color", playerCurrentColor);
        y.set("ui.player-required-color", playerRequiredColor);
        y.set("exempt-players", exemptPlayers.stream().map(UUID::toString).sorted().toList());
        try {
            Files.createDirectories(configPath.getParent());
            Path tmp = configPath.resolveSibling(configPath.getFileName() + ".tmp");
            Files.writeString(tmp, y.saveToString(), StandardCharsets.UTF_8);
            Files.move(tmp, configPath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Failed to save config {}", configPath, e);
        }
    }

    private void loadImages() {
        File dir = new File(plugin.getDataFolder(), "screens");
        if (!dir.exists()) dir.mkdirs();

        File[] files = dir.listFiles((d, name) -> {
            String l = name.toLowerCase(Locale.ROOT);
            return l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg")
                    || l.endsWith(".webp") || l.endsWith(".bmp") || l.endsWith(".gif");
        });

        serverImageCache.clear();

        if (files == null || files.length == 0) {
            log.error("NO IMAGES FOUND IN {}", dir.getAbsolutePath());
            return;
        }

        for (File f : files) {
            try {
                processImageFile(f);
            } catch (IOException e) {
                log.error("Failed to load image: {}", f.getName(), e);
            }
        }

        if (!serverImageCache.containsKey(currentScreen) && !serverImageCache.isEmpty()) {
            currentScreen = new TreeSet<>(serverImageCache.keySet()).first();
        }
    }

    private void processImageFile(File file) throws IOException {
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot <= 0) throw new IOException("Invalid filename: " + name);
        String baseName = name.substring(0, dot);
        BufferedImage image = ImageIO.read(file);
        if (image == null) throw new IOException("Unsupported format: " + name);
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "PNG", baos)) throw new IOException("Failed to write PNG");
            serverImageCache.put(baseName, baos.toByteArray());
        }
    }

    private void sendImagesIfNeeded(Player player) {
        if (imagesSent.add(player.getUniqueId())) NetworkHandler.sendAllImages(player, serverImageCache);
    }

    public void startWaiting() {
        startWaiting(requiredPlayers);
    }

    public void startWaiting(int required) {
        requiredPlayers = Math.max(0, required);
        saveConfig();
        waitingActive = true;
        currentPlayers = 0;
        tickCounter = 0;
        anchors.clear();
        for (Player p : Bukkit.getOnlinePlayers()) {
            sendImagesIfNeeded(p);
            anchor(p);
        }
        updatePlayerCount();
        broadcastWaitingState();
        broadcastUiConfig();
    }

    public void stopWaiting() {
        waitingActive = false;
        currentPlayers = 0;
        anchors.clear();
        lastShownMissing = List.of();
        lastMissingMore = 0;
        broadcastWaitingState();
        NetworkHandler.broadcastMissingNames(List.of(), 0);
    }

    public boolean changeScreen(String name) {
        if (!serverImageCache.containsKey(name)) return false;
        currentScreen = name;
        saveConfig();
        NetworkHandler.broadcastScreenChange(currentScreen);
        return true;
    }

    public void reloadScreens() {
        String previous = currentScreen;
        loadImages();
        imagesSent.clear();
        for (Player p : Bukkit.getOnlinePlayers()) sendImagesIfNeeded(p);
        if (!currentScreen.equals(previous)) {
            saveConfig();
            NetworkHandler.broadcastScreenChange(currentScreen);
        }
    }

    public String[] getAvailableScreens() {
        return serverImageCache.keySet().toArray(new String[0]);
    }

    public void setRequiredPlayers(int count) {
        requiredPlayers = Math.max(0, count);
        saveConfig();
        if (waitingActive) updatePlayerCount();
    }

    public void setAllowEscMenu(boolean allow) { allowEscMenu = allow; saveConfig(); broadcastWaitingState(); }
    public void setBlockChat(boolean v) { blockChat = v; saveConfig(); }
    public void setProtectPlayers(boolean v) { protectPlayers = v; saveConfig(); }
    public void setBlockInteractions(boolean v) { blockInteractions = v; saveConfig(); }
    public void setFreezeHunger(boolean v) { freezeHunger = v; saveConfig(); }
    public void setWhitelistMode(boolean mode) { whitelistMode = mode; saveConfig(); if (waitingActive) updatePlayerCount(); }
    public void setShowNamesWhenMissingAtMost(int v) { showNamesWhenMissingAtMost = Math.max(0, v); saveConfig(); if (waitingActive) updatePlayerCount(); }
    public void setMaxNamesToShow(int v) { maxNamesToShow = Math.max(0, v); saveConfig(); if (waitingActive) updatePlayerCount(); }
    public void setWaitingText(String text) { waitingText = text; saveConfig(); broadcastUiConfig(); }
    public void setWaitingTextColor(int color) { waitingTextColor = color; saveConfig(); broadcastUiConfig(); }
    public void setWaitingTextScale(float scale) { waitingTextScale = scale; saveConfig(); broadcastUiConfig(); }
    public void setWaitingTextPosition(int x, int y) { waitingTextX = x; waitingTextY = y; saveConfig(); broadcastUiConfig(); }
    public void setPlayerCountPosition(int x, int y) { playerCountX = x; playerCountY = y; saveConfig(); broadcastUiConfig(); }
    public void setMissingTextPosition(int x, int y) { missingTextX = x; missingTextY = y; saveConfig(); broadcastUiConfig(); }
    public void setEscTextPosition(int x, int y) { escTextX = x; escTextY = y; saveConfig(); broadcastUiConfig(); }

    public void setPlayerCountColors(int current, int required) {
        playerCurrentColor = current;
        playerRequiredColor = required;
        saveConfig();
        broadcastUiConfig();
    }

    public void addExemptPlayer(UUID id) {
        exemptPlayers.add(id);
        saveConfig();
        anchors.remove(id);
        if (waitingActive) { updatePlayerCount(); broadcastWaitingState(); }
    }

    public void removeExemptPlayer(UUID id) {
        exemptPlayers.remove(id);
        saveConfig();
        Player p = Bukkit.getPlayer(id);
        if (p != null) anchor(p);
        if (waitingActive) { updatePlayerCount(); broadcastWaitingState(); }
    }

    public boolean isPlayerExempt(UUID id) { return exemptPlayers.contains(id); }

    public boolean isExempt(Player player) {
        return player.isOp() || player.hasPermission(ADMIN_PERMISSION) || exemptPlayers.contains(player.getUniqueId());
    }

    public boolean isRestricted(Player player) {
        return waitingActive && !isExempt(player);
    }

    public void clearExemptPlayers() {
        exemptPlayers.clear();
        saveConfig();
        if (waitingActive) {
            for (Player p : Bukkit.getOnlinePlayers()) anchor(p);
            updatePlayerCount();
            broadcastWaitingState();
        }
    }

    public Set<UUID> getExemptPlayers() { return Set.copyOf(exemptPlayers); }

    public void onPlayerJoin(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            sendImagesIfNeeded(player);
            sendWaitingStateToPlayer(player);
            sendUiConfigToPlayer(player);
            if (waitingActive) {
                NetworkHandler.sendMissingNames(player, lastShownMissing, lastMissingMore);
                anchor(player);
                updatePlayerCount();
            }
        }, 5L);
    }

    public void onPlayerQuit(Player player) {
        UUID id = player.getUniqueId();
        anchors.remove(id);
        sentExempt.remove(id);
        imagesSent.remove(id);
        if (waitingActive) Bukkit.getScheduler().runTask(plugin, this::updatePlayerCount);
    }

    public void onPlayerRespawn(Player player) {
        if (!waitingActive) return;
        sendWaitingStateToPlayer(player);
        NetworkHandler.sendMissingNames(player, lastShownMissing, lastMissingMore);
        sendUiConfigToPlayer(player);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) anchor(player);
        });
    }

    public void onPlayerChangedWorld(Player player) {
        anchor(player);
    }

    public void onPlayerTeleported(Player player, Location to) {
        if (!isRestricted(player) || to == null) return;
        anchors.put(player.getUniqueId(), to.clone());
    }

    public void resyncInventory(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.updateInventory();
        });
    }

    private void anchor(Player player) {
        if (!isRestricted(player)) {
            anchors.remove(player.getUniqueId());
            return;
        }
        if (player.isInsideVehicle()) player.leaveVehicle();
        anchors.put(player.getUniqueId(), player.getLocation().clone());
    }

    public Location clampToAnchor(Player player, Location to) {
        if (to == null || !isRestricted(player)) return null;
        Location a = anchors.get(player.getUniqueId());
        if (a == null || a.getWorld() == null || !a.getWorld().equals(to.getWorld())) return null;
        double dx = to.getX() - a.getX();
        double dz = to.getZ() - a.getZ();
        if (dx * dx + dz * dz <= MAX_DRIFT_SQ) return null;
        Location back = a.clone();
        back.setYaw(to.getYaw());
        back.setPitch(to.getPitch());
        return back;
    }

    private void enforceAnchors() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!isRestricted(p)) {
                anchors.remove(p.getUniqueId());
                continue;
            }
            if (p.isInsideVehicle()) p.leaveVehicle();
            Location a = anchors.get(p.getUniqueId());
            if (a == null || a.getWorld() == null || !a.getWorld().equals(p.getWorld())) {
                anchor(p);
                continue;
            }
            Location back = clampToAnchor(p, p.getLocation());
            if (back != null) p.teleport(back, PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
    }

    private void refreshWhitelist() {
        try {
            Map<UUID, String> m = new HashMap<>();
            for (OfflinePlayer op : Bukkit.getWhitelistedPlayers()) {
                UUID id = op.getUniqueId();
                if (id == null || op.isOp() || exemptPlayers.contains(id)) continue;
                String name = op.getName();
                m.put(id, name != null ? name : id.toString());
            }
            whitelistCache = Map.copyOf(m);
        } catch (RuntimeException e) {
            log.warn("Failed to read whitelist, keeping previous cache", e);
        }
    }

    private void updatePlayerCount() {
        if (!waitingActive) return;

        Collection<? extends Player> online = Bukkit.getOnlinePlayers();
        Map<UUID, String> expected = new HashMap<>();
        if (whitelistMode) {
            refreshWhitelist();
            expected.putAll(whitelistCache);
            for (Player p : online) if (isExempt(p)) expected.remove(p.getUniqueId());
        }

        int count = 0;
        List<String> missing = new ArrayList<>();
        if (!expected.isEmpty()) {
            Set<UUID> onlineIds = new HashSet<>();
            for (Player p : online) onlineIds.add(p.getUniqueId());
            for (Map.Entry<UUID, String> en : expected.entrySet()) {
                if (onlineIds.contains(en.getKey())) count++;
                else missing.add(en.getValue());
            }
            missing.sort(String.CASE_INSENSITIVE_ORDER);
        } else {
            for (Player p : online) if (!isExempt(p)) count++;
        }

        int required = requiredPlayers <= 0 ? 0 : (expected.isEmpty() ? requiredPlayers : expected.size());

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
            NetworkHandler.broadcastMissingNames(shown, more);
        }

        if (count != currentPlayers || required != effectiveRequired) {
            currentPlayers = count;
            effectiveRequired = required;
            broadcastWaitingState();
        }
        if (required > 0 && currentPlayers >= required) stopWaiting();
    }

    private void syncExemptFlags() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!Objects.equals(sentExempt.get(p.getUniqueId()), isExempt(p))) sendWaitingStateToPlayer(p);
        }
    }

    public void sendWaitingStateToPlayer(Player player) {
        boolean exempt = isExempt(player);
        sentExempt.put(player.getUniqueId(), exempt);
        NetworkHandler.sendWaitingState(player, waitingActive, currentPlayers, effectiveRequired, currentScreen, allowEscMenu, exempt);
    }

    private void sendUiConfigToPlayer(Player player) {
        NetworkHandler.sendUiConfig(player, waitingText, waitingTextColor, waitingTextScale,
                waitingTextX, waitingTextY, playerCountX, playerCountY,
                missingTextX, missingTextY, escTextX, escTextY,
                playerCurrentColor, playerRequiredColor);
    }

    private void broadcastWaitingState() {
        for (Player p : Bukkit.getOnlinePlayers()) sendWaitingStateToPlayer(p);
    }

    private void broadcastUiConfig() {
        for (Player p : Bukkit.getOnlinePlayers()) sendUiConfigToPlayer(p);
    }
}
