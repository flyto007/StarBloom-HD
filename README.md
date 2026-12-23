# 星绘超清 · StarBloom HD

> 为安卓平板打造的《星布谷地》画质增强工具。  
> **官方设置精调（免 Root、零权限） + 原生超清引擎（Root 实验功能，只改游戏渲染分辨率）**

> [!WARNING]
> 本项目是非官方工具，与米哈游、PlanetPerf 作者均无从属或背书关系。  
> 「原生超清」需要设备已 Root，会修改游戏进程内存，**可能违反游戏用户协议，存在账号受限或封禁、发热、掉帧、闪退以及版本更新后失效的风险**。请只在备用账号/备用设备上尝试；珍惜主账号的玩家请直接使用免 Root 的「官方精调」。  
> 截至交付时，原生超清的核心写入链路只在 **x86_64 Android 模拟器 + 合成测试进程**上验证；**尚未在真实 Root 平板 + 真实《星布谷地》客户端上实机验证画面效果和帧率**。软件会在指令指纹不匹配时安全停止写入，但不保证在所有机型上有效或稳定。

[下载 APK（1.16 MiB）](dist/StarBloomHD-v1.0.0.apk) · [GitHub Releases](https://github.com/flyto007/StarBloom-HD/releases/tag/v1.0.0) · [完整源码包](https://github.com/flyto007/StarBloom-HD/releases/download/v1.0.0/StarBloomHD-v1.0.0-source.zip) · [使用指南](docs/USER_GUIDE.md) · [设计原理](docs/DESIGN.md) · [测试报告](docs/TESTING.md) · [第三方声明](THIRD_PARTY_NOTICES.md)

![星绘超清首屏](docs/assets/screenshots/boost.png)

## 它解决什么问题

《星布谷地》（Petit Planet，国服安卓包名 `com.miHoYo.Planet`）使用 Unity 2022.3.43f1。玩家社区长期反馈移动端、尤其是平板上的画面“像低分辨率小图被放大铺满”，即使把官方画质拉到最高仍可能偏糊。对官方 1.0.0 APK 的静态分析还发现，游戏的移动端渲染配置中存在“分辨率百分比、目标屏幕高度、限制 BackBuffer 像素总量”等字段（见 [APK 静态验证报告](docs/research-apk.md)）。

星绘超清提供两条互补路径：

| 路径 | 是否需要 Root | 改什么 | 有效性证据 | 适合谁 |
|---|---|---|---|---|
| **官方精调** | 不需要 | 指导你把游戏自带的「渲染精度 / 画质 / 锐度 / 抗锯齿」等调到更清晰组合 | 使用官方功能，确定能改善观感；无法突破游戏自己的内部分辨率上限 | 所有人，首选 |
| **原生超清（实验）** | 需要 Magisk / KernelSU / APatch 等 Root | 仅在游戏当前进程内，把内部渲染宽高改为按平板物理面板换算出的目标值 | 方案来自公开 PlanetPerf v2.3；本项目已确认官方 `libunity.so` 指令指纹匹配，并在模拟器合成进程上验证了真实写入字节与回读；**真实平板/真实游戏尚未实机确认** | 愿意承担风险的备用设备玩家 |

> 我们**没有**把通用的 Shizuku `wm size` / 修改密度方案作为卖点：公开检索没有任何《星布谷地》专属的成功证据，它只改系统逻辑显示尺寸，不等于提高游戏内部渲染分辨率，可能只是把低清画面拉大。

## 功能亮点

### 原生超清：为平板量身定做的渲染目标

- 自动读取平板 `Display.Mode` 的原生面板像素，统一换算为横屏、**偶数宽高**的目标分辨率。
- 三档可选（以 2560×1600 平板为例）：

| 档位 | 目标分辨率 | 像素量为面板的 | 说明 |
|---|---|---|---|
| 均衡 | 1920×1200 | 56% | 0.75×，更省电、更稳帧，适合中端芯片或长时间游玩 |
| **原生（推荐）** | **2560×1600** | **100%** | 对齐平板面板原生像素，直接针对“默认分辨率低”的痛点 |
| 超采样 | 3200×2000 | 156% | 1.25×，高于面板渲染再缩小，边缘更细；仅当目标仍 ≤ 4K 像素预算（8,294,400 像素）且 ≤ 4096 px 时可用 |

  其他面板会自动换算：例如 2880×1800 的超采样为 3600×2250（可用）；3048×2032 的超采样约 968 万像素，超出安全预算会被明确标为不可用；3840×2400 的原生档会等比例收敛到 4K 预算内。
- **只改分辨率**：不碰帧率、存档、资源、APK、系统显示设置；不提供设备伪装、自动操作或反作弊绕过。

### 安全护栏

- **风险确认弹窗**：首次开启必须阅读六条风险并手动勾选确认，方可点击继续。
- **三重原始指令指纹闸门**：只读检查 `libunity.so` 中三处原始指令字（唯一命中、已在官方 1.0.0 二进制上核对）；任一不符立即记为「版本指纹不匹配 · 已拦截」，**不写入任何字节**，并在界面禁用开启按钮直到你停用配置。
- **分阶段写入 + 84 字节完整回读**：先写三段代码洞（28 + 28 + 16 字节），再写三个分支指令（12 字节）；随后逐字节回读全部 84 字节，只有完全一致才报告「已生效 · 内存回读校验通过」。
- **Root 守护**：守护每秒巡检受支持的客户端；只在已开启时随机启动，开机后由 `BOOT_COMPLETED` 恢复同一守护；若守护意外停止，应用会自动尝试恢复。
- **可逆退出**：点「停用并恢复原厂」会停止守护、删除配置并清理状态；如游戏正在运行会先征得确认再关闭游戏，下次启动即恢复原厂渲染。
- **默认不启用、无网络权限**：应用不申请 `INTERNET`；无统计 SDK、无广告、无账号。风险确认、档位、精调进度与日志只留在本机。

### 官方精调：零权限、可立即尝试

- 8 项可勾选清单：画质预设、渲染精度、抗锯齿（SMAA/TAA 自行实机对比，不写死）、锐度、纹理质量、阴影/特效/着色器取舍、同屏人数、散热与供电。
- 进度圆环、双栏卡片、逐项保存；每项说明“为什么推荐”，不是空口号。
- 明确告知：设置来自第三方攻略与社区反馈，实际名称与档位以游戏内当前版本为准；调高画质会增加发热与耗电。

### 平板原生界面

- Jetpack Compose 深空星云风格，全中文界面；横屏平板为左侧工作台导航，窄屏自动切换底部导航。
- 引擎遥测一屏可见：Root 状态、物理面板、目标分辨率、守护进程、游戏 PID、三重指纹、写入校验状态与 `libunity` 基址。
- 运行记录可一键复制、清空；通知权限完全可选，只用于开启守护时显示低优先级状态提醒。

## 安装

- APK：[StarBloomHD-v1.0.0.apk](dist/StarBloomHD-v1.0.0.apk)（应用显示名称为「星绘超清」；Release 使用 ASCII 文件名以兼容各平台下载）
- 版本：`1.0.0`（versionCode 1），包名 `com.starbloom.hd`
- 系统要求：Android 8.0+（minSdk 26），targetSdk 35；在 Android 15 平板模拟器（2560×1600、320 dpi）验证界面
- 签名：APK Signature Scheme v2；证书 SHA-256 `c48000c8fa4c94016f79b647eb8d320578c5e4ebac973bc77209ec77b1718e18`
- APK SHA-256：`9a4531f32c017e80214b01589753cab8ae4273f62db32798156c07a96ab2f632`

安装方式（任选）：

```powershell
# 已连接开启 USB 调试的平板时
adb install -r dist\StarBloomHD-v1.0.0.apk
```

也可以把 APK 复制到平板后用文件管理器打开，按系统提示允许“安装未知应用”。发布的 APK 使用项目维护者持有的社区构建密钥签名，**私钥与口令不随公开仓库分发**；请只从本仓库 Releases 或上方校验和一致的渠道获取安装包。校验文件见 [SHA256SUMS.txt](dist/SHA256SUMS.txt)。完整可构建源码归档（含 Gradle Wrapper、文档与图标，不含签名密钥、本机缓存和 `local.properties`）发布在 [GitHub Releases](https://github.com/flyto007/StarBloom-HD/releases/latest)。

## 快速使用

### A. 先走安全路线（无需 Root）

1. 安装并打开星绘超清，进入「官方精调」。
2. 打开《星布谷地》的设置界面，按清单逐项调整：优先把「画质」与「渲染精度」设为高；抗锯齿在 SMAA / TAA 间按自己观感选择；锐度先试 50–65。
3. 回到星绘超清，点卡片打勾记录；卡顿时优先降低阴影、特效、着色器与同屏人数，尽量保住渲染精度与纹理。
4. 注意散热与供电，避免边充边玩或高温长时间高负载。

### B. 原生超清（仅限已 Root 的备用设备）

1. 确认平板已用 Magisk / KernelSU / APatch 完成 Root，并能正常授权应用。
2. 打开应用「原生超清」页，点击右上角刷新或等待自动检测，直到看到 **Root 已授权**。
3. 选择档位（建议先选「原生」），点击主按钮。
4. 首次会弹出风险告知：逐条阅读并勾选「我已知悉」后继续。若《星布谷地》正在运行，会先弹窗确认关闭并重启游戏；未保存的游戏进度可能丢失。
5. 应用写入配置并启动守护后会自动启动游戏。进入游戏世界约 1–3 秒后，可返回应用查看遥测：应显示 **已生效 · 内存回读校验通过**、游戏 PID 与 `libunity` 基址。
6. 结束游玩后回到应用点「停用并恢复原厂」，按提示关闭游戏并清理配置；**当前已写入的进程内存只会在该游戏进程退出后消失**。

更详细的状态说明、故障排查与卸载残留清理见 [docs/USER_GUIDE.md](docs/USER_GUIDE.md)。

## 界面预览

| 原生超清守护中 | 官方精调清单 |
|---|---|
| ![原生超清守护中](docs/assets/screenshots/engine-enabled.png) | ![官方精调清单](docs/assets/screenshots/tune.png) |

| 启用前风险确认 | 运行记录与诊断 |
|---|---|
| ![风险确认](docs/assets/screenshots/risk-dialog.png) | ![运行记录](docs/assets/screenshots/diagnostics.png) |

## 验证摘要与已知边界

**已经验证：**

- 官方 1.0.0(2020) 国服/国际服 `libunity.so` 逐字节相同：26,887,816 字节、SHA-256 `74c9c6632cbd1bd83fb26d1dad59bb18badd5be2c3f55b68229ea99129b2864a`、Unity 2022.3.43f1；三处原始指令字与 PlanetPerf v2.3 校验值完全一致（见 [静态验证报告](docs/research-apk.md)）。
- **29 个 JVM 单元测试全部通过**：平板分辨率档位换算与安全上限、指令指纹、ARM64 编码与载荷字节、状态解析、守护脚本与 Kotlin 蓝图一致性。
- **Release APK** 构建、R8 压缩、v2 签名校验、`zipalign` 校验通过；在 Android 15（API 35）平板模拟器安装并完成三页面交互、精调进度保存、风险弹窗、开启/停用、开机广播恢复守护等流程。
- **合成进程内存写入验证**：在模拟器用测试专用桩进程（包名 `com.miHoYo.Planet`，映射带正确三处指纹的合成 `libunity.so` 区域）运行真实的 `patchd.sh`：日志记录 `resolution 2560x1600 applied ... verified=readback`；`/proc/<pid>/mem` 回读的 84 字节与 `PatchBlueprint.kt` 的 2560×1600 载荷逐字节一致。
- **版本失配安全拦截**：把合成进程的第二个指纹字改成 `00000000` 后，守护记录 `guard word mismatch`、状态为 `fingerprint_mismatch`，界面显示「已安全拦截 · 版本不匹配」，不继续写入。

**尚未验证（请知悉）：**

- 没有在真实 Root 平板和真实《星布谷地》客户端上运行本软件；平板 GPU 是否能承受选定分辨率、实际帧率与温度、游戏是否对新写入的 ARM64 指令或完整性检查有反应，均需实机验证。
- 模拟器是 x86_64，无法执行注入的 ARM64 指令，只验证了真实守护的定位、指纹、写入、回读与恢复流程。
- 真实游戏运行中切换档位/停用时，「取消 / 确认并关闭游戏」弹窗已实现并在模拟器完成渲染验证；但测试用受限 Root 助手无法像真实 Magisk 那样终止另一应用的进程，因此「确认后自动关闭游戏进程」、以及真实游戏中的切换效果未完成实机验证。建议用户自行保存进度后再操作。
- 原生超清只面向国服/B服/国际服等 ARM64 客户端中的已匹配版本；命中不匹配会停止写入。无法保证任何账号安全、稳定性或画质收益。

完整环境、命令、原始字节与限制见 [docs/TESTING.md](docs/TESTING.md)。

## 从源码构建

需要 JDK 17+（本项目用 Microsoft OpenJDK 21 构建）与 Android SDK Platform 35、Build-Tools 35.0.0。NDK **不是**构建 APK 的必需项（应用没有自写 native 代码）。

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:ANDROID_HOME = "C:\path\to\android-sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

# 可选：把 local.properties 中的 sdk.dir 改成你的 SDK 路径；仓库已带 Windows 示例
.\gradlew.bat :app:testDebugUnitTest :app:assembleRelease --console=plain
```

- Gradle Wrapper 首次运行需要联网下载 Gradle 8.9。如果下载受限，可直接用本机已安装的 Gradle 8.9 执行同一任务；本交付 APK 就是用本机 Gradle 8.9 + JDK 21 构建的：

```powershell
gradle :app:testDebugUnitTest :app:assembleRelease --console=plain
```

- **签名说明**：公开仓库不包含签名密钥。未配置密钥时，`:app:assembleRelease` 仍可成功构建，产物为未签名的 `app/build/outputs/apk/release/app-release-unsigned.apk`；如需签名，请参考 [keystore.properties.example](keystore.properties.example) 创建自己的 `keystore.properties`（已被 `.gitignore` 忽略），配置后产物为 `app-release.apk`，使用你自己的密钥签名，与发布 APK 的签名不同。本仓库发布的已验证签名副本见 [dist/StarBloomHD-v1.0.0.apk](dist/StarBloomHD-v1.0.0.apk)。
- Windows 下项目路径含中文时，AGP 需要 `android.overridePathCheck=true`；已在 [gradle.properties](gradle.properties) 中设置。若测试任务的 JVM 工作进程在中文路径下报 `ClassNotFoundException`，可把仓库映射到纯 ASCII 路径（目录联接/子驱动器）后运行 `gradlew`，详见测试报告。
- 依赖：Android Gradle Plugin 8.7.3、Kotlin 2.0.21、Compose BOM 2024.12.01、Gradle 8.9、JDK 21；详见 [app/build.gradle.kts](app/build.gradle.kts) 与 [gradle 配置](settings.gradle.kts)。

## 项目结构

```text
星布谷地画面精细度优化/
├── app/
│   ├── build.gradle.kts                    # 应用构建、依赖、签名
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml          # 仅通知/开机广播权限 + 包可见性声明
│       │   ├── assets/patchd.sh             # 只改分辨率的 Root 守护（改编自 PlanetPerf，MIT）
│       │   ├── java/com/starbloom/hd/
│       │   │   ├── MainActivity.kt
│       │   │   ├── core/                    # ResolutionPlanner / PatchBlueprint / PatchStatus：纯 Kotlin，可单测
│       │   │   ├── data/SettingsStore.kt
│       │   │   ├── engine/                  # RootShell / PatchManager / BootReceiver
│       │   │   └── ui/                      # ViewModel、Compose 界面、主题、弹窗、通知
│       │   └── res/                         # 原创自适应图标、通知图标、主题
│       └── test/                            # 29 个 JVM 单元测试
├── docs/                                    # 用户指南、设计、测试、调研报告与截图
├── dist/                                    # 已签名 Release APK 与 SHA-256
├── scripts/generate_icons.py                # 原创图标生成脚本
├── keystore.properties.example              # 可选签名配置模板（真实密钥不入库）
├── gradlew / gradlew.bat / gradle/          # Gradle Wrapper 8.9
├── build.gradle.kts / settings.gradle.kts / gradle.properties
├── LICENSE / THIRD_PARTY_NOTICES.md / licenses/
├── README.md
```

## 文档与许可

- [用户指南](docs/USER_GUIDE.md)：两条路径的详细步骤、状态含义、恢复与卸载、故障排查
- [设计原理](docs/DESIGN.md)：分辨率规划、指令补丁蓝图、守护与状态机、安全决策、放弃的路线
- [测试报告](docs/TESTING.md)：29 项单测、静态验证、Android 15 模拟器端到端测试、回读字节原文与验证边界
- [游戏画质调研](docs/research-game.md) 与 [官方 APK 静态验证](docs/research-apk.md)：公开资料、证据等级与局限
- [第三方声明](THIRD_PARTY_NOTICES.md) 与 [PlanetPerf MIT 许可原文](licenses/PlanetPerf-LICENSE.txt)
- 本项目原创代码以 [MIT License](LICENSE) 发布；`patchd.sh` 的衍生部分同时遵循原始 PlanetPerf MIT 许可与版权声明。

**再次提醒**：原生超清是带有账号与设备风险的实验功能，不是官方解锁工具。若你只是想让画面更清楚、不想冒封号风险，请使用「官方精调」。
