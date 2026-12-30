package work.hund.one;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** Палитра цветов: квадрат SV, полоса Hue, RGB + Alpha (прозрачность 0–255) и HEX */
final class ColorPicker {
 interface OnPick { void picked(int color); }

 static void show(Context ctx, String title, int initialColor, int bg, int text, int dim, int accent, boolean light, final OnPick onPick) {
  final int[] cur = new int[]{initialColor};
  final float[] hsv = new float[3];
  Color.colorToHSV(cur[0] | 0xff000000, hsv);

  final Sheet sh = new Sheet(ctx, title, bg, text, dim, accent, light);
  final int dp1 = sh.dp(1);

  final CheckerPreview preview = new CheckerPreview(ctx, cur[0], sh.dp(16), light ? 0x33000000 : 0x44ffffff);
  preview.setLayoutParams(new LinearLayout.LayoutParams(-1, sh.dp(46)));
  ((LinearLayout.LayoutParams) preview.getLayoutParams()).bottomMargin = sh.dp(10);
  sh.content.addView(preview);

  final SvView sv = new SvView(ctx, hsv);
  final HueView hue = new HueView(ctx, hsv);
  final SeekBar rBar = makeBar(ctx, 0xffff5252, Color.red(cur[0]));
  final SeekBar gBar = makeBar(ctx, 0xff00e676, Color.green(cur[0]));
  final SeekBar bBar = makeBar(ctx, 0xff40c4ff, Color.blue(cur[0]));
  final SeekBar aBar = makeBar(ctx, 0xffffffff, Color.alpha(cur[0]));
  final TextView rLbl = makeLbl(ctx, text, "R: " + Color.red(cur[0]));
  final TextView gLbl = makeLbl(ctx, text, "G: " + Color.green(cur[0]));
  final TextView bLbl = makeLbl(ctx, text, "B: " + Color.blue(cur[0]));
  final TextView aLbl = makeLbl(ctx, text, "A: " + Color.alpha(cur[0]));

  final EditText hexIn = new EditText(ctx);
  hexIn.setText(toHex(cur[0]));
  hexIn.setHint("#AARRGGBB или 255 255 255 180");
  hexIn.setHintTextColor(Glass.alpha(dim, 160));
  hexIn.setTextColor(text);
  hexIn.setTextSize(14);
  hexIn.setSingleLine();
  hexIn.setInputType(InputType.TYPE_CLASS_TEXT);
  hexIn.setPadding(sh.dp(12), sh.dp(10), sh.dp(12), sh.dp(10));
  GradientDrawable hBg = new GradientDrawable();
  hBg.setColor(light ? 0x12000000 : 0x1affffff);
  hBg.setCornerRadius(sh.dp(12));
  hexIn.setBackground(hBg);

  final boolean[] lock = new boolean[]{false};
  final Runnable syncUi = new Runnable() {
   public void run() {
    lock[0] = true;
    int c = cur[0];
    preview.color = c;
    preview.invalidate();
    rBar.setProgress(Color.red(c));
    gBar.setProgress(Color.green(c));
    bBar.setProgress(Color.blue(c));
    aBar.setProgress(Color.alpha(c));
    rLbl.setText("R: " + Color.red(c));
    gLbl.setText("G: " + Color.green(c));
    bLbl.setText("B: " + Color.blue(c));
    aLbl.setText("A: " + Color.alpha(c));
    hexIn.setText(toHex(c));
    sv.invalidate();
    hue.invalidate();
    lock[0] = false;
   }
  };

  sv.onChange = new Runnable() {
   public void run() { cur[0] = Color.HSVToColor(aBar.getProgress(), hsv); syncUi.run(); }
  };
  hue.onChange = new Runnable() {
   public void run() { cur[0] = Color.HSVToColor(aBar.getProgress(), hsv); syncUi.run(); }
  };

  SeekBar.OnSeekBarChangeListener argbListener = new SeekBar.OnSeekBarChangeListener() {
   public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
    if (!fromUser || lock[0]) return;
    cur[0] = Color.argb(aBar.getProgress(), rBar.getProgress(), gBar.getProgress(), bBar.getProgress());
    Color.colorToHSV(cur[0] | 0xff000000, hsv);
    syncUi.run();
   }
   public void onStartTrackingTouch(SeekBar sb) {}
   public void onStopTrackingTouch(SeekBar sb) {}
  };
  rBar.setOnSeekBarChangeListener(argbListener);
  gBar.setOnSeekBarChangeListener(argbListener);
  bBar.setOnSeekBarChangeListener(argbListener);
  aBar.setOnSeekBarChangeListener(argbListener);

