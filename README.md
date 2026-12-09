<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="branding/joey64/out/joey64-wordmark-dark.svg">
    <img alt="Joey64" src="branding/joey64/out/joey64-wordmark.svg" width="60%">
  </picture>
</p>

<p align="center">
  <a href="https://joeysrh.link/discord"><img src="https://img.shields.io/badge/Discord-Join%20us-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Join the Discord"></a>
</p>

# Joey64（中文区分支）

> **语言切换**：**简体中文** | [English](README.en.md)

本仓库 Fork 自 [JoeysRetroHandhelds/Joey64](https://github.com/JoeysRetroHandhelds/Joey64)，是 **Joey64**（面向 Android 掌机的 Nintendo 64 模拟器）的**中文区维护分支**，致力于协助上游持续完善 **简体中文（`zh-rCN`）** 与 **繁體中文（`zh-rTW`）** 汉化工作。

> 原版英文说明请查看 [README.en.md](README.en.md)。

---

## 汉化维护与下载

- **上游主仓**：[JoeysRetroHandhelds/Joey64](https://github.com/JoeysRetroHandhelds/Joey64)
- **官方安装包下载**：[Upstream Releases](https://github.com/JoeysRetroHandhelds/Joey64/releases)（`v0.2.14` 起官方安装包已原生内置简/繁中文；需 Android 10+ 64 位 ARM 设备）
- **中文区抢先构建版**：[v0.2.14-zh.1（含最新 3,275 条 100% 汉化）](https://github.com/zjz1012/Joey64-CN/releases/tag/v0.2.14-zh.1)（独立签名，如已安装官方版请先备份存档再卸载安装）
- **语言文件位置**：
  - 英文原文：[`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml)（3,275 条可翻译词条）
  - 简体中文：[`app/src/main/res/values-zh-rCN/strings.xml`](app/src/main/res/values-zh-rCN/strings.xml)（同目录 `lang.xml` 中 `lang_translated` 为 `true`）
  - 繁體中文：[`app/src/main/res/values-zh-rTW/strings.xml`](app/src/main/res/values-zh-rTW/strings.xml)（同目录 `lang.xml` 中 `lang_translated` 为 `true`）
- **当前汉化进度**：
  - 简体中文（PR #20）、繁體中文（PR #21）及语言设置/VI 刷新率补全（PR #22）均已合并至上游主仓，随官方 **`v0.2.14`** 正式发布；
  - 上游 `v0.2.14` 之后新增的 20 条词条（报告 ID 与屏幕方向设置）已 100% 补齐并提交 [PR #23](https://github.com/JoeysRetroHandhelds/Joey64/pull/23) 等待上游合并。

## 项目简介与特色

Joey64 是一款专为 Android 掌机（Retroid、Odin、AYN、Anbernic 等）设计的 Nintendo 64 模拟器，内置自研优化的 `joey64-core`（基于 Mupen64Plus-Next），主打手柄优先、开箱即用体验：

- **开箱自动适配设备**：内置多套 Vulkan / Turnip 驱动，按 GPU 自动选择最快渲染器（Vulkan 下的 parallel-RDP 或 GLideN64）与驱动，崩溃时自动切换下一套；`0.2.14` 起 Adreno 与 Mali 均支持手动添加自定义 Vulkan 驱动；
- **内置逐游戏修复库**：按 ROM 校验自动匹配修复补丁、渲染器与配置（含 ROM Hack、原型版、自制程序与 64DD）；
- **更低延迟与更稳帧率**：画面比常规 Mupen64Plus 提前约 1 帧（~16 ms）呈现，支持独占低延迟音频、1–4 帧 Run-ahead、BFI 黑帧插入，以及逐游戏 **VI 刷新率（1500 / 2200）** 修复部分 PAL 游戏过场音画不同步；
- **掌机零配置 4 人回滚联机**：8 位房间码直连、局域网自动发现、自动 NAT-PMP / UPnP 端口穿透、无中转服务器，支持最多 4 人回滚联机；
- **生态与真外设打通**：直接读写 RetroArch（Mupen64Plus-Next）存档、即时存档、`.slangp` 着色器与遮罩，也支持导入 M64Plus FZ 存档；支持全员独立 Transfer Pak、64DD、离线语音识别（《你好皮卡丘！》《皮卡丘元气满满》《电车向前走！64》）；
- **防崩丢档与统一数据目录**：自动定期保存恢复存档，崩溃前强制落盘；存档、封面、材质包、自定义驱动与设置可统一保存在自选数据目录，重装自动找回；
- **全屏幕自适应与原生中文**：支持 16:9、4:3、竖屏、双屏掌机副屏与 Android TV，支持独立控制游戏与游戏库的屏幕方向，应用内「设置 › 外观 › 语言」一键切换简体/繁體中文。

---

## 官方掌机与游戏兼容性测试结论

以下为上游官方实际测试过并完成逐机型驱动、渲染器与参数调优的 Android 掌机列表（数据同步自上游 `README` 与官方测试库）：

| 掌机型号 | 芯片与 GPU |
|---|---|
| **AYN Thor** | Snapdragon 8 Gen 2, Adreno 740 |
| **AYN Odin 2 Portal** | Snapdragon 8 Gen 2, Adreno 740 |
| **AYN Odin 3** | Snapdragon 8 Elite, Adreno 830 |
| **AYN Odin 3 Portal** | Snapdragon 8 Elite, Adreno 830 |
| **Retroid Pocket Duo** | Adreno 722 |
| **Retroid Pocket Flip** | Unisoc T618, Mali-G52 |
| **Retroid Pocket 5** | Snapdragon 865, Adreno 650 |
| **Anbernic RG477M** | Dimensity 8300, Mali-G615 |
| **Anbernic RG 476H** | Unisoc T820, Mali-G57 |
| **Anbernic RG 55G1** | Qualcomm SG4250P, Adreno 613 |
| **Anbernic RG353P** | Rockchip RK3566, Mali-G52 |
| **KONKR Pocket Block** | MediaTek MT8786, Mali-G52 |

### 兼容性说明与查询
- **其他 Android 设备**：只要满足 **Android 10 及以上、64 位 ARM（arm64-v8a）** 均可安装运行，但上述 12 款机型以外的设备尚未由官方逐一实测，自动驱动/渲染器方案会按 GPU 家族匹配并自动避开不兼容驱动。
- **官方游戏兼容性列表**：前往 [Joey64 Game Compatibility List](https://joeysretrohandhelds.github.io/joey64-data/compat/) 查看每款 N64 游戏的实测状态、帧率表现（不锁帧前 150 秒测试，美/日版 60 fps、欧版 50 fps 即为全速）及推荐配置：
  - **Runs（可运行）**：通过脚本化游戏内测试（按键与参考画面比对），或已确认正常渲染 3D 场景；
  - **Starts（可启动）**：可正常绘制画面，但尚未观测到 3D 场景；
  - **Broken（异常）**：存在崩溃、卡死或画面错误（详情页附已知原因）；
  - **Not checked yet（未测试）**：尚未覆盖该游戏。

---

## 问题反馈与协作

如果你在使用中文界面时发现**漏翻、误译、排版截断或术语不统一**，欢迎在本仓库 [Issues](https://github.com/zjz1012/Joey64-CN/issues) 中反馈（附带截图或英文原文更佳），也可以直接提交 Pull Request 共同完善；翻译修改在整理核对后会统一向 [上游仓库](https://github.com/JoeysRetroHandhelds/Joey64) 提交 PR。

关于模拟器本身的功能问题或 Bug，请直接前往上游 [Issues](https://github.com/JoeysRetroHandhelds/Joey64/issues) 提交。

## 开源协议与致谢

感谢 [Joey's Retro Handhelds](https://github.com/JoeysRetroHandhelds) 打造了优秀的掌机 N64 模拟器。本仓库遵循原项目的 **GPL-3.0-or-later** 开源协议。
