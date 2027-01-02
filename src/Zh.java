// Added by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
// Copyright (C) 2027 秀一同学. Licensed under GPL-3.0 (see LICENSE).
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn
package com.kyozx.portalhome;

import java.util.Locale;

/** Tells when the Simplified Chinese UI of this fork is showing. The texts themselves live in res/raw/words.tsv (zh column). */
final class Zh {
  private Zh() {}

  /** True when the device asks for Simplified Chinese, the same rule Words.load() uses to pick the zh column. */
  static boolean isZh() {
    Locale l = Locale.getDefault();
    return "zh".equals(l.getLanguage()) && !("Hant".equals(l.getScript()) || l.getCountry().matches("TW|HK|MO"));
  }
}
