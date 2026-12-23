# 《星布谷地》安卓官方 APK / `libunity.so` 定向静态验证报告

> 调研人：技术调研员（game-researcher）  
> 执行时间：2026-12-22 约 18:17–18:32（北京时间）；报告落盘 21:12  
> 范围：公开渠道获取官方安装包 → 提取 `libunity.so` → ELF 虚拟地址到文件偏移映射 → 核对 PlanetPerf 指令指纹与补丁目标 → 检查 12-11 后的社区反馈与移动端画质证据。  
> **全程只读静态分析：未安装、未运行任何 APK/工具，未修改游戏进程，未改动工程代码；工作区内只新增本文件。** 分析中间产物均放在系统临时目录 `%TEMP%\pp-research`。

---

## 0. 结论速览

| 问题 | 结论 |
|---|---|
| 是否拿到官方 APK？ | **拿到并分析了两份官方/准官方二进制**：① 国服 `com.miHoYo.Planet` 1.0.0(versionCode 2020)：从**腾讯应用宝页面内嵌的官方 CDN 地址**用 HTTP Range 分段提取了 APK 中央目录与 `libunity.so`（未下完整个 587 MB）；② 国际服 `com.HoYoverse.Planet` 1.0.0(2020)：从 APKPure 完整下载 XAPK（573,513,779 字节）。**两者 `libunity.so` 逐字节相同（SHA-256 一致）**。 |
| 引擎/版本 | 实测官方 `libunity.so` 含 `2022.3.43f1` 字符串，国际服 `globalgamemanagers` 头部也为 `2022.3.43f1`：**Unity 2022.3.43f1**（此前为高置信推断，现由实际二进制确认）。 |
| `libunity.so` 身份 | 大小 **26,887,816 字节**；SHA-256 `74c9c6632cbd1bd83fb26d1dad59bb18badd5be2c3f55b68229ea99129b2864a`；MD5 `ed0c328851a27310bac89f55a01e8bb0`；GNU build-id **`f377f1d57f0cf6c574252c38f4c12cc39b6b1800`**。 |
| 三处指令指纹是否仍匹配？ | **匹配 PlanetPerf 脚本的运行时校验值，但任务描述里的三个 32 位数值写法有字节序错误。** 实际内存字节/小端 u32 分别为 `01 0b 40 29`→`0x29400b01`、`61 12 41 b9`→`0xb9411261`、`96 56 1d 29`→`0x291d5696`。第二、三个与任务给出的 `0x611241b9/0x96561d29` 恰为字节反序（大端读法）；第一个实际为 `0x29400b01`，不是 `0x140b9429`。三者与 `watchdog.sh` 的 `rd32` 期望串 `29400b01/b9411261/291d5696` 完全一致。 |
| 三处原始指令是什么？ | `0x15b3d40`：`LDP w1, w2, [x24]`（`0x29400b01`）；`0x15b3d94`：`LDR w1, [x19, #0x110]`（`0xb9411261`）；`0xda0874`：`STP w22, w21, [x20, #0xe8]`（`0x291d5696`）。 |
| `0x191a160/0x191a1a0/0x191a280` 原始指令？ | **它们在文件里不是已有指令，而是紧邻可执行段末尾的“代码洞”页尾**：位于 RX `PT_LOAD[2]` 的 `p_filesz/p_memsz` 之外，但在该段最后一页 `[0x191a000, 0x191b000)` 的页对齐范围内。PlanetPerf 用 `/proc/<pid>/mem` 把生成的 ARM64 代码写到这里再跳转执行。静态上目标地址全部落在同一页内、三段代码互不重叠，设计自洽；**实际运行时是否可写/可执行仍需真机确认**（本轮未运行）。 |
| 12-11 后 PlanetPerf 是否有新反馈？ | **未找到任何 12-11 后“仍可用”或“已失效”的公开 issue/评论。** 上游仓库最后推送 2026-12-06，唯一开放项是 12-09 的 PR #1（非用户故障报告）。12-11/12-12 活跃的分叉 `stl25/PlanetPerf` 仅新增 45/48/50 FPS 档并改名 v2.4，**未改分辨率偏移**；但也没有声明在 12-11 后重新实测。 |
| 12-11 后的移动端画质证据 | B站 2026-12-11 有实机对比视频标题称“**手机端不同抗锯齿表现，SMAA 会让画质更清晰**”（BV15aCWzDE53）；另有 12-04/12-05 的移动端画质讨论视频。仍属玩家自测，且与“不要乱改 SMAA”的反面意见并存；**未找到官方推荐值**。从真实 `global-metadata.dat` 找到移动端低/中/高画质分档、同屏人数默认值，以及“分辨率百分比 / 目标屏幕高度 / 16:9 分辨率预算基准高度，限制移动端 BackBuffer 像素总量”等内部配置字段，为平板为何清晰度受限提供了新线索（属推断，见 §5）。 |

