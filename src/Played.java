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
    if (spent > 0) e.putLong("t " + app, kept.getLong("t " + app, 0) + spent);
    e.remove("at"); if (back) e.remove("app");
    e.apply();
  }
  /** Time awake since then; a start before the last reboot, or none, is worth nothing. */
  static long spent(long at, long now) { return at < 0 || at > now ? 0 : now - at; }

  /** "12 hr 5 min", or null under a minute. */
  String of(String app) {
    long min = kept.getLong("t " + app, 0) / 60000;
    if (min < 1) return null;
    List<Measure> m = new ArrayList<>();
    if (min >= 60) m.add(new Measure(min / 60, MeasureUnit.HOUR));
    if (min % 60 > 0 && min < 6000) m.add(new Measure(min % 60, MeasureUnit.MINUTE));
    return MeasureFormat.getInstance(Home.vi() || Words.other() ? Locale.getDefault() : Locale.ENGLISH, MeasureFormat.FormatWidth.SHORT).formatMeasures(m.toArray(new Measure[0]));
  }

  public static void main(String[] a) {
    if (spent(-1, 5) != 0 || spent(900, 5) != 0 || spent(5, 65) != 60) throw new AssertionError();
    System.out.println("ok");
  }
}
