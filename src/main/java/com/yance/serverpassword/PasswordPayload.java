package com.yance.serverpassword;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务器：加密后的密码 + 机器码。
 */
public record PasswordPayload(String password, String machineCode) implements CustomPacketPayload {
    public static final Type<PasswordPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("serverpassword", "password"));

    public static final StreamCodec<ByteBuf, PasswordPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, PasswordPayload::password,
            ByteBufCodecs.STRING_UTF8, PasswordPayload::machineCode,
            PasswordPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
