package net.xoticstudios.computecraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class XoticCCPacketListenerMixin {

    @Redirect(
            method = "handleContainerClick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"
            )
    )
    private boolean xoticcc$allowRemoteClickStillValid(AbstractContainerMenu menu, Player player) {
        if (player instanceof ServerPlayer serverPlayer
                && XoticCCRemoteBridge.isValidRemoteSession(serverPlayer, menu)) {
            return true;
        }
        return menu.stillValid(player);
    }

    @Redirect(
            method = "handleContainerButtonClick",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"
            )
    )
    private boolean xoticcc$allowRemoteButtonStillValid(AbstractContainerMenu menu, Player player) {
        if (player instanceof ServerPlayer serverPlayer
                && XoticCCRemoteBridge.isValidRemoteSession(serverPlayer, menu)) {
            return true;
        }
        return menu.stillValid(player);
    }

    @Redirect(
            method = "handlePlaceRecipe",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"
            )
    )
    private boolean xoticcc$allowRemoteRecipeStillValid(AbstractContainerMenu menu, Player player) {
        if (player instanceof ServerPlayer serverPlayer
                && XoticCCRemoteBridge.isValidRemoteSession(serverPlayer, menu)) {
            return true;
        }
        return menu.stillValid(player);
    }
}
