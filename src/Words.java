package com.kyozx.portalhome;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** The app's words in the system's language. Vietnamese and English stand in the code; the others are in res/raw/words.tsv, found by the English.
 *  check-words.py tells when one is missing there. */
final class Words {
  private static String tongue = ""; // the language now in the map
  private static Map<String, String> words = Collections.emptyMap();

  static void load(Context c) {
    Locale l = Locale.getDefault();
    String want = l.getLanguage();
    if (want.equals("id")) want = "in"; // one language, two codes: it depends on the Android
    if (want.equals("zh") && ("Hant".equals(l.getScript()) || l.getCountry().matches("TW|HK|MO"))) want = "zh-TW";
    if (want.equals(tongue)) return;
    Map<String, String> m = new HashMap<>();
    if (!want.equals("vi") && !want.equals("en")) try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getResources().openRawResource(R.raw.words), StandardCharsets.UTF_8))) {
      int at = Arrays.asList(r.readLine().split("\t")).indexOf(want);
      if (at > 0) for (String s; (s = r.readLine()) != null; ) { String[] t = s.split("\t"); m.put(t[0], t[at]); }
    } catch (IOException | RuntimeException e) { android.util.Log.w("Words", e); m.clear(); }
    words = m; tongue = want;
  }
  /** One of the languages of the file, rather than Vietnamese or English. */
  static boolean other() { return !words.isEmpty(); }
  static String say(String vi, String en) {
    if (Home.vi()) return vi;
    String key = en.trim(), t = words.get(key);
    return t == null ? en : en.replace(key, t); // the spaces around it stay
  }
}
