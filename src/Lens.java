package work.hund.one;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** 4 стиля кнопки подключения: 0=Орбита, 1=Аврора, 2=Радар, 3=Минимал */
final class Lens extends Drawable {
 final int accent, accent2, state, style;
 final float corner;
 final boolean light;
 float pulse = 0f, spin = 0f;
 final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
 final Matrix mat = new Matrix();

 Lens(int accent, int accent2, int state, float corner, boolean light, int style) {
  this.accent = accent;
  this.accent2 = accent2;
  this.state = state;
  this.corner = corner;
  this.light = light;
  this.style = style;
 }

 void setAnim(float pulseVal, float spinDeg) {
  this.pulse = pulseVal;
  this.spin = spinDeg;
  invalidateSelf();
 }

 public void draw(Canvas c) {
  RectF bounds = new RectF(getBounds());
  float w = bounds.width(), h = bounds.height();
  if (w <= 0 || h <= 0) return;
  float u = Math.min(w, h) / 180f;
  float cx = bounds.centerX(), cy = bounds.centerY();
  int c1 = state < 0 ? 0xffff6b6b : accent;
  int c2 = state < 0 ? 0xffff3d71 : accent2;

  // Внешнее свечение (мягкий градиент)
  if (style != 3 || state == 2) {
   int glowAlpha = state == 2 ? Math.round(105 + pulse * 55) : (state == 1 ? Math.round(75 + pulse * 55) : (light ? 22 : 34));
   float glowR = w * (0.48f + (state > 0 ? pulse * 0.04f : 0f));
   p.setStyle(Paint.Style.FILL);
   p.setShader(new RadialGradient(cx, cy, glowR, Glass.alpha(c1, glowAlpha), Glass.alpha(c2, 0), Shader.TileMode.CLAMP));
   c.drawCircle(cx, cy, glowR, p);
   p.setShader(null);
  }

  // Эффект "Радар" (расходящиеся кольца)
  if (style == 2 && state > 0) {
   p.setStyle(Paint.Style.STROKE);
   for (int i = 0; i < 2; i++) {
    float ph = (pulse + i * 0.5f) % 1f;
    float inset = (24f - ph * 21f) * u;
    RectF rr = new RectF(bounds);
    rr.inset(inset, inset);
    float rad = Math.min(corner + 14 * u, Math.min(rr.width(), rr.height()) / 2f);
    p.setStrokeWidth(2.0f * u);
    p.setColor(Glass.alpha(i == 0 ? c1 : c2, Math.round((1f - ph) * 160f)));
    c.drawRoundRect(rr, rad, rad, p);
   }
  } else if (style != 3) {
   // Внешнее кольцо
   RectF ring = new RectF(bounds);
   float ringInset = (14f - (state > 0 ? pulse * 3f : 0f)) * u;
   ring.inset(ringInset, ringInset);
   float outerR = Math.min(corner + 10 * u, Math.min(ring.width(), ring.height()) / 2f);
   p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(1.8f * u);
   if (style == 0 && state > 0) {
    SweepGradient sw = new SweepGradient(cx, cy, new int[]{Glass.alpha(c1, 20), c1, c2, 0xffffffff, Glass.alpha(c1, 20)}, new float[]{0f, 0.45f, 0.72f, 0.85f, 1f});
    mat.setRotate(spin, cx, cy);
    sw.setLocalMatrix(mat);
    p.setShader(sw);
    p.setStrokeWidth(2.8f * u);
    c.drawRoundRect(ring, outerR, outerR, p);
    p.setShader(null);
   } else {
    p.setColor(state == 2 ? Glass.alpha(c1, 130) : (light ? 0x26000000 : 0x33ffffff));
    c.drawRoundRect(ring, outerR, outerR, p);
   }
  }

  // Основное тело кнопки
  RectF body = new RectF(bounds);
  body.inset(24 * u, 24 * u);
  float r = Math.min(corner, Math.min(body.width(), body.height()) / 2f);
  p.setStyle(Paint.Style.FILL);
  if (style == 1) {
   // Аврора — переливающийся двухцветный градиент
   float sh = (float) Math.sin(spin * Math.PI / 180.0) * w * 0.25f;
   p.setShader(new LinearGradient(body.left + sh, body.top, body.right - sh, body.bottom,
     state == 2
       ? new int[]{Glass.alpha(c1, 175), Glass.alpha(c2, 125), 0xd807130e}
       : new int[]{Glass.alpha(c1, 56), Glass.alpha(c2, 34), light ? 0xf2ffffff : 0xe00b1315},
     new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
  } else if (state == 2) {
   p.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
     new int[]{Glass.alpha(c1, 115), Glass.alpha(c2, 55), light ? 0xf4ffffff : 0xe007130e},
     new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
  } else if (state < 0) {
   p.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
     new int[]{0x66ff6b6b, 0x28ff3d71, light ? 0xf4ffffff : 0xe01a0a0a},
     new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
  } else if (light) {
   p.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
     new int[]{0xffffffff, 0xf2f6ff, 0xe2eaf6}, null, Shader.TileMode.CLAMP));
  } else {
   p.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
     new int[]{0x3affffff, 0x18ffffff, 0xe00c1416}, null, Shader.TileMode.CLAMP));
  }
  c.drawRoundRect(body, r, r, p);

  // Мягкий блик сверху
  p.setShader(new RadialGradient(cx - 18 * u, body.top + 8 * u, body.width() * 0.65f,
    light ? 0xaaffffff : 0x42ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
  c.drawRoundRect(body, r, r, p);
  p.setShader(null);

  // Тонкая обводка градиентом
  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth((state == 2 ? 2.4f : 1.4f) * u);
  if (state == 2 || style == 1) {
   p.setShader(new LinearGradient(body.left, body.top, body.right, body.bottom,
     new int[]{c1, 0xd8ffffff, c2}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
   c.drawRoundRect(body, r, r, p);
   p.setShader(null);
  } else {
   p.setColor(state < 0 ? 0xffff6b6b : (light ? 0x44000000 : 0x55ffffff));
   c.drawRoundRect(body, r, r, p);
  }
 }

 public int getOpacity() { return PixelFormat.TRANSLUCENT; }
 public void setAlpha(int a) { p.setAlpha(a); }
 public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
}
