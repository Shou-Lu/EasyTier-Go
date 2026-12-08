package com.easytier.fabric.lan.client;

import com.easytier.fabric.lan.EasyTierService;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.TextWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * 独立的"EasyTier 自动连接配置"界面。
 *
 * 从多人联机界面进入，只配置一件事：进入多人游戏界面时要自动启动的那一份 TOML 配置。
 * 未指定时使用配置列表中的第一份（默认配置）。
 */
public class EasyTierAutoStartScreen extends Screen {

    private final Screen parent;
    private final EasyTierService service;

    private AutoStartConfig config;
    private String selectedName = "";

    private ConfigListWidget configList;
    private CyclingButtonWidget<Boolean> autoStartToggle;
    private CyclingButtonWidget<Boolean> autoTunnelToggle;
    private CyclingButtonWidget<Boolean> serverForwardToggle;
    private PlaceholderTextFieldWidget virtualPortField;
    private TextWidget statusText;
    private TextWidget hintText;
    private TextWidget errorText;
    private ButtonWidget startButton;
    private ButtonWidget stopButton;

    private int listX, listY, listW, listH;
    private int rightX, rightW, rightY;

    private String message = "";
    private int messageColor = 0xA0A0A0;

    private static final int MARGIN = 6;
    private static final int GAP = 4;
    private static final int ROW_H = 20;

    public EasyTierAutoStartScreen(Screen parent) {
        super(Text.literal("EasyTier 自动连接配置"));
        this.parent = parent;
        this.service = EasyTierService.getInstance();
    }

    @Override
    protected void init() {
        this.clearChildren();

        config = AutoStartConfig.load(service.getBaseDir());
        if (!service.isRunning()) {
            AutoStartManager.applyPreferences(service, config);
        }
        if (selectedName == null || selectedName.isEmpty()) {
            selectedName = config.resolveConfigName(service.getConfigManager());
        }
        config.configName = selectedName;

        // ===== 布局 =====
        int top = 26;
        int bottomReserve = ROW_H + GAP * 3 + 10;
        int contentH = Math.max(90, this.height - top - bottomReserve);

        listW = Math.max(88, (int) ((this.width - MARGIN * 3) * 0.42));
        listX = MARGIN;
        listY = top + 12;
        listH = Math.max(60, contentH - 12);

        rightX = listX + listW + MARGIN;
        rightW = Math.max(100, this.width - rightX - MARGIN);
        rightY = top;

        // ===== 左栏：配置列表 =====
        configList = new ConfigListWidget(this.client, listW, listH, listY, listY + listH, 16,
                name -> {
                    selectedName = name;
                    config.configName = name;
                    config.save();
                });
        configList.setLeftPos(listX);
        this.addDrawableChild(configList);

        // ===== 右栏：状态 + 开关 =====
        statusText = new TextWidget(rightX, rightY, rightW, 10,
                Text.literal("状态: 检测中..."), this.textRenderer);
        statusText.alignLeft();
        this.addDrawableChild(statusText);
        rightY += 13;

        hintText = new TextWidget(rightX, rightY, rightW, 10,
                Text.literal("未选择时默认使用列表第一份 TOML"), this.textRenderer);
        hintText.alignLeft();
        hintText.setTextColor(0x808080);
        this.addDrawableChild(hintText);
        rightY += 18;

        autoStartToggle = addToggle(rightX, rightY, rightW, "进入多人游戏时自动启动",
                config.enabled, true, value -> {
                    config.enabled = value;
                    config.save();
                });
        rightY += ROW_H + GAP;

        autoTunnelToggle = addToggle(rightX, rightY, rightW, "连接虚拟IP时自动转发",
                config.autoTunnel, true, value -> {
                    config.autoTunnel = value;
                    config.save();
                });
        rightY += ROW_H + GAP;

        serverForwardToggle = addToggle(rightX, rightY, rightW, "房主为好友建立虚拟端口转发",
                config.serverPortForward, true, value -> {
                    config.serverPortForward = value;
                    config.save();
                    AutoStartManager.applyPreferences(service, config);
                });
        rightY += ROW_H + GAP;

        int fieldW = Math.min(90, Math.max(50, rightW / 2));
        TextWidget portLabel = new TextWidget(rightX, rightY, rightW, 10,
                Text.literal("好友连接虚拟端口"), this.textRenderer);
        portLabel.alignLeft();
        this.addDrawableChild(portLabel);
        rightY += 11;
        virtualPortField = new PlaceholderTextFieldWidget(this.textRenderer,
                rightX, rightY, fieldW, 18, Text.literal(""));
        virtualPortField.setMaxLength(5);
        virtualPortField.setNumericOnly(true);
        virtualPortField.setText(String.valueOf(config.virtualPort));
        virtualPortField.setChangedListener(value -> {
            try {
                int port = Integer.parseInt(value.trim());
                if (port >= 1 && port <= 65535) {
                    config.virtualPort = port;
                }
            } catch (NumberFormatException ignored) {
            }
        });
        this.addDrawableChild(virtualPortField);
        rightY += 22;

        // ===== 右栏操作按钮 =====
        int halfW = Math.max(60, (rightW - GAP) / 2);
        startButton = addButton(rightX, rightY, halfW, ROW_H, "立即启动", btn -> onStart());
        stopButton = addButton(rightX + halfW + GAP, rightY, halfW, ROW_H, "停止", btn -> onStop());
        rightY += ROW_H + GAP;
        addButton(rightX, rightY, halfW, ROW_H, "保存设置", btn -> onSave());
        addButton(rightX + halfW + GAP, rightY, halfW, ROW_H, "完整配置", btn -> onOpenFullConfig());

        // ===== 底部按钮 =====
        int bottomY = this.height - ROW_H - 8;
        int totalW = Math.min(this.width - MARGIN * 2, 420);
        int btnW = Math.max(70, (totalW - GAP * 3) / 4);
        int bx = (this.width - (btnW * 4 + GAP * 3)) / 2;
        addButton(bx, bottomY, btnW, ROW_H, "保存并返回", btn -> onSaveAndClose());
        bx += btnW + GAP;
        addButton(bx, bottomY, btnW, ROW_H, "刷新列表", btn -> refreshList());
        bx += btnW + GAP;
        addButton(bx, bottomY, btnW, ROW_H, "完整配置", btn -> onOpenFullConfig());
        bx += btnW + GAP;
        addButton(bx, bottomY, btnW, ROW_H, "返回", btn -> onClose());

        // ===== 错误/提示行 =====
        errorText = new TextWidget(MARGIN, bottomY - 12, this.width - MARGIN * 2, 10,
                Text.literal(""), this.textRenderer);
        errorText.alignLeft();
        this.addDrawableChild(errorText);

        refreshList();
        updateButtonStates();
    }

