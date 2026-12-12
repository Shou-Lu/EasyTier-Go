package com.easytier.forge.lan.mixin;

import com.easytier.forge.lan.EasyTierService;
import com.easytier.forge.lan.client.AutoStartConfig;
import com.easytier.forge.lan.client.EasyTierConnectingScreen;
import com.easytier.forge.lan.client.EasyTierTunnelManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 关键修复：no-tun + smoltcp 模式下 JVM 无法直接连接虚拟 IP。
 * 在真正发起连接前，把虚拟 IP 连接改写到本机 127.0.0.1:<端口转发>，
 * 必要时自动启动 EasyTier 并等待虚拟 IP 就绪。
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {

    private static final ThreadLocal<Boolean> EASYTIER_BYPASS = new ThreadLocal<>();

    /** 一次性日志：确认 mixin 真的加载并生效了。 */
    private static final AtomicBoolean ACTIVE_LOGGED = new AtomicBoolean(false);

    // 生产环境 Forge 1.20.1 运行在 SRG 命名空间；直接使用 SRG 方法名并关闭 remap，
    // 这样无需 refmap，也不会被 reobfJar 二次改名。
    @Inject(method = "m_278792_", at = @At("HEAD"), cancellable = true, remap = false)
    private static void easytier$redirectVirtualIp(Screen parent, Minecraft minecraft,
                                                   ServerAddress address, ServerData serverData,
                                                   boolean quickPlay, CallbackInfo ci) {
        if (Boolean.TRUE.equals(EASYTIER_BYPASS.get())) {
            return;
        }
        if (address == null || minecraft == null) {
            return;
        }
        String host = address.getHost();
        int port = address.getPort();
        if (ACTIVE_LOGGED.compareAndSet(false, true)) {
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.info(
                    "EasyTier mixin 已生效：ConnectScreen.startConnecting 拦截可用");
        }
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
            ConnectScreen.startConnecting(parent, minecraft,
                    new ServerAddress("127.0.0.1", existing.getLocalPort()), serverData, quickPlay);
            return;
        }

        if (!EasyTierTunnelManager.shouldAttempt(service, autoConfig, host, port)) {
            return;
        }

        ci.cancel();
        String target = host + ":" + port;
        EasyTierConnectingScreen progress = new EasyTierConnectingScreen(parent, target);
        minecraft.setScreen(progress);
        progress.setStatus("正在准备 EasyTier 网络（启动/等待目标上线/验证转发）...");
        service.getLogManager().info("连接 " + target + " 前准备 EasyTier 本地转发...");

        EasyTierTunnelManager.prepareAsync(service, autoConfig, host, port)
                .whenComplete((result, throwable) -> minecraft.execute(() -> {
                    if (minecraft.screen != progress) {
                        return;
                    }
                    if (throwable != null) {
                        progress.setError("建立 EasyTier 连接失败: " + throwable.getMessage());
                        return;
                    }
                    if (result == null) {
                        EASYTIER_BYPASS.set(Boolean.TRUE);
                        try {
                            ConnectScreen.startConnecting(parent, minecraft, address, serverData, quickPlay);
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
                    ConnectScreen.startConnecting(parent, minecraft,
                            new ServerAddress("127.0.0.1", tunnel.getLocalPort()), serverData, quickPlay);
                }));
    }
}
