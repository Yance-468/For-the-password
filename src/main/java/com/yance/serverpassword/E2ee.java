package com.yance.serverpassword;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 端到端加密（E2EE）：客户端与服务器各持同一把预共享密钥（config/serverpassword.key），
 * 密码用 AES-256-GCM 加密后传输，中间无法读取或篡改。
 */
public final class E2ee {
    private E2ee() {}

    private static final SecureRandom RANDOM = new SecureRandom();
    private static byte[] key = null;

    /** 加载密钥；generateIfMissing=true 时缺失会自动生成（服务器端用），客户端传 false */
    public static boolean loadKey(boolean generateIfMissing) {
        try {
            Path file = Path.of("config", "serverpassword.key");
            if (!Files.exists(file)) {
                if (!generateIfMissing) {
                    key = null;
                    return false;
                }
                Files.createDirectories(file.getParent());
                byte[] k = new byte[32];
                RANDOM.nextBytes(k);
                Files.writeString(file, HexFormat.of().formatHex(k) + "\n", StandardCharsets.UTF_8);
            }
            String hex = Files.readString(file, StandardCharsets.UTF_8).trim();
            byte[] k = HexFormat.of().parseHex(hex);
            if (k.length != 32) {
                key = null;
                return false;
            }
            key = k;
            return true;
        } catch (Exception e) {
            key = null;
            return false;
        }
    }

    public static boolean isLoaded() {
        return key != null;
    }

    /** 加密：nonce(12) + ciphertext/tag → Base64 */
    public static String encrypt(String plain) {
        if (key == null) return null;
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[nonce.length + ct.length];
            System.arraycopy(nonce, 0, out, 0, nonce.length);
            System.arraycopy(ct, 0, out, nonce.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            return null;
        }
    }

    /** 解密；密钥不对或数据被篡改返回 null */
    public static String decrypt(String b64) {
        if (key == null || b64 == null) return null;
        try {
            byte[] in = Base64.getDecoder().decode(b64);
            if (in.length <= 12) return null;
            byte[] nonce = new byte[12];
            System.arraycopy(in, 0, nonce, 0, 12);
            byte[] ct = new byte[in.length - 12];
            System.arraycopy(in, 12, ct, 0, ct.length);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
