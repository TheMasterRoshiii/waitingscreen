package com.me.master.waitingscreen.network.packet;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.me.master.waitingscreen.util.NetworkLimits;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record MissingNamesPacket(List<String> names, int more) {

    public static void encode(MissingNamesPacket packet, FriendlyByteBuf buf) {
        if (packet.names.size() > NetworkLimits.MAX_MISSING_NAMES) {
            throw new IllegalArgumentException("Too many missing names");
        }
        buf.writeVarInt(packet.names.size());
        for (String name : packet.names) {
            buf.writeUtf(name);
        }
        buf.writeVarInt(packet.more);
    }

    public static MissingNamesPacket decode(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > NetworkLimits.MAX_MISSING_NAMES) {
            throw new IllegalArgumentException("Invalid missing-name count");
        }
        List<String> names = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            names.add(buf.readUtf());
        }
        int more = buf.readVarInt();
        if (more < 0) {
            throw new IllegalArgumentException("Invalid remaining-name count");
        }
        return new MissingNamesPacket(names, more);
    }

    public static void handle(MissingNamesPacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, 
                () -> () -> WaitingscreenClient.handleMissingNames(packet)));
        ctx.get().setPacketHandled(true);
    }
}
