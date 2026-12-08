package com.me.master.waitingscreen.util;

import com.me.master.waitingscreen.Waitingscreen;
import net.minecraft.server.level.ServerPlayer;

public final class WaitingScreenUtil {
    private WaitingScreenUtil() {
    }

    public static boolean isExempt(ServerPlayer player) {
        Waitingscreen mod = Waitingscreen.getInstance();
        boolean operatorExempt = player.hasPermissions(2) && !mod.hasOpBypass(player.getUUID());
        return operatorExempt || mod.isPlayerExempt(player.getUUID());
    }

    public static boolean shouldRestrictPlayer(ServerPlayer player) {
        return Waitingscreen.getInstance().isWaitingActive() && !isExempt(player);
    }

    public static boolean shouldBlockPlayerAction(ServerPlayer player) {
        return shouldRestrictPlayer(player) && Waitingscreen.getInstance().isBlockInteractions();
    }

    public static boolean isOnServerThread(ServerPlayer player) {
        return player.server.isSameThread();
    }
}
