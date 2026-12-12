package com.yance.serverpassword;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * 连接前的密码提示（1.20.1：startConnecting 为 4 参数）。
 */
public final class ConnectPrompt {
    private ConnectPrompt() {}

    /** 输入完成真正发起连接时置为 true，避免重复弹窗 */
    public static volatile boolean bypass = false;

    public static void prompt(Minecraft mc, Screen parent, ServerAddress addr, ServerData data) {
        mc.setScreen(new PasswordScreen(parent, mc, pw -> {
            ClientPasswordCmd.cached = pw;
            bypass = true;
            try {
                ConnectScreen.startConnecting(parent, mc, addr, data, false);
            } finally {
                bypass = false;
            }
        }));
    }
}
