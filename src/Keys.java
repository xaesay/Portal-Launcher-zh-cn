package com.kyozx.portalhome;

// Modified by 秀一同学 on 2027-01-01 for the Simplified Chinese fork of Portal Launcher.
// Fork: https://github.com/xaesay/Portal-Launcher-zh-cn (GPL-3.0, see LICENSE).

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.*;
import android.inputmethodservice.InputMethodService;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import java.util.*;

/** The console's keyboard for the Portal: every key by the controller, by its own button where it has one, or by touch. */
public final class Keys extends InputMethodService {
  private static final int ABC = 0, SIGNS = 1, ACCENTS = 2, FACES = 3;
  private static final int EN = 0, ZH = 1, VI = 2; // letters typed as they are, as Chinese pinyin, or the Vietnamese Telex way
  private static final String[][] PAGES = {
      {"1234567890@", "qwertyuiop#", "asdfghjkl'/", "zxcvbnm,.?!"},
      {"1234567890@", "!?#$%&*()-_", "+=/\\|<>[]{}", "~`^\"':;,.€£"},
      {"àáâãäåæāăąç", "èéêëēęìíîïī", "ñòóôõöøœōơđ", "ùúûüūưýÿßżź"}};
  private static final String[] EMOJI = ("😀 😂 🤣 😊 😍 😘 😎 🤔 😅 😭 😡 🥰 😜 🤩 😴 😱 😢 😤 🙄 😏 🥲 🤯 👍 👎 👏 🙏 💪 👌 ✌️ 🤝 👋 🫶 ❤️ 💔 🔥 ✨ 🎉 🎮 🏆 ⚡ 💯 💀 👀 ✅").split(" ");
  private static final float W = 869, H = 436; // the console's own measures at 1080 lines
  private static final float[] SIZES = {1.15f, 1.35f, 1.5f}; // knob: how much larger here; the big ones are for fingers
  private static final long AGAIN_FIRST = 380, AGAIN = 85;

  private static final class Key {
    final RectF r; final String id, hint;
    Key(float l, float t, float rr, float b, String id, String hint) { r = new RectF(l, t, rr, b); this.id = id; this.hint = hint; }
    boolean letter() { return id.startsWith("="); }
  }

  private final Handler hand = new Handler(Looper.getMainLooper());
  private final Set<Integer> eaten = new HashSet<>();
  private final StringBuilder raw = new StringBuilder(); // the letters of the word being typed (Telex) or of the pinyin being chosen
  private List<String> cands = Collections.emptyList(); // pinyin candidates for raw, the chosen one at candAt
  private int candUse, candAt, candStart; // letters of raw a candidate takes; chosen one; first one in the row
  private List<RectF> candBoxes = new ArrayList<>(); // where each shown candidate sits, for the finger
  private List<List<Key>> rows = new ArrayList<>();
  private Board board; private Feel feel; private SharedPreferences kept;
  private int page, shift, row = 2, col = 5, menuAt; // shift: 0 off, 1 the next letter, 2 all
  private float anchor = -1, px = W / 2, py = H / 2;
  private int mode = EN;
  private boolean many, plain, menu, both, tilt;
  private int selStart, selEnd, action;
  private int hatX, hatY; private Runnable again;
  private SensorManager tiltSensors; private long tiltTime;

