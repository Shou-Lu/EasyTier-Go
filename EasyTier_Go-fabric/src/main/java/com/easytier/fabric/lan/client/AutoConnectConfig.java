package com.easytier.fabric.lan.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 多人游戏自动连接配置
 * 存储每个服务器地址对应的 EasyTier 自动连接设置
 */
public class AutoConnectConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, AutoConnectEntry>>() {}.getType();

    private final Path configFile;
    private final Map<String, AutoConnectEntry> entries = new HashMap<>();

    public static class AutoConnectEntry {
        public boolean enabled;
        public String networkName;
        public String relayServer;
        public String networkSecret;
        public String devName;
        public int virtualPort;
        public boolean portForward;

        public AutoConnectEntry() {
            this.enabled = false;
            this.networkName = "";
            this.relayServer = "";
            this.networkSecret = "";
            this.devName = "";
            this.virtualPort = 25565;
            this.portForward = true;
        }

        public boolean hasNetwork() {
            return networkName != null && !networkName.trim().isEmpty();
        }
    }

    public AutoConnectConfig(Path baseDir) {
        this.configFile = baseDir.resolve("autoconnect.json");
        load();
    }

    public void load() {
        try {
            if (Files.exists(configFile)) {
                String json = Files.readString(configFile);
                Map<String, AutoConnectEntry> loaded = GSON.fromJson(json, MAP_TYPE);
                if (loaded != null) {
                    entries.putAll(loaded);
                }
            }
        } catch (Exception e) {
            // 文件损坏或格式错误时使用默认空配置
            entries.clear();
        }
    }

    public void save() {
        try {
            Files.createDirectories(configFile.getParent());
            Files.writeString(configFile, GSON.toJson(entries));
        } catch (IOException e) {
            // 静默失败
        }
    }

    public AutoConnectEntry get(String serverAddress) {
        return entries.computeIfAbsent(serverAddress, k -> new AutoConnectEntry());
    }

    public void put(String serverAddress, AutoConnectEntry entry) {
        entries.put(serverAddress, entry);
        save();
    }

    public boolean isEnabled(String serverAddress) {
        AutoConnectEntry entry = entries.get(serverAddress);
        return entry != null && entry.enabled;
    }

    /**
     * 按 host/port 查找自动连接配置。
     * 兼容用户写成 "10.1.1.2"、"10.1.1.2:25565"、"tcp://10.1.1.2:25565" 等不同形式。
     */
    public AutoConnectEntry find(String host, int port) {
        if (host == null) {
            return null;
        }
        String normalizedHost = host.trim();
        AutoConnectEntry direct = entries.get(normalizedHost + ":" + port);
        if (direct == null) {
            direct = entries.get(normalizedHost);
        }
        if (direct != null) {
            return direct;
        }
        for (Map.Entry<String, AutoConnectEntry> e : entries.entrySet()) {
            String key = e.getKey();
            if (key == null) {
                continue;
            }
            String value = key.trim();
            if (value.startsWith("tcp://") || value.startsWith("udp://")) {
                value = value.substring(value.indexOf("://") + 3);
            }
            if (value.startsWith("[")) {
                continue; // IPv6 暂不支持隧道
            }
            String keyHost = value;
            int keyPort = 25565;
            int colon = value.lastIndexOf(':');
            if (colon > 0 && colon < value.length() - 1) {
                keyHost = value.substring(0, colon);
                try {
                    keyPort = Integer.parseInt(value.substring(colon + 1).trim());
                } catch (NumberFormatException ignored) {
                    keyPort = 25565;
                }
            }
            if (keyHost.equalsIgnoreCase(normalizedHost) && keyPort == port) {
                return e.getValue();
            }
        }
        return null;
    }

    public Map<String, AutoConnectEntry> entries() {
        return entries;
    }
}
