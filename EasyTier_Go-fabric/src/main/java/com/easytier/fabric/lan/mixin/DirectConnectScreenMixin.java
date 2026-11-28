package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.client.AutoConnectConfig;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.screen.DirectConnectScreen;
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
 * 在"直接连接"界面中注入 EasyTier 联机配置按钮和自动连接开关
 * EasyTier 按钮紧贴地址输入框下方
 */
@Mixin(DirectConnectScreen.class)
public abstract class DirectConnectScreenMixin extends Screen {

    private CyclingButtonWidget<Boolean> autoConnectToggle;
    private AutoConnectConfig autoConnectConfig;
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

        // 初始化自动连接配置
        Path configDir = this.client.runDirectory.toPath().resolve("config").resolve("easytier-go");
        autoConnectConfig = new AutoConnectConfig(configDir);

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

        // 只有在不挤占"连接"按钮时才显示提示文字
        if (connectButtonY < 0 || buttonY + 34 <= connectButtonY - 2) {
            int hintY = buttonY + 24;
            this.addDrawableChild(new net.minecraft.client.gui.widget.TextWidget(
                    cx - 100, hintY, 200, 10,
                    Text.literal("开启后连接服务器时自动启动 EasyTier 并转发端口"),
                    this.textRenderer));
        }
    }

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
