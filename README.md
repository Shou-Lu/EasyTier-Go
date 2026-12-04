# Easytier Go - Minecraft 远程去中心化联机模组

基于 [EasyTier](https://easytier.cn) CLI 的 Minecraft 1.20.1 联机模组，提供 **Fabric** 和 **Forge** 两个版本。玩家在“对局域网开放”界面中配置 EasyTier 网络，启动后获得虚拟 IP，其他玩家通过虚拟 IP + 端口直接连接，无需公网 IP 或手动端口映射。

- Fabric 端：`EasyTier_Go-fabric/`
- Forge 端：`EasyTier_Go-forge/`
- 下载与发布：<https://github.com/Shou-Lu/EasyTier-Go/releases>
- 仓库地址：<https://github.com/Shou-Lu/EasyTier-Go>

## 当前版本：V1.0.6

> **V1.0.6 重点修复**：修复单人世界“对局域网开放”的内置服务器连接失败。内置服务器端口只会在开放局域网后出现，现在客户端会每 2 秒检查并自动补建端口转发；服务器列表 ping 也通过 EasyTier 本地转发访问虚拟 IP。V1.0.5 的 no-tun 客户端转发、自动连接和界面修复全部保留。

### 内置服务器连接失败

- **现象**：连接外部/独立服务器正常，但连接单人世界“对局域网开放”的内置服务器失败；服务器列表一直显示“无法连接至服务器”。
- **根本原因**：
  - 内置服务器端口只有在点击“对局域网开放”之后才会出现，旧逻辑只在 EasyTier 启动瞬间检查一次，端口为 0 时直接跳过，之后不会重试；
  - 服务器列表 ping 不经过 `ConnectScreen`，旧逻辑不会为 ping 建立本地转发。
- **修复方式**：
  - 客户端每 2 秒检查集成服务器端口，端口出现或变化时自动更新端口转发；
  - 配置界面“转发地址”显示“已生效 / 等待对局域网开放 / 正在自动重试”；
  - 新增底层连接 Mixin，服务器列表 ping 也通过 EasyTier 本地转发访问虚拟 IP。

### V1.0.5 修复内容（保留）

- 无 TUN 模式下客户端无法主动访问虚拟 IP：连接前自动建立 `127.0.0.1:<本地端口> -> <虚拟IP>:<游戏端口>` 转发。
- “自动连接”支持自动启动 EasyTier、等待虚拟 IP。
- 暂停菜单按钮、局域网开放界面、添加服务器界面等 UI 重叠问题修复。
- 移除多人游戏右上角多余的 EasyTier 状态按钮。

### 仓库与元数据

- 模组内源码、GitHub、问题追踪链接统一为 <https://github.com/Shou-Lu/EasyTier-Go>。
- 版本号统一升级为 `1.0.6`。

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
| `easytier_go-forge-1.0.6.jar` | Forge 1.20.1 模组 |
| `easytier_go-forge-1.0.6-sources.jar` | Forge 源码 jar |
| `easytier_go-forge-1.0.6-source.zip` | Forge 完整源码包 |
| `easytier-go-fabric-1.0.6.jar` | Fabric 1.20.1 模组 |
| `easytier-go-fabric-1.0.6-sources.jar` | Fabric 源码 jar |
| `easytier-go-fabric-1.0.6-source.zip` | Fabric 完整源码包 |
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
