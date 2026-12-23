# 星绘超清验证报告

> 验证日期：2026-12-22（北京时间）  
> 交付物：`StarBloomHD-v1.0.0.apk`（应用名称「星绘超清」）  
> SHA-256：`9a4531f32c017e80214b01589753cab8ae4273f62db32798156c07a96ab2f632`

## 1. 结论一览

| 验证项 | 结果 | 证据/说明 |
|---|---|---|
| 官方 1.0.0 `libunity.so` 三处守卫字与补丁目标 | **通过（静态）** | 国服/国际服 `libunity.so` 逐字节相同；守卫字与 PlanetPerf v2.3 完全一致 |
| JVM 单元测试 | **29 / 29 通过** | 4 个测试类；最终构建时重新运行 |
| Release 构建（R8 + 资源压缩） | **通过** | `assembleRelease`，1,214,718 字节 |
| 签名 / 对齐 / Manifest | **通过** | APK Signature v2、`zipalign -c -P 16 4`、`aapt2 dump badging` |
| Android 15 平板模拟器安装、启动、三页面与交互 | **通过** | 2560×1600 @ 320 dpi，release 构建 |
| 风险告知、勾选确认、开启、档位写入、停用清理、开机广播恢复 | **通过（模拟器）** | 详见第 4 节 |
| 真实 `patchd.sh` 在合成目标进程上的写入与 84 字节回读 | **通过（模拟器 x86_64 合成进程）** | 回读字节与 `PatchBlueprint.kt` 完全一致；真实 ARM64 游戏未运行 |
| 版本失配安全拦截 | **通过（模拟器合成进程）** | 破坏守卫 B 后状态变为 `fingerprint_mismatch`，不写入，界面禁用主按钮 |
| 真实 Root 平板 + 真实《星布谷地》的画面收益、帧率、温度、账号安全 | **未验证** | 本环境没有实体 Root 平板，也未在真实游戏中注入；这是交付的最大边界 |

## 2. 静态验证（官方二进制）

完整来源、方法、价值与证据等级见 [research-apk.md](research-apk.md)。核心结果：

- 国服 `com.miHoYo.Planet` 1.0.0（versionCode 2020，arm64-v8a）：从腾讯应用宝页面内嵌官方 CDN 直链经 HTTP Range 提取 `lib/arm64-v8a/libunity.so`；国际服 `com.HoYoverse.Planet` 1.0.0(2020) 从 XAPK 的 `config.arm64_v8a.apk` 提取。
- 两者 `libunity.so` **逐字节一致**：26,887,816 字节；SHA-256 `74c9c6632cbd1bd83fb26d1dad59bb18badd5be2c3f55b68229ea99129b2864a`；GNU build-id `f377f1d57f0cf6c574252c38f4c12cc39b6b1800`。
- 内嵌版本字符串与元数据确认 Unity **2022.3.43f1**。
- 三处守卫在文件与运行时小端 u32 语义一致：

| 虚拟地址 | 实际文件字节 | 小端 u32 | 原始 ARM64 指令 |
|---|---|---|---|
| `0x15b3d40` | `01 0b 40 29` | `0x29400b01` | `LDP w1, w2, [x24]` |
| `0x15b3d94` | `61 12 41 b9` | `0xb9411261` | `LDR w1, [x19,#0x110]` |
| `0xda0874` | `96 56 1d 29` | `0x291d5696` | `STP w22, w21, [x20,#0xe8]` |

- `0x191a160 / 0x191a1a0 / 0x191a280` 位于 RX 段最后一页的页尾填充/代码洞区域，合法可执行映射范围内，三段注入互不重叠。反汇编分析表明注入例程与原始三条指令的输入/输出语义一致（详见报告）。
- 12-11 更新后没有公开的复测确认；PlanetPerf 主仓最后推送 2026-12-06。因此本项目把运行时三字指纹作为硬闸门，而不是只看版本号。

## 3. 自动化测试与构建检查

### 3.1 JVM 单元测试

运行：`gradlew.bat :app:testDebugUnitTest`（最终构建同时 `:app:assembleRelease`）。结果：

