package com.yance.serverpassword;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端：密钥库由服务器在连接时下发到内存，密码发出后立即清除（磁盘/内存都不长期存库）。
 *  密码来源优先级：/serverpassword 命令设置 > 客户端 config/serverpassword.txt
 */
@EventBusSubscriber(modid = "serverpassword", value = Dist.CLIENT)
public final class ClientPasswordCmd {
    /** 缓存的密码（由 /serverpassword 命令设置，可覆盖配置文件） */
    public static String cached = "";

    @SubscribeEvent
    public static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("serverpassword")
                .then(Commands.argument("password", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            String input = StringArgumentType.getString(ctx, "password");
                            if (!PasswordCipher.isDigits(input)) {
                                ctx.getSource().sendFailure(Component.literal("§c[ServerPassword] 密码只能是数字 0-9"));
                                return 0;
                            }
                            cached = input;
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§a[ServerPassword] 密码已设置: §f" + cached), false);
                            return 1;
                        })));
    }

    /** 服务器下发 E2EE 加密后的密码库 -> 解密到内存、用指定库编码密码并 E2EE 加密上报，随后立即清除内存中的库 */
    public static void handleLibraries(LibrariesPayload payload, IPayloadContext context) {
        try {
            // 每次连接重新读一下密钥文件，支持热更新
            E2ee.loadKey(false);
            String libs = E2ee.decrypt(payload.libs());
            if (libs == null) {
                context.enqueueWork(() -> notifyPlayer("§c[ServerPassword] E2EE 解密失败：缺少或错误的 config/serverpassword.key（请复制服务器的密钥文件）"));
                return;
            }
            PasswordCipher.parse(libs);
            String pw = !cached.isEmpty() ? cached : ServerPasswordMod.password;
            if (!pw.isEmpty()) {
                // 先用本次连接的密码库编码，再用预共享密钥做 AES-256-GCM 端到端加密
                String encoded = PasswordCipher.encrypt(payload.chosen(), pw);
                String sealed = E2ee.encrypt(encoded);
                if (sealed != null) {
                    PacketDistributor.sendToServer(new PasswordPayload(sealed, MachineId.componentsEncoded()));
                } else {
                    context.enqueueWork(() -> notifyPlayer("§c[ServerPassword] 缺少 E2EE 密钥，无法登录：请把服务器的 config/serverpassword.key 复制到客户端 config/ 目录"));
                }
            }
        } finally {
            // 密码已发出，立即清空客户端内存中的库
            PasswordCipher.clear();
        }
    }

    private static void notifyPlayer(String message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(message), false);
        }
    }
}
