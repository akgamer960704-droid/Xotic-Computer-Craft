package net.xoticstudios.computecraft.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.xoticstudios.computecraft.blockentity.XoticDesktopBlockEntity;
import net.xoticstudios.computecraft.remote.XoticCCRemoteBridge;

import java.util.UUID;
import java.util.function.Supplier;

public final class XoticCCRemoveNodeC2SPacket {
    private final BlockPos computerPos;
    private final UUID entryId;

    public XoticCCRemoveNodeC2SPacket(BlockPos computerPos, UUID entryId) {
        this.computerPos = computerPos;
        this.entryId = entryId;
    }

    public static void encode(XoticCCRemoveNodeC2SPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.computerPos);
        buf.writeUUID(msg.entryId);
    }

    public static XoticCCRemoveNodeC2SPacket decode(FriendlyByteBuf buf) {
        return new XoticCCRemoveNodeC2SPacket(buf.readBlockPos(), buf.readUUID());
    }

    public static void handle(XoticCCRemoveNodeC2SPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null && XoticCCRemoteBridge.isComputerAccessible(sender, msg.computerPos)) {
                if (sender.serverLevel().getBlockEntity(msg.computerPos) instanceof XoticDesktopBlockEntity computerBe) {
                    computerBe.removeNode(msg.entryId);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