| 测试类 | 用例数 | 失败/错误 | 覆盖内容 |
|---|---:|---:|---|
| `ResolutionPlannerTest` | 9 | 0 / 0 | 2560×1600 三档换算；竖屏归一化；2880×1800 超采样可用；3048×2032 超采样被预算拒绝；3840×2400 原生按预算收敛；4K 边界；15 种常见平板面板遍历（偶数、≥480、像素 ≤8,294,400、边长 ≤4096、长宽比偏差、原生始终可用）；非法尺寸；像素倍率与标签 |
| `PatchBlueprintTest` | 7 | 0 / 0 | 三处偏移/守卫字/`od -tx4` 期望；指纹全部匹配才为真；ARM64 `MOVZ` 编码；三段代码洞与三处分支的字、字节、长度、顺序；PlanetPerf 原始字节字面量；每个写入字的回读映射；非法尺寸拒绝 |
| `PatchStatusParserTest` | 8 | 0 / 0 | 关闭状态；守护等待；实时 PID 探针；旧状态文件不假冒存活；失配状态；未知状态回退；格式化往返；新鲜存活守护 PID 回退 |
| `PatchScriptConsistencyTest` | 5 | 0 / 0 | 真实守护脚本与 Kotlin 蓝图守卫/补丁字/偏移一致；代码洞先于分支写入；回读代码存在；**不含任何帧率偏移/帧率补丁逻辑**；配置校验与无 `eval` |
| **合计** | **29** | **0 / 0** | 全部通过（最终构建时重新运行；各测试类 XML 报告见构建产物 `app/build/test-results/testDebugUnitTest/`） |

> Windows 环境注意：项目路径含中文时，AGP 本身可用 `android.overridePathCheck=true` 构建，但 Gradle 测试工作进程在本机报告过 `ClassNotFoundException`。把仓库通过 ASCII 目录联接访问（例如 `D:\AndroidDev\StarBloomProject` → 项目目录）后单元测试正常执行；这是本机测试运行器路径问题，不是测试失败。交付时已生成 Gradle Wrapper 8.9。

### 3.2 最终 Release APK

- 产物：`app/build/outputs/apk/release/app-release.apk`，大小 **1,214,718 字节**；交付副本 `dist/StarBloomHD-v1.0.0.apk`，SHA-256 为 `9a4531f32c017e80214b01589753cab8ae4273f62db32798156c07a96ab2f632`。
- `minifyReleaseWithR8`、`shrinkReleaseRes`、`lintVitalRelease` 通过。
- `apksigner verify --verbose --print-certs`：
  - Verified using v2 scheme: true
  - 证书 DN：`CN=StarBloom HD, OU=Community Build, O=StarBloom HD, L=Local, ST=Local, C=CN`
  - 证书 SHA-256：`c48000c8fa4c94016f79b647eb8d320578c5e4ebac973bc77209ec77b1718e18`
- `zipalign -c -P 16 -v 4 app-release.apk`：`Verification succesful`（工具原文拼写）。
- `aapt2 dump badging`：package `com.starbloom.hd`、versionCode 1、versionName 1.0.0、minSdk 26、targetSdk 35、应用标签「星绘超清」；权限仅 `POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`（及 AndroidX 自动生成的非导出动态接收器权限）；**无 INTERNET**。
- 检查最终 APK 内 `assets/patchd.sh` 与源码资产 SHA-256 一致：`f4777b90c18b05fea01cfbd6dbd38d172ff5a6d5359a0a4ee4ccb185a1982f9e`，确认为含日志去重与补充清理的最终版本。
- 公开仓库版本说明：发布后签名密钥已从仓库移出并备份在维护者本地，构建脚本改为可选签名。上述签名 APK 是密钥移出前构建并已校验的发布产物，字节未改动；公开源码在没有 `keystore.properties` 时只会生成未签名 APK，需自行配置密钥后才能得到可安装的已签名 Release。

## 4. Android 15 平板模拟器端到端验证

### 4.1 环境

