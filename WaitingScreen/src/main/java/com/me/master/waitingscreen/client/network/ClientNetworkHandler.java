package com.me.master.waitingscreen.client.network;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.me.master.waitingscreen.client.network.payload.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ClientNetworkHandler {

    private static final int MAX_CHUNKS = 4096;
    private static final Map<String, byte[][]> pendingImages = new ConcurrentHashMap<>();

    public static void register() {
        PayloadTypeRegistry.playS2C().register(WaitingStatePayload.ID, WaitingStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ImgStartPayload.ID, ImgStartPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ImgChunkPayload.ID, ImgChunkPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ScreenChangePayload.ID, ScreenChangePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(MissingNamesPayload.ID, MissingNamesPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(UiConfigPayload.ID, UiConfigPayload.CODEC);

        ClientPlayNetworking.registerGlobalReceiver(WaitingStatePayload.ID, (payload, context) ->
                context.client().execute(() -> WaitingscreenClient.applyWaitingState(
                        payload.waiting(), payload.current(), payload.required(),
                        payload.screenName(), payload.allowEsc(), payload.exempt()))
        );

        ClientPlayNetworking.registerGlobalReceiver(ImgStartPayload.ID, (payload, context) -> {
            int total = payload.totalChunks();
            if (total <= 0 || total > MAX_CHUNKS) {
                pendingImages.remove(payload.screenName());
                return;
            }
            pendingImages.put(payload.screenName(), new byte[total][]);
        });

        ClientPlayNetworking.registerGlobalReceiver(ImgChunkPayload.ID, (payload, context) -> {
            byte[][] chunks = pendingImages.get(payload.screenName());
            int index = payload.chunkIndex();
            if (chunks == null || index < 0 || index >= chunks.length) return;
            chunks[index] = payload.data();

            boolean complete = true;
            int totalSize = 0;
            for (byte[] chunk : chunks) {
                if (chunk == null) { complete = false; break; }
                totalSize += chunk.length;
            }

            if (complete) {
                byte[] full = new byte[totalSize];
                int pos = 0;
                for (byte[] chunk : chunks) {
                    System.arraycopy(chunk, 0, full, pos, chunk.length);
                    pos += chunk.length;
                }
                pendingImages.remove(payload.screenName());
                WaitingscreenClient.registerTexture(payload.screenName(), full);
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(ScreenChangePayload.ID, (payload, context) ->
                context.client().execute(() -> WaitingscreenClient.applyScreenChange(payload.screenName()))
        );

        ClientPlayNetworking.registerGlobalReceiver(MissingNamesPayload.ID, (payload, context) ->
                context.client().execute(() -> WaitingscreenClient.applyMissingNames(payload.names(), payload.more()))
        );

        ClientPlayNetworking.registerGlobalReceiver(UiConfigPayload.ID, (payload, context) ->
                context.client().execute(() -> WaitingscreenClient.applyUiConfig(
                        payload.waitingText(), payload.waitingTextColor(), payload.waitingTextScale(),
                        payload.waitingTextPos().x(), payload.waitingTextPos().y(),
                        payload.playerCountPos().x(), payload.playerCountPos().y(),
                        payload.missingTextPos().x(), payload.missingTextPos().y(),
                        payload.escTextPos().x(), payload.escTextPos().y(),
                        payload.playerCurrentColor(), payload.playerRequiredColor()))
        );
    }

    public static void clearPendingImages() {
        pendingImages.clear();
    }
}