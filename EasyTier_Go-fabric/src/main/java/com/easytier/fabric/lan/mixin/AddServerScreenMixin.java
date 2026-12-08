package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierAutoStartScreen;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.AddServerScreen;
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
 * 在"添加服务器/编辑服务器"界面中注入 EasyTier 联机配置按钮和自动连接配置页入口。
 * EasyTier 按钮紧贴"服务器资源包"按钮下方。
 */
@Mixin(AddServerScreen.class)
public abstract class AddServerScreenMixin extends Screen {

    private TextFieldWidget addressField;

    protected AddServerScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addEasyTierButton(CallbackInfo ci) {
        PlatformDetector.detect();
        if (!PlatformDetector.isSupported()) {
            return;
        }

        int cx = this.width / 2;

        // 找到地址输入框（优先选择内容像地址的输入框，否则取最后一个输入框）
        TextFieldWidget lastField = null;
        for (var child : this.children()) {
            if (child instanceof TextFieldWidget field) {
                lastField = field;
                String text = field.getText().trim();
                if (text.contains(":") || text.contains(".")) {
                    addressField = field;
                    break;
                }
            }
        }
        if (addressField == null) {
            addressField = lastField;
        }

        // 查找"服务器资源包"按钮作为锚点
        ClickableWidget resourcePackButton = null;
        for (var child : this.children()) {
            if (child instanceof ClickableWidget widget) {
                String msg = widget.getMessage().getString();
                if (msg.contains("服务器资源包") || msg.contains("Server Resource Packs")
                        || msg.contains("资源包") || msg.contains("Resource Pack")) {
                    resourcePackButton = widget;
                    break;
                }
            }
        }

        // 找到底部"添加服务器"按钮，EasyTier 行必须放在它上方，避免把按钮挤出屏幕
        int bottomButtonY = -1;
        for (var child : this.children()) {
            if (child instanceof ClickableWidget widget) {
                String msg = widget.getMessage().getString();
                if (msg.equals("添加服务器") || msg.equals("Add Server")
                        || msg.equals("完成") || msg.equals("Done")) {
                    bottomButtonY = Math.max(bottomButtonY, widget.getY());
                }
            }
        }

        int anchorBottom = resourcePackButton != null
                ? resourcePackButton.getY() + resourcePackButton.getHeight()
                : (addressField != null ? addressField.getY() + addressField.getHeight()
                : this.height / 4 + 104);
        int buttonY = anchorBottom + 4;
        if (bottomButtonY > 0) {
            // 留 24 像素给 EasyTier 行（按钮 20 + 间距 4）
            int maxRowY = bottomButtonY - 24;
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

        // 只有在不挤占底部按钮时才显示提示文字
        if (bottomButtonY < 0 || buttonY + 34 <= bottomButtonY - 2) {
            int hintY = buttonY + 24;
            this.addDrawableChild(new net.minecraft.client.gui.widget.TextWidget(
                    cx - 100, hintY, 200, 10,
                    Text.literal("自动连接设置：进入多人联机页时自动启动一份 TOML 配置"),
                    this.textRenderer));
        }
    }
}