    private CyclingButtonWidget<Boolean> addToggle(int x, int y, int w, String label,
                                                   boolean initial, boolean tooltip,
                                                   java.util.function.Consumer<Boolean> onChange) {
        CyclingButtonWidget<Boolean> button = CyclingButtonWidget.<Boolean>builder(
                        value -> Text.literal(value ? "开" : "关"))
                .values(List.of(true, false))
                .initially(initial)
                .build(x, y, w, ROW_H, Text.literal(label), (btn, value) -> onChange.accept(value));
        this.addDrawableChild(button);
        return button;
    }

    private ButtonWidget addButton(int x, int y, int w, int h, String label,
                                   ButtonWidget.PressAction action) {
        ButtonWidget button = ButtonWidget.builder(Text.literal(label), action)
                .dimensions(x, y, w, h).build();
        this.addDrawableChild(button);
        return button;
    }

    private void refreshList() {
        List<String> names = service.listNetworks();
        if (names == null) {
            names = new ArrayList<>();
        }
        if (selectedName == null || selectedName.isEmpty() || !containsIgnoreCase(names, selectedName)) {
            selectedName = config.resolveConfigName(service.getConfigManager());
        }
        if (names.isEmpty()) {
            selectedName = "";
            config.configName = "";
        } else if (!selectedName.isEmpty()) {
            config.configName = selectedName;
        }
        configList.updateEntries(names, selectedName);
        if (names.isEmpty()) {
            setMessage("没有可用配置：请先到 EasyTier 联机配置界面保存一份 TOML 配置", 0xFFAA00);
        } else if (sessionMessageStale()) {
            setMessage("已选择自动启动配置: " + selectedName, 0x55FF55);
        }
    }

