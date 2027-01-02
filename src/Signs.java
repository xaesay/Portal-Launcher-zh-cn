package com.kyozx.portalhome;

import android.graphics.*;

/** The small signs of the quick panel, thin lines in a square of 24, drawn so they weigh nothing. */
final class Signs {
  static final int PIN = 20, PEN = 21, INFO = 22, EYE = 23; // beside the rows of the panel: for the menu of an app
  static void draw(Canvas c, Paint p, int row, float cx, float cy, float size) {
    c.save(); c.translate(cx - size / 2, cy - size / 2); c.scale(size / 24, size / 24);
    p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xE6FFFFFF);
    switch (row) {
      case Quick.VOLUME: line(c, p, 8, 9, 4, 9, 4, 15, 8, 15, 13, 19, 13, 5, 8, 9); c.drawArc(9.35f, 8, 17.35f, 16, -48, 96, false, p); c.drawArc(4.7f, 4, 20.7f, 20, -43, 86, false, p); break;
      case Quick.LIGHT: c.drawCircle(12, 12, 4, p);
        for (int i = 0; i < 8; i++) { float a = (float) Math.cos(Math.PI * i / 4), b = (float) Math.sin(Math.PI * i / 4); c.drawLine(12 + a * 7.2f, 12 + b * 7.2f, 12 + a * 9.2f, 12 + b * 9.2f, p); } break;
      case Quick.BLUETOOTH: line(c, p, 7, 7, 17, 17, 12, 21, 12, 3, 17, 7, 7, 17); break;
      case Quick.WIFI: for (float r = 4.5f; r < 15; r += 4.6f) c.drawArc(12 - r, 19 - r, 12 + r, 19 + r, 225, 90, false, p); c.drawCircle(12, 19, .7f, p); break;
      case Quick.SOUND: line(c, p, 9, 18, 9, 6, 19, 4, 19, 16); c.drawCircle(6.5f, 18, 2.5f, p); c.drawCircle(16.5f, 16, 2.5f, p); break;
      case Quick.TOUCH: c.drawRoundRect(8, 4, 16, 20, 2, 2, p); line(c, p, 4.5f, 8, 4.5f, 16); line(c, p, 19.5f, 8, 19.5f, 16); line(c, p, 1.8f, 10, 1.8f, 14); line(c, p, 22.2f, 10, 22.2f, 14); break;
      case Quick.LAMP: c.drawArc(6, 3, 18, 15, 130, 280, false, p); line(c, p, 8.2f, 13.7f, 9, 16, 15, 16, 15.8f, 13.7f); line(c, p, 9.5f, 19, 14.5f, 19); line(c, p, 10.5f, 21.5f, 13.5f, 21.5f); break;
      case Quick.KEYS: c.drawRoundRect(2.5f, 6, 21.5f, 18, 2, 2, p); for (int x = 6; x < 19; x += 3) c.drawPoint(x, 10, p); line(c, p, 8, 14, 16, 14); break;
      case Quick.WALL: c.drawRoundRect(3, 5, 21, 19, 2, 2, p); c.drawCircle(8.5f, 10, 1.5f, p); line(c, p, 4, 18, 10, 13, 14, 16, 17, 14, 21, 17); break;
      case PIN: pushpin(c, p); break;
      case EYE: path.rewind(); path.moveTo(3, 12); path.quadTo(7, 6, 12, 6); path.quadTo(17, 6, 21, 12); path.quadTo(17, 18, 12, 18); path.quadTo(7, 18, 3, 12); c.drawPath(path, p); line(c, p, 5, 4, 19, 20); break;
      case PEN: line(c, p, 4, 20, 5, 16, 16, 5, 19, 8, 8, 19, 4, 20); line(c, p, 14, 7, 17, 10); break;
      case INFO: c.drawCircle(12, 12, 9, p); line(c, p, 12, 11, 12, 16); c.drawCircle(12, 7.8f, .5f, p); break;
      default: line(c, p, 12, 4, 12, 15); line(c, p, 7, 10, 12, 15, 17, 10); line(c, p, 5, 20, 19, 20);
    }
    p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeJoin(Paint.Join.MITER);
    c.restore();
  }
  /** A pushpin leaning to the right: its head, its body widening to the collar, its needle. */
  private static void pushpin(Canvas c, Paint p) {
    c.save(); c.rotate(40, 12, 12);
    path.rewind(); path.moveTo(7.6f, 2.5f); path.lineTo(16.4f, 2.5f); path.lineTo(16.4f, 4.4f); path.lineTo(15.1f, 5.2f); path.lineTo(15.1f, 9.6f); path.quadTo(18, 11.2f, 18, 14);
    path.lineTo(6, 14); path.quadTo(6, 11.2f, 8.9f, 9.6f); path.lineTo(8.9f, 5.2f); path.lineTo(7.6f, 4.4f); path.close(); c.drawPath(path, p);
    c.drawLine(12, 14, 12, 21.5f, p); c.restore();
  }
  /** The same, filled and small, for the corner of a pinned app. */
  static void pinned(Canvas c, Paint p, float cx, float cy, float k) {
    p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(0x99101425); c.drawCircle(cx, cy, 18 * k, p);
    c.save(); c.translate(cx - 11 * k, cy - 11 * k); c.scale(k * 22 / 24, k * 22 / 24);
    p.setColor(0xFFFFFFFF); p.setStyle(Paint.Style.FILL_AND_STROKE); p.setStrokeWidth(1.4f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
    pushpin(c, p);
    c.restore(); p.setStyle(Paint.Style.FILL); p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeJoin(Paint.Join.MITER);
  }
  private static final Path path = new Path();
  private static void line(Canvas c, Paint p, float... at) { path.rewind(); path.moveTo(at[0], at[1]); for (int i = 2; i < at.length; i += 2) path.lineTo(at[i], at[i + 1]); c.drawPath(path, p); }
}
