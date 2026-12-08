package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierAutoStartScreen;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.DirectConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在"直接连接"界面中注入 EasyTier 联机配置按钮和自动连接配置页入口。
 * EasyTier 按钮紧贴地址输入框下方。
 */
@Mixin(DirectConnectScreen.class)
public abstract class DirectConnectScreenMixin extends Screen {

    private TextFieldWidget addressField;

    protected DirectConnectScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addEasyTierButton(CallbackInfo ci) {
        PlatformDetector.detect();
        if (!PlatformDetector.isSupported()) {
            return;
        }

        int cx = this.width / 2;

        // 找到地址输入框作为锚点
        for (var child : this.children()) {
            if (child instanceof TextFieldWidget field) {
                addressField = field;
                break;
            }
        }

        // 找到底部"连接"按钮，EasyTier 行必须放在它上方，避免把按钮挤出屏幕
        int connectButtonY = -1;
        for (var child : this.children()) {
            if (child instanceof ClickableWidget widget) {
                String msg = widget.getMessage().getString();
                if (msg.equals("连接") || msg.equals("Connect")
                        || msg.equals("加入服务器") || msg.equals("Join Server")) {
                    connectButtonY = Math.max(connectButtonY, widget.getY());
                }
            }
        }

        int anchorBottom = addressField != null
                ? addressField.getY() + addressField.getHeight()
                : this.height / 4 + 96;
        int buttonY = anchorBottom + 4;
        if (connectButtonY > 0) {
            int maxRowY = connectButtonY - 24;
            if (buttonY > maxRowY) {
                buttonY = Math.max(anchorBottom, maxRowY);
            }
        }

        // EasyTier 配置按钮（左半）
        ButtonWidget easyTierButton = ButtonWidget.builder(
                        Text.literal("EasyTier 联机配置"),
                        btn -> {
                            if (this.client != null) {
                                this.client.setScreen(new EasyTierConfigScreen(this));
                            }
                        })
                .dimensions(cx - 100, buttonY, 95, 20)
                .build();
        this.addDrawableChild(easyTierButton);

        // 自动连接配置入口（右半）：打开独立的自动启动单一配置页
        ButtonWidget autoConnectButton = ButtonWidget.builder(
                        Text.literal("自动连接设置"),
                        btn -> {
                            if (this.client != null) {
                                this.client.setScreen(new EasyTierAutoStartScreen(this));
                            }
                        })
                .dimensions(cx + 5, buttonY, 95, 20)
                .build();
        this.addDrawableChild(autoConnectButton);

        // 只有在不挤占"连接"按钮时才显示提示文字
        if (connectButtonY < 0 || buttonY + 34 <= connectButtonY - 2) {
            int hintY = buttonY + 24;
            this.addDrawableChild(new net.minecraft.client.gui.widget.TextWidget(
                    cx - 100, hintY, 200, 10,
                    Text.literal("自动连接设置：进入多人联机页时自动启动一份 TOML 配置"),
                    this.textRenderer));
        }
    }
}
