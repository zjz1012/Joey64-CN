# Joey64-CN 开发与验证

上游 v0.2.12（应用提交 `1fdf3251`，2026-12-01 发布）为中文分支基线。当前测试构建使用 `0.2.12-cn.2`。保留 Joey's Retro Handhelds 的署名、LICENSE、应用内第三方许可与对应源码。发行时提供本分支确切提交及其构建所需的对应源码，不打包 ROM 或 BIOS。

## 构建

使用 Gradle Wrapper 8.14.3、AGP 8.13.2、Kotlin 2.2.21、Android SDK 36、NDK 27.3.13750724 和 CMake。目标设备为 Android 10 以上的 ARM64，前端使用 Compose Material 3。设定 Android SDK 路径后运行：

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:checkBundledFiles :app:assembleRelease
```

完整 APK 还需要 joey64-core 的 `b5c6cef9f645c2d7232082309daa0c00f5a7884e`、librashader、libc++、Vosk 和 Vulkan 驱动包。参见 `core-version.txt`、`devtools/bundle-core.sh`、`devtools/build-librashader.sh`、`devtools/fetch-vosk.sh` 和 `devtools/drivers/bundled.json`。Release 校验会拒绝缺少或哈希不符的文件。版本时间戳进 APK，构建成功与字节级一致是两件事。没有 ScreenScraper 开发者凭据的本地构建缺少对应封面服务功能。发行签名配置使用本机忽略文件和独立密钥。

## 应用身份与兼容性验证

官方包为 `com.joeysretro.joey64`。中文分支的 applicationId 为 `io.github.zjz1012.joey64cn`，保留 Kotlin namespace 及 JNI 类名。FileProvider 的 authorities 由清单 applicationId 与调用方 packageName 生成。第三方前端的显式组件需指向新包 ID 和原 MainActivity 类名，验证 SAF 的 content URI 读取授权。两个应用的内部数据独立，先备份，再测试用上游备份恢复或用户选择的数据文件夹导入；分别检查即时存档和电池存档。更新器使用 `zjz1012/Joey64-CN` 的 GitHub 发布源，中文发行 APK 命名为 `Joey64-CN-0.2.12-cn.1.apk`。版本比较先按上游三段数字，再按 CN 修订号。发行签名和升级安装仍需验证。

## 翻译与测试

默认英文资源放在 values，简体中文放在 values-zh-rCN。提交由 GitHub Actions 运行 `python3 devtools/check-cn-strings.py` 与 `python3 devtools/extract-cn-catalog.py --against <base>`。本地排查未资源化文案优先运行 `python3 devtools/extract-cn-catalog.py --out catalog.json`（按 `direct`/`model`/`review` 分级），再结合 `devtools/cn-catalog-rules.json` 逐屏核实。游戏标题、ROM 文件名、设置键和核心参数值保留原始数据。术语：Library＝游戏库，Save state＝即时存档，Load state＝读取即时存档，Saves＝存档，Renderer＝渲染器，Expansion Pak＝内存扩展卡，Hardcore＝硬核模式。

官方版曾在 Retroid Pocket Duo Lite Plus 上验证首次启动。中文分支的 GitHub Actions 在 Android 35 模拟器上各跑一次简体中文与英文。脚本通过实际页面导航检查首次启动、设置九个标签、材质包、手柄及快捷键、联机和成就；登录后页面使用调试模拟账号。暂停菜单及存档选择器使用调试入口渲染正式界面组件，测试不加载 ROM。构建会保留截图和界面文字，全部断言通过后上传测试 APK。检查 Android 13+ 的应用语言入口、中文/英文/跟随系统，及 Android 10–12 的系统语言回退。使用合法自备或自制的测试 ROM，在 16:9、4:3、窄屏和电视布局检查游戏库、首次启动、标签页、帮助面板、暂停菜单的中文缺字、截断和字号。用方向键、A/B、肩键遍历焦点，再核对存读档、恢复游戏及第三方前端启动。未验证项不得视作通过。

上游 v0.2.12 的小副屏适配指当前窗口变窄时调整网格和设置布局。源码未发现将游戏画面或暂停菜单主动分配到另一块屏幕的入口。Duo Lite Plus 上的官方启动检查中，Joey64 出现在主屏，副屏保留系统启动器。双屏设备的汉化验收按实际显示 Joey64 的窗口进行。

同步上游时先 fetch upstream 的标签，为新正式版本建独立 CN 分支，移植汉化提交并逐屏复核新增文案、资源覆盖、发行身份和二进制依赖哈希。
