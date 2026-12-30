package work.hund.one;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** 6 стилей кнопки: 0=Орбита, 1=Аврора, 2=Радар, 3=Минимал, 4=Плазма, 5=Киберпанк */
final class Lens extends Drawable {
 final int accent, accent2, state, style;
 final float corner;
 final boolean light;
 float pulse = 0f, spin = 0f;
 final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
 final Matrix mat = new Matrix();
 final RectF bRect = new RectF(), rRect = new RectF(), bodyRect = new RectF();

 Lens(int accent, int accent2, int state, float corner, boolean light, int style) {
  this.accent = accent; this.accent2 = accent2; this.state = state;
  this.corner = corner; this.light = light; this.style = style;
 }

 void setAnim(float pulseVal, float spinDeg) {
  this.pulse = pulseVal; this.spin = spinDeg; invalidateSelf();
 }

 public void draw(Canvas c) {
  bRect.set(getBounds());
  float w = bRect.width(), h = bRect.height();
  if (w <= 0 || h <= 0) return;
  float u = Math.min(w, h) / 180f;
  float cx = bRect.centerX(), cy = bRect.centerY();
  int c1 = state < 0 ? 0xffff6b6b : accent;
  int c2 = state < 0 ? 0xffff3d71 : accent2;

  if (style != 3 || state == 2) {
   int glowAlpha = state == 2 ? Math.round(108 + pulse * 55) : (state == 1 ? Math.round(75 + pulse * 55) : (light ? 22 : 34));
   float glowR = w * (0.48f + (state > 0 ? pulse * 0.04f : 0f));
   p.setStyle(Paint.Style.FILL);
   p.setShader(new RadialGradient(cx, cy, glowR, Glass.alpha(c1, glowAlpha), Glass.alpha(c2, 0), Shader.TileMode.CLAMP));
   c.drawCircle(cx, cy, glowR, p);
   p.setShader(null);
  }

  if (style == 2 && state > 0) {
   p.setStyle(Paint.Style.STROKE);
   for (int i = 0; i < 2; i++) {
    float ph = (pulse + i * 0.5f) % 1f;
    float inset = (24f - ph * 21f) * u;
    rRect.set(bRect); rRect.inset(inset, inset);
    float rad = Math.min(corner + 14 * u, Math.min(rRect.width(), rRect.height()) / 2f);
    p.setStrokeWidth(2.0f * u);
    p.setColor(Glass.alpha(i == 0 ? c1 : c2, Math.round((1f - ph) * 160f)));
    c.drawRoundRect(rRect, rad, rad, p);
   }
  } else if (style == 5) {
   // Киберпанк: двойной сегментированный неоновый контур
   p.setStyle(Paint.Style.STROKE);
   rRect.set(bRect); rRect.inset(12 * u, 12 * u);
   p.setStrokeWidth(3.2f * u);
   p.setColor(state == 2 ? c1 : Glass.alpha(c1, 130));
   for (int i = 0; i < 4; i++) c.drawArc(rRect, spin + i * 90f, 52f, false, p);
   rRect.inset(6 * u, 6 * u);
   p.setStrokeWidth(1.5f * u);
   p.setColor(state == 2 ? c2 : Glass.alpha(c2, 100));
   for (int i = 0; i < 4; i++) c.drawArc(rRect, -spin + 32f + i * 90f, 38f, false, p);
  } else if (style != 3) {
   rRect.set(bRect);
   rRect.inset((14f - (state > 0 ? pulse * 3f : 0f)) * u, (14f - (state > 0 ? pulse * 3f : 0f)) * u);
   float outerR = Math.min(corner + 10 * u, Math.min(rRect.width(), rRect.height()) / 2f);
   p.setStyle(Paint.Style.STROKE);
   p.setStrokeWidth(1.8f * u);
   if ((style == 0 || style == 4) && state > 0) {
    SweepGradient sw = new SweepGradient(cx, cy, new int[]{Glass.alpha(c1, 20), c1, c2, 0xffffffff, Glass.alpha(c1, 20)}, new float[]{0f, 0.45f, 0.72f, 0.85f, 1f});
    mat.setRotate(spin, cx, cy); sw.setLocalMatrix(mat);
    p.setShader(sw); p.setStrokeWidth((style == 4 ? 5f : 2.8f) * u);
    c.drawRoundRect(rRect, outerR, outerR, p);
    p.setShader(null);
   } else {
    p.setColor(state == 2 ? Glass.alpha(c1, 130) : (light ? 0x26000000 : 0x33ffffff));
    c.drawRoundRect(rRect, outerR, outerR, p);
   }
  }

  bodyRect.set(bRect);
  bodyRect.inset(24 * u, 24 * u);
  float r = Math.min(corner, Math.min(bodyRect.width(), bodyRect.height()) / 2f);
  p.setStyle(Paint.Style.FILL);
  if (style == 1 || style == 4) {
   float sh = (float) Math.sin(spin * Math.PI / 180.0) * w * 0.30f;
   p.setShader(new LinearGradient(bodyRect.left + sh, bodyRect.top, bodyRect.right - sh, bodyRect.bottom,
     state == 2
       ? new int[]{Glass.alpha(c1, style == 4 ? 215 : 175), Glass.alpha(c2, style == 4 ? 175 : 125), 0xd807130e}
       : new int[]{Glass.alpha(c1, 56), Glass.alpha(c2, 34), light ? 0xf2ffffff : 0xe00b1315},
     new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
  } else if (state == 2) {
   p.setShader(new LinearGradient(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom,
     new int[]{Glass.alpha(c1, 115), Glass.alpha(c2, 55), light ? 0xf4ffffff : 0xe007130e}, new float[]{0f, 0.48f, 1f}, Shader.TileMode.CLAMP));
  } else if (state < 0) {
   p.setShader(new LinearGradient(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom,
     new int[]{0x66ff6b6b, 0x28ff3d71, light ? 0xf4ffffff : 0xe01a0a0a}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
  } else if (light) {
   p.setShader(new LinearGradient(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom, new int[]{0xffffffff, 0xf2f6ff, 0xe2eaf6}, null, Shader.TileMode.CLAMP));
  } else {
   p.setShader(new LinearGradient(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom, new int[]{0x3affffff, 0x18ffffff, 0xe00c1416}, null, Shader.TileMode.CLAMP));
  }
  c.drawRoundRect(bodyRect, r, r, p);

  p.setShader(new RadialGradient(cx - 18 * u, bodyRect.top + 8 * u, bodyRect.width() * 0.65f, light ? 0xaaffffff : 0x42ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
  c.drawRoundRect(bodyRect, r, r, p);
  p.setShader(null);

  p.setStyle(Paint.Style.STROKE);
  p.setStrokeWidth((state == 2 ? 2.4f : 1.4f) * u);
  if (state == 2 || style == 1 || style == 4 || style == 5) {
   p.setShader(new LinearGradient(bodyRect.left, bodyRect.top, bodyRect.right, bodyRect.bottom, new int[]{c1, 0xd8ffffff, c2}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
   c.drawRoundRect(bodyRect, r, r, p);
   p.setShader(null);
  } else {
   p.setColor(state < 0 ? 0xffff6b6b : (light ? 0x44000000 : 0x55ffffff));
   c.drawRoundRect(bodyRect, r, r, p);
  }
 }

 public int getOpacity() { return PixelFormat.TRANSLUCENT; }
 public void setAlpha(int a) { p.setAlpha(a); }
 public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
}
