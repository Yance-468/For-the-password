package com.yance.serverpassword;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务器 -> 客户端：连接时把本次使用的密码库下发到客户端内存。
 *
 * @param libs   序列化后的库（libraryN=... 多行）
 * @param chosen 本次连接选用的库号（1 起）
 */
public record LibrariesPayload(String libs, int chosen) implements CustomPacketPayload {
    public static final Type<LibrariesPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("serverpassword", "libraries"));

    public static final StreamCodec<ByteBuf, LibrariesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, LibrariesPayload::libs,
            ByteBufCodecs.VAR_INT, LibrariesPayload::chosen,
            LibrariesPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
