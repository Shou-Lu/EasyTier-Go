package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.client.EasyTierGuiLayout;
import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.screen.GameMenuScreen;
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
 * 在暂停菜单（ESC 菜单）中注入 EasyTier 联机按钮。
 *
 * 定位方式（软绑定，不依赖显示文本）：
 * 1) 先按原版翻译键找“断开连接 / 保存并退出到标题”按钮（menu.disconnect / menu.returnToMenu），
 *    与当前语言无关；
 * 2) 找不到时按几何结构取屏幕最靠下的原生按钮作为锚点；
 * 3) 最后在该锚点附近挑一个不与任何已有控件重叠的行。
 *
 * 这样在多人游戏（按钮是“断开连接”）、任意语言、以及改过按钮文本的整合包里都不会错位。
 */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {

    /** 界面宽度上限内可用的按钮宽度 */
    private static final int MAX_BUTTON_W = 204;

    protected GameMenuScreenMixin(Text title) {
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

            // ===== 1. 按翻译键定位底部按钮（语言无关） =====
            ClickableWidget anchor = EasyTierGuiLayout.findByKeys(widgets,
                    "menu.disconnect", "menu.returnToMenu", "menu.returnToGame");

            // ===== 2. 几何兜底：屏幕最靠下且宽度接近整行的按钮 =====
            if (anchor == null) {
                int minWidth = Math.min(MAX_BUTTON_W, this.width - 40) / 2;
                anchor = EasyTierGuiLayout.bottomMost(widgets,
                        w -> w.getWidth() >= minWidth && w.getHeight() <= 30);
            }

            // ===== 3. 挑一个空行 =====
            int buttonW = Math.min(MAX_BUTTON_W, Math.max(120, this.width - 40));
            int x = (this.width - buttonW) / 2;
            // 优先放在锚点（断开连接/保存并退出）正下方，这也是本模组一直想表达的位置
            int preferred = anchor != null
                    ? EasyTierGuiLayout.below(anchor)
                    : this.height / 4 + 104;
            int y = EasyTierGuiLayout.findFreeRow(widgets, preferred, x, buttonW,
                    this.height, widgets);
            boolean compact = false;
            if (y == EasyTierGuiLayout.NO_ROW) {
                // 整屏被原版/整合包按钮占满，退到角落按钮，保证一定可见且不重叠
                int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, this.width, this.height);
                if (spot == null) {
                    return;
                }
                x = spot[0];
                y = spot[1];
                buttonW = EasyTierGuiLayout.COMPACT;
                compact = true;
            }

            // 最后一道保险：绝不覆盖锚点按钮本身
            if (anchor != null && y != EasyTierGuiLayout.NO_ROW && !compact
                    && EasyTierGuiLayout.overlapsAny(List.of(anchor), x, y, buttonW,
                    EasyTierGuiLayout.BUTTON_H)) {
                y = EasyTierGuiLayout.clampTop(
                        anchor.getY() + anchor.getHeight() + EasyTierGuiLayout.ROW_GAP, this.height);
            }


            ButtonWidget easyTierButton = ButtonWidget.builder(
                            compact ? Text.literal("ET") : EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (this.client != null) {
                                    this.client.setScreen(new EasyTierConfigScreen(this));
                                }
                            })
                    .dimensions(x, y, buttonW, EasyTierGuiLayout.BUTTON_H)
                    .build();
            if (compact) {
                easyTierButton.setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(
                        EasyTierLang.buttonOpenConfig()));
            }

            this.addDrawableChild(easyTierButton);
        } catch (Throwable t) {
            // 注入失败绝不影响游戏：仅记录日志
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
