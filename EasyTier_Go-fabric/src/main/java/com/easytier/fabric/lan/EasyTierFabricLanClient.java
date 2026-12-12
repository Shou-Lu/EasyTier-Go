package com.easytier.fabric.lan;

import com.easytier.fabric.lan.platform.PlatformDetector;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

import java.nio.file.Path;

/**
 * 客户端侧初始化
 */
public class EasyTierFabricLanClient implements ClientModInitializer {

    private int peerRefreshCounter = 0;
    private int autoPortForwardCounter = 0;

    @Override
    public void onInitializeClient() {
        // 确保平台探测已执行
        PlatformDetector.detect();

        // 客户端侧使用游戏运行目录下的 config/easytier-go
        Path gameDir = MinecraftClient.getInstance().runDirectory.toPath().resolve("config").resolve("easytier-go");
        EasyTierService service = EasyTierService.getInstance(gameDir);
        service.getLogManager().info("客户端初始化完成");

        // 定期刷新对等节点缓存，保证"直接连接虚拟 IP"时无需等待
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // 进入多人联机页时自动启动选定的单一配置（默认第一份 TOML）
            try {
                com.easytier.fabric.lan.client.AutoStartManager.onClientTick(client);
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
                    if (client.getServer() != null) {
                        int port = client.getServer().getServerPort();
                        if (port > 0) {
                            EasyTierService.getInstance().tryApplyAutoPortForwardAsync(port);
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        });

        // 客户端退出时停止进程
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            // 关游戏时不能阻塞渲染/主线程
            try {
                EasyTierService.getInstance().stopFast();
            } catch (Throwable ignored) {
            }
        });
    }
}
