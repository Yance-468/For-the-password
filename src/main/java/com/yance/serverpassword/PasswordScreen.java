package com.yance.serverpassword;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * 连接服务器前的密码输入界面。
 */
public class PasswordScreen extends Screen {
    private final Screen parent;
    private final Minecraft mc;
    private final Consumer<String> onSubmit;
    private EditBox input;

    public PasswordScreen(Screen parent, Minecraft mc, Consumer<String> onSubmit) {
        super(Component.literal("输入服务器密码"));
        this.parent = parent;
        this.mc = mc;
        this.onSubmit = onSubmit;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        this.input = new EditBox(this.font, cx - 100, cy - 10, 200, 20, Component.literal("密码"));
        this.input.setMaxLength(64);
        this.input.setFocused(true);
        this.addRenderableWidget(this.input);
        this.setFocused(this.input);

        this.addRenderableWidget(Button.builder(Component.literal("连接"), b -> {
            String pw = this.input.getValue();
            if (pw != null && !pw.isEmpty()) {
                onSubmit.accept(pw);
            }
        }).bounds(cx - 100, cy + 20, 95, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("取消"), b -> mc.setScreen(parent))
                .bounds(cx + 5, cy + 20, 95, 20).build());
    }

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(gui, mouseX, mouseY, partialTick);
        gui.drawCenteredString(this.font, this.title, this.width / 2, this.height / 2 - 50, 0xFFFFFF);
        gui.drawCenteredString(this.font, Component.literal("密码只能是数字 0-9"), this.width / 2, this.height / 2 - 35, 0xAAAAAA);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
