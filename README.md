# Easytier Go - Minecraft 远程去中心化联机模组

基于 [EasyTier](https://easytier.cn) CLI 的 Minecraft 1.20.1 联机模组，提供 **Fabric** 和 **Forge** 两个版本。玩家在“对局域网开放”界面中配置 EasyTier 网络，启动后获得虚拟 IP，其他玩家通过虚拟 IP + 端口直接连接，无需公网 IP 或手动端口映射。

- Fabric 端：`EasyTier_Go-fabric/`
- Forge 端：`EasyTier_Go-forge/`
- 下载与发布：<https://github.com/Shou-Lu/EasyTier-Go/releases>
- 仓库地址：<https://github.com/Shou-Lu/EasyTier-Go>

## 当前版本：V1.0.5

> **V1.0.5 重点修复**：无 TUN 模式下 JVM 无法主动访问虚拟 IP，导致好友连接已显示的服务器虚拟 IP 失败。现在客户端会自动建立 `127.0.0.1:<本地端口> -> <虚拟IP>:<游戏端口>` 本地转发，并在需要时自动启动 EasyTier。同时修复了暂停菜单按钮重叠、多人游戏右上角多余状态按钮等界面问题。

### 虚拟 IP 连接失败

- **现象**：启动 EasyTier 并加入异地/本地网络后，好友输入界面显示的虚拟 IP 仍然连接不上。
- **根本原因**：模组固定使用 `--no-tun --use-smoltcp`。EasyTier 官方文档明确说明，无 TUN 模式下本机进程不能主动访问虚拟网，只能通过端口转发或 SOCKS5 主动发起访问。这不是 JVM 的 IP 隔离。
- **修复方式**：
  - 新增客户端隧道管理器，通过 `easytier-cli port-forward add tcp 127.0.0.1:<随机端口> <虚拟IP>:<游戏端口>` 建立转发；
  - 在 `ConnectScreen` 发起连接前把目标地址改写为 `127.0.0.1:<随机端口>`；
  - 支持“自动连接”：连接对应服务器时自动启动 EasyTier、等待虚拟 IP 并建立转发；
  - 新增等待界面，启动或转发失败时显示具体原因。

### 界面修复

- 单人游戏暂停菜单的 EasyTier 配置按钮固定在“保存并退回到标题屏幕”正下方，并兼容整合包 UI 模组对暂停菜单的重排。
- 移除多人游戏界面右上角多余的 EasyTier 状态按钮。
- “对局域网开放”界面的 EasyTier 按钮改为独立一行，避免多按钮互相覆盖。
- “添加服务器 / 直接连接”界面的 EasyTier 行只在输入框与底部按钮之间布局，窄窗口下不会把按钮挤出屏幕。
- 配置界面底部按钮在窄窗口下不再超出屏幕。

### 仓库与元数据

- 模组内源码、GitHub、问题追踪链接统一改为 <https://github.com/Shou-Lu/EasyTier-Go>。
- 版本号统一升级为 `1.0.5`。

## 功能特性

- 游戏内一键配置 EasyTier 网络，无需手动操作命令行
- 首次启动自动从 GitHub 下载 EasyTier CLI（多镜像加速，最后回退原链接），并进行 SHA256 校验
- 在“对局域网开放”、暂停菜单、添加服务器、直接连接界面注入 EasyTier 入口
- 多配置管理：每个网络对应一个独立的 TOML 配置文件
- 端口转发：策略 A（转发到虚拟端口）与策略 B（直连实际端口）
- 实时日志显示，同时写入日志文件
- 完整的 `/easytier` 服务端命令树，含服务器世界自启动
- 跨平台支持：Windows / Linux / macOS（x86_64 和 arm64）
- Android 平台主动检测并阻断，引导使用 EasyTier 官方 Android 应用

## 下载

编译产物和源码包统一放在 [GitHub Releases](https://github.com/Shou-Lu/EasyTier-Go/releases)，仓库只保留源码，便于直接克隆和编译。

| 文件 | 说明 |
| --- | --- |
| `easytier_go-forge-1.0.5.jar` | Forge 1.20.1 模组 |
| `easytier_go-forge-1.0.5-sources.jar` | Forge 源码 jar |
| `easytier_go-forge-1.0.5-source.zip` | Forge 完整源码包 |
| `easytier-go-fabric-1.0.5.jar` | Fabric 1.20.1 模组 |
| `easytier-go-fabric-1.0.5-sources.jar` | Fabric 源码 jar |
| `easytier-go-fabric-1.0.5-source.zip` | Fabric 完整源码包 |
| `SHA256SUMS.txt` | 上述文件的 SHA-256 校验和 |

安装：将对应 jar 放入 Minecraft `mods` 文件夹（Fabric 端还需安装 Fabric API），启动游戏即可。

## 环境要求

- Minecraft 1.20.1
- Java 17+
- Fabric Loader ≥ 0.15.0 + Fabric API（Fabric 端）
- Forge 47.x（Forge 端，构建使用 47.3.0）
- 支持平台：Windows 10/11、Linux glibc、macOS 12+（x86_64 / arm64）
- 不支持：Android、Windows 7、32 位 x86

## 构建方法

```bat
:: Fabric
cd EasyTier_Go-fabric
gradlew.bat build

:: Forge
cd ..\EasyTier_Go-forge
gradlew.bat build
```

Linux / macOS 请把 `gradlew.bat` 换成 `./gradlew`。构建需要 Java 17（或由 Gradle toolchain 自动选择），产物位于各模组 `build/libs/`。

## 使用方法

1. 进入单人世界，按 `Esc` 打开菜单。
2. Fabric 端点击“对局域网开放”旁的 **EasyTier** 按钮；Forge 端点击暂停菜单的“EasyTier 联机配置”。
3. 填写网络名称、中继服务器（如 `public.easytier.cn:11010`）、网络密码（可选）。
4. 点击“启动”，等待虚拟 IP 分配。
5. 好友在“直接连接”中输入界面显示的连接地址即可加入。

> V1.0.5 起，建议好友在“添加服务器 / 直接连接”界面把“自动连接”设为开。连接虚拟 IP 时模组会自动启动 EasyTier 并建立本地转发。

所有联机玩家必须使用相同的网络名称和密码。各端详细用法、配置目录与 `/easytier` 命令见模组 README：

- [Fabric 使用说明](EasyTier_Go-fabric/README.md)
- [Forge 使用说明](EasyTier_Go-forge/README.md)

## 注意事项

1. 模组默认使用 `--no-tun` + smoltcp 用户态协议栈，通常不需要管理员/root 权限。
2. 无 TUN 模式下，本机主动访问虚拟 IP 依赖端口转发；V1.0.5 已自动处理客户端连接。
3. 自行改用 TUN 模式时，Linux 需确保 `/dev/net/tun` 可用，必要时执行 `sudo setcap cap_net_admin+ep easytier-core`。
4. macOS 首次运行可能被 Gatekeeper 拦截，执行 `xattr -d com.apple.quarantine easytier-core` 或在系统设置中放行。
5. 中继服务器仅用于节点发现和中继，数据传输优先 P2P 直连。
6. 关闭游戏时模组会自动停止 EasyTier 进程。

## 致谢

- [EasyTier](https://easytier.cn) - 去中心化异地组网方案
- [Fabric](https://fabricmc.net) / [Forge](https://files.minecraftforge.net) - Mod 加载器

## 许可证

MIT，见 [LICENSE](LICENSE)。
