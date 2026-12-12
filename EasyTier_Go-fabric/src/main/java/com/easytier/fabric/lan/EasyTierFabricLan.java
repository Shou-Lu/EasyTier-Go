package com.easytier.fabric.lan;

import com.easytier.fabric.lan.command.EasyTierCommand;
import com.easytier.fabric.lan.config.ConfigManager;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.platform.PlatformDetector;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * EasyTier Fabric LAN 模组主入口
 * 服务端和客户端共用初始化逻辑
 */
public class EasyTierFabricLan implements ModInitializer {

    public static final String MOD_ID = "easytier-go";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static MinecraftServer currentServer;

    @Override
    public void onInitialize() {
        LOGGER.info("EasyTier Fabric LAN 正在初始化...");

        // 最早期执行平台探测
        PlatformDetector.detect();

        // 自检：虚拟 IP 识别正则一旦写坏，所有转发都会被静默跳过
        if (com.easytier.fabric.lan.client.EasyTierTunnelManager.selfTest()) {
            LOGGER.info("EasyTier 自检通过：虚拟 IP 识别正常");
        } else {
            LOGGER.error("EasyTier 自检失败：虚拟 IP 识别异常，虚拟 IP 转发将不可用！");
        }

        // 初始化服务（使用运行目录下的 config/easytier-go）
        Path gameDir = Paths.get("").toAbsolutePath().resolve("config").resolve("easytier-go");
        EasyTierService service = EasyTierService.getInstance(gameDir);
        service.getLogManager().info("EasyTier Fabric LAN 初始化，平台: "
                + PlatformDetector.getPlatform() + " / " + PlatformDetector.getArchitecture());

        if (!PlatformDetector.isSupported()) {
            LOGGER.warn("当前平台不支持 EasyTier，模组功能将被禁用");
        }

        // 注册命令
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                EasyTierCommand.register(dispatcher));

        // 服务端生命周期
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            currentServer = server;
            onServerStarted(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            // 退出/回标题时不能阻塞服务器线程：只做快速终止，不逐条走 CLI 清理
            try {
                EasyTierService.getInstance().stopFast();
            } catch (Throwable t) {
                LOGGER.warn("停止 EasyTier 时出现异常（已忽略）: {}", t.getMessage());
            }
            currentServer = null;
        });

        LOGGER.info("EasyTier Fabric LAN 初始化完成");
    }

    /**
     * 服务端启动后处理：世界加载自动组网
     */
    private void onServerStarted(MinecraftServer server) {
        if (!PlatformDetector.isSupported()) {
            return;
        }

        final EasyTierService service;
        final ConfigManager cm;
        final String worldName;
        final ConfigManager.ActiveConfig active;
        final TomlConfig cfg;
        try {
            service = EasyTierService.getInstance();
            cm = service.getConfigManager();
            if (!cm.isAutoStartOnWorldLoad()) {
                return;
            }
            worldName = server.getSaveProperties().getLevelName();
            active = cm.readWorldActive(worldName);
            if (active == null || active.network_name == null || active.network_name.isEmpty()
                    || !active.auto_start) {
                return;
            }
            cfg = cm.loadConfig(active.network_name);
            if (cfg == null || cfg.isCorrupted()) {
                LOGGER.warn("自动启动配置不存在或已损坏: {}", active.network_name);
                return;
            }
        } catch (Throwable t) {
            // 自动启动是可选功能，任何异常都不能影响世界加载
            LOGGER.warn("检查 EasyTier 世界自启动时失败（已忽略）: {}", t.toString());
            return;
        }

        // 核心程序未就绪时的处理：
        // - 专用服务器没有图形界面，无法“先手动启动一次”，必须允许后台自动下载，否则自启动永远不生效；
        // - 单机/局域网（集成服务器）保持不静默下载，提示玩家在配置界面手动启动一次。
        if (!service.getProcessManager().isBinaryReady()) {
            if (!server.isDedicated()) {
                LOGGER.warn("EasyTier 核心程序尚未下载，已跳过世界自启动。"
                        + "请先在游戏内 EasyTier 配置界面手动启动一次以完成下载。");
                service.getLogManager().warn("核心程序未就绪，已跳过世界加载自动启动");
                return;
            }
            LOGGER.info("EasyTier 核心程序尚未下载，将在后台自动下载（不阻塞服务器启动）");
            service.getLogManager().info("核心程序未就绪，开始后台自动下载");
        }

        final String startName = cfg.getNetworkName() != null && !cfg.getNetworkName().isEmpty()
                ? cfg.getNetworkName() : active.network_name;
        final String startRelay = cfg.getRelayServer() != null ? cfg.getRelayServer() : "";
        final String startSecret = cfg.getNetworkSecret() != null ? cfg.getNetworkSecret() : "";
        final String startDev = cfg.getDevName() != null ? cfg.getDevName() : "et_fabric";
        final boolean startDhcp = cfg.isDhcp();

        LOGGER.info("自动启动 EasyTier: {}", startName);

        // 启动流程包含进程清理、等待与可能的下载，必须放到后台线程，
        // 否则会阻塞服务器主线程导致世界加载卡死（看门狗 / 玩家强退损坏存档）。
        Thread starter = new Thread(() -> {
            try {
                if (!service.start(startName, startRelay, startSecret, startDev, startDhcp)) {
                    LOGGER.error("自动启动 EasyTier 失败: {}", startName);
                }
            } catch (Throwable t) {
                LOGGER.error("自动启动 EasyTier 异常: " + startName, t);
            }
        }, "easytier-autostart");
        starter.setDaemon(true);
        starter.start();
    }

    public static MinecraftServer getCurrentServer() {
        return currentServer;
    }
}
