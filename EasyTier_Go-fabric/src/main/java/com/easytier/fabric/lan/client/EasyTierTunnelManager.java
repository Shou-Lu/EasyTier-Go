package com.easytier.fabric.lan.client;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.util.LogManager;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * 无 TUN 模式下的客户端连接桥。
 *
 * EasyTier 以 --no-tun --use-smoltcp 运行时，宿主 Java 进程没有虚拟网卡，
 * 无法直接连接 10.x.x.x 这类虚拟 IP。这里通过 EasyTier 的端口转发功能：
 *   127.0.0.1:<本地随机端口> -> <对方虚拟IP>:<游戏端口>
 * 把 Minecraft 的连接重定向到本地端口，从而绕开 JVM/系统路由隔离问题。
 */
public final class EasyTierTunnelManager {

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}"
                    + "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private static final Map<String, Tunnel> TUNNELS = new ConcurrentHashMap<>();

    private EasyTierTunnelManager() {
    }

    public static final class Tunnel {
        private final String virtualHost;
        private final int virtualPort;
        private final int localPort;

        public Tunnel(String virtualHost, int virtualPort, int localPort) {
            this.virtualHost = virtualHost;
            this.virtualPort = virtualPort;
            this.localPort = localPort;
        }

        public String getVirtualHost() {
            return virtualHost;
        }

        public int getVirtualPort() {
            return virtualPort;
        }

        public int getLocalPort() {
            return localPort;
        }
    }

    public static final class PrepareResult {
        private final Tunnel tunnel;
        private final String error;

        private PrepareResult(Tunnel tunnel, String error) {
            this.tunnel = tunnel;
            this.error = error;
        }

        public static PrepareResult ok(Tunnel tunnel) {
            return new PrepareResult(tunnel, null);
        }

        public static PrepareResult error(String message) {
            return new PrepareResult(null, message);
        }

        public Tunnel getTunnel() {
            return tunnel;
        }

        public String getError() {
            return error;
        }

        public boolean isSuccess() {
            return tunnel != null;
        }
    }

    private static String key(String host, int port) {
        return host + ":" + port;
    }

    public static boolean isLoopback(String host) {
        if (host == null) {
            return true;
        }
        String h = host.trim().toLowerCase();
        return h.isEmpty() || "localhost".equals(h) || "127.0.0.1".equals(h)
                || "::1".equals(h) || "0.0.0.0".equals(h) || h.startsWith("127.");
    }

    public static boolean isIpv4(String host) {
        return host != null && IPV4_PATTERN.matcher(host.trim()).matches();
    }

    public static Tunnel getExisting(String host, int port) {
        Tunnel tunnel = TUNNELS.get(key(host, port));
        if (tunnel == null) {
            return null;
        }
        if (!isLocalPortOpen(tunnel.localPort)) {
            TUNNELS.remove(key(host, port), tunnel);
            return null;
        }
        return tunnel;
    }

    public static void reset() {
        TUNNELS.clear();
    }

    /**
     * 是否需要由 EasyTier 接管这次连接。
     */
    public static boolean shouldAttempt(EasyTierService service, AutoConnectConfig autoConfig,
                                        String host, int port) {
        if (service == null || isLoopback(host) || !isIpv4(host)) {
            return false;
        }
        if (service.isRunning() && isKnownVirtualIp(service, host)) {
            return true;
        }
        AutoConnectConfig.AutoConnectEntry entry = autoConfig != null
                ? autoConfig.find(host, port) : null;
        return entry != null && entry.enabled;
    }

    /**
     * 仅使用当前已运行的 EasyTier 网络建立转发，不自动启动。
     * 用于服务器列表 ping 和底层连接兜底；启动逻辑仍由 ConnectScreen 处理。
     */
    public static Tunnel ensureForExistingNetwork(EasyTierService service, String host, int port) {
        if (service == null || isLoopback(host) || !isIpv4(host)
                || !service.isRunning() || !isKnownVirtualIp(service, host)) {
            return null;
        }
        Tunnel existing = getExisting(host, port);
        if (existing != null) {
            return existing;
        }
        return createTunnel(service, service.getLogManager(), host, port);
    }

    public static boolean isKnownVirtualIp(EasyTierService service, String host) {
        if (service == null || !service.isRunning() || host == null) {
            return false;
        }
        String local = service.getVirtualIp();
        if (host.equals(local)) {
            return true;
        }
        // 使用后台轮询维护的缓存，避免在渲染线程/连接路径执行 CLI 命令
        return com.easytier.fabric.lan.process.EasyTierCliRunner
                .getGlobalPeerIps().contains(host);
    }

    /**
     * 异步准备本地转发。返回 null 表示不需要接管。
     */
    public static CompletableFuture<PrepareResult> prepareAsync(EasyTierService service,
                                                                AutoConnectConfig autoConfig,
                                                                String host, int port) {
        return CompletableFuture.supplyAsync(() -> {
            LogManager log = service.getLogManager();
            try {
                Tunnel existing = service.isRunning() ? getExisting(host, port) : null;
                if (existing != null) {
                    return PrepareResult.ok(existing);
                }

                boolean known = service.isRunning() && isKnownVirtualIp(service, host);
                AutoConnectConfig.AutoConnectEntry entry = autoConfig != null
                        ? autoConfig.find(host, port) : null;
                boolean auto = entry != null && entry.enabled;

                if (!known && !auto) {
                    return null;
                }
                if (!service.isRunning()) {
                    if (!auto) {
                        return PrepareResult.error("EasyTier 未运行，无法连接虚拟 IP " + host);
                    }
                    if (!service.getProcessManager().isBinaryReady()) {
                        return PrepareResult.error(
                                "首次使用需要下载 EasyTier 核心程序，请先在 EasyTier 配置界面点击一次启动并确认下载。");
                    }

                    TomlConfig preferred = service.getPreferredSettings();
                    String networkName = firstNonEmpty(entry.networkName,
                            preferred != null ? preferred.getNetworkName() : "");
                    if (networkName.isEmpty()) {
                        return PrepareResult.error(
                                "自动连接已开启，但没有可用的 EasyTier 配置。请先在 EasyTier 配置界面保存一个配置。");
                    }
                    String relay = firstNonEmpty(entry.relayServer,
                            preferred != null ? preferred.getRelayServer() : "");
                    String secret = firstNonEmpty(entry.networkSecret,
                            preferred != null ? preferred.getNetworkSecret() : "");
                    String devName = firstNonEmpty(entry.devName,
                            preferred != null ? preferred.getDevName() : "et_fabric");

                    log.info("自动连接: 正在启动 EasyTier 网络 " + networkName);
                    boolean started = service.start(networkName, relay, secret, devName, true);
                    if (!started && !service.isRunning()) {
                        return PrepareResult.error("EasyTier 启动失败，请查看日志或手动启动后重试。");
                    }
                } else if (!known && auto && entry.hasNetwork()
                        && !entry.networkName.equals(service.getCurrentNetworkName())) {
                    // 当前连接的是另一个网络，按自动连接配置切换网络
                    log.info("自动连接: 切换 EasyTier 网络 " + service.getCurrentNetworkName()
                            + " -> " + entry.networkName);
                    service.stop();
                    TomlConfig preferred = service.getPreferredSettings();
                    String relay = firstNonEmpty(entry.relayServer,
                            preferred != null ? preferred.getRelayServer() : "");
                    String secret = firstNonEmpty(entry.networkSecret,
                            preferred != null ? preferred.getNetworkSecret() : "");
                    String devName = firstNonEmpty(entry.devName,
                            preferred != null ? preferred.getDevName() : "et_fabric");
                    if (!service.start(entry.networkName, relay, secret, devName, true)) {
                        return PrepareResult.error("EasyTier 切换网络失败，请查看日志或手动启动后重试。");
                    }
                }

                String virtualIp = waitForVirtualIp(service, log);
                if (virtualIp == null) {
                    return PrepareResult.error(
                            "等待 EasyTier 虚拟 IP 超时，请确认中继服务器、网络名称和密码是否正确。");
                }

                Tunnel tunnel = createTunnel(service, log, host, port);
                if (tunnel == null) {
                    return PrepareResult.error("创建本地端口转发失败，请查看日志后重试。");
                }
                log.info("已建立本地转发: 127.0.0.1:" + tunnel.getLocalPort()
                        + " -> " + host + ":" + port);
                return PrepareResult.ok(tunnel);
            } catch (Exception e) {
                return PrepareResult.error("连接 EasyTier 网络失败: " + e.getMessage());
            }
        }, service.getExecutor());
    }

    private static String waitForVirtualIp(EasyTierService service, LogManager log)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + 20000L;
        long lastRefresh = 0L;
        while (System.currentTimeMillis() < deadline) {
            if (!service.isRunning()) {
                return null;
            }
            String ip = service.getVirtualIp();
            if (ip != null && !ip.isEmpty()) {
                return ip;
            }
            long now = System.currentTimeMillis();
            if (now - lastRefresh >= 3000L) {
                lastRefresh = now;
                try {
                    ip = service.refreshVirtualIp();
                    if (ip != null && !ip.isEmpty()) {
                        return ip;
                    }
                } catch (Exception ignored) {
                    // 稍后重试
                }
            }
            Thread.sleep(300L);
        }
        log.warn("等待虚拟 IP 分配超时（20秒）");
        return null;
    }

    private static Tunnel createTunnel(EasyTierService service, LogManager log,
                                       String host, int port) {
        String tunnelKey = key(host, port);
        synchronized (EasyTierTunnelManager.class) {
            Tunnel existing = TUNNELS.get(tunnelKey);
            if (existing != null && isLocalPortOpen(existing.localPort)) {
                return existing;
            }

            for (int attempt = 0; attempt < 2; attempt++) {
                int localPort = findFreeLocalPort();
                if (localPort <= 0) {
                    return null;
                }
                // 清理同端口可能残留的旧规则，避免 (协议, bind) 冲突
                try {
                    service.getProcessManager().removePortForward("tcp", "127.0.0.1", localPort);
                } catch (Exception ignored) {
                }
                boolean ok = service.getProcessManager()
                        .addPortForward("tcp", "127.0.0.1", localPort, host, port);
                if (ok) {
                    Tunnel tunnel = new Tunnel(host, port, localPort);
                    waitForLocalListener(localPort, 900L);
                    TUNNELS.put(tunnelKey, tunnel);
                    return tunnel;
                }
            }
            log.error("无法创建本地端口转发: " + host + ":" + port);
            return null;
        }
    }

    private static int findFreeLocalPort() {
        try (ServerSocket socket = new ServerSocket(0, 1,
                InetAddress.getByName("127.0.0.1"))) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        } catch (IOException e) {
            return -1;
        }
    }

    private static boolean waitForLocalListener(int port, long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            if (isLocalPortOpen(port)) {
                return true;
            }
            try {
                Thread.sleep(100L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return false;
    }

    private static boolean isLocalPortOpen(int port) {
        if (port <= 0 || port > 65535) {
            return false;
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", port), 250);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String firstNonEmpty(String first, String second) {
        if (first != null && !first.trim().isEmpty()) {
            return first.trim();
        }
        return second != null ? second.trim() : "";
    }

    /**
     * 供界面显示的转发状态，便于排查。
     */
    public static int activeTunnelCount() {
        return TUNNELS.size();
    }
}
