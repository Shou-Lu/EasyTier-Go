package com.easytier.forge.lan.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * 自动启动 EasyTier / 建立本地转发时的等待界面。
 * 不会阻塞渲染线程，失败时在当前界面显示原因。
 */
public class EasyTierConnectingScreen extends Screen {

    private final Screen parent;
    private final String target;
    private String status;
    private String error;
    private Button actionButton;

    public EasyTierConnectingScreen(Screen parent, String target) {
        super(EasyTierLang.titleConnecting());
        this.parent = parent;
        this.target = target;
        this.status = "正在准备 EasyTier 网络...";
    }

    @Override
    protected void init() {
        int y = this.height / 2 + 34;
        this.actionButton = Button.builder(EasyTierLang.buttonCancel(), btn -> onCancel())
                .bounds(this.width / 2 - 60, y, 120, 20)
                .build();
        this.addRenderableWidget(this.actionButton);
    }

    public void setStatus(String status) {
        this.status = status != null ? status : "";
        this.error = null;
        if (this.actionButton != null) {
            this.actionButton.setMessage(EasyTierLang.buttonCancel());
        }
    }

    public void setError(String error) {
        this.error = error != null ? error : "未知错误";
        if (this.actionButton != null) {
            this.actionButton.setMessage(EasyTierLang.buttonBack());
        }
    }

    private void onCancel() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title,
                this.width / 2, this.height / 2 - 58, 0xFFFFFF);
        graphics.drawCenteredString(this.font, EasyTierLang.labelTarget(this.target),
                this.width / 2, this.height / 2 - 38, 0xA0A0A0);

        if (this.error != null) {
            int color = 0xFF5555;
            List<FormattedCharSequence> lines =
                    this.font.split(Component.literal(this.error), this.width - 50);
            int y = this.height / 2 - 14;
            for (FormattedCharSequence line : lines) {
                graphics.drawCenteredString(this.font, line, this.width / 2, y, color);
                y += this.font.lineHeight + 2;
            }
        } else {
            graphics.drawCenteredString(this.font, Component.literal(this.status),
                    this.width / 2, this.height / 2 - 8, 0x55FF55);
        }

        super.render(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void onClose() {
        onCancel();
    }
}
