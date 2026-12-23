# 星绘超清设计说明

## 1. 目标与产品决策

用户目标：在安卓平板上运行一款软件，提高《星布谷地》默认画质下的画面精细度。

调研得出三点事实（详见 [调研报告](research-game.md) 与 [APK 静态验证](research-apk.md)）：

1. 手游客户端为 Unity 2022.3.43f1；玩家普遍反馈移动端/平板默认渲染偏糊，官方画面设置里有「画质、渲染精度、抗锯齿、锐度」等可调项，但没有独立的输出分辨率。
2. 公开可查、真正针对《星布谷地》内部渲染分辨率的路径是 **Root 运行时指令补丁**（PlanetPerf v2.3，MIT）：仅在游戏进程内把渲染宽高改大。作者自述在手机上 2608×1200 写入成功，但无平板报告，且明确提示账号/兼容风险。
3. 通用的 Shizuku/ADB `wm size`/密度或设备伪装对《星布谷地》没有专属成功证据；改包/网盘资源风险最高；匿名 LSPosed 模块不可审计。

因此产品采用 **“安全路径为主体 + 高风险能力透明隔离”** 的双引擎：

- 「官方精调」不需要任何特殊权限，打开即可用，指导意见来自公开资料。
- 「原生超清」是独立的可选实验功能：必须先确认 Root、必须阅读风险并勾选，默认关闭；只做分辨率，不做帧率解锁、自动操作、改包或反作弊绕过。

## 2. 架构总览

```text
┌──────────────────────────── Compose UI ────────────────────────────┐
│ MainActivity → StarBloomApp                                        │
│   ├─ BoostScreen    原生超清：档位、主/次操作、引擎遥测、生效流程    │
│   ├─ TuneScreen     官方精调：8 项清单、进度、启动游戏               │
│   ├─ SafetyScreen   风险告知、原理、权限与状态、隐私、运行记录        │
│   ├─ RiskConsentDialog / RestartGameDialog                         │
│   └─ PatchNotifier  可选低优先级状态通知                            │
└────────────────────────────────┬───────────────────────────────────┘
                                 │ StateFlow<UiState> / SharedFlow 事件
┌────────────────────────────────▼───────────────────────────────────┐
│ MainViewModel                                                      │
│   ├─ 生命周期：onResume 轮询、onPause 停止；Root 探测与状态同步      │
│   ├─ 操作：选档、启用/切换、停用、启动游戏、精调打勾、清空日志        │
│   └─ 确认/恢复状态机；持久化镜像；通知同步                          │
└──────────────┬───────────────────────────────────┬────────────────┘
               │                                   │
┌──────────────▼──────────────┐      ┌─────────────▼─────────────────┐
│ core/（纯 Kotlin，可 JVM 单测）│      │ engine/（Android 侧）           │
│ ResolutionPlanner           │      │ RootShell    su → 脚本执行      │
│ PatchFingerprint/Blueprint  │      │ PatchManager 部署/配置/停用/探测 │
│ PatchStatus/Parser          │      │ BootReceiver 开机恢复已开启守护  │
└─────────────────────────────┘      └─────────────┬─────────────────┘
                                                   │ /proc, /data/adb
                                      ┌────────────▼─────────────────┐
                                      │ assets/patchd.sh（Root 守护）  │
                                      │ 每秒巡检 → 指纹闸门 → 写入 →   │
                                      │ 84 字节回读 → 状态文件          │
                                      └──────────────────────────────┘
```

### 模块职责

| 模块 | 职责 |
|---|---|
| [ResolutionPlanner.kt](../app/src/main/java/com/starbloom/hd/core/ResolutionPlanner.kt) | 根据 `Display.Mode` 的物理宽高（横屏归一化）计算均衡/原生/超采样目标；保证偶数宽高、像素 ≤ 8,294,400、边长 ≤ 4096；原生档超过预算时等比例收敛；超采样超预算时直接不可用并说明原因 |
| [PatchBlueprint.kt](../app/src/main/java/com/starbloom/hd/core/PatchBlueprint.kt) | 纯函数式描述三处原始指纹、目标宽高对应的三段注入代码字节、三处分支字和全部回读期望；不接触任何进程 |
| [PatchStatus.kt](../app/src/main/java/com/starbloom/hd/core/PatchStatus.kt) | 解析守护状态与探针输出；区分 `applied/applied_already/fingerprint_mismatch/waiting_for_game/waiting_for_libunity/write_failed`；新鲜守护状态与过期状态文件取舍 |
| [RootShell.kt](../app/src/main/java/com/starbloom/hd/engine/RootShell.kt) | 探测 `su -M -c`、`su -c`、AOSP `su 0 sh -c`；脚本写入应用私有缓存并执行；超时与进程输出收集。仅 debug 构建把探测摘要写入 logcat 辅助开发 |
| [PatchManager.kt](../app/src/main/java/com/starbloom/hd/engine/PatchManager.kt) | 生成并执行 enable / disable / ensureDaemonRunning / probe 脚本；所有插值仅来自常量、校验后的数值与白名单包名；管理 `/data/adb/starbloom_hd` |
| [patchd.sh](../app/src/main/assets/patchd.sh) | Root 守护：发现进程与库基址、三重指纹校验、写入、回读、状态输出、日志去重 |
| [BootReceiver.kt](../app/src/main/java/com/starbloom/hd/engine/BootReceiver.kt) | 仅当持久化镜像显示用户已启用时，在 `BOOT_COMPLETED` 后恢复守护；不自动开启 |
| [MainViewModel.kt](../app/src/main/java/com/starbloom/hd/ui/MainViewModel.kt) | 状态机、轮询（1.6 s）、Root 自动恢复、风险/重启弹窗协调、通知与日志 |
| [SettingsStore.kt](../app/src/main/java/com/starbloom/hd/data/SettingsStore.kt) | 应用私有 SharedPreferences：选定档位、风险确认、镜像的启用状态、精调勾选集合 |

