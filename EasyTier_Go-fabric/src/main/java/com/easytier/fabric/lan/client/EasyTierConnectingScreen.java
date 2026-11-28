package com.easytier.fabric.lan.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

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
    private ButtonWidget actionButton;

    public EasyTierConnectingScreen(Screen parent, String target) {
        super(Text.literal("EasyTier 联机"));
        this.parent = parent;
        this.target = target;
        this.status = "正在准备 EasyTier 网络...";
    }

    @Override
    protected void init() {
        int y = this.height / 2 + 34;
        this.actionButton = ButtonWidget.builder(Text.literal("取消"), btn -> onCancel())
                .dimensions(this.width / 2 - 60, y, 120, 20)
                .build();
        this.addDrawableChild(this.actionButton);
    }

    public void setStatus(String status) {
        this.status = status != null ? status : "";
        this.error = null;
        if (this.actionButton != null) {
            this.actionButton.setMessage(Text.literal("取消"));
        }
    }

    public void setError(String error) {
        this.error = error != null ? error : "未知错误";
        if (this.actionButton != null) {
            this.actionButton.setMessage(Text.literal("返回"));
        }
    }

    private void onCancel() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title,
                this.width / 2, this.height / 2 - 58, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.literal("目标: " + this.target),
                this.width / 2, this.height / 2 - 38, 0xA0A0A0);

        if (this.error != null) {
            int color = 0xFF5555;
            List<net.minecraft.text.OrderedText> lines =
                    this.textRenderer.wrapLines(Text.literal(this.error), this.width - 50);
            int y = this.height / 2 - 14;
            for (net.minecraft.text.OrderedText line : lines) {
                context.drawCenteredTextWithShadow(this.textRenderer, line,
                        this.width / 2, y, color);
                y += this.textRenderer.fontHeight + 2;
            }
        } else {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    Text.literal(this.status), this.width / 2, this.height / 2 - 8, 0x55FF55);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public void close() {
        onCancel();
    }
}
