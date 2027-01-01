package com.kyozx.portalhome;

// Modified by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn (GPL-3.0, see LICENSE).

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import java.io.*;
import java.net.*;

/** The launcher's own update, from its GitHub releases. It goes online when the player presses the button, and once a day
 *  while the home screen is open, which the player can turn off; that only asks, nothing is downloaded by itself.
 *  Android asks before it installs and refuses a package that is not signed with the same key. */
final class Updater {
  // The public release page redirects to /releases/tag/<tag>. Unlike api.github.com it has no 60-requests-an-hour
  // anonymous limit, which a shared proxy address can exhaust (the API then answers 403 and updates fail).
  private static final String LATEST = "https://github.com/xaesay/Portal-Launcher-zh-cn/releases/latest", DONE = "com.kyozx.portalhome.INSTALLED";
  private final Home home;
  private String url, found;
  private boolean busy;
  String label = start();
  Updater(Home h) { home = h; }

  private static String start() { return Home.say("Kiểm tra cập nhật", "Check for updates"); }
  void reset() {
    if (busy) return;
    if (url == null && waiting() != null) { url = kept().getString("url", null); found = waiting(); }
    label = url == null ? start() : Home.say("Cập nhật lên bản ", "Update to ") + found;
  }

  private static final long DAY = 24 * 3600_000L;
  private SharedPreferences kept() { return home.getSharedPreferences("updates", 0); }
  boolean daily() { return kept().getBoolean("daily", false); } // this build is signed with its own key, so it does not look for the author's packages by itself
  void daily(boolean on) { kept().edit().putBoolean("daily", on).apply(); }
  /** The newer version last heard of, or null. */
  String waiting() { String s = kept().getString("newest", null); return s != null && newer(s, home.version()) ? s : null; }
  /** At most one question a day, and no word of it when it fails. */
  void look() {
    long now = System.currentTimeMillis(), last = kept().getLong("asked", 0);
    if (!daily() || busy || last <= now && now - last < DAY) return;
    kept().edit().putLong("asked", now).apply();
    new Thread(() -> { try { ask(); home.runOnUiThread(home::redraw); } catch (Exception e) { android.util.Log.i("Updater", "daily: " + e); } }).start();
  }

  void press() {
    if (busy) return;
    busy = true;
    if (url == null) { label = Home.say("Đang kiểm tra…", "Checking…"); run(this::check); }
    else { label = Home.say("Đang tải…", "Downloading…"); run(this::install); }
  }

  private interface Work { void go() throws Exception; }
  private void run(Work w) {
    new Thread(() -> {
      try { w.go(); }
      catch (Exception e) { url = null; say(false, Home.say("Không kết nối được, bấm để thử lại", "Could not connect, press to try again")); }
    }).start();
  }
  private void say(boolean still, String s) { home.runOnUiThread(() -> { busy = still; label = s; home.redraw(); }); }

  private static HttpURLConnection open(String u) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
    c.setConnectTimeout(10000); c.setReadTimeout(20000);
    if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
    return c;
  }

  /** The newest release: its version and its package, kept if it is newer than this one. */
  private String[] ask() throws Exception {
    HttpURLConnection c = open(LATEST); // follows the redirect to .../releases/tag/<tag>
    String page = c.getURL().toString();
    c.disconnect();
    int i = page.indexOf("/releases/tag/");
    if (i < 0) throw new IOException("No release in " + page);
    String tag = page.substring(i + 14);
    int q = tag.indexOf('?'); if (q >= 0) tag = tag.substring(0, q);
    tag = URLDecoder.decode(tag, "UTF-8").replaceFirst("^v", "");
    String apk = "https://github.com/xaesay/Portal-Launcher-zh-cn/releases/download/v" + tag + "/Portal-Launcher-" + tag + ".apk";
    if (!newer(tag, home.version())) return null;
    kept().edit().putString("newest", tag).putString("url", apk).apply();
    return new String[] {tag, apk};
  }
  private void check() throws Exception {
    String[] n = ask();
    if (n == null) { say(false, Home.say("Bạn đang dùng bản mới nhất", "You have the latest version")); return; }
    url = n[1]; found = n[0];
    say(false, Home.say("Cập nhật lên bản ", "Update to ") + found);
  }

  static boolean newer(String a, String b) {
    String[] x = a.split("\\."), y = b.split("\\.");
    for (int i = 0; i < Math.max(x.length, y.length); i++) {
      int d = (i < x.length ? num(x[i]) : 0) - (i < y.length ? num(y[i]) : 0); // reads 1.4-zh as 1.4
      if (d != 0) return d > 0;
    }
    return false;
  }
  private static int num(String s) {
    int n = 0, i = 0;
    while (i < s.length() && Character.isDigit(s.charAt(i))) { n = n * 10 + (s.charAt(i) - '0'); i++; }
    return n;
  }

  private void copy(InputStream in, OutputStream out, int all) throws IOException {
    byte[] b = new byte[16384]; int n, got = 0;
    while ((n = in.read(b)) > 0) { out.write(b, 0, n); got += n; }
    if (all > 0 && got != all) throw new IOException("cut short");
  }

  private void install() throws Exception {
    PackageInstaller pi = home.getPackageManager().getPackageInstaller();
    PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    sp.setAppPackageName(home.getPackageName());
    int id = pi.createSession(sp);
    try (PackageInstaller.Session s = pi.openSession(id)) {
      HttpURLConnection c = open(url);
      try (InputStream in = c.getInputStream(); OutputStream out = s.openWrite("a", 0, -1)) { copy(in, out, c.getContentLength()); s.fsync(out); }
      home.registerReceiver(result, new IntentFilter(DONE), Context.RECEIVER_NOT_EXPORTED);
      s.commit(PendingIntent.getBroadcast(home, id, new Intent(DONE).setPackage(home.getPackageName()),
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
    } catch (Exception e) { pi.abandonSession(id); throw e; }
  }

  private final BroadcastReceiver result = new BroadcastReceiver() {
    @Override public void onReceive(Context x, Intent i) {
      int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
      if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
        say(false, Home.say("Cập nhật lên bản ", "Update to ") + found);
        home.startActivity(i.getParcelableExtra(Intent.EXTRA_INTENT));
        return;
      }
      home.unregisterReceiver(this);
      if (st == PackageInstaller.STATUS_FAILURE_ABORTED) return; // the player said no: the button still offers it
      url = null;
      say(false, st == PackageInstaller.STATUS_FAILURE_CONFLICT || st == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE
          ? Home.say("Bản này khác khóa ký, không cài đè được", "Signed with another key, cannot update") : Home.say("Chưa cài được, bấm để thử lại", "Not installed, press to try again"));
    }
  };
}
