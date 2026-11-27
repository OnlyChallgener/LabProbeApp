# LabProbe r6 回归专项修复记录

- 日期：2026-11-27
- 实际安装基线：`test-bundle/20261126-multiwan-r6`
  - APP：`0.14.14 / build358`，提交 `dfa0572`
  - Hub：`0.14.9`，提交 `d8af68d`
  - LabRelay：`0.2.82`
- 修复 worktree：
  - APP：`D:\Github\LabProbeApp-regression-r6`
  - Hub/Relay：`D:\Github\labprobe-hub-regression-r6`
- 范围：只修 LabProbe APP、LabProbeHub、实际涉及的 LabRelay；不修改 ShinyaHub、官方固件、真实设备配置或生产数据。

## 1. 当前结论

### 1.1 共同通信根因

已确认 APP 默认工作区保存完整 `/r/be72` 地址时会剥离通道标识，随后进入 `pendingHubIdentity` 状态；pending 又阻止 `/api/routers`，却继续用根路径请求 `/api/router/config`，形成无法恢复通道的死锁。该问题可同时导致路由器读取、官方账号、Agent 状态与 WSS 异常，并非各页面独立故障。

### 1.2 官方账号

- 绑定元数据漏发 `bindingVersion`，Hub 会拒绝绑定。
- 单个官方项目 `apList` 缺失会中断全局匹配。
- 登录失败后密码被清空，按钮变灰。
- 临时 SN 读取失败可能把已授权展示覆盖为未授权。

### 1.3 HTTPS/SSL

- HTTP 下禁止手机上传私钥属于安全设计；NAS 本地导入在 HTTP 下可用。
- 已补首次配置引导、状态错误分类、`HTTPS_PORT`、换域名热更新、DER CRT 转 PEM 和受信代理头校验。
- 证书卡片改为“手机导入 / NAS 导入”顶部切换；NAS 路径框增加授权目录选择按钮。
- 证书状态展示域名、签发机构、有效期、剩余天数；更新失败恢复旧配置，HTTP 58443 不受影响。

### 1.4 WireGuard/STUN

- WireGuard 的“连不上目标服务”来自启动前 Hub HTTP 预检，不是隧道握手。
- Relay WireGuard 防火墙不再预置 `wan`、不再静默回退非法 WAN，UCI 错误进入返回结果。
- STUN 的 Agent 心跳与 runtime 上报已拆分为独立字段；Relay socket 缺失会显式降级。
- 旧规则缺 `inIface`、固件回读字段变化不再直接等同手动修改；良性“沿用”消息使用中性色。

### 1.5 儿童上网

设备列表与守护状态仍来自本地/路由器链路，官方账号主要同步绑定和守护设置。截图显示 6 台设备仍在、今日时长均为 0 分钟，实际风险是“统计读取失败返回空/零”覆盖展示，而不是官方绑定删除历史。已增加 Hub 503 不可用响应、APP 旧缓存保护和空成员快照保护。

## 2. 现网核验状态

- 当前开发机到 `192.168.5.46:58443`、`192.168.5.1` 的 HTTP/SSH 均超时。
- 用户提供的 BE72 外部 SSH `47.104.22.0:65365` 当前连接被拒绝。
- NAS 外部 SSH `47.104.155.247:63411` 可建立 SSH 传输，但提供的账号密码认证失败。
- 因此本轮现网只读核验暂时受阻；不得把本地测试通过表述为真机成功。

## 3. 修复与测试状态

| 项目 | 状态 | 说明 |
|---|---|---|
| `/r/be72` 默认工作区与 pending 死锁 | 已修改 | 保留完整通道、允许只读恢复列表、WSS 状态重置 |
| 官方账号绑定/项目遍历/密码错误/授权保留 | 已修改 | APP 与 Hub 同步补契约和测试 |
| HTTPS 首次配置与热更新 | 已修改 | HTTP 58443 保留，私钥仍禁止明文上传 |
| WireGuard 预检与 Relay WAN 防火墙 | 已修改 | 本机有效配置不再被 Hub 暂不可达硬阻断 |
| STUN Agent/daemon/旧规则/消息颜色 | 已修改 | 不自动删除、接管或覆盖现有规则 |
| STUN 公网地址排版 | 已修改 | 16sp Medium，取消三行截断，规则标题同步 16sp |
| 设置图标底框 | 源码已符合 | r6 已是 38dp 圆角正方形；补真实 artwork 容器测试 |
| 儿童上网数据依赖 | 已修改 | 不可用报告不再覆盖旧缓存，空快照不清空成员 |

## 4. 验证结果