---

## 1. 获取渠道与结果

### 1.1 国服 `com.miHoYo.Planet`

| 渠道 | 尝试 | 结果 |
|---|---|---|
| **TapTap 页面** `https://www.taptap.cn/app/776320` | 移动 UA 抓取 HTML（Nuxt/RSC 数据） | 成功拿到官方安装包元数据：`identifier=com.miHoYo.Planet`、`apk_id=1087458`、`name=com.miHoYo.Planet-2020.apk`、`version_name=1.0.0`、`version_code=2020`、`native_code=[arm64-v8a]`、`size=587,637,256`、`md5=2e6018a84cce652ae3c8aa79a84fdb8d`。页面未直接暴露可下载 URL。 |
| TapTap API `/webapiv2/app/v6/detail` | 补 `X-UA` 后返回 200 | 返回应用详情（标题、版本 1.0.0、包名等），**不含 APK 下载地址**；猜测的 `/webapiv2/app/v6/download`、`/v5/download` 等路径均 404。未取得 TapTap CDN 直链。 |
| **腾讯应用宝** `https://sj.qq.com/appdetail/com.miHoYo.Planet` | 解析页面内嵌 `__NEXT_DATA__` | **成功找到官方 CDN 直链**：`http://imtt2.dd.qq.com/sjy.00009/sjy.00004/16891/apk/5E2992C57CD9626AE8D31521006090F3.apk?fsname=com.miHoYo.Planet_1.0.0.apk`；页面字段 `app_id=54745785`、`pkg_name=com.miHoYo.Planet`、`version_name=1.0.0`、`apk_size=587,645,448`、`md_5=5E2992C57CD9626AE8D31521006090F3`、`update_time=1796359704`（2026-12-04 12:48:24）。 |
| 应用宝 CDN 下载 | 无移动 UA 的首次请求返回 987 字节 JS 反爬页；带移动 UA + Referer + HTTPS 后支持 `Range`（206）。单连接约 120 KB/s，整包需约 80 分钟，**放弃整包**；改用 Range 只取 ZIP 中央目录（143,858 字节）→ 定位 `lib/arm64-v8a/libunity.so` → 8 路并行 Range 取回 11,795,523 字节 Deflate 数据并解压校验。 | **成功得到国服 `libunity.so`**：解压后 26,887,816 字节，SHA-256 `74c9…864a`，与 §2.2 国际服完全一致。未取得国服整包（其余 dex/assets 未下载），未验证整包签名证书；`libunity.so` 的 ZIP CRC/大小与解压结果一致。 |
| APKPure CN 包名 | `d.apkpure.com/b/APK/com.miHoYo.Planet`、`/b/XAPK/...`、`apkpure.com/cn/petit-planet/com.miHoYo.Planet` | 全部 404；APKPure 只有国际服包名 `com.HoYoverse.Planet`。 |
| APKCombo / APKFab | 页面与 downloader 端点 | 均 403（Cloudflare 类防护），未取得文件。 |

### 1.2 国际服 `com.HoYoverse.Planet`

| 渠道 | 尝试 | 结果 |
|---|---|---|
| APKPure 直链 `https://d.apkpure.com/b/APK/com.HoYoverse.Planet?version=latest` | 跟随重定向到 `data.winudf.com` | 得到 158,649,241 字节的 “APK”。解包发现只有 `classes*.dex`、`assets/bin/Data`、`global-metadata.dat` 等，**没有任何 `.so`**——是 base 分卷，不含原生库。SHA-256 `6e3ca9ea7cb3e3ed1fc441b5345bf6acad77d955bbc5d60f6dda7889108a2a71`。 |
| APKPure XAPK `https://d.apkpure.com/b/XAPK/com.HoYoverse.Planet?version=latest` | 完整下载 573,513,779 字节，解包成功 | 内含：`com.HoYoverse.Planet.apk`（base，158,649,241 B）、`config.arm64_v8a.apk`（168,310,756 B，原生库分卷）、`install_asset_pack.apk`（246,523,945 B）、`icon.png`、`manifest.json`。 |

APKPure `manifest.json`：`package_name=com.HoYoverse.Planet`、`version_code=2020`、`version_name=1.0.0`、`min_sdk_version=28`、`target_sdk_version=36`、`total_size=573,483,942`。  
`config.arm64_v8a.apk` SHA-256：`baf33661dbd8b15b8f8175a9c43178bc42ba09b0eb3913f269b3c2221bfce6e4`。其中原生库包括 `lib/arm64-v8a/libil2cpp.so`（474,082,256 B，未压缩）、`libunity.so`（26,887,816 B）、`libxlua.so`、`libAkUnitySoundEngine.so`、`libcri_ware_unity.so`、`libsophon.so` 等 22 个 `.so`，以及 `libpairipcore.so`、`libthemis.so` 等加固/保护库（仅列名，未分析其行为）。

