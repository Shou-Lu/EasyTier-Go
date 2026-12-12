package com.easytier.fabric.lan.client;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.platform.PlatformDetector;
import com.easytier.fabric.lan.util.LogManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 多人联机自动启动协调器。
 *
 * 进入"多人游戏"界面时自动启动 {@link AutoStartConfig} 中选定的单一 TOML 配置；
 * 未选择时使用配置列表中的第一份。连接虚拟 IP 时也通过这里按需启动。
 */
public final class AutoStartManager {

    private static final AtomicBoolean STARTING = new AtomicBoolean(false);
    private static final long PEER_REFRESH_INTERVAL_MS = 2000L;
    private static Screen lastScreen;
    private static long lastPeerRefreshAt = 0L;

    private AutoStartManager() {
    }

    /**
     * 客户端每 tick 调用：检测"切换到多人联机页"这一动作，并触发自动启动。
     * 用屏幕切换检测而不是仅依赖界面 init，兼容整合包替换屏幕实现。
     */
    public static void onClientTick(MinecraftClient client) {
        if (client == null) {
            return;
        }
        Screen current = client.currentScreen;
        boolean enteredMultiplayer = current instanceof MultiplayerScreen
                && !(lastScreen instanceof MultiplayerScreen);
        lastScreen = current;
        if (enteredMultiplayer) {
            onMultiplayerScreenOpened(client);
        } else if (current instanceof MultiplayerScreen) {
            // 停留在多人游戏界面时保持对等节点缓存新鲜，方便服务器列表 ping 立即走转发
            EasyTierService service = tryGetService();
            long now = System.currentTimeMillis();
            if (service != null && service.isRunning()
                    && now - lastPeerRefreshAt >= PEER_REFRESH_INTERVAL_MS) {
                lastPeerRefreshAt = now;
                service.refreshPeerIpsAsync();
            }
        }
    }

    /**
     * 进入多人游戏界面：如果 EasyTier 未运行，则自动启动选定的（默认第一份）配置。
     */
    public static void onMultiplayerScreenOpened(MinecraftClient client) {
        EasyTierService service = tryGetService();
        if (service == null || !service.isPlatformSupported()) {
            return;
        }
        AutoStartConfig config = AutoStartConfig.load(service.getBaseDir());
        if (!config.enabled) {
            service.getLogManager().info("自动启动已关闭，跳过进入多人游戏界面时的启动"
                    + "（可在 选项 → EasyTier 联机自动启动 中开启）");
            return;
        }
        if (service.isRunning()) {
            service.refreshPeerIpsAsync();
            return;
        }
        if (service.isStartPending() || STARTING.get()) {
            return;
        }
        // 仅在真正要自动启动时应用房主侧转发参数，避免覆盖用户手动配置
        applyPreferences(service, config);
        String name = config.resolveConfigName(service.getConfigManager());
        if (name.isEmpty()) {
            service.getLogManager().warn("自动启动：configs 目录下没有 TOML 配置，"
                    + "请先在 EasyTier 联机配置界面保存一份配置（目录: "
                    + service.getConfigManager().getConfigsDir() + "）");
            return;
        }
        STARTING.set(true);
        service.getLogManager().info("进入多人游戏界面，自动启动 EasyTier 配置: " + name
                + "（核心就绪=" + service.getProcessManager().isBinaryReady() + "）");
        service.startFromConfigAsync(name).whenComplete((ok, ex) -> {
            STARTING.set(false);
            if (ex != null) {
                service.getLogManager().warn("自动启动失败: " + ex.getMessage());
            } else if (Boolean.TRUE.equals(ok)) {
                service.getLogManager().info("自动启动完成: " + name
                        + "（等待虚拟 IP 就绪后再刷新服务器列表）");
                service.refreshPeerIpsAsync();
                // 进程启动 ≠ 网络就绪：等虚拟 IP 拿到后再刷新列表，否则刷新后的 ping 仍然会失败
                Thread readyWatcher = new Thread(() -> {
                    boolean ready = service.awaitReady(30000L);
                    service.getLogManager().info("EasyTier 就绪=" + ready
                            + "，虚拟 IP=" + service.getVirtualIp());
                    if (ready) {
                        refreshMultiplayerListIfVisible();
                    }
                }, "easytier-ready-refresh");
                readyWatcher.setDaemon(true);
                readyWatcher.start();
            } else {
                service.getLogManager().warn("自动启动失败，请查看日志或手动在配置界面启动");
            }
        });
    }

    /**
     * 连接虚拟 IP 前确保 EasyTier 已运行。会按需启动选定的配置。
     * 该方法可能阻塞（启动/下载检查），必须在后台线程调用。
     *
     * @return true 表示 EasyTier 正在运行
     */
    public static boolean ensureRunningForConnect(EasyTierService service, AutoStartConfig config,
                                                  LogManager log) {
        if (service == null) {
            return false;
        }
        if (service.isRunning()) {
            return true;
        }
        if (config == null || !config.enabled || !config.autoTunnel) {
            return false;
        }
        String name = config.resolveConfigName(service.getConfigManager());
        if (name.isEmpty()) {
            return false;
        }
        if (log != null) {
            log.info("连接需要 EasyTier，正在自动启动配置: " + name);
        }
        applyPreferences(service, config);
        boolean started = service.startFromConfig(name);
        if (!started && !service.isRunning()) {
            if (log != null) {
                log.warn("自动启动 EasyTier 失败: " + name);
            }
            return false;
        }
        return true;
    }

    /**
     * 把自动启动配置中的房主侧转发参数应用到服务。
     */
    public static void applyPreferences(EasyTierService service, AutoStartConfig config) {
        if (service == null || config == null) {
            return;
        }
        service.setAutoPortForwardEnabled(config.serverPortForward);
        service.setAutoPortForwardVirtualPort(String.valueOf(config.virtualPort));
    }

    /**
     * 读取当前自动启动配置（供界面使用）。
     */
    public static AutoStartConfig currentConfig(EasyTierService service) {
        return AutoStartConfig.load(service.getBaseDir());
    }

    private static EasyTierService tryGetService() {
        try {
            return EasyTierService.getInstance();
        } catch (IllegalStateException e) {
            return null;
        }
    }

    /**
     * EasyTier 就绪后，如果还停在多人游戏列表，重建一次界面以重新 ping 服务器。
     */
    private static void refreshMultiplayerListIfVisible() {
        try {
            net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
            if (mc == null) {
                return;
            }
            mc.execute(() -> {
                try {
                    if (mc.currentScreen instanceof net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen list) {
                        mc.setScreen(new net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen(list));
                    }
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
    }
}
