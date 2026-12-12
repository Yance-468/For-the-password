package com.yance.serverpassword;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * 连接前的密码提示：拦截 startConnecting，先弹 PasswordScreen，输入后再真正连接。
 */
public final class ConnectPrompt {
    private ConnectPrompt() {}

    /** 输入完成真正发起连接时置为 true，避免重复弹窗 */
    public static volatile boolean bypass = false;
    /** 上次输入的密码（可选） */
    public static volatile String password = "";

    public static void prompt(Minecraft mc, Screen parent, ServerAddress addr, ServerData data,
                              boolean quickPlay, TransferState transfer) {
        mc.setScreen(new PasswordScreen(parent, mc, pw -> {
            password = pw;
            ClientPasswordCmd.cached = pw;
            bypass = true;
            try {
                ConnectScreen.startConnecting(parent, mc, addr, data, quickPlay, transfer);
            } finally {
                bypass = false;
            }
        }));
    }
}
