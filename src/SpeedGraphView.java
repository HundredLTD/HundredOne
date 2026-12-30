package work.hund.one;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Лёгкий живой график скорости (кольцевой буфер 32 точки, 0 аллокаций на кадр) */
final class SpeedGraphView extends View {
 private static final int N = 32;
 private final long[] samples = new long[N];
 private int head = 0;
 private int accent = 0xff58efb9, accent2 = 0xff00d4ff;
 private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Path linePath = new Path();
 private final Path fillPath = new Path();
 private Shader fillShader;

 SpeedGraphView(Context ctx, int a1, int a2) {
  super(ctx);
  accent = a1; accent2 = a2;
  line.setStyle(Paint.Style.STROKE);
  line.setStrokeWidth(3.5f);
  line.setStrokeCap(Paint.Cap.ROUND);
  line.setStrokeJoin(Paint.Join.ROUND);
  fill.setStyle(Paint.Style.FILL);
 }

 void setColors(int a1, int a2) {
  accent = a1; accent2 = a2;
  if (getHeight() > 0) {
   fillShader = new LinearGradient(0, 0, 0, getHeight(), Glass.alpha(accent, 90), Glass.alpha(accent2, 0), Shader.TileMode.CLAMP);
  }
  invalidate();
 }

 void push(long bytesPerSec) {
  samples[head] = Math.max(0, bytesPerSec);
  head = (head + 1) % N;
  invalidate();
 }

 protected void onSizeChanged(int w, int h, int ow, int oh) {
  fillShader = new LinearGradient(0, 0, 0, h, Glass.alpha(accent, 90), Glass.alpha(accent2, 0), Shader.TileMode.CLAMP);
 }

 protected void onDraw(Canvas c) {
  float w = getWidth(), h = getHeight();
  if (w < 10 || h < 10) return;
  long max = 1024;
  for (int i = 0; i < N; i++) if (samples[i] > max) max = samples[i];
  float stepX = w / (float) (N - 1);
  linePath.reset();
  fillPath.reset();
  fillPath.moveTo(0, h);
  for (int i = 0; i < N; i++) {
   long v = samples[(head + i) % N];
   float x = i * stepX;
   float y = h - 4f - (v / (float) max) * (h - 10f);
   if (i == 0) linePath.moveTo(x, y); else linePath.lineTo(x, y);
   fillPath.lineTo(x, y);
  }
  fillPath.lineTo(w, h);
  fillPath.close();
  fill.setShader(fillShader);
  c.drawPath(fillPath, fill);
  line.setColor(accent);
  c.drawPath(linePath, line);
 }
}
