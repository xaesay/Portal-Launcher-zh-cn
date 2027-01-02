package com.kyozx.portalhome;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** The sign on the welcome screen's round button, drawn about its middle in a circle of 57: one of these, the picture that came with the app, or the player's own. */
final class Badge {
  static final int COUNT = 7, CLASSIC = 6, OWN = 7;
  static String name(int i) {
    return new String[] {Home.say("Ổ khóa", "Padlock"), Home.say("Tay cầm", "Gamepad"), "Portal", Home.say("Ngôi sao", "Star"), Home.say("Phát", "Play"), Home.say("Trái tim", "Heart"), system == null ? Home.say("Kiểu cũ", "Classic") : "PS"}[i];
  }
  private static Bitmap system; // the button this system's own software carries, a white round with its sign cut out; null where there is none
  private static boolean asked;
  /** The button until the player picks one: the system's own sign, else the padlock. */
  static int first(Context c) {
    if (!asked) { asked = true; try { system = read(c); } catch (Exception e) { android.util.Log.i("Badge", "no sign of the system's own"); } } // another firmware may not have it
    return system != null ? CLASSIC : 0;
  }
  private static Bitmap read(Context c) throws Exception {
    String app = "com.playstation.qlite.qmaster";
    Resources r = c.getPackageManager().getResourcesForApplication(app);
    Drawable d = r.getDrawable(r.getIdentifier("iconid_ps_button", "drawable", app), null);
    int n = 256, l = n, t = n, right = -1, bottom = -1; int[] px = new int[n * n];
    Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, n, n); d.draw(new Canvas(b)); b.getPixels(px, 0, n, 0, 0, n, n);
    for (int i = 0; i < px.length; i++) if (px[i] >>> 24 > 40) { int x = i % n, y = i / n; l = Math.min(l, x); right = Math.max(right, x); t = Math.min(t, y); bottom = Math.max(bottom, y); }
    int w = right - l, h = bottom - t, mid = (t + bottom) / 2;
    if (w < 60 || Math.abs(w - h) > 4 || px[0] >>> 24 != 0 || px[mid * n + l + w / 20] >>> 24 < 200) return null; // not that round
    return Bitmap.createBitmap(b, l, t, right - l + 1, bottom - t + 1);
  }
  /** @param old the picture that came with the app */
  static void draw(Canvas c, int i, float x, float y, Bitmap old) {
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); Path t = new Path();
    if (i == CLASSIC && system != null) { c.drawBitmap(system, null, new RectF(x - 57, y - 57, x + 57, y + 57), p); return; }
    int layer = c.saveLayer(x - 60, y - 60, x + 60, y + 60, null); // the sign is cut out of the white, so the background shows in it
    p.setColor(0xFFFFFFFF); c.drawCircle(x, y, 57, p);
    PorterDuffXfermode cut = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
    c.translate(x, y); p.setXfermode(cut);
    switch (i) {
      case 0:
        c.drawRoundRect(-22, -5, 22, 28, 7, 7, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(7); p.setStrokeCap(Paint.Cap.ROUND);
        t.moveTo(-13, -5); t.lineTo(-13, -14); t.arcTo(-13, -27, 13, -1, 180, 158, false); c.drawPath(t, p);
        p.setStyle(Paint.Style.FILL); p.setXfermode(null); c.drawCircle(0, 11, 4.5f, p);
        break;
      case 1:
        t.moveTo(-20, -20); t.cubicTo(-32, -20, -37, -8, -39, 6); t.cubicTo(-41, 20, -35, 25, -29, 22); t.cubicTo(-23, 19, -20, 10, -13, 10); t.lineTo(13, 10);
        t.cubicTo(20, 10, 23, 19, 29, 22); t.cubicTo(35, 25, 41, 20, 39, 6); t.cubicTo(37, -8, 32, -20, 20, -20); t.close(); c.drawPath(t, p);
        p.setXfermode(null); c.drawRect(-23, -5, -8, 0, p); c.drawRect(-18, -10, -13, 5, p); c.drawCircle(12, -2, 3.2f, p); c.drawCircle(21, -7, 3.2f, p);
        break;
      case 2:
        t.moveTo(-25, -18); t.cubicTo(-35, -18, -40, -10, -41, 1); t.cubicTo(-42, 12, -42, 20, -40, 25); t.cubicTo(-37, 30, -31, 28, -29, 23); t.lineTo(-26, 19); t.lineTo(26, 19); t.lineTo(29, 23);
        t.cubicTo(31, 28, 37, 30, 40, 25); t.cubicTo(42, 20, 42, 12, 41, 1); t.cubicTo(40, -10, 35, -18, 25, -18); t.close(); c.drawPath(t, p);
        p.setXfermode(null); c.drawRoundRect(-22, -13, 22, 14, 3.5f, 3.5f, p);
        p.setXfermode(cut); c.drawRoundRect(-16, -7, -7, 2, 2, 2, p); c.drawRoundRect(-3, -7, 3, -1, 1.6f, 1.6f, p); c.drawRoundRect(8, -7, 14, -1, 1.6f, 1.6f, p);
        break;
      case 3:
        t.moveTo(0, -36); t.cubicTo(4, -11, 11, -4, 36, 0); t.cubicTo(11, 4, 4, 11, 0, 36); t.cubicTo(-4, 11, -11, 4, -36, 0); t.cubicTo(-11, -4, -4, -11, 0, -36); t.close(); c.drawPath(t, p);
        break;
      case 4:
        p.setPathEffect(new CornerPathEffect(7)); t.moveTo(-15, -27); t.lineTo(28, 0); t.lineTo(-15, 27); t.close(); c.drawPath(t, p);
        break;
      case 5:
        t.moveTo(0, 30); t.cubicTo(-22, 14, -34, 2, -34, -11); t.cubicTo(-34, -21, -27, -28, -18, -28); t.cubicTo(-10, -28, -4, -24, 0, -17);
        t.cubicTo(4, -24, 10, -28, 18, -28); t.cubicTo(27, -28, 34, -21, 34, -11); t.cubicTo(34, 2, 22, 14, 0, 30); t.close(); c.drawPath(t, p);
        break;
      default:
        c.drawBitmap(old, null, new RectF(-40, -31, 40, 31), p);
    }
    c.restoreToCount(layer);
  }
}
