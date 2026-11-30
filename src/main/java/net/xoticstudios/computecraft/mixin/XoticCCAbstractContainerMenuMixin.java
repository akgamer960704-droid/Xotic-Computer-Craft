package net.xoticstudios.computecraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.Block;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerMenu.class)
public abstract class XoticCCAbstractContainerMenuMixin {

    @Inject(
            method = "stillValid(Lnet/minecraft/world/inventory/ContainerLevelAccess;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/block/Block;)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private static void xoticcc$allowRemoteStaticStillValid(ContainerLevelAccess access,
                                                            Player player,
                                                            Block targetBlock,
                                                            CallbackInfoReturnable<Boolean> cir) {
        if (player instanceof ServerPlayer serverPlayer
                && XoticCCRemoteBridge.isValidRemoteLevelAccess(serverPlayer, access, targetBlock)) {
            cir.setReturnValue(true);
        }
    }
}
