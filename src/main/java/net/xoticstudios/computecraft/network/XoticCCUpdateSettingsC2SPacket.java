package net.xoticstudios.computecraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;

import java.util.function.Supplier;

public final class XoticCCUpdateSettingsC2SPacket {
    private final BlockPos computerPos;
    private final String wallpaperId;
    private final boolean customCursorEnabled;
    private final int cursorTheme;
    private final String notepadText;

    public XoticCCUpdateSettingsC2SPacket(BlockPos computerPos,
                                          String wallpaperId,
                                          boolean customCursorEnabled,
                                          int cursorTheme,
                                          String notepadText) {
        this.computerPos = computerPos;
        this.wallpaperId = wallpaperId == null ? "builtin:bloom_dark" : wallpaperId;
        this.customCursorEnabled = customCursorEnabled;
        this.cursorTheme = cursorTheme;
        this.notepadText = notepadText == null ? "" : notepadText;
    }

    public static void encode(XoticCCUpdateSettingsC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.computerPos);
        buf.writeUtf(msg.wallpaperId, XoticDesktopBlockEntity.MAX_WALLPAPER_LENGTH);
        buf.writeBoolean(msg.customCursorEnabled);
        buf.writeVarInt(msg.cursorTheme);
        buf.writeUtf(msg.notepadText, XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH);
    }

    public static XoticCCUpdateSettingsC2SPacket decode(FriendlyByteBuf buf) {
        return new XoticCCUpdateSettingsC2SPacket(
                buf.readBlockPos(),
                buf.readUtf(XoticDesktopBlockEntity.MAX_WALLPAPER_LENGTH),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readUtf(XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH)
        );
    }

    public static void handle(XoticCCUpdateSettingsC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null && XoticCCRemoteBridge.isComputerAccessible(sender, msg.computerPos)) {
                if (sender.serverLevel().getBlockEntity(msg.computerPos) instanceof XoticDesktopBlockEntity computerBe) {
                    computerBe.updateDesktopSettings(
                            msg.wallpaperId,
                            msg.customCursorEnabled,
                            msg.cursorTheme,
                            msg.notepadText
                    );
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
