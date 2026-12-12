package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierAutoStartScreen;
import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.client.EasyTierGuiLayout;
import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.AddServerScreen;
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
 * 在"添加服务器/编辑服务器"界面注入 EasyTier 入口。
 *
 * 软绑定：按翻译键定位原生控件（addServer.resourcePack / addServer.add / gui.cancel），
 * 不再比较显示文本，语言或整合包改文本都不会影响定位。
 */
@Mixin(AddServerScreen.class)
public abstract class AddServerScreenMixin extends Screen {

    private static final int ROW_H = 20;
    private static final int HALF_GAP = 5;
    private static final int TOTAL_W = 200;

    protected AddServerScreenMixin(Text title) {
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

            // 锚点1：底部主按钮（完成 / 添加服务器）
            ClickableWidget doneButton = EasyTierGuiLayout.findByKeys(widgets,
                    "addServer.add", "gui.done", "selectServer.select");
            // 锚点2：资源包按钮（位于主按钮上方）
            ClickableWidget resourcePack = EasyTierGuiLayout.findByKeys(widgets, "addServer.resourcePack");
            // 几何兜底：最靠下的输入框
            ClickableWidget lowestField = EasyTierGuiLayout.bottomMost(widgets,
                    w -> w instanceof TextFieldWidget);

            if (doneButton == null) {
                doneButton = EasyTierGuiLayout.bottomMost(widgets, w -> w.getWidth() >= 100 && w.getHeight() <= 30);
            }

            int buttonW = Math.min(TOTAL_W, Math.max(120, this.width - 40));
            int halfW = (buttonW - HALF_GAP) / 2;
            int x = cx - buttonW / 2;

            int preferred;
            if (resourcePack != null) {
                preferred = EasyTierGuiLayout.below(resourcePack);
            } else if (lowestField != null) {
                preferred = lowestField.getY() + lowestField.getHeight() + EasyTierGuiLayout.ROW_GAP;
            } else {
                preferred = this.height / 2;
            }
            // 必须留在主按钮上方
            if (doneButton != null) {
                preferred = Math.min(preferred, EasyTierGuiLayout.above(doneButton));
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

            // 提示文字：只有下方确实还有空位时才画，避免压到底部按钮
            if (!compact && (doneButton == null || y + ROW_H + 12 <= doneButton.getY() - 2)) {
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
