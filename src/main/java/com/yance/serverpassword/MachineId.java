package com.yance.serverpassword;

import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;

/**
 * 客户端机器码（v2，参考 ACE 的硬件指纹思路）。
 *
 * <p>不再使用登录用户名 / 系统版本，而是采集多个硬件/固件来源：
 * CPU ProcessorId、主板序列号、BIOS 序列号、SMBIOS UUID、硬盘序列号、内存序列号、
 * 显卡 PNPDeviceID、Windows MachineGuid、以及所有网卡的 MAC。
 * 过滤掉 OEM 通用占位值（如 “To be filled by O.E.M.”）后按固定顺序拼接，再做 SHA-256。</p>
 *
 * <p>Windows 上通过 PowerShell CIM 查询（首次约 1~3 秒，建议用 {@link #prewarm()} 后台预热）；
 * Linux 读 /etc/machine-id 与 /sys/class/dmi/id/*。</p>
 */
public final class MachineId {
    private MachineId() {}

    private static final Object LOCK = new Object();
    private static volatile String cached;
    private static volatile String encodedCache;
    private static final Set<String> HW_KEYS = Set.of("cpu", "board", "bios", "uuid", "disk", "memory", "gpu", "guid");

    /** 后台预热：避免第一次进服发送密码时才去查硬件。 */
    public static void prewarm() {
        if (cached != null) {
            return;
        }
        Thread thread = new Thread(() -> {
            try {
                componentsEncoded();
            } catch (Throwable ignored) {
            }
        }, "ServerPassword-MachineId");
        thread.setDaemon(true);
        thread.start();
    }

    public static String compute() {
        String value = cached;
        if (value != null) {
            return value;
        }
        synchronized (LOCK) {
            if (cached == null) {
                cached = computeNow();
            }
            return cached;
        }
    }

    private static String computeNow() {
        try {
            Map<String, String> parts = new LinkedHashMap<>();
            if (isWindows()) {
                collectWindows(parts);
            } else {
                collectPosix(parts);
            }
            StringBuilder raw = new StringBuilder("SP-HWID-v2");
            for (Map.Entry<String, String> e : parts.entrySet()) {
                raw.append('|').append(e.getKey()).append('=').append(e.getValue());
            }
            raw.append("|mac=").append(String.join(",", macs()));
            if (parts.isEmpty()) {
                // 实在拿不到硬件信息（比如没有 PowerShell）时的兜底，至少还是一个确定值
                raw.append("|fallback=").append(System.getProperty("os.name", "?")).append('|')
                        .append(System.getProperty("os.arch", "?")).append('|')
                        .append(System.getProperty("user.name", "?"));
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            return "unknown";
        }
    }

    /**
     * v3 组件指纹（按组件封禁用）：{"v3;type=hash[,hash];..."}
     * 每个硬件值单独做 SHA-256（带 "SP-HWID-v3|type|" 前缀），列表型硬件（多块硬盘/内存等）按项拆开，
     * 这样服务器可以按组件封禁：换掉其中一块硬盘，其他组件仍能匹配。
     */
    public static String componentsEncoded() {
        String value = encodedCache;
        if (value != null) {
            return value;
        }
        synchronized (LOCK) {
            if (encodedCache != null) {
                return encodedCache;
            }
            try {
                Map<String, List<String>> comps = rawComponents();
                if (comps.isEmpty()) {
                    List<String> fallback = new ArrayList<>();
                    fallback.add(System.getProperty("os.name", "?") + "|"
                            + System.getProperty("os.arch", "?") + "|"
                            + System.getProperty("user.name", "?"));
                    comps.put("fallback", fallback);
                }
                StringBuilder sb = new StringBuilder("v3");
                for (Map.Entry<String, List<String>> e : comps.entrySet()) {
                    StringBuilder values = new StringBuilder();
                    for (String raw : e.getValue()) {
                        if (values.length() > 0) {
                            values.append(',');
                        }
                        values.append(sha256Hex("SP-HWID-v3|" + e.getKey() + "|" + raw));
                    }
                    if (values.length() > 0) {
                        sb.append(';').append(e.getKey()).append('=').append(values);
                    }
                }
                encodedCache = sb.toString();
            } catch (Exception e) {
                encodedCache = "unknown";
            }
            return encodedCache;
        }
    }

    private static String sha256Hex(String text) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        byte[] digest = md.digest(text.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) {
            hex.append(String.format("%02x", b));
        }
        return hex.toString();
    }