## 3. 平板分辨率规划

### 3.1 输入

- 通过 `DisplayManager.getDisplay(DEFAULT_DISPLAY).mode.physicalWidth/physicalHeight` 获取物理面板原生像素，统一转换为横屏 `(长边, 短边)`。该值不受系统逻辑显示覆盖影响。
- 若取不到 `Display.Mode`，退回当前 `displayMetrics`（仅作预览）。

### 3.2 算法

所有目标均为偶数，向下取整到偶数后使用：

- **均衡**：`(floorEven(0.75·W), floorEven(0.75·H))`，要求两边 ≥ 480、≤ 4096、总像素 ≤ 8,294,400。
- **原生**：
  - 若原生像素 ≤ 8,294,400 且 W、H ≤ 4096：目标就是面板原生像素（向下取偶）。
  - 否则按比例 `min(1, sqrt(MAX_PIXELS/(W·H)), 4096/W, 4096/H)` 缩放，向下取偶并继续收紧到预算内。会在 UI 提示已按预算收敛。
- **超采样**：`(floorEven(1.25·W), floorEven(1.25·H))`；仅当两边 ≤ 4096、总像素 ≤ 8,294,400、且目标像素不少于原生档时可用。否则 UI 禁用该档位并显示原因。

### 3.3 设计取舍

- **按面板物理像素自动换算**，不采用手机工具的固定 1080P/2K 预设，避免平板被强行改成 16:9 导致拉伸或比例异常。
- **像素预算 4K**：高分辨率平板若再超采样会迅速增加热与掉帧风险；限制上限并允许超采样仅在预算内启用。
- 不直接读取/修改游戏内的配置文件：游戏默认分辨率未必写在可读的公共文件里，盲改存档或资源可能损坏数据。

## 4. 原生超清：二进制补丁蓝图

以下偏移以运行时 `libunity.so` 映射基址 `UBASE` 为基准（虚拟地址）。底层偏移与编码思路来自 PlanetPerf v2.3（MIT），本项目在 [PatchBlueprint.kt](../app/src/main/java/com/starbloom/hd/core/PatchBlueprint.kt) 与 [patchd.sh](../app/src/main/assets/patchd.sh) 中独立实现并增加回读。

### 4.1 原始指令守卫（必须先全部匹配）

| 名称 | 偏移（VA） | 原始内存字节 | 小端 u32 | 原始语义（ARM64） | 写入后的分支字（u32 / 字节） |
|---|---|---|---|---|---|
| A | `0x15b3d40` | `01 0b 40 29` | `0x29400b01` | `LDP w1, w2, [x24]` | `0x140d9908` / `08 99 0d 14` |
| B | `0x15b3d94` | `61 12 41 b9` | `0xb9411261` | `LDR w1, [x19,#0x110]` | `0x140d9903` / `03 99 0d 14` |
| C | `0xda0874` | `96 56 1d 29` | `0x291d5696` | `STP w22, w21, [x20,#0xe8]` | `0x142de683` / `83 e6 2d 14` |

`rd32` 返回的是 `od -An -tx4` 的小端数值；必须与表中的 u32 十六进制串比较，不能按大端读法。

### 4.2 三段注入例程（写入代码洞）

目标为 `W × H`（1..65535），使用 ARM64 `MOVZ Wd, #imm16` 编码：

```text
movSize(value, reg):
  b0 = ((value & 7) << 5) | reg
  b1 = (value >> 3) & 0xFF
  b2 = 0x80 | (value >> 11)
  b3 = 0x52
```

