package com.yance.serverpassword;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ServerPassword —— 服务器访问密码 + 防爆破封禁。
 *
 * 客户端在连接前用 /serverpassword <密码> 设置密码，连入时自动上报；
 * 服务器校验，错误累计 10 次封禁 10 分钟，25 次封禁 10 小时（按 IP）。
 */
@Mod("serverpassword")
@net.neoforged.fml.common.EventBusSubscriber(modid = "serverpassword")
public class ServerPasswordMod {
    public static final Logger LOGGER = LoggerFactory.getLogger("serverpassword");

    public static String password = "";
    public static boolean enabled = true;
    public static int library = 0;
    public static int ban10MinuteThreshold = 10;
    public static int ban10HourThreshold = 25;

    /** IP -> 连续错误次数 */
    private static final Map<String, Integer> fails = new ConcurrentHashMap<>();
    /** IP -> 封禁截止时间（毫秒） */
    private static final Map<String, Long> bannedUntil = new ConcurrentHashMap<>();
    /** 已加入、尚未上报密码的玩家 -> 截止 tick */
    private static final Map<UUID, Long> pending = new ConcurrentHashMap<>();
    /** 玩家 -> 本次连接随机选定的密码库 */
    private static final Map<UUID, Integer> playerLibrary = new ConcurrentHashMap<>();

    public ServerPasswordMod(IEventBus modEventBus) {
        modEventBus.addListener(this::registerPayloads);
        loadConfig();
        LOGGER.info("[ServerPassword] loaded. enabled={}, passwordSet={}", enabled, !password.isEmpty());
    }

    // ---------- 配置 ----------

    public static void loadConfig() {
        try {
            Path file = Path.of("config", "serverpassword.txt");
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, """
                        # ServerPassword 配置
                        enabled=true
                        # 密码库：0=随机（每次连接随机选一个） 1=符号 2=拼音 3=qwerty 4=数字
                        library=0
                        # 服务器访问密码（只能是数字 0-9，留空 = 不校验）
                        password=
                        # 连续错误达到多少次封禁 10 分钟
                        ban10MinuteThreshold=10
                        # 连续错误达到多少次封禁 10 小时
                        ban10HourThreshold=25
                        """, StandardCharsets.UTF_8);
            }
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                int idx = line.indexOf('=');
                if (idx <= 0) continue;
                String key = line.substring(0, idx).trim();
                String value = line.substring(idx + 1).trim();
                switch (key) {
                    case "enabled" -> enabled = Boolean.parseBoolean(value);
                    case "library" -> library = Integer.parseInt(value);
                    case "password" -> password = value;
                    case "ban10MinuteThreshold" -> ban10MinuteThreshold = Integer.parseInt(value);
                    case "ban10HourThreshold" -> ban10HourThreshold = Integer.parseInt(value);
                }
            }
            if (!password.isEmpty() && !PasswordCipher.isDigits(password)) {
                LOGGER.error("[ServerPassword] config 里的 password 必须全是数字 0-9，已忽略");
                password = "";
            }
            // 密码库只在专用服务器从外部文件加载；客户端不落盘，由服务器连接时下发送达
            if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.DEDICATED_SERVER) {
                PasswordCipher.load(Path.of("config", "serverpassword-libraries.txt"));
                LOGGER.info("[ServerPassword] loaded {} cipher libraries", PasswordCipher.libraryCount());
            }
        } catch (Exception e) {
            LOGGER.error("[ServerPassword] failed to load config", e);
        }
    }

    // ---------- 网络 ----------

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(PasswordPayload.TYPE, PasswordPayload.STREAM_CODEC, ServerPasswordMod::handlePassword);
        registrar.playToClient(LibrariesPayload.TYPE, LibrariesPayload.STREAM_CODEC, ClientPasswordCmd::handleLibraries);
    }

    private static void handlePassword(PasswordPayload payload, IPayloadContext context) {
        if (!enabled) return;
        if (!(context.player() instanceof ServerPlayer player)) return;
        pending.remove(player.getUUID());
        String ip = ipOf(player);
        long now = System.currentTimeMillis();

        Long banned = bannedUntil.get(ip);
        if (banned != null && banned > now) {
            long remain = (banned - now) / 1000L;
            disconnect(player, "§c[ServerPassword] 你已被封禁，剩余 " + remain + " 秒");
            return;
        }
        if (password.isEmpty()) {
            LOGGER.warn("[ServerPassword] password not set, accepting {}", player.getGameProfile().getName());
            return;
        }
        int lib = playerLibrary.getOrDefault(player.getUUID(), library > 0 ? library : 1);
        String decrypted = PasswordCipher.decrypt(lib, payload.password());
        if (decrypted == null || !password.equals(decrypted)) {
            int f = fails.merge(ip, 1, Integer::sum);
            long banUntil = 0;
            if (f >= ban10HourThreshold) {
                // 达到 25 次：封禁 10 小时，并重置计数
                banUntil = now + 10L * 3600L * 1000L;
                fails.put(ip, 0);
            } else if (f >= ban10MinuteThreshold) {
                // 达到 10 次：封禁 10 分钟（不重置，累计到 25 次升 10 小时）
                banUntil = now + 10L * 60L * 1000L;
            }
            if (banUntil > 0) {
                bannedUntil.put(ip, banUntil);
            }
            LOGGER.warn("[ServerPassword] {} wrong password (ip={}, fail={})",
                    player.getGameProfile().getName(), ip, f);
            disconnect(player, "§c[ServerPassword] 密码错误！第 " + f + " 次失败" + (banUntil > 0 ? "，已封禁" : ""));
        } else {
            fails.remove(ip);
            LOGGER.info("[ServerPassword] {} accepted", player.getGameProfile().getName());
        }
    }

    private static String ipOf(ServerPlayer player) {
        try {
            return player.getIpAddress();
        } catch (Throwable t) {
            return String.valueOf(player.getUUID());
        }
    }

    private static void disconnect(ServerPlayer player, String message) {
        player.connection.disconnect(Component.literal(message));
    }

    // ---------- 事件 ----------

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!enabled) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        String ip = ipOf(player);
        long now = System.currentTimeMillis();
        Long banned = bannedUntil.get(ip);
        if (banned != null && banned > now) {
            long remain = (banned - now) / 1000L;
            disconnect(player, "§c[ServerPassword] 你已被封禁，剩余 " + remain + " 秒");
            return;
        }
        // 随机挑一个密码库（config library=0 随机，1-N 强制指定）
        int count = Math.max(1, PasswordCipher.libraryCount());
        int lib = (library > 0 && library <= count) ? library : (1 + player.server.overworld().getRandom().nextInt(count));
        playerLibrary.put(player.getUUID(), lib);
        PacketDistributor.sendToPlayer(player, new LibrariesPayload(PasswordCipher.serialize(), lib));
        LOGGER.info("[ServerPassword] {} uses library {} / {}", player.getGameProfile().getName(), lib, count);

        pending.put(player.getUUID(), player.server.overworld().getGameTime() + 100L);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!enabled || pending.isEmpty()) return;
        long now = event.getServer().overworld().getGameTime();
        for (Map.Entry<UUID, Long> e : pending.entrySet()) {
            if (now > e.getValue()) {
                ServerPlayer player = event.getServer().getPlayerList().getPlayer(e.getKey());
                pending.remove(e.getKey());
                if (player != null) {
                    LOGGER.warn("[ServerPassword] {} rejected: no password received", player.getGameProfile().getName());
                    disconnect(player, "§c[ServerPassword] 请先设置服务器密码（未检测到本模组或未输入密码）。");
                }
            }
        }
    }
}
