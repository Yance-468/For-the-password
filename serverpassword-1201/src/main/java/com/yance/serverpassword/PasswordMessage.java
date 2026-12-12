package com.yance.serverpassword;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * 客户端 -> 服务器：加密后的密码 + 机器码。
 */
public class PasswordMessage {
    private String password;
    private String machineCode;

    public PasswordMessage() {}

    public PasswordMessage(String password, String machineCode) {
        this.password = password;
        this.machineCode = machineCode;
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(password == null ? "" : password);
        buf.writeUtf(machineCode == null ? "" : machineCode);
    }

    public static PasswordMessage decode(FriendlyByteBuf buf) {
        return new PasswordMessage(buf.readUtf(), buf.readUtf());
    }

    public void handle(Supplier<NetworkEvent.Context> ctxSup) {
        NetworkEvent.Context ctx = ctxSup.get();
        ctx.enqueueWork(() -> ServerPasswordMod.handlePassword(ctx.getSender(), password, machineCode));
        ctx.setPacketHandled(true);
    }
}
