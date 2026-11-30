package net.xoticstudios.computecraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.data.XoticCCLinkedNode;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;

import java.util.UUID;
import java.util.function.Supplier;

public final class XoticCCUpdateNodeC2SPacket {
    private final BlockPos computerPos;
    private final UUID entryId;
    private final String newName;
    private final String newIconKey;

    public XoticCCUpdateNodeC2SPacket(BlockPos computerPos, UUID entryId, String newName, String newIconKey) {
        this.computerPos = computerPos;
        this.entryId = entryId;
        this.newName = XoticCCLinkedNode.sanitizeName(newName);
        this.newIconKey = XoticCCLinkedNode.sanitizeIconKey(newIconKey);
    }

    public static void encode(XoticCCUpdateNodeC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.computerPos);
        buf.writeUUID(msg.entryId);
        buf.writeUtf(msg.newName, XoticCCLinkedNode.MAX_NAME_LENGTH);
        buf.writeUtf(msg.newIconKey, XoticCCLinkedNode.MAX_ICON_KEY_LENGTH);
    }

    public static XoticCCUpdateNodeC2SPacket decode(FriendlyByteBuf buf) {
        return new XoticCCUpdateNodeC2SPacket(
                buf.readBlockPos(),
                buf.readUUID(),
                buf.readUtf(XoticCCLinkedNode.MAX_NAME_LENGTH),
                buf.readUtf(XoticCCLinkedNode.MAX_ICON_KEY_LENGTH)
        );
    }

    public static void handle(XoticCCUpdateNodeC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null && XoticCCRemoteBridge.isComputerAccessible(sender, msg.computerPos)) {
                if (sender.serverLevel().getBlockEntity(msg.computerPos) instanceof XoticDesktopBlockEntity computerBe) {
                    computerBe.updateNode(msg.entryId, msg.newName, msg.newIconKey);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
