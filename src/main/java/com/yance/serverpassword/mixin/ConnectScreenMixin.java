package com.yance.serverpassword.mixin;

import com.yance.serverpassword.ConnectPrompt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 拦截 ConnectScreen.startConnecting：连接前先弹出密码输入框。
 */
@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true)
    private static void yance$promptPassword(Screen parent, Minecraft mc, ServerAddress addr, ServerData data,
                                             boolean quickPlay, TransferState transfer, CallbackInfo ci) {
        if (!ConnectPrompt.bypass) {
            ci.cancel();
            ConnectPrompt.prompt(mc, parent, addr, data, quickPlay, transfer);
        }
    }
}
