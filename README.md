# Portal Launcher（简体中文版）

**简体中文** · [English](README.en.md) · [Tiếng Việt](README.vi.md)

> 本仓库是 [kyozxx/Portal-Launcher](https://github.com/kyozxx/Portal-Launcher) 的**第三方简体中文分支**，由 **秀一同学** 维护，不是原作者 Kyozx 的官方版本。修改内容与许可说明见下方 [简体中文版（第三方分支）](#简体中文版第三方分支)。

为运行 Android 的 PlayStation Portal 打造的轻量主屏幕。它针对 Portal 的大按键和宽屏设计，免费开源。

![主屏幕](docs/portal-home.jpg)

> [!IMPORTANT]
> 本启动器适用于已通过 **[Q-HEN（作者 Andy Nguyen / TheOfficialFloW）](https://github.com/TheOfficialFloW/Q-HEN)** 运行 Android 的 Portal。它不负责解锁 Portal，也不负责安装 Android，请先按 Q-HEN 指南完成。

## 功能

- **一行应用**：最近打开的应用排在最前。两个标签页：游戏和媒体。
- **置顶**：置顶某个应用后，它会一直排在最前面。
- **应用库**：列出机器上的全部应用，由你决定哪些显示在主屏幕、哪些隐藏不用；长按应用或按 Options 可选择显示位置。
- **游玩时长**：每个应用的名字下显示已玩 / 已用多久。
- **自定义图标和名称**：任意应用都可以换图标、改名字，也能恢复原样。
- **锁屏**：在 Portal 于主屏唤醒时显示时间与日期；锁屏背景和中间的解锁按钮图标都可以自选（7 种图标或自己的图片），也可以用自己的图片当背景，确认前会全屏预览。
- **快捷控制**：音量、亮度、蓝牙、Wi-Fi、按键音、手柄震动与灯光、键盘、背景、更新。
- **手柄键盘**：不用碰屏幕即可在任何应用里输入。每个按键都对应手柄上的按键，也可以倾斜 Portal 指向输入；另有三种尺寸供触屏输入。支持中文拼音、English，以及符号、变音字母和表情。
- **背景**：应用配色、五种静景、三种动态场景，或者你自己的图片；也可以使用其他应用的动态壁纸。打开「动态」后场景会动（默认关闭，离开主屏即停，省电模式下静止）。
- **角落里的头像**：可以选一只猫，也可以选自己的图片。
- **电量提醒**：在主屏时，电量降到 20% 以及充满时提醒。
- **应用内更新**：有新版时显示红点。打开「快捷控制 > 更新与关于 > 检查更新」。按下之前不会下载任何内容，安装前 Android 还会询问。
- **24 种语言**：跟随设备语言切换；本分支的简体中文为人工翻译。

安装包约 0.6 MB（其中大部分是拼音词库），不需要账号、没有广告、不收集任何数据。它只在主屏打开时联网向 GitHub 查询新版，每天最多一次，可在「更新与关于」中关闭。你输入的内容不会被发送到任何地方；麦克风键会打开系统自带的语音键盘（如果可用）。

## 演示

以下截图均来自本汉化版 1.4.2-zh。

### 手柄键盘

![手柄键盘](docs/portal-keyboard.jpg)

上图是在输入框里打 `nihao` 时的拼音候选。更多：

| 表情 | 最大尺寸，适合触屏 |
| :---: | :---: |
| ![表情](docs/emoji.jpg) | ![最大尺寸](docs/keyboard-large.jpg) |
| **键盘菜单** | **快捷控制** |
| ![键盘菜单](docs/keyboard-menu.jpg) | ![快捷控制](docs/quick.jpg) |

### 主屏幕

| 应用库 | 锁屏 |
| :---: | :---: |
| ![应用库](docs/portal-library.jpg) | ![锁屏](docs/portal-welcome.jpg) |

| 应用菜单 | 更新与关于 |
| :---: | :---: |
| ![应用菜单](docs/app-menu.jpg) | ![更新与关于](docs/about.jpg) |

### 背景

| 主屏幕背景 | 锁屏背景 |
| :---: | :---: |
| ![主屏幕背景](docs/backgrounds.jpg) | ![锁屏背景](docs/lock-backgrounds.jpg) |

解锁按钮可自选（挂锁、手柄、Portal、星星、播放、爱心、PS，或自己的图片）：

![解锁按钮](docs/unlock-button.jpg)

| 日落 | 夜山 |
| :---: | :---: |
| ![日落](docs/portal-sunset.jpg) | ![夜山](docs/portal-mountains.jpg) |
| **极光** | **星云** |
| ![极光](docs/portal-aurora.jpg) | ![星云](docs/portal-nebula.jpg) |

图片里的应用只用来展示应用行的样子，并未随启动器附带：请安装你常用的应用。

## 安装（简体中文版）

不需要 ADB，也不需要电脑。

1. 在 Portal 上打开本仓库的 [最新发布](https://github.com/xaesay/Portal-Launcher-zh-cn/releases/latest)，下载 `Portal-Launcher-1.4.2-zh.apk`。
2. 打开文件并安装。Android 可能会要求允许来自浏览器或文件管理器的安装；如果 Google Play 保护机制还没见过这个版本，先按 **仍要安装 / 扫描应用** 再安装。更新时也可能出现同样的提示。
3. 前往 **设置 > 应用 > 默认应用 > 主屏幕应用**，选择 **Portal Launcher**。

锁屏不需要设置：Portal Launcher 成为主屏应用后，它会在唤醒时自动出现。

要回到原来的桌面，在同一位置选择原来的主屏应用，或者卸载 Portal Launcher。

> [!WARNING]
> **关于签名**：本汉化版 APK 使用自签证书，与原版签名不同。如果设备上装过官方版或其他签名版本，覆盖安装会失败（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`），请**先卸载原版**再安装。卸载会清除应用数据（主屏设置、偏好、键盘设置等）；重装后如主屏幕被重置，请重新选择默认主屏应用，Portal 键盘也可能需要在输入法设置中重新启用。

### 开启手柄键盘

1. 打开快捷控制，按 **手柄键盘**。
2. Android 会打开键盘列表：开启 **Portal 键盘**。Android 对每个键盘都会显示同样的警告。
3. 返回并选择 **Portal 键盘**。

要换回原来的键盘，按键盘上的菜单键（Options），选择 **切换其他输入法**。

### 可选设置

- **隐藏 Android 键盘下方的三个按键**：它们属于系统。在 Android 设置里选择手势导航，它们就不会再出现。
- **关闭屏幕**：按头像旁边的电源图标并允许一次。Android 称之为「设备管理应用」，它只申请锁屏这一项权限。卸载前请先在 Android 的设备管理设置里关闭它。
- **亮度**：打开快捷控制，按「亮度」并允许一次。
- **在其他应用里休眠后不想看到锁屏**：Android 会显示自己的锁屏。要关闭它，把 **设置 > 安全 > 屏幕锁定** 设为 **无**。这样按下电源键时 Portal 会立刻亮屏（误触也会）。
- **每次唤醒都自动打开某个 Remote Play 应用**：Portal 的手柄每次唤醒都会通过 USB 重连，有些应用会因这个信号自动打开。Portal Launcher 会接管这个信号。第一次时 Android 会询问用哪个应用处理该 USB 设备：选择 **Portal Launcher**（不打开应用），再选 **始终**。如果你装过 1.0 的 `Quiet-Pad.apk`，请卸载它，该功能现已内置。

## 按键

| 按键 | 主屏幕 | 键盘 |
| :--- | :--- | :--- |
| Cross / Circle | 打开 / 返回 | 输入 / 关闭 |
| Square | | 删除 |
| Triangle | 快捷控制 | 空格 |
| Options | 应用菜单 | 键盘菜单 |
| L1 / R1 | 游戏 / 媒体 | 移动光标（拼音输入时翻候选页） |
| L2 / R2 | | 大写 / 发送 |
| L3 / R3 | | 表情 / 字母、符号、变音字母 |
| L3 + R3 | | 从键盘中部开始，倾斜设备指向输入 |
| 上方向键 | 顶栏：快捷控制、设置、头像、关闭屏幕 | |

触摸在任意位置同样有效；长按应用打开应用菜单。

### 键盘与拼音输入

键盘菜单（Options）里可以切换输入方式（English / 中文拼音）、键盘大小、按键音、震动、倾斜方向。拼音输入：直接按字母键，候选栏会显示候选字词；数字键 `1–9` 或触摸选词，空格 / 完成键提交高亮候选，退格删除拼音字母，`L1` / `R1` 翻页。更多键盘操作见上表右列。

## 须知

- 已在通过 Q-HEN 运行 Android 15 的原版 PlayStation Portal 上测试。
- 手柄灯的颜色只能通过 Q-HEN 的 Light Bar 磁贴修改；快捷控制会显示当前颜色并打开磁贴。
- **游玩时长**从在这里打开应用开始算，到返回或息屏为止；无法分辨 Remote Play 里玩的是哪个游戏。
- **动态背景**在主屏打开时会更耗电。默认关闭，打开其他应用即停，省电模式下静止。
- **翻译**：本分支的简体中文为人工翻译，覆盖全部界面文字；上游其他语言（除英、越、葡语外）的翻译尚未经母语者校对。
- 需要 Android 11 或更高版本；倾斜指向输入需要 Android 12。
- **Google Play 提示设备未认证？** 这来自 Portal 上的 Android 本身，不是本启动器的问题。参见 Q-HEN 指南中的 [Play Protect Certification](https://github.com/TheOfficialFloW/Q-HEN#play-protect-certification-gms)。

## 构建

与上游相同：需要 JDK（11 或更高）、Android build-tools 36.0.0 和 platform `android-35`。没有 Gradle，也没有第三方库。

```bash
export ANDROID_HOME=/path/to/android-sdk JAVA_HOME=/path/to/jdk
./build.sh            # out/portal-home.apk
```

`res/raw/pinyin.dat` 已随仓库提供；如需重新生成，见 [tools/README.md](tools/README.md)。界面文字在 `res/raw/words.tsv`（第一列是英文键，`zh` 列是本分支的人工简体中文），可用 `python3 check-words.py` 检查是否有遗漏词条。

## 致谢

- [Q-HEN](https://github.com/TheOfficialFloW/Q-HEN)，作者 Andy Nguyen（TheOfficialFloW），让 Portal 运行 Android 成为可能。Portal Launcher 是独立项目，不包含它的代码。
- Portal Launcher 原作者：[Kyozx](https://github.com/kyozxx)。
- 巴西葡萄牙语翻译：[juliosflores](https://github.com/juliosflores)。
- 简体中文版（本仓库）：秀一同学。

## 简体中文版（第三方分支）

本仓库是 [kyozxx/Portal-Launcher](https://github.com/kyozxx/Portal-Launcher) 的**第三方简体中文分支**，由 **秀一同学** 维护，不是原作者 Kyozx 的官方版本。当前版本基于上游 **1.4.2**（上游标签 `v1.4.2`，提交 `98158c0`）。原作者署名与上游 `LICENSE`（GPL-3.0）完整保留；本分支的修改与新增同样按 GPL-3.0 发布，源代码即本仓库（发布 APK 对应的源码为 `v1.4.2-zh` 标签）。

原版英文说明保留在 [README.en.md](README.en.md)，越南语说明保留在 [README.vi.md](README.vi.md)。

### 修改内容

- **界面中文化**：把上游 `res/raw/words.tsv` 的 `zh` 列整体替换为人工简体中文译文（122 条全部覆盖，含 1.4 新增的动态背景、锁屏、解锁按钮、游玩时长、自定义图标名称、隐藏应用等文字）；应用名称与输入法标签在 `res/values-zh/strings.xml`。不改变上游的多语言机制，简体中文直接随设备语言生效。
- **Portal 键盘支持中文拼音**：在 1.4.2 的键盘代码上保留并移植了拼音输入模式——输入字母出现候选字词；数字键 `1–9` 或触摸选候选，空格 / 完成键提交高亮候选，退格删拼音字母，`L1` / `R1` 翻页。词库含常用词组并按字词频率排序；键盘菜单的「输入方式」与安卓输入法语言列表的「中文（拼音）/ English」两个子类型双向同步；用不上的越南语 Telex 输入模式及其输入法子类型已移除。
- **关于页**：上游的 GitHub 与 Discord 按钮替换为 **夸克网盘**（`https://pan.quark.cn/s/d1d160eed6ac`）与 **百度网盘**（`https://pan.baidu.com/s/1CWB2uJsHAnFAsZUvrWjt1Q?pwd=k46i`），右侧二维码换成 **PSPortal 交流群**（QQ 群，扫码链接 `https://qm.qq.com/q/91tlHc8CFW`）并标注「PSPortal交流群」。简体中文界面下为 5 个按钮（检查更新、每天自动检查、夸克网盘、百度网盘、本分支仓库），署名增加「中文化：秀一同学」；其他语言为 4 个按钮布局。
- **应用内更新**：检查更新改为读取本仓库 Releases 最新发布页（`github.com/xaesay/Portal-Launcher-zh-cn/releases/latest` 的重定向得到 tag，再按 `Portal-Launcher-<版本>-zh.apk` 构造下载地址），不依赖 `api.github.com`（避免匿名 API 限流 60 次/小时被共享出口耗尽）；版本号比较支持 `1.4.2-zh` 这类后缀；「每天自动检查」默认关闭（可手动开启）。
- 版本号：`1.4.2-zh`（`versionCode 14`，上游 1.4.2 为 `versionCode 11`）。
- 与上游同步方式：上游每次发版后把 `upstream/main` 合入 `zh-cn`，冲突集中在 `src/Home.java`（关于页布局）、`src/Keys.java`（拼音模式）、`res/raw/words.tsv`（`zh` 列）与 `README.md` / `docs/`。

### 第三方数据与许可

拼音词库 `res/raw/pinyin.dat` 由以下公开数据生成，并非原创内容：

- [mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data) — MIT，© 2016 mozillazg（单字读音）
- [fxsjy/jieba](https://github.com/fxsjy/jieba) `dict.txt` — MIT，© 2013 Sun Junyi（字词频率）
- [CC-CEDICT](https://cc-cedict.org/) — CC BY-SA 4.0，© MDBG 与 CC-CEDICT 贡献者（词语拼音）

完整版权与许可文本及修改说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 许可

[GPL-3.0](LICENSE)。你可以使用、修改和分享；如果你分享修改后的版本，请同时提供源代码。

这是一个个人项目，与 Sony 无关，也未获 Sony 认可。PlayStation 是 Sony Interactive Entertainment 的商标；其他名称和图标归各自所有者所有。使用风险自负。
