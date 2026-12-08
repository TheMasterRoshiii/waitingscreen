package com.me.master.waitingscreen.network;

import com.me.master.waitingscreen.Waitingscreen;
import com.me.master.waitingscreen.network.packet.*;
import com.me.master.waitingscreen.util.NetworkLimits;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "4";
    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            ResourceLocation.tryBuild(Waitingscreen.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    private static int id() {
        return packetId++;
    }

    public static void registerPackets() {
        INSTANCE.messageBuilder(WaitingStatePacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(WaitingStatePacket::encode)
                .decoder(WaitingStatePacket::decode)
                .consumerMainThread(WaitingStatePacket::handle)
                .add();

        INSTANCE.messageBuilder(ImageDataPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ImageDataPacket::encode)
                .decoder(ImageDataPacket::decode)
                .consumerMainThread(ImageDataPacket::handle)
                .add();

        INSTANCE.messageBuilder(ScreenChangePacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ScreenChangePacket::encode)
                .decoder(ScreenChangePacket::decode)
                .consumerMainThread(ScreenChangePacket::handle)
                .add();

        INSTANCE.messageBuilder(MissingNamesPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(MissingNamesPacket::encode)
                .decoder(MissingNamesPacket::decode)
                .consumerMainThread(MissingNamesPacket::handle)
                .add();

        INSTANCE.messageBuilder(UiConfigPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .encoder(UiConfigPacket::encode)
                .decoder(UiConfigPacket::decode)
                .consumerMainThread(UiConfigPacket::handle)
                .add();
    }

    public static void sendWaitingState(ServerPlayer player, boolean waiting, int current, int required,
                                        String screen, boolean allowEsc, boolean exempt, boolean blockChat) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new WaitingStatePacket(waiting, current, required, screen, allowEsc, exempt, blockChat));
    }

    public static void broadcastWaitingState(MinecraftServer server, boolean waiting, int current, int required,
                                             String screen, boolean allowEsc, boolean blockChat,
                                             Function<ServerPlayer, Boolean> exemptResolver) {
        Objects.requireNonNull(exemptResolver, "exemptResolver");

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean exempt = Boolean.TRUE.equals(exemptResolver.apply(player));
            INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                    new WaitingStatePacket(waiting, current, required, screen, allowEsc, exempt, blockChat));
        }
    }

    public static void sendImageData(ServerPlayer player, String screenName, byte[] imageData) {
        List<ImageDataPacket> chunks = chunkImage(screenName, imageData);
        for (ImageDataPacket chunk : chunks) {
            INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), chunk);
        }
    }

    public static void broadcastImageData(MinecraftServer server, String screenName, byte[] imageData) {
        List<ImageDataPacket> chunks = chunkImage(screenName, imageData);
        for (ImageDataPacket chunk : chunks) {
            INSTANCE.send(PacketDistributor.ALL.noArg(), chunk);
        }
    }

    private static List<ImageDataPacket> chunkImage(String screenName, byte[] imageData) {
        if (imageData.length <= 0 || imageData.length > NetworkLimits.MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Image exceeds configured network bounds");
        }
        int chunkCount = imageData.length / NetworkLimits.IMAGE_CHUNK_BYTES +
                (imageData.length % NetworkLimits.IMAGE_CHUNK_BYTES == 0 ? 0 : 1);
        List<ImageDataPacket> chunks = new ArrayList<>(chunkCount);
        for (int index = 0; index < chunkCount; index++) {
            int start = index * NetworkLimits.IMAGE_CHUNK_BYTES;
            int end = Math.min(start + NetworkLimits.IMAGE_CHUNK_BYTES, imageData.length);
            chunks.add(new ImageDataPacket(screenName, imageData.length, index, chunkCount,
                    Arrays.copyOfRange(imageData, start, end)));
        }
        return chunks;
    }

    public static void broadcastScreenChange(MinecraftServer server, String screenName) {
        INSTANCE.send(PacketDistributor.ALL.noArg(),
                new ScreenChangePacket(screenName));
    }

    public static void broadcastMissingNames(MinecraftServer server, List<String> names, int more) {
        INSTANCE.send(PacketDistributor.ALL.noArg(),
                new MissingNamesPacket(names, more));
    }

    public static void sendMissingNames(ServerPlayer player, List<String> names, int more) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new MissingNamesPacket(names, more));
    }

    public static void broadcastUiConfig(MinecraftServer server, String text, int color, float scale,
                                         float playerCountScale,
                                         int wtX, int wtY, int pcX, int pcY,
                                         int mtX, int mtY, int etX, int etY,
                                         int playerCurrentColor, int playerRequiredColor) {
        INSTANCE.send(PacketDistributor.ALL.noArg(),
                new UiConfigPacket(text, color, scale, playerCountScale, wtX, wtY, pcX, pcY, mtX, mtY, etX, etY,
                        playerCurrentColor, playerRequiredColor));
    }

    public static void sendUiConfig(ServerPlayer player, String text, int color, float scale,
                                    float playerCountScale,
                                    int wtX, int wtY, int pcX, int pcY,
                                    int mtX, int mtY, int etX, int etY,
                                    int playerCurrentColor, int playerRequiredColor) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new UiConfigPacket(text, color, scale, playerCountScale, wtX, wtY, pcX, pcY, mtX, mtY, etX, etY,
                        playerCurrentColor, playerRequiredColor));
    }
}
