# EasyTier Go V1.0.5 发布文件

本目录包含 V1.0.5 的源码包与已编译模组，适用于 Minecraft 1.20.1。

## 文件说明

| 文件 | 说明 | 适用端 |
| --- | --- | --- |
| `easytier_go-forge-1.0.5.jar` | 已编译模组 | Forge 47.x |
| `easytier_go-forge-1.0.5-sources.jar` | Java 源码 jar（IDE 附加源码用） | Forge |
| `easytier_go-forge-1.0.5-source.zip` | 完整源码包（含 Gradle 构建文件） | Forge |
| `easytier-go-fabric-1.0.5.jar` | 已编译模组 | Fabric Loader ≥ 0.15.0 |
| `easytier-go-fabric-1.0.5-sources.jar` | Java 源码 jar（IDE 附加源码用） | Fabric |
| `easytier-go-fabric-1.0.5-source.zip` | 完整源码包（含 Gradle 构建文件） | Fabric |
| `SHA256SUMS.txt` | 以上文件的 SHA-256 校验和 | - |

> `sources.jar` 由 Gradle 的 `withSourcesJar()` 生成；`source.zip` 为本次发布提交对应的完整源码。

## 安装

### Forge

1. 安装 Minecraft 1.20.1 + Forge 47.x。
2. 将 `easytier_go-forge-1.0.5.jar` 放入 `.minecraft/mods/`。
3. 启动游戏。首次启动 EasyTier 时会提示并自动下载对应平台的 EasyTier CLI。

### Fabric

1. 安装 Minecraft 1.20.1 + Fabric Loader ≥ 0.15.0。
2. 将 Fabric API 和 `easytier-go-fabric-1.0.5.jar` 放入 `.minecraft/mods/`。
3. 启动游戏。

## 校验

```bash
sha256sum -c SHA256SUMS.txt
```

Windows PowerShell：

```powershell
Get-FileHash .\easytier_go-forge-1.0.5.jar -Algorithm SHA256
```

## V1.0.5 修复摘要

V1.0.5 重点修复无 TUN 模式下客户端无法主动访问虚拟 IP 的问题。模组现在会在连接匹配的服务器虚拟 IP 时，通过 EasyTier 端口转发把连接转换为 `127.0.0.1:<本地端口>`；开启“自动连接”后还会自动启动 EasyTier 并等待虚拟 IP 就绪。

同时修复了暂停菜单 EasyTier 按钮与其它按钮重叠、多人游戏右上角多余状态按钮、对局域网开放界面多按钮挤压等问题。详细说明见 [BUGFIX_AUDIT.md](BUGFIX_AUDIT.md)。