> 说明：APKPure 是第三方镜像，非米哈游官方分发；但其国际服 `libunity.so` 与从腾讯应用宝（官方应用商店）CDN 取得的国服 `libunity.so` **哈希完全相同**，可互为交叉佐证。国际服 base 的 `globalgamemanagers` 头部实测含 `2022.3.43f1`。

### 1.3 时效性说明

- 截至 2026-12-22 抓取时，TapTap 页面数据、应用宝数据、APKPure 分卷清单显示的最新版本均为 **1.0.0 / versionCode 2020**；应用宝 APK 的 `update_time` 为 **2026-12-04 12:48:24**。
- 12-11 官网开启的是 1.0 版本「沐雪季：冬日得闲时」活动/赛季；无法仅凭公开静态资料排除 12-11 后通过热更新或重新签名替换了资源/库的可能。**本报告验证的二进制是 12-04 构建的 1.0.0(2020)**，与 PlanetPerf 作者标注的实测版本“游戏 1.0.0”一致。

---

## 2. `libunity.so` 身份与 ELF 结构

### 2.1 身份信息（国服、国际服相同）

| 属性 | 值 |
|---|---|
| 文件大小 | 26,887,816 字节（约 25.64 MiB） |
| SHA-256 | `74c9c6632cbd1bd83fb26d1dad59bb18badd5be2c3f55b68229ea99129b2864a` |
| MD5 | `ed0c328851a27310bac89f55a01e8bb0` |
| GNU build-id | `f377f1d57f0cf6c574252c38f4c12cc39b6b1800`（`.note.gnu.build-id`，NT_GNU_BUILD_ID，20 字节） |
| Android ident note | `r23b`、构建号 `7779620`（NDK 标识） |
| ELF 类型 | 64 位、小端、`ET_DYN`、`EM_AARCH64`（183），入口 `0x4807e0` |
| 内嵌 Unity 版本 | `2022.3.43f1`（`libunity.so` 中首次出现在文件偏移 `0x1564cb`，共 4 处；国际服 base 的 `globalgamemanagers` 头部同样为 `2022.3.43f1`） |
| 国服提取路径 | 应用宝 APK `lib/arm64-v8a/libunity.so`，local header 偏移 192,561,234，压缩数据 `[192,561,289, 204,356,811]`，Deflate 解压后大小 26,887,816 与 ZIP 目录一致 |
| 国际服提取路径 | APKPure XAPK → `config.arm64_v8a.apk` → `lib/arm64-v8a/libunity.so` |

### 2.2 程序头（决定虚拟地址→文件偏移）

| 段 | 类型/权限 | 文件偏移 `p_offset` | 虚拟地址 `p_vaddr` | 文件大小 `p_filesz` | 内存大小 `p_memsz` | 对齐 | vaddr−offset |
|---|---|---|---|---|---|---|---|
| 1 | PT_LOAD R | `0x0` | `0x0` | `0x47c7dc` | `0x47c7dc` | `0x4000` | `0x0` |
| 2 | PT_LOAD **R-X** | `0x47c7e0` | `0x4807e0` | `0x1499980` | `0x1499980` | `0x4000` | **`0x4000`** |
| 3 | PT_LOAD RW | `0x1916180` | `0x191e180` | `0x6b768` | `0x6b768` | `0x4000` | `0x8000` |
| 4 | PT_LOAD RW | `0x1981900` | `0x198d900` | `0x22220` | `0x136046` | `0x4000` | `0xc000` |

另有 PT_NOTE（含 `.note.android.ident` 0x270、`.note.gnu.build-id` 0x308）。关键节：`.text` vaddr `0x4807e0` off `0x47c7e0` size `0x1497ae8`；`.data.rel.ro` vaddr `0x191e180` off `0x1916180`；`.data` vaddr `0x198d900` off `0x1981900`；`.bss` vaddr `0x19afb40`。

**映射公式**：对代码段 `PT_LOAD[2]` 内任意虚拟地址 `VA`，文件偏移 `FO = VA − 0x4000`。PlanetPerf 的 `/proc/<pid>/maps` 取 `offset=00000000` 映射起点作为 `UBASE`，即运行时地址 = `UBASE + ELF虚拟地址`。

---

## 3. 指令指纹核对（核心结果）

### 3.1 三处校验点

