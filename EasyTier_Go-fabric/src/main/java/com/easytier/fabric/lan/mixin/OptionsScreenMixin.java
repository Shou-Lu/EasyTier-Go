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
            ClickableWidget done = EasyTierGuiLayout.findByKeys(widgets, "gui.done", "gui.back");

            int x = EDGE;
            int y = this.height - H - EDGE;
            int w = PREFERRED_W;
            boolean compact = false;

            if (done != null) {
                y = done.getY();
                int spaceLeft = done.getX() - EDGE - 6;
                if (spaceLeft >= MIN_W) {
                    w = Math.min(PREFERRED_W, spaceLeft);
                } else {
                    // 底部左侧空间不足：找一行空位
                    y = EasyTierGuiLayout.findFreeRow(widgets, this.height - H - EDGE,
                            x, PREFERRED_W, this.height, widgets);
                    if (y == EasyTierGuiLayout.NO_ROW) {
                        int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, this.width, this.height);
                        if (spot == null) {
                            return;
                        }
                        x = spot[0];
                        y = spot[1];
                        w = EasyTierGuiLayout.COMPACT;
                        compact = true;
                    }
                }
            } else {
                y = EasyTierGuiLayout.findFreeRow(widgets, this.height - H - EDGE,
                        x, PREFERRED_W, this.height, widgets);
                if (y == EasyTierGuiLayout.NO_ROW) {
                    int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, this.width, this.height);
                    if (spot == null) {
                        return;
                    }
                    x = spot[0];
                    y = spot[1];
                    w = EasyTierGuiLayout.COMPACT;
                    compact = true;
                }
            }

            ButtonWidget button = ButtonWidget.builder(
                            compact ? Text.literal("ET") : EasyTierLang.buttonAutoStartOptions(),
                            btn -> {
                                if (this.client != null) {
                                    this.client.setScreen(new EasyTierAutoStartScreen(this));
                                }
                            })
                    .dimensions(x, y, w, H)
                    .build();
            if (compact) {
                button.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                        EasyTierLang.buttonAutoStartOptions()));
            }
            this.addDrawableChild(button);
        } catch (Throwable t) {
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER
                    .warn("EasyTier 选项界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
