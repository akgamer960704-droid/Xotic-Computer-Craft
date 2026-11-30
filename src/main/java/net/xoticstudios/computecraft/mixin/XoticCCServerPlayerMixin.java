package net.xoticstudios.computecraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerPlayer.class)
public abstract class XoticCCServerPlayerMixin {

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"
            )
    )
    private boolean xoticcc$allowRemoteTickStillValid(AbstractContainerMenu menu, Player player) {
        if (player instanceof ServerPlayer serverPlayer
                && XoticCCRemoteBridge.isValidRemoteSession(serverPlayer, menu)) {
            return true;
        }
        return menu.stillValid(player);
    }
}