| 名称 | ELF VA | 文件偏移（VA−0x4000） | 实际文件字节 | 按小端 u32 解码 | PlanetPerf `rd32` 期望串（`od -tx4`） | 任务给定“期望” | 判定 |
|---|---|---|---|---|---|---|---|
| `SA` / CHECK1 | `0x15b3d40` | `0x15afd40` | `01 0b 40 29` | **`0x29400b01`** | `29400b01` | `0x140b9429` | **脚本匹配；任务数值写法有误**（实际不是 0x140b9429） |
| `SB` / CHECK2 | `0x15b3d94` | `0x15afd94` | `61 12 41 b9` | **`0xb9411261`** | `b9411261` | `0x611241b9` | **脚本匹配；任务值是实际字节的大端读法** |
| `SC` / CHECK3 | `0xda0874` | `0xd9c874` | `96 56 1d 29` | **`0x291d5696`** | `291d5696` | `0x96561d29` | **脚本匹配；任务值是实际字节的大端读法** |

补充核验：

- 全文件搜索三组实际字节序列各命中一次（即唯一位置），没有第二份同字节序列。
- MrCashmere 分叉 PR #1 的测试夹具 `tests/watchdog.sh` 明确写入小端字面量：`word 0x15b3d40 '\001\013\100\051'`（八进制 → `01 0b 40 29`）、`word 0x15b3d94 '\141\022\101\271'`（→ `61 12 41 b9`），与实测字节一致。
- 原始 `watchdog.sh` 的 `rd32` 用 `od -An -tx4` 在 little-endian 上输出整数值 `29400b01/b9411261/291d5696`；PR 分叉改为 `od -tx1 | awk '{print $4 $3 $2 $1}'` 也得到同样字符串。因此 **PlanetPerf v2.3 与 v2.4 的校验逻辑在本二进制上全部通过**。

> 结论：**不能按任务里的 `0x140b9429/0x611241b9/0x96561d29` 去比较 LE u32**，否则前两/三项会误判。正确的小端 u32 是 `0x29400b01 / 0xb9411261 / 0x291d5696`；若写成十六进制字节串则是 `010b4029 / 611241b9 / 96561d29`。

### 3.2 三处原始指令（AArch64）

| 地址 | 原始字 | 汇编 | 语义 |
|---|---|---|---|
| `0x15b3d40` | `0x29400b01` | `LDP w1, w2, [x24, #0]` | 从 `[x24]` 一次加载一对 32 位值到 w1、w2（结合下文，是分辨率宽高来源之一） |
| `0x15b3d94` | `0xb9411261` | `LDR w1, [x19, #0x110]` | 从对象 `[x19+0x110]` 加载 32 位值到 w1；紧随其后 `0x15b3d98: LDR w2, [x19, #0x114]`（`0xb9411662`）加载配对的第二个值。两处偏移相邻 4 字节，符合 `Vector2Int(width,height)` 结构 |
| `0xda0874` | `0x291d5696` | `STP w22, w21, [x20, #0xe8]` | 把 w22、w21 两个 32 位值连续存到 `[x20+0xe8]`、`[x20+0xec]`（0xe8=232），即写回宽高对 |

相邻上下文佐证：`0x15b3d44: MOVZ w3,#1`；`0x15b3d9c: MOVZ w3,#1`；`0x15b3d48/0x15b3da0: MOV x0,x25`；`0x15b3d4c/0x15b3da8: BL 0x1919480`——三处均位于同一类“取分辨率→提交渲染配置”的代码路径。以上汇编由自写最小 AArch64 解码器核对位域，建议工程侧用 NDK `llvm-objdump` 再复核一次。

### 3.3 补丁写入目标 `0x191a160 / 0x191a1a0 / 0x191a280`

**严格按 `p_filesz/p_memsz` 查表，这三个地址不属于任何 PT_LOAD**：

- RX `PT_LOAD[2]` 覆盖 `[0x4807e0, 0x191a160)`；`0x191a160` 恰为它的排他上界。
- 下一个 RW `PT_LOAD[3]` 从 `0x191e180` 开始；中间 `0x191a160..0x191e180` 是段间空隙。
- 但运行时映射按 **0x1000 页** 对齐：`PT_LOAD[2]` 的最后一页是 `[0x191a000, 0x191b000)`。三个目标地址 `0x191a160`、`0x191a1a0`、`0x191a280` **全部落在这一页内**，即位于 RX 段向上取整的最后一页（`p_filesz` 之外的页尾填充区）。按文件偏移公式它们对应 `0x1916160 / 0x19161a0 / 0x1916280`，静态文件在该区域为 0 填充/数据区（至少观测到的前 16 字节全 0），并非已有代码指令。

**因此“原始指令”的准确回答是：不存在原始指令；它们是 RX 段最后一页的未用尾部（code cave）。** PlanetPerf 并不在已有指令上做等长替换，而是把三个注入例程写到页尾，再把三个调用点改成跳转。目标全部在同一页、彼此不重叠：

| 目标 | 原始内容 | PlanetPerf 生成代码占用 | 结束地址 |
|---|---|---|---|
| `CA=0x191a160` | 文件无后备（页尾填充） | 28 字节 | `0x191a17c` |
| `CB=0x191a1a0` | 同上 | 24 字节 | `0x191a1b8` |
| `CC=0x191a280` | 同上 | 16 字节 | `0x191a290` |

