package net.xoticstudios.computecraft.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.xoticstudios.computecraft.XoticCCMod;

import java.util.Optional;

public final class XoticCCNetworkChannel {
    private static final String PROTOCOL_VERSION = "2";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(XoticCCMod.MOD_ID, "xotic_cc_net_v2"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextPacketId = 0;

    private XoticCCNetworkChannel() {
    }

    public static void registerPackets() {
        CHANNEL.registerMessage(
                nextPacketId++,
                XoticCCOpenNodeC2SPacket.class,
                XoticCCOpenNodeC2SPacket::encode,
                XoticCCOpenNodeC2SPacket::decode,
                XoticCCOpenNodeC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                nextPacketId++,
                XoticCCUpdateNodeC2SPacket.class,
                XoticCCUpdateNodeC2SPacket::encode,
                XoticCCUpdateNodeC2SPacket::decode,
                XoticCCUpdateNodeC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                nextPacketId++,
                XoticCCRemoveNodeC2SPacket.class,
                XoticCCRemoveNodeC2SPacket::encode,
                XoticCCRemoveNodeC2SPacket::decode,
                XoticCCRemoveNodeC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                nextPacketId++,
                XoticCCUpdateSettingsC2SPacket.class,
                XoticCCUpdateSettingsC2SPacket::encode,
                XoticCCUpdateSettingsC2SPacket::decode,
                XoticCCUpdateSettingsC2SPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );

        CHANNEL.registerMessage(
                nextPacketId++,
                XoticCCSyncComputerS2CPacket.class,
                XoticCCSyncComputerS2CPacket::encode,
                XoticCCSyncComputerS2CPacket::decode,
                XoticCCSyncComputerS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(Object packet, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
