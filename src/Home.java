package com.kyozx.portalhome;

// Modified by 秀一同学 on 2027-01-02: Simplified Chinese fork of Portal Launcher, merged with upstream 1.4.1.
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn (GPL-3.0, see LICENSE).

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.*;
import android.os.*;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.*;
import android.widget.Toast;
import java.text.Collator;
import java.util.*;

/** The Portal's home screen, laid out as the console's: two tabs with a row of the chosen apps, last opened first, a library
 *  with every app, and a welcome screen when the Portal wakes on it. Nothing moves by itself, so it draws nothing while idle. */
public class Home extends Activity {
  static final class App { ComponentName cn; UserHandle user; String name, label; Bitmap tile, back; boolean own; long used, pin; int place; }
  static final int AWAY = -2 /* not GONE: a View has its own */, HIDDEN = -1, GAMES = 0, MEDIA = 1;

  /** Vietnamese on a Portal set to Vietnamese, English on any other. */
  static boolean vi() { return Locale.getDefault().getLanguage().equals("vi"); }
  /** Sony's own firmware has no Settings app: say so rather than do nothing. */
  static void missing(Context c) { Toast.makeText(c, say("Máy này không có mục cài đặt đó", "This system has no such settings screen"), Toast.LENGTH_SHORT).show(); }
  static String say(String vi, String en) { return Words.say(vi, en); }

  private final List<App> apps = new ArrayList<>();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private SharedPreferences used, places, pins, names;
  private LauncherApps launcher;
  private Shelf shelf;
  private Feel feel;
  private Quick quick;
  private Walls walls, locks;
  private static Played played; // once for the process: the screen may be made anew while an app is open
  private boolean front;
  private int battery = -1, loads;
  private boolean charging, opened;

