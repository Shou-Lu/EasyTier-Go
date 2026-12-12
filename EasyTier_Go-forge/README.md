# EasyTier Go (Forge)

基于 EasyTier CLI 的 Minecraft 1.20.1 Forge 客户端/服务端模组，通过 GitHub 自动下载 EasyTier 二进制实现远程去中心化联机。玩家在"对局域网开放"界面中配置 EasyTier 网络，启动后获得虚拟 IP，其他玩家通过虚拟 IP + 端口直接连接，无需公网 IP 或手动端口映射。

本版本（2.0.3）同步自 Fabric 端 2.0.3 源码，并保留 Forge 平台适配。

> **V2.0.3 重点修复**：修复连接虚拟 IP 时“刚连上就断开 / 连接错误”的根因——端口转发在 EasyTier 刚启动、目标节点路由尚未建立时就被创建，目标不可达时 EasyTier 会静默回退为直连宿主网络并失败。现在连接前会依次等待 EasyTier 启动、本机虚拟 IP 分配、目标节点出现在 `peer` / `route` 中，再建立本地转发并做真实端到端探活（失败自动清理并重试最多 3 次），验证通过后才改写连接地址。同时“自动连接”改为独立配置页，并在进入多人联机页时自动启动所选 TOML 配置。详见 [V2.0.3 更新日志](#v203-更新日志)。

## 功能特性

- 游戏内一键配置 EasyTier 网络，无需手动操作命令行
- 首次启动自动从 GitHub 下载 EasyTier CLI（13 个镜像加速，最后回退原链接）
- 在"对局域网开放"、暂停菜单、多人游戏、添加服务器、直接连接界面注入 EasyTier 入口
- 多配置管理：每个网络对应一个配置文件（如 `mc.toml`），不再使用版本号
- 进入多人联机页自动启动单一 TOML 配置（独立“EasyTier 自动连接”配置页，可开关、立即启动、刷新配置列表）
- 自动迁移旧版 `<名称>_vX.Y.toml` 配置文件
- 端口转发支持：策略 A（转发到虚拟端口）和策略 B（直连实际端口）
- 实时日志显示（线程安全），同时写入日志文件
- 完整的 `/easytier` 服务端命令树，含服务器世界自启动
- 跨平台支持：Windows / Linux / macOS（x86_64 和 arm64）
- Android 平台主动检测并阻断，引导使用官方 Android 应用

## 环境要求

- Minecraft 1.20.1
- Forge 47.x（构建使用 47.3.0）
- Java 17+
- 支持平台：
  - Windows 10/11 (x86_64 / arm64)
  - Linux glibc (x86_64 / aarch64)
  - macOS 12+ (x86_64 / aarch64)
- 不支持：Android、Windows 7、32 位 x86

## 构建方法

```bat
gradlew.bat build
```

构建产物位于 `build/libs/easytier_go-2.0.3.jar`，源码包为 `build/libs/easytier_go-2.0.3-sources.jar`。

## 安装方法

1. 将 `easytier_go-forge-2.0.3.jar` 放入 Minecraft 的 `mods` 文件夹
2. 启动游戏
3. 首次启动 EasyTier 时会提示并自动下载对应平台的 EasyTier CLI

## 使用方法

### 客户端（单人游戏联机）

1. 进入单人世界
2. 按 `Esc` 打开菜单，点击"EasyTier 联机配置"
3. 填写配置：
   - **网络名称**（必填）：虚拟局域网名称，所有联机玩家必须相同
   - **中继服务器**（必填）：如 `public.easytier.cn:11010`
   - **网络密码**（选填）：虚拟局域网密码
   - **虚拟网卡名**（高级）：默认 `et_forge`
   - **虚拟端口**：默认 `25565`
4. 点击"启动"
5. 等待虚拟 IP 分配，界面会显示转发地址
6. 朋友在"直接连接"中输入该地址即可加入
7. **加入方（2.0.3 起）**：不再需要按服务器设置“自动连接”开关。进入多人联机页时若 EasyTier 未运行，模组会自动启动“EasyTier 自动连接”配置页中选定的 TOML 配置（默认第一份）；连接虚拟 IP 时也会自动启动并建立 `127.0.0.1:<本地端口>` 转发。可在“添加服务器/编辑服务器”或“直接连接”界面点击“自动连接设置”按钮，打开独立配置页选择配置、开关自动启动/自动转发，或点击“立即启动”。首次使用仍需在配置界面手动启动一次并确认下载核心程序。

> 无 TUN 模式下 JVM 本身不能主动访问虚拟 IP，本地转发就是为解决这个问题而加入的。V2.0.3 起连接前会等待目标节点上线并验证转发可用，避免“刚连上就断开”。

### 端口转发策略

- **策略 A（推荐）**：启用端口转发，好友通过 `<虚拟IP>:<虚拟端口>` 连接
- **策略 B**：不转发，好友直接连接 `<虚拟IP>:<实际Minecraft端口>`

### 服务端命令

```text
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

之后服务器每次启动并加载该世界时，会自动使用 `config/easytier_go/configs/mc.toml` 启动 EasyTier。

关闭自启动：

```text
/easytier autostart off
```

查看当前状态：

```text
/easytier autostart status
```

### 公共中继服务器

点击配置界面中的"中继服务器列表"按钮，或访问：
https://info.qtet.cn/uptime/easytier

## 配置文件

配置存储在 `config/easytier_go/` 目录：

```text
config/easytier_go/
├── configs/           # TOML 配置文件（<名称>.toml，如 mc.toml）
├── bin/               # 解压后的 EasyTier 二进制
├── logs/              # 日志文件
├── active.json        # 活动配置记录
├── autostart.json     # 多人游戏自动启动配置（单一 TOML 配置与开关）
├── server.toml        # 服务器世界自启动开关
└── server/<世界名>/active.json
```

> 旧版按服务器保存的 `autoconnect.json` 只做一次性迁移：若其中存在已开启条目，其网络名称会成为新的全局自动启动配置，之后旧文件不再参与连接判断。

TOML 配置示例：

```toml
# easytier-forge config
# network_name = my-mc-network
# generated    = 2026-10-25T09:00:00Z
instance_name = "my-mc-network"
instance_id = "a1b2c3d4e5f6"
dhcp = true
listeners = [
    "tcp://0.0.0.0:11010",
    "udp://0.0.0.0:11010",
    "wg://0.0.0.0:11011",
]
rpc_portal = "127.0.0.1:15888"
dev_name = "et_forge"

[network_identity]
network_name = "my-mc-network"
network_secret = "password"

[[peer]]
uri = "tcp://public.easytier.cn:11010"

[flags]
no_tun = true
use_smoltcp = true
```

## 注意事项

1. 模组默认使用 `--no-tun` + `smoltcp` 用户态协议栈，不需要管理员/root 权限，也不依赖 `/dev/net/tun`
2. 只有在你自行改用 TUN 模式时，才需要 `/dev/net/tun` 和相应权限
3. macOS 上首次运行可能被 Gatekeeper 拦截，执行 `xattr -d com.apple.quarantine easytier-core` 或在系统设置中放行
4. 所有联机玩家必须使用相同的网络名称和密码
5. 中继服务器仅用于节点发现和中继，数据传输优先 P2P 直连
6. 关闭游戏时模组会自动停止 EasyTier 进程
7. Android 不支持本模组，请使用 EasyTier 官方 Android 应用建立虚拟网络后直接连接虚拟 IP

## V2.0.3 更新日志

### 稳定性修复（本版重点）

- **修复 Fabric 端世界加载卡死**：世界自启动此前在服务器主线程同步执行启动流程（含进程清理等待、固定 sleep，核心未下载时还会联网下载），会阻塞世界加载；现改为后台守护线程，并在核心未就绪时跳过自启动。
- **修复退出/关闭游戏卡死**：新增 `stopFast()`，退出时不再逐条走 `easytier-cli` 清理端口转发、不再等待 3 秒，避免与进行中的启动流程抢锁；退出耗时从「N×5 秒 + 3 秒」降到 ≤1 秒。
- 自动启动检查全流程加异常保护，异常只写日志，不影响世界加载。

### 防御性加固

- 控件树遍历加入身份集合去重 + 深度上限，杜绝异常容器导致 `StackOverflowError`。
- 全部界面注入逻辑加 `try/catch(Throwable)`，注入失败仅记录日志，绝不影响游戏启动与渲染。

## V2.0.3 更新日志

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

## V2.0.3 更新日志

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
- 配置页可选择自动启动的单一 TOML 配置（默认第一份），并设置：进入多人游戏时自动启动、连接虚拟 IP 时自动转发、房主为好友建立虚拟端口转发、好友连接虚拟端口（默认 25565）；配置保存在 `config/easytier_go/autostart.json`。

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
- 版本号统一升级为 `2.0.3`。
- 本版本同步自 Fabric 端 2.0.3 源码，并保留 Forge 平台适配。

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
- **根本原因**：模组固定使用 `--no-tun --use-smoltcp`。无 TUN 模式下宿主机的 Java/Minecraft 进程没有虚拟网卡，无法主动访问 `10.x.x.x` 虚拟 IP；这是 EasyTier 官方文档明确说明的 no-tun 限制，并非 JVM 的 IP 隔离。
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

- **问题现象**：配置界面中"网络名称"等输入框只能输入数字，字母、中文及其他字符全部被丢弃。
- **根本原因**：输入框组件 `PlaceholderTextFieldWidget` 对所有输入内容执行了 `replaceAll("[^0-9]", "")`，而配置界面里除"虚拟端口"外的字段都是文本字段。字符在进入输入框前就被过滤掉，与输入法、键盘布局无关。
- **修复方式**：
  - 移除全局数字过滤，默认允许任意字符；
  - 数字过滤改为显式开关 `setNumericOnly(boolean)`，只有"虚拟端口"字段开启；
  - Forge 端改用 `EditBox#setFilter` 实现，粘贴、拖入文本等路径同样遵守各自字段的限制；
  - Forge 端默认过滤器显式设为全字符通过，`setNumericOnly(false)` 也会恢复为全字符，不会写入 `null` 过滤器；
  - Fabric 端不再重写 `write(String)`，改用 `setTextPredicate`，避免再次误伤所有字段。
- **验证**：网络名称、中继服务器、网络密码、网卡名可输入字母、数字、中文及常见符号；虚拟端口仍只接受 0-9。

### 其他

- 配置界面在窗口缩放、从状态面板/下载确认界面返回时会保留已填写的表单内容（Forge）。
- 版本号统一升级为 `1.0.4`，构建产物与源码包见仓库根目录 `V1.0.4/`。

## 致谢

- [EasyTier](https://easytier.cn) - 去中心化异地组网方案
- [Forge](https://files.minecraftforge.net) - Mod 加载器
