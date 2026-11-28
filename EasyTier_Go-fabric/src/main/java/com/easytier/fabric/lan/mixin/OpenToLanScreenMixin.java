package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierConfigScreen;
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

/**
 * 在"对局域网开放"界面中注入 EasyTier 联机配置按钮
 * 位置：单独一行，放在"创建局域网世界/取消"按钮正上方，避免多按钮挤压重叠
 */
@Mixin(OpenToLanScreen.class)
public abstract class OpenToLanScreenMixin extends Screen {

    protected OpenToLanScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addEasyTierButton(CallbackInfo ci) {
        PlatformDetector.detect();
        if (!PlatformDetector.isSupported()) {
            return;
        }

        int centerX = this.width / 2;

        // 原生"创建局域网世界/取消"按钮位于 height-28，保持不动。
        // EasyTier 单独占一行放在它们上方，窄屏也不会互相覆盖。
        int btnW = Math.min(200, Math.max(120, this.width - 40));
        int buttonY = Math.max(4, this.height - 52);

        ButtonWidget easyTierButton = ButtonWidget.builder(
                        Text.literal("EasyTier 联机配置"),
                        btn -> {
                            if (this.client != null) {
                                this.client.setScreen(new EasyTierConfigScreen(this));
                            }
                        })
                .dimensions(centerX - btnW / 2, buttonY, btnW, 20)
                .build();

        this.addDrawableChild(easyTierButton);
    }
}
