package com.yance.serverpassword;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 服务器 -> 客户端：连接时下发密码库（序列化后）与本次选用的库号。
 */
public class LibrariesMessage {
    private String libs;
    private int chosen;

    public LibrariesMessage() {}

    public LibrariesMessage(String libs, int chosen) {
        this.libs = libs;
        this.chosen = chosen;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(libs == null ? "" : libs);
        buf.writeVarInt(chosen);
    }

    public static LibrariesMessage decode(FriendlyByteBuf buf) {
        return new LibrariesMessage(buf.readUtf(), buf.readVarInt());
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSup) {
        NetworkEvent.Context ctx = ctxSup.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPasswordHandler.handleLibraries(libs, chosen)));
        ctx.setPacketHandled(true);
    }
}
