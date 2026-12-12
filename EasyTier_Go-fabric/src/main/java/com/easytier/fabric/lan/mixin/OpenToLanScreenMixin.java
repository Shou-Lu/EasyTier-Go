package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.client.EasyTierGuiLayout;
import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.OpenToLanScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 在"对局域网开放"界面注入 EasyTier 联机配置按钮。
 *
 * 软绑定：按翻译键 lanServer.start / gui.cancel 找到底部原生按钮行，
 * 在其上方挑一个空行；找不到锚点时退回几何兜底，绝不覆盖原生按钮。
 */
@Mixin(OpenToLanScreen.class)
public abstract class OpenToLanScreenMixin extends Screen {

    protected OpenToLanScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void easytier$addConfigButton(CallbackInfo ci) {
        try {
            PlatformDetector.detect();
            if (!PlatformDetector.isSupported()) {
                return;
            }

            List<ClickableWidget> widgets = EasyTierGuiLayout.collectWidgets(this);

            ClickableWidget anchor = EasyTierGuiLayout.findByKeys(widgets, "lanServer.start", "gui.cancel");
            if (anchor == null) {
                anchor = EasyTierGuiLayout.bottomMost(widgets, w -> w.getWidth() >= 100 && w.getHeight() <= 30);
            }

            int buttonW = Math.min(200, Math.max(120, this.width - 40));
            int x = (this.width - buttonW) / 2;
            int preferred = anchor != null ? EasyTierGuiLayout.above(anchor) : this.height - 52;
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
                compact = true;
            }

            ButtonWidget easyTierButton = ButtonWidget.builder(
                            EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (this.client != null) {
                                    this.client.setScreen(new EasyTierConfigScreen(this));
                                }
                            })
                    .dimensions(x, y, buttonW, EasyTierGuiLayout.BUTTON_H)
                    .build();

            this.addDrawableChild(easyTierButton);
        } catch (Throwable t) {
            // 注入失败绝不影响游戏：仅记录日志
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
