package com.kyozx.portalhome;

// Modified by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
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
  static final class App { ComponentName cn; UserHandle user; String name; Bitmap tile, back; long used, pin; int place; }
  static final int HIDDEN = -1, GAMES = 0, MEDIA = 1;

  /** Vietnamese on a Portal set to Vietnamese, English on any other. */
  static boolean vi() { return Locale.getDefault().getLanguage().equals("vi"); }
  /** Sony's own firmware has no Settings app: say so rather than do nothing. */
  static void missing(Context c) { Toast.makeText(c, say("Máy này không có mục cài đặt đó", "This system has no such settings screen"), Toast.LENGTH_SHORT).show(); }
  static String say(String vi, String en) { return Zh.say(vi, en); }

  private final List<App> apps = new ArrayList<>();
  private final Handler ui = new Handler(Looper.getMainLooper());
  private SharedPreferences used, places, pins;
  private LauncherApps launcher;
  private Shelf shelf;
  private Feel feel;
  private Quick quick;
  private Walls walls;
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
    @Override public void onPackageRemoved(String p, UserHandle u) { load(); }
    @Override public void onPackageAdded(String p, UserHandle u) { load(); }
    @Override public void onPackageChanged(String p, UserHandle u) { load(); }
    @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { load(); }
    @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { load(); }
  };

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    used = getSharedPreferences("used", MODE_PRIVATE);
    places = getSharedPreferences("places", MODE_PRIVATE);
    pins = getSharedPreferences("pins", MODE_PRIVATE);
    launcher = getSystemService(LauncherApps.class);
    feel = new Feel(this);
    quick = new Quick(this, feel);
    walls = new Walls(this);
    shelf = new Shelf(this);
    setContentView(shelf);
    getWindow().setBackgroundDrawable(null); // the shelf covers it all
    getWindow().getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
    getWindow().setDecorFitsSystemWindows(false);
    launcher.registerCallback(changes, ui);
    load();
  }

  @Override protected void onDestroy() { launcher.unregisterCallback(changes); feel.close(); super.onDestroy(); }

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
    super.onResume(); ui.postDelayed(shown, 400); shelf.look(); shelf.invalidate(); shelf.removeCallbacks(tell); shelf.postDelayed(tell, 1500);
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
  private static final int FACE = 1, WALL = 2;
  private final Updater updater = new Updater(this);
  void redraw() { shelf.changed(); }
  private String version; // asked once: the red dot needs it at every frame
  String version() {
    if (version == null) try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { version = "0"; }
    return version;
  }
  static final String PAGE = "https://github.com/kyozxx/Portal-Launcher";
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
  @Override protected void onActivityResult(int what, int result, Intent d) {
    super.onActivityResult(what, result, d);
    if (result != RESULT_OK || d == null || d.getData() == null) return;
    if (what == WALL) { new Thread(() -> {
      boolean ok = false;
      try { walls.take(d.getData()); ok = true; } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.w("Home", e); }
      boolean fine = ok;
      ui.post(() -> {
        if (fine) { walls.choose(Walls.OWN); shelf.changed(); }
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

  /** Reads the apps off the main thread; only the newest reading is shown. */
  private void load() {
    final int mine = ++loads;
    new Thread(() -> {
      List<App> found = new ArrayList<>();
      for (LauncherActivityInfo i : launcher.getActivityList(null, android.os.Process.myUserHandle())) {
        if (i.getComponentName().getPackageName().equals(getPackageName())) continue;
        App a = new App();
        a.cn = i.getComponentName();
        a.user = i.getUser();
        a.name = i.getLabel().toString();
        a.tile = tile(i.getIcon(480));
        a.back = backdrop(tint(a.tile));
        a.place = places.getInt(a.cn.flattenToString(), usual(i.getApplicationInfo()));
        found.add(a);
      }
      ui.post(() -> {
        if (mine != loads) return;
        apps.clear();
        apps.addAll(found);
        sort();
      });
    }).start();
  }

  private void sort() {
    for (App a : apps) { a.used = used.getLong(a.cn.flattenToString(), 0); a.pin = pins.getLong(a.cn.flattenToString(), Long.MAX_VALUE); }
    Collator byName = Collator.getInstance();
    apps.sort((a, b) -> a.pin != b.pin ? Long.compare(a.pin, b.pin) : a.used != b.used ? Long.compare(b.used, a.used) : byName.compare(a.name, b.name));
    shelf.refresh();
  }


  /** Where an app sits until the player says: what came with Android only in the library, players and pictures under Đa phương tiện. */
  static int usual(ApplicationInfo a) {
    if ((a.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return HIDDEN;
    boolean media = a.category == ApplicationInfo.CATEGORY_VIDEO || a.category == ApplicationInfo.CATEGORY_AUDIO
        || a.category == ApplicationInfo.CATEGORY_IMAGE || a.packageName.matches(".*(tube|photo|music|video|netflix).*");
    return media ? MEDIA : GAMES;
  }

  /** A pinned app stays in front of the others, in the order they were pinned; one that was only in the library comes out. */
  private void pin(App a) {
    boolean on = a.pin == Long.MAX_VALUE;
    if (on) pins.edit().putLong(a.cn.flattenToString(), System.currentTimeMillis()).apply(); else pins.edit().remove(a.cn.flattenToString()).apply();
    if (on && a.place == HIDDEN) place(a, GAMES);
    sort();
  }
  private void place(App a, int where) {
    if (where == HIDDEN && a.pin != Long.MAX_VALUE) pin(a);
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

  /** The icon filling a square, as on the console: an adaptive icon without its mask, an old one on a dark tile. */
  static Bitmap tile(Drawable d) {
    int n = 256;
    Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.drawColor(0xFF1C1F2A);
    if (d instanceof AdaptiveIconDrawable) {
      int m = n / 4; // the layers are 108 units for the 72 that show
      for (Drawable l : new Drawable[] {((AdaptiveIconDrawable) d).getBackground(), ((AdaptiveIconDrawable) d).getForeground()})
        if (l != null) { l.setBounds(-m, -m, n + m, n + m); l.draw(c); }
    } else {
      int m = n / 8;
      d.setBounds(m, m, n - m, n - m);
      d.draw(c);
    }
    return b;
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
      opened = true;
      used.edit().putLong(a.cn.flattenToString(), System.currentTimeMillis()).apply();
    } catch (RuntimeException e) {
      Toast.makeText(this, say("Không mở được ", "Could not open ") + a.name, Toast.LENGTH_SHORT).show();
    }
  }

  private void details(App a) {
    try { launcher.startAppDetailsActivity(a.cn, a.user, null, null); }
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
    static final float LEFT = 174, TOP = 126, SMALL = 106, BIG = 168, GAP = 8;             // the row
    static final int COLS = 6; static final float GX = 120, GY = 230, GS = 236, GW = 288, GH = 322; // the library
    static final int LOCK = 0, HOME = 1, LIBRARY = 2;
    static final int BAR = 0, ROW = 1, HUB = 2;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF(), openBox = new RectF(), moreBox = new RectF();
    private final RectF[] bar = {new RectF(78, 24, 240, 100), new RectF(282, 24, 562, 100), new RectF(1032, 24, 1108, 100), new RectF(1136, 24, 1212, 100), new RectF(1224, 24, 1300, 100), new RectF(1312, 24, 1388, 100)};
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), thin = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    private final Bitmap waves = waves(), dust = dust(), blue = backdrop(0xFF2A3FB0), gold = backdrop(0xFF4A3D3A);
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
          if (screen == LOCK) unlock();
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
    void lock() { menu = null; panel = false; faces = null; about = false; screen = LOCK; changed(); fade = 1; } // at once: the first picture after a wake
    void home() { menu = null; panel = false; faces = null; about = false; screen = HOME; zone = ROW; sel = 0; pos = 0; changed(); }
    void back() {
      if (faces != null) { feel.play(Feel.BACK); chooser(0); return; }
      if (about) { feel.play(Feel.BACK); about = false; changed(); return; }
      if (panel) { panel(false); return; }
      if (menu != null || screen == LIBRARY || screen == HOME && zone != ROW) feel.play(Feel.BACK);
      if (menu != null) menu = null;
      else if (screen == LIBRARY) { screen = HOME; zone = ROW; }
      else if (screen == HOME && zone != ROW) zone = ROW;
      changed();
    }
    /** The lists again after the apps, their order or their place changed; the picked app stays picked. */
    void refresh() {
      App was = sel < row.size() ? row.get(sel) : null;
      row.clear(); all.clear(); shaders.clear(); // a shader keeps its picture, and the old ones are gone
      for (App a : apps) { all.add(a); if (a.place == tab) row.add(a); }
      Collator byName = Collator.getInstance();
      all.sort((a, b) -> byName.compare(a.name, b.name));
      int i = row.indexOf(was);
      sel = i >= 0 ? i : Math.min(sel, row.size());
      libSel = clampLib(libSel);
      changed();
    }

    private void changed() {
      App a = menu != null ? menu : current();
      Bitmap want = screen == LOCK ? gold : walls.now != null ? walls.now : screen == LIBRARY || a == null ? blue : a.back;
      if (want != back) { before = back; back = want; fade = 0; }
      setContentDescription(about ? aboutText(aboutSel) : faces != null ? faceName(faceSel) : panel ? quick.name(panelSel) + " " + quick.value(panelSel, online()) : menu != null ? items()[menuSel] : screen == LOCK ? say("Nhấn nút bất kỳ để bắt đầu", "Press any button to start")
          : zone == BAR && screen == HOME ? new String[] {say("Trò chơi", "Games"), say("Đa phương tiện", "Media"), say("Điều khiển nhanh", "Quick controls"), say("Cài đặt", "Settings"), say("Đổi ảnh đại diện", "Change the picture"), say("Tắt màn hình", "Turn screen off")}[barSel] : a == null ? say("Thư viện", "Library") : a.name);
      invalidate();
    }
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
    private String[] items() {
      return new String[] {say("Mở", "Open"), menu.pin == Long.MAX_VALUE ? say("Ghim lên đầu", "Pin to the front") : say("Bỏ ghim", "Unpin"), (menu.place == GAMES ? "✓  " : "") + say("Hiện ở Trò chơi", "Show in Games"),
          (menu.place == MEDIA ? "✓  " : "") + say("Hiện ở Đa phương tiện", "Show in Media"),
          (menu.place == HIDDEN ? "✓  " : "") + say("Chỉ để trong Thư viện", "Only in the Library"), say("Thông tin, gỡ app", "Info, uninstall")};
    }
    private void choose(int i) {
      feel.play(Feel.PRESS);
      App a = menu;
      menu = null;
      if (i == 0) open(a);
      else if (i == 1) pin(a);
      else if (i == 5) details(a);
      else place(a, i == 2 ? GAMES : i == 3 ? MEDIA : HIDDEN);
      changed();
    }
    private void menuBox(int i) { float t = tall / 2 - 6 * 44 + 40 + i * 88; r.set(650, t, 1270, t + 80); }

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
      } else if (a == null) { feel.play(Feel.OPEN); screen = LIBRARY; libSel = 0; scroll = 0; changed(); }
      else if (zone == HUB && hubSel == 1) menu(a);
      else { feel.play(Feel.PRESS); open(a); }
    }

    // Choosing a picture, for the player (the app's own and a few cats) or for the background; the last place is one from the Portal.
    private void chooser(int what) {
      faceSel = what == WALL ? walls.pick() : 0; // the last place stands for a picture of one's own
      choosing = what;
      shaders.clear(); // a shader keeps its picture
      if (what == 0) { faces = null; changed(); return; }
      panel = false;
      Bitmap[] l = new Bitmap[what == WALL ? Walls.SCENES + 1 : FACES + 1];
      if (what == WALL) { l[0] = backdrop(0xFF2A3FB0); for (int i = 1; i < l.length; i++) l[i] = Walls.scene(i, 320, 180); }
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
      if (i == faces.length) { chooser(0); pickPicture(what); return; }
      if (what == WALL) walls.choose(i);
      else {
        avatar = faces[i];
        try { if (i == 0) new java.io.File(getFilesDir(), "avatar.png").delete(); else keepAvatar(avatar); }
        catch (java.io.IOException e) { android.util.Log.w("Home", e); }
      }
      chooser(0);
    }
    private void faceBox(int i) {
      if (choosing == WALL) { float x = 386 + i % 4 * 292, y = tall / 2 - 128 + i / 4 * 208; r.set(x, y, x + 272, y + 153); }
      else { float x = 588 + i % 4 * 196, y = tall / 2 - 233 + i / 4 * 190; r.set(x, y, x + 156, y + 156); }
    }
    private void chooserBox() { if (choosing == WALL) r.set(330, tall / 2 - 262, 1590, tall / 2 + 300); else r.set(530, tall / 2 - 359, 1390, tall / 2 + 357); }
    private String faceName(int i) {
      if (i == faces.length) return say("Trong máy", "On device");
      if (choosing != WALL) return say("Ảnh ", "Picture ") + (i + 1);
      return (Zh.isZh() ? new String[] {"应用配色", "夜山", "日落", "极光", "星云", "纯深色"}
          : vi() ? new String[] {"Theo app", "Núi đêm", "Hoàng hôn", "Cực quang", "Tinh vân", "Tối giản"}
          : new String[] {"App colour", "Night mountains", "Sunset", "Northern lights", "Nebula", "Plain dark"})[i];
    }
    private void drawFaces(Canvas c) {
      boolean wall = choosing == WALL;
      float round = wall ? 18 : 78;
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      chooserBox(); p.setColor(0xF21F2230); c.drawRoundRect(r, 32, 32, p);
      text(c, wall ? say("Chọn ảnh nền", "Choose a background") : say("Chọn ảnh đại diện", "Choose your picture"), r.left + 58, r.top + 76, 38, light, 0xFFFFFFFF, Paint.Align.LEFT);
      for (int i = 0; i <= faces.length; i++) {
        faceBox(i);
        if (i < faces.length) picture(c, faces[i], round);
        else {
          p.setColor(0x26FFFFFF); c.drawRoundRect(r, round, round, p);
          p.setColor(0xFFFFFFFF); float x = r.centerX(), y = r.centerY() - (wall ? 0 : 16);
          c.drawRoundRect(x - 20, y - 3, x + 20, y + 3, 3, 3, p); c.drawRoundRect(x - 3, y - 20, x + 3, y + 20, 3, 3, p);
          if (!wall) text(c, faceName(i), x, y + 52, 22, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (wall) { faceBox(i); text(c, faceName(i), r.left + 4, r.bottom + 34, 23, Typeface.DEFAULT, i == faceSel ? 0xFFFFFFFF : 0xB3FFFFFF, Paint.Align.LEFT); }
        if (i == faceSel) { faceBox(i); ring(c, round); }
      }
    }

    private void drawAbout(Canvas c) {
      boolean zh = Zh.isZh();
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      float top = tall / 2 - (zh ? 400 : 370), bottom = tall / 2 + (zh ? 410 : 370);
      r.set(460, top, 1460, bottom); p.setColor(0xF21F2230); c.drawRoundRect(r, 32, 32, p);
      float y = top + 90;
      text(c, "Portal Launcher", 530, y, 52, light, 0xFFFFFFFF, Paint.Align.LEFT);
      text(c, say("Phiên bản ", "Version ") + version(), 1390, y, 27, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.RIGHT);
      String[] l = zh ? new String[] {"专为运行 Android 的 Portal 打造的轻量主屏幕，免费开源。", "作者：Kyozx  中文化：秀一同学", "适用于已刷入 Andy Nguyen (TheOfficialFloW) Q-HEN 的设备。",
              "无广告、不收集数据，仅联网检查更新。", "个人项目，与 Sony 无关。"}
          : vi() ? new String[] {"Màn hình chính nhẹ cho Portal chạy Android, miễn phí, mã nguồn mở.", "Người làm: Kyozx", "Dành cho máy đã cài Q-HEN của Andy Nguyen (TheOfficialFloW).",
              "Không quảng cáo, không lấy dữ liệu, chỉ lên mạng xem bản mới.", "Dự án cá nhân, không liên quan tới Sony."}
          : new String[] {"A light home screen for a Portal that runs Android. Free and open source.", "Made by Kyozx", "For devices with Q-HEN by Andy Nguyen (TheOfficialFloW).",
              "No ads, nothing collected, online only to check for updates.", "A personal project, not affiliated with Sony."};
      p.setTypeface(Typeface.DEFAULT); p.setTextSize(28);
      float wide = 860; for (String one : l) wide = Math.max(wide, p.measureText(one)); // all smaller together when one is too long for the box
      int step = zh ? 46 : 54, rows = zh ? 62 : 76;
      for (int i = 0; i < l.length; i++) text(c, l[i], 530, y + rows + i * step, 28 * 860 / wide, Typeface.DEFAULT, i == 1 ? 0xFFFFFFFF : 0xCCFFFFFF, Paint.Align.LEFT);
      for (int i = 0; i < aboutButtons(); i++) {
        aboutBox(i); p.setColor(0x24FFFFFF); c.drawRoundRect(r, 18, 18, p);
        if (i == aboutSel) ring(c, 18);
        aboutBox(i);
        text(c, aboutText(i), 960, r.centerY() + 10, 29, medium, 0xFFFFFFFF, Paint.Align.CENTER);
      }
    }
    private int aboutButtons() { return Zh.isZh() ? 4 : 3; } // the Chinese page adds the fork's repository under the author's
    private void aboutBox(int i) { float t = (Zh.isZh() ? tall / 2 + 4 : tall / 2 + 66) + i * 98; r.set(530, t, 1390, t + 80); }
    private String aboutUrl(int i) { return i == 3 ? FORK : PAGE; }
    private String aboutText(int i) {
      if (i == 0) return updater.label;
      if (i == 1) return say("Tự kiểm tra mỗi ngày: ", "Check once a day: ") + (updater.daily() ? say("Bật", "On") : say("Tắt", "Off"));
      return aboutUrl(i).substring(8);
    }
    private void aboutPress(int i) { feel.play(Feel.PRESS); aboutSel = i; if (i == 0) updater.press(); else if (i == 1) updater.daily(!updater.daily()); else openPage(aboutUrl(i)); changed(); }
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
      text(c, noteTitle, x + 122, 176, 32, medium, 0xFFFFFFFF, Paint.Align.LEFT);
      text(c, noteText, x + 122, 216, 26, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.LEFT);
      c.restore();
      if (t < 0.4f || t > stay) postInvalidateOnAnimation(); else postInvalidateDelayed(Math.round((stay - t) * 1000) + 1);
    }

    private void tap(float x, float y) {
      if (screen == LOCK) { unlock(); return; }
      if (about) { for (int i = 0; i < aboutButtons(); i++) { aboutBox(i); if (r.contains(x, y)) { aboutPress(i); return; } } back(); return; }
      if (faces != null) {
        for (int i = 0; i <= faces.length; i++) { faceBox(i); if (r.contains(x, y)) { feel.play(Feel.PRESS); face(i); return; } }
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
        for (int i = 0; i < 6; i++) { menuBox(i); if (r.contains(x, y)) { choose(i); return; } }
        back();
        return;
      }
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
        case KeyEvent.KEYCODE_BUTTON_Y: if (first && menu == null && faces == null && !about && screen == HOME) panel(!panel); return true;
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
      if (about) { int n = dy != 0 ? Math.max(0, Math.min(aboutButtons() - 1, aboutSel + dy)) : aboutSel; if (n != aboutSel) { aboutSel = n; feel.play(Feel.MOVE); changed(); } return; }
      if (faces != null) { int to = faceSel + dx + dy * 4, last = faces.length; if (dy > 0 && to > last && faceSel / 4 < last / 4) to = last; if (to >= 0 && to <= last) faceSel = to; }
      else if (panel) { do panelSel = (int) clamp(panelSel + dy, Quick.ROWS); while (!quick.has(panelSel)); } // the first and the last are always there
      else if (menu != null) menuSel = (int) clamp(menuSel + dy, 6);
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

    @Override protected void onDraw(Canvas c) {
      u = getWidth() / 1920f;
      tall = getHeight() / u;
      boolean moving = false;
      if (!drag && screen == HOME) { if (Math.abs(sel - pos) > 0.002f) { pos += (sel - pos) * 0.26f; moving = true; } else pos = sel; }
      if (!drag && screen == LIBRARY) {
        float want = Math.max(0, Math.min(end(), (libSel / COLS) * GH - GH * 0.35f));
        if (Math.abs(want - scroll) > 0.5f) { scroll += (want - scroll) * 0.24f; moving = true; } else scroll = want;
      }
      if (fade < 1) { fade = Math.min(1, fade + 0.09f); moving = true; }

      c.save();
      c.scale(u, u);
      r.set(0, 0, 1920, tall);
      p.setColor(0xFFFFFFFF);
      if (fade < 1) c.drawBitmap(before, null, r, p);
      p.setAlpha(Math.round(255 * fade));
      c.drawBitmap(back, null, r, p);
      p.setAlpha(255);
      if (screen == LOCK || walls.now == null) c.drawBitmap(screen == LOCK ? dust : waves, null, r, p);
      if (screen == LOCK) drawLock(c); else if (screen == LIBRARY) drawLibrary(c); else drawHome(c);
      if (menu != null) drawMenu(c);
      if (panel) drawPanel(c);
      if (faces != null) drawFaces(c);
      if (about) drawAbout(c);
      if (noteTitle != null && screen != LOCK) drawNotice(c);
      c.restore();
      if (moving) postInvalidateOnAnimation();
    }

    private String clock() { return android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date()); }

    /** The welcome screen: the time and day on top, the logo beating in the middle, everything rising into place at a wake. */
    private void drawLock(Canvas c) {
      float now = (SystemClock.uptimeMillis() - wokeAt) / 1000f;
      float in = ease(now / 0.7f), late = ease((now - 0.25f) / 0.7f);

      String t = clock();
      p.setShader(null); p.setTypeface(thin); p.setTextSize(230); p.setTextAlign(Paint.Align.CENTER); p.setLetterSpacing(-0.03f);
      p.setColor(0xFFFFFFFF);
      p.setShader(new LinearGradient(0, 170, 0, 350, 0xFFFFFFFF, 0xFFE9CFA6, Shader.TileMode.CLAMP));
      p.setAlpha(Math.round(255 * in));
      c.drawText(t, 960, 345 + 26 * (1 - in), p);
      p.setShader(null); p.setLetterSpacing(0.16f); p.setTypeface(medium); p.setTextSize(27);
      String day = new java.text.SimpleDateFormat(say("EEEE  ·  d 'tháng' M", "EEEE  ·  d MMMM"), Zh.isZh() ? Locale.CHINA : vi() ? new Locale("vi") : Locale.ENGLISH).format(new Date()).toUpperCase(Locale.ROOT);
      float half = p.measureText(day) / 2, y = 430 + 26 * (1 - late);
      p.setColor(0xFFF1E4D0); p.setAlpha(Math.round(225 * late));
      c.drawText(day, 960, y, p);
      p.setLetterSpacing(0);
      for (int i = -1; i < 2; i += 2) { // a hairline on each side, fading outwards
        float x0 = 960 + i * (half + 30), x1 = x0 + i * 150 * late;
        p.setShader(new LinearGradient(x0, 0, x1 + i, 0, 0xB3E9CFA6, 0x00E9CFA6, Shader.TileMode.CLAMP));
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
      p.setShader(new RadialGradient(x, y, 190, 0x66FFE9C8, 0x00FFE9C8, Shader.TileMode.CLAMP));
      p.setAlpha(Math.round((90 + 165 * Math.min(1, beat)) * late));
      c.drawCircle(x, y, 190, p);
      p.setShader(null);
      c.save(); c.scale(grow, grow, x, y);
      p.setColor(0xFFFFFFFF); p.setAlpha(Math.round(255 * late));
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); c.drawCircle(x, y, 76, p);
      p.setStyle(Paint.Style.FILL); c.drawCircle(x, y, 57, p);
      r.set(x - 40, y - 31, x + 40, y + 31); // the logo is white: painted dark on the white disc
      p.setColorFilter(new PorterDuffColorFilter(0xFF14151C, PorterDuff.Mode.SRC_IN));
      c.drawBitmap(logo, null, r, p);
      p.setColorFilter(null);
      c.restore();
      p.setAlpha(255);
      text(c, say("Nhấn nút bất kỳ để bắt đầu", "Press any button to start"), x, 890, 30, Typeface.DEFAULT, Math.round(200 * late) << 24 | 0xFFFFFF, Paint.Align.CENTER);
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
      if (a == null) { text(c, say("Tất cả app trên máy. Chọn app nào hiện ở màn chính tại đây.", "Every app on the Portal. Choose here which ones the home screen shows."), LEFT, tall - 304, 30, Typeface.DEFAULT, 0xB3FFFFFF, Paint.Align.LEFT); return; }
      openBox.set(LEFT, tall - 260, LEFT + 330, tall - 188);
      moreBox.set(LEFT + 348, tall - 260, LEFT + 420, tall - 188);
      p.setColor(0x2EFFFFFF);
      c.drawRoundRect(openBox, 36, 36, p); c.drawRoundRect(moreBox, 36, 36, p);
      text(c, say("Mở", "Open"), openBox.centerX(), openBox.centerY() + 10, 29, medium, 0xFFFFFFFF, Paint.Align.CENTER);
      for (int i = -1; i < 2; i++) c.drawCircle(moreBox.centerX() + i * 10, moreBox.centerY(), 3, p);
      if (zone == HUB) { r.set(hubSel == 0 ? openBox : moreBox); ring(c, 36); }
    }

    private void drawTile(Canvas c, int i) {
      float d = i - pos, s = size(d), l = left(d), round = 25;
      if (l > 1920 || l + s < 0) return;
      r.set(l, TOP, l + s, TOP + s);
      if (i < row.size()) {
        picture(c, row.get(i).tile, round);
        if (row.get(i).pin != Long.MAX_VALUE) { // a pin in the corner
          float x = l + s - 22, y = TOP + 20;
          p.setColor(0xB3101425); c.drawCircle(x, y + 3, 15, p);
          p.setColor(0xFFFFFFFF); c.drawCircle(x, y - 1, 6, p); c.drawRect(x - 1.5f, y, x + 1.5f, y + 13, p);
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

    private void drawLibrary(Canvas c) {
      c.save(); c.clipRect(0, 170, 1920, tall);
      for (int i = 0; i < all.size(); i++) {
        App a = all.get(i);
        float x = GX + i % COLS * GW, y = GY + i / COLS * GH - scroll;
        if (y > tall || y + GH < 170) continue;
        r.set(x, y, x + GS, y + GS); picture(c, a.tile, 30);
        if (i == libSel) { r.set(x, y, x + GS, y + GS); ring(c, 30); }
        short_(c, a.name, x + 2, y + GS + 42, 28, i == libSel ? 0xFFFFFFFF : 0xB3FFFFFF, GS - 34, Paint.Align.LEFT);
        if (a.place != HIDDEN) { // a small house: on the home screen
          p.setColor(0xCCFFFFFF); float hx = x + GS - 14, hy = y + GS + 33;
          path.rewind(); path.moveTo(hx - 13, hy); path.lineTo(hx, hy - 12); path.lineTo(hx + 13, hy); path.lineTo(hx + 8, hy); path.lineTo(hx + 8, hy + 11); path.lineTo(hx - 8, hy + 11); path.lineTo(hx - 8, hy); path.close();
          c.drawPath(path, p);
        }
      }
      c.restore();
      text(c, say("‹  Thư viện", "‹  Library"), GX - 4, 92, 46, light, 0xFFFFFFFF, Paint.Align.LEFT);
      text(c, all.size() + say(" app. Giữ vào app hoặc bấm Options để chọn nơi hiện. Hình ngôi nhà: đang hiện ở màn chính.", " apps. Hold an app or press Options to choose where it shows. A house: on the home screen."), GX, 144, 27, Typeface.DEFAULT, 0xA6FFFFFF, Paint.Align.LEFT);
      text(c, clock(), 1838, 74, 37, light, 0xFFFFFFFF, Paint.Align.RIGHT);
    }

    private void drawMenu(Canvas c) {
      p.setColor(0x99000000); c.drawRect(0, 0, 1920, tall, p);
      float half = 6 * 44;
      r.set(620, tall / 2 - half - 70, 1300, tall / 2 + half + 62); p.setColor(0xF21F2230); c.drawRoundRect(r, 28, 28, p);
      short_(c, menu.name, 680, tall / 2 - half + 4, 36, 0xFFFFFFFF, 560, Paint.Align.LEFT);
      String[] t = items();
      for (int i = 0; i < t.length; i++) {
        menuBox(i);
        float y = r.centerY();
        if (i == menuSel) { r.inset(6, 6); p.setColor(0x24FFFFFF); c.drawRoundRect(r, 16, 16, p); ring(c, 16); }
        text(c, t[i], 680, y + 11, 31, Typeface.DEFAULT, 0xFFFFFFFF, Paint.Align.LEFT);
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
    /** The welcome screen's warm lights along the bottom. */
    private Bitmap dust() {
      Bitmap b = Bitmap.createBitmap(960, 540, Bitmap.Config.ARGB_8888); // soft lights: half size is enough
      Canvas c = new Canvas(b);
      c.scale(0.5f, 0.5f);
      Paint q = new Paint();
      q.setShader(new LinearGradient(0, 0, 620, 700, 0x5CE8D2C0, 0, Shader.TileMode.CLAMP));
      c.drawPaint(q);
      specks(c, new Random(11), 60, 3, 0, 1080, 170);
      Random g = new Random(3);
      q = new Paint(Paint.ANTI_ALIAS_FLAG);
      for (int i = 0; i < 90; i++) {
        float x = g.nextFloat() * 1920, y = 1080 - (float) Math.abs(g.nextGaussian()) * 170 - 20, s = 3 + g.nextFloat() * g.nextFloat() * 17;
        int col = Color.HSVToColor(40 + g.nextInt(150), new float[] {28 + g.nextFloat() * 14, 0.45f, 1});
        q.setShader(new RadialGradient(x, y, s, new int[] {col, col, col & 0xFFFFFF}, new float[] {0, 0.6f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, s, q);
      }
      return b;
    }
    private void specks(Canvas c, Random g, int n, float big, float from, float to, int most) {
      Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(0xFFFFFFFF);
      for (int i = 0; i < n; i++) { q.setAlpha(20 + g.nextInt(most)); c.drawCircle(g.nextFloat() * 1920, from + g.nextFloat() * (to - from), 0.8f + g.nextFloat() * big, q); }
    }
  }
}