> 注意：Linux/bionic 链接器对 PT_LOAD 的最后一页通常会建立映射（可能含文件残余字节或零填充）。`/proc/<pid>/mem` 通过 ptrace 强制写可绕过 RX 写保护并触发 COW，因此该手法在原理上可行；但“该页运行时确实被映射、写入成功、CPU 能执行新代码、不被完整性校验拦截”只能由真机运行验证。本轮严格静态分析，未运行游戏，不能替代动态验证。

### 3.4 PlanetPerf 补丁语义还原（与原始指令逐条对应）

从 `watchdog.sh` 反推的补丁动作：

1. `SA=UBASE+0x15b3d40` 写 `0x140d9908` → `B 0x191a160`（跳到 CA）
2. `SB=UBASE+0x15b3d94` 写 `0x140d9903` → `B 0x191a1a0`（跳到 CB）
3. `SC=UBASE+0xda0874` 写 `0x142de683` → `B 0x191a280`（跳到 CC）
4. 先写 CA/CB/CC 负载，最后才发布分支指令（原版顺序是先写负载再改调用点；PR 分叉进一步显式分阶段并校验）。

以 2608×1200 为例（`mov_size(2608)=MOVZ #0xa30`，`mov_size(1200)=MOVZ #0x4b0`），注入代码解码为：

```asm
; CA @ 0x191a160  （接管原 LDP w1,w2,[x24]）
MOVZ w8, #0xa30
STR  w8, [x19, #0x110]      ; 写入目标宽
MOVZ w9, #0x4b0
STR  w9, [x19, #0x114]      ; 写入目标高
MOVZ w1, #0xa30
MOVZ w2, #0x4b0
B    0x15b3d44              ; 返回原 LDP 之后

; CB @ 0x191a1a0  （接管原 LDR w1,[x19,#0x110]）
MOVZ w8, #0xa30
STR  w8, [x19, #0x110]
MOVZ w9, #0x4b0
STR  w9, [x19, #0x114]
MOVZ w1, #0xa30
B    0x15b3d98              ; 返回原 LDR w2,[x19,#0x114] 处（重新载入已覆盖的 0x114 高值）

; CC @ 0x191a280  （接管原 STP w22,w21,[x20,#0xe8]）
MOVZ w8, #0xa30
MOVZ w9, #0x4b0
STP  w8, w9, [x20, #232]    ; 直接把宽高对写入渲染配置结构
B    0xda0878              ; 返回原 STP 之后
```

结论：**注入代码与原始三条指令的输入/输出语义完全对得上**——CA 强制 w1/w2 并同步 `[x19+0x110/0x114]`；CB 覆盖该宽高对再返回；CC 直接替换写回的宽高值。三个跳转全部回到原指令的下一条（SA→+4，SB→+4，SC→+4），无栈平衡问题。这说明 PlanetPerf 的分辨率补丁确为针对此版本 `libunity.so` 定制，而非泛用猜测；也解释了为什么它能以三处硬编码偏移工作。

### 3.5 帧率偏移（附带核验）

- `UBASE + 0x19a2fd0`：ELF VA `0x19a2fd0` 位于 RW `PT_LOAD[4]`（`.data`，vaddr `0x198d900`，vaddr−offset=`0xc000`），文件偏移 **`0x1996fd0`**。
- 静态初始 4 字节为 `ff ff ff ff`（小端 `-1`），周围为 0；符合 Unity `Application.targetFrameRate` 默认 `-1` 的存储特征。运行时游戏可能将其改为 30；PlanetPerf 每秒写入目标帧率整数（30=`0x1e`、60=`0x3c`、90=`0x5a`、120=`0x78`、144=`0x90`、165=`0xa5`、185=`0xb9`）。该地址在正常映射的 RW 数据段内，静态证据支持；同样未做运行时验证。

---

## 4. 12-11 更新后 PlanetPerf 的社区反馈/维护状态

核查时间：2026-12-22。对象：GitHub `ShuimoqingzhuAql/PlanetPerf` 及其 forks；Bilibili 公开搜索。

