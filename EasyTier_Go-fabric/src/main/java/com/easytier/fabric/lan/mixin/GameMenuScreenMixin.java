package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.client.EasyTierConfigScreen;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.ParentElement;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.LayoutWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在暂停菜单（ESC菜单）中注入 EasyTier 联机按钮
 * 位置：紧贴在"保存并退出/退出游戏"按钮下方，作为其附属入口
 * 不依赖"对局域网开放"界面，开启局域网后仍可访问
 */
@Mixin(GameMenuScreen.class)
public abstract class GameMenuScreenMixin extends Screen {

    protected GameMenuScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void addEasyTierButton(CallbackInfo ci) {
        PlatformDetector.detect();
        if (!PlatformDetector.isSupported()) {
            return;
        }

        int centerX = this.width / 2;

        // 递归收集按钮：1.20.1 原版暂停菜单使用 GridWidget 包裹按钮，
        // 只遍历 this.children() 可能找不到"保存并退出"按钮。
        List<ClickableWidget> widgets = new ArrayList<>();
        for (Element child : this.children()) {
            collectClickableWidgets(child, widgets);
        }

        ClickableWidget quitButton = null;
        for (ClickableWidget widget : widgets) {
            String msg = widget.getMessage().getString();
            if (msg.contains("保存并退回") || msg.contains("退回到标题")
                    || msg.contains("Save and Quit")) {
                quitButton = widget;
            }
        }

        // 位置：退出按钮正下方 4 像素；如果该位置已被其它模组按钮占用，将其下移
        int buttonY;
        if (quitButton != null) {
            int quitBottom = quitButton.getY() + quitButton.getHeight();
            buttonY = quitBottom + 4;
            if (buttonY + 20 > this.height - 4) {
                buttonY = Math.max(4, this.height - 24);
            }
            for (ClickableWidget widget : widgets) {
                if (widget == quitButton || widget.getHeight() > 30) {
                    continue;
                }
                int top = widget.getY();
                int bottom = top + widget.getHeight();
                if (bottom > buttonY && top < buttonY + 20) {
                    widget.setY(widget.getY() + 24);
                }
            }
        } else {
            buttonY = Math.min(this.height / 4 + 104, this.height - 24);
        }

        ButtonWidget easyTierButton = ButtonWidget.builder(
                        Text.literal("EasyTier 联机配置"),
                        btn -> {
                            if (this.client != null) {
                                this.client.setScreen(new EasyTierConfigScreen(this));
                            }
                        })
                .dimensions(centerX - 102, buttonY, 204, 20)
                .build();

        this.addDrawableChild(easyTierButton);
    }

    private static void collectClickableWidgets(Object element, List<ClickableWidget> out) {
        if (element instanceof ClickableWidget widget) {
            out.add(widget);
        }
        if (element instanceof LayoutWidget layout) {
            layout.forEachElement(child -> collectClickableWidgets(child, out));
        } else if (element instanceof ParentElement parent) {
            for (Element child : parent.children()) {
                collectClickableWidgets(child, out);
            }
        }
    }
}
