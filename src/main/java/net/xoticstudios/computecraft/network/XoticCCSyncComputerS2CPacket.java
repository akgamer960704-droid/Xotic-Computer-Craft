package net.xoticstudios.computecraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.client.XoticCCClientPacketHandler;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class XoticCCSyncComputerS2CPacket {
    private final BlockPos computerPos;
    private final List<XoticCCLinkedNode> nodes;
    private final String wallpaperId;
    private final boolean customCursorEnabled;
    private final int cursorTheme;
    private final String notepadText;

    public XoticCCSyncComputerS2CPacket(BlockPos computerPos,
                                        List<XoticCCLinkedNode> nodes,
                                        String wallpaperId,
                                        boolean customCursorEnabled,
                                        int cursorTheme,
                                        String notepadText) {
        this.computerPos = computerPos;
        this.nodes = nodes;
        this.wallpaperId = wallpaperId;
        this.customCursorEnabled = customCursorEnabled;
        this.cursorTheme = cursorTheme;
        this.notepadText = notepadText;
    }

    public BlockPos getComputerPos() {
        return computerPos;
    }

    public List<XoticCCLinkedNode> getNodes() {
        return nodes;
    }

    public String getWallpaperId() {
        return wallpaperId;
    }

    public boolean isCustomCursorEnabled() {
        return customCursorEnabled;
    }

    public int getCursorTheme() {
        return cursorTheme;
    }

    public String getNotepadText() {
        return notepadText;
    }

    public static void encode(XoticCCSyncComputerS2CPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.computerPos);
        buf.writeVarInt(msg.nodes.size());
        for (XoticCCLinkedNode entry : msg.nodes) {
            entry.writeToBuf(buf);
        }
        buf.writeUtf(msg.wallpaperId, XoticDesktopBlockEntity.MAX_WALLPAPER_LENGTH);
        buf.writeBoolean(msg.customCursorEnabled);
        buf.writeVarInt(msg.cursorTheme);
        buf.writeUtf(msg.notepadText, XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH);
    }

    public static XoticCCSyncComputerS2CPacket decode(FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        int count = buf.readVarInt();
        List<XoticCCLinkedNode> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(XoticCCLinkedNode.readFromBuf(buf));
        }
        String wp = buf.readUtf(XoticDesktopBlockEntity.MAX_WALLPAPER_LENGTH);
        boolean cursor = buf.readBoolean();
        int theme = buf.readVarInt();
        String note = buf.readUtf(XoticDesktopBlockEntity.MAX_NOTEPAD_LENGTH);
        return new XoticCCSyncComputerS2CPacket(pos, list, wp, cursor, theme, note);
    }

    public static void handle(XoticCCSyncComputerS2CPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(
                Dist.CLIENT,
                () -> () -> XoticCCClientPacketHandler.handleSync(msg)
        ));
        ctx.setPacketHandled(true);
    }
}