| 位置 | 偏移（VA） | 长度 | 写入内容（按 32 位字，小端） |
|---|---|---|---|
| 代码洞 A | `0x191a160` | 28 字节 | `MOVZ w8,W`，`STR w8,[x19,#0x110]`，`MOVZ w9,H`，`STR w9,[x19,#0x118]`，`MOVZ w1,W`，`MOVZ w2,H`，返回分支（`0x17f266f3`） |
| 代码洞 B | `0x191a1a0` | 28 字节 | 同上，但返回分支字为 `0x17f266f9` |
| 代码洞 C | `0x191a280` | 16 字节 | `MOVZ w8,W`，`MOVZ w9,H`，`STP w8,w9,[x20,#232]`（`0x291d2688`），返回分支字 `0x17d2197b` |

其中 `STR w8` 机器字常量 `0xb9011268`，`STR w9` 为 `0xb9011669`；三段例程分别接管原始 A/B/C 三条指令的宽高输入/写回职责。

以 **2560×1600** 为例，写入后实际回读字节（来自模拟器合成进程的实测，与蓝图完全一致）：

```text
CA 28B: 08408152 681201b9 09c88052 691601b9 01408152 02c88052 f366f217
CB 28B: 08408152 681201b9 09c88052 691601b9 01408152 02c88052 f966f217
CC 16B: 08408152 09c88052 88261d29 7b19d217
SA  4B: 08990d14
SB  4B: 03990d14
SC  4B: 83e62d14
```

共 `28 + 28 + 16 + 4 + 4 + 4 = 84` 字节。

### 4.3 写入与回读顺序

1. 从游戏 PID 的 `/proc/<pid>/maps` 中查找路径含 `libunity.so`、文件偏移为 `00000000` 的映射，取最高基址。
2. 用 `/proc/<pid>/mem` 随机读三处守卫字；任一不等于原值 → `fingerprint_mismatch`，不写。
3. 先写代码洞 A、B、C（使用 `printf '\x..' | dd of=/proc/<pid>/mem ... conv=notrunc`）。
4. 再写三处分支字（A、B、C）。
5. 回读三段代码洞原始字节与三个分支字，与期望字节逐一比对；全部一致才写 `applied_pid` 并报告 `applied`。
6. 后续巡检若同 PID 已是 `applied_pid`，只快速校验分支字并报告 `applied_already`，不重复写入；若分支字被恢复（如库重载），清除标记重新从守卫检查开始。

### 4.4 守护文件与状态

目录 `/data/adb/starbloom_hd`（权限 700）：

| 文件 | 作用 |
|---|---|
| `patchd.sh` | 守护脚本（应用从资产复制，权限 700） |
| `config` | 两行：目标宽、高；应用写入前已校验 480..4096 偶数，脚本再次校验 1..5 位数字、480..7680 偶数 |
| `daemon.pid` | 后台守护 PID，用于探针/重启/停用 |
| `applied_pid` | 当前配置下已通过回读校验的 PID |
| `mismatch_pid` | 已记录过指纹不匹配日志的 PID，防止每秒刷日志 |
| `status` | 守护原子写入（tmp → mv）：`ENABLED/TARGET_W/TARGET_H/GAME_RUNNING/PID/GAME_PKG/UBASE/PATCH/DETAIL/UPDATED` |
| `patch.log` | 仅记录实际写入、不匹配等事件（时间、PID、包名、基址、宽高、是否回读验证），不记录账号信息 |

应用探针脚本（经 Root 执行）在守护状态前附加实时字段：

- `ALIVE`：`daemon.pid` 是否存活；
- `CONFIG`、`TARGET_W/H`：直接读取当前 `config`；
- `LIVE_GAME_PID/PKG`：实时 `pidof` 白名单包；
- 随后输出最近一次 `status`。解析器优先采用实时字段；`ALIVE=0` 的旧状态文件绝不会被当成正在生效；在受限 Root 助手无法查看其他应用进程时，可用新鲜存活守护上报的 PID 作为回退。

### 4.5 配置、切换、恢复与开机

- **启用/切换**（`PatchManager.enable`）：停止旧守护 → 如请求则 `am force-stop` 白名单游戏包 → 复制最新 `patchd.sh` → 清除旧 `applied_pid/mismatch_pid/status` → 原子写 `config` → 后台启动守护 → 应用等待约 0.5 s 读取探针。游戏正在运行时 VM 会先弹确认，避免悄悄关闭游戏。
- **停用**（`PatchManager.disable`）：停止守护 → 如请求则关闭游戏 → 删配置、PID/状态标记 → 延迟再清一次状态防止退出竞态 → 应用取消通知并镜像关闭状态。
- **自动恢复**：探针发现 `CONFIG=1` 但守护不存活时，`pollOnce` 在 IO 线程调用 `ensureDaemonRunning` 重建守护；不会覆盖已存配置。该逻辑在冷启动/守护被杀的模拟器场景中验证。
- **开机恢复**：`BootReceiver` 只读取本机镜像 `patchEnabled`；仅已启用时在后台线程探测 Root 并启动守护，绝不自动开启新配置。

