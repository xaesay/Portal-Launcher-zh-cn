package com.kyozx.portalhome;

import android.graphics.*;
import java.util.Random;

/** What moves over a scene of Walls when the player wants it to: a few soft things, drawn some thirty times a second and only while
 *  the home screen is up. Everything heavy (the sky, the hills) stays the one still picture below. */
final class Motion {
  // Modified by 秀一同学: 32 drifting stars instead of 46, one less thing to draw on every step of a moving background.
  private static final int ACROSS = 48, STARS = 32;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final Matrix m = new Matrix();
  private final float[] net = new float[(ACROSS + 1) * 4], lines = new float[(ACROSS + 1) * 18];
  private final float[] star = new float[STARS * 4];
  private final RadialGradient soft = new RadialGradient(0, 0, 1, new int[] {0xFFFFFFFF, 0x8FFFFFFF, 0x40FFFFFF, 0x10FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
  private final PorterDuffColorFilter[] tints = new PorterDuffColorFilter[6];
  private final int[] tintOf = new int[6];
  private Bitmap green, violet;

  Motion() {
    Random g = new Random(31);
    for (int i = 0; i < star.length; i += 4) { star[i] = g.nextFloat(); star[i + 1] = g.nextFloat(); star[i + 2] = 1 + g.nextFloat() * 1.6f; star[i + 3] = g.nextFloat() * 6.28f; }
  }
  private static float sin(float a) { return (float) Math.sin(a); }

  void draw(Canvas c, int scene, float t, float w, float h, Bitmap waves) {
    p.setShader(null); p.setColorFilter(null); p.setColor(0xFFFFFFFF);
    switch (scene) {
      case Walls.AUTO:
        for (int y = 0, i = 0; y <= 8; y++) for (int x = 0; x <= ACROSS; x++) { // the lines breathe like a slow sea
          float k = x / (float) ACROSS;
          lines[i++] = k * w; lines[i++] = y / 8f * h + (16 * sin(k * 5 + t * .55f) + 9 * sin(k * 11 - t * .8f)) * (.4f + y / 8f);
        }
        c.drawBitmapMesh(waves, ACROSS, 8, lines, 0, null, 0, p);
        stars(c, t, w, h, 1, 7, 110);
        break;
      case 1:
        glow(c, 0, .74f * w, .26f * h, h * (.34f + .03f * sin(t * .5f)), 0xDCE4FF, 46 + 18 * sin(t * .5f));
        stars(c, t, w, h, .5f, 0, 230); shooting(c, t, w, h);
        for (int i = 0; i < 3; i++) { // mist between the hills
          float x = ((t * (.006f + .002f * i) + i * .37f) % 1.5f - .25f) * w;
          c.save(); c.translate(x, h * (.70f + .05f * i)); c.scale(1, .13f); glow(c, 1, 0, 0, w * .30f, 0xAEB6E8, 44); c.restore();
        }
        break;
      case 2:
        glow(c, 0, .66f * w, .58f * h, h * (.42f + .05f * sin(t * .6f)), 0xFFD79A, 62 + 26 * sin(t * .6f));
        stars(c, t, w, h, .28f, 0, 150); sea(c, t, w, h, 1);
        break;
      case 3:
        if (green == null) { green = curtain(0x37F0A8); violet = curtain(0x8C6CFF); }
        stars(c, t, w, h, .5f, 0, 200);
        for (int n = 0; n < 3; n++) {
          for (int i = 0; i <= ACROSS; i++) {
            float k = i / (float) ACROSS, x = (k + .025f * sin(k * 9 + t * (.22f + .05f * n) + n)) * 1.1f - .05f;
            float y = .45f + .05f * n + .10f * sin(k * (4 + n) + n * 2 + t * .16f) + .03f * sin(k * 15 + n - t * .35f), tall = .34f + .09f * sin(k * 8 + n - t * .27f);
            net[i * 2] = net[(ACROSS + 1 + i) * 2] = x * w; net[i * 2 + 1] = (y - tall) * h; net[(ACROSS + 1 + i) * 2 + 1] = y * h;
          }
          p.setColor(0xFFFFFFFF); p.setAlpha(Math.round(185 + 60 * sin(t * .4f + n * 2.1f)));
          c.drawBitmapMesh(n == 1 ? violet : green, ACROSS, 1, net, 0, null, 0, p);
        }
        break;
      case 4:
        glow(c, 0, w * (.34f + .07f * sin(t * .11f)), h * (.60f + .06f * sin(t * .17f)), h * .62f, 0x5B32C8, 74);
        glow(c, 1, w * (.64f + .06f * sin(t * .13f + 2)), h * (.38f + .07f * sin(t * .15f)), h * .56f, 0xD83C96, 66);
        glow(c, 2, w * (.80f + .05f * sin(t * .12f + 4)), h * (.66f + .05f * sin(t * .1f)), h * .46f, 0x2E78D0, 62);
        stars(c, t, w, h, 1, 5, 220); shooting(c, t + 5, w, h);
        break;
      case Walls.GOLD: case Walls.BLUE: case Walls.VIOLET: lights(c, scene, t, w, h); break;
      default:
        glow(c, 0, w * (.5f + .26f * sin(t * .12f)), h * (.42f + .14f * sin(t * .19f)), h * .8f, 0x3D4A78, 70);
        glow(c, 1, w * (.5f - .3f * sin(t * .09f)), h * (.7f + .1f * sin(t * .14f)), h * .6f, 0x4A3A66, 46);
    }
    p.setShader(null); p.setColorFilter(null); p.setAlpha(255);
  }

  /** The water under the sunset: rows of waves that shrink towards the horizon, mirroring the sky, with the sun broken up on them.
   *  Worked out for each pixel by the graphics chip; an Android without that (before 13) keeps the painted one. */
  static final boolean SEA = android.os.Build.VERSION.SDK_INT >= 33;
  private Object sea;
  private final RenderNode water = new RenderNode("water");
  void sea(Canvas c, float t, float w, float h, float alpha) {
    if (!SEA) return;
    if (sea == null) sea = new RuntimeShader(WATER);
    RuntimeShader s = (RuntimeShader) sea;
    s.setFloatUniform("size", w, h); s.setFloatUniform("t", t);
    // A third of the width and then stretched: waves lie flat, so it does not show, and the graphics chip has a third of the work.
    int nw = Math.round(w / 3), nh = Math.round(h * .38f * 2 / 3);
    if (!c.isHardwareAccelerated()) return;
    water.setPosition(0, 0, nw, nh); water.setUseCompositingLayer(true, null); water.setAlpha(alpha);
    Canvas n = water.beginRecording(); n.scale(1 / 3f, 2 / 3f); n.translate(0, -.62f * h);
    p.setShader(s); p.setColorFilter(null); p.setColor(0xFFFFFFFF); p.setAlpha(255);
    n.drawRect(0, .62f * h, w, h, p); water.endRecording(); p.setShader(null);
    c.save(); c.translate(0, .62f * h); c.scale(3, 1.5f); c.drawRenderNode(water); c.restore();
  }
  private static final String WATER = String.join("\n",
    "uniform float2 size; uniform float t;",
    "float hash(float2 p) { float3 q = fract(p.xyx * .1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }",
    "float noise(float2 p) { float2 i = floor(p), f = p - i; f = f * f * (3. - 2. * f);",
    "  return mix(mix(hash(i), hash(i + float2(1, 0)), f.x), mix(hash(i + float2(0, 1)), hash(i + float2(1, 1)), f.x), f.y); }",
    "half4 main(float2 at) {",
    "  float2 uv = at / size; float d = clamp((uv.y - .62) / .38, 0., 1.), z = 1. / (d + .045), x = uv.x - .66;",
    "  float2 p = float2(x * 1.78 * z * 3.2, z * 9.);", // a place on the water: far away is small
    "  float a = noise(float2(p.x * .9 + t * .35, p.y * 1.1 + t * .9)), b = noise(float2(p.x * 2.3 - t * .5 + 7., p.y * 2.4 + t * 1.3));",
    "  float e = noise(float2(p.x * 5.5 + t * .8, p.y * 5. + t * 2.1 + 3.)), f = noise(float2(p.x * 12. - t, p.y * 11. + t * 2.8));",
    "  float off = smoothstep(0., .1, d), close = smoothstep(.15, .8, d);",
    "  float s = (a - .5) * .9 + (b - .5) * (.24 + .36 * off) + ((e - .5) * .35 + (f - .5) * .22 * close) * off;",
    "  float m = d * .62 + s * (.1 + .3 * d);", // how high in the sky this wave looks
    "  float3 col = mix(float3(.97, .63, .44), float3(.85, .34, .42), clamp((m + .05) / .15, 0., 1.));",
    "  col = mix(col, float3(.54, .23, .44), clamp((m - .1) / .24, 0., 1.)); col = mix(col, float3(.23, .13, .35), clamp((m - .34) / .28, 0., 1.));",
    "  col = mix(col, float3(.08, .06, .2), clamp((m - .62) / .28, 0., 1.)) * .86;",
    "  float k = (x + (a - .5) * .05 * d) / (.05 + .13 * d), g = exp(-k * k);",
    "  float spark = smoothstep(.52, .8, mix(b * .55 + e * .45, b * .3 + e * .35 + f * .35, close) + .16 * g - .05 * d);",
    "  col = mix(col, float3(1., .8, .56), clamp(g * (.1 + .3 * (1. - d)) + g * spark * (1.15 - .5 * d), 0., 1.));",
    "  col = mix(col, float3(1., .68, .5), .3 * exp(-d * 40.));",
    "  col *= (1. - .08 - .96 * (uv.y - .5)) * (1. - .44 * clamp(1. - uv.x / .57, 0., 1.));", // the shade under the words, as on the rest
    "  return half4(half3(col), 1.);",
    "}");
  private static final int LIGHTS = 130;
  private float[] light; // where, size, hue, strength, turn
  private int lit;
  private Bitmap dot;
  /** The welcome screen's lights: gold along the bottom, blue in a stream, violet and large all over. Also draws the still pictures. */
  void lights(Canvas c, int scene, float t, float w, float h) {
    if (dot == null) {
      dot = Bitmap.createBitmap(64, 64, Bitmap.Config.ALPHA_8); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
      q.setShader(new RadialGradient(32, 32, 32, new int[] {0xFF000000, 0xE0000000, 0}, new float[] {0, .6f, 1}, Shader.TileMode.CLAMP)); new Canvas(dot).drawCircle(32, 32, 32, q);
    }
    if (lit != scene) {
      lit = scene; light = new float[LIGHTS * 6]; Random g = new Random(3);
      for (int i = 0; i < light.length; i += 6) {
        float big = g.nextFloat() * g.nextFloat(), off = (float) g.nextGaussian();
        light[i] = g.nextFloat();
        light[i + 1] = scene == Walls.GOLD ? .98f - Math.abs(off) * .16f : scene == Walls.BLUE ? off * (.035f + .05f * g.nextFloat()) : g.nextFloat();
        light[i + 2] = scene == Walls.VIOLET ? 4 + big * 62 : scene == Walls.BLUE ? 2 + big * 13 : 3 + big * 17;
        int col = Color.HSVToColor(new float[] {scene == Walls.GOLD ? 28 + g.nextFloat() * 14 : scene == Walls.BLUE ? 200 + g.nextFloat() * 30 : 268 + g.nextFloat() * 64, scene == Walls.GOLD ? .45f : .42f, 1});
        light[i + 3] = col & 0xFFFFFF; // fits a float exactly
        light[i + 4] = (40 + g.nextInt(150)) * (scene == Walls.VIOLET ? 1 - .8f * (float) Math.sqrt(big) : 1); light[i + 5] = g.nextFloat() * 6.28f;
      }
    }
    for (int i = 0; i < light.length; i += 6) {
      float s = light[i + 2], k = (light[i] + t * (.0025f + .004f / (1 + s * .1f))) % 1, x = k * (w + 140) - 70, y = light[i + 1];
      if (scene == Walls.BLUE) y = .66f + .11f * sin(k * 5.2f + t * .22f) + y * (1.1f + sin(k * 8 - t * .3f)); // the stream swells and narrows as it flows
      y = y * h + 12 * sin(t * .4f + light[i + 5]);
      p.setColor((int) light[i + 3] | Math.round(light[i + 4] * (.62f + .38f * sin(t * .9f + light[i + 5] * 3))) << 24);
      box.set(x - s, y - s, x + s, y + s); c.drawBitmap(dot, null, box, p);
    }
    p.setColor(0xFFFFFFFF);
  }
  private final RectF box = new RectF();
  /** One soft round light; the same gradient each time, tinted and sized. */
  private void glow(Canvas c, int slot, float x, float y, float r, int color, float alpha) {
    if (tints[slot] == null || tintOf[slot] != color) { tints[slot] = new PorterDuffColorFilter(0xFF000000 | color, PorterDuff.Mode.SRC_IN); tintOf[slot] = color; }
    m.setScale(r, r); m.postTranslate(x, y); soft.setLocalMatrix(m);
    p.setShader(soft); p.setColorFilter(tints[slot]); p.setColor(0xFFFFFFFF); p.setAlpha(Math.min(255, Math.round(alpha * 1.4f)));
    c.drawCircle(x, y, r, p);
    p.setShader(null); p.setColorFilter(null);
  }
  /** Stars that glimmer, over the still ones; with a speed they drift as well. */
  private void stars(Canvas c, float t, float w, float h, float to, float speed, int most) {
    p.setColor(0xFFFFFFFF);
    for (int i = 0; i < star.length; i += 4) {
      float a = .5f + .5f * sin(t * (.5f + star[i + 2] * .5f) + star[i + 3]), x = (star[i] * w + t * speed * star[i + 2]) % w;
      p.setAlpha(Math.round(most * a * a)); c.drawCircle(x, star[i + 1] * h * to, star[i + 2] * (.8f + .4f * a), p);
    }
  }
  private void shooting(Canvas c, float t, float w, float h) {
    float turn = t % 11, k = turn / .9f;
    if (k >= 1) return;
    Random g = new Random((int) (t / 11));
    float x = w * (.25f + .6f * g.nextFloat()) - k * w * .17f, y = h * (.05f + .2f * g.nextFloat()) + k * h * .13f;
    p.setShader(new LinearGradient(x, y, x + w * .07f, y - h * .053f, 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    p.setStrokeWidth(3); p.setStrokeCap(Paint.Cap.ROUND); p.setAlpha(Math.round(230 * sin(k * 3.14f)));
    c.drawLine(x, y, x + w * .07f, y - h * .053f, p); p.setShader(null);
  }
  /** A flat curtain of light, brighter at the hem; the net above hangs it in folds. */
  private static Bitmap curtain(int color) {
    Bitmap b = Bitmap.createBitmap(512, 96, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b); Paint q = new Paint();
    for (int x = 0; x < 512; x++) {
      float k = x / 512f, edge = Math.min(1, Math.min(k, 1 - k) * 8);
      int a = Math.round((56 + 26 * sin(k * 31) + 20 * sin(k * 83) + 10 * sin(k * 190)) * edge);
      q.setShader(new LinearGradient(0, 0, 0, 96, new int[] {color, a / 3 << 24 | color, a << 24 | color, color}, new float[] {0, .5f, .84f, 1}, Shader.TileMode.CLAMP)); c.drawRect(x, 0, x + 1, 96, q);
    }
    return b;
  }
}
