package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierAutoStartScreen;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.client.EasyTierGuiLayout;
import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.DirectConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 在"直接连接"界面注入 EasyTier 入口。
 *
 * 软绑定：底部"连接"按钮通过翻译键 selectServer.select / gui.done 定位，
 * 地址输入框按几何结构取最靠下的输入框，不再比较显示文本。
 */
@Mixin(DirectConnectScreen.class)
public abstract class DirectConnectScreenMixin extends Screen {

    private static final int ROW_H = 20;
    private static final int HALF_GAP = 5;
    private static final int TOTAL_W = 200;

    protected DirectConnectScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void easytier$addButtons(CallbackInfo ci) {
        try {
            PlatformDetector.detect();
            if (!PlatformDetector.isSupported()) {
                return;
            }

            List<ClickableWidget> widgets = EasyTierGuiLayout.collectWidgets(this);
            int cx = this.width / 2;

            ClickableWidget connectButton = EasyTierGuiLayout.findByKeys(widgets,
                    "selectServer.select", "gui.done", "multiplayer.connect");
            if (connectButton == null) {
                connectButton = EasyTierGuiLayout.bottomMost(widgets, w -> w.getWidth() >= 100 && w.getHeight() <= 30);
            }
            ClickableWidget addressField = EasyTierGuiLayout.bottomMost(widgets, w -> w instanceof TextFieldWidget);

            int buttonW = Math.min(TOTAL_W, Math.max(120, this.width - 40));
            int halfW = (buttonW - HALF_GAP) / 2;
            int x = cx - buttonW / 2;

            int preferred = addressField != null
                    ? addressField.getY() + addressField.getHeight() + EasyTierGuiLayout.ROW_GAP
                    : this.height / 2;
            if (connectButton != null) {
                preferred = Math.min(preferred, EasyTierGuiLayout.above(connectButton));
            }
            int y = EasyTierGuiLayout.findFreeRow(widgets, preferred, x, buttonW, this.height, widgets);
            boolean compact = false;
            if (y == EasyTierGuiLayout.NO_ROW) {
                int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, this.width, this.height);
                if (spot == null) {
                    return;
                }
                x = spot[0];
                y = spot[1];
                buttonW = EasyTierGuiLayout.COMPACT;
                halfW = buttonW;
                compact = true;
            }

            ButtonWidget easyTierButton = ButtonWidget.builder(
                            compact ? Text.literal("ET") : EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (this.client != null) {
                                    this.client.setScreen(new EasyTierConfigScreen(this));
                                }
                            })
                    .dimensions(x, y, halfW, ROW_H)
                    .build();
            this.addDrawableChild(easyTierButton);

            if (!compact) {
                ButtonWidget autoConnectButton = ButtonWidget.builder(
                                EasyTierLang.buttonAutoStart(),
                                btn -> {
                                    if (this.client != null) {
                                        this.client.setScreen(new EasyTierAutoStartScreen(this));
                                    }
                                })
                        .dimensions(x + halfW + HALF_GAP, y, halfW, ROW_H)
                        .build();
                this.addDrawableChild(autoConnectButton);
            } else {
                easyTierButton.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                        EasyTierLang.msgAutoStartHint()));
            }

            if (connectButton == null || y + ROW_H + 12 <= connectButton.getY() - 2) {
                this.addDrawableChild(new TextWidget(
                        x, y + ROW_H + 2, buttonW, 10,
                        EasyTierLang.msgAutoStartHint(),
                        this.textRenderer));
            }
        } catch (Throwable t) {
            // 注入失败绝不影响游戏：仅记录日志
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
