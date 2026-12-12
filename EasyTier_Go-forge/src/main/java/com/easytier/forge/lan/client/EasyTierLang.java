package com.easytier.forge.lan.client;

import net.minecraft.network.chat.Component;

/**
 * 全部界面文本的语言键。
 *
 * 界面里不再出现硬编码中文/英文：所有可见文本都通过这里取翻译键，
 * 由 {@code assets/easytier-go/lang/zh_cn.json} 与 {@code en_us.json} 提供翻译。
 * 这样既不会出现“半中半英”，也不会因为语言切换或整合包改文本而错位。
 */
public final class EasyTierLang {

    private EasyTierLang() {
    }

    // ==================== 标题 ====================
    public static Component titleConfig() {
        return Component.translatable("easytier.title.config");
    }

    public static Component titleAutoStart() {
        return Component.translatable("easytier.title.autostart");
    }

    public static Component titleStatus() {
        return Component.translatable("easytier.title.status");
    }

    public static Component titleConnecting() {
        return Component.translatable("easytier.title.connecting");
    }

    // ==================== 按钮 ====================
    public static Component buttonOpenConfig() {
        return Component.translatable("easytier.button.open_config");
    }

    public static Component buttonAutoStart() {
        return Component.translatable("easytier.button.autostart");
    }

    /** 选项界面入口：打开自动连接配置页 */
    public static Component buttonAutoStartOptions() {
        return Component.translatable("easytier.button.autostart_options");
    }

    public static Component buttonStart() {
        return Component.translatable("easytier.button.start");
    }

    public static Component buttonStop() {
        return Component.translatable("easytier.button.stop");
    }

    public static Component buttonStarting() {
        return Component.translatable("easytier.button.starting");
    }

    public static Component buttonRefresh() {
        return Component.translatable("easytier.button.refresh");
    }

    public static Component buttonStatusPanel() {
        return Component.translatable("easytier.button.status_panel");
    }

    public static Component buttonRelayList() {
        return Component.translatable("easytier.button.relay_list");
    }

    public static Component buttonPortForward() {
        return Component.translatable("easytier.button.port_forward");
    }

    public static Component buttonSave() {
        return Component.translatable("easytier.button.save");
    }

    public static Component buttonDelete() {
        return Component.translatable("easytier.button.delete");
    }

    public static Component buttonCleanup() {
        return Component.translatable("easytier.button.cleanup");
    }

    public static Component buttonClose() {
        return Component.translatable("easytier.button.close");
    }

    public static Component buttonBack() {
        return Component.translatable("easytier.button.back");
    }

    public static Component buttonCancel() {
        return Component.translatable("easytier.button.cancel");
    }

    public static Component buttonCopyIp() {
        return Component.translatable("easytier.button.copy_ip");
    }

    public static Component buttonCopyAddress() {
        return Component.translatable("easytier.button.copy_address");
    }

    public static Component buttonStartNow() {
        return Component.translatable("easytier.button.start_now");
    }

    public static Component buttonSaveSettings() {
        return Component.translatable("easytier.button.save_settings");
    }

    public static Component buttonFullConfig() {
        return Component.translatable("easytier.button.full_config");
    }

    public static Component buttonSaveAndBack() {
        return Component.translatable("easytier.button.save_and_back");
    }

    public static Component buttonRefreshList() {
        return Component.translatable("easytier.button.refresh_list");
    }

    public static Component buttonConfirmDownload() {
        return Component.translatable("easytier.button.confirm_download");
    }

    // ==================== 标签 ====================
    public static Component labelStatus() {
        return Component.translatable("easytier.label.status");
    }

    public static Component labelNetworkName() {
        return Component.translatable("easytier.label.network_name");
    }

    public static Component labelRelayServer() {
        return Component.translatable("easytier.label.relay_server");
    }

    public static Component labelNetworkSecret() {
        return Component.translatable("easytier.label.network_secret");
    }

    public static Component labelDevName() {
        return Component.translatable("easytier.label.dev_name");
    }

    public static Component labelVirtualPort() {
        return Component.translatable("easytier.label.virtual_port");
    }

    public static Component labelPortForward() {
        return Component.translatable("easytier.label.port_forward");
    }

    public static Component labelAutoRefresh() {
        return Component.translatable("easytier.label.auto_refresh");
    }

    public static Component labelLog() {
        return Component.translatable("easytier.label.log");
    }

    public static Component labelConfigList() {
        return Component.translatable("easytier.label.config_list");
    }

    public static Component labelAutoStartList() {
        return Component.translatable("easytier.label.autostart_list");
    }

    public static Component labelFile(String fileName) {
        return Component.translatable("easytier.label.file", fileName);
    }

    public static Component labelTarget(String target) {
        return Component.translatable("easytier.label.target", target);
    }

    public static Component labelStatusValue(Component value) {
        return Component.translatable("easytier.label.status_value", value);
    }

    public static Component labelForwardAddress(Component value) {
        return Component.translatable("easytier.label.forward_address", value);
    }

    public static Component labelAutoStartTarget(Component value) {
        return Component.translatable("easytier.label.autostart_target", value);
    }

    public static Component labelClickToLoad() {
        return Component.translatable("easytier.label.click_to_load");
    }

    public static Component labelPortHint() {
        return Component.translatable("easytier.label.port_hint");
    }