- Windows 主机，Microsoft OpenJDK 21，Android SDK Platform 35 / Build-Tools 35.0.0，Gradle 8.9。
- AVD：Pixel Tablet 配置，逻辑显示 **2560×1600 / 320 dpi**（800 dp 宽横屏布局）、Android 15（API 35）、`google_apis`、`x86_64`；4 GB RAM；WHPX 加速；`-no-window -gpu swiftshader_indirect`。

### 4.2 测试用 Root 与合成目标说明（重要）

本机没有实体 Root 平板，模拟器也没有 Magisk/KernelSU：

1. 模拟器自带 AOSP `su` 仅允许 shell/root 调用，普通应用 UID 无法执行。为让**应用真实的 RootShell / PatchManager / 界面流程**在模拟器上运行，验证时在一次性模拟器系统分区放置了测试专用 `sbroot`：利用 setuid-root 以 `euid=0`、mksh 特权模式（`-p`）模拟 `su -M -c ...`，并临时 `setenforce 0`、chmod 目录。**它不属于 APK、不随项目分发、真实 Root 平板用 Magisk/KernelSU/APatch 不需要它。** `scripts/test-only` 中的辅助源码不参与构建，交付包中已移除。
2. 因为该测试助手是“euid 0 但无完整 root caps”的受限实现，它无法像真实 Magisk 那样查看其他应用的 `/proc/<pid>/maps` 或对其执行 `am force-stop`。因此：
   - 应用自身的 `pidof` 实时探针在测试助手下可能看不到目标进程；此时状态解析器可采用新鲜存活守护上报的 PID（见 `PatchStatusParserTest.freshAliveDaemonPidIsUsedWhenLiveProbeCannotSeeOtherApps`）。真实 root 可正常看到。
   - **实际写入/回读测试**使用 `adb root` 的完整 root shell 启动同一个最终版 `patchd.sh`；验证的是脚本本身与目标内存，而不是测试助手的可见性。
   - “确认后自动关闭正在运行的游戏进程”的 `am force-stop` 在测试助手下未能终止测试桩（见限制），需真机验证；界面弹窗与停用清理已验证。
3. 合成目标：测试专用桩 APK（包名 `com.miHoYo.Planet`，仅安装在一次性模拟器，**不是真实游戏，不随项目分发**）。其 native 初始化把 `/data/local/tmp/libunity.so`（28 MB 零文件）以 `MAP_PRIVATE` 映射到固定基址 `0x7100000000`，并在真实偏移写入三个原始守卫字。它不执行任何 ARM64 游戏逻辑，只提供可供 `/proc/<pid>/maps` 与 `/proc/<pid>/mem` 读写的内存。

### 4.3 验证矩阵

