package com.easytier.fabric.lan.command;

import com.easytier.fabric.lan.client.EasyTierLang;
import com.easytier.fabric.lan.EasyTierService;
import com.easytier.fabric.lan.config.ConfigManager;
import com.easytier.fabric.lan.config.FileSanitizer;
import com.easytier.fabric.lan.config.TomlConfig;
import com.easytier.fabric.lan.process.EasyTierCliRunner;
import com.easytier.fabric.lan.process.EasyTierProcessManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Map;

/**
 * /easytier 服务端指令
 * 权限等级 2（管理员/OP）
 *
 * 指令树:
 * /easytier start <network_name> <relay_server> [network_secret]
 * /easytier stop
 * /easytier status
 * /easytier peer
 * /easytier node
 * /easytier route
 * /easytier portforward add <tcp|udp> <bind_port> <virtual_ip> <mc_port>
 * /easytier portforward remove <tcp|udp> <bind_port>
 * /easytier portforward list
 * /easytier config list
 * /easytier config use <network_name>
 * /easytier config save
 * /easytier config delete <network_name>
 * /easytier autostart on [network_name]
 * /easytier autostart off
 * /easytier autostart status
 * /easytier reload
 *
 * 兼容旧形式: /easytier <network_name> <relay_server> [network_secret]
 */
public class EasyTierCommand {

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("easytier")
                        .requires(source -> source.hasPermissionLevel(2))

                        // ===== start =====
                        .then(CommandManager.literal("start")
                                .then(CommandManager.argument("network_name", StringArgumentType.word())
                                        .then(CommandManager.argument("relay_server", StringArgumentType.string())
                                                .executes(EasyTierCommand::startNoSecret)
                                                .then(CommandManager.argument("network_secret", StringArgumentType.string())
                                                        .executes(EasyTierCommand::startWithSecret)))))

                        // ===== stop =====
                        .then(CommandManager.literal("stop")
                                .executes(EasyTierCommand::stop))

                        // ===== status =====
                        .then(CommandManager.literal("status")
                                .executes(EasyTierCommand::status))

                        // ===== peer =====
                        .then(CommandManager.literal("peer")
                                .executes(EasyTierCommand::peer))

                        // ===== node =====
                        .then(CommandManager.literal("node")
                                .executes(EasyTierCommand::node))

                        // ===== route =====
                        .then(CommandManager.literal("route")
                                .executes(EasyTierCommand::route))

                        // ===== portforward =====
                        .then(CommandManager.literal("portforward")
                                .then(CommandManager.literal("add")
                                        .then(CommandManager.argument("protocol", StringArgumentType.word())
                                                .then(CommandManager.argument("bind_port", IntegerArgumentType.integer(1, 65535))
                                                        .then(CommandManager.argument("virtual_ip", StringArgumentType.word())
                                                                .then(CommandManager.argument("mc_port", IntegerArgumentType.integer(1, 65535))
                                                                        .executes(EasyTierCommand::portForwardAdd))))))
                                .then(CommandManager.literal("remove")
                                        .then(CommandManager.argument("protocol", StringArgumentType.word())
                                                .then(CommandManager.argument("bind_port", IntegerArgumentType.integer(1, 65535))
                                                        .executes(EasyTierCommand::portForwardRemove))))
                                .then(CommandManager.literal("list")
                                        .executes(EasyTierCommand::portForwardList)))

                        // ===== config =====
                        .then(CommandManager.literal("config")
                                .then(CommandManager.literal("list")
                                        .executes(EasyTierCommand::configList))
                                .then(CommandManager.literal("use")
                                        .then(CommandManager.argument("network_name", StringArgumentType.word())
                                                .executes(EasyTierCommand::configUse)))
                                .then(CommandManager.literal("save")
                                        .executes(EasyTierCommand::configSave))
                                .then(CommandManager.literal("delete")
                                        .then(CommandManager.argument("network_name", StringArgumentType.word())
                                                .executes(EasyTierCommand::configDelete))))