    private static boolean containsIgnoreCase(List<String> list, String value) {
        for (String item : list) {
            if (item != null && item.equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    private void syncToConfig() {
        config.configName = selectedName == null ? "" : selectedName;
        try {
            int port = Integer.parseInt(virtualPortField.getText().trim());
            if (port >= 1 && port <= 65535) {
                config.virtualPort = port;
            }
        } catch (Exception ignored) {
        }
        config.save();
    }

    private void onSave() {
        syncToConfig();
        AutoStartManager.applyPreferences(service, config);
        setMessage("设置已保存", 0x55FF55);
    }

    private void onSaveAndClose() {
        onSave();
        onClose();
    }

    private void onStart() {
        syncToConfig();
        if (service.isRunning()) {
            setMessage("EasyTier 正在运行（" + service.getCurrentConfigFile() + "），请先停止", 0xFFAA00);
            return;
        }
        String name = config.resolveConfigName(service.getConfigManager());
        if (name.isEmpty()) {
            setMessage("没有可用配置，请先在 EasyTier 联机配置界面保存配置", 0xFF5555);
            return;
        }
        selectedName = name;
        config.configName = name;
        config.save();
        AutoStartManager.applyPreferences(service, config);
        setMessage("正在启动 " + name + "...", 0xFFFF55);
        service.startFromConfigAsync(name).whenComplete((ok, ex) -> {
            if (this.client == null) {
                return;
            }
            this.client.execute(() -> {
                if (ex != null) {
                    setMessage("启动失败: " + ex.getMessage(), 0xFF5555);
                } else if (Boolean.TRUE.equals(ok)) {
                    setMessage("已启动: " + name, 0x55FF55);
                } else {
                    setMessage("启动失败，请查看 EasyTier 日志", 0xFF5555);
                }
                updateButtonStates();
            });
        });
    }

    private void onStop() {
        if (!service.isRunning()) {
            setMessage("EasyTier 未运行", 0xFFAA00);
            return;
        }
        setMessage("正在停止...", 0xFFFF55);
        service.stopAsync().whenComplete((v, ex) -> {
            if (this.client == null) {
                return;
            }
            this.client.execute(() -> {
                if (ex != null) {
                    setMessage("停止失败: " + ex.getMessage(), 0xFF5555);
                } else {
                    setMessage("已停止", 0x55FF55);
                }
                updateButtonStates();
            });
        });
    }

    private void onOpenFullConfig() {
        if (this.client != null) {
            this.client.setScreen(new EasyTierConfigScreen(this));
        }
    }

    private void onClose() {
        syncToConfig();
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }

    @Override
    public void close() {
        onClose();
    }

    private void updateButtonStates() {
        boolean running = service.isRunning();
        boolean pending = service.isStartPending();
        if (startButton != null) {
            startButton.active = !running && !pending;
        }
        if (stopButton != null) {
            stopButton.active = running || pending;
        }
    }

    private boolean sessionMessageStale() {
        return message.isEmpty() || "设置已保存".equals(message)
                || "已停止".equals(message) || message.startsWith("已启动");
    }

    private void setMessage(String text, int color) {
        this.message = text == null ? "" : text;
        this.messageColor = color;
        if (errorText != null) {
            errorText.setMessage(Text.literal(this.message));
            errorText.setTextColor(color);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 8, 0xFFFFFF);

        // 左栏列表标题
        context.drawTextWithShadow(this.textRenderer,
                Text.literal("自动启动配置列表（默认第一份）"),
                listX, listY - 11, 0xC0C0C0);

        // 状态行
        if (statusText != null) {
            String ip = service.getVirtualIp();
            String status;
            int color;
            if (service.isRunning()) {
                String file = service.getCurrentConfigFile();
                String v = ip == null || ip.isEmpty() ? "获取中..." : ip;
                status = "运行中 · " + (file == null || file.isEmpty() ? "未知配置" : file) + " · 虚拟IP: " + v;
                color = 0x55FF55;
            } else if (service.isStartPending()) {
                status = "启动中...";
                color = 0xFFFF55;
            } else if (!service.getProcessManager().isBinaryReady()) {
                status = "未运行 · EasyTier 核心未下载，请先在“完整配置”界面手动启动一次";
                color = 0xFF7777;
            } else {
                status = "未运行（进入多人联机页将自动启动选定配置）";
                color = 0xFF7777;
            }
            statusText.setMessage(Text.literal("状态: " + status));
            statusText.setTextColor(color);
        }
        if (errorText != null && !message.isEmpty()) {
            errorText.setMessage(Text.literal(message));
            errorText.setTextColor(messageColor);
        }

        super.render(context, mouseX, mouseY, delta);
        updateButtonStates();
    }
}
