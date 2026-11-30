package net.xoticstudios.computecraft.client;

import net.minecraft.client.Minecraft;
import net.xoticstudios.computecraft.menu.XoticDesktopMenu;
import net.xoticstudios.computecraft.network.XoticCCSyncComputerS2CPacket;

public final class XoticCCClientPacketHandler {
    private XoticCCClientPacketHandler() {
    }

    public static void handleSync(XoticCCSyncComputerS2CPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof XoticDesktopMenu desktopMenu) {
            if (packet.getComputerPos().equals(desktopMenu.getComputerPos())) {
                desktopMenu.applyClientSync(
                        packet.getNodes(),
                        packet.getWallpaperId(),
                        packet.isCustomCursorEnabled(),
                        packet.getCursorTheme(),
                        packet.getNotepadText()
                );
                if (mc.screen instanceof XoticDesktopScreen screen) {
                    screen.onComputerStateSynced();
                }
            }
        }
    }
}