| 项目 | 结果 |
|---|---|
| 上游仓库最后推送 | **2026-12-06 02:51:14 UTC**（v2.3）；最新 Release 仍为 v2.3（12-06），10 stars、5 forks。 |
| 上游 issues / PR | 共 1 条开放项：**PR #1**（MrCashmere，2026-12-09 创建/更新，未合并，0 评论），标题《修复守护进程启停、游戏版本兼容性检查与帧率检测》。**没有任何 12-11 后的用户 issue 说“分辨率补丁失效/仍可用”。** GitHub 全站 issue/PR 搜索 “PlanetPerf” 只返回无关项目，无其他反馈。 |
| PR #1 内容 | 增加兼容性守卫：改用分段整数计算 64 位地址避免 awk 浮点精度丢失；在写入前核对官服 1.0.0 的三处指令指纹/当前帧率，仅允许有实测记录的官服 1.0.0 写入；B服/国际服保留启动与测帧；停止守护时清理配置；修正 Xposed 入口与测帧。PR 描述称“APK 已通过 v2/v3 签名校验，在 API 37 模拟器安装冷启动”，但这是**界面/安装测试，不等于真机游戏内分辨率验证**；且 PR 早于 12-11，无后续更新。 |
| `stl25/PlanetPerf` 分叉 | 2026-12-11 17:47 UTC 创建/提交，最后推送 **2026-12-12 13:24 UTC**；版本改名 **v2.4**。与上游差异仅 3 个提交：新增 45/48/50 FPS 选项、CI 使用预装 SDK。`watchdog.sh` 的差异只在帧率 case/写入字节；**分辨率三处校验、写入地址 `0x191a160/0x191a1a0/0x191a280` 一字未改**，README 仍沿用原“Redmi K90 Pro Max / 游戏 1.0.0 / 2608×1200 画面正常”的已验证表。可解读为维护者在 12-11 后仍保留该分辨率实现，但**没有“已在 12-11 后版本实测成功”的文字**，不能当作验证结论。 |
| 其他 forks（MrCashmere、qazlzl、gxy1110、kylemingli） | MrCashmere 最后提交 2026-12-09（兼容性修复，早于 12-11）；其余与上游同步在 12-06。 |
| Bilibili | 作者“水墨青竹Aql”相关视频仍为 12-05/12-06 发布；搜索“星布谷地 帧率工坊 更新”等未发现 12-11 后专门汇报 PlanetPerf 兼容性的新视频。12-05 视频热门评论仅 3 条可见（含“临时root可以吗”等），无更新后失效反馈；按时间排序的评论接口返回 -400，未能穷尽。 |

**综合判断**：截至 12-22，公开社区**没有**12-11 后 PlanetPerf 分辨率补丁仍可用的独立复现，也**没有**失效报告；上游维护停更在 12-06，分叉 v2.4 仅扩帧率档。静态上，我们验证了 **12-04 构建的 1.0.0(2020) 与补丁完全匹配**；如果 12-11 是热更新/资源更新而未替换 `libunity.so`，则补丁应仍能写入；若官方在 12-11 后替换了原生库，则必须重新核验 build-id/哈希与三处字节。**产品必须有版本指纹白名单（build-id 或三处字节校验）+ 不匹配即中止 + 一键恢复。**

---

## 5. 移动端画质/渲染精度的新证据

### 5.1 来自真实 `global-metadata.dat` 的内部字段（国际服 base，69,061,972 字节）

对 `assets/bin/Data/Managed/Metadata/global-metadata.dat` 做只读 UTF-8 字符串扫描（该文件为 IL2CPP 元数据，包含 C# 字符串字面量与编辑器工具描述；**不是官方文档，也不等于运行时最终取值**）：

1. **渲染分辨率预算相关字段/说明**（偏移约 59.57 MB 区域）：
   - `分辨率百分比`
   - `目标屏幕高度`
   - `配置模式`
   - `16:9 分辨率预算基准高度,限制移动端BackBuffer像素总量`
   - 邻近还出现 `miHoYo.HYG.Performance.Editor.PerformEditorUtility.GetPerformCast()`、`Key/Value/策略类型/目标 hop` 等性能配置编辑器字段。
2. **默认画质规则集**：`RendererPipeline`、`默认画质规则集`、`GradeData`、`选项类型`、`选项分级`、`GetGradeDropDown`、`ShaderKeyWord`、`RuleRow`、`选择条件`、`未命中时 Fallback 分级`、`规则列表`、`解析策略`、`Desc/value`。其中一条说明直译：“PC / Android / iOS 上实际策略由运行时代码覆盖；此处主要供其它平台或查阅。”——提示编辑器默认值可能被运行时覆盖。
3. **移动端三档画质确实存在**：`移动端低画质默认街市同屏人数`、`移动端中画质默认街市同屏人数`、`移动端高画质默认街市同屏人数`、`移动端低/中/高画质默认主岛同屏人数`，以及 FPC 低/中/高对应项。说明移动端有低/中/高预设，且不同档位有独立同屏人数默认值。
4. **抗锯齿/锐化相关内部命名**：`抗锯齿模式`、`设置/抗锯齿模式匹配`、`设置/抗锯齿选项是否是DLSS`、`抗锯齿锐化`、`抗锯齿`、`设置/画面设置是否打开`。其中“抗锯齿锐化”很可能是攻略站所称“锐度”的底层相关项；未提取到具体默认数值。

