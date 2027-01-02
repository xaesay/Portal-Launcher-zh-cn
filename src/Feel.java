package com.kyozx.portalhome;

import android.media.*;
import android.os.*;
import android.view.InputDevice;
import java.util.concurrent.*;

/** A short sound and a light touch of the controller for each step. The sounds are made here from plain tones; the Portal
 *  itself has no vibrator, only its controller has one. All of it runs off the main thread, so a step never waits for it. */
final class Feel {
  static final int MOVE = 0, PRESS = 1, BACK = 2, END = 3, TAB = 4, OPEN = 5;
  private static final int RATE = 48000;
  private static final float LOUD = 2.2f; // knob: how loud over the media volume
  // Milliseconds and strength (1..255) of the controller for each step: a motor needs about 20 ms to be felt at all.
  private static final int[][] TOUCH = {{20, 55}, {32, 110}, {24, 70}, {45, 90}, {24, 70}, {32, 90}};
  // Each tone: from Hz, to Hz, seconds, strength, start.
  private static final float[][][] TONES = {
      {{2350, 2350, .035f, .07f, 0}, {1175, 1175, .06f, .05f, 0}},
      {{1318.5f, 1318.5f, .12f, .09f, 0}, {1975.5f, 1975.5f, .18f, .07f, .045f}},
      {{1046.5f, 1046.5f, .09f, .08f, 0}, {784, 784, .14f, .07f, .04f}},
      {{190, 120, .12f, .16f, 0}},
      {{1568, 1568, .07f, .08f, 0}},
      {{880, 880, .22f, .06f, 0}, {1318.5f, 1318.5f, .3f, .05f, .06f}}};
  private final AudioTrack[] tracks = new AudioTrack[TONES.length];
  private final ScheduledExecutorService one = Executors.newSingleThreadScheduledExecutor();
  private final int[] turn = new int[TONES.length];

  volatile boolean sound, touch;
  private final android.content.SharedPreferences kept;

  Feel(android.content.Context c) {
    kept = c.getSharedPreferences("feel", 0);
    sound = kept.getBoolean("sound", true);
    touch = kept.getBoolean("touch", true);
    one.execute(() -> { for (int i = 0; i < TONES.length; i++) tracks[i] = track(TONES[i]); });
  }
  void set(boolean s, boolean t) { sound = s; touch = t; kept.edit().putBoolean("sound", s).putBoolean("touch", t).apply(); }

  void play(int what) {
    if (one.isShutdown()) return; // asked by something that was still waiting when its screen was made anew
    one.execute(() -> {
      try {
        AudioTrack t = tracks[what];
        if (sound && t != null && t.getState() == AudioTrack.STATE_INITIALIZED) { t.stop(); t.reloadStaticData(); t.play(); rest(what, t); }
      } catch (IllegalStateException e) { tracks[what] = track(TONES[what]); } // the sound system started again
      if (touch) try { touch(TOUCH[what][0], TOUCH[what][1]); }
      catch (RuntimeException e) { android.util.Log.w("Feel", e); } // a home screen never stops for a missed touch
    });
  }

  /** Stops a sound once it is over: one left started may keep the speaker awake. */
  private void rest(int what, AudioTrack t) {
    int mine = ++turn[what];
    one.schedule(() -> { if (mine == turn[what] && t.getState() == AudioTrack.STATE_INITIALIZED) t.stop(); }, t.getBufferSizeInFrames() * 1000L / RATE + 120, TimeUnit.MILLISECONDS);
  }

  void close() { one.execute(() -> { for (AudioTrack t : tracks) if (t != null) t.release(); one.shutdownNow(); }); }

  private static void touch(int ms, int strength) {
    for (int id : InputDevice.getDeviceIds()) {
      InputDevice d = InputDevice.getDevice(id);
      if (d == null || !d.supportsSource(InputDevice.SOURCE_GAMEPAD)) continue;
      Vibrator v = Build.VERSION.SDK_INT >= 31 ? d.getVibratorManager().getDefaultVibrator() : d.getVibrator();
      if (v.hasVibrator()) { v.vibrate(VibrationEffect.createOneShot(ms, strength)); return; }
    }
  }

  private static AudioTrack track(float[][] tones) {
    float end = 0;
    for (float[] t : tones) end = Math.max(end, t[4] + t[2]);
    short[] pcm = new short[(int) (end * RATE) + 480];
    float[] sum = new float[pcm.length];
    for (float[] t : tones) {
      int from = (int) (t[4] * RATE), n = (int) (t[2] * RATE), rise = (int) (.003f * RATE);
      double phase = 0;
      for (int i = 0; i < n; i++) {
        float k = i / (float) n;
        phase += 2 * Math.PI * t[0] * Math.pow(t[1] / t[0], k) / RATE;
        double shape = i < rise ? i / (double) rise : Math.pow(.001, (i - rise) / (double) (n - rise)); // dies away, no click
        sum[from + i] += (float) (Math.sin(phase) * shape * t[3] * LOUD);
      }
    }
    for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (Math.max(-1, Math.min(1, sum[i])) * 32767);
    AudioTrack a = new AudioTrack.Builder()
        .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length * 2).build();
    a.write(pcm, 0, pcm.length);
    return a;
  }
}
