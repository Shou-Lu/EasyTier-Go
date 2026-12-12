package com.easytier.fabric.lan.client;

import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.util.LogManager;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 无 TUN 模式下的客户端连接桥。
 *
 * EasyTier 以 --no-tun --use-smoltcp 运行时，宿主 Java 进程没有虚拟网卡，
 * 无法直接连接 10.x.x.x 这类虚拟 IP。这里通过 EasyTier 的端口转发功能：
 *   127.0.0.1:<本地随机端口> -> <对方虚拟IP>:<游戏端口>
 * 把 Minecraft 的连接重定向到本地端口，从而绕开 JVM/系统路由隔离问题。
 *
 * V1.0.7 关键修复：
 * - EasyTier 端口转发在"目标路由尚未建立"时不会报错，而是回退为直连宿主网络并失败，
 *   导致 MC 连上后立刻被关闭（数据包无法返回，表现为连接错误）。现在建立转发前会等待
 *   目标节点出现在 peer/route 列表中，并对转发做一次真实的双向探活后才交给 Minecraft。
 * - 自动启动改为进入多人联机页时启动选定的单一配置（AutoStartConfig）。
 */
public final class EasyTierTunnelManager {

    /** EasyTier 默认虚拟网段（dhcp 分配的 10.x.x.x）。 */
    private static final Pattern EASYTIER_VIRTUAL_IP = Pattern.compile("^10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}$");

    private static final Pattern IPV4_PATTERN = Pattern.compile(
            "^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}"
                    + "(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$");

    private static final long WAIT_VIRTUAL_IP_MS = 20000L;
    private static final long WAIT_PEER_MS = 20000L;
    /** 目标与当前虚拟网不同网段时的宽限等待；超时后回退为直连。 */
    private static final long WAIT_PEER_GRACE_MS = 8000L;
    private static final int TUNNEL_CREATE_ATTEMPTS = 3;
    private static final int LOCAL_LISTENER_WAIT_MS = 3000;
    private static final int PROBE_READ_TIMEOUT_MS = 1800;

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

    /**
     * 启动自检：确认虚拟 IP 识别正则没有被写坏。
     * （曾经出现过正则被过度转义导致 isIpv4 恒为 false、所有转发都被跳过的问题。）
     */
    public static boolean selfTest() {
        return isIpv4("10.126.126.1")
                && isIpv4("127.0.0.1")
                && isVirtualNetworkCandidate("10.126.126.1")
                && !isIpv4("example.com")
                && !isIpv4("10.1.1")
                && !isIpv4("");
    }

    public static boolean isIpv4(String host) {
        return host != null && IPV4_PATTERN.matcher(host.trim()).matches();
    }

