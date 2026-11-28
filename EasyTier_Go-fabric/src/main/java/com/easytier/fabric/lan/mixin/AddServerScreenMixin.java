package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.client.AutoConnectConfig;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.screen.AddServerScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.List;

/**
 * 在"添加服务器/编辑服务器"界面中注入 EasyTier 联机配置按钮和自动连接开关
 * EasyTier 按钮紧贴"服务器资源包"按钮下方
 */
@Mixin(AddServerScreen.class)
public abstract class AddServerScreenMixin extends Screen {

    private CyclingButtonWidget<Boolean> autoConnectToggle;
    private AutoConnectConfig autoConnectConfig;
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

        // 初始化自动连接配置
        Path configDir = this.client.runDirectory.toPath().resolve("config").resolve("easytier-go");
        autoConnectConfig = new AutoConnectConfig(configDir);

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

        // 自动连接开关（右半，与 EasyTier 按钮同行）
        String currentAddr = addressField != null ? addressField.getText().trim() : "";
        boolean autoEnabled = autoConnectConfig.isEnabled(currentAddr);
        if (autoEnabled && !currentAddr.isEmpty()) {
            AutoConnectConfig.AutoConnectEntry existingEntry = autoConnectConfig.get(currentAddr);
            fillAutoConnectEntry(existingEntry);
            autoConnectConfig.put(currentAddr, existingEntry);
        }
        autoConnectToggle = CyclingButtonWidget.<Boolean>builder(val ->
                        Text.literal(val ? "开" : "关"))
                .values(List.of(true, false))
                .initially(autoEnabled)
                .build(cx + 5, buttonY, 95, 20,
                        Text.literal("自动连接"),
                        (btn, val) -> {
                            if (addressField != null) {
                                String addr = addressField.getText().trim();
                                if (!addr.isEmpty()) {
                                    AutoConnectConfig.AutoConnectEntry entry = autoConnectConfig.get(addr);
                                    entry.enabled = val;
                                    if (val) {
                                        fillAutoConnectEntry(entry);
                                    }
                                    autoConnectConfig.put(addr, entry);
                                }
                            }
                        });
        autoConnectToggle.setTooltip(Tooltip.of(Text.literal(
                "开启后连接此服务器时会自动启动 EasyTier，并把虚拟 IP 连接转换到本机端口")));
        this.addDrawableChild(autoConnectToggle);

        // 只有在不挤占底部按钮时才显示提示文字
        if (bottomButtonY < 0 || buttonY + 34 <= bottomButtonY - 2) {
            int hintY = buttonY + 24;
            this.addDrawableChild(new net.minecraft.client.gui.widget.TextWidget(
                    cx - 100, hintY, 200, 10,
                    Text.literal("开启后连接服务器时自动启动 EasyTier 并转发端口"),
                    this.textRenderer));
        }
    }

    /**
     * 自动连接开关第一次开启时，用最近使用/保存的 EasyTier 配置补全条目，
     * 避免只保存了一个 enabled 标记。
     */
    private void fillAutoConnectEntry(AutoConnectConfig.AutoConnectEntry entry) {
        if (entry.hasNetwork()) {
            return;
        }
        try {
            TomlConfig preferred = EasyTierService.getInstance().getPreferredSettings();
            if (preferred != null) {
                entry.networkName = preferred.getNetworkName();
                entry.relayServer = preferred.getRelayServer();
                entry.networkSecret = preferred.getNetworkSecret();
                entry.devName = preferred.getDevName();
            }
        } catch (Exception ignored) {
        }
    }
}
