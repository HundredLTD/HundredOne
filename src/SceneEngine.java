package work.hund.one;
import android.graphics.*;
import java.util.Random;

/** Лёгкий движок 6 живых сцен фона без аллокаций на кадрах */
final class SceneEngine {
 static final int NONE = 0, AURORA = 1, WINTER = 2, SAKURA = 3, SPACE = 4, MATRIX = 5, AMOLED = 6;
 static final String[] NAMES = new String[]{"Нет", "Aurora (сияние)", "Winter (снег)", "Sakura (лепестки)", "Space (звёзды)", "Matrix (дождь)", "AMOLED (частицы)"};
 private static final char[] MAT_CHARS = "01アイウエオカキク101".toCharArray();

 private int scene, w, h, density = 1, count = 0;
 private float[] px = new float[90], py = new float[90], pv = new float[90], ps = new float[90], ph = new float[90];
 private int[] ci = new int[90];
 private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path wave = new Path();
 private final Random rnd = new Random(101);

 void configure(int sceneId, int densityLevel, int width, int height) {
  boolean changed = sceneId != scene || densityLevel != density || width != w || height != h;
  scene = sceneId;
  density = Math.max(0, Math.min(2, densityLevel));
  w = width;
  h = height;
  if (!changed || w < 1 || h < 1) return;
  int base = density == 0 ? 22 : (density == 1 ? 42 : 68);
  count = scene == AMOLED ? Math.min(18, base / 2) : (scene == MATRIX ? Math.min(40, base) : Math.min(85, base));
  for (int i = 0; i < count; i++) {
   px[i] = rnd.nextFloat() * w;
   py[i] = rnd.nextFloat() * h;
   pv[i] = 0.5f + rnd.nextFloat() * 1.4f;
   ps[i] = 1.5f + rnd.nextFloat() * 4.5f;
   ph[i] = rnd.nextFloat() * 6.28f;
   ci[i] = rnd.nextInt(MAT_CHARS.length);
  }
 }

 void step(float dtSec, float speedMul) {
  if (scene == NONE || w < 1 || h < 1) return;
  float dt = Math.min(0.08f, Math.max(0.008f, dtSec)) * speedMul;
  for (int i = 0; i < count; i++) {
   ph[i] += dt * 1.4f;
   if (scene == WINTER) {
    py[i] += (38f + pv[i] * 55f) * dt;
    px[i] += (float) Math.sin(ph[i]) * 20f * dt;
   } else if (scene == SAKURA) {
    py[i] += (32f + pv[i] * 42f) * dt;
    px[i] += (18f + (float) Math.sin(ph[i]) * 28f) * dt;
   } else if (scene == MATRIX) {
    py[i] += (90f + pv[i] * 140f) * dt;
    if (rnd.nextFloat() < 0.08f) ci[i] = (ci[i] + 1) % MAT_CHARS.length;
   } else if (scene == AMOLED || scene == SPACE) {
    py[i] -= (8f + pv[i] * 14f) * dt;
   }
   if (py[i] > h + 24) { py[i] = -18; px[i] = rnd.nextFloat() * w; }
   if (py[i] < -24) { py[i] = h + 18; px[i] = rnd.nextFloat() * w; }
   if (px[i] > w + 24) px[i] = -18;
   if (px[i] < -24) px[i] = w + 18;
  }
 }

 void draw(Canvas c, int accent, int accent2, float timeSec) {
  if (scene == NONE || w < 1 || h < 1) return;
  if (scene == AURORA) {
   p.setStyle(Paint.Style.FILL);
   for (int b = 0; b < 2; b++) {
    wave.reset();
    float baseY = h * (0.20f + b * 0.16f);
    wave.moveTo(0, baseY);
    for (int x = 0; x <= w; x += Math.max(40, w / 8)) {
     float off = (float) Math.sin(x * 0.0045f + timeSec * (0.55f + b * 0.2f) + b * 2f) * h * 0.08f;
     wave.lineTo(x, baseY + off);
    }
    wave.lineTo(w, baseY + h * 0.24f);
    wave.lineTo(0, baseY + h * 0.24f);
    wave.close();
    p.setColor(Glass.alpha(b == 0 ? accent : accent2, 34));
    c.drawPath(wave, p);
   }
  } else if (scene == WINTER) {
   p.setStyle(Paint.Style.FILL);
   for (int i = 0; i < count; i++) {
    p.setColor(Glass.alpha(0xffffffff, 60 + (int) (pv[i] * 70)));
    c.drawCircle(px[i], py[i], ps[i] * 0.9f, p);
   }
  } else if (scene == SAKURA) {
   p.setStyle(Paint.Style.FILL);
   for (int i = 0; i < count; i++) {
    p.setColor(Glass.alpha(i % 2 == 0 ? 0xffffb7d5 : 0xffffd6e7, 130));
    c.save();
    c.translate(px[i], py[i]);
    c.rotate(ph[i] * 48f);
    c.drawOval(-ps[i] * 1.4f, -ps[i] * 0.7f, ps[i] * 1.4f, ps[i] * 0.7f, p);
    c.restore();
   }
  } else if (scene == SPACE) {
   p.setStyle(Paint.Style.FILL);
   for (int i = 0; i < count; i++) {
    int a = 55 + (int) (Math.abs(Math.sin(ph[i] * 1.2f)) * 170);
    p.setColor(Glass.alpha(i % 5 == 0 ? accent2 : 0xffffffff, a));
    c.drawCircle(px[i], py[i], ps[i] * 0.48f, p);
   }
  } else if (scene == MATRIX) {
   p.setStyle(Paint.Style.FILL);
   p.setTypeface(Typeface.MONOSPACE);
   p.setTextSize(26f);
   for (int i = 0; i < count; i++) {
    p.setColor(Glass.alpha(accent, 38));
    c.drawText(MAT_CHARS, (ci[i] + 1) % MAT_CHARS.length, 1, px[i], py[i] - 52, p);
    p.setColor(Glass.alpha(accent, 78));
    c.drawText(MAT_CHARS, (ci[i] + 2) % MAT_CHARS.length, 1, px[i], py[i] - 26, p);
    p.setColor(Glass.alpha(accent2, 165));
    c.drawText(MAT_CHARS, ci[i], 1, px[i], py[i], p);
   }
  } else if (scene == AMOLED) {
   p.setStyle(Paint.Style.FILL);
   for (int i = 0; i < count; i++) {
    int a = 24 + (int) (Math.abs(Math.sin(ph[i])) * 64);
    p.setColor(Glass.alpha(i % 2 == 0 ? accent : accent2, a));
    c.drawCircle(px[i], py[i], ps[i] * 0.65f, p);
   }
  }
 }
}
