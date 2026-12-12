package com.yance.serverpassword;

/**
 * 客户端：收到服务器下发的密码库后，用指定库加密密码并上报，随后立即清除内存中的库。
 */
public final class ClientPasswordHandler {
    private ClientPasswordHandler() {}

    public static void handleLibraries(String libs, int chosen) {
        try {
            PasswordCipher.parse(libs);
            String pw = !ClientPasswordCmd.cached.isEmpty() ? ClientPasswordCmd.cached : ServerPasswordMod.password;
            if (!pw.isEmpty()) {
                ServerPasswordNetworking.sendPassword(PasswordCipher.encrypt(chosen, pw), MachineId.compute());
            }
        } finally {
            PasswordCipher.clear();
        }
    }
}
