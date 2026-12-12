package com.yance.serverpassword;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务器：发送服务器密码。
 */
public record PasswordPayload(String password) implements CustomPacketPayload {
    public static final Type<PasswordPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("serverpassword", "password"));

    public static final StreamCodec<ByteBuf, PasswordPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, PasswordPayload::password, PasswordPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
