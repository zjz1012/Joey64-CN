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

## 汉化维护信息

- **上游主仓**：[JoeysRetroHandhelds/Joey64](https://github.com/JoeysRetroHandhelds/Joey64)
- **官方安装包下载**：[Upstream Releases](https://github.com/JoeysRetroHandhelds/Joey64/releases)（需 Android 10+ 64 位 ARM 设备）
- **语言文件位置**：
  - 英文原文：[`app/src/main/res/values/strings.xml`](app/src/main/res/values/strings.xml)
  - 简体中文：[`app/src/main/res/values-zh-rCN/strings.xml`](app/src/main/res/values-zh-rCN/strings.xml)（需同目录 `lang.xml` 中 `lang_translated` 为 `true`）
  - 繁體中文：[`app/src/main/res/values-zh-rTW/strings.xml`](app/src/main/res/values-zh-rTW/strings.xml)（需同目录 `lang.xml` 中 `lang_translated` 为 `true`）
- **当前汉化进度**：
  - 简体中文（PR #20）与繁體中文（PR #21）均已合并至上游 `main`；
  - 上游已发布版本 `v0.2.13` 安装包尚未包含中文，中文支持及应用内「设置 › 外观 › 语言」切换将随后续版本发布；
  - 本分支将持续跟进上游新增文案并回传 PR 至上游主仓。

## 项目简介

Joey64 是一款专为 Android 掌机（Retroid、Odin、AYN、Anbernic 等）设计的 Nintendo 64 模拟器，内置自研优化的 `joey64-core`（基于 Mupen64Plus-Next），主打手柄优先体验：

- **开箱自动适配设备**：根据 GPU 与驱动自动选择渲染器（Vulkan 下的 parallel-RDP 或 GLideN64）与内置驱动，并针对机型自动调优；
- **内置逐游戏修复**：按 ROM 校验自动匹配修复补丁、渲染器与配置（含 ROM Hack、原型版、自制程序与 64DD）；
- **更低延迟与更稳帧率**：优化帧步调与低延迟音频输出，支持 1–4 帧 Run-ahead；
- **掌机向联机对战**：支持局域网自动发现、房间码直连、自动端口映射（NAT-PMP / UPnP）与回滚式联机（最多 4 人）；
- **兼容 RetroArch**：直接读写 RetroArch（Mupen64Plus-Next）的存档与即时存档，支持导入 RetroArch 着色器预设（`.slangp`）与遮罩，也支持导入 M64Plus FZ 存档；
- **丰富外设与屏幕适配**：支持 Transfer Pak、64DD、麦克风语音游戏（《你好皮卡丘！》《电车向前走！64》等）、自动恢复存档，并适配 16:9、4:3、竖屏、双屏掌机副屏与 Android TV。

## 问题反馈与协作

如果你在使用中文界面时发现**漏翻、误译、排版截断或术语不统一**，欢迎在本仓库 [Issues](https://github.com/zjz1012/Joey64-CN/issues) 中反馈（附带截图或英文原文更佳），也可以直接提交 Pull Request 共同完善；翻译修改在整理核对后会统一向 [上游仓库](https://github.com/JoeysRetroHandhelds/Joey64) 提交 PR。

关于模拟器本身的功能问题或 Bug，请直接前往上游 [Issues](https://github.com/JoeysRetroHandhelds/Joey64/issues) 提交。

## 开源协议与致谢

感谢 [Joey's Retro Handhelds](https://github.com/JoeysRetroHandhelds) 打造了优秀的掌机 N64 模拟器。本仓库遵循原项目的 **GPL-3.0-or-later** 开源协议。