**推断（明确标注为假设，不是事实）**：游戏的移动端渲染分辨率很可能由“分辨率百分比 / 目标屏幕高度”计算，并受“16:9 基准高度 + BackBuffer 像素总量上限”约束。若该预算按 16:9 基准高度或固定像素总量封顶，则高分辨率、16:10/3:2 比例或大屏平板在物理像素增加时，内部渲染像素并不会同比例增加，表现为“角色/文字清晰但 3D 场景发糊/像被放大”。这能解释 Reddit iPad 与国内玩家“手机/平板糊”的观感，但**没有证据表明存在单独的‘平板低分辨率白名单’或固定为 720P**；具体百分比、目标高度、预算数值未从加密/序列化资源中提取，需运行时测量或进一步逆向导出的配置资产。

### 5.2 社区移动端实测/讨论（B站，仅标题/简介/数据，未观看）

| BV | 发布时间 | UP主 | 标题/简介 | 数据（抓取时） |
|---|---|---|---|---|
| **BV15aCWzDE53** | **2026-12-11 10:57** | 桃叽丸子 | 《【星布谷地】手机端不同抗锯齿表现，SMAA会让画质更清晰》；简介“-” | 播放 1,201，赞 38 |
| BV1E6kxzFEyZ | 2026-12-05 01:45 | 冰凝之水 | 《星布谷地手机端画质糊？设置抗锯齿可能会有效。》；简介：“手机端肯定没办法和PC端比画质，但试着设置一下没准有效呢？” | 播放 1,819，赞 24 |
| BV13MkYzNEGj | 2026-12-05 19:18 | Celia爱吃桃 | 《拯救星布谷地移动端画质》 | 播放 21,693，赞 488 |
| BV1zSknzmEgs | 2026-12-04 11:55 | 桃叽丸子 | 《【星布谷地】双端最大画质表现，手机端再提一提吧》 | 播放 71,394，赞 786 |
| 反面意见：BV1fYUKz9E3S | 12-04 公测前后 | — | 《星布谷地手游画质不要乱改SMAA啊喂！！》（仅标题） | — |

解读：

- **12-11 当天**有 UP 主发布手机端 SMAA vs 其他抗锯齿的对比，标题直接主张 SMAA 更清晰；结合 12-04/12-05 的同类讨论与 12-11 GameWith 攻略（TAA + 锐度 50 的通用推荐），可以认为“**抗锯齿模式与锐化是移动端玩家实际用来改善清晰度的官方设置项**”有较强旁证。
- 但“SMAA 一定更清晰/更好”仍是个人观感：存在“不要乱改 SMAA”的反面标题，且不同设备/版本可能有个体差异（闪烁、锯齿、性能）。建议应用把它做成 **TAA / SMAA 可切换 A/B 引导与截图对比**，而非写死推荐 SMAA。
- **未找到米哈游官方发布的“推荐画质设置/推荐锐度值/推荐抗锯齿”**；GameWith 的“画质高、渲染精度高、TAA、锐度 50”是第三方攻略建议，不是官方推荐。内部元数据也未给出可直接引用的官方推荐数值。
- 帧率方面：游戏 1.0.0 的 `.data` 目标帧率静态初值为 `-1`，但社区自 12-04 起持续发布“手机锁 30 帧/解锁 60/120 帧”内容，PlanetPerf 作者称默认/恢复 30 帧；静态初始值不 contradict 运行时锁定。该部分仍以运行时实测为准。

---

## 6. 对工程实现的直接建议（基于本轮静态验证）

