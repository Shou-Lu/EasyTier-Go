package com.easytier.forge.lan.client;

import com.easytier.forge.lan.EasyTierService;
import com.easytier.forge.lan.platform.PlatformDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 使用Forge ScreenEvent在各个界面注入EasyTier按钮
 * 替代Mixin方案，避免refmap问题
 */
@OnlyIn(Dist.CLIENT)
public class ClientScreenEventHandler {

    private int peerRefreshCounter = 0;
    private int autoPortForwardCounter = 0;
    private static final int MAX_BUTTON_W = 204;
    private static final int ROW_H = 20;
    private static final int HALF_GAP = 5;
    private static final int TOTAL_W = 200;

    private Screen pauseScreen;
    private Button pauseEasyTierButton;
    private AbstractWidget pauseQuitButton;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 部分整合包 UI 模组会在渲染/布局阶段移动自定义按钮，这里持续校正 EasyTier 按钮位置
        Minecraft mc = Minecraft.getInstance();
        repositionPauseButton(mc.screen);
        // 进入多人联机页时自动启动选定的单一 TOML 配置（默认第一份）
        try {
            AutoStartManager.onClientTick(mc);
        } catch (Exception ignored) {
        }
        peerRefreshCounter++;
        if (peerRefreshCounter >= 100) {
            peerRefreshCounter = 0;
            try {
                EasyTierService.getInstance().refreshPeerIpsAsync();
            } catch (Exception ignored) {
            }
        }
        // 集成服务器可能是在 EasyTier 启动之后才开放局域网，这里自动补建端口转发
        autoPortForwardCounter++;
        if (autoPortForwardCounter >= 40) {
            autoPortForwardCounter = 0;
            try {
                if (mc.getSingleplayerServer() != null) {
                    int port = mc.getSingleplayerServer().getPort();
                    if (port > 0) {
                        EasyTierService.getInstance().tryApplyAutoPortForwardAsync(port);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        repositionPauseButton(event.getScreen());
    }

    private void repositionPauseButton(Screen screen) {
        if (screen == null || screen != pauseScreen
                || pauseEasyTierButton == null || pauseQuitButton == null) {
            return;
        }
        int targetY = pauseQuitButton.getY() + pauseQuitButton.getHeight() + 4;
        if (pauseEasyTierButton.getY() != targetY) {
            pauseEasyTierButton.setY(targetY);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onScreenInit(ScreenEvent.Init.Post event) {
        Screen screen = event.getScreen();
        PlatformDetector.detect();
        if (!PlatformDetector.isSupported()) {
            return;
        }

        try {
            if (screen instanceof PauseScreen) {
                injectPauseScreen(screen, event);
            } else if (screen instanceof EditServerScreen) {
                injectEditServerScreen(screen, event);
            } else if (screen instanceof DirectJoinServerScreen) {
                injectDirectConnectScreen(screen, event);
            } else if (screen instanceof ShareToLanScreen) {
                injectOpenToLanScreen(screen, event);
            }
        } catch (Throwable t) {
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }

    private void injectPauseScreen(Screen screen, ScreenEvent.Init.Post event) {
        try {
            // 软绑定：按翻译键找底部原生按钮（语言无关），再挑一个空行
            List<AbstractWidget> widgets = EasyTierGuiLayout.collectWidgets(screen);

            AbstractWidget anchor = EasyTierGuiLayout.findByKeys(widgets,
                    "menu.disconnect", "menu.returnToMenu", "menu.returnToGame");
            if (anchor == null) {
                int minWidth = Math.min(MAX_BUTTON_W, screen.width - 40) / 2;
                anchor = EasyTierGuiLayout.bottomMost(widgets,
                        w -> w.getWidth() >= minWidth && w.getHeight() <= 30);
            }

            int buttonW = Math.min(MAX_BUTTON_W, Math.max(120, screen.width - 40));
            int x = (screen.width - buttonW) / 2;
            // 优先放在锚点（断开连接/保存并退出）正下方，这也是本模组一直想表达的位置
            int preferred = anchor != null
                    ? EasyTierGuiLayout.below(anchor)
                    : screen.height / 4 + 104;
            int y = EasyTierGuiLayout.findFreeRow(widgets, preferred, x, buttonW,
                    screen.height, widgets);
            boolean compact = false;
            if (y == EasyTierGuiLayout.NO_ROW) {
                // 整屏被原版/整合包按钮占满，退到角落按钮
                int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, screen.width, screen.height);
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
                        anchor.getY() + anchor.getHeight() + EasyTierGuiLayout.ROW_GAP, screen.height);
            }


            Button easyTierButton = Button.builder(
                            compact ? Component.literal("ET") : EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (screen.getMinecraft() != null) {
                                    screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                                }
                            })
                    .bounds(x, y, buttonW, EasyTierGuiLayout.BUTTON_H)
                    .build();
            if (compact) {
                easyTierButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                        EasyTierLang.buttonOpenConfig()));
            }

            event.addListener(easyTierButton);
            this.pauseScreen = screen;
            this.pauseEasyTierButton = easyTierButton;
            this.pauseQuitButton = anchor;
        } catch (Throwable t) {
            // 注入失败绝不影响游戏
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }

    private void injectEditServerScreen(Screen screen, ScreenEvent.Init.Post event) {
        injectServerEditScreenCommon(screen, event);
    }

    private void injectDirectConnectScreen(Screen screen, ScreenEvent.Init.Post event) {
        injectServerEditScreenCommon(screen, event);
    }

    private void injectServerEditScreenCommon(Screen screen, ScreenEvent.Init.Post event) {
        try {
            // 软绑定：原生控件按翻译键定位，输入框按几何结构取最靠下的那个
            List<AbstractWidget> widgets = EasyTierGuiLayout.collectWidgets(screen);
            int cx = screen.width / 2;

            AbstractWidget doneButton = EasyTierGuiLayout.findByKeys(widgets,
                    "addServer.add", "selectServer.select", "gui.done");
            AbstractWidget resourcePack = EasyTierGuiLayout.findByKeys(widgets, "addServer.resourcePack");
            AbstractWidget lowestField = EasyTierGuiLayout.bottomMost(widgets, w -> w instanceof EditBox);

            if (doneButton == null) {
                doneButton = EasyTierGuiLayout.bottomMost(widgets,
                        w -> w.getWidth() >= 100 && w.getHeight() <= 30);
            }

            int buttonW = Math.min(TOTAL_W, Math.max(120, screen.width - 40));
            int halfW = (buttonW - HALF_GAP) / 2;
            int x = cx - buttonW / 2;

            int preferred;
            if (resourcePack != null) {
                preferred = EasyTierGuiLayout.below(resourcePack);
            } else if (lowestField != null) {
                preferred = lowestField.getY() + lowestField.getHeight() + EasyTierGuiLayout.ROW_GAP;
            } else {
                preferred = screen.height / 2;
            }
            if (doneButton != null) {
                preferred = Math.min(preferred, EasyTierGuiLayout.above(doneButton));
            }
            int y = EasyTierGuiLayout.findFreeRow(widgets, preferred, x, buttonW, screen.height, widgets);
            boolean compact = false;
            if (y == EasyTierGuiLayout.NO_ROW) {
                int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, screen.width, screen.height);
                if (spot == null) {
                    return;
                }
                x = spot[0];
                y = spot[1];
                buttonW = EasyTierGuiLayout.COMPACT;
                halfW = buttonW;
                compact = true;
            }

            Button easyTierButton = Button.builder(
                            compact ? Component.literal("ET") : EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (screen.getMinecraft() != null) {
                                    screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                                }
                            })
                    .bounds(x, y, halfW, ROW_H)
                    .build();
            event.addListener(easyTierButton);

            if (!compact) {
                Button autoConnectButton = Button.builder(
                                EasyTierLang.buttonAutoStart(),
                                btn -> {
                                    if (screen.getMinecraft() != null) {
                                        screen.getMinecraft().setScreen(new EasyTierAutoStartScreen(screen));
                                    }
                                })
                        .bounds(x + halfW + HALF_GAP, y, halfW, ROW_H)
                        .build();
                event.addListener(autoConnectButton);
            } else {
                easyTierButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                        EasyTierLang.msgAutoStartHint()));
            }