  sh.content.addView(sv, lpWithBottom(-1, sh.dp(135), sh.dp(10)));
  sh.content.addView(hue, lpWithBottom(-1, sh.dp(24), sh.dp(10)));

  LinearLayout presets = new LinearLayout(ctx);
  int[] swatches = new int[]{0xff00ff88, 0xff58efb9, 0xff00e5ff, 0xff38bdf8, 0xffa78bfa, 0xfff472b6, 0xfffb923c, 0xfffacc15, 0xffffffff, 0xff000000};
  for (final int sw : swatches) {
   View dot = new View(ctx);
   GradientDrawable d = new GradientDrawable();
   d.setShape(GradientDrawable.OVAL);
   d.setColor(sw);
   d.setStroke(dp1, light ? 0x33000000 : 0x55ffffff);
   dot.setBackground(d);
   dot.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) {
     cur[0] = Glass.alpha(sw, aBar.getProgress());
     Color.colorToHSV(sw, hsv);
     syncUi.run();
    }
   });
   LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, sh.dp(24), 1f);
   dlp.setMargins(sh.dp(2), 0, sh.dp(2), 0);
   presets.addView(dot, dlp);
  }
  sh.content.addView(presets, lpWithBottom(-1, sh.dp(24), sh.dp(10)));

  int[] hist = loadHistory(ctx);
  if (hist.length > 0) {
   LinearLayout hRow = new LinearLayout(ctx);
   for (final int hw : hist) {
    View dot = new View(ctx);
    GradientDrawable d = new GradientDrawable();
    d.setShape(GradientDrawable.OVAL);
    d.setColor(hw);
    d.setStroke(dp1, light ? 0x33000000 : 0x55ffffff);
    dot.setBackground(d);
    dot.setOnClickListener(new View.OnClickListener() {
     public void onClick(View v) { cur[0] = hw; Color.colorToHSV(hw | 0xff000000, hsv); syncUi.run(); }
    });
    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(sh.dp(22), sh.dp(22));
    dlp.rightMargin = sh.dp(6);
    hRow.addView(dot, dlp);
   }
   sh.content.addView(hRow, lpWithBottom(-1, sh.dp(24), sh.dp(10)));
  }
  sh.content.addView(row(ctx, rLbl, rBar));
  sh.content.addView(row(ctx, gLbl, gBar));
  sh.content.addView(row(ctx, bLbl, bBar));
  sh.content.addView(row(ctx, aLbl, aBar));

  LinearLayout hexRow = new LinearLayout(ctx);
  hexRow.setGravity(Gravity.CENTER_VERTICAL);
  hexRow.addView(hexIn, new LinearLayout.LayoutParams(0, -2, 1f));
  hexRow.addView(new View(ctx), new LinearLayout.LayoutParams(sh.dp(8), 1));
  TextView applyHex = new TextView(ctx);
  applyHex.setText("ОК");
  applyHex.setTextColor(light ? Color.WHITE : 0xff05140e);
  applyHex.setTextSize(13);
  applyHex.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  applyHex.setPadding(sh.dp(14), sh.dp(10), sh.dp(14), sh.dp(10));
  GradientDrawable ab = new GradientDrawable();
  ab.setColor(accent | 0xff000000);
  ab.setCornerRadius(sh.dp(12));
  applyHex.setBackground(ab);
  applyHex.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) {
    Integer parsed = parseColorText(hexIn.getText().toString());
    if (parsed != null) {
     cur[0] = parsed;
     Color.colorToHSV(cur[0] | 0xff000000, hsv);
     syncUi.run();
    } else {
     Toast.makeText(ctx, "Формат: #RRGGBB, #AARRGGBB или 255 255 255 180", Toast.LENGTH_SHORT).show();
    }
   }
  });
  hexRow.addView(applyHex);
  sh.content.addView(hexRow, lpWithBottom(-1, -2, sh.dp(12)));

  sh.button("Применить цвет", true, new Runnable() {
   public void run() {
    Integer typed = parseColorText(hexIn.getText().toString());
    int chosen = typed != null ? typed : cur[0];
    saveHistory(ctx, chosen);
    onPick.picked(chosen);
   }
  });
  sh.show();
 }

  private static int[] loadHistory(Context ctx) {
  String s = ctx.getSharedPreferences("private", 0).getString("color_hist", "");
  if (s.isEmpty()) return new int[0];
  String[] parts = s.split(",");
  int[] out = new int[parts.length];
  int k = 0;
  for (String x : parts) { try { out[k++] = (int) Long.parseLong(x.trim(), 16); } catch (Exception ignored) {} }
  int[] res = new int[k];
  System.arraycopy(out, 0, res, 0, k);
  return res;
 }
 private static void saveHistory(Context ctx, int color) {
  int[] prev = loadHistory(ctx);
  StringBuilder sb = new StringBuilder(Integer.toHexString(color));
  int n = 1;
  for (int c : prev) {
   if (c == color || n >= 8) continue;
   sb.append(',').append(Integer.toHexString(c));
   n++;
  }
  ctx.getSharedPreferences("private", 0).edit().putString("color_hist", sb.toString()).apply();
 }

 static Integer parseColorText(String raw) {
  if (raw == null) return null;
  String s = raw.trim();
  if (s.startsWith("#")) s = s.substring(1);
  if (s.matches("[0-9a-fA-F]{6}")) return 0xff000000 | Integer.parseInt(s, 16);
  if (s.matches("[0-9a-fA-F]{8}")) return (int) Long.parseLong(s, 16);
  String[] parts = s.split("[\\s,;]+");
  if (parts.length == 3 || parts.length == 4) {
   try {
    int r = clamp255(Integer.parseInt(parts[0]));
    int g = clamp255(Integer.parseInt(parts[1]));
    int b = clamp255(Integer.parseInt(parts[2]));
    int a = parts.length == 4 ? clamp255(Integer.parseInt(parts[3])) : 255;
    return Color.argb(a, r, g, b);
   } catch (Exception e) { return null; }
  }
  return null;
 }

 private static int clamp255(int v) { return Math.max(0, Math.min(255, v)); }

 static String toHex(int color) {
  if (Color.alpha(color) == 255) {
   return String.format(Locale.ROOT, "#%02X%02X%02X", Color.red(color), Color.green(color), Color.blue(color));
  }
  return String.format(Locale.ROOT, "#%02X%02X%02X%02X", Color.alpha(color), Color.red(color), Color.green(color), Color.blue(color));
 }

 private static LinearLayout.LayoutParams lpWithBottom(int w, int h, int b) {
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
  lp.bottomMargin = b;
  return lp;
 }

 private static SeekBar makeBar(Context ctx, int color, int val) {
  SeekBar b = new SeekBar(ctx);
  b.setMax(255);
  b.setProgress(val);
  b.setProgressTintList(ColorStateList.valueOf(color));
  b.setThumbTintList(ColorStateList.valueOf(color));
  return b;
 }

 private static TextView makeLbl(Context ctx, int color, String t) {
  TextView tv = new TextView(ctx);
  tv.setText(t);
  tv.setTextColor(color);
  tv.setTextSize(12);
  tv.setWidth(Math.round(ctx.getResources().getDisplayMetrics().density * 52));
  return tv;
 }

 private static LinearLayout row(Context ctx, TextView lbl, SeekBar bar) {
  LinearLayout r = new LinearLayout(ctx);
  r.setGravity(Gravity.CENTER_VERTICAL);
  r.addView(lbl);
  r.addView(bar, new LinearLayout.LayoutParams(0, -2, 1f));
  return r;
 }

 static final class CheckerPreview extends View {
  int color;
  final float radius;
  final int strokeColor;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Path clip = new Path();

  CheckerPreview(Context ctx, int c, float r, int strokeColor) {
   super(ctx);
   this.color = c;
   this.radius = r;
   this.strokeColor = strokeColor;
   stroke.setStyle(Paint.Style.STROKE);
   stroke.setStrokeWidth(2f);
   stroke.setColor(strokeColor);
  }

  BitmapShader checker;
  protected void onDraw(Canvas c) {
   float w = getWidth(), h = getHeight();
   if (checker == null) {
    Bitmap tile = Bitmap.createBitmap(new int[]{0xff444444, 0xff777777, 0xff777777, 0xff444444}, 2, 2, Bitmap.Config.ARGB_8888);
    checker = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
    Matrix m = new Matrix();
    m.setScale(10f, 10f);
    checker.setLocalMatrix(m);
   }
   p.setShader(checker);
   c.drawRoundRect(0, 0, w, h, radius, radius, p);
   p.setShader(null);
   p.setColor(color);
   c.drawRoundRect(0, 0, w, h, radius, radius, p);
   c.drawRoundRect(1, 1, w - 1, h - 1, radius, radius, stroke);
  }
 }

 static final class SvView extends View {
  final float[] hsv;
  Runnable onChange;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
  SvView(Context ctx, float[] hsv) { super(ctx); this.hsv = hsv; ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(5f); ring.setColor(Color.WHITE); }
  Shader valShader, satShader;
  float lastHue = -1;
  protected void onSizeChanged(int w, int h, int ow, int oh) {
   valShader = new LinearGradient(0, 0, 0, h, 0x00000000, Color.BLACK, Shader.TileMode.CLAMP);
   satShader = null;
  }
  protected void onDraw(Canvas c) {
   float w = getWidth(), h = getHeight();
   if (satShader == null || lastHue != hsv[0]) {
    lastHue = hsv[0];
    satShader = new LinearGradient(0, 0, w, 0, Color.WHITE, Color.HSVToColor(new float[]{hsv[0], 1f, 1f}), Shader.TileMode.CLAMP);
   }
   p.setShader(satShader);
   c.drawRoundRect(0, 0, w, h, 24, 24, p);
   p.setShader(valShader);
   c.drawRoundRect(0, 0, w, h, 24, 24, p);
   p.setShader(null);
   c.drawCircle(hsv[1] * w, (1f - hsv[2]) * h, 14, ring);
  }
  public boolean onTouchEvent(MotionEvent e) {
   if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE) {
    getParent().requestDisallowInterceptTouchEvent(true);
    hsv[1] = Math.max(0f, Math.min(1f, e.getX() / Math.max(1, getWidth())));
    hsv[2] = Math.max(0f, Math.min(1f, 1f - e.getY() / Math.max(1, getHeight())));
    if (onChange != null) onChange.run();
    return true;
   }
   return super.onTouchEvent(e);
  }
 }

 static final class HueView extends View {
  final float[] hsv;
  Runnable onChange;
  final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
  HueView(Context ctx, float[] hsv) { super(ctx); this.hsv = hsv; ring.setStyle(Paint.Style.STROKE); ring.setStrokeWidth(5f); ring.setColor(Color.WHITE); }
  Shader hueShader;
  protected void onSizeChanged(int w, int h, int ow, int oh) {
   int[] cols = new int[]{0xffff0000, 0xffffff00, 0xff00ff00, 0xff00ffff, 0xff0000ff, 0xffff00ff, 0xffff0000};
   hueShader = new LinearGradient(0, 0, w, 0, cols, null, Shader.TileMode.CLAMP);
  }
  protected void onDraw(Canvas c) {
   float w = getWidth(), h = getHeight();
   p.setShader(hueShader);
   c.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, p);
   p.setShader(null);
   float x = (hsv[0] / 360f) * w;
   c.drawCircle(Math.max(h / 2f, Math.min(w - h / 2f, x)), h / 2f, h * 0.42f, ring);
  }
  public boolean onTouchEvent(MotionEvent e) {
   if (e.getActionMasked() == MotionEvent.ACTION_DOWN || e.getActionMasked() == MotionEvent.ACTION_MOVE) {
    getParent().requestDisallowInterceptTouchEvent(true);
    hsv[0] = Math.max(0f, Math.min(360f, (e.getX() / Math.max(1, getWidth())) * 360f));
    if (onChange != null) onChange.run();
    return true;
   }
   return super.onTouchEvent(e);
  }
 }
}