    // ==================== 开关值 ====================
    public static Component toggleOn() {
        return Component.translatable("easytier.toggle.on");
    }

    public static Component toggleOff() {
        return Component.translatable("easytier.toggle.off");
    }

    public static Component toggleValue(boolean value) {
        return value ? toggleOn() : toggleOff();
    }

    // ==================== 状态 ====================
    public static Component statusDetecting() {
        return Component.translatable("easytier.status.detecting");
    }

    public static Component statusRunning() {
        return Component.translatable("easytier.status.running");
    }

    public static Component statusStopped() {
        return Component.translatable("easytier.status.stopped");
    }

    public static Component statusStarting() {
        return Component.translatable("easytier.status.starting");
    }

    public static Component statusForwardNotReady() {
        return Component.translatable("easytier.status.forward_not_ready");
    }

    public static Component statusForwardDirect() {
        return Component.translatable("easytier.status.forward_direct");
    }

    public static Component statusForwardWaitingLan() {
        return Component.translatable("easytier.status.forward_waiting_lan");
    }

    public static Component statusForwardActive() {
        return Component.translatable("easytier.status.forward_active");
    }

    public static Component statusForwardRetrying() {
        return Component.translatable("easytier.status.forward_retrying");
    }

    public static Component statusForwardSamePort() {
        return Component.translatable("easytier.status.forward_same_port");
    }

    public static Component statusNotRunningAutoStart() {
        return Component.translatable("easytier.status.not_running_autostart");
    }

    public static Component statusCoreMissing() {
        return Component.translatable("easytier.status.core_missing");
    }

    public static Component statusRunningDetail(String file, String ip) {
        return Component.translatable("easytier.status.running_detail", file, ip);
    }

    // ==================== 提示/消息 ====================
    public static Component msgAutoStartHint() {
        return Component.translatable("easytier.msg.autostart_hint");
    }

    public static Component msgAutoStartScreenHint() {
        return Component.translatable("easytier.msg.autostart_screen_hint");
    }

    public static Component msgNoConfigSaveFirst() {
        return Component.translatable("easytier.msg.no_config_save_first");
    }

    public static Component msgNoConfigShort() {
        return Component.translatable("easytier.msg.no_config_short");
    }

    public static Component msgSelectedAutoStart(String name) {
        return Component.translatable("easytier.msg.selected_autostart", name);
    }

    public static Component msgSettingsSaved() {
        return Component.translatable("easytier.msg.settings_saved");
    }

    public static Component msgAlreadyRunning(String file) {
        return Component.translatable("easytier.msg.already_running", file);
    }

    public static Component msgStartingTarget(String name) {
        return Component.translatable("easytier.msg.starting_target", name);
    }

    public static Component msgStarted(String name) {
        return Component.translatable("easytier.msg.started", name);
    }

    public static Component msgStartFailedDetail(String reason) {
        return Component.translatable("easytier.msg.start_failed_detail", reason);
    }

    public static Component msgStartFailedLog() {
        return Component.translatable("easytier.msg.start_failed_log");
    }

    public static Component msgNotRunning() {
        return Component.translatable("easytier.msg.not_running");
    }

    public static Component msgStopping() {
        return Component.translatable("easytier.msg.stopping");
    }

    public static Component msgStopFailedDetail(String reason) {
        return Component.translatable("easytier.msg.stop_failed_detail", reason);
    }

    public static Component msgStopped() {
        return Component.translatable("easytier.msg.stopped");
    }

    public static Component msgDownloadTitle() {
        return Component.translatable("easytier.msg.download_title");
    }

    public static Component msgDownloadBody() {
        return Component.translatable("easytier.msg.download_body");
    }

    public static Component msgForwardUnavailable() {
        return Component.translatable("easytier.msg.forward_unavailable");
    }

    public static Component msgConnectingTo(String target) {
        return Component.translatable("easytier.msg.connecting_to", target);
    }

    public static Component msgConnectingPreparing() {
        return Component.translatable("easytier.msg.connecting_preparing");
    }

    public static Component msgConnectingPreparingDetail() {
        return Component.translatable("easytier.msg.connecting_preparing_detail");
    }

    public static Component msgForwardReady(String target) {
        return Component.translatable("easytier.msg.forward_ready", target);
    }

    public static Component msgPrepareFailed(String reason) {
        return Component.translatable("easytier.msg.prepare_failed", reason);
    }

    public static Component msgRefresh() {
        return Component.translatable("easytier.msg.refresh");
    }

    public static Component msgRefreshing() {
        return Component.translatable("easytier.msg.refreshing");
    }

    public static Component msgBackToConfig() {
        return Component.translatable("easytier.msg.back_to_config");
    }

    // ==================== 通用 ====================
    /** 直接按语言键取文本（供少量零散文案使用）。 */
    public static Component tr(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /** 解析成纯字符串（用于 drawTextWithShadow 等只接受 String 的绘制调用）。 */
    public static String trs(String key, Object... args) {
        return tr(key, args).getString();
    }

    /** 开关文字。 */
    public static Component toggle(boolean value) {
        return value ? toggleOn() : toggleOff();
    }

    /** 命令反馈文本。 */
    public static Component cmd(String key, Object... args) {
        return Component.translatable(key, args);
    }

    /** 命令反馈字符串（拼接场景）。 */
    public static String cmds(String key, Object... args) {
        return cmd(key, args).getString();
    }
}
