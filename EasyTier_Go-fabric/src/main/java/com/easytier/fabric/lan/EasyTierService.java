package com.easytier.fabric.lan;

import com.easytier.fabric.lan.binary.BinaryExtractor;
import com.easytier.fabric.lan.config.ConfigManager;
import com.easytier.fabric.lan.config.FileSanitizer;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.platform.PlatformDetector;
import com.easytier.fabric.lan.process.EasyTierCliRunner;
import com.easytier.fabric.lan.process.EasyTierProcessManager;
import com.easytier.fabric.lan.util.LogManager;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * EasyTier 核心服务
 * 整合配置管理、二进制提取、进程管理和 CLI 调用，
 * 为客户端 UI 和服务端命令提供统一的高层接口
 */
public class EasyTierService {

    private static EasyTierService instance;

    private final Path baseDir;
    private final ConfigManager configManager;
    private final LogManager logManager;
    private final BinaryExtractor binaryExtractor;
    private final EasyTierProcessManager processManager;
    private volatile String currentNetworkName = "";
    private volatile String currentRelayServer = "";
    private volatile String currentConfigFile = "";
    private volatile String currentInstanceId = "";
    private volatile int peerCount = -1;
    private volatile TomlConfig lastSettings;
    private volatile String lastVirtualPort = "25565";
    private volatile boolean autoPortForwardEnabled = true;
    private volatile String autoPortForwardVirtualPort = "25565";
    private volatile boolean autoPortForwardBusy = false;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "easytier-worker");
        t.setDaemon(true);
        return t;
    });
    private final AtomicReference<CompletableFuture<Boolean>> pendingStart = new AtomicReference<>();

    private EasyTierService(Path baseDir) {
        this.baseDir = baseDir;
        this.configManager = new ConfigManager(baseDir);
        this.logManager = new LogManager(baseDir);
        this.binaryExtractor = new BinaryExtractor(baseDir, logManager);
        this.processManager = new EasyTierProcessManager(binaryExtractor, logManager);
    }

    public static synchronized EasyTierService getInstance(Path baseDir) {
        if (instance == null || !instance.baseDir.equals(baseDir)) {
            instance = new EasyTierService(baseDir);
        }
        return instance;
    }

    public static EasyTierService getInstance() {
        if (instance == null) {
            throw new IllegalStateException("EasyTierService 未初始化，请先调用 getInstance(baseDir)");
        }
        return instance;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public LogManager getLogManager() {
        return logManager;
    }

    public BinaryExtractor getBinaryExtractor() {
        return binaryExtractor;
    }

    public EasyTierProcessManager getProcessManager() {
        return processManager;
    }

    public EasyTierCliRunner getCliRunner() {
        return processManager.getCliRunner();
    }

    public Path getBaseDir() {
        return baseDir;
    }

    public String getCurrentNetworkName() {
        return currentNetworkName;
    }

    public String getCurrentRelayServer() {
        return currentRelayServer;
    }

    public String getCurrentConfigFile() {
        return currentConfigFile;
    }

    public String getCurrentInstanceId() {
        return currentInstanceId;
    }

    public int getPeerCount() {
        return peerCount;
    }

    public void updatePeerCount(int count) {
        this.peerCount = count;
    }

    public java.util.concurrent.ExecutorService getExecutor() {
        return executor;
    }

    public String getLastVirtualPort() {
        return lastVirtualPort;
    }

    /**
     * 记住最近一次使用的 EasyTier 配置，供"自动连接"和客户端隧道复用。
     */
    public void rememberSettings(String networkName, String relayServer,
                                 String networkSecret, String devName) {
        if (networkName == null || networkName.trim().isEmpty()) {
            return;
        }
        TomlConfig cfg = new TomlConfig();
        cfg.setNetworkName(networkName.trim());
        cfg.setInstanceName(networkName.trim());
        cfg.setRelayServer(relayServer != null ? relayServer.trim() : "");
        cfg.setNetworkSecret(networkSecret != null ? networkSecret.trim() : "");
        cfg.setDevName(devName != null && !devName.trim().isEmpty() ? devName.trim() : "et_fabric");
        cfg.setDhcp(true);
        this.lastSettings = cfg;
    }

    public void rememberVirtualPort(String virtualPort) {
        if (virtualPort == null) {
            return;
        }
        String port = virtualPort.trim();
        if (!port.isEmpty()) {
            this.lastVirtualPort = port;
        }
    }

    public void setAutoPortForwardEnabled(boolean enabled) {
        this.autoPortForwardEnabled = enabled;
    }

    public void setAutoPortForwardVirtualPort(String virtualPort) {
        if (virtualPort == null) {
            return;
        }
        String port = virtualPort.trim();
        if (!port.isEmpty()) {
            this.autoPortForwardVirtualPort = port;
        }
    }

    public boolean isAutoPortForwardEnabled() {
        return autoPortForwardEnabled;
    }

    /**
     * 集成服务器/局域网世界的端口在 EasyTier 启动后才出现时，自动补建端口转发。
     * 该方法异步执行，不阻塞客户端线程。
     */
    public void tryApplyAutoPortForwardAsync(int mcPort) {
        if (mcPort <= 0 || !autoPortForwardEnabled || !processManager.isRunning()
                || autoPortForwardBusy) {
            return;
        }
        autoPortForwardBusy = true;
        executor.submit(() -> {
            try {
                applyAutoPortForward(mcPort);
            } catch (Exception e) {
                logManager.warn("自动端口转发失败: " + e.getMessage());
            } finally {
                autoPortForwardBusy = false;
            }
        });
    }

    private void applyAutoPortForward(int mcPort) {
        if (!processManager.isRunning() || !autoPortForwardEnabled || mcPort <= 0) {
            return;
        }
        String ip = processManager.getVirtualIp();
        if (ip == null || ip.isEmpty()) {
            return;
        }
        int vPort = 25565;
        try {
            int parsed = Integer.parseInt(autoPortForwardVirtualPort);
            if (parsed >= 1 && parsed <= 65535) {
                vPort = parsed;
            }
        } catch (NumberFormatException ignored) {
        }

        // 好友直连"虚拟IP:MC端口"本身即可用（no-tun 入站会转发到 127.0.0.1:同端口），
        // 当虚拟端口与实际端口相同时不需要额外转发，避免与 MC 监听端口冲突。
        if (vPort == mcPort) {
            logManager.info("虚拟端口与实际 MC 端口相同（" + mcPort + "），无需额外端口转发");
            logManager.info("好友连接地址: " + ip + ":" + mcPort);
            return;
        }

        // 已有匹配规则则不再重复添加
        for (EasyTierProcessManager.PortForwardRule rule
                : processManager.getActivePortForwards()) {
            if ("0.0.0.0".equals(rule.bindHost) && rule.bindPort == vPort) {
                if (rule.mcPort == mcPort && ip.equals(rule.virtualIp)) {
                    return;
                }
                // 旧规则（例如上一次局域网端口已变化）先移除
                processManager.removePortForward("tcp", rule.bindHost, rule.bindPort);
            }
        }

        if (processManager.addPortForward("tcp", vPort, ip, mcPort)) {
            logManager.info("自动端口转发已生效: tcp 0.0.0.0:" + vPort + " -> " + ip + ":" + mcPort);
            logManager.info("好友连接地址: " + ip + ":" + vPort);
        } else {
            logManager.warn("自动端口转发失败: 0.0.0.0:" + vPort + " -> " + ip + ":" + mcPort
                    + "（端口可能被占用，或尚未对局域网开放）");
        }
    }

    /**
     * 获取可供自动连接使用的配置：
     * 1. 本次游戏内最近使用/保存的配置；
     * 2. active.json 指向的配置；
     * 3. 唯一的一份本地配置。
     */
    public TomlConfig getPreferredSettings() {
        TomlConfig remembered = lastSettings;
        if (remembered != null) {
            return remembered;
        }
        try {
            ConfigManager.ActiveConfig active = configManager.readActive();
            if (active != null && active.network_name != null && !active.network_name.isEmpty()) {
                TomlConfig cfg = configManager.loadConfig(active.network_name);
                if (cfg != null && !cfg.isCorrupted()) {
                    return cfg;
                }
            }
            java.util.List<String> names = configManager.listNetworkNames();
            if (names.size() == 1) {
                TomlConfig cfg = configManager.loadConfig(names.get(0));
                if (cfg != null && !cfg.isCorrupted()) {
                    return cfg;
                }
            }
        } catch (Exception ignored) {
            // 读取失败时交给调用方提示用户手动配置
        }
        return null;
    }

    public long getProcessPid() {
        return processManager.getPid();
    }

    public List<String> getPortForwards() {
        List<EasyTierProcessManager.PortForwardRule> rules = processManager.getActivePortForwards();
        List<String> result = new java.util.ArrayList<>();
        for (EasyTierProcessManager.PortForwardRule rule : rules) {
            result.add(rule.protocol + " " + rule.bindPort + " -> " + rule.virtualIp + ":" + rule.mcPort);
        }
        return result;
    }

    /**
     * 异步刷新节点数量
     */
    public void refreshPeerCountAsync() {
        executor.submit(() -> {
            try {
                if (!processManager.isRunning()) {
                    return;
                }
                String output = processManager.getCliRunner().peer();
                int count = EasyTierCliRunner.countPeerRows(output);
                if (count >= 0) {
                    peerCount = count;
                }
            } catch (Exception e) {
                // 忽略
            }
        });
    }

    /**
     * 后台刷新对等节点/虚拟 IP 缓存，供客户端连接判断使用（不阻塞界面）。
     */
    public void refreshPeerIpsAsync() {
        if (!processManager.isRunning()) {
            return;
        }
        executor.submit(() -> {
            try {
                processManager.getCliRunner().peer();
            } catch (Exception ignored) {
                // 忽略刷新失败
            }
        });
    }

    /**
     * 平台是否支持
     */
    public boolean isPlatformSupported() {
        return PlatformDetector.isSupported();
    }

    /**
     * 是否为 Android
     */
    public boolean isAndroid() {
        return PlatformDetector.isAndroid();
    }

    /**
     * 启动 EasyTier
     * 按网络名称查找配置文件，存在则读取，不存在则生成 <名称>.toml
     */
    public synchronized boolean start(String networkName, String relayServer,
                                      String networkSecret, String devName, boolean dhcp) {
        try {
            return startInternal(networkName, relayServer, networkSecret, devName, dhcp);
        } catch (Exception e) {
            logManager.error("启动过程发生未捕获异常: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            Throwable cause = e.getCause();
            while (cause != null) {
                logManager.error("  原因: " + cause.getClass().getSimpleName() + ": " + cause.getMessage());
                cause = cause.getCause();
            }
            return false;
        }
    }

    private boolean startInternal(String networkName, String relayServer,
                                  String networkSecret, String devName, boolean dhcp) {
        if (!isPlatformSupported()) {
            logManager.error("当前平台不支持 EasyTier");
            return false;
        }

        if (processManager.isRunning()) {
            logManager.warn("EasyTier 已在运行中，请先停止");
            return false;
        }

        // 校验必填
        if (networkName == null || networkName.trim().isEmpty()) {
            logManager.error("网络名称不能为空");
            return false;
        }
        if (relayServer == null || relayServer.trim().isEmpty()) {
            logManager.error("中继服务器不能为空");
            return false;
        }

        logManager.info("开始启动流程: network=" + networkName + ", relay=" + relayServer);
        rememberSettings(networkName, relayServer, networkSecret, devName);

        TomlConfig config;
        boolean fileExists = configManager.configExists(networkName);

        if (fileExists) {
            config = configManager.loadConfig(networkName);
            if (config == null || config.isCorrupted()) {
                logManager.error("配置文件损坏: " + FileSanitizer.sanitize(networkName) + ".toml");
                return false;
            }
            logManager.info("加载已有配置: " + config.toFileName());
            // 重新保存配置，确保新增字段（如 smoltcp）写入配置文件
            config.setNetworkSecret(networkSecret);
            config.setDevName(devName);
            config.setRelayServer(relayServer);
            configManager.saveConfig(config);
        } else {
            // 生成新配置
            config = new TomlConfig();
            config.setNetworkName(networkName);
            config.setInstanceName(networkName);
            config.setRelayServer(relayServer);
            config.setNetworkSecret(networkSecret);
            config.setDevName(devName);
            config.setDhcp(dhcp);
            if (!configManager.saveConfig(config)) {
                logManager.error("保存配置失败");
                return false;
            }
            logManager.info("生成新配置: " + config.toFileName());
        }

        // 启动新日志文件
        String safeName = FileSanitizer.sanitize(networkName);
        logManager.startNewLog(safeName, false, null);
        logManager.info("配置文件: " + config.toFileName());
        logManager.info("启动配置: " + networkName + " (" + config.toFileName() + ")");

        // 启动进程
        Path configFile = configManager.getConfigsDir().resolve(config.toFileName());
        logManager.info("调用进程管理器启动...");
        boolean result = processManager.start(config, configFile);
        logManager.info("进程管理器返回: " + result);
        if (result) {
            this.currentNetworkName = networkName;
            this.currentRelayServer = relayServer;
            this.currentConfigFile = config.toFileName();
            this.currentInstanceId = config.getInstanceId() != null ? config.getInstanceId() : "";
            this.peerCount = -1;
        }
        return result;
    }

    /**
     * 停止 EasyTier
     */
    public synchronized void stop() {
        processManager.stop();
        this.currentNetworkName = "";
        this.currentRelayServer = "";
        this.currentConfigFile = "";
        this.currentInstanceId = "";
        this.peerCount = -1;
        com.easytier.fabric.lan.client.EasyTierTunnelManager.reset();
        logManager.info("EasyTier 已停止");
    }

    /**
     * 快速停止（不阻塞调用线程，不逐条清理 CLI 端口转发）。
     * 用于游戏退出、服务器 stopping、关机钩子等不能卡住的时机。
     */
    public synchronized void stopFast() {
        try {
            processManager.stopFast();
        } catch (Throwable ignored) {
        }
        this.currentNetworkName = "";
        this.currentRelayServer = "";
        this.currentConfigFile = "";
        this.currentInstanceId = "";
        this.peerCount = -1;
        com.easytier.fabric.lan.client.EasyTierTunnelManager.reset();
    }

    /**
     * 清理所有残留的 easytier-core 进程
     */
    public synchronized void cleanupAllProcesses() {
        processManager.cleanupAllProcesses();
        this.currentNetworkName = "";
        this.currentRelayServer = "";
        this.currentConfigFile = "";
        this.currentInstanceId = "";
        this.peerCount = -1;
        com.easytier.fabric.lan.client.EasyTierTunnelManager.reset();
        logManager.info("已清理所有 EasyTier 进程");
    }

    /**
     * 使用现有 TOML 配置文件直接启动 EasyTier（不修改用户的配置文件）。
     * 用于"进入多人联机界面自动启动第一份/选定配置"。
     */
    public synchronized boolean startFromConfig(String networkName) {
        try {
            if (!isPlatformSupported()) {
                logManager.error("当前平台不支持 EasyTier");
                return false;
            }
            if (processManager.isRunning()) {
                logManager.warn("EasyTier 已在运行中，请先停止");
                return false;
            }
            if (networkName == null || networkName.trim().isEmpty()) {
                logManager.error("自动启动失败：配置名称为空");
                return false;
            }
            String name = networkName.trim();
            TomlConfig config = configManager.loadConfig(name);
            Path configFile = configManager.getConfigFile(name);
            if (config == null || config.isCorrupted() || configFile == null) {
                logManager.error("自动启动失败：找不到有效配置文件 " + name + ".toml");
                return false;
            }
            if (!processManager.isBinaryReady()) {
                logManager.warn("EasyTier 核心程序尚未下载，自动启动已跳过。"
                        + "请先在 EasyTier 配置界面手动启动一次并确认下载。");
                return false;
            }

            String safeName = FileSanitizer.sanitize(name);
            logManager.startNewLog(safeName, false, null);
            logManager.info("使用配置文件自动启动: " + configFile.getFileName());
            boolean result = processManager.start(config, configFile);
            if (result) {
                this.currentNetworkName = config.getNetworkName() != null
                        && !config.getNetworkName().isEmpty()
                        ? config.getNetworkName() : name;
                this.currentRelayServer = config.getRelayServer() != null
                        ? config.getRelayServer() : "";
                this.currentConfigFile = configFile.getFileName().toString();
                this.currentInstanceId = config.getInstanceId() != null
                        ? config.getInstanceId() : "";
                this.peerCount = -1;
                rememberSettings(this.currentNetworkName, this.currentRelayServer,
                        config.getNetworkSecret(), config.getDevName());
            }
            return result;
        } catch (Exception e) {
            logManager.error("自动启动异常: " + e.getClass().getSimpleName() + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * 异步使用 TOML 配置文件启动 EasyTier。
     */
    public CompletableFuture<Boolean> startFromConfigAsync(String networkName) {
        CompletableFuture<Boolean> pending = pendingStart.get();
        if (pending != null && !pending.isDone()) {
            logManager.warn("已有启动任务在执行中");
            return pending;
        }
        CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(
                () -> startFromConfig(networkName), executor);
        pendingStart.set(future);
        return future;
    }

    /**
     * 异步启动 EasyTier（不阻塞 UI 线程）
     * 返回 CompletableFuture，完成时包含启动结果
     */
    public CompletableFuture<Boolean> startAsync(String networkName, String relayServer,
                                                  String networkSecret, String devName, boolean dhcp) {
        if (pendingStart.get() != null && !pendingStart.get().isDone()) {
            logManager.warn("已有启动任务在执行中");
            return pendingStart.get();
        }
        CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() ->
                start(networkName, relayServer, networkSecret, devName, dhcp), executor);
        pendingStart.set(future);
        return future;
    }

    /**
     * 异步停止 EasyTier
     */
    public CompletableFuture<Void> stopAsync() {
        return CompletableFuture.runAsync(this::stop, executor);
    }

    /**
     * 异步刷新虚拟 IP 和节点信息
     */
    public CompletableFuture<String> refreshAsync() {
        return CompletableFuture.supplyAsync(() -> {
            String ip = processManager.refreshVirtualIp();
            if (ip != null) {
                logManager.info("当前虚拟IP: " + ip);
            }
            return ip;
        }, executor);
    }

    /**
     * 异步确保二进制已下载
     */
    public CompletableFuture<Boolean> ensureBinaryAsync() {
        return CompletableFuture.supplyAsync(() -> {
            if (binaryExtractor.isReady()) return true;
            return binaryExtractor.extract();
        }, executor);
    }

    public boolean isStartPending() {
        CompletableFuture<Boolean> f = pendingStart.get();
        return f != null && !f.isDone();
    }

    /**
     * 获取当前虚拟 IP
     */
    public String getVirtualIp() {
        String ip = processManager.getVirtualIp();
        if (ip == null || ip.isEmpty()) {
            ip = EasyTierCliRunner.getGlobalVirtualIp();
        }
        return ip;
    }

    /**
     * 刷新虚拟 IP
     */
    public String refreshVirtualIp() {
        return processManager.refreshVirtualIp();
    }

    /**
     * 等待 EasyTier 真正就绪（进程运行 + 已分配到虚拟 IP）。
     *
     * 进程启动成功并不代表网络可用：DHCP 分配虚拟 IP 通常还要 3~8 秒。
     * 在建立端口转发、刷新服务器列表前应先等这个条件成立。
     *
     * @param timeoutMs 最长等待毫秒数
     * @return true 表示已就绪
     */
    public boolean awaitReady(long timeoutMs) {
        long deadline = System.currentTimeMillis() + Math.max(0L, timeoutMs);
        while (System.currentTimeMillis() < deadline) {
            if (isRunning()) {
                String ip = getVirtualIp();
                if (ip != null && !ip.isEmpty()) {
                    return true;
                }
            } else if (!isStartPending()) {
                // 进程没起来也没有启动中的任务，没必要继续等
                return false;
            }
            try {
                Thread.sleep(200L);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return isRunning() && getVirtualIp() != null && !getVirtualIp().isEmpty();
    }

    /**
     * 是否运行中
     */
    public boolean isRunning() {
        return processManager.isRunning();
    }

    /**
     * 获取所有网络名称
     */
    public List<String> listNetworks() {
        return configManager.listNetworkNames();
    }

    /**
     * 获取指定网络的配置
     */
    public TomlConfig getConfig(String networkName) {
        return configManager.loadConfig(networkName);
    }

    /**
     * 扫描所有配置
     */
    public Map<String, TomlConfig> scanAllConfigs() {
        return configManager.scanAllConfigs();
    }
}
