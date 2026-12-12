package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.AutoStartManager;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 进入"多人游戏"界面时触发自动启动。
 *
 * 本 Mixin **不添加任何按钮**：多人游戏界面保持原版干净，
 * 只在这里触发 {@link AutoStartManager}，作为客户端 tick 检测之外的第二重保障
 * （兼容整合包替换/重建屏幕实现的情况）。
 *
 * 配置入口统一放在：ESC 菜单 → 选项 → "EasyTier 联机自动启动"。
 */
@Mixin(MultiplayerScreen.class)
public abstract class MultiplayerScreenMixin extends Screen {

    protected MultiplayerScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void easytier$autoStartOnOpen(CallbackInfo ci) {
        try {
            if (this.client != null) {
                AutoStartManager.onMultiplayerScreenOpened(this.client);
            }
        } catch (Throwable t) {
            com.easytier.fabric.lan.EasyTierFabricLan.LOGGER
                    .warn("EasyTier 进入多人游戏自动启动失败（已忽略）: {}", t.toString());
        }
    }
}
