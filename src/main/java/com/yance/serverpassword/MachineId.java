package com.yance.serverpassword;

import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 客户端机器码：MAC + 主机名 + 系统信息 → SHA-256。
 * 服务器用它做机器码封禁。
 */
public final class MachineId {
    private MachineId() {}

    public static String compute() {
        try {
            StringBuilder raw = new StringBuilder();
            raw.append(System.getProperty("user.name", "?")).append('|');
            raw.append(System.getProperty("os.name", "?")).append('|');
            raw.append(System.getProperty("os.arch", "?")).append('|');
            raw.append(System.getProperty("os.version", "?")).append('|');
            raw.append(String.join(",", macs()));
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            return "unknown";
        }
    }

    private static List<String> macs() {
        List<String> list = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                byte[] mac = ni.getHardwareAddress();
                if (mac != null) {
                    StringBuilder sb = new StringBuilder();
                    for (byte b : mac) sb.append(String.format("%02x", b));
                    list.add(sb.toString());
                }
            }
        } catch (Exception ignored) {
        }
        Collections.sort(list);
        return list;
    }
}
