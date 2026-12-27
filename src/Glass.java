package work.hund.one;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;

final class Glass extends LinearLayout {
 int ink, ink2, base, scene, photoDim;
 float shift = 0f;
 boolean gradientOn = true;
 Bitmap photo;
 final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
 final Matrix mat1 = new Matrix();
 final Matrix mat2 = new Matrix();
 Shader skyA, skyB;

 Glass(Context context, int bg, int accent) {
  super(context);
  base = bg;
  ink = accent;
  ink2 = accent;
  photoDim = 135;
  setOrientation(VERTICAL);
  setWillNotDraw(false);
 }

 void update(int bg, int accent, int accent2, int nextScene, Bitmap nextPhoto, int dim, boolean grad) {
  base = bg;
  ink = accent;
  ink2 = accent2;
  scene = nextScene;
  photo = nextPhoto;
  photoDim = dim;
  gradientOn = grad;
  rebuildShader(getWidth(), getHeight());
  invalidate();
 }

 void setShift(float s) {
  shift = s;
  float dx = (float) Math.sin(shift * Math.PI * 2.0) * getWidth() * 0.16f;
  float dy = (float) Math.cos(shift * Math.PI * 2.0) * getHeight() * 0.10f;
  if (skyA != null) { mat1.setTranslate(dx, dy); skyA.setLocalMatrix(mat1); }
  if (skyB != null) { mat2.setTranslate(-dx, -dy); skyB.setLocalMatrix(mat2); }
  invalidate();
 }

 static int alpha(int c, int a) {
  int clamped = Math.max(0, Math.min(255, a));
  return (c & 0xffffff) | (clamped << 24);
 }

 static GradientDrawable surface(int color, int radiusPx, int border, boolean light, int opacityPct) {
  int baseAlpha = Math.max(18, Math.min(220, Math.round(opacityPct * 1.9f)));
  int[] grad;
  if (light) {
   grad = new int[]{
    alpha(0xffffff, Math.min(250, baseAlpha + 140)),
    alpha(0xf2f6ff, Math.min(238, baseAlpha + 110)),
    alpha(0xe8eef9, Math.min(225, baseAlpha + 95))
   };
  } else {
   grad = new int[]{
    alpha(0xffffff, Math.min(62, 18 + opacityPct / 3)),
    alpha(color, Math.min(180, 48 + opacityPct)),
    alpha(0x090e0d, Math.min(238, 165 + (100 - opacityPct) / 2))
   };
  }
  GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, grad);
  d.setCornerRadius(radiusPx);
  d.setStroke(1, border);
  return d;
 }

 static GradientDrawable dualSurface(int c1, int c2, int radiusPx, int border, boolean light, int opacityPct) {
  int a = Math.max(24, Math.min(130, Math.round(opacityPct * 1.15f)));
  GradientDrawable d = new GradientDrawable(
    GradientDrawable.Orientation.TL_BR,
    new int[]{alpha(c1, a), alpha(c2, Math.max(16, a / 2)), light ? 0xddeef4ff : 0xcc0a100e}
  );
  d.setCornerRadius(radiusPx);
  d.setStroke(1, border);
  return d;
 }

 static GradientDrawable pill(int fill, int radiusPx, int strokeColor, int strokePx) {
  GradientDrawable d = new GradientDrawable();
  d.setColor(fill);
  d.setCornerRadius(radiusPx);
  if (strokePx > 0) d.setStroke(strokePx, strokeColor);
  return d;
 }

 private void rebuildShader(int w, int h) {
  if (w < 1 || h < 1) return;
  int[] p1 = new int[]{ink, 0xff00ff88, 0xff38bdf8, 0xff34d399, 0xffa3e635, 0xfffb923c, 0xffa78bfa, ink};
  int[] p2 = new int[]{ink2, 0xff00d4ff, 0xff818cf8, 0xff00e5ff, 0xfffacc15, 0xfff43f5e, 0xff38bdf8, ink2};
  int idx = scene >= 0 && scene < p1.length ? scene : 0;
  int cA = gradientOn ? (idx == 0 ? ink : p1[idx]) : ink;
  int cB = gradientOn ? (idx == 0 ? ink2 : p2[idx]) : ink;
  boolean isLight = base == 0xfff3f6fc;
  int a1 = isLight ? 58 : (scene == 0 ? 78 : 126);
  int a2 = isLight ? 44 : (scene == 0 ? 64 : 92);
  skyA = new RadialGradient(w * 0.82f, h * 0.10f, w * 1.05f, alpha(cA, a1), alpha(cA, 0), Shader.TileMode.CLAMP);
  skyB = new RadialGradient(w * 0.18f, h * 0.82f, w * 0.98f, alpha(cB, a2), alpha(cB, 0), Shader.TileMode.CLAMP);
 }

 protected void onSizeChanged(int w, int h, int ow, int oh) {
  super.onSizeChanged(w, h, ow, oh);
  rebuildShader(w, h);
 }

 protected void onDraw(Canvas c) {
  c.drawColor(base);
  if (scene == 7 && photo != null && !photo.isRecycled()) {
   float scale = Math.max(getWidth() / (float) photo.getWidth(), getHeight() / (float) photo.getHeight());
   float dw = scale * photo.getWidth();
   float dh = scale * photo.getHeight();
   float x = (getWidth() - dw) / 2f;
   float y = (getHeight() - dh) / 2f;
   c.drawBitmap(photo, null, new RectF(x, y, x + dw, y + dh), null);
   if (gradientOn && skyA != null && skyB != null) {
    paint.setAlpha(110);
    paint.setShader(skyA); c.drawPaint(paint);
    paint.setShader(skyB); c.drawPaint(paint);
    paint.setAlpha(255);
    paint.setShader(null);
   }
   c.drawColor(base == 0xfff3f6fc ? alpha(0xffffff, photoDim) : alpha(0x000000, photoDim));
   return;
  }
  if (skyA != null && skyB != null) {
   paint.setShader(skyA); c.drawPaint(paint);
   paint.setShader(skyB); c.drawPaint(paint);
   paint.setShader(null);
  }
  if (base != Color.BLACK) {
   paint.setStyle(Paint.Style.STROKE);
   paint.setStrokeWidth(1.2f);
   paint.setColor(alpha(ink, 18));
   float cx = getWidth() * 0.5f;
   float cy = getHeight() * 0.28f;
   for (int i = 0; i < 3; i++) {
    c.drawCircle(cx, cy, getWidth() * (0.42f + i * 0.14f), paint);
   }
   paint.setStyle(Paint.Style.FILL);
  }
 }
}
