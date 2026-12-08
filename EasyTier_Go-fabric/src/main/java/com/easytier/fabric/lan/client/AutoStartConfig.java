package com.easytier.fabric.lan.client;

import com.easytier.fabric.lan.config.ConfigManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 多人联机"自动启动"单一配置。
 *
 * 进入多人游戏界面（MultiplayerScreen）时，自动启动配置列表中选定的那一份 TOML。
 * 未指定时默认使用配置列表里的第一份（即"第一个服务器默认配置的列表 toml 文件"）。
 *
 * 文件位置：config/easytier-go/autostart.json
 * 旧的 per-server autoconnect.json 只做一次迁移读取，不再参与连接判断。
 */
public class AutoStartConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path configFile;

    /** 进入多人游戏界面时是否自动启动 EasyTier */
    public boolean enabled = true;

    /** 选中的配置名（网络名称 / TOML 文件名），留空表示使用配置列表中的第一份 */
    public String configName = "";

    /** 连接虚拟 IP 时是否自动建立本机端口转发 */
    public boolean autoTunnel = true;

    /** 作为房主时是否为好友建立"虚拟端口 -> MC 端口"的转发 */
    public boolean serverPortForward = true;

    /** 好友连接使用的虚拟端口 */
    public int virtualPort = 25565;

    public AutoStartConfig(Path baseDir) {
        this.configFile = baseDir.resolve("autostart.json");
        load();
    }

    public static AutoStartConfig load(Path baseDir) {
        return new AutoStartConfig(baseDir);
    }

    public void load() {
        try {
            if (!Files.exists(configFile)) {
                migrateLegacy();
                return;
            }
            String json = Files.readString(configFile, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            if (root.has("enabled")) {
                enabled = root.get("enabled").getAsBoolean();
            }
            if (root.has("configName")) {
                configName = root.get("configName").getAsString();
            }
            if (root.has("autoTunnel")) {
                autoTunnel = root.get("autoTunnel").getAsBoolean();
            }
            if (root.has("serverPortForward")) {
                serverPortForward = root.get("serverPortForward").getAsBoolean();
            }
            if (root.has("virtualPort")) {
                int port = root.get("virtualPort").getAsInt();
                if (port >= 1 && port <= 65535) {
                    virtualPort = port;
                }
            }
        } catch (Exception e) {
            // 配置损坏时保留默认值
            enabled = true;
            configName = "";
            autoTunnel = true;
            serverPortForward = true;
            virtualPort = 25565;
        }
    }

    /**
     * 兼容旧版按服务器地址保存的 autoconnect.json：
     * 如果存在任意一条开启的旧配置，把它对应的网络名称迁移为全局自动启动配置。
     */
    private void migrateLegacy() {
        try {
            Path legacy = configFile.getParent().resolve("autoconnect.json");
            if (!Files.exists(legacy)) {
                return;
            }
            String json = Files.readString(legacy, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(json).getAsJsonObject();
            for (String key : root.keySet()) {
                JsonObject entry = root.getAsJsonObject(key);
                if (entry == null || !entry.has("enabled") || !entry.get("enabled").getAsBoolean()) {
                    continue;
                }
                if (entry.has("networkName")) {
                    String name = entry.get("networkName").getAsString();
                    if (name != null && !name.trim().isEmpty()) {
                        configName = name.trim();
                        enabled = true;
                        save();
                        return;
                    }
                }
            }
        } catch (Exception ignored) {
            // 迁移失败不影响新配置默认值
        }
    }

    public void save() {
        try {
            Files.createDirectories(configFile.getParent());
            JsonObject root = new JsonObject();
            root.addProperty("enabled", enabled);
            root.addProperty("configName", configName == null ? "" : configName);
            root.addProperty("autoTunnel", autoTunnel);
            root.addProperty("serverPortForward", serverPortForward);
            root.addProperty("virtualPort", virtualPort);
            Files.writeString(configFile, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (Exception ignored) {
            // 保存失败时不影响游戏
        }
    }

    /**
     * 解析实际要自动启动的配置：优先使用用户选择的配置；
     * 选择的配置已不存在时回退到配置列表第一份。
     */
    public String resolveConfigName(ConfigManager manager) {
        if (manager == null) {
            return "";
        }
        List<String> names = manager.listNetworkNames();
        if (names == null || names.isEmpty()) {
            return "";
        }
        String selected = configName == null ? "" : configName.trim();
        if (!selected.isEmpty()) {
            for (String name : names) {
                if (name.equalsIgnoreCase(selected)) {
                    return name;
                }
            }
        }
        // 默认第一份（配置列表按名称排序）
        return names.get(0);
    }

    public boolean hasUsableConfig(ConfigManager manager) {
        return !resolveConfigName(manager).isEmpty();
    }
}
