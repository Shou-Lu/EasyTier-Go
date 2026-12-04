package com.easytier.fabric.lan.mixin;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.client.EasyTierTunnelManager;
import net.minecraft.network.ClientConnection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.net.InetSocketAddress;

/**
 * 服务器列表 ping 和底层连接兜底：
 * ping 走的是 ClientConnection.connect，而不是 ConnectScreen，
 * 这里在 EasyTier 已运行且目标属于当前虚拟网时，同样改写为本地转发地址。
 */
@Mixin(ClientConnection.class)
public abstract class ClientConnectionMixin {

    @Inject(method = "connect(Ljava/net/InetSocketAddress;Z)Lnet/minecraft/network/ClientConnection;",
            at = @At("HEAD"), cancellable = true)
    private static void easytier$rewriteVirtualIp(InetSocketAddress address, boolean useEpoll,
                                                   CallbackInfoReturnable<ClientConnection> cir) {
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
        EasyTierTunnelManager.Tunnel tunnel =
                EasyTierTunnelManager.ensureForExistingNetwork(service, host, port);
        if (tunnel == null) {
            return;
        }
        cir.setReturnValue(ClientConnection.connect(
                new InetSocketAddress("127.0.0.1", tunnel.getLocalPort()), useEpoll));
    }
}
