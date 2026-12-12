package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierAutoStartScreen;
import com.easytier.fabric.lan.client.EasyTierGuiLayout;
import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 在"选项"界面（ESC 菜单 → 选项...，标题界面 → 选项... 同一个界面）
 * 注入 "EasyTier 联机自动启动" 按钮，打开独立的自动连接配置页。
 *
 * 摆放策略（软绑定，不依赖显示文本）：
 * 1) 优先放在底部原生 Done/Back 按钮左侧，宽度按剩余空间自适应；
 * 2) 左侧空间不足时，用重叠检测找一行空位；
 * 3) 整屏都排不下时退化为角落紧凑按钮（悬停显示完整名称）。
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenMixin extends Screen {

    private static final int PREFERRED_W = 160;
    private static final int MIN_W = 90;
    private static final int H = 20;
    private static final int EDGE = 6;

    protected OptionsScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void easytier$addAutoStartButton(CallbackInfo ci) {
        try {
            PlatformDetector.detect();
            if (!PlatformDetector.isSupported() || this.client == null) {
                return;
            }

            List<ClickableWidget> widgets = EasyTierGuiLayout.collectWidgets(this);
            // 软绑定：找到原版「完成 / Done」按钮，把入口固定放在它正下方（同宽、左对齐）
            ClickableWidget done = EasyTierGuiLayout.findByKeys(widgets, "gui.done", "gui.back");

            int gap = 4;
            int x;
            int y;
            int w;
            if (done != null) {
                w = Math.max(120, done.getWidth());
                x = done.getX() + (done.getWidth() - w) / 2;
                y = done.getY() + done.getHeight() + gap;
                int maxY = this.height - H - EDGE;
                if (y > maxY) {
                    // 原版「完成」通常贴屏幕底部，下方没有空间：把这一行整体上移，腾出本按钮的位置
                    int shift = y - maxY;
                    int newDoneY = Math.max(EDGE, done.getY() - shift);
                    done.setY(newDoneY);
                    y = newDoneY + done.getHeight() + gap;
                }
            } else {
                // 找不到原版按钮（改了文案的整合包）：居中放在屏幕底部往上两行的位置
                w = Math.min(200, Math.max(120, this.width - 40));
                x = (this.width - w) / 2;
                y = Math.max(EDGE, this.height - H - EDGE - 24);
            }

            ButtonWidget button = ButtonWidget.builder(
                            EasyTierLang.buttonAutoStartOptions(),
                            btn -> {
                                if (this.client != null) {
                                    this.client.setScreen(new EasyTierAutoStartScreen(this));
                                }
                            })
                    .dimensions(x, y, w, H)
                    .build();
            this.addDrawableChild(button);
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER
                    .info("EasyTier 选项界面入口已注入: {}x{} @ ({}, {})", w, H, x, y);
        } catch (Throwable t) {
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER
                    .warn("EasyTier 选项界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