    /**
     * 是否属于 EasyTier 默认虚拟网段。
     * 只接管 10.x.x.x，避免把家庭局域网（192.168/172.16）误当成虚拟网络。
     */
    public static boolean isVirtualNetworkCandidate(String host) {
        return host != null && EASYTIER_VIRTUAL_IP.matcher(host.trim()).matches();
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
    public static boolean shouldAttempt(EasyTierService service, AutoStartConfig autoConfig,
                                        String host, int port) {
        if (service == null || isLoopback(host) || !isIpv4(host)) {
            return false;
        }
        if (!isVirtualNetworkCandidate(host) && !isKnownVirtualIp(service, host)) {
            return false;
        }
        if (service.isRunning()) {
            return true;
        }
        return autoConfig != null && autoConfig.enabled && autoConfig.autoTunnel;
    }

    /**
     * 仅使用当前已运行的 EasyTier 网络建立转发，不自动启动。
     * 用于服务器列表 ping 和底层连接兜底；启动逻辑仍由 ConnectScreen 处理。
     * 目标属于 EasyTier 默认虚拟网段时即使 peer 缓存还没刷新，也先建立转发，
     * 这样服务器列表 ping 可以在目标上线后立即恢复正常。
     */
    public static Tunnel ensureForExistingNetwork(EasyTierService service, String host, int port) {
        if (service == null || isLoopback(host) || !isIpv4(host)) {
            return null;
        }
        if (!isKnownVirtualIp(service, host) && !isVirtualNetworkCandidate(host)) {
            return null;
        }
        // 进程可能刚起步（甚至还没起来）或虚拟 IP 尚未分配，此时建转发必然失败。
        // 先等网络真正就绪；若本来就没在启动，awaitReady 会立刻返回 false，不会拖慢普通直连。
        if (!service.isRunning()
                || service.getVirtualIp() == null
                || service.getVirtualIp().isEmpty()) {
            if (!service.awaitReady(15000L)) {
                service.getLogManager().info("EasyTier 尚未就绪（运行=" + service.isRunning()
                        + "），本次跳过本地转发，改为直连");
                return null;
            }
        }
        Tunnel existing = getExisting(host, port);
        if (existing != null) {
            return existing;
        }
        Tunnel tunnel = createTunnel(service, service.getLogManager(), host, port);
        if (tunnel == null) {
            return null;
        }
        if (probeTunnel(service.getLogManager(), tunnel)) {
            return tunnel;
        }
        removeTunnel(service, tunnel);
        return null;
    }

    public static boolean isKnownVirtualIp(EasyTierService service, String host) {
        if (service == null || host == null) {
            return false;
        }
        String local = service.getVirtualIp();
        if (host.equals(local)) {
            return true;
        }
        // 使用后台轮询维护的缓存，避免在渲染线程/连接路径执行 CLI 命令
        return com.easytier.fabric.lan.process.EasyTierCliRunner.isPeerKnown(host);
    }

    /**
     * 异步准备本地转发。返回 null 表示不需要接管。
     */
    public static CompletableFuture<PrepareResult> prepareAsync(EasyTierService service,
                                                                AutoStartConfig autoConfig,
                                                                String host, int port) {
        return CompletableFuture.supplyAsync(() -> {
            LogManager log = service.getLogManager();
            try {
                Tunnel existing = service.isRunning() ? getExisting(host, port) : null;
                if (existing != null) {
                    return PrepareResult.ok(existing);
                }

                boolean known = service.isRunning() && isKnownVirtualIp(service, host);
                boolean candidate = isVirtualNetworkCandidate(host);
                if (!known && !candidate) {
                    return null;
                }

                // ===== 1. 确保 EasyTier 已运行（按需自动启动选定的单一配置）=====
                if (!service.isRunning()) {
                    if (autoConfig == null || !autoConfig.enabled || !autoConfig.autoTunnel) {
                        return PrepareResult.error("EasyTier 未运行，无法连接虚拟 IP " + host
                                + "。请在多人游戏界面打开 EasyTier 自动连接配置并启用自动启动。");
                    }
                    if (!service.getProcessManager().isBinaryReady()) {
                        return PrepareResult.error(
                                "首次使用需要下载 EasyTier 核心程序，请先在 EasyTier 配置界面点击一次启动并确认下载。");
                    }
                    if (!AutoStartManager.ensureRunningForConnect(service, autoConfig, log)) {
                        return PrepareResult.error("自动启动 EasyTier 失败，请查看日志或手动启动后重试。");
                    }
                }

                // ===== 2. 等待本机虚拟 IP =====
                String virtualIp = waitForVirtualIp(service, log);
                if (virtualIp == null) {
                    return PrepareResult.error(
                            "等待 EasyTier 虚拟 IP 超时，请确认中继服务器、网络名称和密码是否正确。");
                }

                // ===== 3. 等待目标节点出现在 EasyTier 路由中 =====
                // 这一步是修复"连接后数据包无法返回、MC 立刻断开"的关键：
                // 目标路由未建立时端口转发会静默失败，必须先等到 peer/route 可见。
                if (!known) {
                    boolean sameSubnet = isSameSubnetAsLocalVirtualIp(service, host);
                    long waitMs = sameSubnet ? WAIT_PEER_MS : WAIT_PEER_GRACE_MS;
                    log.info("等待目标节点 " + host + " 加入 EasyTier 网络（最多 "
                            + (waitMs / 1000) + " 秒）...");
                    boolean ready = service.getCliRunner().waitForPeerIp(host, waitMs);
                    if (!ready) {
                        if (sameSubnet) {
                            return PrepareResult.error("目标 " + host
                                    + " 不在当前 EasyTier 网络中或尚未上线。请确认好友已启动 EasyTier，"
                                    + "且网络名称、密码完全一致。");
                        }
                        // 与当前虚拟网不同网段，可能只是普通局域网地址：回退为按原地址直连
                        log.info("目标 " + host + " 不属于当前 EasyTier 网段，改为直连");
                        return null;
                    }
                    log.info("目标节点已上线: " + host);
                }

                // ===== 4. 建立本地转发并做端到端探活 =====
                Tunnel tunnel = createVerifiedTunnel(service, log, host, port);
                if (tunnel == null) {
                    return PrepareResult.error("创建/验证本地端口转发失败（目标 "
                            + host + ":" + port + " 未响应），请确认好友已对局域网开放后重试。");
                }
                log.info("已建立并验证本地转发: 127.0.0.1:" + tunnel.getLocalPort()
                        + " -> " + host + ":" + port);
                return PrepareResult.ok(tunnel);
            } catch (Exception e) {
                return PrepareResult.error("连接 EasyTier 网络失败: " + e.getMessage());
            }
        }, service.getExecutor());
    }

    private static String waitForVirtualIp(EasyTierService service, LogManager log)
            throws InterruptedException {
        long deadline = System.currentTimeMillis() + WAIT_VIRTUAL_IP_MS;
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

    /**
     * 目标是否与本机虚拟 IP 处于同一个 /24 网段。
     * 用于区分"EasyTier 虚拟网内的目标"和普通局域网 10.x 地址，
     * 避免把非虚拟网络地址也长时间阻塞在等待 peer 上。
     */
    private static boolean isSameSubnetAsLocalVirtualIp(EasyTierService service, String host) {
        try {
            String local = service.getVirtualIp();
            if (local == null || host == null) {
                return false;
            }
            String[] a = local.trim().split("\\.");
            String[] b = host.trim().split("\\.");
            return a.length == 4 && b.length == 4
                    && a[0].equals(b[0]) && a[1].equals(b[1]) && a[2].equals(b[2]);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 建立本地转发后先做一次真实探活：
     * 通过 127.0.0.1:本地端口读取对端响应/连接状态，
     * 只有确认 EasyTier 能把数据送回 MC 所在进程后才交给 Minecraft 去连接。
     */
    private static Tunnel createVerifiedTunnel(EasyTierService service, LogManager log,
                                               String host, int port) {
        for (int attempt = 1; attempt <= TUNNEL_CREATE_ATTEMPTS; attempt++) {
            Tunnel tunnel = createTunnel(service, log, host, port);
            if (tunnel == null) {
                sleepQuietly(800L);
                continue;
            }
            if (probeTunnel(log, tunnel)) {
                return tunnel;
            }
            log.warn("本地转发已建立，但目标 " + host + ":" + port + " 未响应（第 "
                    + attempt + " 次），清理后重试...");
            removeTunnel(service, tunnel);
            sleepQuietly(700L);
        }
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
                if (!ok) {
                    continue;
                }
                // EasyTier 的监听端口由 RPC 异步建立，必须确认真正可连接
                if (!waitForLocalListener(localPort, LOCAL_LISTENER_WAIT_MS)) {
                    log.warn("本地转发监听端口暂未就绪: 127.0.0.1:" + localPort + "，重试");
                    service.getProcessManager().removePortForward("tcp", "127.0.0.1", localPort);
                    continue;
                }
                Tunnel tunnel = new Tunnel(host, port, localPort);
                TUNNELS.put(tunnelKey, tunnel);
                return tunnel;
            }
            log.error("无法创建本地端口转发: " + host + ":" + port);
            return null;
        }
    }

    private static void removeTunnel(EasyTierService service, Tunnel tunnel) {
        TUNNELS.remove(key(tunnel.getVirtualHost(), tunnel.getVirtualPort()), tunnel);
        try {
            service.getProcessManager()
                    .removePortForward("tcp", "127.0.0.1", tunnel.getLocalPort());
        } catch (Exception ignored) {
        }
    }

    /**
     * 探活：连接本地转发端口并读取。
     * - 读到数据：成功；
     * - 读超时（对端在等待 MC 握手，没有数据）：说明双向链路正常，成功；
     * - 读到 EOF/连接被重置：说明 EasyTier 无法把数据送到目标，失败。
     */
    private static boolean probeTunnel(LogManager log, Tunnel tunnel) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress("127.0.0.1", tunnel.getLocalPort()), 1500);
            socket.setSoTimeout(PROBE_READ_TIMEOUT_MS);
            try {
                int read = socket.getInputStream().read();
                return read != -1;
            } catch (SocketTimeoutException timeout) {
                return true;
            }
        } catch (IOException e) {
            log.warn("本地转发探活失败(" + tunnel.getVirtualHost() + "): " + e.getMessage());
            return false;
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
            sleepQuietly(100L);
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

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 供界面显示的转发状态，便于排查。
     */
    public static int activeTunnelCount() {
        return TUNNELS.size();
    }
}