  @Override public void onCreate() {
    super.onCreate();
    Words.load(this);
    kept = getSharedPreferences("keys", 0);
    flip = kept.getInt("flip", 0); size = Math.min(kept.getInt("size", 0), SIZES.length - 1);
    String saved = kept.getString("ime", null);
    if (saved != null) mode = saved.equals("zh") ? ZH : saved.equals("vi") ? VI : EN;
    else if (kept.contains("telex")) mode = kept.getBoolean("telex", false) ? VI : EN; // the older preference
    else { String lang = Locale.getDefault().getLanguage(); mode = "vi".equals(lang) ? VI : "zh".equals(lang) ? ZH : EN; }
    if (mode == ZH) Pinyin.preload(this);
    feel = new Feel(this);
  }
  @Override public void onDestroy() { still(); feel.close(); super.onDestroy(); }
  /** The languages the keyboard offers in Android's own list (res/xml/keys.xml subtypes). */
  private static int langMode(String lang) {
    if (lang == null) return -1;
    lang = lang.toLowerCase(Locale.ROOT);
    return lang.startsWith("zh") ? ZH : lang.startsWith("vi") ? VI : lang.startsWith("en") ? EN : -1;
  }
  private static String subLang(InputMethodSubtype s) {
    String tag = s.getLanguageTag();
    return tag != null && !tag.isEmpty() ? tag : s.getLocale();
  }
  /** A language picked in Android's keyboard list is the player's choice too: take it as the typing mode. */
  private void useSubtype(InputMethodSubtype s) {
    if (s == null) return;
    int m = langMode(subLang(s));
    if (m < 0 || m == mode) return;
    end(); mode = m; remember(); if (mode == ZH && !plain) Pinyin.preload(this);
    if (board != null) board.invalidate();
  }
  @Override public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype subtype) { super.onCurrentInputMethodSubtypeChanged(subtype); useSubtype(subtype); }
  private void remember() { kept.edit().putString("ime", mode == ZH ? "zh" : mode == VI ? "vi" : "en").apply(); }
  /** Tell Android which of the IME's languages is in use, so its keyboard list ticks the right one. */
  private void tellSubtype() {
    try {
      for (InputMethodInfo i : ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).getInputMethodList()) {
        if (!i.getPackageName().equals(getPackageName()) || !i.getServiceName().equals(Keys.class.getName())) continue;
        for (int n = 0; n < i.getSubtypeCount(); n++) if (langMode(subLang(i.getSubtypeAt(n))) == mode) { switchInputMethod(i.getId(), i.getSubtypeAt(n)); return; }
      }
    } catch (Throwable ignored) {}
  }
  @Override public boolean onEvaluateFullscreenMode() { return false; }
  @Override public boolean onEvaluateInputViewShown() { super.onEvaluateInputViewShown(); return true; } // a controller is no keyboard to type on
  @Override public View onCreateInputView() { return board = new Board(this); }

  @Override public void onStartInputView(EditorInfo e, boolean restarting) {
    InputMethodSubtype sub = ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).getCurrentInputMethodSubtype();
    if (sub == null) tellSubtype(); else useSubtype(sub); // first run: publish the language the keyboard already uses
    int kind = e.inputType & InputType.TYPE_MASK_CLASS, var = e.inputType & InputType.TYPE_MASK_VARIATION;
    boolean text = kind == InputType.TYPE_CLASS_TEXT;
    boolean secret = text && (var == InputType.TYPE_TEXT_VARIATION_PASSWORD || var == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD || var == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
        || kind == InputType.TYPE_CLASS_NUMBER && var == InputType.TYPE_NUMBER_VARIATION_PASSWORD;
    plain = !text || secret || var == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS || var == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS || var == InputType.TYPE_TEXT_VARIATION_URI;
    many = text && (e.inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
    action = e.imeOptions & EditorInfo.IME_MASK_ACTION; // the Enter key is its own here, so R2 is always what the box is for
    selStart = e.initialSelStart; selEnd = e.initialSelEnd;
    Words.load(this);
    clearCands(); raw.setLength(0); menu = false; if (!restarting || shift == 1) shift = 0;
    if (mode == ZH && !plain) Pinyin.preload(this);
    if (!restarting) { eaten.clear(); both = false; page = ABC; row = kind == InputType.TYPE_CLASS_NUMBER || kind == InputType.TYPE_CLASS_PHONE ? 0 : 2; col = 5; anchor = -1; }
    lay(); sentence();
  }
  @Override public void onFinishInputView(boolean done) { super.onFinishInputView(done); raw.setLength(0); clearCands(); repeat(null); hatX = hatY = 0; still(); }
  @Override public void onUpdateSelection(int os, int oe, int s, int e, int cs, int ce) {
    super.onUpdateSelection(os, oe, s, e, cs, ce);
    selStart = s; selEnd = e;
    if (raw.length() > 0 && (cs < 0 ? raw.length() > 1 : s != ce || e != ce)) { InputConnection ic = getCurrentInputConnection(); raw.setLength(0); clearCands(); if (ic != null) ic.finishComposingText(); } // the cursor went elsewhere; at the first letter it is only late news of the space before
    if (shift < 2 && raw.length() == 0) sentence();
  }
  /** With gestures Android draws a row of its own under a keyboard (close, switch); Circle and the menu do both, so it goes.
   *  The three navigation buttons are the system's and no keyboard can take them away. */
  @Override public void onWindowShown() {
    super.onWindowShown();
    if (board != null) board.post(() -> board.alone(strip(getWindow().getWindow().getDecorView())));
  }
  private static boolean strip(View v) {
    if (v.getClass().getSimpleName().equals("NavigationBarFrame")) { v.setAlpha(0); v.setVisibility(View.GONE); return true; }
    boolean any = false;
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) any |= strip(((ViewGroup) v).getChildAt(i));
    return any;
  }
  @Override public void onComputeInsets(Insets o) {
    super.onComputeInsets(o);
    if (board == null) return;
    int[] at = new int[2]; board.getLocationInWindow(at);
    Rect b = board.box(); b.offset(at[0], at[1]);
    o.contentTopInsets = o.visibleTopInsets = b.top;
    o.touchableInsets = Insets.TOUCHABLE_INSETS_REGION; o.touchableRegion.set(b);
  }

  // ---- the keys on the screen

  private void lay() {
    rows = new ArrayList<>();
    if (page == FACES) for (int y = 0; y < 4; y++) { List<Key> l = new ArrayList<>(); for (int x = 0; x < 11; x++) l.add(cell(x, y, EMOJI[y * 11 + x])); rows.add(l); }
    else for (int y = 0; y < 4; y++) { List<Key> l = new ArrayList<>(); for (int x = 0; x < 11; x++) l.add(cell(x, y, "" + PAGES[page][y].charAt(x))); rows.add(l); }
    float a = 325, b = 380;
    List<Key> l = new ArrayList<>();
    if (many) { l.add(new Key(0, a, 117, b, "faces", "L3")); l.add(new Key(117, a, 233, b, "shift", "L2")); } else l.add(new Key(0, a, 233, b, "shift", "L2"));
    l.add(new Key(233, a, 348, b, "abc", "")); l.add(new Key(348, a, 464, b, "signs", "")); l.add(new Key(464, a, 579, b, "accents", "R3"));
    if (many) { l.add(new Key(579, a, 637, b, "enter", "")); l.add(new Key(637, a, 755, b, "space", "△")); l.add(new Key(755, a, W, b, "erase", "□")); }
    else { l.add(new Key(579, a, 725, b, "space", "△")); l.add(new Key(725, a, W, b, "erase", "□")); }
    rows.add(l);
    l = new ArrayList<>(); a = 380; b = H;
    l.add(new Key(0, a, 58, b, "left", "L1")); l.add(new Key(58, a, 117, b, "right", "R1")); l.add(new Key(117, a, 174, b, "up", "")); l.add(new Key(174, a, 233, b, "down", ""));
    if (many && voice() != null) { l.add(new Key(233, a, 348, b, "menu", "≡")); l.add(new Key(348, a, 464, b, "tilt", "L3+R3")); l.add(new Key(464, a, 579, b, "voice", "")); }
    else { l.add(new Key(233, a, 406, b, "menu", "≡")); l.add(new Key(406, a, 579, b, "tilt", "L3+R3")); }
    l.add(new Key(579, a, W, b, "done", "R2"));
    rows.add(l);
    col = Math.min(col, rows.get(row).size() - 1);
    if (board != null) board.invalidate();
  }
  private static Key cell(int x, int y, String s) { float l = 24.5f + x * 74.6f, t = 63 + y * 64; return new Key(l + 5, t, l + 69, t + 64, "=" + s, ""); }
  private Key now() { return rows.get(row).get(col); }

  private String show(Key k) {
    String s = k.id.substring(1);
    if (shift == 0 || page == FACES) return s;
    if (page == ABC) { int i = "',.".indexOf(s); if (i >= 0) return "" + "\"-_".charAt(i); }
    return s.equals("ß") ? "ß" : s.toUpperCase();
  }

  private void move(int dx, int dy) {
    if (menu) { if (dy != 0) { menuAt = Math.floorMod(menuAt + dy, lines().length); feel.play(Feel.MOVE); board.invalidate(); } return; }
    if (dx != 0) { col = Math.floorMod(col + dx, rows.get(row).size()); anchor = -1; }
    else {
      if (anchor < 0) anchor = now().r.centerX();
      row = Math.floorMod(row + dy, rows.size());
      col = near(rows.get(row), anchor);
    }
    px = now().r.centerX(); py = now().r.centerY();
    feel.play(Feel.MOVE); board.invalidate();
  }
  private static int near(List<Key> l, float x) {
    int best = 0; float d = Float.MAX_VALUE;
    for (int i = 0; i < l.size(); i++) { RectF r = l.get(i).r; float n = x >= r.left && x <= r.right ? 0 : Math.min(Math.abs(x - r.left), Math.abs(x - r.right)); if (n < d) { d = n; best = i; } }
    return best;
  }

  // ---- what they do

  private void press(String id) {
    holdUntil = SystemClock.uptimeMillis() + 130; // the push of the thumb is no turn
    if (id.startsWith("=")) { feel.play(Feel.PRESS); type(id.substring(1)); return; }
    switch (id) {
      case "faces": feel.play(Feel.TAB); page = page == FACES ? ABC : FACES; lay(); break;
      case "abc": feel.play(Feel.TAB); page = ABC; lay(); break;
      case "signs": feel.play(Feel.TAB); page = SIGNS; lay(); break;
      case "accents": feel.play(Feel.TAB); page = ACCENTS; lay(); break;
      case "shift": feel.play(Feel.TAB); shift = (shift + 1) % 3; board.invalidate(); break;
      case "space": feel.play(Feel.PRESS); if (zhTyping() && raw.length() > 0) { if (cands.isEmpty()) { end(); put(" "); } else commitCand(candAt); } else put(" "); break;
      case "enter": feel.play(Feel.PRESS); if (zhTyping() && raw.length() > 0) { if (cands.isEmpty()) { end(); put("\n"); } else commitCand(candAt); } else put("\n"); break;
      case "erase": feel.play(Feel.BACK); erase(); break;
      case "left": step(-1); break;
      case "right": step(1); break;
      case "up": line(-1); break;
      case "down": line(1); break;
      case "menu": feel.play(Feel.OPEN); menu = !menu; menuAt = 0; board.invalidate(); break;
      case "tilt": feel.play(Feel.TAB); if (tilt) still(); else tilt(); board.invalidate(); break;
      case "voice": { String v = voice(); end(); if (v != null) switchInputMethod(v); break; }
      case "done": feel.play(Feel.PRESS); done(); break;
    }
  }

  private boolean zhTyping() { return mode == ZH && !plain && page != FACES; }
  private void clearCands() { cands = Collections.emptyList(); candUse = 0; candAt = 0; candStart = 0; candBoxes = new ArrayList<>(); }
  /** Looks up the candidates for the pinyin typed so far; the first is chosen. */
  private void seek() {
    if (raw.length() == 0) { clearCands(); return; }
    Pinyin.load(this);
    Pinyin.Match m = Pinyin.match(raw.toString());
    if (m == null) { clearCands(); candUse = raw.length(); }
    else { cands = Arrays.asList(m.cands); candUse = m.consume; candAt = 0; candStart = 0; }
  }
  /** Puts the chosen candidate in the text; pinyin left after the letters it took stays to be chosen next. */
  private void commitCand(int i) {
    InputConnection ic = getCurrentInputConnection(); if (ic == null) return;
    if (i < 0 || i >= cands.size()) { end(); return; }
    String pick = cands.get(i), rest = raw.substring(Math.min(candUse, raw.length()));
    ic.commitText(pick, 1);
    raw.setLength(0);
    if (rest.isEmpty()) clearCands();
    else { raw.append(rest); ic.setComposingText(rest, 1); seek(); }
    if (board != null) board.invalidate();
  }
  private void moveCand(int by) {
    if (cands.isEmpty()) return;
    int to = Math.max(0, Math.min(cands.size() - 1, candAt + by));
    feel.play(to == candAt ? Feel.END : Feel.MOVE);
    candAt = to;
    if (board != null) board.invalidate();
  }

  private void type(String s) {
    InputConnection ic = getCurrentInputConnection(); if (ic == null) return;
    if (zhTyping()) {
      char c = s.length() == 1 ? Character.toLowerCase(s.charAt(0)) : 0;
      if (raw.length() > 0 && c >= '1' && c <= '9') { // the numbers pick from the row: 1 is the first shown
        int i = candStart + (c - '1');
        if (i < cands.size()) { feel.play(Feel.PRESS); commitCand(i); }
        return;
      }
      if (c >= 'a' && c <= 'z') {
        if (shift != 0) { shift = 0; }
        raw.append(c); seek(); ic.setComposingText(raw.toString(), 1); board.invalidate(); return;
      }
      if (raw.length() > 0) commitCand(candAt); // a sign or a symbol: the chosen word goes in first
      if (c == 0) { if (shift > 0) s = show(new Key(0, 0, 0, 0, "=" + s, "")); if (shift == 1) shift = 0; }
      put(s); board.invalidate(); return;
    }
    if (shift > 0) s = show(new Key(0, 0, 0, 0, "=" + s, ""));
    if (shift == 1) shift = 0;
    if (mode == VI && !plain && page != FACES && s.length() == 1 && Character.isLetter(s.charAt(0))) { raw.append(s); ic.setComposingText(Telex.word(raw.toString()), 1); }
    else put(s);
    board.invalidate();
  }
  private void put(String s) { InputConnection ic = getCurrentInputConnection(); if (ic == null) return; end(); ic.commitText(s, 1); }
  private void end() { InputConnection ic = getCurrentInputConnection(); if (raw.length() == 0) return; raw.setLength(0); clearCands(); if (ic != null) ic.finishComposingText(); }

  private void erase() {
    InputConnection ic = getCurrentInputConnection(); if (ic == null) return;
    if (raw.length() > 0) {
      if (mode == ZH) {
        raw.setLength(raw.length() - 1);
        if (raw.length() == 0) { ic.setComposingText("", 1); ic.finishComposingText(); clearCands(); }
        else { ic.setComposingText(raw.toString(), 1); seek(); }
        board.invalidate(); return;
      }
      // One letter less of what is seen. ponytail: a mark typed after the last letter goes with it, take marks apart if players mind.
      int want = Telex.word(raw.toString()).length() - 1;
      do raw.setLength(raw.length() - 1); while (raw.length() > 0 && Telex.word(raw.toString()).length() > want);
      ic.setComposingText(raw.length() == 0 ? "" : Telex.word(raw.toString()), 1);
      return;
    }
    if (selStart != selEnd) ic.commitText("", 1);
    else if (selStart == 0) feel.play(Feel.END);
    else { CharSequence b = ic.getTextBeforeCursor(16, 0); if (b == null || b.length() == 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL); else ic.deleteSurroundingText(b.length() - before(b), 0); }
  }
  /** Where the last whole sign begins: an emoji is several characters. */
  private static int before(CharSequence s) { java.text.BreakIterator i = java.text.BreakIterator.getCharacterInstance(); i.setText(s.toString()); i.last(); int p = i.previous(); return p < 0 ? 0 : p; }

  private void step(int way) {
    InputConnection ic = getCurrentInputConnection(); if (ic == null) return;
    end();
    CharSequence s = way < 0 ? ic.getTextBeforeCursor(16, 0) : ic.getTextAfterCursor(16, 0);
    if (s == null || s.length() == 0) { feel.play(Feel.END); return; } // never a key at the edge: it would leave the text box
    int n;
    if (way < 0) n = s.length() - before(s); else { java.text.BreakIterator i = java.text.BreakIterator.getCharacterInstance(); i.setText(s.toString()); n = i.following(0); }
    int to = (way < 0 ? selStart - n : selEnd + n);
    ic.setSelection(to, to); selStart = selEnd = to; feel.play(Feel.MOVE);
  }
  private void line(int way) {
    InputConnection ic = getCurrentInputConnection(); if (ic == null) return;
    end();
    CharSequence s = way < 0 ? ic.getTextBeforeCursor(1, 0) : ic.getTextAfterCursor(1, 0);
    if (s == null || s.length() == 0) { feel.play(Feel.END); return; }
    if (many) { sendDownUpKeyEvents(way < 0 ? KeyEvent.KEYCODE_DPAD_UP : KeyEvent.KEYCODE_DPAD_DOWN); feel.play(Feel.MOVE); return; }
    CharSequence all = way < 0 ? "" : ic.getTextAfterCursor(4000, 0);
    int to = way < 0 ? 0 : selEnd + (all == null ? 0 : all.length()); ic.setSelection(to, to); selStart = selEnd = to; feel.play(Feel.MOVE);
  }
  private void done() {
    if (zhTyping() && raw.length() > 0) { if (!cands.isEmpty()) { commitCand(candAt); return; } end(); } // first the chosen word, then the action again
    InputConnection ic = getCurrentInputConnection(); end();
    if (ic != null && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) ic.performEditorAction(action);
    else if (ic != null && !many) sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    if (action != EditorInfo.IME_ACTION_NEXT && action != EditorInfo.IME_ACTION_SEND) requestHideSelf(0);
  }
  private String doneName() {
    switch (action) {
      case EditorInfo.IME_ACTION_SEND: return say("Gửi", "Send");
      case EditorInfo.IME_ACTION_SEARCH: return say("Tìm", "Search");
      case EditorInfo.IME_ACTION_GO: return say("Đi", "Go");
      case EditorInfo.IME_ACTION_NEXT: return say("Tiếp", "Next");
      default: return say("Xong", "Done");
    }
  }
  private void sentence() {
    InputConnection ic = getCurrentInputConnection(); EditorInfo e = getCurrentInputEditorInfo();
    if (ic == null || e == null || shift == 2) return;
    int to = !plain && ic.getCursorCapsMode(e.inputType) != 0 ? 1 : 0;
    if (to != shift) { shift = to; if (board != null) board.invalidate(); }
  }
  private String voice() {
    InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
    for (InputMethodInfo i : m.getEnabledInputMethodList()) for (int n = 0; n < i.getSubtypeCount(); n++) if ("voice".equals(i.getSubtypeAt(n).getMode())) return i.getId();
    return null;
  }

  private String modeName() { return mode == ZH ? "中文拼音" : mode == VI ? "Tiếng Việt (Telex)" : Words.other() ? "ABC" : "English"; }
  private String[] lines() {
    return new String[] {say("Ngôn ngữ gõ: ", "Typing: ") + modeName(),
        say("Cỡ bàn phím: ", "Size: ") + (size == 0 ? say("thường", "normal") : size == 1 ? say("to", "large") : say("rất to", "largest")), say("Tiếng phím: ", "Key sounds: ") + on(feel.sound), say("Rung nhẹ: ", "Vibration: ") + on(feel.touch),
        say("Chiều nghiêng: ", "Tilt: ") + (flip == 0 ? say("thường", "normal") : flip == 1 ? say("đảo ngang", "left/right swapped") : flip == 2 ? say("đảo dọc", "up/down swapped") : say("đảo cả hai", "both swapped")),
        say("Dùng bàn phím khác", "Use another keyboard"), say("Đóng bàn phím", "Close the keyboard")};
  }
  private void choose() {
    feel.play(Feel.PRESS);
    switch (menuAt) {
      case 0: end(); mode = (mode + 1) % 3; remember(); tellSubtype(); if (mode == ZH && !plain) Pinyin.preload(this); break; // English, then pinyin, then Telex
      case 1: size = (size + 1) % SIZES.length; kept.edit().putInt("size", size).apply(); board.requestLayout(); break;
      case 2: feel.set(!feel.sound, feel.touch); break;
      case 3: feel.set(feel.sound, !feel.touch); break;
      case 4: flip = (flip + 1) % 4; kept.edit().putInt("flip", flip).apply(); break;
      case 5: menu = false; hand.postDelayed(() -> ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(), 250); board.invalidate(); break; // after the touch is handed back: opening it inside the touch made Android drop focus mid-gesture and report "system not responding"
      default: menu = false; requestHideSelf(0);
    }
    board.invalidate();
  }
  private static String on(boolean b) { return b ? say("bật", "on") : say("tắt", "off"); }
  private static String say(String vi, String en) { return Words.say(vi, en); }

  // ---- the controller

  @Override public boolean onKeyDown(int k, KeyEvent e) {
    if (!isInputViewShown() || board == null) return super.onKeyDown(k, e);
    boolean first = e.getRepeatCount() == 0;
    if (!first && (k == KeyEvent.KEYCODE_BUTTON_B || k == KeyEvent.KEYCODE_BACK) && eaten.contains(k)) return true;
    switch (k) {
      case KeyEvent.KEYCODE_DPAD_LEFT: move(-1, 0); break;
      case KeyEvent.KEYCODE_DPAD_RIGHT: move(1, 0); break;
      case KeyEvent.KEYCODE_DPAD_UP: move(0, -1); break;
      case KeyEvent.KEYCODE_DPAD_DOWN: move(0, 1); break;
      case KeyEvent.KEYCODE_BUTTON_A: case KeyEvent.KEYCODE_DPAD_CENTER:
        if (menu) { if (first) choose(); } else { String id = now().id; if (first || id.equals("erase") || id.equals("left") || id.equals("right")) press(id); } break;
      case KeyEvent.KEYCODE_BUTTON_B: if (menu) { menu = false; feel.play(Feel.BACK); board.invalidate(); } else { feel.play(Feel.BACK); end(); requestHideSelf(0); } break;
      case KeyEvent.KEYCODE_BUTTON_X: if (!menu) press("erase"); break;
      case KeyEvent.KEYCODE_BUTTON_Y: if (!menu) press("space"); break;
      case KeyEvent.KEYCODE_BUTTON_L1: if (!menu) { if (zhTyping() && raw.length() > 0 && !cands.isEmpty()) moveCand(-1); else press("left"); } break;
      case KeyEvent.KEYCODE_BUTTON_R1: if (!menu) { if (zhTyping() && raw.length() > 0 && !cands.isEmpty()) moveCand(1); else press("right"); } break;
      case KeyEvent.KEYCODE_BUTTON_L2: if (first && !menu) press("shift"); break;
      case KeyEvent.KEYCODE_BUTTON_R2: if (first && !menu) press("done"); break;
      case KeyEvent.KEYCODE_BUTTON_START: if (first) press("menu"); break;
      case KeyEvent.KEYCODE_BUTTON_THUMBL: case KeyEvent.KEYCODE_BUTTON_THUMBR: // acts when let go, for the two together mean something else
        if (first && eaten.contains(k == KeyEvent.KEYCODE_BUTTON_THUMBL ? KeyEvent.KEYCODE_BUTTON_THUMBR : KeyEvent.KEYCODE_BUTTON_THUMBL)) { both = true; press("tilt"); } break;
      default: return super.onKeyDown(k, e);
    }
    eaten.add(k); return true;
  }
  @Override public boolean onKeyUp(int k, KeyEvent e) {
    if (!eaten.remove(k)) return super.onKeyUp(k, e);
    if (k == KeyEvent.KEYCODE_BUTTON_THUMBL || k == KeyEvent.KEYCODE_BUTTON_THUMBR) {
      if (!both && !menu && isInputViewShown()) { if (k == KeyEvent.KEYCODE_BUTTON_THUMBR) press(page == ABC ? "signs" : page == SIGNS ? "accents" : "abc"); else if (many) press("faces"); }
      if (!eaten.contains(KeyEvent.KEYCODE_BUTTON_THUMBL) && !eaten.contains(KeyEvent.KEYCODE_BUTTON_THUMBR)) both = false;
    }
    return true;
  }
  /** The direction buttons of this controller come as an axis, like the left stick. */
  @Override public boolean onGenericMotionEvent(MotionEvent e) {
    if (!isInputViewShown() || !e.isFromSource(InputDevice.SOURCE_JOYSTICK) || e.getAction() != MotionEvent.ACTION_MOVE) return super.onGenericMotionEvent(e);
    float x = e.getAxisValue(MotionEvent.AXIS_HAT_X), y = e.getAxisValue(MotionEvent.AXIS_HAT_Y);
    if (x == 0 && y == 0) { x = e.getAxisValue(MotionEvent.AXIS_X); y = e.getAxisValue(MotionEvent.AXIS_Y); if (Math.abs(x) > Math.abs(y)) y = 0; else x = 0; }
    float need = hatX != 0 || hatY != 0 ? .35f : .55f;
    int dx = x > need ? 1 : x < -need ? -1 : 0, dy = y > need ? 1 : y < -need ? -1 : 0;
    if (dx == hatX && dy == hatY) return true;
    hatX = dx; hatY = dy; repeat(null);
    if (dx != 0 || dy != 0) { move(dx, dy); repeat(() -> move(hatX, hatY)); }
    return true;
  }
  private void repeat(Runnable what) {
    if (again != null) hand.removeCallbacks(again);
    again = null; if (what == null) return;
    again = new Runnable() { @Override public void run() { what.run(); hand.postDelayed(this, AGAIN); } };
    hand.postDelayed(again, AGAIN_FIRST);
  }

  // ---- pointing by turning the Portal

  private final Aim aim = new Aim(); private long holdUntil;
  private int size; private int flip; // which ways go the other way: 1 across, 2 up and down
  private final SensorEventListener turned = new SensorEventListener() {
    @Override public void onSensorChanged(SensorEvent e) {
      if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) { aim.gravity(e.values[0], e.values[1], e.values[2]); return; }
      float dt = tiltTime == 0 ? 0 : (e.timestamp - tiltTime) / 1e9f; tiltTime = e.timestamp;
      if (dt <= 0 || dt > .2f) return;
      aim.turn(e.values[0], e.values[1], e.values[2], dt);
      if (menu || SystemClock.uptimeMillis() < holdUntil) return;
      px = Math.max(0, Math.min(W, px + aim.dx * ((flip & 1) == 0 ? -1 : 1))); py = Math.max(64, Math.min(H - 1, py + aim.dy * ((flip & 2) == 0 ? -1 : 1)));
      RectF in = now().r;
      if (px < in.left - 12 || px > in.right + 12 || py < in.top - 8 || py > in.bottom + 8) // a key is left only for good, so none flickers at its edge
        for (int y = 0; y < rows.size(); y++) for (int x = 0; x < rows.get(y).size(); x++) {
          RectF r = rows.get(y).get(x).r;
          if (px >= r.left - 6 && px < r.right + 6 && py >= r.top && py < r.bottom && (y != row || x != col)) { row = y; col = x; anchor = -1; feel.play(Feel.MOVE); }
        }
      board.invalidate();
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}
  };
  private void tilt() {
    if (Build.VERSION.SDK_INT < 31) return;
    for (int id : InputDevice.getDeviceIds()) {
      InputDevice d = InputDevice.getDevice(id); if (d == null) continue;
      Sensor g = d.getSensorManager().getDefaultSensor(Sensor.TYPE_GYROSCOPE); if (g == null) continue;
      tiltSensors = d.getSensorManager(); tiltTime = 0; aim.start(); tilt = tiltSensors.registerListener(turned, g, 8000);
      Sensor down = tiltSensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); if (down != null) tiltSensors.registerListener(turned, down, 20000); else aim.gravity(0, 1, 0);
      if (tilt) { px = W / 2; py = 193; row = 2; col = near(rows.get(2), px); anchor = -1; return; } // always from the middle of the letters
    }
    feel.play(Feel.END);
  }
  private void still() { if (tiltSensors != null) tiltSensors.unregisterListener(turned); if (tilt) android.util.Log.i("Keys", "at rest " + java.util.Arrays.toString(aim.rest) + " up " + java.util.Arrays.toString(aim.up)); tiltSensors = null; tilt = false; }

  // ---- drawing

  private final class Board extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private int foot;

    Board(Context c) { super(c); setOnApplyWindowInsetsListener((v, i) -> { int f = i.getInsets(WindowInsets.Type.navigationBars()).bottom; if (f != foot) { foot = f; requestLayout(); } return i; }); }
    private boolean alone; // no row of Android's below: only the thin line of the gestures needs room
    void alone(boolean b) { if (b != alone) { alone = b; requestLayout(); invalidate(); } }
    private int foot() { return alone ? Math.min(foot, Math.round(20 * getResources().getDisplayMetrics().density)) : foot; }
    private float scale() { return SIZES[size] * Math.min(getResources().getDisplayMetrics().widthPixels / 1920f, getResources().getDisplayMetrics().heightPixels / 1000f); }
    Rect box() { float s = scale(); int l = Math.round((getWidth() - W * s) / 2), t = getHeight() - foot() - Math.round(H * s); return new Rect(l, t, l + Math.round(W * s), getHeight() - foot()); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(H * scale()) + foot()); }

    @Override protected void onDraw(Canvas c) {
      Rect b = box(); c.translate(b.left, b.top); c.scale(scale(), scale());
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xFFFFFFFF); p.setShader(new LinearGradient(0, 0, W, H, 0xFF1B1C21, 0xFF0D0E14, Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, p); p.setShader(null);
      fill(c, 0, 0, W, 61, 0xFF202127);
      fill(c, 0, 325, W, H, 0xFF26272D);
      fill(c, 233, 325, 579, 380, 0xFF33343B);
      text(c, mode == ZH && !plain ? "拼音" : mode == VI && !plain ? "Tiếng Việt" : Words.other() ? "ABC" : "English", W - 20, 40, 22, light, 0x80FFFFFF, Paint.Align.RIGHT);
      if (mode == ZH && !plain) drawCands(c);
      p.setColor(0xFF14151A); p.setStrokeWidth(1.5f); c.drawLine(0, 380, W, 380, p);
      for (int y = 0; y < rows.size(); y++) for (int x = 0; x < rows.get(y).size(); x++) {
        Key k = rows.get(y).get(x); boolean on = y == row && x == col && !menu;
        if (!k.letter() && x > 0 && !k.id.equals("signs") && !k.id.equals("accents")) { p.setColor(0xFF14151A); c.drawLine(k.r.left, k.r.top, k.r.left, k.r.bottom, p); }
        if (on) focus(c, k);
        if (k.letter()) text(c, show(k), k.r.centerX(), k.r.centerY() + 11, page == FACES ? 34 : on ? 34 : 31, on ? medium : light, 0xFFF2F2F5, Paint.Align.CENTER);
        else sign(c, k, on);
        if (!k.hint.isEmpty()) hint(c, k);
      }
      if (tilt) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f); p.setColor(0xE6FFFFFF); c.drawCircle(px, py, 29, p); p.setStyle(Paint.Style.FILL); }
      if (menu) {
        String[] l = lines(); float t = 325 - l.length * 45 - 8;
        p.setColor(0xFF2B2C33); c.drawRoundRect(120, t - 8, 640, 325, 8, 8, p);
        for (int i = 0; i < l.length; i++) {
          if (i == menuAt) { p.setColor(0xFF4A4C58); c.drawRoundRect(128, t + i * 45, 632, t + i * 45 + 43, 5, 5, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setColor(0xCCFFFFFF); c.drawRoundRect(128, t + i * 45, 632, t + i * 45 + 43, 5, 5, p); p.setStyle(Paint.Style.FILL); }
          text(c, l[i], 150, t + i * 45 + 31, 25, Typeface.DEFAULT, 0xFFF2F2F5, Paint.Align.LEFT);
        }
      }
    }
    private void focus(Canvas c, Key k) {
      RectF r = k.r; p.setColor(0xFFFFFFFF); p.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, 0xFF5A5C6A, 0xFF3A3B46, Shader.TileMode.CLAMP)); c.drawRoundRect(r, 4, 4, p); p.setShader(null);
      p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f); p.setColor(0xE6D8DAE6); c.drawRoundRect(r.left + 1, r.top + 1, r.right - 1, r.bottom - 1, 4, 4, p); p.setStyle(Paint.Style.FILL);
    }
    private void hint(Canvas c, Key k) {
      float x = k.r.right - 7, y = k.r.top + 15;
      if (k.hint.equals("≡")) { p.setColor(0xB3FFFFFF); p.setStrokeWidth(1.6f); for (int i = 0; i < 3; i++) c.drawLine(x - 12, y - 9 + i * 4, x, y - 9 + i * 4, p); return; }
      if (k.hint.equals("△") || k.hint.equals("□")) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f); p.setColor(0xB3FFFFFF); path.rewind();
        if (k.hint.equals("□")) path.addRect(x - 11, y - 11, x, y, Path.Direction.CW); else { path.moveTo(x - 6, y - 11); path.lineTo(x, y); path.lineTo(x - 12, y); path.close(); }
        c.drawPath(path, p); p.setStyle(Paint.Style.FILL); return;
      }
      text(c, k.hint, x, y, 13.5f, medium, 0xB3FFFFFF, Paint.Align.RIGHT);
    }
    private void sign(Canvas c, Key k, boolean on) {
      float x = k.r.centerX(), y = k.r.centerY(); int white = 0xFFF2F2F5;
      p.setColor(white); path.rewind();
      switch (k.id) {
        case "abc": case "signs": case "accents": {
          boolean mine = page == (k.id.equals("abc") ? ABC : k.id.equals("signs") ? SIGNS : ACCENTS);
          text(c, k.id.equals("abc") ? "ABC" : k.id.equals("signs") ? "@#:" : "à", x, y + 9, 25, mine ? medium : light, mine ? white : 0xB3FFFFFF, Paint.Align.CENTER);
          if (mine) fill(c, k.r.left, k.r.bottom - 4, k.r.right, k.r.bottom, 0xFFE6E6EA);
          return;
        }
        case "faces": text(c, "😀", x, y + 9, 26, light, white, Paint.Align.CENTER); return;
        case "done": text(c, doneName(), x, y + 10, 28, medium, white, Paint.Align.CENTER); return;
        case "shift":
          path.moveTo(x, y - 14); path.lineTo(x + 13, y); path.lineTo(x + 6, y); path.lineTo(x + 6, y + 11); path.lineTo(x - 6, y + 11); path.lineTo(x - 6, y); path.lineTo(x - 13, y); path.close();
          if (shift == 0) { p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f); } c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
          if (shift == 2) c.drawRect(x - 9, y + 15, x + 9, y + 18, p);
          return;
        case "left": path.moveTo(x - 7, y); path.lineTo(x + 6, y - 9); path.lineTo(x + 6, y + 9); break;
        case "right": path.moveTo(x + 7, y); path.lineTo(x - 6, y - 9); path.lineTo(x - 6, y + 9); break;
        case "up": path.moveTo(x, y - 7); path.lineTo(x + 9, y + 6); path.lineTo(x - 9, y + 6); break;
        case "down": path.moveTo(x, y + 7); path.lineTo(x + 9, y - 6); path.lineTo(x - 9, y - 6); break;
        case "menu": for (int i = -1; i < 2; i++) c.drawCircle(x + i * 13, y, 3.6f, p); return;
        case "space": p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); path.moveTo(x - 17, y - 3); path.lineTo(x - 17, y + 6); path.lineTo(x + 17, y + 6); path.lineTo(x + 17, y - 3); c.drawPath(path, p); p.setStyle(Paint.Style.FILL); return;
        case "enter": p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4); path.moveTo(x + 13, y - 9); path.lineTo(x + 13, y + 3); path.lineTo(x - 6, y + 3); c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
          path.rewind(); path.moveTo(x - 15, y + 3); path.lineTo(x - 4, y - 5); path.lineTo(x - 4, y + 11); break;
        case "erase": path.moveTo(x - 17, y); path.lineTo(x - 7, y - 11); path.lineTo(x + 17, y - 11); path.lineTo(x + 17, y + 11); path.lineTo(x - 7, y + 11); path.close(); c.drawPath(path, p);
          p.setColor(0xFF26272D); p.setStrokeWidth(3.2f); c.drawLine(x, y - 5, x + 10, y + 5, p); c.drawLine(x + 10, y - 5, x, y + 5, p); return;
        case "voice": c.drawRoundRect(x - 6, y - 15, x + 6, y + 5, 6, 6, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f); path.addArc(x - 11, y - 11, x + 11, y + 11, 0, 180); path.moveTo(x, y + 11); path.lineTo(x, y + 17); path.moveTo(x - 7, y + 17); path.lineTo(x + 7, y + 17); c.drawPath(path, p); p.setStyle(Paint.Style.FILL); return;
        case "tilt": { int ink = tilt ? 0xFF7FB2FF : white; p.setColor(ink); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); float a = x - 11, b = y - 5; c.drawCircle(a, b, 7, p);
          c.drawLine(a, b - 12, a, b - 4, p); c.drawLine(a, b + 4, a, b + 12, p); c.drawLine(a - 12, b, a - 4, b, p); c.drawLine(a + 4, b, a + 12, b, p); p.setStyle(Paint.Style.FILL);
          float l = x + 1, t = y + 1; path.moveTo(l + 5, t); path.lineTo(l + 19, t); path.quadTo(l + 23, t + 1, l + 25, t + 14); path.quadTo(l + 22, t + 18, l + 17, t + 10); path.lineTo(l + 7, t + 10); path.quadTo(l + 2, t + 18, l - 1, t + 14); path.quadTo(l + 1, t + 1, l + 5, t); path.close(); break; }
      }
      c.drawPath(path, p);
    }
    /** The pinyin candidates in the top strip; the chosen one is lit, the others only wait for a touch. */
    private void drawCands(Canvas c) {
      List<RectF> boxes = new ArrayList<>();
      if (cands.isEmpty()) { if (raw.length() > 0) { p.setTypeface(Typeface.DEFAULT); p.setTextSize(24); p.setColor(0x99FFFFFF); p.setTextAlign(Paint.Align.LEFT); c.drawText(raw.toString(), 18, 40, p); } candBoxes = boxes; return; }
      p.setTypeface(Typeface.DEFAULT); p.setTextSize(26);
      float limit = W - 78;
      if (candAt < candStart) candStart = candAt;
      for (int tries = 0; tries < 64; tries++) {
        float x = 16; int shown = 0, i = candStart;
        for (; i < cands.size(); i++) { float w = p.measureText(cands.get(i)) + 22; if (x + w > limit && shown > 0) break; x += w; shown++; }
        if (candAt < candStart + shown || i >= cands.size()) break;
        candStart++;
      }
      float x = 16;
      for (int i = candStart; i < cands.size(); i++) {
        String s = cands.get(i);
        float w = p.measureText(s) + 22;
        if (x + w > limit && i > candStart) break;
        RectF box = new RectF(x, 8, x + w, 54);
        if (i == candAt) {
          p.setStyle(Paint.Style.FILL); p.setColor(0xFF4A4C58); c.drawRoundRect(box, 8, 8, p);
          p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.6f); p.setColor(0xCCFFFFFF); c.drawRoundRect(box, 8, 8, p);
          p.setStyle(Paint.Style.FILL);
        }
        p.setTypeface(Typeface.DEFAULT); p.setTextSize(26); p.setColor(i == candAt ? 0xFFFFFFFF : 0xCCFFFFFF); p.setTextAlign(Paint.Align.CENTER);
        c.drawText(s, box.centerX(), 41, p);
        boxes.add(box);
        x += w;
      }
      candBoxes = boxes;
    }
    private void fill(Canvas c, float l, float t, float r, float b, int color) { p.setColor(color); c.drawRect(l, t, r, b, p); }
    private void text(Canvas c, String s, float x, float y, float size, Typeface f, int color, Paint.Align a) { p.setTypeface(f); p.setTextSize(size); p.setColor(color); p.setTextAlign(a); c.drawText(s, x, y, p); }

    @Override public boolean onTouchEvent(MotionEvent e) {
      int a = e.getActionMasked();
      if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { repeat(null); return true; }
      if (a != MotionEvent.ACTION_DOWN && a != MotionEvent.ACTION_POINTER_DOWN) return true;
      Rect b = box(); int f = e.getActionIndex(); float x = (e.getX(f) - b.left) / scale(), y = (e.getY(f) - b.top) / scale();
      if (menu) { int n = lines().length; float t = 325 - n * 45 - 8; int i = (int) Math.floor((y - t) / 45); if (x >= 120 && x <= 640 && i >= 0 && i < n) { menuAt = i; choose(); } else { menu = false; invalidate(); } return true; }
      if (mode == ZH && !plain && y < 61 && !candBoxes.isEmpty()) {
        for (int i = 0; i < candBoxes.size(); i++) if (candBoxes.get(i).contains(x, y)) { candAt = candStart + i; feel.play(Feel.PRESS); commitCand(candAt); return true; }
      }
      for (int i = 0; i < rows.size(); i++) for (int j = 0; j < rows.get(i).size(); j++) {
        Key k = rows.get(i).get(j); RectF r = k.r;
        if (x < r.left - 6 || x >= r.right + 6 || y < r.top || y >= r.bottom) continue;
        row = i; col = j; anchor = -1; String id = k.id; press(id);
        if (id.equals("erase") || id.equals("left") || id.equals("right")) repeat(() -> press(id));
        invalidate(); return true;
      }
      return true;
    }
  }
}