| 编号 | 操作 | 实测结果 | 证据 |
|---|---|---|---|
| T1 | 安装并启动最终 release APK | 正常进入主界面；版本 v1.0.0，无崩溃 | [首屏](assets/screenshots/boost.png) |
| T2 | 官方精调：初次 0/8；点选两项 | 进度变 25%（2/8），勾选高亮，侧栏计数 2；重启/升级后仍保留（debug 与 release 均验证） | [精调清单](assets/screenshots/tune.png) |
| T3 | 安全与设置页滚动、风险/隐私/权限/日志展示 | 三栏卡片完整；按钮可用；日志本机可见 | [安全与设置](assets/screenshots/safety.png)、[运行记录](assets/screenshots/diagnostics.png) |
| T4 | 干净安装、无 Root 可用（早先未注入助手时） | 显示 Root 未授权；官方精调仍可用；不崩溃 | debug 阶段观察，release 由下方授权路径覆盖 |
| T5 | 测试助手授权后启动/刷新 | 显示 Root 已授权 · su -M；引擎待命 | 测试截图与运行日志 |
| T6 | 点击开启，未确认风险 | 风险弹窗出现；未勾选时确认按钮不可用 | [风险确认](assets/screenshots/risk-dialog.png) |
| T7 | 勾选并继续（无游戏运行） | 约 1 秒内写入 `config`（2560/1600）、复制 `patchd.sh` 并启动守护；状态 `PATCH=waiting_for_game`；界面变「守护中 · 等待游戏启动」、显示通知开启提示与停用按钮 | `release-06-enabled` 采集为 [守护中](assets/screenshots/engine-enabled.png)；原始 `config`、`daemon.pid`、`status` 已核对 |
| T8 | 选中「超采样」并应用 | 配置更新为 3200/2000，守护 PID 更换，状态目标变 3200×2000；UI 高亮超采样与 156% 面板像素（debug 阶段，同一逻辑；release 同版本代码路径一致） | debug 证据记录，不随最终截图集分发 |
| T9 | 点「停用并恢复原厂」（无游戏运行） | 界面回到未开启；远程目录删除 `config/status/daemon.pid/applied_pid/mismatch_pid`，仅保留 `patchd.sh` 与日志（最终版补充清理后仅余脚本/日志）；引擎待命 | [已停用](assets/screenshots/engine-disabled.png)、诊断日志 |
| T10 | 强行停止应用并杀守护，再发送 `BOOT_COMPLETED` 给 `BootReceiver` | 新守护 PID 6851 存活，`PATCH=waiting_for_game`；说明仅持久化已启用时恢复守护 | release 阶段命令输出与截图 [开机恢复后](assets/evidence/test-boot-receiver-recovered.png) |
| T11 | 冷重启模拟器（守护消失、配置与应用在） | 启动 release 后探针发现 `CONFIG=1, ALIVE=0`，自动调用 `ensureDaemonRunning`，界面恢复「守护中」 | release 阶段观察，daemon 与 status 已恢复 |
| T12 | 启动按钮 | 点击后 `topResumedActivity` 切换到 `com.miHoYo.Planet/.MainActivity`，`pidof` 返回桩进程 PID | release 阶段命令输出 |
| T13 | 合成目标 + 最终 `patchd.sh`（完整 root） | 命中 `libunity.so` 基址 `7100000000`；日志 `resolution 2560x1600 applied pid=3092 pkg=com.miHoYo.Planet verified=readback`；下一轮状态 `applied_already`；release UI 显示「原生超清生效中 / 已生效 · 内存回读校验通过 / 84 字节 / PID 3092」 | [最终 release 生效证据](assets/evidence/applied-verified.png) |
| T14 | 将合成进程守卫 B 改成 `00000000` 后重启守护 | 状态 `PATCH=fingerprint_mismatch`、`DETAIL=guard_word_mismatch`；日志仅 1 条 `guard word mismatch ...`（等待数轮仍为 1 行）；release UI 变琥珀色「已安全拦截 · 版本指纹不匹配」，主按钮禁用为「当前版本未适配 · 已安全拦截」，守护仍存活但不写入 | [最终 release 拦截证据](assets/evidence/version-mismatch-blocked.png)；原始状态与日志见 4.5 |
| T15 | 点击停用（测试桩运行中） | 弹出「停用并恢复原厂渲染」说明与「取消 / 停用并关闭游戏」；确认后配置/守护/状态清理，UI 回未开启。测试桩进程未被受限测试助手关闭（限制见 4.2），真实 `am force-stop` 未在此验证 | [停用确认](assets/evidence/stop-confirm-dialog.png)、[清理后的界面](assets/evidence/stopped-after-confirm.png) |

### 4.4 真实写入字节回读（T13、T14 原始输出）

基址 `0x7100000000`，PID 3092。用 `adb root` 从 `/proc/3092/mem` 读取：

```text
CA (28B):  08408152681201b909c88052691601b90140815202c88052f366f217
CB (28B):  08408152681201b909c88052691601b90140815202c88052f966f217
CC (16B):  0840815209c8805288261d297b19d217
SA (4B):   08990d14
SB (4B):   03990d14
SC (4B):   83e62d14
```

与 `PatchBlueprintTest` 对 2560×1600 的期望字逐一对应：

