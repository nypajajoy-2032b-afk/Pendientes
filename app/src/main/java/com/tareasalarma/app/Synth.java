package com.tareasalarma.app;

public class Synth {
  static final int RATE = 22050;

  static void tone(float[] b, double f1, double t0, double dur, double amp, double f2, int wave, boolean exp) {
    int s = (int) (t0 * RATE), len = (int) (dur * RATE);
    double ph = 0;
    for (int i = 0; i < len && s + i < b.length; i++) {
      double t = (double) i / RATE;
      double f = f2 > 0 ? f1 + (f2 - f1) * t / dur : f1;
      ph += 2 * Math.PI * f / RATE;
      double v = wave == 0 ? Math.sin(ph) : wave == 1 ? (Math.sin(ph) >= 0 ? 1 : -1) : (2 * ((ph / (2 * Math.PI)) % 1) - 1);
      double env = exp ? Math.exp(-3 * t / dur) : Math.min(1, Math.min(t / 0.005, (dur - t) / 0.01));
      b[s + i] += (float) (v * amp * env);
    }
  }

  static short[] make(String k) {
    float[] b = new float[(int) (RATE * ("bell".equals(k) ? 2.6 : 2.0))];
    if ("alert".equals(k)) {
      double[] f = {660, 880, 1100, 1320, 1100, 1320};
      for (int j = 0; j < 6; j++) tone(b, f[j], 0.16 * j, 0.15, 0.5, 0, 2, false);
    } else if ("siren".equals(k)) {
      tone(b, 600, 0, 0.6, 0.6, 1100, 2, false);
      tone(b, 1100, 0.6, 0.6, 0.6, 600, 2, false);
    } else if ("bell".equals(k)) {
      double[] f = {880, 1320, 1760};
      for (int j = 0; j < 3; j++) tone(b, f[j], 0, 1.6, 1.0 / (j + 1), 0, 0, true);
      tone(b, 880, 0.9, 1.6, 0.6, 0, 0, true);
    } else if ("pulse".equals(k)) {
      for (int j = 0; j < 4; j++) tone(b, 1000, 0.22 * j, 0.12, 0.5, 0, 1, false);
    } else {
      for (int j = 0; j < 10; j++) tone(b, 2200, 0.11 * j + (j > 4 ? 0.3 : 0), 0.07, 0.5, 0, 1, false);
    }
    short[] o = new short[b.length];
    for (int i = 0; i < b.length; i++) o[i] = (short) (Math.max(-1f, Math.min(1f, b[i] * 0.8f)) * 32767);
    return o;
  }
}
