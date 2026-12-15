package com.yance.serverpassword;

/**
 * 客户端：收到服务器下发的密码库后，用指定库编码密码，再用 E2EE 密钥（AES-256-GCM）加密并上报，
 * 随后立即清除内存中的库。
 */
public final class ClientPasswordHandler {
    private ClientPasswordHandler() {}

    public static void handleLibraries(String libs, int chosen) {
        try {
            // 每次连接重新读一下密钥文件，支持热更新
            E2ee.loadKey(false);
            String plainLibs = E2ee.decrypt(libs);
            if (plainLibs == null) {
                notifyPlayer("§c[ServerPassword] E2EE 解密失败：缺少或错误的 config/serverpassword.key（请复制服务器的密钥文件）");
                return;
            }
            PasswordCipher.parse(plainLibs);
            String pw = !ClientPasswordCmd.cached.isEmpty() ? ClientPasswordCmd.cached : ServerPasswordMod.password;
            if (!pw.isEmpty()) {
                // 先用本次连接的密码库编码，再用预共享密钥做 AES-256-GCM 端到端加密
                String encoded = PasswordCipher.encrypt(chosen, pw);
                String sealed = E2ee.encrypt(encoded);
                if (sealed != null) {
                    ServerPasswordNetworking.sendPassword(sealed, MachineId.componentsEncoded());
                } else {
                    notifyPlayer("§c[ServerPassword] 缺少 E2EE 密钥，无法登录：请把服务器的 config/serverpassword.key 复制到客户端 config/ 目录");
                }
            }
        } finally {
            PasswordCipher.clear();
        }
    }

    private static void notifyPlayer(String message) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal(message), false);
        }
    }
}