- CA 字序列：`0x52814008, 0xb9011268, 0x5280c809, 0xb9011669, 0x52814001, 0x5280c802, 0x17f266f3`
- CB 字序列：同上，尾字为 `0x17f266f9`
- CC 字序列：`0x52814008, 0x5280c809, 0x291d2688, 0x17d2197b`
- 分支字：`0x140d9908, 0x140d9903, 0x142de683`

守护日志原文：

```text
2026-12-22 22:28:38 resolution 2560x1600 applied pid=3092 pkg=com.miHoYo.Planet verified=readback
```

### 4.5 失配拦截原始状态（最终脚本）

测试仅把守卫 B（`0x7100000000 + 0x15b3d94`）改成 `00000000`，删除 `applied_pid/status/mismatch_pid/patch.log` 后以完整 root 重启最终 `patchd.sh`：

```text
guardB_after_corruption=00000000
PATCH=fingerprint_mismatch
DETAIL=guard_word_mismatch
日志：2026-12-22 22:30:04 guard word mismatch pid=3092 pkg=com.miHoYo.Planet libunity=7100000000
等待两轮后 patch.log 行数：1
```

界面随后变为「版本不匹配 · 已拦截」并把主操作禁用，仅保留停用入口。该测试证明闸门在写入前阻断了后续写入路径。

## 5. 尚未验证与风险边界

以下内容没有条件在本机验证，必须在对外表述与使用决策中保留：

1. **真实 Root 平板 + 真实游戏的运行时效果**：未安装/运行真实《星布谷地》，无法确认 ARM64 注入指令在真实进程中执行后画面确实变清晰，也无法测 GPU 帧率、功耗、温度、触控或是否引起闪退。
2. **账号与反作弊**：未登录任何游戏账号；修改内存可能违反用户协议并触发账号处罚，风险由用户自行承担。本项目没有、也不提供绕过检测的能力。
3. **客户端版本**：只静态核对了 1.0.0(2020) 的 `libunity.so`；当前服务器版本是否仍使用同一原生库未知，12-11 后无公开复测结论。不匹配时会被拦截，但无法保证未来版本可用。
4. **自动关闭游戏进程**：真实 Magisk/KernelSU 下 `am force-stop <白名单包>` 的行为未实测；模拟器测试助手权限不足，未能杀掉测试桩。请用户在确认前自行保存进度并了解这一边界。
5. **Root 变体**：Magisk、KernelSU、APatch、SukiSU 等 `su` 行为不同；`RootShell` 做了 `su -M`、`su -c`、AOSP `su 0` 回退，但仅在受限测试助手上实际走过 `-M` 路径，其他 root 尚未实机验证。
6. **真实游戏运行中切档/关闭确认**：弹窗渲染在模拟器上验证，未在真实游戏前台时观察系统任务切换和关闭结果。

## 6. 证据文件索引

- 最终 release UI（2560×1600）：[首屏](assets/screenshots/boost.png)、[官方精调进度](assets/screenshots/tune.png)、[安全与设置](assets/screenshots/safety.png)、[风险确认](assets/screenshots/risk-dialog.png)、[守护中](assets/screenshots/engine-enabled.png)、[已停用](assets/screenshots/engine-disabled.png)、[运行记录](assets/screenshots/diagnostics.png)
- 最终 release 端到端合成验证：[已生效且回读通过](assets/evidence/applied-verified.png)、[版本失配被拦截](assets/evidence/version-mismatch-blocked.png)、[停用确认弹窗](assets/evidence/stop-confirm-dialog.png)、[停用清理后](assets/evidence/stopped-after-confirm.png)、[开机广播恢复守护](assets/evidence/test-boot-receiver-recovered.png)
- 静态验证原始报告：[research-apk.md](research-apk.md)；游戏画质公开资料：[research-game.md](research-game.md)

> 证据说明：最终 release APK 在模拟器上由测试助手完成 Root 探测与状态轮询；T13/T14 的真实 `patchd.sh` 写入由完整 root 的 `adb shell` 启动。界面仍通过普通应用进程的 RootShell/PatchManager 读取探针并展示状态。所有截图中的「星布谷地·测试桩」均为明确标识的测试替身，不是真实游戏或官方画面。