    private static Map<String, List<String>> rawComponents() {
        Map<String, String> parts = new LinkedHashMap<>();
        if (isWindows()) {
            collectWindows(parts);
        } else {
            collectPosix(parts);
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : parts.entrySet()) {
            String key = e.getKey();
            String value = e.getValue();
            if (key.equals("disk") || key.equals("memory") || key.equals("gpu")) {
                List<String> list = new ArrayList<>();
                for (String item : value.split(",")) {
                    String s = item.trim();
                    if (!s.isEmpty()) {
                        list.add(s);
                    }
                }
                if (!list.isEmpty()) {
                    out.put(key, list);
                }
            } else if (!value.isEmpty()) {
                out.put(key, List.of(value));
            }
        }
        List<String> macs = macs();
        if (!macs.isEmpty()) {
            out.put("mac", macs);
        }
        return out;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    // ---------- Windows: CIM / PowerShell ----------

    private static void collectWindows(Map<String, String> parts) {
        String[] commands = {
                "try { [Console]::OutputEncoding=[System.Text.Encoding]::UTF8 } catch {}",
                "$ErrorActionPreference='SilentlyContinue'",
                "Write-Output ('cpu=' + ((Get-CimInstance Win32_Processor | Select-Object -First 1).ProcessorId))",
                "Write-Output ('board=' + ((Get-CimInstance Win32_BaseBoard | Select-Object -First 1).SerialNumber))",
                "Write-Output ('bios=' + ((Get-CimInstance Win32_BIOS | Select-Object -First 1).SerialNumber))",
                "Write-Output ('uuid=' + ((Get-CimInstance Win32_ComputerSystemProduct | Select-Object -First 1).UUID))",
                "Write-Output ('disk=' + ((Get-CimInstance Win32_DiskDrive | Where-Object { $_.SerialNumber } | ForEach-Object { $_.SerialNumber.Trim() } | Sort-Object -Unique) -join ','))",
                "Write-Output ('memory=' + ((Get-CimInstance Win32_PhysicalMemory | Where-Object { $_.SerialNumber } | ForEach-Object { $_.SerialNumber.Trim() } | Sort-Object -Unique) -join ','))",
                "Write-Output ('gpu=' + ((Get-CimInstance Win32_VideoController | Where-Object { $_.PNPDeviceID } | ForEach-Object { $_.PNPDeviceID } | Sort-Object -Unique) -join ','))",
                "Write-Output ('guid=' + (Get-ItemProperty 'HKLM:\\SOFTWARE\\Microsoft\\Cryptography').MachineGuid)"
        };
        String script = String.join("; ", commands);
        Process process = null;
        try {
            String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
            ProcessBuilder builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-EncodedCommand", encoded);
            builder.redirectErrorStream(true);
            process = builder.start();
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return;
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            for (String line : output.split("\\R")) {
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                String key = line.substring(0, eq).trim();
                if (!HW_KEYS.contains(key)) {
                    continue;
                }
                String value = line.substring(eq + 1).trim();
                if (key.equals("disk") || key.equals("memory") || key.equals("gpu")) {
                    value = cleanList(value);
                } else if (isGeneric(value)) {
                    value = "";
                }
                if (!value.isEmpty()) {
                    parts.put(key, value);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static String cleanList(String value) {
        TreeSet<String> set = new TreeSet<>();
        for (String item : value.split(",")) {
            String trimmed = item.trim();
            if (!isGeneric(trimmed)) {
                set.add(trimmed);
            }
        }
        return String.join(",", set);
    }

    /** OEM 常见的通用占位值——参与哈希没有意义，还会让不同机器看起来一样。 */
    private static boolean isGeneric(String value) {
        if (value == null) {
            return true;
        }
        String v = value.trim().toLowerCase(Locale.ROOT);
        if (v.isEmpty()) {
            return true;
        }
        if (v.matches("[0\\-\\s]+") || v.matches("[f\\-\\s]+")) {
            return true;
        }
        switch (v) {
            case "none", "null", "unknown", "n/a", "0", "default", "default string", "oem",
                 "to be filled by o.e.m.", "to be filled by o.e.m", "to be filled by oem",
                 "system serial number", "system product name", "system manufacturer",
                 "system manufacturer name", "not specified", "not available", "not applicable",
                 "chassis serial number", "base board serial number",
                 "00000000-0000-0000-0000-000000000000",
                 "03000200-0400-0500-0006-000700080009" -> {
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    // ---------- Linux / macOS: sysfs + machine-id ----------

    private static void collectPosix(Map<String, String> parts) {
        putFile(parts, "machineid", "/etc/machine-id");
        putFile(parts, "machineid2", "/var/lib/dbus/machine-id");
        putFile(parts, "board", "/sys/class/dmi/id/board_serial");
        putFile(parts, "bios", "/sys/class/dmi/id/product_serial");
        putFile(parts, "uuid", "/sys/class/dmi/id/product_uuid");
        putFile(parts, "boardname", "/sys/class/dmi/id/board_name");
        putFile(parts, "biosvendor", "/sys/class/dmi/id/bios_vendor");
    }

    private static void putFile(Map<String, String> parts, String key, String path) {
        try {
            Path p = Path.of(path);
            if (!Files.isRegularFile(p)) {
                return;
            }
            String v = Files.readString(p, StandardCharsets.UTF_8).trim();
            if (!isGeneric(v)) {
                parts.put(key, v);
            }
        } catch (Exception ignored) {
        }
    }

    // ---------- 网卡 MAC（去重） ----------

    private static List<String> macs() {
        Set<String> set = new TreeSet<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (ni.isLoopback()) {
                    continue;
                }
                byte[] mac = ni.getHardwareAddress();
                if (mac == null || mac.length == 0) {
                    continue;
                }
                StringBuilder sb = new StringBuilder();
                for (byte b : mac) {
                    sb.append(String.format("%02x", b));
                }
                String value = sb.toString();
                if (!isGeneric(value)) {
                    set.add(value);
                }
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(set);
    }
}
