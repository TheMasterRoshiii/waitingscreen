package com.me.master.waitingscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.me.master.waitingscreen.Waitingscreen;
import com.me.master.waitingscreen.util.WaitingScreenUtil;
import net.minecraft.network.message.LastSeenMessageList;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.network.packet.c2s.play.ChatCommandSignedC2SPacket;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ServerPlayNetworkHandler.class)
public abstract class ServerPlayNetworkHandlerMixin {

    @Unique
    private static final String COMMANDS_BLOCKED = "Commands are disabled during the waiting screen";

    @Shadow
    public ServerPlayerEntity player;

    @WrapMethod(method = "handleDecoratedMessage")
    private void waitingscreen$blockChat(SignedMessage message, Operation<Void> original) {
        Waitingscreen mod = Waitingscreen.getInstance();
        if (mod.isBlockChat() && WaitingScreenUtil.shouldRestrictPlayer(this.player)) {
            this.player.sendMessage(Text.translatableWithFallback("waitingscreen.chat_blocked", "Chat is disabled during the waiting screen"), false);
            return;
        }
        original.call(message);
    }

    @WrapMethod(method = "executeCommand")
    private void waitingscreen$blockCommand(String command, Operation<Void> original) {
        if (WaitingScreenUtil.shouldRestrictPlayer(this.player)) {
            this.player.sendMessage(Text.translatableWithFallback("waitingscreen.commands_blocked", COMMANDS_BLOCKED), false);
            return;
        }
        original.call(command);
    }

    @WrapMethod(method = "handleCommandExecution")
    private void waitingscreen$blockSignedCommand(ChatCommandSignedC2SPacket packet, LastSeenMessageList lastSeen,
                                                  Operation<Void> original) {
        if (WaitingScreenUtil.shouldRestrictPlayer(this.player)) {
            this.player.sendMessage(Text.translatableWithFallback("waitingscreen.commands_blocked", COMMANDS_BLOCKED), false);
            return;
        }
        original.call(packet, lastSeen);
    }

    @WrapMethod(method = "onPlayerAction")
    private void waitingscreen$blockPlayerAction(PlayerActionC2SPacket packet, Operation<Void> original) {
        if (this.waitingscreen$blocksOnServerThread() && waitingscreen$isInventoryAction(packet.getAction())) {
            this.player.playerScreenHandler.syncState();
            return;
        }
        original.call(packet);
    }

    @WrapMethod(method = "onUpdateSelectedSlot")
    private void waitingscreen$blockSlotChange(UpdateSelectedSlotC2SPacket packet, Operation<Void> original) {
        if (this.waitingscreen$blocksOnServerThread()) {
            this.player.networkHandler.sendPacket(new UpdateSelectedSlotS2CPacket(this.player.getInventory().selectedSlot));
            return;
        }
        original.call(packet);
    }

    @WrapMethod(method = "onPlayerInteractItem")
    private void waitingscreen$blockItemUse(PlayerInteractItemC2SPacket packet, Operation<Void> original) {
        if (this.waitingscreen$blocksOnServerThread()) {
            this.player.playerScreenHandler.syncState();
            return;
        }
        original.call(packet);
    }

    @WrapMethod(method = "onPlayerInteractEntity")
    private void waitingscreen$blockEntityInteraction(PlayerInteractEntityC2SPacket packet, Operation<Void> original) {
        if (this.waitingscreen$blocksOnServerThread()) {
            return;
        }
        original.call(packet);
    }

    @WrapMethod(method = "onClickSlot")
    private void waitingscreen$blockClickSlot(ClickSlotC2SPacket packet, Operation<Void> original) {
        if (this.waitingscreen$blocksOnServerThread()) {
            this.player.currentScreenHandler.syncState();
            return;
        }
        original.call(packet);
    }

    @Unique
    private boolean waitingscreen$blocksOnServerThread() {
        return this.player.server.isOnThread() && WaitingScreenUtil.shouldBlockPlayerAction(this.player);
    }

    @Unique
    private static boolean waitingscreen$isInventoryAction(PlayerActionC2SPacket.Action action) {
        return action == PlayerActionC2SPacket.Action.DROP_ITEM
                || action == PlayerActionC2SPacket.Action.DROP_ALL_ITEMS
                || action == PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND;
    }
}