                        // ===== reload =====
                        .then(CommandManager.literal("reload")
                                .executes(EasyTierCommand::reload))

                        // ===== autostart =====
                        .then(CommandManager.literal("autostart")
                                .executes(EasyTierCommand::autoStartStatus)
                                .then(CommandManager.literal("on")
                                        .executes(ctx -> doAutoStart(ctx, true, null))
                                        .then(CommandManager.argument("network_name", StringArgumentType.word())
                                                .executes(ctx -> doAutoStart(ctx, true,
                                                        StringArgumentType.getString(ctx, "network_name")))))
                                .then(CommandManager.literal("off")
                                        .executes(ctx -> doAutoStart(ctx, false, null)))
                                .then(CommandManager.literal("status")
                                        .executes(EasyTierCommand::autoStartStatus)))

                        // ===== 旧形式兼容: /easytier <name> <server> [secret] =====
                        .then(CommandManager.argument("network_name", StringArgumentType.word())
                                .then(CommandManager.argument("relay_server", StringArgumentType.string())
                                        .executes(EasyTierCommand::legacyStartNoSecret)
                                        .then(CommandManager.argument("network_secret", StringArgumentType.string())
                                                .executes(EasyTierCommand::legacyStartWithSecret))))

                        // 无参数显示用法
                        .executes(EasyTierCommand::showUsage)
        );
    }

    // ==================== start ====================

    private static int startNoSecret(CommandContext<ServerCommandSource> ctx) {
        return doStart(ctx,
                StringArgumentType.getString(ctx, "network_name"),
                StringArgumentType.getString(ctx, "relay_server"),
                "");
    }

    private static int startWithSecret(CommandContext<ServerCommandSource> ctx) {
        return doStart(ctx,
                StringArgumentType.getString(ctx, "network_name"),
                StringArgumentType.getString(ctx, "relay_server"),
                StringArgumentType.getString(ctx, "network_secret"));
    }

    private static int legacyStartNoSecret(CommandContext<ServerCommandSource> ctx) {
        return doStart(ctx,
                StringArgumentType.getString(ctx, "network_name"),
                StringArgumentType.getString(ctx, "relay_server"),
                "");
    }

    private static int legacyStartWithSecret(CommandContext<ServerCommandSource> ctx) {
        return doStart(ctx,
                StringArgumentType.getString(ctx, "network_name"),
                StringArgumentType.getString(ctx, "relay_server"),
                StringArgumentType.getString(ctx, "network_secret"));
    }

    private static int doStart(CommandContext<ServerCommandSource> ctx,
                               String name, String relay, String secret) {
        EasyTierService service = EasyTierService.getInstance();

        // Android 阻断
        if (service.isAndroid()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.android_unsupported"));
            return 0;
        }
        if (!service.isPlatformSupported()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.platform_unsupported"));
            return 0;
        }

        if (service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.already_running"));
            return 0;
        }

        // 参数校验
        if (name == null || name.isEmpty() || name.length() > 32) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.name_length"));
            return 0;
        }
        if (!name.matches("[a-zA-Z0-9_-]+")) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.name_charset"));
            return 0;
        }
        if (relay == null || relay.isEmpty()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.relay_required"));
            return 0;
        }

        // 核心未下载时不要在服务器线程上同步下载：专用服务器的 max-tick-time 看门狗
        // 会在 60 秒后把服务器判定为卡死并直接退出，这里改为后台下载并提示稍后重试。
        if (!service.getProcessManager().isBinaryReady()) {
            service.ensureBinaryAsync();
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.downloading_core"));
            return 0;
        }

        boolean ok = service.start(name, relay, secret, "et_fabric", true);
        if (ok) {
            String fileName = FileSanitizer.sanitize(name) + ".toml";
            ctx.getSource().sendFeedback(
                    () -> EasyTierLang.cmd("cmd.started", name, fileName), true);
            return 1;
        } else {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.start_failed"));
            return 0;
        }
    }

    // ==================== stop ====================

    private static int stop(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        if (!service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.not_running_err"));
            return 0;
        }
        service.stop();
        ctx.getSource().sendFeedback(() -> EasyTierLang.cmd("cmd.stopped"), true);
        return 1;
    }

    // ==================== status ====================

    private static int status(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        EasyTierProcessManager pm = service.getProcessManager();

        if (!service.isRunning()) {
            ctx.getSource().sendFeedback(() -> EasyTierLang.cmd("cmd.not_running"), false);
            return 1;
        }

        TomlConfig cfg = pm.getCurrentConfig();
        String name = cfg != null && cfg.getNetworkName() != null ? cfg.getNetworkName() : "?";
        String fileName = cfg != null ? cfg.toFileName() : "?";
        String ip = service.getVirtualIp();

        Text message = EasyTierLang.cmd("cmd.status_running", name, fileName);
        message = message.copy().append(ip != null
                ? EasyTierLang.cmd("cmd.status_ip", ip)
                : EasyTierLang.cmd("cmd.status_ip_pending"));

        final Text finalMessage = message;
        ctx.getSource().sendFeedback(() -> finalMessage, false);
        return 1;
    }

    // ==================== peer / node / route ====================

    private static int peer(CommandContext<ServerCommandSource> ctx) {
        return runCliAndFeedback(ctx, "peer");
    }

    private static int node(CommandContext<ServerCommandSource> ctx) {
        return runCliAndFeedback(ctx, "node");
    }

    private static int route(CommandContext<ServerCommandSource> ctx) {
        return runCliAndFeedback(ctx, "route");
    }

    private static int runCliAndFeedback(CommandContext<ServerCommandSource> ctx, String command) {
        EasyTierService service = EasyTierService.getInstance();
        if (!service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.not_running_err"));
            return 0;
        }
        EasyTierCliRunner cli = service.getCliRunner();
        String output;
        switch (command) {
            case "peer": output = cli.peer(); break;
            case "node": output = cli.node(); break;
            case "route": output = cli.route(); break;
            default: output = EasyTierLang.cmds("cmd.unknown_command");
        }
        String finalOutput = output.isEmpty() ? EasyTierLang.cmds("cmd.no_output") : output;
        ctx.getSource().sendFeedback(() -> Text.literal(finalOutput), false);
        return 1;
    }

    // ==================== portforward ====================

    private static int portForwardAdd(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        if (!service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.not_running_err"));
            return 0;
        }
        String protocol = StringArgumentType.getString(ctx, "protocol").toLowerCase();
        if (!protocol.equals("tcp") && !protocol.equals("udp")) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.protocol_invalid"));
            return 0;
        }
        int bindPort = IntegerArgumentType.getInteger(ctx, "bind_port");
        String virtualIp = StringArgumentType.getString(ctx, "virtual_ip");
        int mcPort = IntegerArgumentType.getInteger(ctx, "mc_port");

        boolean ok = service.getProcessManager().addPortForward(protocol, bindPort, virtualIp, mcPort);
        if (ok) {
            ctx.getSource().sendFeedback(() -> EasyTierLang.cmd(
                    "cmd.pf_added", protocol, bindPort, virtualIp, mcPort), true);
            return 1;
        } else {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.pf_add_failed"));
            return 0;
        }
    }

    private static int portForwardRemove(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        if (!service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.not_running_err"));
            return 0;
        }
        String protocol = StringArgumentType.getString(ctx, "protocol").toLowerCase();
        int bindPort = IntegerArgumentType.getInteger(ctx, "bind_port");
        boolean ok = service.getProcessManager().removePortForward(protocol, bindPort);
        if (ok) {
            ctx.getSource().sendFeedback(
                    () -> EasyTierLang.cmd("cmd.pf_removed", protocol, bindPort), true);
            return 1;
        } else {
            ctx.getSource().sendError(
                    EasyTierLang.cmd("cmd.pf_remove_failed", protocol, bindPort));
            return 0;
        }
    }

    private static int portForwardList(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        if (!service.isRunning()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.not_running_err"));
            return 0;
        }
        String output = service.getCliRunner().portForwardList();
        List<EasyTierProcessManager.PortForwardRule> rules = service.getProcessManager().getActivePortForwards();
        StringBuilder sb = new StringBuilder();
        if (!output.isEmpty() && !output.startsWith("错误") && !output.startsWith("Error")) {
            sb.append(output);
        }
        if (!rules.isEmpty()) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(EasyTierLang.cmds("cmd.pf_rules_header"));
            for (EasyTierProcessManager.PortForwardRule r : rules) {
                sb.append("  ").append(r.protocol).append(" 0.0.0.0:").append(r.bindPort)
                        .append(" -> ").append(r.virtualIp).append(":").append(r.mcPort).append("\n");
            }
        }
        if (sb.length() == 0) {
            sb.append(EasyTierLang.cmds("cmd.pf_rules_empty"));
        }
        String finalOutput = sb.toString();
        ctx.getSource().sendFeedback(() -> Text.literal(finalOutput), false);
        return 1;
    }

    // ==================== config ====================

    private static int configList(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        Map<String, TomlConfig> all = service.scanAllConfigs();
        if (all.isEmpty()) {
            ctx.getSource().sendFeedback(() -> EasyTierLang.cmd("cmd.config_none"), false);
            return 1;
        }
        StringBuilder sb = new StringBuilder(EasyTierLang.cmds("cmd.config_list_header"));
        for (Map.Entry<String, TomlConfig> entry : all.entrySet()) {
            sb.append("  ").append(entry.getKey());
            TomlConfig cfg = entry.getValue();
            if (cfg.isCorrupted()) {
                sb.append(EasyTierLang.cmds("cmd.config_corrupted_tag"));
            } else {
                sb.append(" (").append(cfg.toFileName()).append(")");
            }
            sb.append("\n");
        }
        String finalOutput = sb.toString().trim();
        ctx.getSource().sendFeedback(() -> Text.literal(finalOutput), false);
        return 1;
    }

    private static int configUse(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        ConfigManager cm = service.getConfigManager();
        String name = StringArgumentType.getString(ctx, "network_name");

        if (!cm.configExists(name)) {
            ctx.getSource().sendError(
                    EasyTierLang.cmd("cmd.config_not_found", FileSanitizer.sanitize(name)));
            return 0;
        }

        TomlConfig cfg = cm.loadConfig(name);
        if (cfg == null || cfg.isCorrupted()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.config_corrupted"));
            return 0;
        }

        String actualName = cfg.getNetworkName() != null && !cfg.getNetworkName().isEmpty()
                ? cfg.getNetworkName() : name;
        cm.writeActive(new ConfigManager.ActiveConfig(actualName, true));
        String relayText = cfg.getRelayServer() != null ? cfg.getRelayServer() : "?";
        String secretText = cfg.getNetworkSecret() != null && !cfg.getNetworkSecret().isEmpty()
                ? EasyTierLang.cmds("cmd.secret_set") : EasyTierLang.cmds("cmd.secret_none");
        ctx.getSource().sendFeedback(() -> EasyTierLang.cmd("cmd.config_active_set",
                actualName, cfg.toFileName(), relayText, secretText), false);
        return 1;
    }

    private static int configSave(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        EasyTierProcessManager pm = service.getProcessManager();
        TomlConfig current = pm.getCurrentConfig();
        if (current == null) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.no_running_config"));
            return 0;
        }

        boolean ok = service.getConfigManager().saveConfig(current);
        if (ok) {
            ctx.getSource().sendFeedback(
                    () -> EasyTierLang.cmd("cmd.config_saved", current.toFileName()), true);
            return 1;
        } else {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.save_failed"));
            return 0;
        }
    }

    private static int configDelete(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        ConfigManager cm = service.getConfigManager();
        String name = StringArgumentType.getString(ctx, "network_name");

        // 检查正在运行的配置
        if (service.isRunning() && service.getProcessManager().getCurrentConfig() != null) {
            TomlConfig running = service.getProcessManager().getCurrentConfig();
            if (name.equalsIgnoreCase(running.getNetworkName())) {
                ctx.getSource().sendError(EasyTierLang.cmd("cmd.config_delete_running"));
                return 0;
            }
        }

        boolean ok = cm.deleteConfig(name);
        if (ok) {
            ctx.getSource().sendFeedback(
                    () -> EasyTierLang.cmd("cmd.config_deleted", FileSanitizer.sanitize(name)), true);
            return 1;
        } else {
            ctx.getSource().sendError(
                    EasyTierLang.cmd("cmd.config_not_found", FileSanitizer.sanitize(name)));
            return 0;
        }
    }

    // ==================== reload ====================

    private static int reload(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        ConfigManager cm = service.getConfigManager();
        ConfigManager.ActiveConfig active = cm.readActive();
        if (active == null || active.network_name == null || !cm.configExists(active.network_name)) {
            // 兼容只用 /easytier autostart on 写入的世界级 active.json
            ConfigManager.ActiveConfig worldActive = cm.readWorldActive(currentWorldName(ctx));
            if (worldActive != null && worldActive.network_name != null) {
                active = worldActive;
            }
        }

        if (active == null || active.network_name == null) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.no_active_config"));
            return 0;
        }

        if (!cm.configExists(active.network_name)) {
            ctx.getSource().sendError(EasyTierLang.cmd(
                    "cmd.config_file_missing", FileSanitizer.sanitize(active.network_name)));
            return 0;
        }

        TomlConfig cfg = cm.loadConfig(active.network_name);
        if (cfg == null || cfg.isCorrupted()) {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.config_file_corrupted"));
            return 0;
        }

        // 停止当前实例（如果在运行）
        if (service.isRunning()) {
            service.stop();
        }

        String name = cfg.getNetworkName() != null && !cfg.getNetworkName().isEmpty()
                ? cfg.getNetworkName() : active.network_name;
        boolean ok = service.start(
                name,
                cfg.getRelayServer() != null ? cfg.getRelayServer() : "",
                cfg.getNetworkSecret() != null ? cfg.getNetworkSecret() : "",
                cfg.getDevName() != null ? cfg.getDevName() : "et_fabric",
                cfg.isDhcp());

        if (ok) {
            ctx.getSource().sendFeedback(() -> EasyTierLang.cmd("cmd.reloaded", name), true);
            return 1;
        } else {
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.reload_failed"));
            return 0;
        }
    }

    // ==================== autostart ====================

    private static int autoStartStatus(CommandContext<ServerCommandSource> ctx) {
        EasyTierService service = EasyTierService.getInstance();
        ConfigManager cm = service.getConfigManager();
        String worldName = currentWorldName(ctx);

        boolean globalEnabled = cm.isAutoStartOnWorldLoad();
        ConfigManager.ActiveConfig active = cm.readWorldActive(worldName);

        StringBuilder sb = new StringBuilder();
        sb.append(EasyTierLang.cmds("cmd.autostart_switch",
                globalEnabled ? EasyTierLang.cmds("cmd.on") : EasyTierLang.cmds("cmd.off")));
        sb.append(EasyTierLang.cmds("cmd.autostart_world", worldName));
        if (active != null && active.network_name != null && !active.network_name.isEmpty()) {
            sb.append(EasyTierLang.cmds("cmd.autostart_world_config", active.network_name));
            if (!cm.configExists(active.network_name)) {
                sb.append(EasyTierLang.cmds("cmd.autostart_file_missing"));
            }
            sb.append(EasyTierLang.cmds("cmd.autostart_world_switch",
                    active.auto_start ? EasyTierLang.cmds("cmd.on") : EasyTierLang.cmds("cmd.off")));
        } else {
            sb.append(EasyTierLang.cmds("cmd.autostart_world_unset"));
        }

        String message = sb.toString();
        ctx.getSource().sendFeedback(() -> Text.literal(message), false);
        return 1;
    }

    private static int doAutoStart(CommandContext<ServerCommandSource> ctx,
                                   boolean enabled, String requestedName) {
        EasyTierService service = EasyTierService.getInstance();
        ConfigManager cm = service.getConfigManager();
        String worldName = currentWorldName(ctx);

        if (!enabled) {
            boolean switchOk = cm.setAutoStartOnWorldLoad(false);
            boolean worldOk = true;
            ConfigManager.ActiveConfig existing = cm.readWorldActive(worldName);
            if (switchOk && existing != null && existing.network_name != null && !existing.network_name.isEmpty()) {
                worldOk = cm.writeWorldActive(worldName, new ConfigManager.ActiveConfig(existing.network_name, false));
            }
            if (switchOk && worldOk) {
                ctx.getSource().sendFeedback(
                        () -> EasyTierLang.cmd("cmd.autostart_off_ok", worldName), true);
                return 1;
            } else {
                ctx.getSource().sendError(EasyTierLang.cmd("cmd.autostart_off_failed"));
                return 0;
            }
        }

        String name = requestedName;
        if (name == null || name.isEmpty()) {
            TomlConfig current = service.getProcessManager().getCurrentConfig();
            if (current != null && current.getNetworkName() != null && !current.getNetworkName().isEmpty()) {
                name = current.getNetworkName();
            } else if (service.getCurrentNetworkName() != null && !service.getCurrentNetworkName().isEmpty()) {
                name = service.getCurrentNetworkName();
            }
        }
        if (name == null || name.isEmpty()) {
            List<String> configs = cm.listNetworkNames();
            if (configs.size() == 1) {
                name = configs.get(0);
            } else {
                String available = configs.isEmpty()
                        ? EasyTierLang.cmds("cmd.none") : String.join(", ", configs);
                ctx.getSource().sendError(
                        EasyTierLang.cmd("cmd.autostart_need_name", available));
                return 0;
            }
        }

        if (!cm.configExists(name)) {
            ctx.getSource().sendError(
                    EasyTierLang.cmd("cmd.config_not_found", FileSanitizer.sanitize(name)));
            return 0;
        }
        TomlConfig cfg = cm.loadConfig(name);
        if (cfg == null || cfg.isCorrupted()) {
            ctx.getSource().sendError(
                    EasyTierLang.cmd("cmd.config_corrupted_named", FileSanitizer.sanitize(name)));
            return 0;
        }
        if (cfg.getNetworkName() != null && !cfg.getNetworkName().isEmpty()) {
            name = cfg.getNetworkName();
        }

        boolean switchOk = cm.setAutoStartOnWorldLoad(true);
        boolean worldOk = switchOk && cm.writeWorldActive(worldName, new ConfigManager.ActiveConfig(name, true));
        if (switchOk && worldOk) {
            final String startedName = name;
            ctx.getSource().sendFeedback(
                    () -> EasyTierLang.cmd("cmd.autostart_on_ok", startedName, worldName), true);
            return 1;
        } else {
            if (switchOk) {
                cm.setAutoStartOnWorldLoad(false);
            }
            ctx.getSource().sendError(EasyTierLang.cmd("cmd.autostart_on_failed"));
            return 0;
        }
    }

    private static String currentWorldName(CommandContext<ServerCommandSource> ctx) {
        MinecraftServer server = ctx.getSource().getServer();
        if (server == null) {
            return "world";
        }
        String name = server.getSaveProperties().getLevelName();
        return name != null && !name.isEmpty() ? name : "world";
    }

    // ==================== usage ====================

    private static int showUsage(CommandContext<ServerCommandSource> ctx) {
        String usage = EasyTierLang.cmds("cmd.usage");
        ctx.getSource().sendFeedback(() -> Text.literal(usage), false);
        return 1;
    }
}
