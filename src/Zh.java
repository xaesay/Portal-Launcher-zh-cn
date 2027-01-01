// Added by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
// Copyright (C) 2027 秀一同学. Licensed under GPL-3.0 (see LICENSE).
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn
package com.kyozx.portalhome;

import java.util.*;

/** Chinese UI strings, chosen by the device language like the Vietnamese and English ones. */
final class Zh {
  private Zh() {}

  static boolean isZh() { return "zh".equals(Locale.getDefault().getLanguage()); }
  static boolean isVi() { return "vi".equals(Locale.getDefault().getLanguage()); }

  /** The Chinese text for an English one, or the English itself when there is none. */
  static String of(String en) { String s = MAP.get(en); return s != null ? s : en; }

  /** One text in the device's language: Chinese on a Chinese Portal, Vietnamese on a Vietnamese one, English otherwise. */
  static String say(String vi, String en) { return isZh() ? of(en) : isVi() ? vi : en; }

  private static final Map<String, String> MAP = new HashMap<>();
  static {
    MAP.put("This system has no such settings screen", "此系统没有该设置界面");
    MAP.put("Battery low, ", "电量低，剩余 ");
    MAP.put("Plug in to keep playing", "请连接充电器继续游玩");
    MAP.put("Fully charged", "已充满电");
    MAP.put("You can unplug now", "可以拔掉充电器了");
    MAP.put("Type with the controller", "用手柄打字");
    MAP.put("Press △, then Controller keyboard", "按 △，选择「手柄键盘」");
    MAP.put("Could not open the picture picker", "无法打开图片选择器");
    MAP.put("Could not read this picture", "无法读取这张图片");
    MAP.put("Could not open ", "无法打开 ");
    MAP.put("Could not open the app's page", "无法打开应用详情页");
    MAP.put("Press any button to start", "按任意键开始");
    MAP.put("Games", "游戏");
    MAP.put("Media", "媒体");
    MAP.put("Quick controls", "快捷控制");
    MAP.put("Settings", "设置");
    MAP.put("Change the picture", "更换头像");
    MAP.put("Turn screen off", "关闭屏幕");
    MAP.put("Library", "应用库");
    MAP.put("Open", "打开");
    MAP.put("Pin to the front", "置顶");
    MAP.put("Unpin", "取消置顶");
    MAP.put("Show in Games", "在「游戏」中显示");
    MAP.put("Show in Media", "在「媒体」中显示");
    MAP.put("Only in the Library", "仅在应用库中显示");
    MAP.put("Info, uninstall", "应用信息、卸载");
    MAP.put("On device", "本机相册");
    MAP.put("Picture ", "头像 ");
    MAP.put("Choose a background", "选择背景");
    MAP.put("Choose your picture", "选择头像");
    MAP.put("Version ", "版本 ");
    MAP.put("Check once a day: ", "每天自动检查：");
    MAP.put("On", "开");
    MAP.put("Off", "关");
    MAP.put("New: ", "新版本 ");
    MAP.put("EEEE  ·  d MMMM", "M月d日 EEEE");
    MAP.put("Every app on the Portal. Choose here which ones the home screen shows.", "Portal 上的所有应用。在这里选择哪些显示在主屏幕。");
    MAP.put("‹  Library", "‹  应用库");
    MAP.put(" apps. Hold an app or press Options to choose where it shows. A house: on the home screen.", " 个应用。长按应用或按 Options 键选择显示位置。带小房子的表示已在主屏幕显示。");
    MAP.put("Volume", "音量");
    MAP.put("Brightness", "亮度");
    MAP.put("Bluetooth", "蓝牙");
    MAP.put("Button sounds", "按键音");
    MAP.put("Background", "背景");
    MAP.put("Updates & about", "更新与关于");
    MAP.put("Controller keyboard", "手柄键盘");
    MAP.put("Controller light", "手柄灯效");
    MAP.put("Controller rumble", "手柄震动");
    MAP.put("Press to allow", "按此授权");
    MAP.put("Connected", "已连接");
    MAP.put("Not connected", "未连接");
    MAP.put("In use", "正在使用");
    MAP.put("Press to choose", "按此选择");
    MAP.put("Press to turn on", "按此启用");
    MAP.put("Swipe down from the top for the light tile", "从顶部下滑，在快捷面板里打开手柄灯效");
    MAP.put("Turn on \"Portal Keyboard\", then go back", "请开启「Portal 键盘」，然后返回");
    MAP.put("Check for updates", "检查更新");
    MAP.put("Update to ", "更新到 ");
    MAP.put("Checking…", "正在检查…");
    MAP.put("Downloading…", "正在下载…");
    MAP.put("Could not connect, press to try again", "连接失败，按此重试");
    MAP.put("You have the latest version", "已是最新版本");
    MAP.put("Signed with another key, cannot update", "签名不同，无法覆盖更新");
    MAP.put("Not installed, press to try again", "安装失败，按此重试");
    MAP.put("Only used to turn the screen off from the home screen.", "仅用于在主屏幕关闭屏幕。");
    MAP.put("Send", "发送");
    MAP.put("Search", "搜索");
    MAP.put("Go", "前往");
    MAP.put("Next", "下一项");
    MAP.put("Done", "完成");
    MAP.put("Typing: ", "输入方式：");
    MAP.put("Size: ", "键盘大小：");
    MAP.put("normal", "标准");
    MAP.put("large", "大");
    MAP.put("largest", "特大");
    MAP.put("Key sounds: ", "按键音：");
    MAP.put("Vibration: ", "震动：");
    MAP.put("Tilt: ", "体感方向：");
    MAP.put("left/right swapped", "左右反转");
    MAP.put("up/down swapped", "上下反转");
    MAP.put("both swapped", "全部反转");
    MAP.put("Use another keyboard", "切换其他输入法");
    MAP.put("Close the keyboard", "收起键盘");
    MAP.put("on", "开");
    MAP.put("off", "关");
    MAP.put("Clear", "清空");
  }
}