- APP：全量 `:app:testDebugUnitTest` 通过，`829 passed, 1 skipped, 0 failed`；静态回归 `44 passed`；覆盖 `/r/be72`、HTTP/HTTPS/WSS、单/多 WAN、官方账号、HTTPS、WireGuard、STUN、儿童上网缓存。
- Hub：全量 `pytest` 通过，`1322 passed, 3 skipped`；`compileall` 与 Docker preflight 通过（54 个根模块、83 个导入解析）；覆盖多路由网关、官方账号绑定、HTTPS、STUN、WireGuard、儿童 usage、Agent presence。
- Relay：修改的 Rust 文件通过 `cargo fmt --all -- --check`；本机缺少 Linux C 工具链/WSL，Linux 目标 `cargo test` 尚未执行，不得表述为 Relay 测试通过。
- 证据清单：`test/firmware-device-compat-20261126/evidence-manifest.json` 已加入 OUI 三项导出，120 项大小与 SHA-256 全部校验通过。
- 真机：Hub 58443 HTTP、58445 HTTPS、BE72 Relay daemon/socket、单 WAN/多 WAN、旧规则零写入、儿童 usage 恢复仍待实际安装验证。

## 5. 安全边界

- 不删除或覆盖现有端口映射、防火墙、WireGuard、儿童守护配置。
- 不在内网 HTTP 明文上传私钥。
- 不放宽官方设备归属校验。
- 不通过延长超时、增加重试或隐藏错误提示掩盖根因。
- 不部署正式环境，不修改生产数据。

## 6. HTTPS/SSL 实施细节

- APP：`HubHttpsCertificate.kt`、`CertificateExpiry.kt`、`MainActivity.kt`、相关测试。
- Hub：`https_service.py`、`https_core.py`、相关测试。
- 手机导入显示真实文件名，支持重选；fullchain.pem 不强制额外证书链。
- NAS 导入通过 `/api/https/import/list` 只读枚举授权目录，拒绝符号链接和路径穿越，不扩大 Docker 挂载。
- DER CRT 在 Hub 转换为 PEM 后校验；证书与私钥不匹配、域名不匹配、过期、链不完整分别返回明确错误。
- HTTPS 状态同时报告 `enabled/running/supported`，启动和热更新均做实际 TLS 探测；更新失败恢复旧配置。
- `X-Forwarded-Proto` 仅在本机或 `HTTPS_TRUSTED_PROXIES` 配置范围内被信任。

## 7. OUI 提取与 UGREEN 补充评估

- 已将固件 OUI 只读导出为 JSON/CSV：`test/firmware-device-compat-20261126/output/oui/nt_idy_oui.json` 与 `nt_idy_oui.csv`。
- 当前 OUI：1896 个 company、8215 条记录，内部版本 `2022.11.25`；`6C1FF7` 不存在。
- 离线预览 `ugreen-addition-preview.json` 展示可追加 `6C1FF7 → UGREEN`，但未修改任何固件或路由器。
- 只补 OUI 不足以修复当前 `Apple/ROUTER`：OUI 主要补厂商，不覆盖已有缓存类型/product/devRecommend。
- 官方签名更新会整包替换 OUI；自定义文本需要独立持久化与更新策略，跨固件升级保留仍未知。

## 8. 实际修改文件

- APP 主实现：`NetworkUrlUtils.kt`、`MainActivity.kt`、`OfficialCloudClient.kt`、`OfficialAccountRepository.kt`、`OfficialAccountScreen.kt`、`CertificateExpiry.kt`、`HubHttpsCertificate.kt`、`WireGuardClient.kt`、`WireGuardUi.kt`、`AgentPresenceStore.kt`、`PortMapping.kt`、`StunPenetration.kt`、`ChildInternetRepository.kt`。
- APP 测试：`ConnectionSettingsSaveTest.kt`、`RouterWorkspaceTest.kt`、`OfficialCloudClientTest.kt`、`OfficialAccountRepositoryTest.kt`、`HubHttpsCertificateTest.kt`、`SettingsUiTest.kt`、`WireGuardClientTest.kt`、`WireGuardUiPolicyTest.kt`、`StunModelTest.kt`、`ChildInternetRepositoryTest.kt`、`CompactActionsLayoutTest.kt`。
- Hub/Relay 主实现：`multi_router_gateway.py`、`official_child_guard.py`、`hub.py`、`usage_aggregate.py`、`https_service.py`、`stun_service.py`、`labrelay/src/agent.rs`、`labrelay/src/main.rs`、`labrelay/src/wireguard.rs`。
- Hub/Relay 测试：`test_multi_router_gateway.py`、`test_official_child_guard.py`、`test_https_service.py`、`test_stun_service.py`、`test_usage_aggregate.py`。
- 文档：`design.md`、本报告；OUI 导出与证据清单位于主工作区 `test/firmware-device-compat-20261126/`。

## 9. 测试产物状态

- APP：已生成签名 Release APK `LabProbe-v0.14.14-build358-regression-r6-test.apk`；`aapt` 核对包名/版本通过，`apksigner` 验证 v2/v3 签名通过。
- Hub/Relay：本机没有 Docker，也没有 Linux C 交叉工具链/WSL，无法在本轮生成 Hub 镜像与 ARM Relay 二进制；已提供对应源码补丁，Linux CI 仍按 `.github/workflows/test-bundle.yml` 执行构建和测试。
- 本地目录：`test-bundle/20261127-regression-r6/` 包含 APK、回归报告、两仓源码补丁、清单与 SHA256；它不是已完整部署的三件套，不包含 Hub 镜像或 Relay 二进制。
- 未推送标签、未发布 prerelease、未部署、未修改生产数据。
