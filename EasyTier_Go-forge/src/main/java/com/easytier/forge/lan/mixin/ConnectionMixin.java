package com.easytier.forge.lan.mixin;

import com.easytier.forge.lan.EasyTierService;
import com.easytier.forge.lan.client.EasyTierTunnelManager;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 服务器列表 ping 和底层连接兜底。
 * Forge 1.20.1 生产环境为 SRG 命名空间，connectToServer 对应 m_178300_。
 */
@Mixin(Connection.class)
public abstract class ConnectionMixin {

    /** 一次性日志：确认 mixin 真的加载并生效了（排查 Forge mixin 未加载问题）。 */
    private static final AtomicBoolean ACTIVE_LOGGED = new AtomicBoolean(false);

    @Inject(method = "m_178300_", at = @At("HEAD"), cancellable = true, remap = false)
    private static void easytier$rewriteVirtualIp(InetSocketAddress address, boolean useEpoll,
                                                   CallbackInfoReturnable<Connection> cir) {
        if (address == null) {
            return;
        }
        String host = address.getHostString();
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
        if (ACTIVE_LOGGED.compareAndSet(false, true)) {
            com.easytier.forge.lan.EasyTierForgeLan.LOGGER.info(
                    "EasyTier mixin 已生效：Connection.connectToServer 拦截可用");
        }
        EasyTierTunnelManager.Tunnel tunnel =
                EasyTierTunnelManager.ensureForExistingNetwork(service, host, port);
        if (tunnel == null) {
            return;
        }
        cir.setReturnValue(Connection.connectToServer(
                new InetSocketAddress("127.0.0.1", tunnel.getLocalPort()), useEpoll));
    }
}
