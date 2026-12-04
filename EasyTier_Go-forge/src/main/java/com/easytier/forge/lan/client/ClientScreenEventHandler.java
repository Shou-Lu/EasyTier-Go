package com.easytier.forge.lan.client;

import com.easytier.forge.lan.EasyTierForgeLan;
import com.easytier.forge.lan.EasyTierService;
import com.easytier.forge.lan.config.TomlConfig;
import com.easytier.forge.lan.platform.PlatformDetector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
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

import java.nio.file.Path;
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

        if (screen instanceof PauseScreen) {
            injectPauseScreen(screen, event);
        } else if (screen instanceof EditServerScreen) {
            injectEditServerScreen(screen, event);
        } else if (screen instanceof DirectJoinServerScreen) {
            injectDirectConnectScreen(screen, event);
        } else if (screen instanceof ShareToLanScreen) {
            injectOpenToLanScreen(screen, event);
        }
        // 多人游戏主界面不再显示 EasyTier 状态按钮（右上角多余入口已移除）
    }

    private void injectPauseScreen(Screen screen, ScreenEvent.Init.Post event) {
        int centerX = screen.width / 2;

        // 递归收集按钮：部分整合包 UI 模组会把按钮放进容器，只遍历 screen.children() 会漏掉
        List<AbstractWidget> widgets = new ArrayList<>();
        collectWidgets(screen, widgets);

        // 找到"保存并退出"按钮，将 EasyTier 按钮作为其附属入口放在正下方
        AbstractWidget quitButton = null;
        for (AbstractWidget widget : widgets) {
            String msg = widget.getMessage().getString();
            if (msg.contains("保存并退回") || msg.contains("退回到标题")
                    || msg.contains("Save and Quit")) {
                quitButton = widget;
            }
        }

        int buttonY;
        if (quitButton != null) {
            int quitBottom = quitButton.getY() + quitButton.getHeight();
            buttonY = quitBottom + 4;
            if (buttonY + 20 > screen.height - 4) {
                buttonY = Math.max(4, screen.height - 24);
            }
            // 若退出按钮正下方已有其它模组的按钮，将其整体下移，避免与 EasyTier 按钮重叠
            for (AbstractWidget widget : widgets) {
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
            buttonY = Math.min(screen.height / 4 + 128, screen.height - 24);
        }

        Button easyTierButton = Button.builder(
                        Component.literal("EasyTier 联机配置"),
                        btn -> {
                            if (screen.getMinecraft() != null) {
                                screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                            }
                        })
                .bounds(centerX - 102, buttonY, 204, 20)
                .build();

        event.addListener(easyTierButton);
        this.pauseScreen = screen;
        this.pauseEasyTierButton = easyTierButton;
        this.pauseQuitButton = quitButton;
    }

    private static void collectWidgets(GuiEventListener element, List<AbstractWidget> out) {
        if (element instanceof AbstractWidget widget) {
            out.add(widget);
        }
        if (element instanceof ContainerEventHandler container) {
            for (GuiEventListener child : container.children()) {
                collectWidgets(child, out);
            }
        }
    }

    private void injectEditServerScreen(Screen screen, ScreenEvent.Init.Post event) {
        injectServerEditScreenCommon(screen, event);
    }

    private void injectDirectConnectScreen(Screen screen, ScreenEvent.Init.Post event) {
        injectServerEditScreenCommon(screen, event);
    }

    private void injectServerEditScreenCommon(Screen screen, ScreenEvent.Init.Post event) {
        int cx = screen.width / 2;

        Path configDir = EasyTierForgeLan.getConfigDir();
        AutoConnectConfig autoConnectConfig = new AutoConnectConfig(configDir);

        // 找到地址输入框：优先选择内容像地址的输入框，否则取最下面的输入框
        EditBox addressLikeField = null;
        EditBox lowestField = null;
        for (var child : screen.children()) {
            if (child instanceof EditBox field) {
                if (lowestField == null || field.getY() > lowestField.getY()) {
                    lowestField = field;
                }
                String text = field.getValue().trim();
                if (addressLikeField == null && (text.contains(":") || text.contains("."))) {
                    addressLikeField = field;
                }
            }
        }
        EditBox addressField = addressLikeField != null ? addressLikeField : lowestField;

        // 用排除法找到资源包按钮：不是完成、不是取消的全宽按钮
        AbstractWidget resourcePackButton = null;
        AbstractWidget doneButton = null;
        AbstractWidget cancelButton = null;
        for (var child : screen.children()) {
            if (child instanceof EditBox) {
                continue;
            }
            if (child instanceof AbstractWidget widget) {
                String msg = widget.getMessage().getString();
                if (msg.equals("完成") || msg.equals("Done")
                        || msg.equals("连接") || msg.equals("Connect")
                        || msg.equals("加入服务器") || msg.equals("Join Server")) {
                    doneButton = widget;
                } else if (msg.equals("取消") || msg.equals("Cancel")) {
                    cancelButton = widget;
                } else if (msg.contains("资源包") || msg.contains("Resource Pack")) {
                    if (resourcePackButton == null || widget.getY() > resourcePackButton.getY()) {
                        resourcePackButton = widget;
                    }
                }
            }
        }

        // 找到底部"完成/连接"按钮，EasyTier 行必须放在它上方，避免把按钮挤出屏幕
        int bottomButtonY = doneButton != null ? doneButton.getY() : -1;
        int anchorBottom = resourcePackButton != null
                ? resourcePackButton.getY() + resourcePackButton.getHeight()
                : (addressField != null ? addressField.getY() + addressField.getHeight()
                : screen.height / 4 + 104);
        int buttonY = anchorBottom + 4;
        if (bottomButtonY > 0) {
            int maxRowY = bottomButtonY - 24;
            if (buttonY > maxRowY) {
                buttonY = Math.max(anchorBottom, maxRowY);
            }
        }

        Button easyTierButton = Button.builder(
                        Component.literal("EasyTier 联机配置"),
                        btn -> {
                            if (screen.getMinecraft() != null) {
                                screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                            }
                        })
                .bounds(cx - 100, buttonY, 95, 20)
                .build();
        event.addListener(easyTierButton);

        EditBox finalAddressField = addressField;
        String currentAddr = addressField != null ? addressField.getValue().trim() : "";
        boolean autoEnabled = autoConnectConfig.isEnabled(currentAddr);
        if (autoEnabled && !currentAddr.isEmpty()) {
            AutoConnectConfig.AutoConnectEntry existingEntry = autoConnectConfig.get(currentAddr);
            fillAutoConnectEntry(existingEntry);
            autoConnectConfig.put(currentAddr, existingEntry);
        }
        CycleButton<Boolean> autoConnectToggle = CycleButton.<Boolean>builder(val ->
                        Component.literal(val ? "开" : "关"))
                .withValues(List.of(true, false))
                .withInitialValue(autoEnabled)
                .create(cx + 5, buttonY, 95, 20,
                        Component.literal("自动连接"),
                        (btn, val) -> {
                            if (finalAddressField != null) {
                                String addr = finalAddressField.getValue().trim();
                                if (!addr.isEmpty()) {
                                    AutoConnectConfig.AutoConnectEntry entry = autoConnectConfig.get(addr);
                                    entry.enabled = val;
                                    if (val) {
                                        fillAutoConnectEntry(entry);
                                    }
                                    autoConnectConfig.put(addr, entry);
                                }
                            }
                        });
        autoConnectToggle.setTooltip(Tooltip.create(Component.literal(
                "开启后连接此服务器时会自动启动 EasyTier，并把虚拟 IP 连接转换到本机端口")));
        event.addListener(autoConnectToggle);

        // 只有在不挤占底部按钮时才显示提示文字
        if (bottomButtonY < 0 || buttonY + 34 <= bottomButtonY - 2) {
            int hintY = buttonY + 24;
            StringWidget hint = new StringWidget(
                    cx - 100, hintY, 200, 10,
                    Component.literal("开启后连接服务器时自动启动 EasyTier 并转发端口"),
                    screen.getMinecraft().font);
            event.addListener(hint);
        }
    }

    private void fillAutoConnectEntry(AutoConnectConfig.AutoConnectEntry entry) {
        if (entry.hasNetwork()) {
            return;
        }
        try {
            TomlConfig preferred = EasyTierService.getInstance().getPreferredSettings();
            if (preferred != null) {
                entry.networkName = preferred.getNetworkName();
                entry.relayServer = preferred.getRelayServer();
                entry.networkSecret = preferred.getNetworkSecret();
                entry.devName = preferred.getDevName();
            }
        } catch (Exception ignored) {
        }
    }

    private void injectOpenToLanScreen(Screen screen, ScreenEvent.Init.Post event) {
        int centerX = screen.width / 2;

        // 原生"创建局域网世界/取消"按钮位于 height-28，保持不动。
        // EasyTier 单独占一行放在它们上方，窄屏也不会互相覆盖。
        int btnW = Math.min(200, Math.max(120, screen.width - 40));
        int buttonY = Math.max(4, screen.height - 52);

        Button easyTierButton = Button.builder(
                        Component.literal("EasyTier 联机配置"),
                        btn -> {
                            if (screen.getMinecraft() != null) {
                                screen.getMinecraft().setScreen(new EasyTierConfigScreen(screen));
                            }
                        })
                .bounds(centerX - btnW / 2, buttonY, btnW, 20)
                .build();

        event.addListener(easyTierButton);
    }
}
