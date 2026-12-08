package com.me.master.waitingscreen.mixin;

import com.me.master.waitingscreen.Waitingscreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
public class ServerPlayerGameModeMixin {

    @Final
    @Shadow
    protected ServerPlayer player;

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void blockInteraction(ServerPlayer player, Level world, ItemStack stack, InteractionHand hand, BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        Waitingscreen mod = Waitingscreen.getInstance();
        if (mod.isWaitingActive() && mod.isBlockInteractions()) {
            boolean hasOp = player.hasPermissions(2);
            boolean hasBypass = mod.hasOpBypass(player.getUUID());
            boolean isExempt = mod.isPlayerExempt(player.getUUID());

            if (!(hasOp && !hasBypass) && !isExempt) {
                cir.setReturnValue(InteractionResult.FAIL);
            }
        }
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void blockBreaking(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        Waitingscreen mod = Waitingscreen.getInstance();
        if (mod.isWaitingActive() && mod.isBlockInteractions()) {
            boolean hasOp = player.hasPermissions(2);
            boolean hasBypass = mod.hasOpBypass(player.getUUID());
            boolean isExempt = mod.isPlayerExempt(player.getUUID());

            if (!(hasOp && !hasBypass) && !isExempt) {
                cir.setReturnValue(false);
            }
        }
    }
}
