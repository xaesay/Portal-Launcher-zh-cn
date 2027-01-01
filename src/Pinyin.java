// Added by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
// Copyright (C) 2027 秀一同学. Licensed under GPL-3.0 (see LICENSE).
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn
package com.kyozx.portalhome;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** A small pinyin lookup for the Portal Keyboard. The data (res/raw/pinyin.dat) is one line per letter key:
 *  key|candidate candidate ...; a single syllable lists characters, several syllables list whole words first. */
final class Pinyin {
  static final class Match { final String[] cands; final int consume; Match(String[] c, int n) { cands = c; consume = n; } }

  private static HashMap<String, String[]> dict;
  private static HashSet<String> syl;
  private static int maxSyl = 6;

  private Pinyin() {}

  /** Starts reading the data in the background so the first letter does not wait for it. */
  static void preload(Context c) {
    if (dict != null) return;
    final Context app = c.getApplicationContext();
    new Thread(() -> { try { load(app); } catch (RuntimeException e) { android.util.Log.w("Pinyin", e); } }).start();
  }

  static synchronized void load(Context c) {
    if (dict != null) return;
    HashMap<String, String[]> d = new HashMap<>(1 << 16);
    HashSet<String> s = new HashSet<>(1024);
    int longest = 1;
    try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getResources().openRawResource(R.raw.pinyin), StandardCharsets.UTF_8), 1 << 16)) {
      String line;
      while ((line = r.readLine()) != null) {
        if (line.isEmpty() || line.charAt(0) == '#') continue;
        int bar = line.indexOf('|');
        if (bar <= 0 || bar + 1 >= line.length()) continue;
        String key = line.substring(0, bar);
        String[] cs = line.substring(bar + 1).split(" ");
        if (cs.length == 0 || cs[0].isEmpty()) continue;
        d.put(key, cs);
        if (cs[0].length() == 1) { s.add(key); if (key.length() > longest) longest = key.length(); }
      }
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
    syl = s;
    maxSyl = Math.min(longest, 8);
    dict = d;
  }

  /** Candidates for what has been typed so far; null when nothing matches. */
  static synchronized Match match(String raw) {
    if (dict == null || raw == null || raw.isEmpty()) return null;
    String[] exact = dict.get(raw);
    if (exact != null) return new Match(exact, raw.length());
    int n = raw.length();
    // the first syllable of a longer run: the longest one whose rest can still be split into syllables
    for (int l = Math.min(maxSyl, n); l >= 1; l--) {
      String p = raw.substring(0, l);
      if (!syl.contains(p)) continue;
      String rest = raw.substring(l);
      if (rest.isEmpty() || splittable(rest)) {
        String[] cs = dict.get(p);
        if (cs != null) return new Match(cs, l);
      }
    }
    // a syllable followed by something unfinished: offer it and keep the rest for later
    for (int l = Math.min(maxSyl, n - 1); l >= 1; l--) {
      String p = raw.substring(0, l);
      if (!syl.contains(p)) continue;
      String[] cs = dict.get(p);
      if (cs != null) return new Match(cs, l);
    }
    // an unfinished syllable such as "zh": characters of every syllable that starts the same way
    List<String> all = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (String s : syl) {
      if (!s.startsWith(raw)) continue;
      String[] cs = dict.get(s);
      if (cs == null) continue;
      for (int i = 0; i < Math.min(cs.length, 24); i++) if (cs[i].length() == 1 && seen.add(cs[i])) all.add(cs[i]);
    }
    return all.isEmpty() ? null : new Match(all.toArray(new String[0]), raw.length());
  }

  private static boolean splittable(String s) {
    int n = s.length();
    boolean[] ok = new boolean[n + 1];
    ok[n] = true;
    for (int i = n - 1; i >= 0; i--) {
      for (int l = 1; l <= maxSyl && i + l <= n; l++) {
        if (ok[i + l] && syl.contains(s.substring(i, i + l))) { ok[i] = true; break; }
      }
    }
    return ok[0];
  }
}
