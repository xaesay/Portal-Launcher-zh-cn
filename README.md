# Portal Launcher

**English** · [Tiếng Việt](README.vi.md)

> 本仓库是 **简体中文分支（第三方）**，由 秀一同学 维护，非原作者官方版本。说明见下方 [简体中文版（第三方分支）](#简体中文版第三方分支)。

A light home screen for a PlayStation Portal that runs Android. It is made for the big buttons and the wide screen of the Portal, and it is free.

![Home screen](docs/portal-home.jpg)

> [!IMPORTANT]
> This launcher is made for a Portal that already runs Android through **[Q-HEN by Andy Nguyen (TheOfficialFloW)](https://github.com/TheOfficialFloW/Q-HEN)**. It does not unlock the Portal and does not install Android. Do that first, by following the Q-HEN guide.

## What it does

- **One row of apps**, the last one opened comes first. Two tabs: Games and Media.
- **Pin** an app and it stays in front.
- **Library** with every app. You choose which ones the home screen shows.
- **Welcome screen** with the time and date when the Portal wakes on the home screen.
- **Quick controls**: volume, brightness, Bluetooth, Wi-Fi, button sounds, controller rumble and light, keyboard, background, updates.
- **Controller keyboard**: type in any app without touching the screen. Every key has its button, you can also point by tilting the Portal, and it comes in three sizes for typing by touch. English and Vietnamese (Telex), signs, accents and emoji.
- **Backgrounds**: the colour of the app, five scenes, or a picture of your own.
- **Your picture** in the corner: choose one of the cats or your own.
- **Battery notices** at 20% and when fully charged, while you are on the home screen.
- **Updates inside the app**: a red dot shows when a new version is out. Quick controls > Updates & about > Update. Nothing is downloaded before you press it, and Android asks before it installs.
- **English and Vietnamese**, following the language of the device.

It is about 130 KB, asks for no account, has no ads and collects nothing. It goes online only to ask GitHub for a newer version, once a day at most and only while the home screen is open. You can turn that off in **Updates & about**. What you type is never sent anywhere; the microphone key opens Google's own voice keyboard.

## Demo

### Controller keyboard

![Controller keyboard](docs/portal-keyboard.jpg)

| Emoji | Largest size, for touch |
| :---: | :---: |
| ![Emoji](docs/emoji.jpg) | ![Largest size](docs/keyboard-large.jpg) |
| **Keyboard menu** | **Quick controls** |
| ![Keyboard menu](docs/keyboard-menu.jpg) | ![Quick controls](docs/quick.jpg) |

### Home screen

| Library | Welcome screen |
| :---: | :---: |
| ![Library](docs/portal-library.jpg) | ![Welcome screen](docs/portal-welcome.jpg) |

| App menu | Updates & about |
| :---: | :---: |
| ![App menu](docs/app-menu.jpg) | ![Updates and about](docs/about.jpg) |

### Backgrounds

![Choose a background](docs/backgrounds.jpg)

| Sunset | Night mountains |
| :---: | :---: |
| ![Sunset](docs/portal-sunset.jpg) | ![Night mountains](docs/portal-mountains.jpg) |
| **Northern lights** | **Nebula** |
| ![Northern lights](docs/portal-aurora.jpg) | ![Nebula](docs/portal-nebula.jpg) |

The apps in the pictures only show how the row looks. They are not included: install the ones you use.

## Install

You do not need ADB or a computer.

1. On the Portal, open the [latest release](https://github.com/kyozxx/Portal-Launcher/releases/latest) and download `Portal-Launcher.apk`.
2. Open the file and install it. Android may ask you to allow installs from your browser.
3. Go to **Settings > Apps > Default apps > Home app** and choose **Portal Launcher**.

The welcome screen needs no setting: it appears by itself once Portal Launcher is the home app.

To go back, choose the old home app in the same place, or uninstall Portal Launcher.

### Turn on the controller keyboard

1. Open Quick controls and press **Controller keyboard**.
2. Android opens its list of keyboards: turn on **Portal Keyboard**. Android shows the same warning for every keyboard.
3. Go back and choose **Portal Keyboard**.

To use the old one again, press Options on the keyboard and choose **Use another keyboard**.

### Optional

- **Hide Android's three buttons under the keyboard:** they belong to the system. Choose gesture navigation in Android's settings and they are gone.
- **Turn screen off:** press the power sign beside your picture and allow it once. Android calls this a "device admin app"; the only right asked for is locking the screen. Turn it off again in Android's device admin settings before you uninstall the launcher.
- **Brightness:** open Quick controls, press Brightness and allow it once.
- **No lock screen after sleeping in another app:** Android shows its own lock screen there. To turn it off, set **Settings > Security > Screen lock** to **None**. The Portal then opens at once when the power button is pressed, also by accident.
- **A Remote Play app opens by itself at every wake:** the Portal's controller reconnects over USB at each wake, and some apps open on that signal. Portal Launcher takes that signal instead. The first time, Android asks which app to use for the USB device: choose **Portal Launcher** (Do not open an app) and **Always**. If you installed `Quiet-Pad.apk` from 1.0, uninstall it, it is now built in.

## Buttons

| Button | Action |
| :--- | :--- |
| Cross | Open |
| Circle | Back |
| Triangle, or Home on the home screen | Quick controls |
| Options, or hold an app | App menu: where it shows, info, uninstall |
| L1 / R1 | Games / Media |
| Up | Top bar: quick controls, settings, your picture, screen off |

Touch works everywhere too.

### On the keyboard

| Button | Action |
| :--- | :--- |
| Directions or left stick | Move, hold to run |
| Cross / Circle | Type / close |
| Square / Triangle | Delete / space |
| L1 / R1 | Move the cursor |
| L2 | Capital letter, twice for all capitals |
| R2 | Send, Search or Done |
| L3 / R3 | Emoji (in a chat) / letters, signs, accents |
| L3 + R3 | Point by tilting, from the middle of the keyboard |
| Options | Language, size, sounds, vibration, tilt direction |

## Good to know

- Tested on an original PlayStation Portal with Q-HEN and Android 15.
- The colour of the controller light can only be changed by the Light Bar tile of Q-HEN. Quick controls show the colour and open the tiles.
- Android 11 or later is needed. Pointing by tilting needs Android 12.
- **Google Play says the device is not certified?** That comes from Android on the Portal, not from this launcher. See [Play Protect Certification](https://github.com/TheOfficialFloW/Q-HEN#play-protect-certification-gms) in the Q-HEN guide.

## Build

You need a JDK (11 or later), Android build-tools 36.0.0 and platform `android-35`. There is no Gradle and no library.

```bash
export ANDROID_HOME=/path/to/android-sdk JAVA_HOME=/path/to/jdk
./build.sh            # out/portal-home.apk
```

## Credits

- [Q-HEN](https://github.com/TheOfficialFloW/Q-HEN) by Andy Nguyen (TheOfficialFloW), which makes Android on the Portal possible. Portal Launcher is a separate project and contains no code from it.
- Portal Launcher is made by [Kyozx](https://github.com/kyozxx).

## 简体中文版（第三方分支）

本仓库是 [kyozxx/Portal-Launcher](https://github.com/kyozxx/Portal-Launcher)（1.3，上游提交 `918b4e4`）的**第三方简体中文分支**，由 **秀一同学** 维护，不是原作者 Kyozx 的官方版本。作者署名与上游 `LICENSE`（GPL-3.0）完整保留；本分支的修改与新增同样按 GPL-3.0 发布，源代码即本仓库（发布 APK 对应的源码为 `v1.3-zh` 标签）。

### 修改内容

- **界面中文化**：首页、快捷面板、菜单、设置提示与「更新与关于」支持简体中文，跟随设备语言切换（中文 / English / Tiếng Việt）。
- **Portal 键盘支持中文拼音**：新增拼音输入模式，输入字母出现候选字词；数字键 `1–9` 或触摸选候选，空格 / 确定键提交高亮候选，退格删拼音字母，`L1` / `R1` 翻页。词库含常用词组并按字词频率排序。
- **系统输入法语言列表**：为 Portal 键盘声明「中文（拼音）」「English」「Tiếng Việt」三个输入法子类型，并与键盘菜单里的「输入方式」双向同步。
- **更新与关于**：作者行显示「作者：Kyozx  中文化：秀一同学」；在原 GitHub 地址按钮下方增加本仓库按钮 `github.com/xaesay/Portal-Launcher-zh-cn`（样式相同，点击可跳转）。
- **应用内更新**：检查更新改为查询本仓库的 Releases 最新发布页（`github.com/xaesay/Portal-Launcher-zh-cn/releases/latest` 的重定向得到 tag，再按 `Portal-Launcher-<版本>-zh.apk` 构造下载地址），不依赖 `api.github.com`（避免匿名 API 限流 60 次/小时被共享出口耗尽）；版本号比较支持 `1.3-zh` 这类后缀；「每天自动检查」默认关闭（可手动开启）。
- 版本号：`1.3-zh`（`versionCode 12`，上游 1.3 为 `versionCode 7`）。

### 安装

- 从本仓库 [Releases](https://github.com/xaesay/Portal-Launcher-zh-cn/releases) 下载 `Portal-Launcher-1.3-zh.apk`。
- **本 APK 使用自签证书签名，与官方版签名不同**：如果设备上装过官方版或其他版本，覆盖安装会失败（`INSTALL_FAILED_UPDATE_INCOMPATIBLE`），请**先卸载原版**再安装。
- **卸载会清除应用数据**（主屏设置、偏好、键盘设置等）。重装后如主屏幕被重置，请到「设置 > 应用 > 默认应用 > 主屏幕应用」重新选择 Portal Launcher；Portal 键盘可能需要在输入法设置里重新启用。
- 由于签名不同，官方版的应用内更新也不会覆盖本汉化版（系统会拒绝）；本分支的更新通过本仓库 Releases 检查。

### 构建

与上游相同：需要 JDK 11+、Android build-tools 36.0.0、platform `android-35`，无 Gradle、无第三方库。

```bash
export ANDROID_HOME=/path/to/android-sdk JAVA_HOME=/path/to/jdk
./build.sh            # out/portal-home.apk
```

`res/raw/pinyin.dat` 已随仓库提供；如需重新生成，见 [tools/README.md](tools/README.md)。

### 第三方数据与许可

拼音词库 `res/raw/pinyin.dat` 由以下公开数据生成，并非原创内容：

- [mozillazg/pinyin-data](https://github.com/mozillazg/pinyin-data) — MIT，© 2016 mozillazg（单字读音）
- [fxsjy/jieba](https://github.com/fxsjy/jieba) `dict.txt` — MIT，© 2013 Sun Junyi（字词频率）
- [CC-CEDICT](https://cc-cedict.org/) — CC BY-SA 4.0，© MDBG 与 CC-CEDICT 贡献者（词语拼音）

完整版权与许可文本及修改说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## License

[GPL-3.0](LICENSE). You may use, change and share it. If you share a changed version, share its source too.

This is a personal project. It is not affiliated with or endorsed by Sony. PlayStation is a trademark of Sony Interactive Entertainment. Other names and icons belong to their owners. Use it at your own risk.
