package com.yance.serverpassword;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 1.20.1 Forge 网络层：SimpleChannel 注册与收发。
 */
public final class ServerPasswordNetworking {
    private ServerPasswordNetworking() {}

    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("serverpassword", "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(PasswordMessage.class, id++)
                .encoder(PasswordMessage::encode)
                .decoder(PasswordMessage::decode)
                .consumerMainThread(PasswordMessage::handle)
                .add();
        CHANNEL.messageBuilder(LibrariesMessage.class, id++)
                .encoder(LibrariesMessage::encode)
                .decoder(LibrariesMessage::decode)
                .consumerMainThread(LibrariesMessage::handle)
                .add();
    }

    /** 服务器 -> 客户端：下发密码库 */
    public static void sendLibraries(ServerPlayer player, int chosen) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new LibrariesMessage(PasswordCipher.serialize(), chosen));
    }

    /** 客户端 -> 服务器：上报加密后的密码 + 机器码 */
    public static void sendPassword(String encrypted, String machineCode) {
        CHANNEL.sendToServer(new PasswordMessage(encrypted, machineCode));
    }
}
