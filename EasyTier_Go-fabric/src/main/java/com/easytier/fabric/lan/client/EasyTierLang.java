package com.easytier.fabric.lan.client;

import net.minecraft.text.Text;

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
    public static Text titleConfig() {
        return Text.translatable("easytier.title.config");
    }

    public static Text titleAutoStart() {
        return Text.translatable("easytier.title.autostart");
    }

    public static Text titleStatus() {
        return Text.translatable("easytier.title.status");
    }

    public static Text titleConnecting() {
        return Text.translatable("easytier.title.connecting");
    }

    // ==================== 按钮 ====================
    public static Text buttonOpenConfig() {
        return Text.translatable("easytier.button.open_config");
    }

    public static Text buttonAutoStart() {
        return Text.translatable("easytier.button.autostart");
    }

    /** 选项界面入口：打开自动连接配置页 */
    public static Text buttonAutoStartOptions() {
        return Text.translatable("easytier.button.autostart_options");
    }

    public static Text buttonStart() {
        return Text.translatable("easytier.button.start");
    }

    public static Text buttonStop() {
        return Text.translatable("easytier.button.stop");
    }

    public static Text buttonStarting() {
        return Text.translatable("easytier.button.starting");
    }

    public static Text buttonRefresh() {
        return Text.translatable("easytier.button.refresh");
    }

    public static Text buttonStatusPanel() {
        return Text.translatable("easytier.button.status_panel");
    }

    public static Text buttonRelayList() {
        return Text.translatable("easytier.button.relay_list");
    }

    public static Text buttonPortForward() {
        return Text.translatable("easytier.button.port_forward");
    }

    public static Text buttonSave() {
        return Text.translatable("easytier.button.save");
    }

    public static Text buttonDelete() {
        return Text.translatable("easytier.button.delete");
    }

    public static Text buttonCleanup() {
        return Text.translatable("easytier.button.cleanup");
    }

    public static Text buttonClose() {
        return Text.translatable("easytier.button.close");
    }

    public static Text buttonBack() {
        return Text.translatable("easytier.button.back");
    }

    public static Text buttonCancel() {
        return Text.translatable("easytier.button.cancel");
    }

    public static Text buttonCopyIp() {
        return Text.translatable("easytier.button.copy_ip");
    }

    public static Text buttonCopyAddress() {
        return Text.translatable("easytier.button.copy_address");
    }

    public static Text buttonStartNow() {
        return Text.translatable("easytier.button.start_now");
    }

    public static Text buttonSaveSettings() {
        return Text.translatable("easytier.button.save_settings");
    }

    public static Text buttonFullConfig() {
        return Text.translatable("easytier.button.full_config");
    }

    public static Text buttonSaveAndBack() {
        return Text.translatable("easytier.button.save_and_back");
    }

    public static Text buttonRefreshList() {
        return Text.translatable("easytier.button.refresh_list");
    }

    public static Text buttonConfirmDownload() {
        return Text.translatable("easytier.button.confirm_download");
    }

    // ==================== 标签 ====================
    public static Text labelStatus() {
        return Text.translatable("easytier.label.status");
    }

    public static Text labelNetworkName() {
        return Text.translatable("easytier.label.network_name");
    }

    public static Text labelRelayServer() {
        return Text.translatable("easytier.label.relay_server");
    }

    public static Text labelNetworkSecret() {
        return Text.translatable("easytier.label.network_secret");
    }

    public static Text labelDevName() {
        return Text.translatable("easytier.label.dev_name");
    }

    public static Text labelVirtualPort() {
        return Text.translatable("easytier.label.virtual_port");
    }

    public static Text labelPortForward() {
        return Text.translatable("easytier.label.port_forward");
    }

    public static Text labelAutoRefresh() {
        return Text.translatable("easytier.label.auto_refresh");
    }

    public static Text labelLog() {
        return Text.translatable("easytier.label.log");
    }

    public static Text labelConfigList() {
        return Text.translatable("easytier.label.config_list");
    }

    public static Text labelAutoStartList() {
        return Text.translatable("easytier.label.autostart_list");
    }

    public static Text labelFile(String fileName) {
        return Text.translatable("easytier.label.file", fileName);
    }

    public static Text labelTarget(String target) {
        return Text.translatable("easytier.label.target", target);
    }

    public static Text labelStatusValue(Text value) {
        return Text.translatable("easytier.label.status_value", value);
    }

    public static Text labelForwardAddress(Text value) {
        return Text.translatable("easytier.label.forward_address", value);
    }

    public static Text labelAutoStartTarget(Text value) {
        return Text.translatable("easytier.label.autostart_target", value);
    }

    public static Text labelClickToLoad() {
        return Text.translatable("easytier.label.click_to_load");
    }

    public static Text labelPortHint() {
        return Text.translatable("easytier.label.port_hint");
    }

    // ==================== 开关值 ====================
    public static Text toggleOn() {
        return Text.translatable("easytier.toggle.on");
    }

    public static Text toggleOff() {
        return Text.translatable("easytier.toggle.off");
    }

    public static Text toggleValue(boolean value) {
        return value ? toggleOn() : toggleOff();
    }

    // ==================== 状态 ====================
    public static Text statusDetecting() {
        return Text.translatable("easytier.status.detecting");
    }

    public static Text statusRunning() {
        return Text.translatable("easytier.status.running");
    }

    public static Text statusStopped() {
        return Text.translatable("easytier.status.stopped");
    }

    public static Text statusStarting() {
        return Text.translatable("easytier.status.starting");
    }

    public static Text statusForwardNotReady() {
        return Text.translatable("easytier.status.forward_not_ready");
    }

    public static Text statusForwardDirect() {
        return Text.translatable("easytier.status.forward_direct");
    }

    public static Text statusForwardWaitingLan() {
        return Text.translatable("easytier.status.forward_waiting_lan");
    }

    public static Text statusForwardActive() {
        return Text.translatable("easytier.status.forward_active");
    }

    public static Text statusForwardRetrying() {
        return Text.translatable("easytier.status.forward_retrying");
    }

    public static Text statusForwardSamePort() {
        return Text.translatable("easytier.status.forward_same_port");
    }

    public static Text statusNotRunningAutoStart() {
        return Text.translatable("easytier.status.not_running_autostart");
    }

    public static Text statusCoreMissing() {
        return Text.translatable("easytier.status.core_missing");
    }

    public static Text statusRunningDetail(String file, String ip) {
        return Text.translatable("easytier.status.running_detail", file, ip);
    }

    // ==================== 提示/消息 ====================
    public static Text msgAutoStartHint() {
        return Text.translatable("easytier.msg.autostart_hint");
    }

    public static Text msgAutoStartScreenHint() {
        return Text.translatable("easytier.msg.autostart_screen_hint");
    }

    public static Text msgNoConfigSaveFirst() {
        return Text.translatable("easytier.msg.no_config_save_first");
    }

    public static Text msgNoConfigShort() {
        return Text.translatable("easytier.msg.no_config_short");
    }

    public static Text msgSelectedAutoStart(String name) {
        return Text.translatable("easytier.msg.selected_autostart", name);
    }

    public static Text msgSettingsSaved() {
        return Text.translatable("easytier.msg.settings_saved");
    }

    public static Text msgAlreadyRunning(String file) {
        return Text.translatable("easytier.msg.already_running", file);
    }

    public static Text msgStartingTarget(String name) {
        return Text.translatable("easytier.msg.starting_target", name);
    }

    public static Text msgStarted(String name) {
        return Text.translatable("easytier.msg.started", name);
    }

    public static Text msgStartFailedDetail(String reason) {
        return Text.translatable("easytier.msg.start_failed_detail", reason);
    }

    public static Text msgStartFailedLog() {
        return Text.translatable("easytier.msg.start_failed_log");
    }

    public static Text msgNotRunning() {
        return Text.translatable("easytier.msg.not_running");
    }

    public static Text msgStopping() {
        return Text.translatable("easytier.msg.stopping");
    }

    public static Text msgStopFailedDetail(String reason) {
        return Text.translatable("easytier.msg.stop_failed_detail", reason);
    }

    public static Text msgStopped() {
        return Text.translatable("easytier.msg.stopped");
    }

    public static Text msgDownloadTitle() {
        return Text.translatable("easytier.msg.download_title");
    }

    public static Text msgDownloadBody() {
        return Text.translatable("easytier.msg.download_body");
    }

    public static Text msgForwardUnavailable() {
        return Text.translatable("easytier.msg.forward_unavailable");
    }

    public static Text msgConnectingTo(String target) {
        return Text.translatable("easytier.msg.connecting_to", target);
    }

    public static Text msgConnectingPreparing() {
        return Text.translatable("easytier.msg.connecting_preparing");
    }

    public static Text msgConnectingPreparingDetail() {
        return Text.translatable("easytier.msg.connecting_preparing_detail");
    }

    public static Text msgForwardReady(String target) {
        return Text.translatable("easytier.msg.forward_ready", target);
    }

    public static Text msgPrepareFailed(String reason) {
        return Text.translatable("easytier.msg.prepare_failed", reason);
    }

    public static Text msgRefresh() {
        return Text.translatable("easytier.msg.refresh");
    }

    public static Text msgRefreshing() {
        return Text.translatable("easytier.msg.refreshing");
    }

    public static Text msgBackToConfig() {
        return Text.translatable("easytier.msg.back_to_config");
    }

    // ==================== 通用 ====================
    /** 直接按语言键取文本（供少量零散文案使用）。 */
    public static Text tr(String key, Object... args) {
        return Text.translatable(key, args);
    }

    /** 解析成纯字符串（用于 drawTextWithShadow 等只接受 String 的绘制调用）。 */
    public static String trs(String key, Object... args) {
        return tr(key, args).getString();
    }

    /** 开关文字。 */
    public static Text toggle(boolean value) {
        return value ? toggleOn() : toggleOff();
    }

    /** 命令反馈文本。 */
    public static Text cmd(String key, Object... args) {
        return Text.translatable(key, args);
    }

    /** 命令反馈字符串（拼接场景）。 */
    public static String cmds(String key, Object... args) {
        return cmd(key, args).getString();
    }
}
