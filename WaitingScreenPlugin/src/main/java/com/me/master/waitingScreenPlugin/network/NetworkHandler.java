package com.me.master.waitingScreenPlugin.network;

import com.me.master.waitingScreenPlugin.WaitingScreenPlugin;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;

public class NetworkHandler {

    private static final int CHUNK_SIZE = 28000;

    public static void sendWaitingState(Player player, boolean waiting, int current, int required,
                                        String screenName, boolean allowEsc, boolean exempt) {
        byte[] data = new PacketBuf()
                .writeBoolean(waiting)
                .writeVarInt(current)
                .writeVarInt(required)
                .writeString(screenName)
                .writeBoolean(allowEsc)
                .writeBoolean(exempt)
                .toByteArray();
        send(player, "waitingscreen:waiting_state", data);
    }

    public static void sendAllImages(Player player, Map<String, byte[]> imageCache) {
        imageCache.forEach((name, data) -> sendImageData(player, name, data));
    }

    public static void sendImageData(Player player, String screenName, byte[] imageData) {
        int totalChunks = (imageData.length + CHUNK_SIZE - 1) / CHUNK_SIZE;

        send(player, "waitingscreen:img_start", new PacketBuf()
                .writeString(screenName)
                .writeVarInt(totalChunks)
                .toByteArray());

        for (int i = 0; i < totalChunks; i++) {
            int offset = i * CHUNK_SIZE;
            int length = Math.min(CHUNK_SIZE, imageData.length - offset);
            send(player, "waitingscreen:img_chunk", new PacketBuf()
                    .writeString(screenName)
                    .writeVarInt(i)
                    .writeVarInt(length)
                    .writeBytes(imageData, offset, length)
                    .toByteArray());
        }
    }

    public static void broadcastScreenChange(String screenName) {
        byte[] data = new PacketBuf().writeString(screenName).toByteArray();
        for (Player p : Bukkit.getOnlinePlayers()) send(p, "waitingscreen:screen_change", data);
    }

    public static void sendMissingNames(Player player, List<String> names, int more) {
        PacketBuf buf = new PacketBuf().writeVarInt(names.size());
        for (String n : names) buf.writeString(n);
        buf.writeVarInt(more);
        send(player, "waitingscreen:missing_names", buf.toByteArray());
    }

    public static void broadcastMissingNames(List<String> names, int more) {
        PacketBuf buf = new PacketBuf().writeVarInt(names.size());
        for (String n : names) buf.writeString(n);
        buf.writeVarInt(more);
        byte[] data = buf.toByteArray();
        for (Player p : Bukkit.getOnlinePlayers()) send(p, "waitingscreen:missing_names", data);
    }

    public static void sendUiConfig(Player player, String text, int color, float scale,
                                    int wtX, int wtY, int pcX, int pcY,
                                    int mtX, int mtY, int etX, int etY,
                                    int playerCurrentColor, int playerRequiredColor) {
        byte[] data = new PacketBuf()
                .writeString(text)
                .writeVarInt(color)
                .writeFloat(scale)
                .writeVarInt(wtX).writeVarInt(wtY)
                .writeVarInt(pcX).writeVarInt(pcY)
                .writeVarInt(mtX).writeVarInt(mtY)
                .writeVarInt(etX).writeVarInt(etY)
                .writeVarInt(playerCurrentColor)
                .writeVarInt(playerRequiredColor)
                .toByteArray();
        send(player, "waitingscreen:ui_config", data);
    }

    private static void send(Player player, String channel, byte[] data) {
        try {
            player.sendPluginMessage(WaitingScreenPlugin.getInstance(), channel, data);
        } catch (Exception ignored) {}
    }
}