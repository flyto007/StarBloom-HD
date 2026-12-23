# 第三方组件与致谢

星绘超清是非官方、独立的开源实验项目，与米哈游、PlanetPerf 作者均无从属或背书关系。

## PlanetPerf v2.3（MIT License）

- 项目：PlanetPerf — 星布谷地 Android 运行时帧率与渲染分辨率工具
- 作者：ShuimoqingzhuAql
- 来源：https://github.com/ShuimoqingzhuAql/PlanetPerf
- 参考版本：v2.3（main 分支，最后推送 2026-12-06）
- 许可全文：[licenses/PlanetPerf-LICENSE.txt](licenses/PlanetPerf-LICENSE.txt)

本应用使用了以下受 MIT 许可的公开工作，并在其基础上做了独立改写：

1. `app/src/main/assets/patchd.sh` 的“定位 `libunity.so` → 读取 `/proc/<pid>/maps` → 校验 `libunity.so` 三处原始指令字 → 经 `/proc/<pid>/mem` 写入分辨率例程”思路、偏移量与 ARM64 指令编码方式，改编自 PlanetPerf v2.3 的 `assets/watchdog.sh`。
2. 本应用**没有包含任何帧率修改代码**。改写后的守护仅保留分辨率路径，并新增：配置参数白名单校验、代码洞/分支分阶段写入、代码洞与分支字的完整回读校验、不匹配只记录一次的防刷屏日志、以及开机/异常后的守护恢复支持。
3. `core/PatchBlueprint.kt`、`engine/PatchManager.kt`、`engine/RootShell.kt`、`engine/BootReceiver.kt`、全部 Compose 界面、平板分辨率规划器、官方精调清单、构建与测试脚本均为本项目独立实现。

PlanetPerf README 同样声明：修改游戏进程内存可能违反用户协议，存在封号/账号受限、过热与兼容风险；本应用保留并强化了这些风险告知。

## 界面与图标

应用图标、品牌图案与界面背景均由 `scripts/generate_icons.py` 及 Compose 代码原创生成，不包含米哈游的美术资源或游戏截图。当设备已安装游戏时，应用界面仅通过 Android PackageManager 读取并显示已安装应用自身的图标与名称，这些内容不会随本应用分发。

## 公开资料

官方精调建议整理自以下公开资料，仅作观感优化参考，不代表米哈游官方推荐：

- GameWith《星布谷地》推荐设置与画质设置攻略（第三方攻略站）
- Reddit r/PetitPlanet 社区关于移动端/平板画面清晰度的公开讨论
- 什么值得买（SMZDM）社区玩家体验文章（搜索摘要）
- Bilibili 玩家对 SMAA/TAA 的实机比较讨论（仅作为“存在争议、建议自行对比”的依据）

原生超清的核心二进制事实来自对官方 1.0.0 APK 中 `libunity.so` 的静态分析；详细来源、哈希与方法见 [docs/research-apk.md](docs/research-apk.md)。

## AndroidX / Jetpack Compose / Material

界面构建使用了 AndroidX、Jetpack Compose、Material Components 及 Kotlin 协程等开源库，均按其各自 Apache-2.0 或兼容许可使用。具体依赖版本见 `app/build.gradle.kts`。
