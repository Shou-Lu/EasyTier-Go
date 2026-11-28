# EasyTier Go V1.0.5 修复记录

## 1. 连接虚拟 IP 失败（严重）

### 现象

启动 EasyTier 并加入异地或本地网络后，好友在“直接连接”或服务器列表中输入界面显示的虚拟 IP，连接失败。

### 原因

模组固定使用 `--no-tun --use-smoltcp`。EasyTier 官方文档说明：

> 使用无 TUN 模式组网时，节点可以通过虚拟 IP 被访问，但无法主动发起对其他节点的访问。为了在无 TUN 模式下主动访问其他节点，可使用端口转发或 SOCKS5。

因此宿主 Java/Minecraft 进程没有虚拟网卡，也不能直接路由到 `10.x.x.x` 虚拟 IP。此前仅服务端建立了“虚拟端口 -> 本机 MC 端口”的转发，加入方没有建立“本机端口 -> 对方虚拟 IP”的转发，导致连接失败。

### 修复

- 新增 `EasyTierTunnelManager`：
  - 判断目标 IP 是否属于当前 EasyTier 网络；
  - 通过 `easytier-cli port-forward add tcp 127.0.0.1:<随机端口> <虚拟IP>:<游戏端口>` 建立本地转发；
  - 把 Minecraft 实际连接地址改写为 `127.0.0.1:<随机端口>`；
  - EasyTier 停止时自动清理转发规则。
- 新增 `ConnectScreenMixin`（Fabric / Forge），在发起连接前完成地址改写。
- 新增等待界面 `EasyTierConnectingScreen`，失败时显示原因。
- 增加对等节点 IP 后台缓存，避免在渲染线程同步执行 CLI。

## 2. 自动连接

- `AutoConnectConfig` 增加 `devName`，并支持按 host/port 兼容查找。
- 首次开启“自动连接”时，使用最近使用/保存的 EasyTier 配置补全网络名称、中继、密码、网卡名。
- 连接时若 EasyTier 未运行，则自动启动并等待虚拟 IP。
- 首次使用仍需在配置界面手动启动一次并同意下载核心程序，避免静默下载。

## 3. 暂停菜单按钮重叠

### 现象

在 Better Minecraft 等整合包中，EasyTier 按钮被放进“选项 / Share World”所在行，与其它按钮重叠；部分情况下又跑到屏幕最底部。

### 原因

1. 1.20.1 原版暂停菜单使用 `GridWidget` 包裹按钮，只遍历 `screen.children()` 第一层可能找不到真正的“保存并退出”按钮。
2. MakeUp/Better Minecraft 等 UI 模组会使用容器或在 `Init.Post` 阶段重排按钮。
3. 旧逻辑匹配了范围过宽的“退出游戏”文本，可能命中其它按钮。

### 修复

- 只匹配“保存并退回到标题屏幕”/`Save and Quit`。
- Fabric / Forge 均改为递归遍历容器中的按钮。
- EasyTier 按钮固定在退出按钮正下方 4 像素。
- 若目标位置已有其它模组按钮，将其整体下移，避免重叠。
- Forge 事件优先级改为 `LOWEST`，并增加每 tick + 渲染前位置校正，防止 UI 模组再次移动按钮。

## 4. 其它界面修复

- 移除多人游戏界面右上角多余的 EasyTier 状态按钮。
- “对局域网开放”界面的 EasyTier 按钮改为独立一行，避免三个按钮互相挤压。
- “添加服务器 / 编辑服务器 / 直接连接”界面按输入框与底部按钮之间的实际空隙布局。
- 配置界面底部两行按钮取消过大的最小宽度，窄窗口下不超出屏幕。

## 5. 仓库链接

- Fabric `fabric.mod.json` 的 sources/github 改为 `https://github.com/Shou-Lu/Easytier-Go`。
- Forge `mods.toml` 的 issueTrackerURL/displayURL 改为同一仓库。
