package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.client.AutoStartConfig;
import com.easytier.fabric.lan.client.EasyTierConnectingScreen;
import com.easytier.fabric.lan.client.EasyTierTunnelManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 关键修复：no-tun + smoltcp 模式下 JVM 无法直接连接虚拟 IP。
 * 在真正发起连接前，把虚拟 IP 连接改写到本机 127.0.0.1:<端口转发>，
 * 必要时自动启动 EasyTier、等待目标上线，并对转发做端到端探活。
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {

    private static final ThreadLocal<Boolean> EASYTIER_BYPASS = new ThreadLocal<>();

    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private static void easytier$redirectVirtualIp(Screen parent, MinecraftClient client,
                                                   ServerAddress address, ServerInfo info,
                                                   boolean quickPlay, CallbackInfo ci) {
        if (Boolean.TRUE.equals(EASYTIER_BYPASS.get())) {
            return;
        }
        if (address == null || client == null) {
            return;
        }
        String host = address.getAddress();
        int port = address.getPort();
        if (EasyTierTunnelManager.isLoopback(host)) {
            return;
        }

        EasyTierService service;
        try {
            service = EasyTierService.getInstance();
        } catch (IllegalStateException e) {
            return;
        }

        AutoStartConfig autoConfig = new AutoStartConfig(service.getBaseDir());

        EasyTierTunnelManager.Tunnel existing = service.isRunning()
                ? EasyTierTunnelManager.getExisting(host, port) : null;
        if (existing != null) {
            ci.cancel();
            ConnectScreen.connect(parent, client,
                    new ServerAddress("127.0.0.1", existing.getLocalPort()), info, quickPlay);
            return;
        }

        if (!EasyTierTunnelManager.shouldAttempt(service, autoConfig, host, port)) {
            return;
        }

        ci.cancel();
        String target = host + ":" + port;
        EasyTierConnectingScreen progress = new EasyTierConnectingScreen(parent, target);
        client.setScreen(progress);
        progress.setStatus("正在准备 EasyTier 网络（启动/等待目标上线/验证转发）...");
        service.getLogManager().info("连接 " + target + " 前准备 EasyTier 本地转发...");

        EasyTierTunnelManager.prepareAsync(service, autoConfig, host, port)
                .whenComplete((result, throwable) -> client.execute(() -> {
                    // 用户已经取消或切换了界面
                    if (client.currentScreen != progress) {
                        return;
                    }
                    if (throwable != null) {
                        progress.setError("建立 EasyTier 连接失败: " + throwable.getMessage());
                        return;
                    }
                    if (result == null) {
                        // 不需要接管/条件发生变化，按原地址继续连接
                        EASYTIER_BYPASS.set(Boolean.TRUE);
                        try {
                            ConnectScreen.connect(parent, client, address, info, quickPlay);
                        } finally {
                            EASYTIER_BYPASS.remove();
                        }
                        return;
                    }
                    if (!result.isSuccess()) {
                        service.getLogManager().warn("连接 " + target + " 失败: " + result.getError());
                        progress.setError(result.getError());
                        return;
                    }
                    EasyTierTunnelManager.Tunnel tunnel = result.getTunnel();
                    service.getLogManager().info("连接到 " + target
                            + " 时使用本地转发 127.0.0.1:" + tunnel.getLocalPort());
                    progress.setStatus("转发已就绪，正在连接 " + target + "...");
                    ConnectScreen.connect(parent, client,
                            new ServerAddress("127.0.0.1", tunnel.getLocalPort()), info, quickPlay);
                }));
    }
}