            if (!compact && (doneButton == null || y + ROW_H + 12 <= doneButton.getY() - 2)) {
                StringWidget hint = new StringWidget(
                        x, y + ROW_H + 2, buttonW, 10,
                        EasyTierLang.msgAutoStartHint(),
                        screen.getMinecraft().font);
                event.addListener(hint);
            }
        } catch (Throwable t) {
            // 注入失败绝不影响游戏
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }

    private void injectOpenToLanScreen(Screen screen, ScreenEvent.Init.Post event) {
        try {
            // 软绑定：底部"创建局域网世界/取消"按翻译键定位，放在其上方空行
            List<AbstractWidget> widgets = EasyTierGuiLayout.collectWidgets(screen);

            AbstractWidget anchor = EasyTierGuiLayout.findByKeys(widgets, "lanServer.start", "gui.cancel");
            if (anchor == null) {
                anchor = EasyTierGuiLayout.bottomMost(widgets, w -> w.getWidth() >= 100 && w.getHeight() <= 30);
            }

            int buttonW = Math.min(200, Math.max(120, screen.width - 40));
            int x = (screen.width - buttonW) / 2;
            int preferred = anchor != null ? EasyTierGuiLayout.above(anchor) : screen.height - 52;
            int y = EasyTierGuiLayout.findFreeRow(widgets, preferred, x, buttonW, screen.height, widgets);
            boolean compact = false;
            if (y == EasyTierGuiLayout.NO_ROW) {
                int[] spot = EasyTierGuiLayout.findCompactCorner(widgets, screen.width, screen.height);
                if (spot == null) {
                    return;
                }
                x = spot[0];
                y = spot[1];
                buttonW = EasyTierGuiLayout.COMPACT;
                compact = true;
            }

            Button easyTierButton = Button.builder(
                            compact ? Component.literal("ET") : EasyTierLang.buttonOpenConfig(),
                            btn -> {
                                if (screen.getMinecraft() != null) {
                                    screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                                }
                            })
                    .bounds(x, y, buttonW, EasyTierGuiLayout.BUTTON_H)
                    .build();
            event.addListener(easyTierButton);
        } catch (Throwable t) {
            // 注入失败绝不影响游戏
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.warn("EasyTier 界面注入失败（已忽略）: {}", t.toString());
        }
    }
}