  private final BroadcastReceiver ticks = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) {
      if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
        battery = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100));
        charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        checkBattery();
      }
      shelf.invalidate();
    }
  };
  private boolean toldLow, toldFull;
  /** Says once that the battery is down to 20%, and once that it is full; again only after it has left that state. */
  private void checkBattery() {
    if (battery < 0 || shelf.locked()) return; // said after the welcome screen instead
    if (charging || battery > 25) toldLow = false;
    if (!charging || battery < 97) toldFull = false;
    if (!charging && battery <= 20 && !toldLow) { toldLow = true; shelf.notice(say("Pin yếu, còn ", "Battery low, ") + battery + "%", say("Cắm sạc để chơi tiếp", "Plug in to keep playing")); }
    if (charging && battery == 100 && !toldFull) { toldFull = true; shelf.notice(say("Đã sạc đầy", "Fully charged"), say("Rút sạc được rồi", "You can unplug now")); }
  }
  private final LauncherApps.Callback changes = new LauncherApps.Callback() {
    @Override public void onPackageRemoved(String p, UserHandle u) { changed(p); }
    @Override public void onPackageAdded(String p, UserHandle u) { changed(p); }
    @Override public void onPackageChanged(String p, UserHandle u) { changed(p); }
    @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { changed(p); }
    @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { changed(p); }
  };
  private final Set<String> stale = new HashSet<>(); // apps that came, went or were updated since the last reading
  private final Runnable reread = () -> { List<String> l = new ArrayList<>(stale); stale.clear(); read(l); };
  /** An update is told in several parts, and a shop updates many apps in a row: those are read together, and only those. */
  private void changed(String... p) { stale.addAll(Arrays.asList(p)); ui.removeCallbacks(reread); ui.postDelayed(reread, 500); }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    if (b != null) iconFor = b.getString("iconFor");
    new java.io.File(getFilesDir(), "badge.new").delete();
    Words.load(this);
    used = getSharedPreferences("used", MODE_PRIVATE);
    places = getSharedPreferences("places", MODE_PRIVATE);
    pins = getSharedPreferences("pins", MODE_PRIVATE);
    names = getSharedPreferences("names", MODE_PRIVATE);
    launcher = getSystemService(LauncherApps.class);
    feel = new Feel(this);
    quick = new Quick(this, feel);
    if (played == null) played = new Played(getApplicationContext());
    walls = new Walls(this, "wall", Walls.AUTO); locks = new Walls(this, "lock", Walls.GOLD);
    if (walls.pick() == Walls.LIVE) { getWindow().setFormat(PixelFormat.TRANSLUCENT); getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); }
    shelf = new Shelf(this);
    setContentView(shelf);
    getWindow().setBackgroundDrawable(null); // the shelf covers it all
    getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
    getWindow().setDecorFitsSystemWindows(false);
    launcher.registerCallback(changes, ui);
    load();
  }

  @Override protected void onDestroy() { shelf.removeCallbacks(tell); ui.removeCallbacksAndMessages(null); if (dialog != null) dialog.dismiss(); launcher.unregisterCallback(changes); reader.shutdown(); feel.close(); super.onDestroy(); }

  @Override protected void onStart() {
    super.onStart();
    IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED);
    f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    f.addAction(Intent.ACTION_BATTERY_CHANGED);
    registerReceiver(ticks, f);
    sort();
    shelf.woke();
    if (opened) { opened = false; shelf.home(); }
  }

  @Override protected void onStop() {
    unregisterReceiver(ticks);
    // Gone to sleep on this screen: the welcome screen is what comes up, over Android's own lock screen.
    if (!getSystemService(PowerManager.class).isInteractive()) { setShowWhenLocked(true); shelf.lock(); }
    super.onStop();
  }

  /** Once, for whoever has not found the keyboard yet. */
  private final Runnable tell = this::tellKeys;
  private void tellKeys() {
    if (shelf.screen != shelf.LOCK && online()) updater.look();
    SharedPreferences k = getSharedPreferences("keys", MODE_PRIVATE);
    if (shelf.screen != shelf.HOME || k.getBoolean("told", false) || !quick.has(Quick.KEYS)) return;
    if (shelf.noteTitle != null) { shelf.postDelayed(tell, 7000); return; } // one notice at a time
    k.edit().putBoolean("told", true).apply();
    if (!quick.keysOn()) shelf.notice(say("Gõ chữ bằng tay cầm", "Type with the controller"), say("Bấm △, chọn Bàn phím tay cầm", "Press △, then Controller keyboard"), true);
  }
  /** Asks Android to open its lock screen; one with a PIN asks for it first and the welcome screen stays until then. */
  private void unlock() {
    KeyguardManager k = getSystemService(KeyguardManager.class);
    if (!k.isKeyguardLocked()) { unlocked(); return; }
    k.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
      @Override public void onDismissSucceeded() { unlocked(); }
    });
  }
  private void unlocked() {
    feel.play(Feel.PRESS); setShowWhenLocked(false); shelf.home(); checkBattery(); shelf.postDelayed(tell, 1500);
  }

  @Override public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    WindowInsetsController c = getWindow().getInsetsController();
    if (focus) shelf.invalidate(); // back from Android's tiles: the light or the network may have changed
    if (!focus || c == null) return;
    c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    c.hide(WindowInsets.Type.systemBars());
  }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (!shelf.locked()) shelf.homeKey(front); else if (front) unlock(); }
  @Override protected void onResume() {
    super.onResume(); played.stop(true); if (again != null) { shelf.menuAt(again, shelf.STOP); again = null; } ui.postDelayed(shown, 400); shelf.look(); shelf.invalidate(); shelf.removeCallbacks(tell); shelf.postDelayed(tell, 1500);
    // The welcome screen stands in for a swipe lock, so Android's own goes at once: anything Android asks at a wake (which app takes the
    // controller's USB signal) was closed behind it before it could be read. A PIN is still asked for when the player presses a button.
    KeyguardManager k = getSystemService(KeyguardManager.class);
    if (shelf.locked() && k.isKeyguardLocked() && !k.isKeyguardSecure() && getSystemService(PowerManager.class).isInteractive()) k.requestDismissKeyguard(this, null);
  }
  @Override protected void onPause() { ui.removeCallbacks(shown); ui.postDelayed(gone, 400); super.onPause(); }
  private final Runnable shown = () -> { front = true; }, gone = () -> { if (!hasWindowFocus()) front = false; };
  /** The player's picture: the one chosen here, else the one the app came with. */
  private Bitmap avatar() {
    Bitmap b = BitmapFactory.decodeFile(new java.io.File(getFilesDir(), "avatar.png").getPath());
    return b != null ? b : BitmapFactory.decodeResource(getResources(), R.drawable.avatar);
  }
  private static final int FACE = 1, WALL = 2, LIVE = 3, LOCKED = 4, ICON = 5, BADGE = 6;
  private String iconFor, liveWas; // the app that gets the picture being chosen; the live wallpaper before a new one is looked at
  private android.app.Dialog dialog;
  private String again; // the app whose page of Android's is open: its menu is there again afterwards
  @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putString("iconFor", iconFor); }
  private String liveNow() { android.app.WallpaperInfo i = getSystemService(android.app.WallpaperManager.class).getWallpaperInfo(); return i == null ? null : i.getComponent().flattenToString(); }
  /** Gone to sleep while a picture was read: the welcome screen is the real one then, not a try-on. */
  private void tryOn(int what, int i) { if (shelf.locked() && shelf.trying == 0) { new java.io.File(getFilesDir(), what == BADGE ? "badge.new" : "lock.new").delete(); return; } shelf.tryOn(what, i); }
  private final Updater updater = new Updater(this);
  void redraw() { shelf.changed(); }
  private String version; // asked once: the red dot needs it at every frame
  String version() {
    if (version == null) try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { version = "0"; }
    return version;
  }
  static final String FORK = "https://github.com/xaesay/Portal-Launcher-zh-cn"; // this Simplified Chinese fork
  private void keepAvatar(Bitmap b) throws java.io.IOException {
    try (java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "avatar.png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
  }
  /** Android's own picker: it hands over the one picture chosen, so no permission is asked. */
  private void pickPicture(int what) {
    Intent i = new Intent(Build.VERSION.SDK_INT >= 33 ? MediaStore.ACTION_PICK_IMAGES : Intent.ACTION_GET_CONTENT).setType("image/*");
    try { startActivityForResult(i, what); }
    catch (ActivityNotFoundException e) { Toast.makeText(this, say("Không mở được bộ chọn ảnh", "Could not open the picture picker"), Toast.LENGTH_SHORT).show(); }
  }
  /** A window is see-through or not from its start, so going to or from a live wallpaper makes the screen anew. */
  private void wall(int i) {
    boolean was = walls.pick() == Walls.LIVE;
    walls.choose(i);
    if (was != (walls.pick() == Walls.LIVE)) recreate(); else shelf.changed();
  }
  @Override protected void onActivityResult(int what, int result, Intent d) {
    super.onActivityResult(what, result, d);
    if (what == LIVE) { // the answer itself says nothing: ask what is set now
      String now = liveNow();
      if (now != null && (result == RESULT_OK || !now.equals(liveWas))) wall(Walls.LIVE);
      else if (result != RESULT_OK) shelf.chooserAt(WALL, 1);
      else if (result == RESULT_OK) Toast.makeText(this, say("Chọn Màn hình chính thì hình động mới hiện ở đây", "Choose Home screen for it to show here"), Toast.LENGTH_LONG).show();
      return;
    }
    if (result != RESULT_OK || d == null || d.getData() == null) { // thought better of it
      if (what == ICON) shelf.menuAt(iconFor, shelf.ICON_); else if (what != 0) shelf.chooserAt(what, 0);
      return;
    }
    if (what == ICON || what == BADGE) {
      java.io.File to = what == BADGE ? new java.io.File(getFilesDir(), "badge.new") : iconFor == null ? null : icon(iconFor); iconFor = null;
      if (to != null) new Thread(() -> {
        try {
          square(d.getData(), to, what == BADGE);
          ui.post(() -> { if (what == ICON) load(); else tryOn(BADGE, Badge.OWN); });
        } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) {
          android.util.Log.w("Home", e);
          ui.post(() -> Toast.makeText(this, say("Không đọc được ảnh này", "Could not read this picture"), Toast.LENGTH_SHORT).show());
        }
      }).start();
      return;
    }
    if (what != FACE) { new Thread(() -> {
      boolean ok = false;
      try { (what == LOCKED ? locks : walls).take(d.getData()); ok = true; } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.w("Home", e); }
      boolean fine = ok;
      ui.post(() -> {
        if (fine && what == LOCKED) tryOn(LOCKED, Walls.OWN);
        else if (fine) wall(Walls.OWN);
        else Toast.makeText(this, say("Không đọc được ảnh này", "Could not read this picture"), Toast.LENGTH_SHORT).show();
      });
    }).start(); return; }
    new Thread(() -> {
      Bitmap got = null;
      try {
        got = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), d.getData()), (dec, info, src) -> {
          int w = info.getSize().getWidth(), h = info.getSize().getHeight(), n = 160; // its middle, small: it is drawn 48 wide
          float k = n / (float) Math.min(w, h);
          w = Math.max(n, Math.round(w * k)); h = Math.max(n, Math.round(h * k));
          dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
          dec.setTargetSize(w, h);
          dec.setCrop(new Rect((w - n) / 2, (h - n) / 2, (w - n) / 2 + n, (h - n) / 2 + n));
        });
        keepAvatar(got);
      } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("Home", e); }
      Bitmap b = got;
      ui.post(() -> {
        if (b == null) Toast.makeText(this, say("Không đọc được ảnh này", "Could not read this picture"), Toast.LENGTH_SHORT).show();
        else { shelf.avatar = b; shelf.invalidate(); }
      });
    }).start();
  }

  @Override public void onBackPressed() { shelf.back(); }

  private final java.util.concurrent.ExecutorService reader = java.util.concurrent.Executors.newSingleThreadExecutor(); // one at a time, so the readings arrive in order
  private void load() { read(null); }
  /** Reads apps off the main thread. @param of the packages to read again, null for all */
  private void read(List<String> of) {
    if (reader.isShutdown()) return; // the screen is gone; the next one reads for itself
    if (of == null) loads++;
    final int mine = loads;
    reader.execute(() -> {
      List<LauncherActivityInfo> there = new ArrayList<>();
      if (of == null) there = launcher.getActivityList(null, android.os.Process.myUserHandle());
      else for (String p : of) there.addAll(launcher.getActivityList(p, android.os.Process.myUserHandle()));
      List<App> found = new ArrayList<>();
      for (LauncherActivityInfo i : there) {
        if (i.getComponentName().getPackageName().equals(getPackageName())) continue;
        App a = new App();
        a.cn = i.getComponentName();
        a.user = i.getUser();
        a.label = i.getLabel().toString();
        a.name = names.getString(a.cn.flattenToString(), a.label);
        Bitmap own = BitmapFactory.decodeFile(icon(a.cn.flattenToString()).getPath());
        a.own = own != null;
        a.tile = a.own ? own : tile(i.getIcon(480));
        a.back = backdrop(tint(a.tile));
        a.place = places.getInt(a.cn.flattenToString(), usual(i.getApplicationInfo()));
        found.add(a);
      }
      ui.post(() -> {
        if (of == null && mine != loads) return; // a newer reading of all is on its way
        if (of == null) apps.clear(); else apps.removeIf(a -> of.contains(a.cn.getPackageName()));
        apps.addAll(found);
        if (shelf.menu != null) { App m = null; for (App x : apps) if (x.cn.equals(shelf.menu.cn)) m = x; shelf.menu = m; } // gone with the app, should it be uninstalled
        sort();
      });
    });
  }

  private void sort() {
    for (App a : apps) { a.used = used.getLong(a.cn.flattenToString(), 0); a.pin = pins.getLong(a.cn.flattenToString(), Long.MAX_VALUE); a.name = names.getString(a.cn.flattenToString(), a.label); a.place = places.getInt(a.cn.flattenToString(), a.place); } // as kept now: the list may have been read before a change
    Collator byName = Collator.getInstance();
    apps.sort((a, b) -> a.pin != b.pin ? Long.compare(a.pin, b.pin) : a.used != b.used ? Long.compare(b.used, a.used) : byName.compare(a.name, b.name));
    shelf.refresh();
  }


  private java.io.File badgeFile() { return new java.io.File(getFilesDir(), "badge.png"); }
  /** The middle of a picture, 256 each way. Not on the main thread. */
  private void square(android.net.Uri from, java.io.File to, boolean clear) throws java.io.IOException {
    Bitmap in = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), from), (dec, info, src) -> {
      int w = info.getSize().getWidth(), h = info.getSize().getHeight(); float k = 256f / Math.min(w, h);
      dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); dec.setTargetSize(Math.max(256, Math.round(w * k)), Math.max(256, Math.round(h * k)));
    });
    Bitmap b = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b);
    if (!clear) c.drawColor(0xFF1C1F2A); // the button may have holes: the background shows in them
    c.drawBitmap(in, (256 - in.getWidth()) / 2f, (256 - in.getHeight()) / 2f, null);
    try (java.io.FileOutputStream o = new java.io.FileOutputStream(to)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
  }
  /** The picture the player gave an app in place of its icon. */
  private java.io.File icon(String app) { return new java.io.File(getFilesDir(), "icon-" + app.replace('/', '_') + ".png"); }
  private void icon(App a) {
    if (a.own) { icon(a.cn.flattenToString()).delete(); load(); }
    else { iconFor = a.cn.flattenToString(); pickPicture(ICON); }
  }

  /** A name of the player's own; an empty one, or "Original name", brings the app's back. */
  private void rename(App a) {
    android.widget.EditText t = new android.widget.EditText(this);
    t.setSingleLine(); t.setText(a.name); t.setSelectAllOnFocus(true); t.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
    t.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    t.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(40)});
    android.widget.FrameLayout box = new android.widget.FrameLayout(this); int m = Math.round(22 * getResources().getDisplayMetrics().density); box.setPadding(m, m / 3, m, 0); box.addView(t);
    android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(say("Đổi tên", "Rename")).setView(box)
        .setPositiveButton(say("Lưu", "Save"), (x, i) -> name(a, t.getText().toString())).setNeutralButton(say("Tên gốc", "Original name"), (x, i) -> name(a, "")).create();
    t.setOnEditorActionListener((v, i, e) -> { if (e != null && e.getAction() != KeyEvent.ACTION_DOWN) return true; name(a, t.getText().toString()); d.dismiss(); return true; });
    d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    d.setOnCancelListener(x -> shelf.menuAt(a.cn.flattenToString(), shelf.NAME));
    dialog = d; d.show(); t.requestFocus();
  }
  private void name(App a, String to) {
    to = to.trim(); String app = a.cn.flattenToString();
    if (to.isEmpty() || to.equals(a.label)) names.edit().remove(app).apply(); else names.edit().putString(app, to).apply();
    for (App x : apps) if (x.cn.equals(a.cn)) x.name = names.getString(app, x.label); // the list may have been read anew meanwhile
    sort();
  }

  /** Players that do not all tell Android what they are, by a piece of their package name. Kept narrow: "hbo" alone is in "dashboard", "iplayer" in "multiplayer". */
  private static final java.util.regex.Pattern PLAYERS = java.util.regex.Pattern.compile("tube|photo|music|video|netflix|podcast"
      + "|crunchyroll|amazon\\.(avod|mp3)|disney|\\.hbo|wbd\\.stream|hulu|happyon|peacock|cbs\\.app|appletv|tubitv|pluto\\.|roku\\.web|plexa|xbmc|stremio|jellyfin|emby|nuvio"
      + "|viki\\.|iqiyi|qqlive|youku|bilibili|bstar|hotstar|graymatrix|sonyliv|\\.iplayer|channel4|britbox|com\\.mubi|curiositystream|com\\.sling|fubo|philo\\.|dazn|espn"
      + "|globo|android\\.canal|francetv|movistarplus|viaplay|svtplay|\\.tving|pooq|coupang\\.mobile\\.play|frograms|\\.unext|abema|vidio|shahid|osn\\.go"
      + "|twitch|kick\\.mobile|dailymotion|brouken\\.player|xyz\\.mpv|kmplayer|gomplayer"
      + "|spotify|deezer|soundcloud|tidal|pandora\\.android|shazam|iheart|tunein|audible|audioplayer|foobar2000|neutroncode|anghami|gaana|jiobeats|mixcloud|bandcamp|castbox|pocketcasts"
      + "|vieon|fptplay|\\.fplay|vtvgo|tv360|mytvb2c|zing\\.(mp3|tv)|\\.nct");
  /** Where an app sits until the player says: what came with Android only in the library, players and pictures under Đa phương tiện. */
  static int usual(ApplicationInfo a) {
    if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return HIDDEN;
    if (a.category == ApplicationInfo.CATEGORY_GAME) return GAMES;
    boolean media = a.category == ApplicationInfo.CATEGORY_VIDEO || a.category == ApplicationInfo.CATEGORY_AUDIO
        || a.category == ApplicationInfo.CATEGORY_IMAGE || PLAYERS.matcher(a.packageName).find();
    return media ? MEDIA : GAMES;
  }

  /** A pinned app stays in front of the others, in the order they were pinned; one that was only in the library comes out. */
  private void pin(App a) {
    boolean on = a.pin == Long.MAX_VALUE;
    if (on) pins.edit().putLong(a.cn.flattenToString(), System.currentTimeMillis()).apply(); else pins.edit().remove(a.cn.flattenToString()).apply();
    if (on && a.place < 0) place(a, GAMES);
    sort();
  }
  private void place(App a, int where) {
    if (where < 0 && a.pin != Long.MAX_VALUE) pin(a);
    a.place = where;
    places.edit().putInt(a.cn.flattenToString(), where).apply();
    shelf.refresh();
  }

  /** The background for a colour, made once and small: drawing it is one stretched picture instead of two gradients. */
  static Bitmap backdrop(int color) {
    Bitmap b = Bitmap.createBitmap(384, 216, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Paint p = new Paint();
    p.setDither(true);
    c.drawColor(0xFF070813);
    int violet = Color.HSVToColor(new float[] {(hueOf(color) + 28) % 360, 0.7f, 0.42f});
    p.setShader(new RadialGradient(70, 150, 190, violet, violet & 0xFFFFFF, Shader.TileMode.CLAMP)); c.drawPaint(p);
    p.setShader(new RadialGradient(235, 85, 215, color, color & 0xFFFFFF, Shader.TileMode.CLAMP)); c.drawPaint(p);
    p.setShader(new LinearGradient(0, 0, 0, 216, new int[] {0x66000008, 0, 0x66000008}, null, Shader.TileMode.CLAMP)); c.drawPaint(p);
    return b;
  }
  static float hueOf(int color) { float[] h = new float[3]; Color.colorToHSV(color, h); return h[0]; }

  /** The icon filling a square, as on the console: an adaptive one without its mask, an old one by its shape. */
  static Bitmap tile(Drawable d) {
    int n = 256;
    Bitmap icon = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
    if (d instanceof AdaptiveIconDrawable) {
      int m = n / 4; // the layers are 108 units for the 72 that show
      for (Drawable l : new Drawable[] {((AdaptiveIconDrawable) d).getBackground(), ((AdaptiveIconDrawable) d).getForeground()})
        if (l != null) { l.setBounds(-m, -m, n + m, n + m); l.draw(new Canvas(icon)); }
      Drawable front = ((AdaptiveIconDrawable) d).getForeground(); Bitmap f = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
      if (front != null) front.draw(new Canvas(f));
      int[] k = box(f); // a whole picture laid on a plain back, which showed as a frame around it: the picture alone
      if (k[2] > n * .6f && k[2] < n && Math.abs(k[2] - k[3]) <= n / 20 && k[4] > k[2] * k[3] * .92f) icon = f;
    } else { d.setBounds(0, 0, n, n); d.draw(new Canvas(icon)); }
    int[] px = new int[n * n], in = box(icon); icon.getPixels(px, 0, n, 0, 0, n, n);
    int l = in[0], t = in[1], w = in[2], h = in[3], solid = in[4];
    if (solid > px.length * .99f) return icon;
    Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Paint q = new Paint(Paint.FILTER_BITMAP_FLAG); Rect all = new Rect(0, 0, n, n);
    if (solid < n) { c.drawColor(0xFF1C1F2A); c.drawBitmap(icon, null, all, q); return b; } // next to nothing in it
    float part = solid / (float) (w * h); boolean even = Math.abs(w - h) <= n / 20;
    Rect full = new Rect(l, t, l + w, t + h);
    if (even && part > .92f) { // a square, its corners rounded or not: a larger one below it fills the corners with its own colours
      c.drawBitmap(icon, full, new Rect(-n / 10, -n / 10, n + n / 10, n + n / 10), q); c.drawBitmap(icon, full, all, q); return b;
    }
    int rim = even && part > .74f && part < .84f ? rim(px, n, l + w / 2f, t + h / 2f, w * .47f) : 0;
    if (rim != 0) { c.drawColor(rim); c.drawBitmap(icon, full, all, q); return b; } // a round one of one colour: the tile takes that colour
    float light = 0; for (int a : px) if (a >>> 24 > 200) light += Color.luminance(a);
    c.drawColor(light / solid > .7f ? 0xFF1C1F2A : 0xFFFFFFFF); // any other shape, large, on what it can be seen against
    float k = n * .74f / Math.max(w, h); c.drawBitmap(icon, full, new RectF((n - w * k) / 2, (n - h * k) / 2, (n + w * k) / 2, (n + h * k) / 2), q);
    return b;
  }
  /** Where the solid part of a picture lies: left, top, width, height, and how many points it has. */
  private static int[] box(Bitmap b) {
    int n = b.getWidth(), l = n, t = n, right = -1, low = -1, solid = 0; int[] px = new int[n * n]; b.getPixels(px, 0, n, 0, 0, n, n);
    for (int i = 0; i < px.length; i++) if (px[i] >>> 24 > 200) { solid++; int x = i % n, y = i / n; l = Math.min(l, x); right = Math.max(right, x); t = Math.min(t, y); low = Math.max(low, y); }
    return new int[] {l, t, right - l + 1, low - t + 1, solid};
  }
  /** The colour just inside a round icon's edge; 0 when it is not the same all around. */
  private static int rim(int[] px, int n, float x, float y, float r) {
    int[] sum = new int[3], at = new int[32];
    for (int i = 0; i < 32; i++) { at[i] = px[(int) (y + r * Math.sin(i * Math.PI / 16)) * n + (int) (x + r * Math.cos(i * Math.PI / 16))]; for (int k = 0; k < 3; k++) sum[k] += at[i] >> 16 - 8 * k & 255; }
    for (int a : at) for (int k = 0; k < 3; k++) if (Math.abs((a >> 16 - 8 * k & 255) - sum[k] / 32) > 24) return 0;
    return Color.rgb(sum[0] / 32, sum[1] / 32, sum[2] / 32);
  }

  /** The icon's main colour, dark enough for white text; blue when the icon has none or many. */
  static int tint(Bitmap b) {
    Bitmap s = Bitmap.createScaledBitmap(b, 16, 16, true);
    float[] h = new float[3];
    float[] parts = new float[12]; // of the colour wheel: the strongest one, not an average (Chrome's came out brown)
    float all = 0;
    for (int i = 0; i < 256; i++) {
      Color.colorToHSV(s.getPixel(i % 16, i / 16), h);
      float w = h[1] * h[2];
      parts[(int) (h[0] / 30) % 12] += w;
      all += w;
    }
    int best = 0;
    for (int i = 1; i < 12; i++) if (parts[i] > parts[best]) best = i;
    float hue = all < 20 || parts[best] < all / 2 ? 228 : best * 30 + 15; // blue for an icon of many colours
    return Color.HSVToColor(new float[] {hue, 0.72f, 0.58f});
  }

  private void open(App a) {
    try {
      launcher.startMainActivity(a.cn, a.user, null, null);
      opened = shelf.screen != shelf.LIBRARY; played.start(a.cn.flattenToString());
      used.edit().putLong(a.cn.flattenToString(), System.currentTimeMillis()).apply();
    } catch (RuntimeException e) {
      Toast.makeText(this, say("Không mở được ", "Could not open ") + a.name, Toast.LENGTH_SHORT).show();
    }
  }

  private void details(App a) {
    try { launcher.startAppDetailsActivity(a.cn, a.user, null, null); again = a.cn.flattenToString(); }
    catch (RuntimeException e) { Toast.makeText(this, say("Không mở được thông tin app", "Could not open the app's page"), Toast.LENGTH_SHORT).show(); }
  }

  private void settings(String action) {
    try { startActivity(new Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    catch (ActivityNotFoundException e) { missing(this); }
  }

  private boolean online() {
    ConnectivityManager m = getSystemService(ConnectivityManager.class);
    NetworkCapabilities n = m.getNetworkCapabilities(m.getActiveNetwork());
    return n != null && n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
  }

  /** Everything on the screen. Sizes are the console's, for a 1920-wide picture, scaled by u. */
  final class Shelf extends View {
    static final float LEFT = 174, TOP = 126, SMALL = 132, BIG = 208, GAP = 10;            // the row
    static final int COLS = 6; static final float GX = 120, GY = 230, GS = 236, GW = 288, GH = 322; // the library
    static final int LOCK = 0, HOME = 1, LIBRARY = 2;
    static final int BAR = 0, ROW = 1, HUB = 2;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF(), openBox = new RectF(), moreBox = new RectF();
    private final RectF[] bar = {new RectF(78, 24, 240, 100), new RectF(282, 24, 562, 100), new RectF(1032, 24, 1108, 100), new RectF(1136, 24, 1212, 100), new RectF(1224, 24, 1300, 100), new RectF(1312, 24, 1388, 100)};
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    private final Bitmap waves = waves(), blue = backdrop(0xFF2A3FB0);
    private final Bitmap logo = BitmapFactory.decodeResource(getResources(), R.drawable.mark);
    private Bitmap avatar = avatar();
    private final List<App> row = new ArrayList<>(), all = new ArrayList<>();
    private final Map<Bitmap, BitmapShader> shaders = new HashMap<>(); // rounded pictures without a clip each
    private final Matrix fit = new Matrix();
    private final GestureDetector touch;
    private float u = 1, tall = 1080, pos, scroll, fade = 1;
    private int screen = HOME, tab, zone = ROW, sel, barSel = 3, hubSel, libSel, menuSel;
    private App menu; // the app whose menu is open
    private static final float BEAT = 2.1f, LIVELY = 25 * BEAT; // seconds
    private long wokeAt;
    private Bitmap back = blue, before = blue;
    private boolean drag, panel;
    private Bitmap[] faces; // the pictures to choose from, in memory only while they are shown
    private int faceSel, choosing;
    private boolean hasLive, calm;
    private final Motion motion = new Motion();
    private boolean about;
    private int aboutSel; // the update button, the page
    private static final int FACES = 9; // cats in faces.jpg, 160 wide each, side by side
    private int panelSel;

    Shelf(Context c) {
      super(c);
      setFocusable(true);
      setFocusableInTouchMode(true);
      setDefaultFocusHighlightEnabled(false);
      requestFocus();
      touch = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
        @Override public boolean onDown(MotionEvent e) { return true; }
        @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
          if (screen == LOCK || menu != null || faces != null || about) return true;
          if (panel) { slide(b.getX() / u, b.getY() / u); return true; }
          drag = true;
          if (screen == LIBRARY) scroll = Math.max(0, Math.min(end(), scroll + dy / u));
          else { pos = clamp(pos + dx / u / (SMALL + GAP), row.size() + 1); int s = Math.round(pos); if (s != sel) feel.play(Feel.MOVE); sel = s; zone = ROW; }
          invalidate();
          return true;
        }
        @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
          if (menu != null || panel || faces != null || about) return true;
          if (trying != 0) tryNext(vx < 0 ? 1 : -1); else if (screen == LOCK) unlock();
          else if (screen == LIBRARY) libSel = clampLib(libSel + Math.round(-vy / u / 1500) * COLS);
          else sel = Math.round(clamp(pos - vx / u / 1800, row.size() + 1));
          return true;
        }
        @Override public boolean onSingleTapUp(MotionEvent e) { tap(e.getX() / u, e.getY() / u); return true; }
        @Override public void onLongPress(MotionEvent e) {
          if (screen == LOCK || menu != null || panel || faces != null || about) return;
          int i = at(e.getX() / u, e.getY() / u);
          List<App> l = screen == LIBRARY ? all : row;
          if (i < 0 || i >= l.size()) return;
          performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
          if (screen == LIBRARY) libSel = i; else { sel = i; zone = ROW; }
          menu(l.get(i));
        }
      });
    }

    void woke() { wokeAt = SystemClock.uptimeMillis(); invalidate(); }
    boolean locked() { return screen == LOCK; }
    /** Nothing of the last visit stays open: no dialog, no list of hidden apps, nothing half chosen. */
    private void close() { again = null; dropTrial(); if (dialog != null) { dialog.dismiss(); dialog = null; } if (showGone) { showGone = false; refresh(); } }
    void lock() { close(); menu = null; panel = false; faces = null; about = false; screen = LOCK; changed(); fade = 1; } // at once: the first picture after a wake
    void home() { close(); menu = null; panel = false; faces = null; about = false; screen = HOME; zone = ROW; sel = 0; pos = 0; changed(); }
    // Back is always one step: to what was open before this, not to the home screen.
    private void panelAt(int row) { panel = true; panelSel = row; changed(); }
    void chooserAt(int what, int past) { if (screen == LOCK) return; chooser(what); faceSel = faces.length + past; changed(); }
    void menuAt(String app, int row) {
      if (screen == LOCK || app == null) return;
      for (App a : apps) if (a.cn.flattenToString().equals(app)) { menu = a; menuSel = 0; for (int i = 0; i < rows().length; i++) if (rows()[i] == row) menuSel = i; changed(); return; }
    }
    void back() {
      if (trying != 0) { tried(false); return; }
      if (faces != null) { boolean own = choosing == FACE; feel.play(Feel.BACK); chooser(0); if (!own) panelAt(Quick.WALL); return; }
      if (about) { feel.play(Feel.BACK); about = false; panelAt(Quick.ABOUT); return; }
      if (panel) { panel(false); return; }
      if (menu != null || screen == LIBRARY || screen == HOME && zone != ROW) feel.play(Feel.BACK);
      if (menu != null) menu = null;
      else if (screen == LIBRARY) { screen = HOME; zone = ROW; if (showGone) { showGone = false; refresh(); } }
      else if (screen == HOME && zone != ROW) zone = ROW;
      changed();
    }
    /** The lists again after the apps, their order or their place changed; the picked app stays picked. */
    void refresh() {
      App was = sel < row.size() ? row.get(sel) : null;
      row.clear(); all.clear(); shaders.clear(); // a shader keeps its picture, and the old ones are gone
      gone = 0;
      for (App a : apps) { if (a.place == AWAY) gone++; if (a.place != AWAY || showGone) all.add(a); if (a.place == tab) row.add(a); }
      if (gone == 0) showGone = false;
      Collator byName = Collator.getInstance();
      all.sort((a, b) -> byName.compare(a.name, b.name));
      int i = row.indexOf(was);
      sel = i >= 0 ? i : Math.min(sel, row.size());
      libSel = clampLib(libSel);
      changed();
    }

    private void changed() {
      App a = menu != null ? menu : current();
      Bitmap want = lockBack() ? locks.now : walls.now != null ? walls.now : screen == LIBRARY || a == null ? blue : a.back;
      if (want != back) { before = back; back = want; fade = 0; }
      setContentDescription(about ? aboutText(aboutSel) : faces != null ? faceName(faceSel) : panel ? quick.name(panelSel) + " " + quick.value(panelSel, online()) : menu != null ? item(rows()[menuSel]) + (rows()[menuSel] == WHERE ? " " + placeName(placeAt()) : "") : screen == LOCK ? say("Nhấn nút bất kỳ để bắt đầu", "Press any button to start")
          : zone == BAR && screen == HOME ? new String[] {say("Trò chơi", "Games"), say("Đa phương tiện", "Media"), say("Điều khiển nhanh", "Quick controls"), say("Cài đặt", "Settings"), say("Đổi ảnh đại diện", "Change the picture"), say("Tắt màn hình", "Turn screen off")}[barSel] : a == null ? say("Thư viện", "Library") : a.name);
      invalidate();
    }
    /** The welcome screen's picture also lies behind its own chooser. */
    private boolean lockBack() { return screen == LOCK || faces != null && (choosing == LOCKED || choosing == BADGE); }
    private final SharedPreferences badges = getSharedPreferences("locks", MODE_PRIVATE);
    private int badge = badges.getInt("badge", Badge.first(Home.this));
    private Bitmap ownBadge = badge == Badge.OWN ? BitmapFactory.decodeFile(badgeFile().getPath()) : null;
    private java.io.File freshBadge() { return new java.io.File(getFilesDir(), "badge.new"); }
    private void badge(int i) { badge = i; ownBadge = i == Badge.OWN ? BitmapFactory.decodeFile((freshBadge().exists() ? freshBadge() : badgeFile()).getPath()) : null; }

    /** Trying on: the welcome screen with a background or a button that is only kept when the player says so. */
    private int trying; // LOCKED, BADGE or 0
    private final RectF useBox = new RectF(), otherBox = new RectF();
    void tryOn(int what, int i) {
      if (what == BADGE) badge(i); else locks.tryOn(i);
      menu = null; panel = false; faces = null; about = false; trying = what; screen = LOCK; shaders.clear(); woke(); changed();
    }
    private void tryNext(int by) {
      int n = trying == BADGE ? Badge.COUNT : Walls.LOCK.length, at = tried(); // one's own picture is not among them
      at = ((at >= n ? by > 0 ? -1 : n : at) + by + n) % n;
      feel.play(Feel.MOVE); tryOn(trying, trying == BADGE ? at : Walls.LOCK[at]);
    }
    private int tried() {
      if (trying == BADGE) return badge;
      for (int i = 0; i < Walls.LOCK.length; i++) if (Walls.LOCK[i] == locks.pick()) return i;
      return Walls.LOCK.length;
    }
    /** @param keep else back to the chooser, on the one just tried */
    private void tried(boolean keep) {
      int what = trying, at = tried();
      feel.play(keep ? Feel.PRESS : Feel.BACK);
      if (keep) {
        if (what == LOCKED) locks.keep();
        else { if (badge == Badge.OWN && freshBadge().exists()) freshBadge().renameTo(badgeFile()); badges.edit().putInt("badge", badge).apply(); }
      }
      dropTrial(); screen = HOME;
      chooser(what); faceSel = at; changed();
    }
    /** Whatever was not kept is as if never chosen. */
    private void dropTrial() {
      if (trying == 0) return;
      trying = 0; locks.undo(); freshBadge().delete(); badge(badges.getInt("badge", Badge.first(Home.this))); shaders.clear();
    }
    /** One's own picture and another app's wallpaper are not ours to move. */
    private boolean canMove() { return choosing != BADGE && chosen().pick() != Walls.OWN && chosen().pick() != Walls.LIVE; }
    private Walls chosen() { return choosing == LOCKED ? locks : walls; }
    private int gone; // apps hidden from the library as well
    private boolean showGone;
    private final RectF goneBox = new RectF(1230, 46, 1640, 106);
    private void showGone() { feel.play(Feel.TAB); showGone = !showGone; refresh(); }
    private App current() {
      if (screen == LIBRARY) return all.isEmpty() ? null : all.get(libSel);
      return sel < row.size() ? row.get(sel) : null;
    }
    private float clamp(float v, int n) { return Math.max(0, Math.min(n - 1, v)); }
    private int clampLib(int i) { return (int) clamp(i, Math.max(1, all.size())); }
    private float end() { return Math.max(0, GY + (float) ((all.size() + COLS - 1) / COLS) * GH - tall + 20); }
    private void tab(int t) { feel.play(t == tab ? Feel.END : Feel.TAB); tab = t; sel = 0; pos = 0; refresh(); }
    private void menu(App a) { feel.play(Feel.OPEN); menu = a; menuSel = 0; changed(); }

    // The menu of an app: open, the two places on the home screen (or away from it), Android's page for it.
    // The menu of an app. On the home screen: pin it or take it off; in the library, where apps are arranged: one row of four for where it shows.
    private static final int PIN = 0, OFF = 1, WHERE = 2, ICON_ = 3, NAME = 4, STOP = 5;
    private final int[] atHome = {PIN, OFF, ICON_, NAME, STOP}, inLibrary = {WHERE, ICON_, NAME, STOP};
    private int[] rows() { return screen == LIBRARY ? inLibrary : atHome; }
    private final int[] PLACES = {GAMES, MEDIA, HIDDEN, AWAY};
    private String placeName(int i) { return new String[] {say("Trò chơi", "Games"), say("Đa phương tiện", "Media"), say("Thư viện", "Library"), say("Ẩn", "Hidden")}[i]; }
    private int placeAt() { for (int i = 0; i < 4; i++) if (PLACES[i] == menu.place) return i; return 2; }
    private String item(int row) {
      switch (row) {
        case PIN: return menu.pin == Long.MAX_VALUE ? say("Ghim lên đầu", "Pin to the front") : say("Bỏ ghim", "Unpin");
        case OFF: return say("Ẩn khỏi màn hình chính", "Hide from the home screen");
        case WHERE: return say("Hiện ở", "Show in");
        case ICON_: return menu.own ? say("Trả lại icon gốc", "Restore the icon") : say("Đổi icon", "Change the icon");
        case NAME: return say("Đổi tên", "Rename");
        default: return say("Đóng hẳn, gỡ app", "Force stop, uninstall");
      }
    }
    private void choose(int i) {
      int row = rows()[i];
      if (row == WHERE) { where((placeAt() + 1) % 4); return; }
      feel.play(Feel.PRESS);
      App a = menu;
      menu = null;
      if (row == PIN) pin(a);
      else if (row == OFF) { place(a, HIDDEN); Toast.makeText(Home.this, say("Vẫn còn trong Thư viện", "Still in the Library"), Toast.LENGTH_SHORT).show(); }
      else if (row == ICON_) icon(a);
      else if (row == NAME) rename(a);
      else details(a);
      changed();
    }
    private void where(int i) {
      if (i < 0 || i > 3) { feel.play(Feel.END); return; }
      feel.play(Feel.MOVE); place(menu, PLACES[i]);
    }
    private float menuTall() { return screen == LIBRARY ? 530 : 560; }
    private void menuBox(int i) {
      float t = tall / 2 - menuTall() / 2;
      if (rows()[i] == WHERE) r.set(594, t + 180, 1326, t + 248);
      else { t += screen == LIBRARY ? 282 + (i - 1) * 76 : 142 + i * 76 + (i > 1 ? 18 : 0); r.set(588, t, 1332, t + 74); }
    }
    private void whereBox(int i) { menuBox(0); float w = (r.width() - 12) / 4; r.set(r.left + 6 + i * w, r.top + 6, r.left + 6 + (i + 1) * w, r.bottom - 6); }

    private void press() {
      if (screen == LOCK) { unlock(); return; }
      if (menu != null) { choose(menuSel); return; }
      if (about) { aboutPress(aboutSel); return; }
      if (faces != null) { feel.play(Feel.PRESS); face(faceSel); return; }
      if (panel) { row(panelSel); return; }
      App a = current();
      if (screen == LIBRARY) { if (a != null) { feel.play(Feel.PRESS); open(a); } return; }
      if (zone == BAR) {
        if (barSel < 2) { tab(barSel); return; }
        if (barSel == 2) { panel(true); return; }
        feel.play(Feel.PRESS);
        if (barSel == 5) Sleep.now(Home.this); else if (barSel == 4) chooser(FACE); else settings(Settings.ACTION_SETTINGS);
      } else if (a == null) { feel.play(Feel.OPEN); screen = LIBRARY; libSel = 0; scroll = 0; taught(); changed(); }
      else if (zone == HUB && hubSel == 1) menu(a);
      else { feel.play(Feel.PRESS); open(a); }
    }

    // Choosing a picture, for the player (the app's own and a few cats) or for the background; the last place is one from the Portal.
    private void chooser(int what) {
      choosing = what;
      faceSel = what == WALL ? walls.pick() : 0; // the last place stands for a picture of one's own
      if (what == LOCKED) { faceSel = Walls.LOCK.length; for (int i = 0; i < Walls.LOCK.length; i++) if (Walls.LOCK[i] == locks.pick()) faceSel = i; }
      shaders.clear(); // a shader keeps its picture
      if (what == 0) { faces = null; changed(); return; }
      panel = false;
      if (what == BADGE) faceSel = badge;
      hasLive = what == WALL && Walls.hasLive(getContext());
      Bitmap[] l = new Bitmap[what == BADGE ? Badge.COUNT : what == LOCKED ? Walls.LOCK.length : what == WALL ? Walls.SCENES + 1 : FACES + 1];
      if (what == BADGE) for (int i = 0; i < l.length; i++) {
        l[i] = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888); Canvas v = new Canvas(l[i]); v.drawColor(0xFF2B2F42); Badge.draw(v, i, 160, 90, logo);
      }
      else if (what == LOCKED) for (int i = 0; i < l.length; i++) l[i] = Walls.scene(Walls.LOCK[i], 320, 180);
      else if (what == WALL) { l[0] = backdrop(0xFF2A3FB0); for (int i = 1; i < l.length; i++) l[i] = Walls.scene(i, 320, 180); }
      else {
        l[0] = BitmapFactory.decodeResource(getResources(), R.drawable.avatar);
        Bitmap all = BitmapFactory.decodeResource(getResources(), R.drawable.faces);
        for (int i = 0; i < FACES; i++) l[i + 1] = Bitmap.createBitmap(all, i * 160, 0, 160, 160);
      }
      faces = l;
      changed();
    }
    private void face(int i) {
      int what = choosing;
      if (i == -1) { chosen().moves(!chosen().moves); changed(); return; }
      if (i < -1) { chooser(TABS[i + 4]); faceSel = i; changed(); return; }
      if (i == faces.length) { chooser(0); pickPicture(what); return; }
      if (i > faces.length) {
        chooser(0);
        liveWas = liveNow(); dialog = Walls.live(Home.this, LIVE, () -> chooserAt(WALL, 1));
        return;
      }
      if (what == BADGE) { tryOn(BADGE, i); return; }
      if (what == LOCKED) { tryOn(LOCKED, Walls.LOCK[i]); return; }
      if (what == WALL) wall(i);
      else {
        avatar = faces[i];
        try { if (i == 0) new java.io.File(getFilesDir(), "avatar.png").delete(); else keepAvatar(avatar); }
        catch (java.io.IOException e) { android.util.Log.w("Home", e); }
      }
      chooser(0);
    }
    private int lastFace() { return faces.length + (hasLive ? 1 : 0); }
    // Over the backgrounds: what they are for (-4, -3, -2), and whether they move (-1).
    private final int[] TABS = {WALL, LOCKED, BADGE};
    private void faceBox(int i) {
      if (i == -1 && !canMove()) { r.setEmpty(); return; }
      if (i < 0) { float x = 386 + (i + 4) * 292; r.set(x, tall / 2 - 226, x + 272, tall / 2 - 166); return; } // over the four columns below
      if (choosing != FACE) { float x = 386 + i % 4 * 292, y = tall / 2 - 128 + i / 4 * 208; r.set(x, y, x + 272, y + 153); }
      else { float x = 588 + i % 4 * 196, y = tall / 2 - 233 + i / 4 * 190; r.set(x, y, x + 156, y + 156); }
    }
    private void chooserBox() { if (choosing != FACE) r.set(330, tall / 2 - 262, 1590, tall / 2 + 300); else r.set(530, tall / 2 - 359, 1390, tall / 2 + 357); }
    private String faceName(int i) {
      if (i < -1) return new String[] {say("Màn hình chính", "Home screen"), say("Màn hình khóa", "Lock screen"), say("Nút mở khóa", "Unlock button")}[i + 4];
      if (i < 0) return say("Chuyển động: ", "Motion: ") + (chosen().moves ? say("Bật", "On") : say("Tắt", "Off"));
      if (i == faces.length) return say("Trong máy", "On device");
      if (i > faces.length) return say("Hình động", "Live wallpaper");
      if (choosing == FACE) return say("Ảnh ", "Picture ") + (i + 1);
      if (choosing == BADGE) return Badge.name(i);
      return wallName(choosing == LOCKED ? Walls.LOCK[i] : i);
    }
    private String wallName(int i) {
      if (i >= Walls.GOLD) return new String[] {say("Hạt vàng", "Gold dust"), say("Dải xanh", "Blue stream"), say("Đốm tím", "Violet lights")}[i - Walls.GOLD];
      return new String[] {say("Theo app", "App colour"), say("Núi đêm", "Night mountains"), say("Hoàng hôn", "Sunset"), say("Cực quang", "Northern lights"), say("Tinh vân", "Nebula"), say("Tối giản", "Plain dark")}[i];
    }
    private void drawFaces(Canvas c) {
      boolean wall = choosing != FACE;
      float round = wall ? 18 : 78;
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      chooserBox(); p.setColor(0xF21F2230); c.drawRoundRect(r, 32, 32, p);
      if (!wall) fit(c, say("Chọn ảnh đại diện", "Choose your picture"), r.left + 58, r.top + 76, 38, light, 0xFFFFFFFF, Paint.Align.LEFT, 740);
      if (wall) {
        for (int i = -4; i < (canMove() ? 0 : -1); i++) {
          boolean here = i < -1 && TABS[i + 4] == choosing;
          faceBox(i); p.setColor(here ? 0xFFFFFFFF : i == -1 && chosen().moves ? 0xFF3B82F6 : 0x26FFFFFF); c.drawRoundRect(r, 30, 30, p);
          fit(c, faceName(i), r.centerX(), r.centerY() + 9, 25, medium, here ? 0xFF14151C : 0xFFFFFFFF, Paint.Align.CENTER, r.width() - 36);
          if (faceSel == i) { faceBox(i); ring(c, 30); }
        }
      }
      for (int i = 0; i <= lastFace(); i++) {
        faceBox(i);
        if (i < faces.length) picture(c, faces[i], round);
        else {
          p.setColor(0x26FFFFFF); c.drawRoundRect(r, round, round, p);
          p.setColor(0xFFFFFFFF); float x = r.centerX(), y = r.centerY() - (wall ? 0 : 16);
          if (i > faces.length) { Path t = new Path(); t.moveTo(x - 15, y - 21); t.lineTo(x + 21, y); t.lineTo(x - 15, y + 21); t.close(); c.drawPath(t, p); }
          else { c.drawRoundRect(x - 20, y - 3, x + 20, y + 3, 3, 3, p); c.drawRoundRect(x - 3, y - 20, x + 3, y + 20, 3, 3, p); }
          if (!wall) fit(c, faceName(i), x, y + 52, 22, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.CENTER, 130);
        }
        if (wall) { faceBox(i); fit(c, faceName(i), r.left + 4, r.bottom + 34, 23, Typeface.DEFAULT, i == faceSel ? 0xFFFFFFFF : 0xB3FFFFFF, Paint.Align.LEFT, 266); }
        if (i == faceSel) { faceBox(i); ring(c, round); }
      }
    }

    private Bitmap code; // the way to the PSPortal chat group for a phone's camera, read when first shown
    private void drawAbout(Canvas c) {
      boolean z = Zh.isZh(); // Simplified Chinese: five buttons, the fork's repository is listed too
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      float top = tall / 2 - (z ? 368 : 315);
      r.set(370, top, 1550, top + (z ? 736 : 630)); p.setColor(0xF51D2030); c.drawRoundRect(r, 34, 34, p);
      text(c, "Portal Launcher", 430, top + 92, 48, light, 0xFFFFFFFF, Paint.Align.LEFT);
      text(c, say("Bản ", "Version ") + version(), 1060, top + 92, 25, Typeface.DEFAULT, 0x99FFFFFF, Paint.Align.RIGHT);
      for (int i = 0; i < aboutButtons(); i++) {
        aboutBox(i); p.setColor(0x24FFFFFF); c.drawRoundRect(r, 35, 35, p);
        if (i == aboutSel) ring(c, 35);
        aboutBox(i); fit(c, aboutText(i), r.centerX(), r.centerY() + 9, 27, medium, 0xFFFFFFFF, Paint.Align.CENTER, r.width() - 50);
      }
      float y = top + (z ? 560 : 420);
      for (String one : new String[] {say("Màn hình chính nhẹ cho Portal chạy Android, miễn phí, mã nguồn mở.", "A light home screen for a Portal that runs Android. Free and open source."),
          say("Dành cho máy đã cài Q-HEN của Andy Nguyen (TheOfficialFloW).", "For devices with Q-HEN by Andy Nguyen (TheOfficialFloW)."), say("Người làm: Kyozx", "Made by Kyozx") + (z ? "。" : ". ") + say("Dự án cá nhân, không liên quan tới Sony.", "A personal project, not affiliated with Sony.")}) {
        android.text.TextPaint q = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG); q.setTextSize(21); q.setColor(0xA6FFFFFF);
        android.text.StaticLayout t = android.text.StaticLayout.Builder.obtain(one, 0, one.length(), q, 630).setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED).setMaxLines(2).setEllipsize(android.text.TextUtils.TruncateAt.END).build();
        c.save(); c.translate(430, y); t.draw(c); c.restore(); y += t.getHeight() + 8;
      }
      if (code == null) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; code = BitmapFactory.decodeResource(getResources(), R.drawable.qq_group, o); }
      r.set(1135, top + 62, 1495, top + 422); p.setColor(0xFFFFFFFF); c.drawRoundRect(r, 26, 26, p);
      r.inset(12, 12); p.setFilterBitmap(false); c.drawBitmap(code, null, r, p); p.setFilterBitmap(true);
      text(c, "PSPortal交流群", 1315, top + 478, 31, medium, 0xFFFFFFFF, Paint.Align.CENTER);
      fit(c, say("Quét bằng điện thoại để hỏi, góp ý", "Scan with your phone for help and ideas"), 1315, top + 518, 22, Typeface.DEFAULT, 0xA6FFFFFF, Paint.Align.CENTER, 400);
    }
    // Update and the daily look over the whole width, Quark and Baidu net disks side by side below; the Chinese page lists the fork's repository under them.
    private int aboutButtons() { return Zh.isZh() ? 5 : 4; }
    private void aboutBox(int i) {
      if (Zh.isZh()) { float zt = tall / 2 - 368 + 138 + i * 80; r.set(430, zt, 1060, zt + 72); return; }
      float t = tall / 2 - 315 + 138 + Math.min(i, 2) * 88; r.set(i == 3 ? 750 : 430, t, i == 2 ? 740 : 1060, t + 72);
    }
    private String aboutText(int i) {
      if (i == 0) return updater.label;
      if (i == 1) return say("Tự kiểm tra mỗi ngày: ", "Check once a day: ") + (updater.daily() ? say("Bật", "On") : say("Tắt", "Off"));
      if (i == 2) return "夸克网盘";
      if (i == 3) return "百度网盘";
      return FORK.substring(8);
    }
    private void aboutPress(int i) { feel.play(Feel.PRESS); aboutSel = i; if (i == 0) updater.press(); else if (i == 1) updater.daily(!updater.daily()); else openPage(i == 2 ? QUARK : i == 3 ? BAIDU : FORK); changed(); }
    private static final String QUARK = "https://pan.quark.cn/s/d1d160eed6ac";
    private static final String BAIDU = "https://pan.baidu.com/s/1CWB2uJsHAnFAsZUvrWjt1Q?pwd=k46i";
    private void openPage(String page) {
      try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(page)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
      catch (ActivityNotFoundException e) { Toast.makeText(Home.this, page, Toast.LENGTH_LONG).show(); }
    }

    /** Home pressed: on the home screen already it opens the quick panel, as the console's button does. */
    void homeKey(boolean here) { if (here && screen == HOME && menu == null && faces == null && !about) panel(!panel); else { panel = false; home(); } }
    private void panel(boolean open) { feel.play(open ? Feel.OPEN : Feel.BACK); panel = open; panelSel = 0; if (open) noteTitle = null; changed(); }
    /** Only what this system can open is shown. */
    void look() {
      quick.look();
      calm = getSystemService(PowerManager.class).isPowerSaveMode();
      boolean gear = Quick.opens(Home.this, new Intent(Settings.ACTION_SETTINGS));
      bar[2].offsetTo(gear ? 1032 : 1136, 24);
      if (gear) bar[3].set(1136, 24, 1212, 100); else bar[3].setEmpty();
      if (Sleep.can(Home.this)) bar[5].set(1312, 24, 1388, 100); else bar[5].setEmpty();
      if (bar[barSel].isEmpty()) barSel = barSel == 5 ? 4 : 2;
      if (!quick.has(panelSel)) panelSel = 0;
    }
    // Low rows, each with its sign, in four groups with a thin line between.
    private static final float PANEL_L = 1304, PANEL_R = 1864, PANEL_T = 118, BAR_L = 1394, BAR_R = 1742;
    private int group(int i) { return i <= Quick.LIGHT ? 0 : i <= Quick.WIFI ? 1 : i <= Quick.KEYS ? 2 : 3; }
    /** The top of a row; of the one after the last it is where the rows end. */
    private float rowTop(int row) {
      float t = PANEL_T + 26; int last = 0;
      for (int i = 0; i < Quick.ROWS; i++) {
        if (!quick.has(i)) { if (i == row) return t; continue; }
        if (group(i) != last) { t += 25; last = group(i); }
        if (i == row) return t;
        t += 64;
      }
      return t;
    }
    private void rowBox(int i) { if (!quick.has(i)) { r.setEmpty(); return; } float t = rowTop(i); r.set(PANEL_L + 14, t, PANEL_R - 14, t + 64); }
    private void row(int i) {
      feel.play(Feel.PRESS);
      if (i == Quick.WALL) chooser(WALL);
      else if (i == Quick.ABOUT) { panel = false; about = true; aboutSel = 0; updater.reset(); changed(); }
      else { quick.press(i); changed(); }
    }
    /** A finger on a slider's row sets it. */
    private boolean slide(float x, float y) {
      for (int i = 0; i < Quick.ROWS; i++) {
        rowBox(i);
        if (quick.slider(i) && r.contains(x, y)) { panelSel = i; quick.set(i, (x - BAR_L) / (BAR_R - BAR_L)); invalidate(); return true; }
      }
      return false;
    }
    private void drawPanel(Canvas c) {
      p.setColor(0x8C000000); c.drawRect(0, 0, 1920, tall, p);
      r.set(PANEL_L, PANEL_T, PANEL_R, rowTop(Quick.ROWS) + 26); p.setColor(0xF7181B26); c.drawRoundRect(r, 22, 22, p);
      int last = 0;
      for (int i = 0; i < Quick.ROWS; i++) {
        if (!quick.has(i)) continue;
        rowBox(i);
        float y = r.centerY(), right = PANEL_R - 34;
        if (group(i) != last) { last = group(i); p.setColor(0x1FFFFFFF); c.drawRect(PANEL_L + 34, r.top - 13, right, r.top - 12, p); }
        if (i == panelSel) { r.inset(3, 3); p.setColor(0x1AFFFFFF); c.drawRoundRect(r, 12, 12, p); r.inset(6, 6); ring(c, 8); }
        Signs.draw(c, p, i, PANEL_L + 50, y, 33);
        if (quick.slider(i)) {
          float at = BAR_L + (BAR_R - BAR_L) * quick.level(i);
          r.set(BAR_L, y - 4, BAR_R, y + 4); p.setColor(0x40FFFFFF); c.drawRoundRect(r, 4, 4, p);
          r.set(BAR_L, y - 4, at, y + 4); p.setColor(0xFFFFFFFF); c.drawRoundRect(r, 4, 4, p);
          c.drawCircle(at, y, 12, p);
        } else text(c, quick.name(i), PANEL_L + 88, y + 10, 27, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.LEFT);
        boolean fresh = i == Quick.ABOUT && updater.waiting() != null;
        if (fresh) { p.setColor(0xFFFF4D4D); c.drawCircle(PANEL_L + 67, y - 14, 7, p); }
        p.setTypeface(Typeface.DEFAULT); p.setTextSize(27);
        float room = right - PANEL_L - 88 - (quick.slider(i) ? 0 : p.measureText(quick.name(i))) - 20;
        short_(c, fresh ? say("Có bản ", "New: ") + updater.waiting() : i == Quick.ABOUT ? say("Bản ", "Version ") + version() : quick.value(i, online()), right, y + 9, 24, fresh ? 0xFFFFFFFF : 0x99FFFFFF, room, Paint.Align.RIGHT);
        Integer lamp = i == Quick.LAMP ? Lamp.color() : null; // the colour it has now
        if (lamp != null) { p.setColor(0xFF000000 | lamp); c.drawCircle(right - 34, y, 11, p); }
      }
    }

    // A notice like the console's: slides in at the top right, stays a few seconds, slides out.
    private String noteTitle, noteText;
    private long noteAt;
    private boolean noteKeys;
    void notice(String title, String text) { notice(title, text, false); }
    void notice(String title, String text, boolean keys) {
      noteKeys = keys;
      noteTitle = title; noteText = text; noteAt = SystemClock.uptimeMillis();
      feel.play(Feel.OPEN);
      announceForAccessibility(title);
      invalidate();
    }
    private void drawNotice(Canvas c) {
      float t = (SystemClock.uptimeMillis() - noteAt) / 1000f, stay = 6;
      if (t > stay + 0.4f) { noteTitle = null; return; }
      float in = ease(t / 0.4f) * (1 - ease((t - stay) / 0.4f)), x = 1920 - 640 * in;
      c.save(); c.translate(0, 52); // Android says 20% too, in a strip just above
      r.set(x, 124, x + 600, 244); p.setColor(0xF5262A38); c.drawRoundRect(r, 24, 24, p);
      boolean low = !noteKeys && !charging && battery <= 20;
      p.setColor(noteKeys ? 0xFF3B82F6 : low ? 0xFFFF6B5E : 0xFF5FE08A); c.drawCircle(x + 66, 184, 34, p);
      p.setColor(0xFFFFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
      r.set(x + 47, 173, x + 81, 195); c.drawRoundRect(r, 5, 5, p);
      p.setStyle(Paint.Style.FILL);
      if (noteKeys) { for (int i = 0; i < 4; i++) c.drawRect(x + 52 + i * 7, 178, x + 55 + i * 7, 181, p); c.drawRect(x + 56, 187, x + 72, 190, p); }
      else { c.drawRect(x + 83, 180, x + 87, 188, p); c.drawRect(x + 51, 177, x + 51 + 26 * Math.max(0.15f, battery / 100f), 191, p); }
      fit(c, noteTitle, x + 122, 176, 32, medium, 0xFFFFFFFF, Paint.Align.LEFT, 455);
      fit(c, noteText, x + 122, 216, 26, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.LEFT, 455);
      c.restore();
      if (t < 0.4f || t > stay) postInvalidateOnAnimation(); else postInvalidateDelayed(Math.round((stay - t) * 1000) + 1);
    }

    private void tap(float x, float y) {
      if (trying != 0) { if (useBox.contains(x, y)) tried(true); else if (otherBox.contains(x, y)) tried(false); else tryNext(x < 960 ? -1 : 1); return; }
      if (screen == LOCK) { unlock(); return; }
      if (about) { for (int i = 0; i < aboutButtons(); i++) { aboutBox(i); if (r.contains(x, y)) { aboutPress(i); return; } } back(); return; }
      if (faces != null) {
        for (int i = choosing == FACE ? 0 : -4; i <= lastFace(); i++) { faceBox(i); if (r.contains(x, y)) { feel.play(Feel.PRESS); face(i); return; } }
        chooserBox();
        if (!r.contains(x, y)) back();
        return;
      }
      if (panel) {
        r.set(PANEL_L, PANEL_T, PANEL_R, rowTop(Quick.ROWS) + 26);
        if (!r.contains(x, y)) { panel(false); return; }
        if (slide(x, y)) return;
        for (int i = 0; i < Quick.ROWS; i++) { rowBox(i); if (r.contains(x, y)) { panelSel = i; row(i); return; } }
        return;
      }
      if (menu != null) {
        if (screen == LIBRARY) for (int i = 0; i < 4; i++) { whereBox(i); if (r.contains(x, y)) { menuSel = 0; where(i); return; } }
        for (int i = 0; i < rows().length; i++) { menuBox(i); if (rows()[i] != WHERE && r.contains(x, y)) { choose(i); return; } }
        back();
        return;
      }
      if (screen == LIBRARY && gone > 0 && goneBox.contains(x, y)) { showGone(); return; }
      if (screen == LIBRARY && y < 170) { back(); return; }
      int i = at(x, y);
      if (screen == LIBRARY) { if (i >= 0) { libSel = i; press(); } return; }
      for (int b = 0; b < 6; b++) if (bar[b].contains(x, y)) { zone = b < 2 ? ROW : BAR; barSel = b; if (b < 2) tab(b); else press(); return; }
      if (i >= 0) { sel = i; zone = ROW; changed(); press(); }
      else if (current() != null && openBox.contains(x, y)) { feel.play(Feel.PRESS); open(current()); }
      else if (current() != null && moreBox.contains(x, y)) menu(current());
    }

    private float size(float d) { return SMALL + (BIG - SMALL) * Math.max(0, 1 - Math.abs(d)); }
    private float left(float d) { return LEFT + d * (SMALL + GAP) + (d < 0 ? -9 * Math.min(1, -d) : (BIG - SMALL + 9) * Math.min(1, d)); }
    private int at(float x, float y) {
      if (screen == LIBRARY) {
        int col = (int) ((x - GX) / GW), line = (int) Math.floor((y - GY + scroll) / GH), i = line * COLS + col;
        return x < GX || col >= COLS || y < 170 || line < 0 || i >= all.size() ? -1 : i;
      }
      for (int i = 0; i <= row.size(); i++) {
        float d = i - pos, s = size(d), l = left(d);
        if (x >= l && x <= l + s && y >= TOP - 6 && y <= TOP + s + 6) return i;
      }
      return -1;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
      boolean done = touch.onTouchEvent(e);
      int a = e.getActionMasked();
      if (drag && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) {
        drag = false;
        if (screen == LIBRARY) { // the picked app follows the finger, so the list stays where it was left
          int line = Math.round(scroll / GH);
          if (libSel / COLS < line || libSel / COLS > line + 1) libSel = clampLib(line * COLS + libSel % COLS);
        }
        changed();
      }
      return done;
    }

    @Override public boolean onKeyDown(int k, KeyEvent e) {
      if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) return super.onKeyDown(k, e);
      if (trying != 0) {
        if (k == KeyEvent.KEYCODE_DPAD_LEFT || k == KeyEvent.KEYCODE_DPAD_RIGHT) tryNext(k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
        else if (e.getRepeatCount() > 0) return true;
        else if (k == KeyEvent.KEYCODE_BUTTON_A || k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER) tried(true);
        else if (k == KeyEvent.KEYCODE_BUTTON_B) tried(false);
        else return super.onKeyDown(k, e);
        return true;
      }
      if (screen == LOCK) { if (e.getRepeatCount() == 0) unlock(); return true; }
      int dx = k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : 0;
      int dy = k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : k == KeyEvent.KEYCODE_DPAD_UP ? -1 : 0;
      if (dx != 0 || dy != 0) { move(dx, dy, e.getRepeatCount() > 0); return true; }
      boolean first = e.getRepeatCount() == 0;
      switch (k) {
        case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: if (first) press(); return true;
        case KeyEvent.KEYCODE_BUTTON_B: if (first) back(); return true;
        case KeyEvent.KEYCODE_BUTTON_START: case KeyEvent.KEYCODE_MENU:
          if (first && menu == null && faces == null && !about && !panel && current() != null) menu(current()); return true;
        case KeyEvent.KEYCODE_BUTTON_Y: if (first && menu == null && faces == null && !about) { if (screen == HOME) panel(!panel); else if (screen == LIBRARY && gone > 0) showGone(); } return true;
        case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_BUTTON_R1:
          if (first && menu == null && faces == null && !about && !panel && screen == HOME) { zone = ROW; tab(k == KeyEvent.KEYCODE_BUTTON_L1 ? 0 : 1); } return true;
        default: return super.onKeyDown(k, e);
      }
    }
    private void move(int dx, int dy, boolean held) {
      int was = Objects.hash(menuSel, faceSel, panelSel, libSel, zone, barSel, hubSel, sel);
      if (panel && dx != 0 && quick.slider(panelSel)) {
        float old = quick.level(panelSel);
        quick.step(panelSel, dx);
        feel.play(quick.level(panelSel) == old ? Feel.END : Feel.MOVE);
        invalidate();
        return;
      }
      if (about) { int n = Zh.isZh() ? (int) clamp(aboutSel + (dy != 0 ? dy : dx), aboutButtons() - 1) : dy > 0 ? Math.min(aboutSel == 3 ? 3 : 2, aboutSel + 1) : dy < 0 ? Math.max(0, Math.min(1, aboutSel - 1)) : aboutSel < 2 ? aboutSel : dx > 0 ? 3 : 2; if (n != aboutSel) { aboutSel = n; feel.play(Feel.MOVE); changed(); } return; }
      if (faces != null) { int to = faceSel + dx + dy * 4, last = lastFace(); if (dy > 0 && to > last && faceSel / 4 < last / 4) to = last; int edge = canMove() ? -1 : -2; if (faceSel < 0) faceSel = dy > 0 ? faceSel + 4 : Math.max(-4, Math.min(edge, faceSel + dx)); else if (to >= 0 && to <= last) faceSel = to; else if (dy < 0 && choosing != FACE) faceSel = Math.min(edge, faceSel - 4); }
      else if (panel) { do panelSel = (int) clamp(panelSel + dy, Quick.ROWS); while (!quick.has(panelSel)); } // the first and the last are always there
      else if (menu != null && rows()[menuSel] == WHERE && dx != 0) { where(placeAt() + dx); return; }
      else if (menu != null) menuSel = (int) clamp(menuSel + dy, rows().length);
      else if (screen == LIBRARY) {
        int to = libSel + dx + dy * COLS;
        if (dy > 0 && to >= all.size() && libSel / COLS < (all.size() - 1) / COLS) to = all.size() - 1;
        if (to >= 0 && to < all.size()) libSel = to;
      } else if (dy != 0) {
        int to = zone + dy;
        if (to == HUB && current() == null) to = ROW;
        zone = Math.max(BAR, Math.min(HUB, to));
        if (zone == HUB) hubSel = 0;
      } else if (zone == BAR) { int b = barSel + dx; while (b >= 0 && b < 6 && bar[b].isEmpty()) b += dx; if (b >= 0 && b < 6) barSel = b; }
      else if (zone == HUB) hubSel = (int) clamp(hubSel + dx, 2);
      else sel = (int) clamp(sel + dx, row.size() + 1);
      boolean moved = was != Objects.hash(menuSel, faceSel, panelSel, libSel, zone, barSel, hubSel, sel);
      if (moved || !held) feel.play(moved ? Feel.MOVE : Feel.END); // held at the end: one bump, not a rattle
      if (!moved) return;
      changed();
    }

    private void text(Canvas c, String s, float x, float y, float size, Typeface f, int color, Paint.Align a) {
      p.setShader(null); p.setStyle(Paint.Style.FILL); p.setTypeface(f); p.setTextSize(size); p.setColor(color); p.setTextAlign(a);
      c.drawText(s, x, y, p);
    }
    /** Smaller when a language needs more room than there is. */
    private void fit(Canvas c, String s, float x, float y, float size, Typeface f, int color, Paint.Align a, float wide) {
      p.setTypeface(f); p.setTextSize(size);
      text(c, s, x, y, size * Math.min(1, wide / p.measureText(s)), f, color, a);
    }
    private void short_(Canvas c, String s, float x, float y, float size, int color, float wide, Paint.Align a) {
      p.setTypeface(Typeface.DEFAULT); p.setTextSize(size);
      int n = p.breakText(s, true, wide, null);
      text(c, n < s.length() ? s.substring(0, Math.max(0, n - 1)).trim() + "…" : s, x, y, size, Typeface.DEFAULT, color, a);
    }
    /** The console's ring: a thin bright line a little off what it goes around, white above and warm below. */
    private void ring(Canvas c, float round) {
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f); p.setColor(0xFFFFFFFF);
      p.setShader(new LinearGradient(0, r.top, 0, r.bottom, 0xFFFFFFFF, 0xFFE3C4C8, Shader.TileMode.CLAMP));
      r.inset(-6, -6);
      c.drawRoundRect(r, round + 6, round + 6, p);
      p.setShader(null); p.setStyle(Paint.Style.FILL);
    }
    private void picture(Canvas c, Bitmap b, float round) {
      BitmapShader t = shaders.computeIfAbsent(b, x -> new BitmapShader(x, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
      fit.setScale(r.width() / b.getWidth(), r.height() / b.getHeight());
      fit.postTranslate(r.left, r.top);
      t.setLocalMatrix(fit);
      p.setColor(0xFFFFFFFF); p.setShader(t);
      c.drawRoundRect(r, round, round, p);
      p.setShader(null);
    }

    /** With a moving background only that is drawn anew; what stands still over it is kept as it was recorded. */
    private static final int FRAME_MS = 66; // Modified by 秀一同学: one step of a moving background, about fifteen a second (was forty ms)
    private final RenderNode still = new RenderNode("still"), low = new RenderNode("low");
    private boolean ticked;
    private long flowAt;
    private Bitmap lowOf; private int lowPick; // what the kept background shows
    private float flow; // the background's own time: it goes on where it was after another app
    private final Runnable tick = () -> { ticked = true; super.invalidate(); };
    @Override public void invalidate() { ticked = false; super.invalidate(); } // anything else may have changed a word

    @Override protected void onDraw(Canvas c) {
      boolean same = ticked && still.hasDisplayList() && screen != LOCK; ticked = false; removeCallbacks(tick);
      u = getWidth() / 1920f;
      tall = getHeight() / u;
      boolean moving = false;
      if (!drag && screen == HOME) { if (Math.abs(sel - pos) > 0.002f) { pos += (sel - pos) * 0.26f; moving = true; } else pos = sel; }
      if (!drag && screen == LIBRARY) {
        float want = Math.max(0, Math.min(end(), (libSel / COLS) * GH - GH * 0.35f));
        if (Math.abs(want - scroll) > 0.5f) { scroll += (want - scroll) * 0.24f; moving = true; } else scroll = want;
      }
      boolean sliding = moving || drag, fading = fade < 1;
      if (fading) { fade = Math.min(1, fade + 0.09f); moving = true; }

      if (walls.pick() == Walls.LIVE) c.drawColor(0, PorterDuff.Mode.CLEAR); // else each shade lies on the last one
      c.save();
      c.scale(u, u);
      r.set(0, 0, 1920, tall);
      p.setColor(0xFFFFFFFF);
      Walls w = lockBack() ? locks : walls;
      boolean alive = w.moves && !calm && w.pick() != Walls.OWN && w.pick() != Walls.LIVE;
      boolean less = alive && c.isHardwareAccelerated(); // what moves is drawn at the size its picture has anyway, 1280 across, and spread out once
      // The row comes first: while it slides (or the finger drags it) the background stands still, and it never needs more than about fifteen pictures a second.
      // Modified by 秀一同学: frozen background while sliding and a lighter beat (see FRAME_MS) keep the moving scenes without the stutter.
      boolean again = !less || fading || !low.hasDisplayList() || lowOf != back || lowPick != w.pick() || !sliding && SystemClock.uptimeMillis() - flowAt >= FRAME_MS - 8;
      if (!less) low.discardDisplayList(); else { lowOf = back; lowPick = w.pick(); }
      Canvas full = c;
      if (again) {
      if (less) { low.setPosition(0, 0, 1280, Math.round(tall * 2 / 3)); low.setUseCompositingLayer(true, null); c = low.beginRecording(); c.scale(2 / 3f, 2 / 3f); }
      if (fade < 1) { if (back == walls.now && walls.pick() == Walls.LIVE) p.setAlpha(Math.round(255 * (1 - fade))); c.drawBitmap(before, null, r, p); } // the live one shows through
      p.setAlpha(Math.round(255 * fade));
      c.drawBitmap(back, null, r, p);
      p.setAlpha(255);
      if (alive) { long now = SystemClock.uptimeMillis(); flow = (flow + Math.min(100, now - flowAt) / 1000f) % 7200; flowAt = now; motion.draw(c, w.pick(), flow, 1920, tall, waves); r.set(0, 0, 1920, tall); }
      else if (w.now == null) c.drawBitmap(waves, null, r, p);
      else if (w.pick() == 2) motion.sea(c, 3, 1920, tall, fade); // the same water, standing still
      if (less) { low.endRecording(); c = full; }
      }
      if (less) { c.save(); c.scale(1.5f, 1.5f); c.drawRenderNode(low); c.restore(); }
      Canvas under = c; boolean keep = alive && screen != LOCK && !moving && c.isHardwareAccelerated();
      if (keep && !same) { still.setPosition(0, 0, getWidth(), getHeight()); c = still.beginRecording(); c.scale(u, u); }
      if (!keep || !same) {
      if (screen == LOCK) drawLock(c); else if (screen == LIBRARY) drawLibrary(c); else drawHome(c);
      if (menu != null) drawMenu(c);
      if (panel) drawPanel(c);
      if (faces != null) drawFaces(c);
      if (about) drawAbout(c);
      if (noteTitle != null && screen != LOCK) drawNotice(c);
      }
      if (keep) { if (!same) still.endRecording(); c = under; c.restore(); c.drawRenderNode(still); } else { still.discardDisplayList(); c.restore(); }
      if (moving) postInvalidateOnAnimation(); else if (alive && screen != LOCK) postDelayed(tick, FRAME_MS); // the welcome screen keeps its own time
    }

    private String clock() { return android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date()); }

    /** The welcome screen: the time and day on top, the logo beating in the middle, everything rising into place at a wake. */
    private void drawLock(Canvas c) {
      float now = (SystemClock.uptimeMillis() - wokeAt) / 1000f;
      float in = ease(now / 0.7f), late = ease((now - 0.25f) / 0.7f);

      boolean warm = locks.pick() == Walls.GOLD || locks.pick() == 2 || locks.pick() == Walls.OWN; // the clock takes the picture's side
      int tint = warm ? 0xE9CFA6 : 0xB9CBFF, halo = warm ? 0xFFE9C8 : 0xDCE6FF;
      String t = clock();
      p.setShader(null); p.setTypeface(thin); p.setTextSize(230); p.setTextAlign(Paint.Align.CENTER); p.setLetterSpacing(-0.03f);
      p.setColor(0xFFFFFFFF);
      p.setShader(new LinearGradient(0, 170, 0, 350, 0xFFFFFFFF, 0xFF000000 | tint, Shader.TileMode.CLAMP));
      p.setAlpha(Math.round(255 * in));
      c.drawText(t, 960, 345 + 26 * (1 - in), p);
      p.setShader(null); p.setLetterSpacing(0.16f); p.setTypeface(medium); p.setTextSize(27);
      String day = new java.text.SimpleDateFormat(vi() ? "EEEE  ·  d 'tháng' M" : Words.other() ? android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM") : "EEEE  ·  d MMMM", vi() || Words.other() ? Locale.getDefault() : Locale.ENGLISH).format(new Date()).toUpperCase(Locale.ROOT);
      float half = p.measureText(day) / 2, y = 430 + 26 * (1 - late);
      p.setColor(0xFF000000 | halo); p.setAlpha(Math.round(225 * late));
      c.drawText(day, 960, y, p);
      p.setLetterSpacing(0);
      for (int i = -1; i < 2; i += 2) { // a hairline on each side, fading outwards
        float x0 = 960 + i * (half + 30), x1 = x0 + i * 150 * late;
        p.setShader(new LinearGradient(x0, 0, x1 + i, 0, 0xB3000000 | tint, tint, Shader.TileMode.CLAMP));
        c.drawRect(Math.min(x0, x1), y - 11, Math.max(x0, x1), y - 9, p);
      }
      p.setShader(null);

      // The beat: up fast, a small second one, then rest. A ring of light leaves the logo with each.
      float turn = now % BEAT / BEAT, x = 960; y = 700;
      float beat = bump(turn, 0.08f, 0.09f) + 0.45f * bump(turn, 0.26f, 0.08f), grow = (0.8f + 0.2f * late) * (1 + 0.10f * beat);
      p.setStyle(Paint.Style.STROKE); p.setColor(0xFFFFFFFF);
      for (int i = 0; i < 2; i++) {
        float k = turn - 0.08f - i * 0.18f;
        if (k <= 0 || k > 0.75f) continue;
        k /= 0.75f;
        float out = 1 - (1 - k) * (1 - k);
        p.setStrokeWidth(5 - 4 * k); p.setAlpha(Math.round((i == 0 ? 130 : 70) * (1 - k) * (1 - k) * late));
        c.drawCircle(x, y, 78 + 120 * out, p);
      }
      p.setStyle(Paint.Style.FILL);
      p.setShader(new RadialGradient(x, y, 190, 0x66000000 | halo, halo, Shader.TileMode.CLAMP));
      p.setAlpha(Math.round((90 + 165 * Math.min(1, beat)) * late));
      c.drawCircle(x, y, 190, p);
      p.setShader(null);
      c.save(); c.scale(grow, grow, x, y);
      p.setColor(0xFFFFFFFF); p.setAlpha(Math.round(255 * late));
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); c.drawCircle(x, y, 76, p);
      p.setStyle(Paint.Style.FILL);
      int alpha = c.saveLayerAlpha(x - 60, y - 60, x + 60, y + 60, Math.round(255 * late));
      if (ownBadge != null) { r.set(x - 57, y - 57, x + 57, y + 57); picture(c, ownBadge, 57); } else Badge.draw(c, badge == Badge.OWN ? 0 : badge, x, y, logo);
      c.restoreToCount(alpha);
      c.restore();
      p.setAlpha(255);
      if (trying != 0) {
        useBox.set(590, 858, 940, 930); otherBox.set(980, 858, 1330, 930);
        p.setColor(0xE6FFFFFF); c.drawRoundRect(useBox, 36, 36, p); p.setColor(0x40FFFFFF); c.drawRoundRect(otherBox, 36, 36, p);
        fit(c, "✕  " + say("Dùng", "Use this"), useBox.centerX(), 904, 28, medium, 0xFF14151C, Paint.Align.CENTER, 310);
        fit(c, "○  " + say("Chọn cái khác", "Back"), otherBox.centerX(), 904, 28, medium, 0xFFFFFFFF, Paint.Align.CENTER, 310);
        int at = tried();
        String n = trying == BADGE ? at == Badge.OWN ? say("Trong máy", "On device") : Badge.name(at) : at == Walls.LOCK.length ? say("Trong máy", "On device") : wallName(Walls.LOCK[at]);
        text(c, "‹   " + n + "   ›", x, 990, 28, Typeface.DEFAULT, 0xCCFFFFFF, Paint.Align.CENTER);
      } else text(c, say("Nhấn nút bất kỳ để bắt đầu", "Press any button to start"), x, 890, 30, Typeface.DEFAULT, Math.round(200 * late) << 24 | 0xFFFFFF, Paint.Align.CENTER);
      if (now < LIVELY) postInvalidateOnAnimation(); // then still, should the screen be kept on
    }
    private float ease(float k) { k = 1 - Math.max(0, Math.min(1, k)); return 1 - k * k * k; }
    private float bump(float at, float mid, float wide) { float k = (at - mid) / wide; return (float) Math.exp(-k * k * 2.5f); }

    private void drawHome(Canvas c) {
      drawBar(c);
      for (int i = 0; i <= row.size(); i++) if (i != sel) drawTile(c, i);
      drawTile(c, sel);
      App a = current();
      short_(c, a == null ? say("Thư viện", "Library") : a.name, LEFT + BIG + 24, TOP + BIG - 13, 30, 0xFFFFFFFF, 900, Paint.Align.LEFT);
      text(c, a == null ? say("Thư viện", "Library") : a.name, LEFT, tall - 366, 56, light, 0xFFFFFFFF, Paint.Align.LEFT);
      if (a == null) { fit(c, say("Tất cả app trên máy. Chọn app nào hiện ở màn chính tại đây.", "Every app on the Portal. Choose here which ones the home screen shows."), LEFT, tall - 304, 30, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.LEFT, 1740); return; }
      String time = played.of(a.cn.flattenToString());
      if (time != null) text(c, (a.place == MEDIA ? say("Đã dùng ", "Used ") : say("Đã chơi ", "Played ")) + time, LEFT, tall - 304, 30, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.LEFT);
      openBox.set(LEFT, tall - 260, LEFT + 330, tall - 188);
      moreBox.set(LEFT + 348, tall - 260, LEFT + 420, tall - 188);
      p.setColor(0x2EFFFFFF);
      c.drawRoundRect(openBox, 36, 36, p); c.drawRoundRect(moreBox, 36, 36, p);
      fit(c, say("Mở", "Open"), openBox.centerX(), openBox.centerY() + 10, 29, medium, 0xFFFFFFFF, Paint.Align.CENTER, openBox.width() - 40);
      for (int i = -1; i < 2; i++) c.drawCircle(moreBox.centerX() + i * 10, moreBox.centerY(), 3, p);
      if (zone == HUB) { r.set(hubSel == 0 ? openBox : moreBox); ring(c, 36); }
    }

    private void drawTile(Canvas c, int i) {
      float d = i - pos, s = size(d), l = left(d), round = 30;
      if (l > 1920 || l + s < 0) return;
      r.set(l, TOP, l + s, TOP + s);
      if (i < row.size()) {
        picture(c, row.get(i).tile, round);
        if (row.get(i).pin != Long.MAX_VALUE) { // a pin in the corner
          float k = Math.max(.68f, s / BIG); Signs.pinned(c, p, l + s - 25 * k, TOP + 25 * k, k); // smaller on a small one
        }
      }
      else { // the library: six squares
        p.setColor(0xB3101425); c.drawRoundRect(r, round, round, p);
        p.setColor(0xFFFFFFFF);
        float q = s * 0.13f, g = s * 0.05f, x = r.centerX() - q * 1.5f - g, y = r.centerY() - q * 1.5f - g;
        for (int n = 0; n < 9; n++) { float a = x + n % 3 * (q + g), b = y + n / 3 * (q + g); c.drawRoundRect(a, b, a + q, b + q, 3, 3, p); }
      }
      if (i == sel) {
        if (zone == ROW) { r.set(l, TOP, l + s, TOP + s); ring(c, round); }
      }
    }

    private void drawBar(Canvas c) {
      float x = 95;
      for (int i = 0; i < 2; i++) { // each tab as wide as its word
        String name = i == 0 ? say("Trò chơi", "Games") : say("Đa phương tiện", "Media");
        text(c, name, x, 73, 36, tab == i ? medium : Typeface.DEFAULT, tab == i ? 0xFFFFFFFF : 0x80FFFFFF, Paint.Align.LEFT);
        float wide = p.measureText(name);
        bar[i].set(x - 24, 24, x + wide + 24, 100);
        x += wide + 76;
      }
      if (zone == BAR) { r.set(bar[barSel]); r.inset(6, 6); p.setColor(0x26FFFFFF); c.drawRoundRect(r, 32, 32, p); ring(c, 32); }
      // The quick panel: two sliders.
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(0xFFFFFFFF);
      x = bar[2].centerX();
      c.drawLine(x - 18, 53, x + 18, 53, p); c.drawLine(x - 18, 71, x + 18, 71, p);
      p.setStyle(Paint.Style.FILL); c.drawCircle(x + 7, 53, 7, p); c.drawCircle(x - 7, 71, 7, p);
      if (updater.waiting() != null) { p.setColor(0xFFFF4D4D); c.drawCircle(x + 24, 44, 8, p); } // a newer launcher waits in there
      // Wi-Fi: three arcs over a dot, faint without a network.
      p.setStyle(Paint.Style.STROKE); p.setColor(online() ? 0xFFFFFFFF : 0x55FFFFFF);
      p.setTypeface(light); p.setTextSize(37);
      float end = 1838 - p.measureText(clock()) - 44; // the battery ends here
      p.setTypeface(Typeface.DEFAULT); p.setTextSize(27);
      x = end - 56 - p.measureText(battery + "%") - 40;
      float y = 73;
      for (int i = 1; i <= 3; i++) { r.set(x - i * 7, y - i * 7, x + i * 7, y + i * 7); c.drawArc(r, 225, 90, false, p); }
      p.setStyle(Paint.Style.FILL); c.drawCircle(x, y - 1, 3, p);
      // Settings: a ring with eight teeth.
      p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.BUTT); p.setColor(0xFFFFFFFF); p.setStrokeWidth(8);
      x = bar[3].centerX(); y = 62;
      if (!bar[3].isEmpty()) c.drawCircle(x, y, 10, p);
      for (int i = 0; i < 8 && !bar[3].isEmpty(); i++) {
        float a = (float) Math.cos(Math.PI * i / 4), b = (float) Math.sin(Math.PI * i / 4);
        c.drawLine(x + 11 * a, y + 11 * b, x + 18 * a, y + 18 * b, p);
      }
      p.setStyle(Paint.Style.FILL);
      r.set(1238, 38, 1286, 86); picture(c, avatar, 24);
      p.setColor(0xFF43C463); c.drawCircle(1278, 80, 7, p);
      // Screen off: the power sign.
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(0xFFFFFFFF);
      x = bar[5].centerX(); r.set(x - 16, 48, x + 16, 80);
      if (!bar[5].isEmpty()) { c.drawArc(r, -55, 290, false, p); c.drawLine(x, 44, x, 62, p); }
      p.setStyle(Paint.Style.FILL);
      if (battery >= 0) battery(c, end);
      text(c, clock(), 1838, 74, 37, light, 0xFFFFFFFF, Paint.Align.RIGHT);
    }

    /** The percent and a battery filled to it, ending at x. */
    private void battery(Canvas c, float x) {
      p.setColor(0xFFFFFFFF); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
      r.set(x - 46, 50, x - 5, 73); c.drawRoundRect(r, 6, 6, p);
      p.setStyle(Paint.Style.FILL); c.drawRect(x - 2, 57, x + 2, 66, p);
      p.setColor(charging ? 0xFF5FE08A : battery <= 15 ? 0xFFFF6B5E : 0xFFFFFFFF);
      c.drawRoundRect(x - 41, 55, x - 41 + 31 * battery / 100f, 68, 2, 2, p);
      text(c, battery + "%", x - 56, 72, 27, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.RIGHT);
    }

    private boolean teach; // the library says how it works the first five times
    private void taught() {
      SharedPreferences k = getSharedPreferences("keys", MODE_PRIVATE); int n = k.getInt("library", 0);
      teach = n < 5; if (teach) k.edit().putInt("library", n + 1).apply();
    }
    /** Only the first sentence: how many apps. Thai has no full stop, there it is the first word. */
    private String brief(String s) { String f = s.split("[.。।]")[0]; return f.length() < s.length() ? f : " " + s.trim().split(" ")[0]; }
    private void drawLibrary(Canvas c) {
      c.save(); c.clipRect(0, 170, 1920, tall);
      for (int i = 0; i < all.size(); i++) {
        App a = all.get(i);
        float x = GX + i % COLS * GW, y = GY + i / COLS * GH - scroll;
        if (y > tall || y + GH < 170) continue;
        r.set(x, y, x + GS, y + GS); picture(c, a.tile, 30);
        if (a.place == AWAY) { p.setColor(0xA6000000); c.drawRoundRect(r, 30, 30, p); }
        if (i == libSel) { r.set(x, y, x + GS, y + GS); ring(c, 30); }
        short_(c, a.name, x + 2, y + GS + 42, 28, i == libSel ? 0xFFFFFFFF : 0xB3FFFFFF, GS - 34, Paint.Align.LEFT);
        if (a.place >= 0) { // a small house: on the home screen
          p.setColor(0xCCFFFFFF); float hx = x + GS - 14, hy = y + GS + 33;
          path.rewind(); path.moveTo(hx - 13, hy); path.lineTo(hx, hy - 12); path.lineTo(hx + 13, hy); path.lineTo(hx + 8, hy); path.lineTo(hx + 8, hy + 11); path.lineTo(hx - 8, hy + 11); path.lineTo(hx - 8, hy); path.close();
          c.drawPath(path, p);
        }
      }
      c.restore();
      if (gone > 0) {
        p.setColor(showGone ? 0xFF3B82F6 : 0x26FFFFFF); c.drawRoundRect(goneBox, 30, 30, p);
        fit(c, "△  " + say("App đang ẩn", "Hidden apps") + ": " + gone, goneBox.centerX(), goneBox.centerY() + 9, 25, medium, 0xFFFFFFFF, Paint.Align.CENTER, goneBox.width() - 40);
      }
      text(c, "‹  " + say("Thư viện", "Library"), GX - 4, 92, 46, light, 0xFFFFFFFF, Paint.Align.LEFT);
      String how = say(" app. Giữ vào app hoặc bấm Options để chọn nơi hiện. Hình ngôi nhà: đang hiện ở màn chính.", " apps. Hold an app or press Options to choose where it shows. A house: on the home screen.");
      fit(c, all.size() + (teach ? how : brief(how)), GX, 144, 27, Typeface.DEFAULT, 0xA6FFFFFF, Paint.Align.LEFT, 1740);
      text(c, clock(), 1838, 74, 37, light, 0xFFFFFFFF, Paint.Align.RIGHT);
    }

    private void drawMenu(Canvas c) {
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      float top = tall / 2 - menuTall() / 2;
      r.set(570, top, 1350, top + menuTall()); p.setColor(0xF51D2030); c.drawRoundRect(r, 34, 34, p);
      r.set(600, top + 28, 690, top + 118); picture(c, menu.tile, 20);
      String time = played.of(menu.cn.flattenToString());
      fit(c, menu.name, 714, top + (time == null ? 85 : 66), 35, medium, 0xFFFFFFFF, Paint.Align.LEFT, 600);
      if (time != null) text(c, (menu.place == MEDIA ? say("Đã dùng ", "Used ") : say("Đã chơi ", "Played ")) + time, 714, top + 103, 23, Typeface.DEFAULT, 0x99FFFFFF, Paint.Align.LEFT);
      p.setColor(0x1CFFFFFF); { float y = top + (screen == LIBRARY ? 265 : 302); c.drawRect(600, y, 1320, y + 2, p); }
      int[] signs = {Signs.PIN, Signs.EYE, 0, Quick.WALL, Signs.PEN, Signs.INFO};
      for (int i = 0; i < rows().length; i++) {
        int row = rows()[i];
        menuBox(i);
        float y = r.centerY();
        if (row == WHERE) {
          text(c, item(row), 618, r.top - 14, 23, Typeface.DEFAULT, 0x99FFFFFF, Paint.Align.LEFT);
          p.setColor(0x1AFFFFFF); c.drawRoundRect(r, 34, 34, p);
          if (i == menuSel) ring(c, 34);
          for (int n = 0; n < 4; n++) {
            whereBox(n); boolean on = n == placeAt();
            if (on) { p.setColor(0xFFFFFFFF); c.drawRoundRect(r, 28, 28, p); }
            fit(c, placeName(n), r.centerX(), r.centerY() + 8, 23, on ? medium : Typeface.DEFAULT, on ? 0xFF14151C : 0xCCFFFFFF, Paint.Align.CENTER, r.width() - 20);
          }
          continue;
        }
        if (i == menuSel) { p.setColor(0x24FFFFFF); c.drawRoundRect(r, 37, 37, p); ring(c, 37); }
        Signs.draw(c, p, signs[row], 632, y, 33);
        fit(c, item(row), 674, y + 10, 29, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.LEFT, 620);
      }
    }

    /** The console's thin waves and a few specks, drawn once into a picture. */
    private Bitmap waves() {
      Bitmap b = Bitmap.createBitmap(1440, 810, Bitmap.Config.ALPHA_8);
      Canvas c = new Canvas(b);
      c.scale(0.75f, 0.75f);
      Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(1.3f);
      Path w = new Path();
      for (int band = 0; band < 2; band++) for (int n = 0; n < 22; n++) {
        float t = n / 21f;
        w.rewind();
        for (int x = 0; x <= 1920; x += 24) {
          float k = x / 1920f, y = band == 0 ? 785 - 220 * (float) Math.sin(k * 2.6 - 0.35) * (1 - t * 0.72f) - 30 * k
              : 850 - 120 * (float) Math.sin(k * 2.2 - 0.5) * (1 - t * 0.6f) + 26 * (float) Math.sin(k * 7);
          if (x == 0) w.moveTo(x, y); else w.lineTo(x, y);
        }
        q.setAlpha(Math.round((band == 0 ? 14 : 9) + 40 * t * t * t));
        c.drawPath(w, q);
      }
      specks(c, new Random(5), 70, 3, 0, 1080, 150);
      return b;
    }
    private void specks(Canvas c, Random g, int n, float big, float from, float to, int most) {
      Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(0xFFFFFFFF);
      for (int i = 0; i < n; i++) { q.setAlpha(20 + g.nextInt(most)); c.drawCircle(g.nextFloat() * 1920, from + g.nextFloat() * (to - from), 0.8f + g.nextFloat() * big, q); }
    }
  }
}