1. **把 `libunity.so` 指纹白名单作为硬门槛**：首选 build-id `f377f1d57f0cf6c574252c38f4c12cc39b6b1800` 或 SHA-256 `74c9…864a`（对应 1.0.0/2020 国服与国际服）；运行时可在 `/proc/<pid>/maps` 找到 `libunity.so` 路径后只读计算哈希，或至少按 PlanetPerf 方式校验三处原始字 `0x29400b01 / 0xb9411261 / 0x291d5696` 与 FPS 初值合法性；**不匹配绝不写**。
2. **仅提渲染分辨率、不默认改帧率**：可以只移植 PlanetPerf 的 `patch_resolution` 三条调用点 + 三个 code cave 注入；跳过 `patch_fps` 与守护每秒写帧率，减少无关内存写入与功耗/反作弊暴露面。但注意若只写 CA/CB/CC 而不动 FPS，`0x19a2fd0` 保持游戏原值即可。
3. **写入顺序与原子性**：先写负载 CA/CB/CC，再写三个 B 跳转；若某步失败，尽量按原字回滚（原值已知：`0x29400b01 / 0xb9411261 / 0x291d5696`，目标页原始填充为 0，也可写回 0）。重启游戏后补丁自然消失（除非守护/重新注入）；必须提供“恢复”按钮与崩溃后不自动重复注入的安全模式。
4. **不要把 `0x191a160` 等当文件偏移**：ELF 中必须用虚拟地址；代码段 `FO=VA−0x4000`。写内存时用运行时地址 `UBASE+VA`。目标位于 RX 段最后一页的 `p_filesz` 之外，若未来版本 `.text` 大小变化导致该页尾部被真实代码占用，硬编码 cave 会破坏指令——因此 build-id/哈希校验比三处校验字更严格。
5. **分辨率目标值**：PlanetPerf 用 16 位 `MOVZ` 立即数，范围 1..65535，且宽高为整数；超宽/平板比例需自行决定是否保持设备宽高比、是否考虑 UI 缩放/文字渲染错误。社区匿名作者提醒“未测其他分辨率是否文本转换错误、功耗高”；作者仅公开验证 2608×1200（手机比例）。**平板原生分辨率/比例与高像素量（如 2800×1840、3000×2000）未经任何公开验证**，需小步测试并监控温度/帧率。
6. **保留官方设置精调助手**：引导“渲染精度=高、画质=高、锐度按偏好、TAA/SMAA 实机对比”，并明确它只改观感/上限内的质量，不等同于提高内部 BackBuffer 像素。
7. **合规**：官方 12-16 有外挂处理公示；Root 内存补丁违反用户协议/封号风险由用户明示承担。建议默认关闭/仅极客模式，不自动开机自启、不隐藏、不绕过反作弊。

---

## 7. 本轮未完成/待验证事项

- 未做真机或模拟器动态注入；代码洞页是否实际可写可执行、游戏是否有完整性校验、分辨率改变后的实际画面/文字/触控/功耗，均待真机小规模验证（建议备用机、测试账号）。
- 国服 APK 只提取了 `libunity.so`；未下载全部 587 MB，未验证其 APK 签名证书链，也未解包国服 `global-metadata.dat`（移动端设置字段来自国际服 base，但与国服 `libunity.so` 同哈希，预期同源）。
- 未取得 12-11 后重新分发的 APK；无法确认 12-11 是否替换了原生库。PlanetPerf 社区亦无 12-11 后实测报告。
- 未提取“分辨率百分比/目标屏幕高度/BackBuffer 预算”的具体数值；需要进一步分析配置资产（可能在加密/序列化资源中）或真机抓帧/GPU 计数。
- 未观看任何 B 站视频，仅使用公开 API 的标题、简介、播放/点赞与发布时间；SMAA 结论为社区观点，不是实测结论。

---

## 8. 关键来源与本地中间产物

### 8.1 来源

- TapTap 国服页面：https://www.taptap.cn/app/776320 （HTML 内嵌 RSC 数据；API `/webapiv2/app/v6/detail?id=776320&platform=android` + X-UA）
- 腾讯应用宝国服页面：https://sj.qq.com/appdetail/com.miHoYo.Planet （`__NEXT_DATA__` 内嵌 CDN 直链；APK 版本/大小/MD5/更新时间均来自该页面数据）
- APKPure 国际服：https://apkpure.com/cn/petit-planet/com.HoYoverse.Planet ；直链 `https://d.apkpure.com/b/XAPK/com.HoYoverse.Planet?version=latest`（最终重定向至 `data.winudf.com`）
- PlanetPerf：https://github.com/ShuimoqingzhuAql/PlanetPerf （GitHub API 读取 README、`assets/watchdog.sh`、commits、releases、forks、PR #1 及 files/comments）
- 分叉：https://github.com/stl25/PlanetPerf 、https://github.com/MrCashmere/PlanetPerf （raw README/watchdog、compare、PR #1）
- Bilibili 公开 API：`/x/web-interface/search/type`、`/x/web-interface/view`；视频地址 `https://www.bilibili.com/video/<BV号>/`
- GameWith 攻略（上一轮）：https://gamewith.ai/petitplanet/zh-hans/articles/best-settings

### 8.2 临时分析产物（不在工作区，仅本机 `%TEMP%\pp-research`）

- `dl\planet.xapk`（573,513,779 B，国际服 APKPure XAPK）；`dl\config.arm64_v8a.apk`（168,310,756 B）
- `dl\cn_cd.bin`（国服 APK 中央目录 143,858 B）、`dl\cn_lh.bin`、`dl\cn_lib_part_0..7.bin`（国服 `libunity.so` 压缩分片）
- `apkbase\libunity.so`、`apkbase\cn_libunity.so`（均 26,887,816 B，哈希相同）
- `apkbase\globalgamemanagers`、`apkbase\global-metadata.dat`（来自国际服 base APK）
- `elf_report.txt`、`insn_dump.txt`、`meta_grep.out`、`meta_runs.out`、`xapk_inspect.out` 等脚本输出

