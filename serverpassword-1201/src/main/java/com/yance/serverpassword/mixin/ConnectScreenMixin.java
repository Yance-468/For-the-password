package com.yance.serverpassword.mixin;

import com.yance.serverpassword.ConnectPrompt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1.20.1：ConnectScreen.startConnecting(Screen, Minecraft, ServerAddress, ServerData) 为 4 参数。
 */
@Mixin(ConnectScreen.class)
public class ConnectScreenMixin {
    @Inject(method = "startConnecting", at = @At("HEAD"), cancellable = true)
    private static void yance$promptPassword(Screen parent, Minecraft mc, ServerAddress addr, ServerData data,
                                             boolean quickPlay, CallbackInfo ci) {
        if (!ConnectPrompt.bypass) {
            ci.cancel();
            ConnectPrompt.prompt(mc, parent, addr, data);
        }
    }
}
