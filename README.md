# Easytier Go - Minecraft 远程去中心化联机模组

基于 [EasyTier](https://easytier.cn) CLI 的 Minecraft 1.20.1 联机模组，提供 **Fabric** 和 **Forge** 两个版本。玩家在“对局域网开放”界面中配置 EasyTier 网络，启动后获得虚拟 IP，其他玩家通过虚拟 IP + 端口直接连接，无需公网 IP 或手动端口映射。

- Fabric 端：`EasyTier_Go-fabric/`
- Forge 端：`EasyTier_Go-forge/`
- 下载与发布：<https://github.com/Shou-Lu/EasyTier-Go/releases>
- 仓库地址：<https://github.com/Shou-Lu/EasyTier-Go>

## 当前版本：V2.0.4

> **V2.0.4 重点修复**：修复**专用服务器世界自启动失效**（V2.0.3 的「核心未就绪就跳过」对没有图形界面的服务端不成立，导致首次使用永远不启动）——专用服务器现在会在后台自动下载核心并启动，单机/局域网仍不静默下载；同时修复 `/easytier start` 首次使用时在服务器线程同步下载核心、可能触发原版专用服务器 `max-tick-time` 看门狗退出的问题，改为后台下载并提示稍后重试。服务端自启动数据链路（server.toml + 世界 active.json + configs/mc.toml 读写）已用 18 项纯 Java 测试验证通过。V2.0.3 的退出卡死修复与防崩加固、V2.0.2 语言包与按钮软绑定、V2.0.1 连接修复全部保留。

### 连接虚拟 IP 失败的根因修复（严重）

- **现象**：朋友已启动 EasyTier 后，输入虚拟 IP 连接表现为“连接错误 / 刚连上就断开”，而不是超时；目标刚上线时必现，稍后重试偶尔成功。
- **根本原因**：旧逻辑在 EasyTier 刚启动、目标节点路由还没建立时就建立端口转发。EasyTier 2.x 的端口转发在目标不可达时会静默回退为直连宿主网络并失败，本地转发端口虽然能接受连接，但数据到不了 MC，连上后立即被关闭。
- **修复方式**：
  1. 等待 EasyTier 进程启动；
  2. 等待本机虚拟 IP 分配（最多 20 秒）；
  3. 等待目标虚拟 IP 出现在 `easytier-cli peer` 或 `easytier-cli route` 中（最多 20 秒），避免目标未上线时静默失败；
  4. 建立 `127.0.0.1:<本地端口> -> <目标虚拟IP>:<端口>` 转发并做端到端探活（读到数据=成功，读超时=对端在等待 MC 握手=成功，读到 EOF/被关闭=失败），失败会清理转发并重试最多 3 次；
  5. 只有验证通过，才把 Minecraft 实际连接地址改写为 `127.0.0.1:<本地端口>`。
- 失败时等待界面会显示明确原因（如“目标不在当前 EasyTier 网络中或尚未上线，请确认好友已启动 EasyTier 且网络名称/密码一致”），不再直接失败。
- 服务器列表 ping 也在 EasyTier 已运行时建立并探活本地转发，`10.x` 虚拟 IP 无需等待 peer 缓存。

### 新增完整语言包

- 新增 `zh_cn.json` / `en_us.json` 语言文件（共 170 个键），界面文本与 `/easytier` 命令反馈全部走翻译键，跟随游戏语言切换，不再硬编码中英混杂。

### 修复界面按钮错位（软绑定）

- 旧实现靠比较按钮显示文本定位锚点，多人游戏里“保存并退出”变成“断开连接”后匹配失败，按钮压在“断开连接”上。
- 现在优先按**原版翻译键**定位，再按几何结构兜底，并通过重叠检测逐行扫描空位；整屏被占满时退化为角落紧凑按钮，保证永不重叠、始终在屏幕内。

### 自动连接改为独立配置页

- 移除按服务器地址保存的“自动连接”开关，不再需要给每个服务器单独开关。
- “添加服务器/编辑服务器”“直接连接”界面改为“自动连接设置”按钮，打开同一独立配置页 `EasyTierAutoStartScreen`。
- 配置页可选择“自动启动的单一配置”（默认第一份），并设置：进入多人游戏时自动启动、连接虚拟 IP 时自动转发、房主为好友建立虚拟端口转发、好友连接虚拟端口（默认 25565）；配置保存在 `config/easytier-go/autostart.json`。

### 进入多人联机页自动启动

- 切换到多人游戏主界面时，若 EasyTier 未运行，自动使用所选配置（未选择时用配置列表第一份，即默认配置）启动。
- 启动后自动刷新 peer 缓存；停留在多人界面时每 2 秒刷新一次，方便服务器列表 ping 立即走转发。
- 没有配置时会在日志提示先保存一份配置；核心程序尚未下载时不会静默下载，会提示先在配置界面手动启动一次确认下载。
- 启动方式改为直接使用用户保存的 TOML 配置（`easytier-core -c <toml>`），不再用界面字段重建配置。

### 房主侧端口转发

- 开“对局域网开放”后仍会自动补建 `0.0.0.0:虚拟端口 -> 本机虚拟IP:MC实际端口` 的转发。
- 虚拟端口与 MC 实际端口相同、或关闭端口转发时不再添加多余规则，界面显示直连地址 `虚拟IP:MC实际端口`。
- 清理旧规则时只清理 `0.0.0.0` 的同端口规则，不再误删其它 `127.0.0.1` 转发规则。
- 配置界面“转发地址”显示“已生效 / 直连模式 / 等待对局域网开放 / 未生效正在自动重试”。

### V1.0.6 修复内容（保留）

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
- 版本号统一升级为 `2.0.4`。

### V2.0.4 二次修订：Forge 端真正的连接故障

真机端到端验证（MCAC 整合包 + 真实服务器）确认：EasyTier 网络与端口转发链路完全正常——
手动建立 `127.0.0.1:25566 -> 10.126.126.1:25565` 转发后，能直接收到服务器真实状态响应。

问题在于 **Forge 生产环境从未加载本模组的 mixin 配置**：此前只声明了 `MANIFEST.MF` 的
`MixinConfigs`（Fabric 约定），而 Forge 1.20.1 必须在 `mods.toml` 中使用 `[[mixins]]`。
配置未注册 → mixin 静默不生效 → `Connection.connectToServer` / `ConnectScreen.startConnecting`
的虚拟 IP 拦截从未执行 → 客户端直接连 `10.x.x.x` → “无法连接至服务器”。

修复后日志会各出现一次确认行：

```text
EasyTier mixin 已生效：Connection.connectToServer 拦截可用
EasyTier mixin 已生效：ConnectScreen.startConnecting 拦截可用
```

同时：自动启动完成且仍停留在多人游戏列表时，会自动重开列表重新 ping，避免列表停留在
“进入界面时 EasyTier 尚未就绪”的失败状态。

### V2.0.4 三次修订：IPv4 正则（最终根因）

`IPV4_PATTERN` 曾被写成四重反斜杠，Java 编译出的正则变成字面量 `\d`，导致
`isIpv4()` 对任何地址都返回 false —— `ensureForExistingNetwork()` 在第一行就返回 null，
既不建转发也不写日志，游戏永远直连 `10.x.x.x` 而失败。

修复后启动日志会打印 `EasyTier 自检通过：虚拟 IP 识别正常`；若再次被改坏，
会直接打印 `EasyTier 自检失败：虚拟 IP 识别异常，虚拟 IP 转发将不可用！`。
该正则已用 12 项用例（含应匹配 / 应拒绝 / 虚拟网段）验证。

## 功能特性

- 游戏内一键配置 EasyTier 网络，无需手动操作命令行
- 首次启动自动从 GitHub 下载 EasyTier CLI（多镜像加速，最后回退原链接），并进行 SHA256 校验
- 在“对局域网开放”与暂停菜单注入 EasyTier 入口；自动启动配置入口位于「选项 → EasyTier 联机自动启动」
- 多配置管理：每个网络对应一个独立的 TOML 配置文件
- 进入多人联机页自动启动单一 TOML 配置（可在独立“EasyTier 自动连接”配置页选择、开关与立即启动）
- 端口转发：策略 A（转发到虚拟端口）与策略 B（直连实际端口）
- 实时日志显示，同时写入日志文件
- 完整的 `/easytier` 服务端命令树，含服务器世界自启动
- 跨平台支持：Windows / Linux / macOS（x86_64 和 arm64）
- Android 平台主动检测并阻断，引导使用 EasyTier 官方 Android 应用

## 下载

编译产物和源码包统一放在 [GitHub Releases](https://github.com/Shou-Lu/EasyTier-Go/releases)，仓库只保留源码，便于直接克隆和编译。

| 文件 | 说明 |
| --- | --- |
| `easytier_go-forge-2.0.4.jar` | Forge 1.20.1 模组 |
| `easytier_go-forge-2.0.4-sources.jar` | Forge 源码 jar |
| `easytier_go-forge-2.0.4-source.zip` | Forge 完整源码包 |
| `easytier-go-fabric-2.0.4.jar` | Fabric 1.20.1 模组 |
| `easytier-go-fabric-2.0.4-sources.jar` | Fabric 源码 jar |
| `easytier-go-fabric-2.0.4-source.zip` | Fabric 完整源码包 |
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

Linux / macOS 请把 `gradlew.bat` 换成 `./gradlew`。构建需要 Java 17（或由 Gradle toolchain 自动选择），产物位于各模组 `build/libs/`：

- Fabric：`build/libs/easytier-go-2.0.4.jar`、`build/libs/easytier-go-2.0.4-sources.jar`
- Forge：`build/libs/easytier_go-2.0.4.jar`、`build/libs/easytier_go-2.0.4-sources.jar`

## 使用方法

1. 进入单人世界，按 `Esc` 打开菜单。
2. Fabric 端点击“对局域网开放”旁的 **EasyTier** 按钮；Forge 端点击暂停菜单的“EasyTier 联机配置”。
3. 填写网络名称、中继服务器（如 `public.easytier.cn:11010`）、网络密码（可选）。
4. 点击“启动”，等待虚拟 IP 分配。
5. 好友在“直接连接”中输入界面显示的连接地址即可加入。
6. 好友进入多人联机页时，若 EasyTier 未运行会自动启动所选配置；也可点击“EasyTier 自动连接”打开独立配置页，选择 TOML 配置、开关自动启动/自动转发，或点击“立即启动”。

> V2.0.4 起，“自动连接”不再是按服务器保存的开关：进入多人游戏界面时模组会自动启动“EasyTier 自动连接”配置页中选定的 TOML 配置（未选择时使用配置列表第一份），连接虚拟 IP 时自动建立本地转发。首次使用仍需在配置界面手动启动一次并确认下载 EasyTier 核心程序，避免静默下载。

所有联机玩家必须使用相同的网络名称和密码。各端详细用法、配置目录与 `/easytier` 命令见模组 README：

- [Fabric 使用说明](EasyTier_Go-fabric/README.md)
- [Forge 使用说明](EasyTier_Go-forge/README.md)

## 注意事项

1. 模组默认使用 `--no-tun` + smoltcp 用户态协议栈，通常不需要管理员/root 权限。
2. 无 TUN 模式下，本机主动访问虚拟 IP 依赖端口转发；V1.0.5 起客户端连接已自动建立转发，V2.0.4 起连接前还会等待目标上线并验证转发可用。
3. 自行改用 TUN 模式时，Linux 需确保 `/dev/net/tun` 可用，必要时执行 `sudo setcap cap_net_admin+ep easytier-core`。
4. macOS 首次运行可能被 Gatekeeper 拦截，执行 `xattr -d com.apple.quarantine easytier-core` 或在系统设置中放行。
5. 中继服务器仅用于节点发现和中继，数据传输优先 P2P 直连。
6. 关闭游戏时模组会自动停止 EasyTier 进程。

## 崩溃排查

若安装本模组后游戏崩溃，请先看崩溃报告末尾的 `Suspected Mods` 与堆栈中是否出现 `com.easytier`：

- 堆栈里**没有** `com.easytier` → 与本模组无关，按报告列出的可疑模组排查。
- 常见误判：`Starlight（星光）` + `Create（机械动力）` 同时安装时，渲染机械装置会抛 `IllegalStateException`（`BlockStarLightEngine.initNibble` ← `VirtualRenderWorld.runLightEngine`），这是两者的兼容性问题，移除/更新 Starlight 或 Create 即可。
- 本模组所有界面注入与自动启动均已加异常保护，注入失败只会在日志里留下一条 `EasyTier 界面注入失败（已忽略）` 警告，不会导致游戏崩溃。

## 致谢

- [EasyTier](https://easytier.cn) - 去中心化异地组网方案
- [Fabric](https://fabricmc.net) / [Forge](https://files.minecraftforge.net) - Mod 加载器

## 许可证

MIT，见 [LICENSE](LICENSE)。
