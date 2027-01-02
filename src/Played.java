package com.kyozx.portalhome;

import android.content.*;
import android.icu.text.MeasureFormat;
import android.icu.util.*;
import android.os.SystemClock;
import java.util.*;

/** How long each app has been open. Nothing runs to count: the time is noted when an app opens and taken off when the player is back or the screen goes dark.
 *  ponytail: an app reached from another one, not from here, counts for the first; Android's usage access would tell them apart, for a permission more. */
final class Played {
  private final SharedPreferences kept;
  Played(Context c) {
    kept = c.getSharedPreferences("played", 0);
    c.registerReceiver(new BroadcastReceiver() {
      @Override public void onReceive(Context x, Intent i) { if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) stop(false); else if (kept.contains("app")) kept.edit().putLong("at", SystemClock.uptimeMillis()).apply(); }
    }, screen());
  }
  private static IntentFilter screen() { IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON); return f; }

  void start(String app) { kept.edit().putString("app", app).putLong("at", SystemClock.uptimeMillis()).apply(); }
  /** @param back the player is home again; else only the screen went dark and the app goes on after it */
  void stop(boolean back) {
    String app = kept.getString("app", null);
    if (app == null) return;
    SharedPreferences.Editor e = kept.edit();
    long spent = spent(kept.getLong("at", -1), SystemClock.uptimeMillis());
    if (spent > 0) { e.putLong("t " + app, kept.getLong("t " + app, 0) + spent); totals++; }
    e.remove("at"); if (back) e.remove("app");
    e.apply();
  }
  /** Time awake since then; a start before the last reboot, or none, is worth nothing. */
  static long spent(long at, long now) { return at < 0 || at > now ? 0 : now - at; }

  // Modified by 秀一同学: the answers are kept, as a moving background asks for them again on every step and ICU's formatting
  // makes a new list each time. totals moves whenever a total does, so an answer older than that is dropped.
  private static final int KEPT = 4;
  private final String[] cApp = new String[KEPT], cText = new String[KEPT];
  private final boolean[] cOther = new boolean[KEPT];
  private final Locale[] cLoc = new Locale[KEPT];
  private long totals, looked;
  private int slot;

  /** "12 hr 5 min", or null under a minute. */
  String of(String app) {
    if (looked != totals) { Arrays.fill(cApp, null); looked = totals; }
    boolean other = Home.vi() || Words.other();
    Locale loc = other ? Locale.getDefault() : Locale.ENGLISH;
    for (int i = 0; i < KEPT; i++) if (cApp[i] != null && cOther[i] == other && cLoc[i].equals(loc) && cApp[i].equals(app)) return cText[i];
    long min = kept.getLong("t " + app, 0) / 60000;
    String out = null;
    if (min >= 1) {
      List<Measure> m = new ArrayList<>(2);
      if (min >= 60) m.add(new Measure(min / 60, MeasureUnit.HOUR));
      if (min % 60 > 0 && min < 6000) m.add(new Measure(min % 60, MeasureUnit.MINUTE));
      out = MeasureFormat.getInstance(loc, MeasureFormat.FormatWidth.SHORT).formatMeasures(m.toArray(new Measure[0]));
    }
    int at = slot; slot = (slot + 1) % KEPT;
    cApp[at] = app; cOther[at] = other; cLoc[at] = loc; cText[at] = out;
    return out;
  }

  public static void main(String[] a) {
    if (spent(-1, 5) != 0 || spent(900, 5) != 0 || spent(5, 65) != 60) throw new AssertionError();
    System.out.println("ok");
  }
}