## 5. 状态机与安全决策

### 5.1 关键交互流程

```text
Root 探测（应用启动/手动刷新）
  ├─ 不可用 → 显示未授权；按钮引导刷新；官方精调仍可用
  └─ 已授权 → 探针一次 → 更新遥测与绿色/琥珀状态

主按钮（上下文相关）
  ├─ 已为所选档位生效且已安装游戏 → 直接启动游戏
  ├─ 未启用 / 所选与生效不同
  │    ├─ Root 未就绪 → 重新检测
  │    ├─ 未确认风险 → RiskConsentDialog →（勾选）继续
  │    ├─ 已拦截的版本不匹配 → 提示停用，不重写
  │    ├─ 游戏正在运行 → RestartGameDialog(ENABLE) → 取消 / 关闭并应用+启动
  │    └─ 写配置、启守护、更新遥测、启动游戏
  └─ 停用并恢复原厂
       ├─ Root 未就绪 → 重新检测
       ├─ 游戏正在运行 → RestartGameDialog(DISABLE) → 取消 / 停用并关闭游戏
       └─ 停守护、清配置、清遥测、取消通知
```

### 5.2 安全设计与理由

- **为什么硬编码三个守卫字而不是只看包名/版本号**：版本号可被热更新/渠道包绕过；直接核对将要覆盖的三条指令更接近真实兼容性。任一不符就绝不写。
- **为什么先写代码洞再改分支**：即使中途失败，未改动的调用点不会跳向不完整例程。
- **为什么完整回读**：`dd` 退出 0 不证明写入落在正确位置；回读实际字节才是可审计证据。写入成功但回读不一致仍标为 `write_failed`。
- **为什么不自动恢复原厂以外的任何东西**：不改 APK、不 root 安装模块、不常驻 root 监听器；只有用户明确启用后才有一个轻量 shell 守护。
- **为什么没有网络权限**：减少攻击面与隐私疑虑；应用不下载脚本、不远程更新偏移。
- **为什么日志去重**：指纹不匹配时若每秒写日志会长期膨胀并耗电；现在每 PID 只记录一次，并在 PID 变化或恢复后重新允许记录。

### 5.3 明确放弃的路线

| 路线 | 不采用的原因 |
|---|---|
| Shizuku/ADB `wm size` +密度超采样 | 对《星布谷地》无专属成功证据，只改系统逻辑显示，不保证内部 3D 分辨率；可能拉伸/触控异常或徒增合成负担 |
| 免 Root 修改版客户端/资源包 | 来源不可信、可能含恶意代码、需覆盖官方签名，风险最高 |
| 帧率/设备伪装/隐藏画质档 | 偏离“提高清晰度”目标；缺乏可靠证据；会扩大账号与稳定性风险 |
| 自动读取游戏画质设置并自动点按 | 需要无障碍或读取游戏私有数据，脆弱且侵入性高；改为透明的手动清单 |

## 6. 隐私与数据

- 应用权限仅 `POST_NOTIFICATIONS`（可选）与 `RECEIVE_BOOT_COMPLETED`（仅恢复已启用守护）；无 `INTERNET`、无存储/位置/通讯录等权限。
- `queries` 仅声明受支持的游戏包名，用于检测安装与取启动入口。
- SharedPreferences 保存：选定档位、风险确认、是否启用及其目标的镜像、已勾选精调项。Android 备份关闭（`allowBackup=false`）。
- 运行记录保存在内存中，最多 120 条，退出进程即消失；仅在用户主动点复制时写入剪贴板。

## 7. 已知限制

1. **实机有效性未验证**：真实 ARM64 游戏进程是否允许对 RX 页写入并执行注入例程、平板 GPU 的实际帧率/温度、不同 ROM 的 Root 策略与云控，都需要真实 Root 平板验证。模拟器的合成验证只覆盖守护的定位、守卫、写入、回读与恢复。
2. **版本绑定**：偏移只针对公开验证的 1.0.0(2020) `libunity.so`；12-11 后没有公开复测报告。若游戏替换了原生库，指纹闸门会拒绝写入，需要重新分析适配，不可直接改偏移或关校验。
3. **平台边界**：Android 8.0+；只面向 arm64 安卓平板；其他 ABI/模拟器真实游戏不做保证；iPad 不支持。
4. **性能不确定**：原生档对齐面板像素、超采样为 1.25×，都可能让原本压到较低分辨率才跑得动的游戏变卡或过热；提供均衡档与停用作为退路。
5. **Root 助手差异**：Magisk/KernelSU/APatch 的 `su` 参数、挂载命名空间、进程可见性存在差异；`RootShell` 做了常见回退，但不能覆盖所有越狱/厂商 Root 变体。
