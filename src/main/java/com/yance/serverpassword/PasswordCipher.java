package com.yance.serverpassword;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 密码代换加密。
 *
 * 库不写死在模组里，也不长期存放：
 *  - 服务器：从 config/serverpassword-libraries.txt 读取；
 *  - 客户端：连接服务器时由服务器通过网络下发到内存，进服后立即 clear()。
 */
public final class PasswordCipher {
    private PasswordCipher() {}

    /** 当前内存中的库；null 表示尚未加载/已清除 */
    private static volatile String[][] libraries = null;

    public static boolean isLoaded() {
        return libraries != null && libraries.length > 0;
    }

    public static int libraryCount() {
        return libraries == null ? 0 : libraries.length;
    }

    public static boolean isValidLibrary(int lib) {
        return libraries != null && lib >= 1 && lib <= libraries.length;
    }

    public static void setLibraries(String[][] libs) {
        libraries = libs;
    }

    /** 清空内存中的库（客户端进服后调用） */
    public static void clear() {
        libraries = null;
    }

    /** 序列化成可传输字符串（libraryN=以空格分隔的 10 个串） */
    public static String serialize() {
        if (libraries == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < libraries.length; i++) {
            if (i > 0) sb.append('\n');
            sb.append("library").append(i + 1).append('=');
            sb.append(String.join(" ", libraries[i]));
        }
        return sb.toString();
    }

    /** 从字符串解析出库（用于客户端接收服务器下发的库） */
    public static void parse(String text) {
        try {
            libraries = parseLines(text);
        } catch (Exception e) {
            libraries = null;
        }
    }

    /** 从外部文件加载密码库；文件不存在会创建空模板 */
    public static void load(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, """
                        # 密码库定义（每库 10 个，空格分隔，顺序对应数字 0..9）
                        # 本文件不属于模组 jar，由服务器和客户端各自维护，必须一致。
                        # 请把下面每一行替换成你自己的库（等号后写 10 个替换串）：
                        # library1=
                        # library2=
                        # library3=
                        # library4=
                        """, StandardCharsets.UTF_8);
            }
            libraries = parseLines(Files.readString(file, StandardCharsets.UTF_8));
        } catch (Exception e) {
            libraries = null;
        }
    }

    private static String[][] parseLines(String text) {
        Map<Integer, String[]> parsed = new TreeMap<>();
        for (String line : text.split("\\R")) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            int idx = line.indexOf('=');
            if (idx <= 0) continue;
            String key = line.substring(0, idx).trim();
            if (!key.startsWith("library")) continue;
            int libNo;
            try {
                libNo = Integer.parseInt(key.substring("library".length()).trim());
            } catch (NumberFormatException e) {
                continue;
            }
            String[] parts = line.substring(idx + 1).trim().split(" ");
            if (parts.length == 10) {
                parsed.put(libNo, parts);
            }
        }
        return parsed.values().toArray(new String[0][]);
    }

    public static boolean isDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** 数字密码 -> 加密串 */
    public static String encrypt(int lib, String digits) {
        if (!isLoaded()) return null;
        String[] table = libraries[clampIndex(lib)];
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            int d = digits.charAt(i) - '0';
            sb.append(table[d]);
        }
        return sb.toString();
    }

    /** 加密串 -> 数字密码；未加载或非法内容返回 null */
    public static String decrypt(int lib, String enc) {
        if (!isLoaded() || enc == null) return null;
        String[] table = libraries[clampIndex(lib)];
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < enc.length()) {
            int bestDigit = -1;
            int bestLen = 0;
            for (int d = 0; d < 10; d++) {
                String s = table[d];
                if (!s.isEmpty() && enc.startsWith(s, i) && s.length() > bestLen) {
                    bestLen = s.length();
                    bestDigit = d;
                }
            }
            if (bestDigit < 0) return null;
            sb.append((char) ('0' + bestDigit));
            i += bestLen;
        }
        return sb.toString();
    }

    private static int clampIndex(int lib) {
        if (libraries.length == 0) return 0;
        int idx = lib - 1;
        return (idx >= 0 && idx < libraries.length) ? idx : 0;
    }
}
