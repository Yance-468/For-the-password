package com.yance.serverpassword;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端：/serverpassword 命令设置密码（连接前在聊天里设置也可，优先级高于配置文件）。
 */
@Mod.EventBusSubscriber(modid = "serverpassword", value = Dist.CLIENT)
public final class ClientPasswordCmd {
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
}
