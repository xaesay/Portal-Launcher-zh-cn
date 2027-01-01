# Portal Launcher

**English** · [简体中文](README.md) · [Tiếng Việt](README.vi.md)

> This is the upstream English README of Portal Launcher 1.3, kept for reference. This repository is the third-party Simplified Chinese fork maintained by 秀一同学: the primary description is [README.md](README.md), and the Chinese build is published in [this fork's Releases](https://github.com/xaesay/Portal-Launcher-zh-cn/releases). Screenshots under `docs/` show the Simplified Chinese fork.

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

## License

[GPL-3.0](LICENSE). You may use, change and share it. If you share a changed version, share its source too.

This is a personal project. It is not affiliated with or endorsed by Sony. PlayStation is a trademark of Sony Interactive Entertainment. Other names and icons belong to their owners. Use it at your own risk.
