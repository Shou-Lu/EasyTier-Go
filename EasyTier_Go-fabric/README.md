# Easytier Go - Minecraft 远程去中心化联机模组

基于 EasyTier CLI 的 Minecraft 1.20.1 Fabric 客户端模组，通过 GitHub 自动下载 EasyTier 二进制实现远程去中心化联机。玩家在"对局域网开放"界面中配置 EasyTier 网络，启动后获得虚拟 IP，其他玩家通过虚拟 IP + 端口直接连接，无需公网 IP 或手动端口映射。

> **V2.0.4 重点修复**：修复连接虚拟 IP 时“刚连上就断开 / 连接错误”的根因——端口转发在 EasyTier 刚启动、目标节点路由尚未建立时就被创建，目标不可达时 EasyTier 会静默回退为直连宿主网络并失败。现在连接前会依次等待 EasyTier 启动、本机虚拟 IP 分配、目标节点出现在 `peer` / `route` 中，再建立本地转发并做真实端到端探活（失败自动清理并重试最多 3 次），验证通过后才改写连接地址。同时“自动连接”改为独立配置页，并在进入多人联机页时自动启动所选 TOML 配置。详见 [V2.0.4 更新日志](#v204-更新日志)。

## 功能特性

- 游戏内一键配置 EasyTier 网络，无需手动操作命令行
- 首次启动自动从 GitHub 下载 EasyTier CLI（13个镜像加速），免安装
- 在"对局域网开放"界面直接注入 EasyTier 配置按钮
- 多配置管理：每个网络对应一个配置文件（如 `mc.toml`），不再使用版本号
- 进入多人联机页自动启动单一 TOML 配置（独立“EasyTier 自动连接”配置页，可开关、立即启动、刷新配置列表）
- 端口转发支持：策略 A（转发到虚拟端口）和策略 B（直连实际端口）
- 实时日志显示，同时写入日志文件
- 完整的 `/easytier` 服务端命令树
- 跨平台支持：Windows / Linux / macOS（x86_64 和 arm64）
- Android 平台主动检测并阻断，引导使用官方 Android 应用
- macOS Gatekeeper 提示、Linux TUN 权限检查、glibc 兼容性提示

## 环境要求

- Minecraft 1.20.1
- Fabric Loader >= 0.15.0
- Fabric API
- Java 17+
- 支持平台：
  - Windows 10/11 (x86_64 / arm64)
  - Linux glibc (x86_64 / aarch64)
  - macOS 12+ (x86_64 / aarch64)
- 不支持：Android、Windows 7、32 位 x86

## 构建方法

### 使用 Gradle Wrapper

```bash
# Windows
gradlew.bat build

# Linux / macOS
./gradlew build
```

构建产物位于 `build/libs/easytier-go-2.0.4.jar`，源码包为 `build/libs/easytier-go-2.0.4-sources.jar`

### 使用系统 Gradle

需要 Gradle 8.5+：

```bash
gradle build
```

## 安装方法

1. 将构建好的 `easytier-go-2.0.4.jar` 放入 Minecraft 的 `mods` 文件夹
2. 确保已安装 Fabric API
3. 将 EasyTier 二进制放入 `src/main/resources/easytier/` 对应平台目录后重新构建，或手动放置到 `config/easytier-go/bin/`
4. 启动游戏

### 二进制放置说明

模组 jar 内 `resources/easytier/` 按平台目录放置二进制：

```
resources/easytier/
├── windows-x86_64/   (easytier-core.exe, easytier-cli.exe, wintun.dll)
├── windows-arm64/    (easytier-core.exe, easytier-cli.exe, wintun.dll)
├── linux-x86_64/     (easytier-core, easytier-cli)
├── linux-aarch64/    (easytier-core, easytier-cli)
├── macos-x86_64/     (easytier-core, easytier-cli)
└── macos-aarch64/    (easytier-core, easytier-cli)
```

下载地址：https://github.com/EasyTier/EasyTier/releases

模组启动时自动将当前平台二进制解压到 `config/easytier-go/bin/`，Linux/macOS 自动设置可执行权限。

## 使用方法

### 客户端（单人游戏联机）

1. 进入单人世界
2. 按 `Esc` 打开菜单，点击"对局域网开放"
3. 在"创建局域网世界"按钮旁边点击 **EasyTier** 按钮
4. 填写配置：
   - **配置项**：选择已有配置或新建
   - **网络名称**（必填）：虚拟局域网名称，所有联机玩家必须相同
   - **中继服务器**（必填）：如 `public.easytier.cn:11010`
   - **网络密码**（选填）：虚拟局域网密码
   - **虚拟网卡名**（高级）：默认 `et_fabric`
5. 点击"启动"
6. 等待虚拟 IP 分配，将连接地址告诉朋友
   - 虚拟 IP 以 `easytier-cli peer` 输出中 `cost=Local` 的行为准，自动转换为标准 IPv4（不带 `/24` 掩码）
   - 该 IP 仅保存在内存中的全局变量里，不会写入 TOML 或其他数据文件
7. 朋友在"直接连接"中输入该地址即可加入
8. **加入方（2.0.4 起）**：不再需要按服务器设置“自动连接”开关。进入多人联机页时若 EasyTier 未运行，模组会自动启动“EasyTier 自动连接”配置页中选定的 TOML 配置（默认第一份）；连接虚拟 IP 时也会自动启动并建立 `127.0.0.1:<本地端口>` 转发。可在“添加服务器/编辑服务器”或“直接连接”界面点击“自动连接设置”按钮，打开独立配置页选择配置、开关自动启动/自动转发，或点击“立即启动”。首次使用仍需在配置界面手动启动一次并确认下载核心程序。

> 无 TUN 模式下 JVM 本身不能主动访问虚拟 IP，本地转发就是为解决这个问题而加入的。V2.0.4 起连接前会等待目标节点上线并验证转发可用，避免“刚连上就断开”。

### 端口转发策略

- **策略 A（推荐）**：启用端口转发，好友通过 `<虚拟IP>:<虚拟端口>` 连接
- **策略 B**：不转发，好友直接连接 `<虚拟IP>:<实际Minecraft端口>`

### 服务端命令

```
/easytier start <网络名称> <中继服务器> [密码]      # 启动 EasyTier
/easytier stop                                       # 停止 EasyTier
/easytier status                                     # 查看运行状态
/easytier peer                                       # 查看节点列表
/easytier node                                       # 查看本节点信息
/easytier route                                      # 查看路由表
/easytier portforward add <tcp|udp> <端口> <虚拟IP> <MC端口>
/easytier portforward remove <tcp|udp> <端口>
/easytier portforward list
/easytier config list                                # 列出所有配置
/easytier config use <网络名称>                      # 设置活动配置
/easytier config save                                # 保存当前配置
/easytier config delete <网络名称>                   # 删除配置
/easytier autostart on [网络名称]                    # 开启服务器世界自启动
/easytier autostart off                              # 关闭服务器世界自启动
/easytier autostart status                           # 查看自启动状态
/easytier reload                                     # 从 active.json 重启
```

兼容旧形式：`/easytier <网络名称> <中继服务器> [密码]`

### 服务端自动启动

在服务器控制台执行一次：

```text
/easytier autostart on mc
```

> **专用服务器（headless）**：没有图形界面，首次使用时核心会在**后台自动下载**（不阻塞服务器启动），下载完成后即自动拉起网络；如果下载期间服务器已启动，可用 `/easytier status` 查看进度，必要时再执行一次 `/easytier start <名称> <中继> [密码]`。

即可开启当前世界的 EasyTier 自启动，等价于自动写入：

```text
config/easytier-go/server.toml
config/easytier-go/server/<世界名>/active.json
```

之后服务器每次启动并加载该世界时，会自动使用 `configs/mc.toml` 启动 EasyTier。

关闭自启动：

```text
/easytier autostart off
```

查看当前状态：

```text
/easytier autostart status
```

### 公共中继服务器

点击配置界面中的"中继列表"按钮，或访问：
https://info.qtet.cn/uptime/easytier

## 配置文件

配置存储在 `config/easytier-go/` 目录：

```
config/easytier-go/
├── configs/           # TOML 配置文件（<名称>.toml，如 mc.toml）
├── bin/               # 解压后的 EasyTier 二进制
├── logs/              # 日志文件
├── active.json        # 活动配置记录
└── autostart.json     # 多人游戏自动启动配置（单一 TOML 配置与开关）
```

> 旧版按服务器保存的 `autoconnect.json` 只做一次性迁移：若其中存在已开启条目，其网络名称会成为新的全局自动启动配置，之后旧文件不再参与连接判断。

TOML 配置示例：

```toml
# easytier-go config
# network_name = my-mc-network
# generated    = 2026-10-17T10:05:00Z
instance_name = "my-mc-network"
instance_id = "a1b2c3d4e5f6"
dhcp = true
listeners = [
    "tcp://0.0.0.0:11010",
    "udp://0.0.0.0:11010",
    "wg://0.0.0.0:11011",
]

[network_identity]
network_name = "my-mc-network"
network_secret = "password"

[[peer]]
uri = "tcp://public.easytier.cn:11010"

[flags]
dev_name = "et_fabric"
```

## 项目结构

```
easytier-mc/
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
├── LICENSE
├── README.md
└── src/main/
    ├── java/com/easytier/fabric/lan/
    │   ├── EasyTierFabricLan.java        # 主入口
    │   ├── EasyTierFabricLanClient.java  # 客户端入口
    │   ├── EasyTierService.java          # 核心服务（整合所有组件）
    │   ├── platform/
    │   │   ├── Platform.java             # 平台枚举
    │   │   ├── Architecture.java         # 架构枚举
    │   │   └── PlatformDetector.java     # 平台探测与 Android 阻断
    │   ├── config/
    │   │   ├── ConfigManager.java        # 配置扫描/加载/保存/删除
    │   │   ├── TomlConfig.java           # TOML 配置模型
    │   │   ├── TomlGenerator.java        # TOML 生成器
    │   │   ├── TomlParser.java           # TOML 解析器
    │   │   └── FileSanitizer.java        # 文件名安全处理
    │   ├── binary/
    │   │   └── BinaryExtractor.java      # 二进制解压与权限设置
    │   ├── process/
    │   │   ├── EasyTierProcessManager.java  # 核心进程生命周期
    │   │   └── EasyTierCliRunner.java       # CLI 命令封装（含 waitForPeerIp）
    │   ├── client/
    │   │   ├── EasyTierConfigScreen.java    # 主配置界面
    │   │   ├── EasyTierAutoStartScreen.java # 自动连接独立配置页
    │   │   ├── AutoStartConfig.java         # 自动启动配置（autostart.json）
    │   │   ├── AutoStartManager.java        # 进入多人联机页自动启动
    │   │   ├── EasyTierTunnelManager.java   # 本地端口转发与端到端探活
    │   │   └── EasyTierConnectingScreen.java # 连接等待界面
    │   ├── command/
    │   │   └── EasyTierCommand.java      # /easytier 命令树
    │   ├── mixin/
    │   │   ├── OpenToLanScreenMixin.java # 按钮注入
    │   │   ├── AddServerScreenMixin.java
    │   │   ├── DirectConnectScreenMixin.java
    │   │   ├── ConnectScreenMixin.java
    │   │   └── ClientConnectionMixin.java
    │   └── util/
    │       └── LogManager.java           # 日志管理
    └── resources/
        ├── fabric.mod.json
        ├── easytier-go.mixins.json
        ├── assets/easytier-go/lang/
        │   ├── zh_cn.json
        │   └── en_us.json
        └── easytier/                     # 各平台二进制（需自行放入）
```

## 注意事项

1. 模组默认使用 `--no-tun` + `smoltcp` 用户态协议栈，不需要管理员/root 权限，也不依赖 `/dev/net/tun`
2. 只有在你自行改用 TUN 模式时，才需要 `/dev/net/tun` 和相应权限（如 `sudo setcap cap_net_admin+ep easytier-core`）
3. macOS 上首次运行可能被 Gatekeeper 拦截，执行 `xattr -d com.apple.quarantine easytier-core` 或在系统设置中放行
4. 所有联机玩家必须使用相同的网络名称和密码
5. 中继服务器仅用于节点发现和中继，数据传输优先 P2P 直连
6. 关闭游戏时模组会自动停止 EasyTier 进程
7. Android 不支持本模组，请使用 EasyTier 官方 Android 应用建立虚拟网络后直接连接虚拟 IP


### 界面调整（V2.0.4 修订）

- **自动启动触发点**：进入「多人游戏」界面时自动启动所选 TOML 配置（客户端 tick 检测 + 界面 init 双重触发，兼容整合包）。
- **多人游戏界面不再有任何 EasyTier 按钮**：服务器列表、添加/编辑服务器、直接连接界面均保持原版干净。
- **入口改为**：暂停菜单 →「选项...」→ 「完成 / Done」按钮正下方的「EasyTier 联机自动启动」按钮（标题界面的选项同样可用），点击打开自动连接配置页。
- 暂停菜单中的「EasyTier 联机配置」按钮保留，用于启动/停止、查看日志与编辑 TOML。
- 自动启动失败时日志会写明原因（已关闭 / 没有配置 / 核心未就绪 / 启动失败），可在游戏日志中搜索 `EasyTier` 或「自动启动」。

### 修复：IPv4 正则导致转发被静默跳过（V2.0.4 三次修订）

`IPV4_PATTERN` 过度转义（`\\\\d`）使 `isIpv4()` 恒为 false，连接虚拟 IP 前
`ensureForExistingNetwork()` 直接返回、不建转发也不打日志，表现为“无法连接到服务器”。

现已修正，并新增启动自检日志 `EasyTier 自检通过：虚拟 IP 识别正常`；
同时把“等待 EasyTier 就绪”前移到运行状态判断之前，进程刚启动时也会等待。

## V2.0.4 更新日志

### 修复：专用服务器世界自启动失效（V2.0.3 回归）

- **现象**：专用服务器上 `/easytier autostart on <名称>` 后重启，EasyTier 完全不启动，日志只有「核心程序尚未下载，跳过世界自启动」。
- **原因**：V2.0.3 为避免加载世界时联网下载而加了「核心未就绪就跳过」守卫；专用服务器没有图形界面，无法「先在配置界面手动启动一次」，于是永久跳过。
- **修复**：按服务器类型分流——**专用服务器允许后台自动下载并启动**（不阻塞服务器线程）；单机/局域网保持不静默下载。
- **同时修复**：`/easytier start` 首次使用会在服务器线程同步下载核心，可能触发原版专用服务器 `max-tick-time` 看门狗退出；现改为后台下载并提示稍后重试。

### 验证

新增纯 Java 数据链路测试，模拟「保存配置 → autostart on → 重启读取 → 启动」共 18 项检查全部通过（含世界名带中文/空格、关闭开关、缺文件安全跳过等）。

## V2.0.4 更新日志

### 稳定性修复（本版重点）

- **修复 Fabric 端世界加载卡死**：世界自启动此前在服务器主线程同步执行启动流程（含进程清理等待、固定 sleep，核心未下载时还会联网下载），会阻塞世界加载；现改为后台守护线程，并在核心未就绪时跳过自启动。
- **修复退出/关闭游戏卡死**：新增 `stopFast()`，退出时不再逐条走 `easytier-cli` 清理端口转发、不再等待 3 秒，避免与进行中的启动流程抢锁；退出耗时从「N×5 秒 + 3 秒」降到 ≤1 秒。
- 自动启动检查全流程加异常保护，异常只写日志，不影响世界加载。

### 防御性加固

- 控件树遍历加入身份集合去重 + 深度上限，杜绝异常容器导致 `StackOverflowError`。
- 全部界面注入逻辑加 `try/catch(Throwable)`，注入失败仅记录日志，绝不影响游戏启动与渲染。

## V2.0.4 更新日志

### 新增：完整语言包

- 新增 `assets/easytier-go/lang/zh_cn.json`（Forge 为 `assets/easytier_go/lang/`）与 `en_us.json`，共 170 个翻译键。
- 全部界面文本（配置页、自动连接页、状态页、连接等待页、按钮、开关、提示）以及 `/easytier` 命令反馈、`/easytier` 用法说明，都改为通过翻译键加载，不再硬编码中英文；跟随游戏语言切换，不会出现“半中半英”。
- 日志文件仍保留中文，便于排查（日志不属于界面语言）。

### 修复：界面按钮错位（软绑定）

- **原因**：旧实现靠比较按钮**显示文本**（如“保存并退回”/“Save and Quit”）来找锚点。多人游戏里该按钮叫“断开连接”，换语言或整合包改文本后匹配失败，退回固定坐标，于是压在“断开连接”按钮上（截图中的重叠）。
- **修复**：改为两级软绑定，与语言无关：
  1. 优先按**原版翻译键**定位锚点（`menu.disconnect` / `menu.returnToMenu` / `lanServer.start` / `addServer.resourcePack` / `addServer.add` / `selectServer.select`）；
  2. 找不到时按**几何结构**兜底（屏幕最靠下的整行按钮、最靠下的输入框）。
- 定位到锚点后新增 `EasyTierGuiLayout`：优先放在锚点正下方，再做**重叠检测**逐行扫描（向下→向上→全屏从下往上逐像素），保证不覆盖任何已有控件；并有“绝不覆盖锚点”的最后一道保险。
- 极端情况（整合包按钮铺满整屏、找不到任何空行）退化为**角落紧凑按钮**（右下→右上→左下→左上），鼠标悬停显示完整名称，同样保证不重叠、在屏幕内。
- 五个注入点全部改为同一套逻辑：暂停菜单、对局域网开放、添加/编辑服务器、直接连接。

## V2.0.4 更新日志

### 修复：连接虚拟 IP 后立刻断开（严重）

- **问题现象**：好友已启动 EasyTier 后，输入虚拟 IP 连接表现为“连接错误 / 刚连上就断开”，而不是连接超时；目标刚上线时必现，稍后重试偶尔成功。
- **根本原因**：旧逻辑在 EasyTier 刚启动、目标节点的路由尚未建立时就创建端口转发。EasyTier 2.x 的端口转发在目标不可达时会静默回退为直连宿主网络并失败，本地转发端口虽然能接受连接，但数据到不了目标节点，Minecraft 连上后立即被关闭。
- **修复方式**：
  - 连接前依次等待：EasyTier 进程启动 → 本机虚拟 IP 分配（最多 20 秒）→ 目标虚拟 IP 出现在 `easytier-cli peer` 或 `easytier-cli route` 中（最多 20 秒）；
  - 建立 `127.0.0.1:<本地端口> -> <目标虚拟IP>:<端口>` 转发后做真实端到端探活：读到数据或读超时视为成功，读到 EOF / 被关闭视为失败，失败会清理转发并重试最多 3 次；
  - 只有验证通过才把 Minecraft 实际连接地址改写为 `127.0.0.1:<本地端口>`，失败时等待界面显示明确原因；
  - 新增 `EasyTierCliRunner.waitForPeerIp`、`EasyTierTunnelManager.reset()`；服务器列表 ping 在 EasyTier 已运行时也会建立并探活本地转发。

### 变更：“自动连接”改为独立配置页

- 移除按服务器地址保存的“自动连接”开关，不再需要给每个服务器单独设置。
- “添加服务器/编辑服务器”“直接连接”界面原来放开关的位置改为“自动连接设置”按钮，统一打开 `EasyTierAutoStartScreen`。
- 配置页可选择自动启动的单一 TOML 配置（默认第一份），并设置：进入多人游戏时自动启动、连接虚拟 IP 时自动转发、房主为好友建立虚拟端口转发、好友连接虚拟端口（默认 25565）；配置保存在 `config/easytier-go/autostart.json`。

### 新增：进入多人联机页自动启动

- 客户端 tick 检测切换到多人游戏主界面，若 EasyTier 未运行则自动启动所选配置；启动后刷新 peer 缓存，停留在多人界面时每 2 秒刷新一次。
- 启动方式改为直接使用用户保存的 TOML 配置（`easytier-core -c <toml>`），不再用界面字段重建配置。
- 没有配置时在日志提示先保存一份配置；核心程序尚未下载时不会静默下载，会提示先在配置界面手动启动一次确认下载。

### 修复：房主侧端口转发

- 虚拟端口与 MC 实际端口相同、或关闭端口转发时，不再添加多余规则，界面显示直连地址 `虚拟IP:MC实际端口`。
- 清理旧规则时只清理 `0.0.0.0` 的同端口规则，不再误删其它 `127.0.0.1` 转发规则。
- “转发地址”显示“已生效 / 直连模式 / 等待对局域网开放 / 未生效正在自动重试”。

### 其他

- 旧版 `autoconnect.json` 会一次性迁移：已开启条目的网络名称会成为新的全局自动启动配置，旧文件不再参与连接判断。
- V1.0.6 的内置服务器端口轮询、服务器列表 ping 转发与界面修复全部保留。
- 版本号统一升级为 `2.0.4`。

## V1.0.6 更新日志

### 修复：内置服务器/局域网世界连接失败（严重）

- **问题现象**：连接外部/独立服务器正常，但连接单人世界“对局域网开放”的内置服务器失败；服务器列表一直显示“无法连接至服务器”。
- **根本原因**：
  - 内置服务器端口只有在点击“对局域网开放”之后才会出现，而旧逻辑只在 EasyTier 启动瞬间检查一次 MC 端口，此时端口为 0，自动端口转发被跳过，之后不会重试；
  - 服务器列表 ping 走 `ClientConnection.connect` / `Connection.connectToServer`，不经过 `ConnectScreen`，所以 ping 不会建立本地转发。
- **修复方式**：
  - 客户端每 2 秒检查集成服务器端口，端口出现后自动补建端口转发，端口变化时自动更新；
  - 配置界面“转发地址”实时显示“已生效 / 等待对局域网开放 / 正在自动重试”；
  - 新增底层连接 Mixin，服务器列表 ping 也通过 EasyTier 本地转发访问虚拟 IP；
  - 底层 Mixin 只使用已运行的 EasyTier 网络，不会让 ping 触发意外启动。

### 其他

- V1.0.5 的客户端虚拟 IP 转发、自动连接和界面修复全部保留。
- 版本号统一升级为 `1.0.6`。

## V1.0.5 更新日志

### 修复：已创建的虚拟 IP 服务器无法连接（严重）

- **问题现象**：启动 EasyTier 并加入异地/本地网络后，好友在"直接连接"或服务器列表中输入显示的虚拟 IP，仍然连接不上。
- **根本原因**：模组固定使用 `--no-tun --use-smoltcp`。无 TUN 模式下宿主机的 Java/Minecraft 进程没有虚拟网卡，无法主动访问 `10.x.x.x` 虚拟 IP；这不是 Java 虚拟机做了 IP 隔离，而是 EasyTier 官方文档明确说明的 no-tun 限制。
- **修复方式**：
  - 新增客户端连接桥 `EasyTierTunnelManager`：连接前判断目标是否属于当前 EasyTier 网络；
  - 通过 `easytier-cli port-forward add tcp 127.0.0.1:<随机端口> <虚拟IP>:<游戏端口>` 建立本地转发；
  - 把 Minecraft 实际连接地址改写为 `127.0.0.1:<随机端口>`，不再依赖系统路由；
  - 若 EasyTier 尚未启动，自动使用"自动连接"配置或最近使用/保存的配置启动，并等待虚拟 IP 分配；
  - 新增等待界面，启动/转发失败时显示具体原因，可取消返回。

### 修复：多按钮界面重叠/卡模

- "对局域网开放"界面的 EasyTier 按钮改为单独一行，放在"创建局域网世界/取消"按钮上方，不再强行重排三个按钮。
- "添加服务器/编辑服务器"和"直接连接"界面的 EasyTier 行只在输入框与底部按钮之间的空隙内布局，不再无脑下移底部按钮，避免窄窗口下按钮跑出屏幕或互相覆盖。
- 配置界面底部两行按钮不再设置过大的最小宽度，窄窗口下不会超出屏幕。
- 单人游戏暂停菜单的 EasyTier 配置按钮改为紧贴"保存并退出/退出游戏"按钮下方，作为其附属入口。
- 移除多人游戏界面右上角多余的 EasyTier 状态按钮。

### 自动连接

- "自动连接"开关现在会保存最近使用/保存的 EasyTier 网络配置（网络名称、中继、密码、网卡名），连接对应服务器时自动启动 EasyTier 并建立本地转发。
- 首次使用仍需在 EasyTier 配置界面手动启动一次并同意下载核心程序，避免静默下载。

### 其他

- 版本号统一升级为 `1.0.5`，构建产物与源码包见仓库根目录 `V1.0.5/`。

## V1.0.4 更新日志

### 修复：配置界面无法输入字母/中文（严重）

- **问题现象**：配置界面的"网络名称"等输入框只能输入数字，字母、中文等字符完全无法录入。
- **根本原因**：`PlaceholderTextFieldWidget` 重写了 `write(String)` 并对所有文本无条件执行 `replaceAll("[^0-9]", "")`，因此所有使用该组件的字段（网络名称、中继服务器、网络密码、网卡名、虚拟端口）都变成了纯数字输入框。
- **修复方式**：
  - 删除 `write` 中的全局过滤；
  - 新增显式开关 `setNumericOnly(boolean)`，内部用 `setTextPredicate` 实现；
  - 仅"虚拟端口"字段调用 `setNumericOnly(true)`，其余字段默认接受任意字符。
- **验证**：网络名称、中继服务器、网络密码、网卡名可输入字母、数字、中文及常见符号；虚拟端口仍只接受 0-9。

### 其他

- 版本号统一升级为 `1.0.4`，构建产物与源码包见仓库根目录 `V1.0.4/`。

## 致谢

- [EasyTier](https://easytier.cn) - 去中心化异地组网方案
- [Fabric](https://fabricmc.net) - Mod 加载器
