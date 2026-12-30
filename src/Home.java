package work.hund.one;
import android.Manifest;
import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.*;
import android.view.animation.OvershootInterpolator;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import libv2ray.Libv2ray;
import org.json.*;

public class Home extends Activity {
 int ACCENT = 0xff58efb9, ACCENT2 = 0xff00d4ff, TEXT = 0xfff0f7f5, DIM = 0xff9bb5b0, BG = 0xff050908, CARD = 0xff101a17;
 Typeface customFont;
 boolean isEn;
 boolean LIGHT = false;
 SharedPreferences store;
 JSONArray profiles = new JSONArray();
 Library lib;
 int tab, index, radius, buttonRadius, glassOpacity, fontIndex, scalePct, animLevel;
 boolean compact, busy, waiting, stars, sort, expanded;
 long[] times;
 String query = "", settingsQuery = "";
 float swX, swY;
 boolean swActive;
 int total;
 final AtomicInteger completed = new AtomicInteger();
 final Handler timer = new Handler(Looper.getMainLooper());
 final ExecutorService pool = Executors.newFixedThreadPool(4);
 final Map<Integer, TextView> pingBadges = new HashMap<Integer, TextView>();
 volatile ExecutorService activePingPool;
 Updater.Info readyUpdateInfo;
 String lastCrashText = "";
 Runnable searchTask;

 Glass root;
 ScrollView scroll;
 LinearLayout body, nav;
 FrameLayout powerBox;
 ImageView powerIcon;
 TextView powerLabel, statusText, speedText, busyBanner;
 Lens currentLens;
 ValueAnimator pulseAnim, gradAnim;
 SpeedGraphView speedGraph;
 boolean appUnlocked = false;
 long lastPauseMs = 0;
 float curPulse, curSpin;
 long lastBgShift;
 Bitmap cachedPhoto;
 int lastPowerState = -99, lastPowerAccent = -1;

 int dp(int n) { return Math.round(getResources().getDisplayMetrics().density * n); }

 Typeface font(boolean bold) {
  if (fontIndex == 4 && customFont != null) {
   return Typeface.create(customFont, bold ? Typeface.BOLD : Typeface.NORMAL);
  }
  String family = new String[]{"sans-serif", "sans-serif-medium", "monospace", "serif", "sans-serif"}[Math.max(0, Math.min(4, fontIndex))];
  return Typeface.create(family, bold ? Typeface.BOLD : Typeface.NORMAL);
 }
 String tr(String ru, String en) { return isEn ? en : ru; }

 String genSecurePass(int len) {
  final String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
  java.security.SecureRandom rnd = new java.security.SecureRandom();
  StringBuilder sb = new StringBuilder(len);
  for (int i = 0; i < len; i++) sb.append(chars.charAt(rnd.nextInt(chars.length())));
  return sb.toString();
 }

 String getStableHwid() {
  String aid = "";
  try {
   aid = android.provider.Settings.Secure.getString(getContentResolver(), android.provider.Settings.Secure.ANDROID_ID);
  } catch (Exception ignored) {}
  if (aid == null || aid.trim().isEmpty() || "9774d56d682e549c".equals(aid)) {
   String saved = store.getString("id", "");
   if (saved.isEmpty()) {
    saved = UUID.randomUUID().toString();
    store.edit().putString("id", saved).apply();
   }
   return saved;
  }
  try {
   java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
   byte[] dig = md.digest(("hundredone:hwid:" + getPackageName() + ":" + aid).getBytes("UTF-8"));
   StringBuilder hex = new StringBuilder(32);
   for (int i = 0; i < 16; i++) {
    String hx = Integer.toHexString(dig[i] & 0xff);
    if (hx.length() == 1) hex.append('0');
    hex.append(hx);
   }
   String out = hex.substring(0, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12, 16) + "-" + hex.substring(16, 20) + "-" + hex.substring(20, 32);
   if (!out.equals(store.getString("id", ""))) store.edit().putString("id", out).apply();
   return out;
  } catch (Exception e) {
   return aid;
  }
 }

 void installCrashCatcher() {
  final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
  Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
   public void uncaughtException(Thread t, Throwable e) {
    try {
     java.io.StringWriter sw = new java.io.StringWriter();
     e.printStackTrace(new java.io.PrintWriter(sw));
     try (java.io.FileOutputStream fos = openFileOutput("crash_last.txt", MODE_PRIVATE)) {
      fos.write(sw.toString().getBytes("UTF-8"));
     }
    } catch (Exception ignored) {}
    if (prev != null) prev.uncaughtException(t, e);
   }
  });
 }

 int interval(JSONObject sub) {
  JSONObject meta = sub.optJSONObject("meta");
  return store.getInt("interval", meta == null ? 1 : meta.optInt("hours", 1));
 }

 void applyTheme() {
  int theme = Math.max(0, Math.min(3, store.getInt("theme", 1)));
  LIGHT = theme == 3;
  BG = new int[]{0xff071318, 0xff000000, 0xff110e1f, 0xfff3f6fc}[theme];
  CARD = new int[]{0xff102229, 0xff111615, 0xff1e1833, 0xffffffff}[theme];
  TEXT = LIGHT ? 0xff152033 : 0xfff4faf8;
  DIM = LIGHT ? 0xff4b5e76 : 0xff9bb5b0;
  int[] darkAcc = new int[]{0xff58efb9, 0xff00ff88, 0xff38bdf8, 0xffc084fc, 0xfffb7185, 0xfffbbf24, 0xffe2e8f0};
  int[] lightAcc = new int[]{0xff007a5a, 0xff008744, 0xff0284c7, 0xff7c3aed, 0xffe11d48, 0xffd97706, 0xff334155};
  int accIdx = Math.max(0, Math.min(6, store.getInt("accent", 0)));
  ACCENT = (LIGHT ? lightAcc : darkAcc)[accIdx];
  int[] darkAcc2 = new int[]{0xff00d4ff, 0xff00e5ff, 0xff818cf8, 0xfff472b6, 0xfffbbf24, 0xfff43f5e, 0xff94a3b8};
  ACCENT2 = store.contains("custom_accent2") ? store.getInt("custom_accent2", darkAcc2[accIdx]) : darkAcc2[accIdx];
  if (store.contains("custom_accent")) ACCENT = store.getInt("custom_accent", ACCENT);
  if (store.contains("custom_bg")) BG = store.getInt("custom_bg", BG);
  if (store.contains("custom_card")) CARD = store.getInt("custom_card", CARD);
  if (store.contains("custom_text")) TEXT = store.getInt("custom_text", TEXT);
  compact = store.getBoolean("compact", false);
  radius = store.getInt("corners", 22);
  buttonRadius = store.getInt("shape", 100);
  glassOpacity = store.getInt("glass_opacity", 38);
  isEn = store.getInt("lang", 0) == 1;
  fontIndex = Math.max(0, Math.min(4, store.getInt("font", 1)));
  if (fontIndex == 4 && customFont == null) {
   File ff = new File(getFilesDir(), "custom_font.ttf");
   if (ff.exists() && ff.length() > 1000) {
    try { customFont = Typeface.createFromFile(ff); } catch (Exception e) { fontIndex = 1; }
   } else fontIndex = 1;
  }
  scalePct = store.getInt("scale", 100);
  animLevel = store.getInt("anim_level", 2);

  if (store.getBoolean("flag_secure", false)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);

  getWindow().setNavigationBarColor(Color.TRANSPARENT);
  getWindow().setStatusBarColor(Color.TRANSPARENT);
  int vis = getWindow().getDecorView().getSystemUiVisibility();
  if (LIGHT) vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
  else vis &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  getWindow().getDecorView().setSystemUiVisibility(vis);

  int bgIdx = Math.max(0, Math.min(7, store.getInt("background", 1)));
  if (bgIdx == 7) {
   if (cachedPhoto == null || cachedPhoto.isRecycled()) {
    File pf = new File(getFilesDir(), "back.jpg");
    if (pf.exists()) {
     BitmapFactory.Options opts = new BitmapFactory.Options();
     opts.inPreferredConfig = Bitmap.Config.RGB_565;
     cachedPhoto = BitmapFactory.decodeFile(pf.getPath(), opts);
    }
   }
  } else if (cachedPhoto != null) {
   if (root != null) root.photo = null;
   cachedPhoto.recycle();
   cachedPhoto = null;
  }
  if (root != null) { root.update(BG, ACCENT, ACCENT2, bgIdx, cachedPhoto, store.getInt("photo_dim", 135), store.getBoolean("gradient_flow", true), store.getInt("scene", 0), store.getInt("scene_density", 1)); root.requestLayout(); root.invalidate(); }
 }

 void bounce(final View v) {
  if (animLevel == 0) return;
  v.animate().cancel();
  v.setScaleX(0.94f);
  v.setScaleY(0.94f);
  v.animate().scaleX(1f).scaleY(1f).setDuration(220)
   .setInterpolator(new OvershootInterpolator(2.2f)).start();
 }

 public boolean dispatchTouchEvent(MotionEvent ev) {
  if (store != null && store.getBoolean("swipe_tabs", true) && body != null) {
   int act = ev.getActionMasked();
   if (act == MotionEvent.ACTION_DOWN) {
    swX = ev.getX();
    swY = ev.getY();
    swActive = true;
   } else if (act == MotionEvent.ACTION_MOVE && swActive) {
    float dx = ev.getX() - swX;
    float dy = ev.getY() - swY;
    if (Math.abs(dy) > dp(22) && Math.abs(dy) > Math.abs(dx)) {
     swActive = false;
     if (body.getTranslationX() != 0f) body.animate().translationX(0f).setDuration(140).start();
    } else if (Math.abs(dx) > dp(36) && Math.abs(dx) > Math.abs(dy) * 1.6f) {
     body.setTranslationX(dx * 0.18f);
    }
   } else if ((act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) && swActive) {
    swActive = false;
    float dx = ev.getX() - swX;
    float dy = ev.getY() - swY;
    if (act == MotionEvent.ACTION_UP && Math.abs(dx) > dp(72) && Math.abs(dx) > Math.abs(dy) * 1.7f) {
     int nextTab = dx < 0 ? tab + 1 : tab - 1;
     if (nextTab >= 0 && nextTab <= 3) {
      body.setTranslationX(0f);
      page(nextTab);
      return true;
     }
    }
    if (body.getTranslationX() != 0f) body.animate().translationX(0f).setDuration(160).start();
   }
  }
  return super.dispatchTouchEvent(ev);
 }

 public void onCreate(Bundle b) {
  super.onCreate(b);
  store = getSharedPreferences("private", 0);
  installCrashCatcher();
  Profiles.deviceOs = "Android";
  Profiles.verOs = Build.VERSION.RELEASE == null ? "" : Build.VERSION.RELEASE.replaceAll("[^\\x20-\\x7E]", "").trim();
  String _mfg = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
  String _mdl = Build.MODEL == null ? "" : Build.MODEL.trim();
  String _full = _mdl.toLowerCase(Locale.ROOT).startsWith(_mfg.toLowerCase(Locale.ROOT)) ? _mdl : (_mfg + " " + _mdl).trim();
  Profiles.deviceModel = _full.replaceAll("[^\\x20-\\x7E]", "").trim();

  try {
   lib = new Library(store.getString("library", "[]"), store.getInt("active", 0));
   if (!store.contains("library") && store.getBoolean("paired", false)) {
    lib.put(store.getString("url", ""), new JSONArray(store.getString("profiles", "[]")), true);
    lib.current().put("index", store.getInt("index", 0)).put("auto", false);
    save();
   }
  } catch (Exception e) {
   toast("Не удалось прочитать профили");
   finish();
   return;
  }

  root = new Glass(this, BG, ACCENT);
  applyTheme();
  root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
   public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
    v.setPadding(dp(12), Math.max(dp(10), in.getSystemWindowInsetTop() + dp(4)), dp(12), in.getSystemWindowInsetBottom() + dp(10));
    return in;
   }
  });

  FrameLayout stack = new FrameLayout(this);
  scroll = new ScrollView(this);
  scroll.setVerticalScrollBarEnabled(false);
  scroll.setClipToPadding(false);
  body = new LinearLayout(this);
  body.setOrientation(LinearLayout.VERTICAL);
  body.setGravity(Gravity.CENTER_HORIZONTAL);
  body.setPadding(0, 0, 0, dp(98));
  scroll.addView(body, new FrameLayout.LayoutParams(-1, -2));
  stack.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

  nav = new LinearLayout(this);
  nav.setOrientation(LinearLayout.HORIZONTAL);
  nav.setGravity(Gravity.CENTER_VERTICAL);
  nav.setPadding(dp(6), dp(6), dp(6), dp(6));
  FrameLayout.LayoutParams navLp = new FrameLayout.LayoutParams(-1, dp(68), Gravity.BOTTOM);
  navLp.setMargins(dp(4), 0, dp(4), dp(2));
  stack.addView(nav, navLp);

  root.addView(stack, new LinearLayout.LayoutParams(-1, 0, 1f));
  setContentView(root);

  page(b == null ? 0 : b.getInt("tab", 0));
  handleDeepLink(getIntent());
  if (b == null && lib.current() != null) {
   final JSONObject curSub = lib.current();
   root.postDelayed(new Runnable() {
    public void run() {
     if (isDestroyed()) return;
     if (curSub.optBoolean("update_on_open", false) && !curSub.optString("url", "").startsWith("manual://")) fetch(null, lib.active);
     if (curSub.optBoolean("ping_on_open", false) && profiles.length() > 0 && !busy) probe(false);
     if (curSub.optBoolean("connect_on_open", false) && Tunnel.state <= 0 && profiles.length() > 0) authorize();
    }
   }, 900);
  }
  if (b == null && store.getBoolean("auto_update", true)) {
   root.postDelayed(new Runnable() { public void run() { if (!isDestroyed()) checkUpdate(false); } }, 1200);
  }

  if (b == null && lib.current() != null && !lib.current().optString("url", "").startsWith("manual://") && Tunnel.state <= 0 && interval(lib.current()) > 0 &&
      (!lib.current().has("meta") || System.currentTimeMillis() - lib.current().optLong("updated") >= interval(lib.current()) * 3600000L)) {
   root.post(new Runnable() {
    public void run() { if (!isDestroyed()) fetch(null, lib.active); }
   });
  }
 }

 void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

 void save() {
  store.edit().putString("library", new JSONArray(lib.items).toString()).putInt("active", lib.active)
   .remove("profiles").remove("url").remove("index").apply();
 }

 void field(JSONObject obj, String key, Object value) {
  try { obj.put(key, value); save(); } catch (JSONException e) { toast("Ошибка сохранения"); }
 }

 GradientDrawable panel(boolean selected) {
  int level = store.getInt("glass", 1);
  int r = dp(radius);
  if (level == 0) {
   return Glass.pill(selected ? Glass.alpha(ACCENT, LIGHT ? 38 : 48) : CARD, r,
     selected ? Glass.alpha(ACCENT, 175) : (LIGHT ? 0x1a000000 : 0x22ffffff), dp(1));
  }
  int border = selected ? Glass.alpha(ACCENT, 195) : (LIGHT ? 0x28000000 : 0x38ffffff);
  int fill = selected ? Glass.alpha(ACCENT, 95) : CARD;
  if (selected && store.getBoolean("gradient_flow", true)) {
   return Glass.dualSurface(ACCENT, ACCENT2, r, border, LIGHT, level == 2 ? Math.min(85, glassOpacity + 18) : glassOpacity);
  }
  return Glass.surface(fill, r, border, LIGHT, level == 2 ? Math.min(85, glassOpacity + 18) : glassOpacity);
 }

 void rebuildNav() {
  nav.removeAllViews();
  boolean floating = store.getBoolean("floating", true);
  FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) nav.getLayoutParams();
  lp.setMargins(floating ? dp(4) : 0, 0, floating ? dp(4) : 0, floating ? dp(2) : 0);
  nav.setLayoutParams(lp);
  // Контрастная стеклянная подложка, чтобы все 4 кнопки было отлично видно на любом фоне!
  nav.setBackground(floating
    ? Glass.pill(LIGHT ? 0xf5ffffff : 0xf0111917, dp(30), LIGHT ? 0x2c000000 : 0x4dffffff, dp(1))
    : Glass.pill(LIGHT ? 0xf8ffffff : 0xf5101514, dp(10), LIGHT ? 0x22000000 : 0x2affffff, dp(1)));
  nav.setElevation(floating ? dp(14) : dp(2));
  nav.setVisibility(View.VISIBLE);

  String[] labels = isEn ? new String[]{"Home", "Servers", "Subs", "Settings"} : new String[]{"Главная", "Серверы", "Подписки", "Настройки"};
  int[] icons = new int[]{Symbol.POWER, Symbol.GLOBE, Symbol.CARD, Symbol.SLIDERS};
  int inactiveColor = LIGHT ? 0xff2c3d52 : 0xdcebf7f4;
  for (int i = 0; i < 4; i++) {
   final int k = i;
   boolean on = k == tab;
   final LinearLayout item = new LinearLayout(this);
   item.setOrientation(LinearLayout.VERTICAL);
   item.setGravity(Gravity.CENTER);
   if (on) {
    item.setBackground(Glass.pill(Glass.alpha(ACCENT, LIGHT ? 38 : 56), dp(24), Glass.alpha(ACCENT, 190), dp(1)));
   }
   ImageView iv = new ImageView(this);
   iv.setImageDrawable(new Symbol(icons[i], on ? ACCENT : inactiveColor, dp(23)));
   item.addView(iv, new LinearLayout.LayoutParams(dp(23), dp(23)));
   TextView tv = new TextView(this);
   tv.setText(labels[i]);
   tv.setTextSize(11 * scalePct / 100f);
   tv.setTextColor(on ? ACCENT : inactiveColor);
   tv.setTypeface(font(on));
   tv.setPadding(0, dp(3), 0, 0);
   item.addView(tv, new LinearLayout.LayoutParams(-2, -2));
   item.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) {
     bounce(item);
     if (tab != k) page(k); else if (scroll != null) scroll.smoothScrollTo(0, 0);
    }
   });
   nav.addView(item, new LinearLayout.LayoutParams(0, -1, 1f));
  }
 }

 void page(int next) {
  int prev = tab;
  tab = next;
  if (prev != next && animLevel > 0 && ValueAnimator.areAnimatorsEnabled()) {
   int effect = store.getInt("effect", 3);
   body.animate().cancel();
   if (effect == 1) {
    body.setAlpha(0f);
    body.setTranslationX(0);
    body.setTranslationY(0);
    body.animate().alpha(1f).setDuration(220).start();
   } else if (effect == 2) {
    body.setAlpha(0.35f);
    body.setTranslationX(dp(next > prev ? 34 : -34));
    body.setTranslationY(0);
    body.animate().translationX(0).alpha(1f).setDuration(230).start();
   } else if (effect == 3) {
    body.setAlpha(0f);
    body.setTranslationX(0);
    body.setTranslationY(dp(18));
    body.animate().translationY(0).alpha(1f).setDuration(280)
     .setInterpolator(new OvershootInterpolator(1.1f)).start();
   }
  }
  powerBox = null;
  powerIcon = null;
  powerLabel = null;
  currentLens = null;
  statusText = null;
  speedText = null;
  busyBanner = null;
  lastPowerState = -99;

  pingBadges.clear();
  body.removeAllViews();
  scroll.scrollTo(0, 0);
  profiles = lib.rows();
  JSONObject sub = lib.current();
  if (sub != null && sub.optBoolean("auto")) field(sub, "auto", false);
  index = sub == null ? 0 : Math.min(Math.max(0, profiles.length() - 1), Math.max(0, sub.optInt("index")));

  rebuildNav();

  if (tab == 0) {
   buildHome(sub);
   refresh();
  } else if (tab == 1) {
   buildHeader("Серверы", Symbol.SPEED, "Пинг всех", new Runnable() {
    public void run() { if (profiles.length() > 0 && !busy) probe(false); }
   });
   buildServers();
  } else if (tab == 2) {
   buildHeader("Подписки", Symbol.PLUS, "Добавить", new Runnable() {
    public void run() { edit(); }
   });
   buildSubscriptions();
  } else {
   buildHeader("Настройки", -1, null, null);
   buildSettings();
  }
 }

 TextView makeText(String s, float sp, int color, boolean bold) {
  TextView v = new TextView(this);
  v.setText(s);
  v.setTextSize(sp * scalePct / 100f);
  v.setTextColor(color);
  v.setTypeface(font(bold));
  return v;
 }

 ImageView iconBtn(int kind, int color, String desc, final View.OnClickListener click) {
  final ImageView iv = new ImageView(this);
  iv.setImageDrawable(new Symbol(kind, color, dp(20)));
  iv.setScaleType(ImageView.ScaleType.CENTER);
  iv.setBackground(Glass.pill(Glass.alpha(LIGHT ? 0x000000 : 0xffffff, LIGHT ? 14 : 26), dp(21),
    LIGHT ? 0x22000000 : 0x33ffffff, dp(1)));
  iv.setContentDescription(desc);
  iv.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(iv); click.onClick(v); }
  });
  return iv;
 }

 void buildHeader(String title, int actionIcon, String desc, final Runnable onAction) {
  LinearLayout bar = new LinearLayout(this);
  bar.setGravity(Gravity.CENTER_VERTICAL);
  bar.setPadding(dp(4), dp(4), dp(4), dp(10));
  bar.addView(makeText(title, 24, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
  if (actionIcon >= 0 && onAction != null) {
   bar.addView(iconBtn(actionIcon, ACCENT, desc, new View.OnClickListener() {
    public void onClick(View v) { onAction.run(); }
   }), new LinearLayout.LayoutParams(dp(42), dp(42)));
  }
  body.addView(bar, new LinearLayout.LayoutParams(-1, -2));
 }

 LinearLayout makeCard(int topMarginDp, int padH, int padV) {
  LinearLayout box = new LinearLayout(this);
  box.setOrientation(LinearLayout.VERTICAL);
  box.setPadding(dp(padH), dp(padV), dp(padH), dp(padV));
  box.setBackground(panel(false));
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.topMargin = dp(topMarginDp);
  body.addView(box, lp);
  return box;
 }

 TextView primaryBtn(String text, int bg, int fg) {
  final TextView tv = makeText(text, 14, fg, true);
  tv.setGravity(Gravity.CENTER);
  tv.setBackground(Glass.pill(bg, dp(Math.min(20, radius)), 0, 0));
  return tv;
 }

 void buildHome(JSONObject sub) {
  LinearLayout top = new LinearLayout(this);
  top.setGravity(Gravity.CENTER_VERTICAL);
  top.setPadding(dp(4), dp(2), dp(2), dp(8));
  if (store.getBoolean("logo", true)) {
   ImageView logo = new ImageView(this);
   logo.setImageResource(R.drawable.mark);
   top.addView(logo, new LinearLayout.LayoutParams(dp(26), dp(26)));
   top.addView(new View(this), new LinearLayout.LayoutParams(dp(9), 1));
  }
  top.addView(makeText("Hundred One", 19, TEXT, true), new LinearLayout.LayoutParams(0, -2, 1f));
  top.addView(iconBtn(Symbol.PALETTE, TEXT, "Фон", new View.OnClickListener() {
   public void onClick(View v) { background(); }
  }), new LinearLayout.LayoutParams(dp(40), dp(40)));
  top.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
  top.addView(iconBtn(Symbol.PLUS, ACCENT, "Добавить", new View.OnClickListener() {
   public void onClick(View v) { edit(); }
  }), new LinearLayout.LayoutParams(dp(40), dp(40)));
  body.addView(top, new LinearLayout.LayoutParams(-1, -2));

  busyBanner = makeText("Загрузка…", 13, ACCENT, true);
  busyBanner.setGravity(Gravity.CENTER);
  busyBanner.setPadding(0, dp(4), 0, dp(4));
  busyBanner.setVisibility(busy ? View.VISIBLE : View.GONE);
  body.addView(busyBanner, new LinearLayout.LayoutParams(-1, -2));

  final String readyVer = readyUpdateInfo != null ? readyUpdateInfo.version : Updater.readyCachedVersion(this);
  if (readyVer != null) {
   TextView upPill = makeText(tr("Обновление " + readyVer + " готово · Установить", "Update " + readyVer + " ready · Install"), 13, LIGHT ? Color.WHITE : 0xff05140e, true);
   upPill.setGravity(Gravity.CENTER);
   upPill.setPadding(dp(14), dp(10), dp(14), dp(10));
   upPill.setBackground(Glass.pill(ACCENT, dp(16), 0, 0));
   LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, -2);
   ulp.topMargin = dp(6);
   upPill.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) { Updater.launchInstaller(Home.this); }
   });
   body.addView(upPill, ulp);
  }

  // Чистая большая кнопка по центру (размер настраивается)
  int[] btnSizes = new int[]{156, 182, 210};
  int btnSize = btnSizes[Math.max(0, Math.min(2, store.getInt("btn_size", 1)))];
  powerBox = new FrameLayout(this);
  LinearLayout pIn = new LinearLayout(this);
  pIn.setOrientation(LinearLayout.VERTICAL);
  pIn.setGravity(Gravity.CENTER);
  powerIcon = new ImageView(this);
  pIn.addView(powerIcon, new LinearLayout.LayoutParams(dp(compact ? 38 : 48), dp(compact ? 38 : 48)));
  powerLabel = makeText("", 12, TEXT, true);
  powerLabel.setGravity(Gravity.CENTER);
  powerLabel.setPadding(0, dp(6), 0, 0);
  if (store.getBoolean("btn_icon_only", false)) powerLabel.setVisibility(View.GONE);
  pIn.addView(powerLabel, new LinearLayout.LayoutParams(-2, -2));
  powerBox.addView(pIn, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
  powerBox.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(powerBox); toggle(); }
  });
  powerBox.setOnLongClickListener(new View.OnLongClickListener() {
   public boolean onLongClick(View v) { if (profiles.length() > 0) page(1); else edit(); return true; }
  });
  LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(btnSize), dp(btnSize));
  pLp.topMargin = dp(compact ? 8 : 16);
  body.addView(powerBox, pLp);

  statusText = makeText("", 15, TEXT, true);
  statusText.setGravity(Gravity.CENTER);
  statusText.setFontFeatureSettings("tnum");
  statusText.setPadding(dp(8), dp(8), dp(8), dp(2));
  body.addView(statusText, new LinearLayout.LayoutParams(-1, -2));

  speedText = makeText("", 12, DIM, false);
  speedText.setGravity(Gravity.CENTER);
  speedText.setFontFeatureSettings("tnum");
  speedText.setPadding(dp(8), 0, dp(8), dp(10));
  body.addView(speedText, new LinearLayout.LayoutParams(-1, -2));
  speedGraph = null;
  if (store.getBoolean("dash_show_graph", true) && profiles.length() > 0) {
   LinearLayout gCard = makeCard(6, 10, 8);
   speedGraph = new SpeedGraphView(this, ACCENT, ACCENT2);
   gCard.addView(speedGraph, new LinearLayout.LayoutParams(-1, dp(52)));
  }

  if (sub == null) {
   LinearLayout startCard = makeCard(14, 16, 18);
   TextView h = makeText("Добро пожаловать", 17, TEXT, true);
   h.setGravity(Gravity.CENTER);
   startCard.addView(h);
   TextView d = makeText("Введи 5-минутный код из бота или отсканируй QR-код камерой", 13, DIM, false);
   d.setGravity(Gravity.CENTER);
   d.setPadding(0, dp(6), 0, dp(14));
   startCard.addView(d);

   TextView codeBtn = primaryBtn("Ввести 5-минутный код", ACCENT, LIGHT ? Color.WHITE : 0xff05140e);
   codeBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { entry(""); } });
   startCard.addView(codeBtn, new LinearLayout.LayoutParams(-1, dp(48)));
   startCard.addView(new View(this), new LinearLayout.LayoutParams(1, dp(8)));

   TextView qrBtn = primaryBtn("Сканировать QR камерой", Glass.alpha(LIGHT ? 0x000000 : 0xffffff, 24), TEXT);
   qrBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { openCameraQr(); } });
   startCard.addView(qrBtn, new LinearLayout.LayoutParams(-1, dp(46)));
   return;
  }

  // Компактная карточка активной подписки
  JSONObject meta = sub.optJSONObject("meta");
  if (meta == null) meta = new JSONObject();
  LinearLayout info = makeCard(12, 16, 14);
  LinearLayout head = new LinearLayout(this);
  head.setGravity(Gravity.CENTER_VERTICAL);
  info.addView(head, new LinearLayout.LayoutParams(-1, -2));

  TextView subName = makeText(sub.optString("title"), 16, TEXT, true);
  subName.setSingleLine();
  subName.setEllipsize(TextUtils.TruncateAt.END);
  subName.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { page(2); } });
  head.addView(subName, new LinearLayout.LayoutParams(0, -2, 1f));

  ImageView refBtn = new ImageView(this);
  refBtn.setImageDrawable(new Symbol(Symbol.REFRESH, ACCENT, dp(19)));
  refBtn.setScaleType(ImageView.ScaleType.CENTER);
  refBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { bounce(v); fetch(null, lib.active); } });
  head.addView(refBtn, new LinearLayout.LayoutParams(dp(38), dp(38)));

  ImageView moreBtn = new ImageView(this);
  moreBtn.setImageDrawable(new Symbol(Symbol.MORE, DIM, dp(19)));
  moreBtn.setScaleType(ImageView.ScaleType.CENTER);
  moreBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { manage(lib.active); } });
  head.addView(moreBtn, new LinearLayout.LayoutParams(dp(36), dp(38)));

  long used = meta.optLong("upload") + meta.optLong("download");
  long limit = meta.optLong("total");
  long expiry = meta.optLong("expire");
  if (expiry > 0) {
   long remMs = expiry * 1000L - System.currentTimeMillis();
   if (remMs > 0 && remMs <= 3L * 24 * 3600 * 1000L) {
    int daysLeft = (int) Math.max(1, (remMs + 86399999L) / 86400000L);
    final String renewUrl = !meta.optString("support_url", "").isEmpty() ? meta.optString("support_url") : (!meta.optString("page_url", "").isEmpty() ? meta.optString("page_url") : "https://cabinet.hund.work/");
    TextView expWarn = makeText(tr("Подписка истекает через " + daysLeft + " дн. · Продлить ↗", "Subscription expires in " + daysLeft + "d · Renew ↗"), 12, 0xfffbbf24, true);
    expWarn.setGravity(Gravity.CENTER);
    expWarn.setPadding(dp(10), dp(7), dp(10), dp(7));
    expWarn.setBackground(Glass.pill(0x28fbbf24, dp(10), 0x77fbbf24, 1));
    expWarn.setOnClickListener(new View.OnClickListener() {
     public void onClick(View v) {
      try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(renewUrl))); } catch (Exception ignored) {}
     }
    });
    LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(-1, -2);
    eLp.bottomMargin = dp(8);
    info.addView(expWarn, eLp);
   }
  }
  if (meta.has("download") || meta.has("upload")) {
   LinearLayout usage = new LinearLayout(this);
   usage.setGravity(Gravity.CENTER_VERTICAL);
   usage.setPadding(0, dp(2), 0, dp(7));
   usage.addView(makeText(Meter.bytes(used) + " / " + (limit > 0 ? Meter.bytes(limit) : "∞"), 12, ACCENT, true),
     new LinearLayout.LayoutParams(0, -2, 1f));
   if (expiry > 0) {
    usage.addView(makeText("до " + android.text.format.DateFormat.format("dd.MM.yyyy", expiry * 1000), 11, DIM, false));
   }
   info.addView(usage);
   if (limit > 0) {
    LinearLayout track = new LinearLayout(this);
    track.setBackground(Glass.pill(LIGHT ? 0x1a000000 : 0x26ffffff, dp(4), 0, 0));
    View fill = new View(this);
    fill.setBackground(Glass.pill(ACCENT, dp(4), 0, 0));
    track.setWeightSum(1f);
    track.addView(fill, new LinearLayout.LayoutParams(0, -1, Math.max(0.02f, Math.min(1f, used / (float) limit))));
    info.addView(track, new LinearLayout.LayoutParams(-1, dp(5)));
   }
  }

  String message = meta.optString("message");
  if (!message.isEmpty()) {
   final TextView msg = makeText(message, 12, DIM, false);
   msg.setAutoLinkMask(android.text.util.Linkify.WEB_URLS);
   msg.setLinkTextColor(ACCENT);
   msg.setMaxLines(expanded ? 40 : 2);
   msg.setEllipsize(TextUtils.TruncateAt.END);
   msg.setPadding(0, dp(8), 0, 0);
   msg.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) { expanded = !expanded; msg.setMaxLines(expanded ? 40 : 2); }
   });
   info.addView(msg);
  }
  final String pUrl = meta.optString("page_url", "");
  final String sUrl = meta.optString("support_url", "");
  if (!pUrl.isEmpty() || !sUrl.isEmpty()) {
   LinearLayout lRow2 = new LinearLayout(this);
   lRow2.setPadding(0, dp(10), 0, 0);
   if (!pUrl.isEmpty()) {
    TextView pb = makeText(tr("Подписка ↗", "Subscription ↗"), 12, ACCENT, true);
    pb.setGravity(Gravity.CENTER);
    pb.setPadding(dp(10), dp(7), dp(10), dp(7));
    pb.setBackground(Glass.pill(Glass.alpha(ACCENT, 26), dp(11), Glass.alpha(ACCENT, 90), 1));
    pb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(pUrl))); } catch (Exception ex) { toast(tr("Нет браузера", "No browser")); } } });
    lRow2.addView(pb, new LinearLayout.LayoutParams(0, -2, 1f));
   }
   if (!pUrl.isEmpty() && !sUrl.isEmpty()) lRow2.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
   if (!sUrl.isEmpty()) {
    TextView sb = makeText(tr("Поддержка ↗", "Support ↗"), 12, TEXT, true);
    sb.setGravity(Gravity.CENTER);
    sb.setPadding(dp(10), dp(7), dp(10), dp(7));
    sb.setBackground(Glass.pill(Glass.alpha(LIGHT ? 0x000000 : 0xffffff, 22), dp(11), LIGHT ? 0x1a000000 : 0x26ffffff, 1));
    sb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(sUrl))); } catch (Exception ex) { toast(tr("Нет браузера", "No browser")); } } });
    lRow2.addView(sb, new LinearLayout.LayoutParams(0, -2, 1f));
   }
   info.addView(lRow2);
  }

  // Одна чистая карточка выбранной локации (тап → полный экран Серверы)
  if (profiles.length() > 0) {
   final JSONObject active = profiles.optJSONObject(index);
   final LinearLayout loc = makeCard(12, 14, 14);
   loc.setBackground(panel(true));
   LinearLayout lRow = new LinearLayout(this);
   lRow.setGravity(Gravity.CENTER_VERTICAL);
   String name = active == null ? "—" : active.optString("name").trim();
   if (store.getBoolean("privacy", false)) name = "Локация скрыта";
   else if (name.length() >= 4 && name.matches("^[🇦-🇿]{2}.*")) {
    lRow.addView(makeText(name.substring(0, 4), 24, TEXT, false));
    lRow.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
    name = name.substring(4).trim();
   } else {
    ImageView ic = new ImageView(this);
    ic.setImageDrawable(new Symbol(active != null && Profiles.group(active) ? Symbol.BOLT : Symbol.GLOBE, ACCENT, dp(22)));
    lRow.addView(ic, new LinearLayout.LayoutParams(dp(26), dp(26)));
    lRow.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
   }
   LinearLayout lCol = new LinearLayout(this);
   lCol.setOrientation(LinearLayout.VERTICAL);
   TextView lTitle = makeText(name, 15, TEXT, true);
   lTitle.setSingleLine();
   lTitle.setEllipsize(TextUtils.TruncateAt.END);
   lCol.addView(lTitle);
   String subDesc = active == null ? "" : (Feed.protocol(active) + "  ·  всего " + profiles.length());
   lCol.addView(makeText(subDesc, 11, DIM, false));
   lRow.addView(lCol, new LinearLayout.LayoutParams(0, -2, 1f));

   long ms = times == null || index >= times.length ? -3 : times[index];
   if (ms >= 0) {
    TextView pv = makeText(ms + " мс", 11, ms < 250 ? ACCENT : 0xfffbbf24, true);
    pv.setPadding(dp(8), dp(4), dp(8), dp(4));
    pv.setBackground(Glass.pill(Glass.alpha(ACCENT, 30), dp(8), 0, 0));
    lRow.addView(pv);
    lRow.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
   }
   ImageView chev = new ImageView(this);
   chev.setImageDrawable(new Symbol(Symbol.CHEV_RIGHT, ACCENT, dp(18)));
   lRow.addView(chev, new LinearLayout.LayoutParams(dp(18), dp(18)));
   loc.addView(lRow);
   loc.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) { bounce(loc); page(1); }
   });
  }

  // Быстрый ряд: Автовыбор лучшего | Проверить пинг
  LinearLayout quick = new LinearLayout(this);
  quick.setOrientation(LinearLayout.HORIZONTAL);
  LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(-1, -2);
  qLp.topMargin = dp(10);
  body.addView(quick, qLp);

  TextView bestBtn = makeText(tr("Лучший пинг", "Best ping"), 13, ACCENT, true);
  bestBtn.setGravity(Gravity.CENTER);
  bestBtn.setCompoundDrawables(new Symbol(Symbol.BOLT, ACCENT, dp(16)), null, null, null);
  bestBtn.setCompoundDrawablePadding(dp(4));
  bestBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
  bestBtn.setBackground(Glass.pill(Glass.alpha(ACCENT, 32), dp(Math.min(18, radius)), Glass.alpha(ACCENT, 110), dp(1)));
  bestBtn.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(v); if (profiles.length() > 0 && !busy) probe(true); }
  });
  quick.addView(bestBtn, new LinearLayout.LayoutParams(0, -2, 1f));

  quick.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));

  TextView pingBtn = makeText("Замер пинга", 13, TEXT, false);
  pingBtn.setGravity(Gravity.CENTER);
  pingBtn.setCompoundDrawables(new Symbol(Symbol.SPEED, TEXT, dp(16)), null, null, null);
  pingBtn.setCompoundDrawablePadding(dp(4));
  pingBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
  pingBtn.setBackground(panel(false));
  pingBtn.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(v); if (profiles.length() > 0 && !busy) probe(false); }
  });
  quick.addView(pingBtn, new LinearLayout.LayoutParams(0, -2, 1f));
 }

 void serverLine(LinearLayout parent, final int i) {
  final JSONObject p = profiles.optJSONObject(i);
  if (p == null) return;
  boolean selected = i == index;
  final LinearLayout l = new LinearLayout(this);
  l.setGravity(Gravity.CENTER_VERTICAL);
  l.setPadding(dp(12), dp(compact ? 9 : 11), dp(12), dp(compact ? 9 : 11));
  l.setBackground(selected ? panel(true) : Glass.pill(LIGHT ? 0x0c000000 : 0x10ffffff, dp(Math.max(10, radius - 6)), LIGHT ? 0x12000000 : 0x16ffffff, dp(1)));
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.topMargin = dp(6);
  parent.addView(l, lp);

  String name = p.optString("name").trim();
  if (name.length() >= 4 && name.matches("^[🇦-🇿]{2}.*")) {
   l.addView(makeText(name.substring(0, 4), 20, TEXT, false));
   l.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
   name = name.substring(4).trim();
  } else {
   ImageView ic = new ImageView(this);
   ic.setImageDrawable(new Symbol(Profiles.group(p) ? Symbol.BOLT : Symbol.GLOBE, selected ? ACCENT : DIM, dp(18)));
   l.addView(ic, new LinearLayout.LayoutParams(dp(24), dp(24)));
   l.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
  }

  LinearLayout col = new LinearLayout(this);
  col.setOrientation(LinearLayout.VERTICAL);
  TextView nameTv = makeText(name, 14, selected ? ACCENT : TEXT, selected);
  nameTv.setSingleLine();
  nameTv.setEllipsize(TextUtils.TruncateAt.END);
  col.addView(nameTv);
  TextView protoTv = makeText(Feed.protocol(p), 10, DIM, false);
  protoTv.setSingleLine();
  col.addView(protoTv);
  l.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

  long ms = times == null || i >= times.length ? -3 : times[i];
  String msTxt = ms == -3 ? "" : ms == -2 ? "Авто" : ms < 0 ? "Тайм-аут" : ms + " мс";
  int msColor = ms == -2 ? ACCENT : (ms >= 0 && ms < 200 ? ACCENT : (ms >= 200 && ms < 500 ? 0xfffbbf24 : (ms < 0 && ms != -3 ? 0xffff6b6b : DIM)));
  String shown = msTxt.isEmpty() ? "—" : msTxt;
  final TextView pingTv = makeText(shown, 11, msColor, true);
  pingTv.setFontFeatureSettings("tnum");
  pingTv.setPadding(dp(9), dp(4), dp(9), dp(4));
  pingTv.setBackground(Glass.pill(Glass.alpha(msColor, ms == -3 ? 18 : 38), dp(10), Glass.alpha(msColor, ms == -3 ? 0 : 90), ms == -3 ? 0 : 1));
  pingTv.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(v); probeOne(i); }
  });
  pingBadges.put(i, pingTv);
  l.addView(pingTv);
  l.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));

  ImageView star = new ImageView(this);
  star.setImageDrawable(new Symbol(p.optBoolean("star") ? Symbol.STAR_FILL : Symbol.STAR, p.optBoolean("star") ? 0xfffbbf24 : Glass.alpha(DIM, 110), dp(17)));
  star.setPadding(dp(4), dp(4), dp(4), dp(4));
  star.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) {
    bounce(v);
    int pos = scroll.getScrollY();
    field(p, "star", !p.optBoolean("star"));
    page(tab);
    scroll.post(new Runnable() { public void run() { scroll.scrollTo(0, pos); } });
   }
  });
  l.addView(star, new LinearLayout.LayoutParams(dp(26), dp(26)));

  l.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) { bounce(l); onSelectServer(i); }
  });
  l.setOnLongClickListener(new View.OnLongClickListener() {
   public boolean onLongClick(View v) {
    new Sheet(Home.this, p.optString("name"), BG, TEXT, DIM, ACCENT, LIGHT)
     .message("Протокол: " + Feed.protocol(p))
     .item(Symbol.POWER, "Выбрать и подключить", null, i == index, false, new Runnable() { public void run() { onSelectServer(i); if (Tunnel.state <= 0) authorize(); } })
     .item(Symbol.SPEED, "Замерить пинг этого сервера", null, false, false, new Runnable() { public void run() { probeOne(i); } })
     .item(Symbol.STAR, p.optBoolean("star") ? "Убрать из избранного" : "В избранное", null, p.optBoolean("star"), false, new Runnable() {
      public void run() { field(p, "star", !p.optBoolean("star")); page(tab); }
     }).show();
    return true;
   }
  });
 }

 void onSelectServer(final int i) {
  index = i;
  field(lib.current(), "index", i);
  if (Tunnel.state > 0) {
   JSONObject p = profiles.optJSONObject(i);
   if (p == null) return;
   int mode = store.getInt("engine", 0);
   if (mode != 0) {
    try {
     if (mode == 1) Box.convert(p, 1080, "check");
     else Profiles.single(p);
    } catch (Exception e) {
     new Sheet(this, "Нужен Xray", BG, TEXT, DIM, ACCENT, LIGHT)
      .message("Этот профиль работает только на ядре Xray (например XHTTP). Переключить на Xray?")
      .button("Включить Xray", true, new Runnable() {
       public void run() { store.edit().putInt("engine", 0).apply(); onSelectServer(i); }
      })
      .button("Отмена", false, null).show();
     return;
    }
   }
   try {
    startForegroundService(new Intent(this, Tunnel.class)
      .setAction("switch").putExtra("name", p.optString("name")).putExtra("index", i));
    toast("Переключаю на " + p.optString("name"));
   } catch (RuntimeException e) {
    toast("Не удалось переключить VPN");
   }
   page(0);
  } else {
   page(0);
   if (store.getBoolean("autoconnect_pick", false)) authorize();
  }
 }

 void buildServers() {
  if (profiles.length() == 0) {
   LinearLayout card = makeCard(8, 16, 20);
   TextView t = makeText("Нет серверов. Добавь подписку, QR или ссылку vless://", 14, DIM, false);
   t.setGravity(Gravity.CENTER);
   card.addView(t);
   TextView add = primaryBtn("Добавить подписку", ACCENT, LIGHT ? Color.WHITE : 0xff05140e);
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(46));
   lp.topMargin = dp(12);
   add.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { edit(); } });
   card.addView(add, lp);
   return;
  }

  LinearLayout searchBox = new LinearLayout(this);
  searchBox.setGravity(Gravity.CENTER_VERTICAL);
  searchBox.setPadding(dp(12), dp(2), dp(12), dp(2));
  searchBox.setBackground(panel(false));
  ImageView si = new ImageView(this);
  si.setImageDrawable(new Symbol(Symbol.SEARCH, DIM, dp(18)));
  searchBox.addView(si, new LinearLayout.LayoutParams(dp(18), dp(18)));
  EditText et = new EditText(this);
  et.setText(query);
  et.setHint("Поиск локации…");
  et.setHintTextColor(DIM);
  et.setTextColor(TEXT);
  et.setBackground(null);
  et.setSingleLine();
  et.setTextSize(14 * scalePct / 100f);
  et.setPadding(dp(10), dp(10), dp(6), dp(10));
  searchBox.addView(et, new LinearLayout.LayoutParams(0, -2, 1f));
  body.addView(searchBox, new LinearLayout.LayoutParams(-1, -2));

  LinearLayout chips = new LinearLayout(this);
  chips.setPadding(0, dp(10), 0, dp(6));
  String[] cLabels = new String[]{"Автовыбор", "Избранное", "По пингу"};
  for (int j = 0; j < 3; j++) {
   final int k = j;
   boolean on = k == 1 ? stars : (k == 2 ? sort : false);
   final TextView ch = makeText(cLabels[j], 12, on ? ACCENT : TEXT, on);
   ch.setGravity(Gravity.CENTER);
   ch.setPadding(dp(8), dp(9), dp(8), dp(9));
   ch.setBackground(on ? panel(true) : Glass.pill(Glass.alpha(LIGHT ? 0x000000 : 0xffffff, 20), dp(14), LIGHT ? 0x1a000000 : 0x20ffffff, 1));
   ch.setOnClickListener(new View.OnClickListener() {
    public void onClick(View v) {
     bounce(ch);
     if (k == 0) { if (!busy) probe(true); return; }
     if (k == 1) stars = !stars;
     if (k == 2) sort = !sort;
     page(1);
    }
   });
   LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
   if (j > 0) lp.leftMargin = dp(6);
   chips.addView(ch, lp);
  }
  body.addView(chips, new LinearLayout.LayoutParams(-1, -2));

  final LinearLayout listContainer = makeCard(6, 12, 8);
  final Runnable renderList = new Runnable() {
   public void run() {
    listContainer.removeAllViews();
    ArrayList<Integer> ids = new ArrayList<Integer>();
    for (int i = 0; i < profiles.length(); i++) {
     JSONObject p = profiles.optJSONObject(i);
     if ((!stars || p.optBoolean("star")) && p.optString("name").toLowerCase(Locale.ROOT).contains(query)) {
      ids.add(i);
     }
    }
    int sortMode = lib.current() == null ? (sort ? 1 : 0) : lib.current().optInt("sort_mode", 0);
    if (sort && times != null) {
     Collections.sort(ids, new Comparator<Integer>() {
      public int compare(Integer a, Integer b) {
       long ta = a < times.length && times[a] >= 0 ? times[a] : Long.MAX_VALUE;
       long tb = b < times.length && times[b] >= 0 ? times[b] : Long.MAX_VALUE;
       return Long.compare(ta, tb);
      }
     });
    } else if (sortMode == 2) {
     Collections.sort(ids, new Comparator<Integer>() {
      public int compare(Integer a, Integer b) {
       return profiles.optJSONObject(a).optString("name").compareToIgnoreCase(profiles.optJSONObject(b).optString("name"));
      }
     });
    } else if (sortMode == 1 && times != null) {
     Collections.sort(ids, new Comparator<Integer>() {
      public int compare(Integer a, Integer b) {
       long ta = a < times.length && times[a] >= 0 ? times[a] : Long.MAX_VALUE;
       long tb = b < times.length && times[b] >= 0 ? times[b] : Long.MAX_VALUE;
       return Long.compare(ta, tb);
      }
     });
    }
    if (ids.isEmpty()) {
     TextView empty = makeText("Ничего не найдено", 13, DIM, false);
     empty.setGravity(Gravity.CENTER);
     empty.setPadding(0, dp(24), 0, dp(24));
     listContainer.addView(empty);
     return;
    }
    for (int id : ids) serverLine(listContainer, id);
   }
  };
  renderList.run();

  et.addTextChangedListener(new TextWatcher() {
   public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
   public void onTextChanged(CharSequence s, int start, int before, int count) {
    query = s.toString().trim().toLowerCase(Locale.ROOT);
    if (searchTask != null) timer.removeCallbacks(searchTask);
    searchTask = renderList;
    timer.postDelayed(searchTask, 120);
   }
   public void afterTextChanged(Editable s) {}
  });
 }

 void buildSubscriptions() {
  LinearLayout addCard = makeCard(4, 14, 14);
  TextView cBtn = primaryBtn("Ввести 5-минутный код", ACCENT, LIGHT ? Color.WHITE : 0xff05140e);
  cBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { bounce(v); entry(""); } });
  addCard.addView(cBtn, new LinearLayout.LayoutParams(-1, dp(48)));
  addCard.addView(new View(this), new LinearLayout.LayoutParams(1, dp(8)));

  LinearLayout row2 = new LinearLayout(this);
  TextView qrBtn = primaryBtn("Камера QR", Glass.alpha(LIGHT ? 0x000000 : 0xffffff, 24), TEXT);
  qrBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { bounce(v); openCameraQr(); } });
  row2.addView(qrBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
  row2.addView(new View(this), new LinearLayout.LayoutParams(dp(8), 1));
  TextView lBtn = primaryBtn("Ссылка / Файл", Glass.alpha(LIGHT ? 0x000000 : 0xffffff, 24), TEXT);
  lBtn.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { bounce(v); edit(); } });
  row2.addView(lBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
  addCard.addView(row2);

  for (int i = 0; i < lib.items.size(); i++) {
   final int k = i;
   JSONObject book = lib.items.get(k);
   boolean active = k == lib.active;
   final LinearLayout card = makeCard(10, 14, 12);
   if (active) card.setBackground(panel(true));
   LinearLayout row = new LinearLayout(this);
   row.setGravity(Gravity.CENTER_VERTICAL);
   ImageView ic = new ImageView(this);
   ic.setImageDrawable(new Symbol(active ? Symbol.CHECK : Symbol.CARD, active ? ACCENT : DIM, dp(20)));
   row.addView(ic, new LinearLayout.LayoutParams(dp(22), dp(22)));
   row.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
   LinearLayout col = new LinearLayout(this);
   col.setOrientation(LinearLayout.VERTICAL);
   col.addView(makeText(book.optString("title"), 15, active ? ACCENT : TEXT, true));
   String date = android.text.format.DateFormat.format("dd.MM · HH:mm", book.optLong("updated")).toString();
   col.addView(makeText(book.optJSONArray("rows").length() + " лок. · обновлено " + date, 12, DIM, false));
   row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
   ImageView m = new ImageView(this);
   m.setImageDrawable(new Symbol(Symbol.MORE, DIM, dp(20)));
   row.addView(m, new LinearLayout.LayoutParams(dp(32), dp(32)));
   card.addView(row);
   card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { bounce(card); manage(k); } });
  }
 }

 LinearLayout section;
 void beginSection(String title) {
  TextView h = makeText(title.toUpperCase(Locale.ROOT), 11, ACCENT, true);
  h.setLetterSpacing(0.08f);
  h.setPadding(dp(8), dp(14), dp(4), dp(6));
  body.addView(h, new LinearLayout.LayoutParams(-1, -2));
  section = makeCard(0, 0, 0);
  section.setTag("sec:" + title);
 }

 void settingRow(int iconKind, String title, String valueText, final Runnable click) {
  if (section.getChildCount() > 0) {
   View div = new View(this);
   div.setBackgroundColor(Glass.alpha(DIM, 36));
   LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, 1);
   dlp.leftMargin = dp(48);
   section.addView(div, dlp);
  }
  LinearLayout r = new LinearLayout(this);
  r.setGravity(Gravity.CENTER_VERTICAL);
  r.setPadding(dp(14), dp(13), dp(12), dp(13));
  r.setMinimumHeight(dp(compact ? 48 : 54));

  ImageView iv = new ImageView(this);
  iv.setImageDrawable(new Symbol(iconKind, ACCENT, dp(19)));
  r.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
  r.addView(new View(this), new LinearLayout.LayoutParams(dp(14), 1));
  r.addView(makeText(title, 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));

  if (valueText != null && !valueText.isEmpty()) {
   TextView val = makeText(valueText, 13, DIM, false);
   val.setPadding(dp(6), 0, dp(4), 0);
   r.addView(val);
  }
  ImageView ch = new ImageView(this);
  ch.setImageDrawable(new Symbol(Symbol.CHEV_RIGHT, Glass.alpha(DIM, 190), dp(16)));
  r.addView(ch, new LinearLayout.LayoutParams(dp(16), dp(16)));
  r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { click.run(); } });
  r.setTag((title + " " + (valueText == null ? "" : valueText)).toLowerCase(Locale.ROOT));
  section.addView(r, new LinearLayout.LayoutParams(-1, -2));
 }

 void toggleRow(int iconKind, String title, boolean checked, final Sheet.OnPick onToggle) {
  if (section.getChildCount() > 0) {
   View div = new View(this);
   div.setBackgroundColor(Glass.alpha(DIM, 36));
   LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, 1);
   dlp.leftMargin = dp(48);
   section.addView(div, dlp);
  }
  LinearLayout r = new LinearLayout(this);
  r.setGravity(Gravity.CENTER_VERTICAL);
  r.setPadding(dp(14), dp(9), dp(12), dp(9));
  r.setMinimumHeight(dp(compact ? 48 : 54));

  ImageView iv = new ImageView(this);
  iv.setImageDrawable(new Symbol(iconKind, ACCENT, dp(19)));
  r.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
  r.addView(new View(this), new LinearLayout.LayoutParams(dp(14), 1));
  r.addView(makeText(title, 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1f));

  final Switch sw = new Switch(this);
  sw.setChecked(checked);
  sw.setThumbTintList(ColorStateList.valueOf(checked ? ACCENT : 0xffcfd8dc));
  sw.setTrackTintList(ColorStateList.valueOf(checked ? Glass.alpha(ACCENT, 120) : 0x33ffffff));
  sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
   public void onCheckedChanged(CompoundButton b, boolean isChecked) { onToggle.pick(isChecked ? 1 : 0); }
  });
  r.addView(sw);
  r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { sw.setChecked(!sw.isChecked()); } });
  r.setTag(title.toLowerCase(Locale.ROOT));
  r.setTag(title.toLowerCase(Locale.ROOT));
  section.addView(r, new LinearLayout.LayoutParams(-1, -2));
 }

 final String[] bgNames = new String[]{"Чёрное стекло", "Неон-зелёный", "Зима", "Весна", "Лето", "Осень", "Космос", "Своё фото"};
 final String[] themeNames = new String[]{"Глубокий океан", "Чёрный OLED", "Сумерки", "Светлая"};
 final String[] accentNames = new String[]{"Мята", "Неон", "Небо", "Сирень", "Коралл", "Янтарь", "Белый"};
 final String[] glassNames = new String[]{"Выкл", "Стандарт", "Максимум"};
 final String[] fontNames = new String[]{"Обычный", "Жирный", "Моно", "Классика", "Свой файл"};
 final String[] animNames = new String[]{"Выкл", "Плавные", "Максимум"};
 final String[] effectNames = new String[]{"Без", "Растворение", "Сдвиг", "Пружина"};

 void buildSettings() {
  LinearLayout preview = makeCard(2, 14, 14);
  preview.setBackground(panel(true));
  LinearLayout pr = new LinearLayout(this);
  pr.setGravity(Gravity.CENTER_VERTICAL);
  ImageView pl = new ImageView(this);
  pl.setImageResource(R.drawable.mark);
  pr.addView(pl, new LinearLayout.LayoutParams(dp(34), dp(34)));
  pr.addView(new View(this), new LinearLayout.LayoutParams(dp(12), 1));
  LinearLayout pc = new LinearLayout(this);
  pc.setOrientation(LinearLayout.VERTICAL);
  pc.addView(makeText("Hundred One · Превью", 15, TEXT, true));
  pc.addView(makeText("Стекло: " + glassNames[store.getInt("glass", 1)] + " · Радиус: " + radius, 12, DIM, false));
  pr.addView(pc, new LinearLayout.LayoutParams(0, -2, 1f));
  ImageView ok = new ImageView(this);
  ok.setImageDrawable(new Symbol(Symbol.CHECK, ACCENT, dp(20)));
  pr.addView(ok, new LinearLayout.LayoutParams(dp(20), dp(20)));
  preview.addView(pr);

  LinearLayout sSearchBox = new LinearLayout(this);
  sSearchBox.setGravity(Gravity.CENTER_VERTICAL);
  sSearchBox.setPadding(dp(12), dp(2), dp(12), dp(2));
  sSearchBox.setBackground(panel(false));
  LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(-1, -2);
  sLp.topMargin = dp(10);
  ImageView ssi = new ImageView(this);
  ssi.setImageDrawable(new Symbol(Symbol.SEARCH, DIM, dp(18)));
  sSearchBox.addView(ssi, new LinearLayout.LayoutParams(dp(18), dp(18)));
  EditText setEt = new EditText(this);
  setEt.setText(settingsQuery);
  setEt.setHint(tr("Поиск по настройкам…", "Search settings…"));
  setEt.setHintTextColor(DIM);
  setEt.setTextColor(TEXT);
  setEt.setBackground(null);
  setEt.setSingleLine();
  setEt.setTextSize(14 * scalePct / 100f);
  setEt.setPadding(dp(10), dp(10), dp(6), dp(10));
  sSearchBox.addView(setEt, new LinearLayout.LayoutParams(0, -2, 1f));
  body.addView(sSearchBox, sLp);
  setEt.addTextChangedListener(new TextWatcher() {
   public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
   public void onTextChanged(CharSequence s, int start, int before, int count) {
    final String nextQ = s.toString().trim().toLowerCase(Locale.ROOT);
    if (nextQ.equals(settingsQuery)) return;
    settingsQuery = nextQ;
    if (searchTask != null) timer.removeCallbacks(searchTask);
    searchTask = new Runnable() {
     public void run() {
      for (int idx = 0; idx < body.getChildCount(); idx++) {
       View ch = body.getChildAt(idx);
       if (ch instanceof LinearLayout && ch.getTag() instanceof String) {
        LinearLayout sec = (LinearLayout) ch;
        int visCount = 0;
        for (int j = 0; j < sec.getChildCount(); j++) {
         View rowV = sec.getChildAt(j);
         if (rowV.getTag() instanceof String) {
          boolean match = nextQ.isEmpty() || ((String) rowV.getTag()).contains(nextQ);
          rowV.setVisibility(match ? View.VISIBLE : View.GONE);
          if (match) visCount++;
         } else {
          rowV.setVisibility(nextQ.isEmpty() ? View.VISIBLE : View.GONE);
         }
        }
        sec.setVisibility(visCount > 0 || nextQ.isEmpty() ? View.VISIBLE : View.GONE);
       }
      }
     }
    };
    timer.postDelayed(searchTask, 100);
   }
   public void afterTextChanged(Editable s) {}
  });

  beginSection("Оформление");
  settingRow(Symbol.PALETTE, "Готовые темы", themeNames[Math.max(0, Math.min(3, store.getInt("theme", 1)))], new Runnable() {
   public void run() { openThemeGallery(); }
  });
  settingRow(Symbol.BOLT, "Палитра цветов (RGB / HEX)", ColorPicker.toHex(ACCENT), new Runnable() {
   public void run() { openColorStudio(); }
  });
  settingRow(Symbol.BOLT, "Живая сцена фона", SceneEngine.NAMES[Math.max(0, Math.min(6, store.getInt("scene", 0)))], new Runnable() {
   public void run() { openScenePicker(); }
  });
  settingRow(Symbol.APPS, "Конструктор Главной", store.getString("dash_preset", "Classic"), new Runnable() {
   public void run() { openDashboardBuilder(); }
  });
  settingRow(Symbol.CARD, "Иконка приложения", store.getString("app_icon_name", "Classic"), new Runnable() {
   public void run() { openIconPicker(); }
  });
  settingRow(Symbol.LINK, "Темы .hundredtheme", "Экспорт / Импорт", new Runnable() {
   public void run() { openThemeFiles(); }
  });
  settingRow(Symbol.IMAGE, "Фон экрана", bgNames[store.getInt("background", 1)], new Runnable() {
   public void run() { background(); }
  });
  settingRow(Symbol.LAYERS, "Стекло и формы", glassNames[store.getInt("glass", 1)], new Runnable() {
   public void run() { openGlassTuning(); }
  });
  settingRow(Symbol.SPEED, "Анимации", animNames[animLevel] + " · " + effectNames[store.getInt("effect", 3)], new Runnable() {
   public void run() { openAnimTuning(); }
  });
  settingRow(Symbol.TYPE, "Шрифт и масштаб", fontNames[fontIndex] + " · " + scalePct + "%", new Runnable() {
   public void run() { openFontTuning(); }
  });
  toggleRow(Symbol.CHEV_RIGHT, "Свайпы между вкладками", store.getBoolean("swipe_tabs", true), new Sheet.OnPick() {
   public void pick(int v) { store.edit().putBoolean("swipe_tabs", v == 1).apply(); }
  });
  toggleRow(Symbol.CARD, "Плавающая панель снизу", store.getBoolean("floating", true), new Sheet.OnPick() {
   public void pick(int v) { store.edit().putBoolean("floating", v == 1).apply(); rebuildNav(); }
  });
  toggleRow(Symbol.SHIELD, "Компактный режим", compact, new Sheet.OnPick() {
   public void pick(int v) { store.edit().putBoolean("compact", v == 1).apply(); applyTheme(); page(3); }
  });
  toggleRow(Symbol.LOCK, "Скрывать название локации", store.getBoolean("privacy", false), new Sheet.OnPick() {
   public void pick(int v) { store.edit().putBoolean("privacy", v == 1).apply(); }
  });
  settingRow(Symbol.REFRESH, "Сбросить оформление", "", new Runnable() {
   public void run() {
    store.edit().remove("custom_accent").remove("custom_accent2").remove("custom_bg").remove("custom_card").remove("custom_text").remove("theme").remove("accent").remove("background").remove("glass").remove("glass_opacity")
     .remove("corners").remove("shape").remove("btn_size").remove("font").remove("scale").remove("photo_dim")
     .remove("compact").remove("floating").remove("logo").remove("privacy").remove("anim_level").remove("effect").remove("pulse").apply();
    applyTheme();
    page(3);
   }
  });

  beginSection("Подключение");
  settingRow(Symbol.APPS, "Приложения без VPN", String.valueOf(store.getStringSet("bypass", Collections.<String>emptySet()).size()), new Runnable() {
   public void run() { apps(); }
  });
  toggleRow(Symbol.BOLT, "Подключать при выборе", store.getBoolean("autoconnect_pick", false), new Sheet.OnPick() {
   public void pick(int v) { store.edit().putBoolean("autoconnect_pick", v == 1).apply(); }
  });
  settingRow(Symbol.REFRESH, "Автообновление", intervalLabel(store.getInt("interval", 1)), new Runnable() {
   public void run() {
    pickSheet("Обновление подписки", "interval",
      new String[]{"Вручную", "Каждый час", "Каждые 3 часа", "Каждые 6 часов", "Раз в сутки"},
      new int[]{0, 1, 3, 6, 24}, 1);
   }
  });
  settingRow(Symbol.LOCK, "Блокировка входа (PIN)", store.getBoolean("app_lock", false) ? "Вкл" : "Выкл", new Runnable() {
   public void run() {
    if (!store.getBoolean("app_lock", false) && !AppLock.isDeviceSecure(Home.this)) {
     toast("Сначала включи PIN или отпечаток в настройках Android"); return;
    }
    store.edit().putBoolean("app_lock", !store.getBoolean("app_lock", false)).apply();
    page(3);
   }
  });
  settingRow(Symbol.GLOBE, "Проверить IP и сервисы", "YouTube / TG / Discord / GPT", new Runnable() {
   public void run() { openNetCheck(); }
  });
  settingRow(Symbol.SLIDERS, "Расширенные и диагностика", engineName(), new Runnable() {
   public void run() { openAdvanced(); }
  });

  beginSection("Аккаунт и о приложении");
  settingRow(Symbol.EXT, "Личный кабинет Hundred", "cabinet.hund.work", new Runnable() {
   public void run() { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://cabinet.hund.work/"))); }
  });
  settingRow(Symbol.INFO, "Логи и диагностика", "Xray " + AppLog.xrayVersion, new Runnable() {
   public void run() { openLogs(); }
  });
  settingRow(Symbol.REFRESH, "Обновления", Updater.currentVersion(this), new Runnable() {
   public void run() { openUpdates(); }
  });
  settingRow(Symbol.GLOBE, tr("Язык", "Language"), isEn ? "English" : "Русский", new Runnable() {
   public void run() { pickSheet(tr("Язык", "Language"), "lang", new String[]{"Русский", "English"}, new int[]{0, 1}, 0); }
  });
  settingRow(Symbol.INFO, tr("Справка", "Help & FAQ"), "FAQ", new Runnable() {
   public void run() { openFaq(); }
  });
  settingRow(Symbol.LINK, tr("URL-схемы", "URL Schemes"), "hundredone://", new Runnable() {
   public void run() { openSchemes(); }
  });
  settingRow(Symbol.INFO, tr("Версия", "Version"), "1.1.0 · Android 9+", new Runnable() {
   public void run() { toast("Hundred One 1.1.0 · Xray " + AppLog.xrayVersion); }
  });
 }

 void openGlassTuning() {
  Sheet s = new Sheet(this, "Стекло и формы", BG, TEXT, DIM, ACCENT, LIGHT);
  s.choiceList(new String[]{"Без стекла (OLED)", "Стандартное стекло", "Максимум стекла"}, store.getInt("glass", 1), new Sheet.OnPick() {
   public void pick(int idx) { store.edit().putInt("glass", idx).apply(); applyTheme(); page(3); }
  });
  s.slider("Прозрачность стекла", 10, 90, glassOpacity, "%", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("glass_opacity", v).apply(); applyTheme(); }
  });
  s.slider("Скругление карточек", 4, 34, radius, " dp", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("corners", v).apply(); applyTheme(); }
  });
  s.slider("Затемнение своего фото", 20, 210, store.getInt("photo_dim", 135), "", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("photo_dim", v).apply(); applyTheme(); }
  });
  s.button("Кнопка: Круг", buttonRadius == 100, new Runnable() {
   public void run() { store.edit().putInt("shape", 100).apply(); applyTheme(); page(3); }
  });
  s.button("Кнопка: Мягкий квадрат", buttonRadius == 44, new Runnable() {
   public void run() { store.edit().putInt("shape", 44).apply(); applyTheme(); page(3); }
  });
  final String[] stNames = new String[]{"Орбита", "Аврора", "Радар", "Минимал", "Плазма", "Киберпанк"};
  s.button("Стиль кнопки: " + stNames[Math.max(0, Math.min(5, store.getInt("btn_style", 0)))], false, new Runnable() {
   public void run() { pickSheet("Стиль кнопки", "btn_style", stNames, new int[]{0, 1, 2, 3, 4, 5}, 0); }
  });
  s.button("Подпись на кнопке: " + (store.getBoolean("btn_icon_only", false) ? "Только иконка" : "Иконка + текст"), false, new Runnable() {
   public void run() { store.edit().putBoolean("btn_icon_only", !store.getBoolean("btn_icon_only", false)).apply(); page(3); }
  });
  s.button("Размер кнопки: " + new String[]{"Компактная", "Обычная", "Крупная"}[store.getInt("btn_size", 1)], false, new Runnable() {
   public void run() {
    int next = (store.getInt("btn_size", 1) + 1) % 3;
    store.edit().putInt("btn_size", next).apply();
    page(3);
   }
  });
  s.button("Готово", true, new Runnable() { public void run() { applyTheme(); page(3); } });
  s.show();
 }

 void openAnimTuning() {
  Sheet s = new Sheet(this, "Анимации и переходы", BG, TEXT, DIM, ACCENT, LIGHT);
  s.message("Уровень анимаций: " + animNames[animLevel]);
  s.choiceList(animNames, animLevel, new Sheet.OnPick() {
   public void pick(int idx) {
    store.edit().putInt("anim_level", idx).apply();
    applyTheme();
    syncPulse();
    page(3);
   }
  });
  s.button("Переход вкладок: " + effectNames[store.getInt("effect", 3)], false, new Runnable() {
   public void run() { pickSheet("Эффект переходов", "effect", effectNames, new int[]{0, 1, 2, 3}, 3); }
  });
  s.button("Пульс кнопки: " + (store.getBoolean("pulse", true) ? "Вкл" : "Выкл"), store.getBoolean("pulse", true), new Runnable() {
   public void run() {
    store.edit().putBoolean("pulse", !store.getBoolean("pulse", true)).apply();
    syncPulse();
    page(3);
   }
  });
  s.button("Виброотклик: " + (store.getBoolean("haptic", true) ? "Вкл" : "Выкл"), false, new Runnable() {
   public void run() { store.edit().putBoolean("haptic", !store.getBoolean("haptic", true)).apply(); page(3); }
  });
  s.show();
 }

 void openFontTuning() {
  Sheet sh = new Sheet(this, "Шрифт и масштаб", BG, TEXT, DIM, ACCENT, LIGHT);
  sh.slider("Размер текста", 85, 120, scalePct, "%", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("scale", v).apply(); applyTheme(); }
  });
  for (int i = 0; i < fontNames.length; i++) {
   final int k = i;
   sh.item(Symbol.TYPE, fontNames[i], null, fontIndex == i, false, new Runnable() {
    public void run() { store.edit().putInt("font", k).apply(); applyTheme(); page(3); }
   });
  }
  sh.button("Загрузить шрифт (.ttf / .otf)", false, new Runnable() {
   public void run() {
    Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
    startActivityForResult(pick, 13);
   }
  });
  sh.button("Применить", true, new Runnable() { public void run() { applyTheme(); page(3); } });
  sh.show();
 }

 void openSubSettings(final int k) {
  final JSONObject sub = lib.items.get(k);
  final String hwid = getStableHwid();
  final String[] sortNames = new String[]{"Без сортировки (как в Remnawave)", "По пингу", "По алфавиту"};
  final int sortCur = sub.optInt("sort_mode", 0);
  final boolean sendHwid = sub.optBoolean("send_hwid", true);
  final int timeoutSec = sub.optInt("timeout_sec", 10);

  Sheet sh = new Sheet(this, "Настройки подписки", BG, TEXT, DIM, ACCENT, LIGHT);
  sh.message(sub.optString("title") + "\nHWID: " + hwid);
  sh.slider("Таймаут запроса", 3, 30, timeoutSec, " сек", new Sheet.OnSlide() {
   public void change(int v) { field(sub, "timeout_sec", v); }
  });
  sh.item(Symbol.LAYERS, "Сортировка серверов", sortNames[Math.max(0, Math.min(2, sortCur))], false, false, new Runnable() {
   public void run() {
    new Sheet(Home.this, "Сортировка серверов", BG, TEXT, DIM, ACCENT, LIGHT)
     .choiceList(sortNames, sortCur, new Sheet.OnPick() {
      public void pick(int idx) { field(sub, "sort_mode", idx); page(tab); }
     }).show();
   }
  });
  sh.item(Symbol.REFRESH, "Обновлять при открытии: " + (sub.optBoolean("update_on_open", false) ? "Вкл" : "Выкл"), null, sub.optBoolean("update_on_open", false), false, new Runnable() {
   public void run() { field(sub, "update_on_open", !sub.optBoolean("update_on_open", false)); openSubSettings(k); }
  });
  sh.item(Symbol.SPEED, "Пинг при открытии: " + (sub.optBoolean("ping_on_open", false) ? "Вкл" : "Выкл"), null, sub.optBoolean("ping_on_open", false), false, new Runnable() {
   public void run() { field(sub, "ping_on_open", !sub.optBoolean("ping_on_open", false)); openSubSettings(k); }
  });
  sh.item(Symbol.BOLT, "Подключаться при открытии: " + (sub.optBoolean("connect_on_open", false) ? "Вкл" : "Выкл"), null, sub.optBoolean("connect_on_open", false), false, new Runnable() {
   public void run() { field(sub, "connect_on_open", !sub.optBoolean("connect_on_open", false)); openSubSettings(k); }
  });
  sh.item(Symbol.SHIELD, "Передавать HWID: " + (sendHwid ? "Вкл" : "Выкл"),
    "Без HWID обновление подписки будет отклонено", sendHwid, false, new Runnable() {
   public void run() { field(sub, "send_hwid", !sendHwid); openSubSettings(k); }
  });
  sh.item(Symbol.CARD, "Скопировать HWID", hwid, false, false, new Runnable() {
   public void run() {
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("hwid", hwid));
    toast("HWID скопирован!");
   }
  });
  sh.show();
 }

 void openAdvanced() {
  String modeLabel = store.getBoolean("proxy_only", false) ? "Локальный прокси (10808/10809)" : "Системный VPN (TUN)";
  String[] ipNames = new String[]{"Auto", "IPv4", "IPv6"};
  String[] rNames = new String[]{"Как в подписке", "Весь трафик через VPN"};
  String[] pNames = new String[]{"Google", "Cloudflare", "Apple"};
  final String hwid = getStableHwid();
  File geoip = new File(getFilesDir(), "geoip.dat");
  File geosite = new File(getFilesDir(), "geosite.dat");
  final String report = "Hundred One 1.1.0 (Android 9.0+ / API 28)\nXray: " + AppLog.xrayVersion
    + "\nЯдро: " + engineName() + "\nРежим: " + modeLabel + "\nHWID: " + hwid
    + "\nЛокаций: " + profiles.length() + "\nПротоколы: " + Profiles.protocolSummary(profiles)
    + "\ngeoip.dat: " + (geoip.length() / 1024) + " KB\ngeosite.dat: " + (geosite.length() / 1024) + " KB"
    + "\nСтатус: " + Tunnel.detail + "\nОшибка: " + (Tunnel.lastError.isEmpty() ? "нет" : Tunnel.lastError);

  new Sheet(this, "Расширенные настройки", BG, TEXT, DIM, ACCENT, LIGHT)
   .message("Мин. ОС: Android 9.0+ (API 28)  ·  Xray: " + AppLog.xrayVersion)
   .item(Symbol.BOLT, "Ядро: " + engineName(), "Xray / sing-box / Xray Solo", false, false, new Runnable() { public void run() { engine(); } })
   .item(Symbol.LAYERS, "Маршрутизация", rNames[store.getInt("routing_mode", 0)], false, false, new Runnable() {
    public void run() { pickSheet("Маршрутизация", "routing_mode", rNames, new int[]{0, 1}, 0); }
   })
   .item(Symbol.GLOBE, "Режим: " + modeLabel, "VPN на весь телефон или SOCKS5/HTTP прокси", false, false, new Runnable() {
    public void run() {
     pickSheet("Режим работы", "proxy_only_idx",
       new String[]{"Системный VPN (TUN)", "Локальный прокси (SOCKS5 10808 / HTTP 10809)"},
       new int[]{0, 1}, store.getBoolean("proxy_only", false) ? 1 : 0, new Sheet.OnPick() {
        public void pick(int idx) { store.edit().putBoolean("proxy_only", idx == 1).apply(); }
       });
    }
   })
   .item(Symbol.LINK, "Подключения из LAN: " + (store.getBoolean("lan_access", false) ? "Вкл" : "Выкл"),
     store.getBoolean("lan_access", false) ? ("Логин: one · Пароль: " + store.getString("lan_pass", "") + " (нажми чтобы скопировать)") : "Только в домашнем Wi-Fi (с паролем)",
     store.getBoolean("lan_access", false), false, new Runnable() {
    public void run() {
     boolean next = !store.getBoolean("lan_access", false);
     String lp = store.getString("lan_pass", "");
     if (next && lp.isEmpty()) lp = genSecurePass(14);
     store.edit().putBoolean("lan_access", next).putString("lan_pass", lp).apply();
     if (Tunnel.state > 0) toast("Переподключись, чтобы применить");
     if (next) {
      getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("lan", "one:" + lp));
      toast("LAN включён! Логин/пароль скопированы: one:" + lp);
     }
     openAdvanced();
    }
   })
   .item(Symbol.SPEED, "Фрагментация (DPI): " + (store.getBoolean("enable_fragment", false) ? "Вкл" : "Выкл"), "Дробление TLS ClientHello для обхода блокировок", store.getBoolean("enable_fragment", false), false, new Runnable() {
    public void run() { store.edit().putBoolean("enable_fragment", !store.getBoolean("enable_fragment", false)).apply(); openAdvanced(); }
   })
   .item(Symbol.LAYERS, "Мультиплексор (Mux): " + (store.getBoolean("enable_mux", false) ? "Вкл" : "Выкл"), "Автоматически пропускается для XHTTP и Vision", store.getBoolean("enable_mux", false), false, new Runnable() {
    public void run() { store.edit().putBoolean("enable_mux", !store.getBoolean("enable_mux", false)).apply(); openAdvanced(); }
   })
   .item(Symbol.GLOBE, "Предпочитаемый IP", ipNames[store.getInt("ip_pref", 0)], false, false, new Runnable() {
    public void run() { pickSheet("Предпочитаемый тип IP", "ip_pref", ipNames, new int[]{0, 1, 2}, 0); }
   })
   .item(Symbol.SPEED, "Пинг URL: " + pNames[store.getInt("probe", 0)], probeUrl(), false, false, new Runnable() {
    public void run() { pickSheet("Адрес проверки пинга", "probe", pNames, new int[]{0, 1, 2}, 0); }
   })
   .item(Symbol.SHIELD, "DNS: " + store.getString("dns", "1.1.1.1"), "Сервер имён внутри VPN", false, false, new Runnable() {
    public void run() {
     final String[] hosts = new String[]{"1.1.1.1", "8.8.8.8", "9.9.9.9"};
     new Sheet(Home.this, "DNS внутри VPN", BG, TEXT, DIM, ACCENT, LIGHT)
      .choiceList(new String[]{"Cloudflare  1.1.1.1", "Google  8.8.8.8", "Quad9  9.9.9.9"},
        Arrays.asList(hosts).indexOf(store.getString("dns", "1.1.1.1")), new Sheet.OnPick() {
         public void pick(int idx) { store.edit().putString("dns", hosts[idx]).apply(); }
        }).show();
    }
   })
   .item(Symbol.SLIDERS, "MTU: " + store.getInt("mtu", 1400), "Размер пакета TUN", false, false, new Runnable() {
    public void run() {
     pickSheet("MTU", "mtu", new String[]{"1280", "1360", "1400 (стандарт)", "1450", "1500"},
       new int[]{1280, 1360, 1400, 1450, 1500}, 1400);
    }
   })
   .item(Symbol.CARD, "HWID устройства", hwid + " (нажми чтобы скопировать)", false, false, new Runnable() {
    public void run() {
     getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("hwid", hwid));
     toast("HWID скопирован!");
    }
   })
   .item(Symbol.LOCK, store.getBoolean("flag_secure", false) ? "Скриншоты: запрещены" : "Скриншоты: разрешены", "Переключить FLAG_SECURE", false, false, new Runnable() {
    public void run() {
     store.edit().putBoolean("flag_secure", !store.getBoolean("flag_secure", false)).apply();
     applyTheme();
     openAdvanced();
    }
   })
   .item(Symbol.INFO, "Скопировать диагностику", Profiles.protocolSummary(profiles), false, false, new Runnable() {
    public void run() {
     getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("diag", report));
     toast("Диагностика скопирована!");
    }
   })
   .item(Symbol.LINK, "Управление через URL-схемы: " + (store.getBoolean("allow_deeplink_ctl", false) ? "Без подтверждения" : "С подтверждением"),
     "Запуск и остановка по ссылкам hundredone://", store.getBoolean("allow_deeplink_ctl", false), false, new Runnable() {
    public void run() {
     store.edit().putBoolean("allow_deeplink_ctl", !store.getBoolean("allow_deeplink_ctl", false)).apply();
     openAdvanced();
    }
   }).show();
 }

 String intervalLabel(int h) {
  if (h == 0) return "Вручную";
  if (h == 1) return "Каждый час";
  if (h == 24) return "Раз в сутки";
  return "Каждые " + h + " ч";
 }

 void pickSheet(String title, final String key, String[] labels, final int[] values, int def) {
  pickSheet(title, key, labels, values, def, null);
 }

 void pickSheet(String title, final String key, String[] labels, final int[] values, int def, final Sheet.OnPick custom) {
  int cur = store.getInt(key, def), sel = 0;
  for (int i = 0; i < values.length; i++) if (values[i] == cur) sel = i;
  new Sheet(this, title, BG, TEXT, DIM, ACCENT, LIGHT)
   .choiceList(labels, sel, new Sheet.OnPick() {
    public void pick(int idx) {
     if (custom != null) custom.pick(values[idx]);
     else {
      SharedPreferences.Editor ed = store.edit().putInt(key, values[idx]);
      if ("theme".equals(key)) ed.remove("custom_bg").remove("custom_card").remove("custom_text");
      ed.apply();
     }
     applyTheme();
     page(tab);
    }
   }).show();
 }

 void background() {
  new Sheet(this, "Фон экрана", BG, TEXT, DIM, ACCENT, LIGHT)
   .choiceList(bgNames, store.getInt("background", 1), new Sheet.OnPick() {
    public void pick(int k) {
     if (k == 7) {
      startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 9);
     } else {
      store.edit().remove("custom_bg").putInt("background", k).apply();
      applyTheme();
      page(tab);
     }
    }
   }).show();
 }

 String engineName() { return new String[]{"Xray", "sing-box", "Xray Solo"}[Math.max(0, Math.min(2, store.getInt("engine", 0)))]; }

 void engine() {
  new Sheet(this, "Ядро подключения", BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.BOLT, "Xray (рекомендуется)", "Полная поддержка XHTTP, Hysteria2, групп и правил", store.getInt("engine", 0) == 0, false, new Runnable() {
    public void run() { store.edit().putInt("engine", 0).apply(); page(tab); }
   })
   .item(Symbol.LAYERS, "sing-box", "VLESS (tcp/ws/grpc/httpupgrade), VMess, Trojan, SS, Hy2", store.getInt("engine", 0) == 1, false, new Runnable() {
    public void run() { store.edit().putInt("engine", 1).apply(); page(tab); }
   })
   .item(Symbol.SPEED, "Xray Solo", "Один сервер напрямую без правил маршрутизации", store.getInt("engine", 0) == 2, false, new Runnable() {
    public void run() { store.edit().putInt("engine", 2).apply(); page(tab); }
   }).show();
 }

 void manage(final int k) {
  final JSONObject sub = lib.items.get(k);
  new Sheet(this, sub.optString("title"), BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.CHECK, "Выбрать активной", null, k == lib.active, false, new Runnable() {
    public void run() { lib.active = k; times = null; query = ""; stars = false; save(); page(0); }
   })
   .item(Symbol.REFRESH, "Обновить подписку", null, false, false, new Runnable() {
    public void run() { fetch(null, k); }
   })
   .item(Symbol.SLIDERS, "Настройки подписки", "Автообновление, сортировка, HWID, User-Agent", false, false, new Runnable() {
    public void run() { openSubSettings(k); }
   })
   .item(Symbol.EDIT, "Переименовать", null, false, false, new Runnable() {
    public void run() {
     Sheet sh = new Sheet(Home.this, "Название", BG, TEXT, DIM, ACCENT, LIGHT);
     final EditText in = sh.inputField(sub.optString("title"), "Название подписки", InputType.TYPE_CLASS_TEXT);
     sh.button("Сохранить", true, new Runnable() {
      public void run() {
       String name = in.getText().toString().trim();
       if (!name.isEmpty() && name.length() <= 32) {
        field(sub, "renamed", true);
        field(sub, "title", name);
        page(tab);
       } else toast("От 1 до 32 символов");
      }
     }).show();
    }
   })
   .item(Symbol.TRASH, "Удалить с телефона", null, false, true, new Runnable() {
    public void run() { lib.remove(k); times = null; save(); page(2); }
   }).show();
 }

 void openCameraQr() {
  if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
   requestPermissions(new String[]{Manifest.permission.CAMERA}, 10);
   return;
  }
  startActivityForResult(new Intent(this, CameraScan.class).putExtra("accent", ACCENT), 11);
 }

 public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
  super.onRequestPermissionsResult(req, perms, res);
  if (req == 12) {
   Intent consent = android.net.VpnService.prepare(this);
   if (consent != null) { waiting = true; startActivityForResult(consent, 7); }
   else connect();
   return;
  }
  if (req == 10) {
   if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
    startActivityForResult(new Intent(this, CameraScan.class).putExtra("accent", ACCENT), 11);
   } else {
    toast("Нет доступа к камере — выбери QR из галереи");
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 8);
   }
  }
 }

 void edit() {
  new Sheet(this, "Добавить подписку", BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.KEY, "Ввести 5-минутный код", "Одноразовый код из бота Hundred VPN", false, false, new Runnable() { public void run() { entry(""); } })
   .item(Symbol.QR, "Сканировать QR камерой", "Наведи на экран ПК или другого телефона", false, false, new Runnable() { public void run() { openCameraQr(); } })
   .item(Symbol.LINK, "Импорт ссылки", "https://, vless://, hysteria2://, trojan://, vmess://, ss://", false, false, new Runnable() { public void run() { entry(""); } })
   .item(Symbol.CARD, "Вставить из буфера", null, false, false, new Runnable() {
    public void run() {
     ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
     if (clip == null || clip.getItemCount() == 0 || clip.getItemAt(0).getText() == null) { toast("В буфере нет текста"); return; }
     entry(clip.getItemAt(0).getText().toString());
    }
   })
   .item(Symbol.IMAGE, "Выбрать QR из галереи", null, false, false, new Runnable() {
    public void run() {
     startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 8);
    }
   }).show();
 }

 void entry(String initial) {
  Sheet sh = new Sheet(this, "Код или ссылка", BG, TEXT, DIM, ACCENT, LIGHT);
  sh.message("Введи 10-значный код из бота, https:// подписку или прямую ссылку (vless://, hy2://, trojan://, vmess://, ss://)");
  final EditText input = sh.inputField(initial, "XXXXX-XXXXX или https://...", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  input.setMaxLines(4);
  sh.button("Добавить", true, new Runnable() {
   public void run() { fetch(input.getText().toString().trim(), -1); }
  }).show();
 }

 void fetch(final String source, final int k) {
  if (busy) { toast("Подожди завершения текущей загрузки"); return; }
  if (k < 0 && (source == null || source.isEmpty())) { toast("Пустое поле"); return; }
  busy = true;
  refresh();
  final String id = getStableHwid();

  pool.execute(new Runnable() {
   public void run() {
    try {
     String src = k >= 0 ? lib.items.get(k).getString("url") : source;
     final Feed feed;
     final String storedUrl;
     if (src.startsWith("manual://")) {
      throw new IllegalArgumentException("Ручная ссылка не обновляется по сети");
     } else if (src.startsWith("vless://") || src.startsWith("vmess://") || src.startsWith("trojan://") || src.startsWith("ss://") || src.startsWith("socks://") || src.startsWith("hysteria2://") || src.startsWith("hy2://")) {
      JSONArray rows = Profiles.parseShareLinks(src);
      if (rows.length() == 0) throw new IllegalArgumentException();
      feed = new Feed(rows, "Импорт (" + rows.length() + ")", "", null, "0");
      storedUrl = "manual://" + UUID.randomUUID().toString().substring(0, 8);
     } else if (src.startsWith("https://")) {
      JSONObject subObj = k >= 0 ? lib.items.get(k) : null;
      boolean sendH = subObj == null ? Profiles.isHundUrl(src) : subObj.optBoolean("send_hwid", Profiles.isHundUrl(src));
      int toSec = subObj == null ? 10 : subObj.optInt("timeout_sec", 10);
      feed = Profiles.loadWithPrefs(src, id, sendH, toSec);
      storedUrl = src.matches("https://api[.]hund[.]work/sub/[a-zA-Z0-9_-]{8,64}(/json)?")
        ? Profiles.url(src).replaceFirst("/json$", "") : src;
     } else {
      String redeemed = Profiles.redeem(src.toUpperCase(Locale.ROOT).replaceAll("[\\s-]", ""), id);
      storedUrl = Profiles.url(redeemed).replaceFirst("/json$", "");
      feed = Profiles.loadWithPrefs(storedUrl, id, true, 10);
     }
     runOnUiThread(new Runnable() {
      public void run() {
       if (isDestroyed()) return;
       busy = false;
       try {
        lib.put(storedUrl, feed.rows, k < 0);
        JSONObject book = lib.items.get(k < 0 ? lib.active : k);
        book.put("meta", feed.info);
        if (k < 0 && !book.has("send_hwid")) book.put("send_hwid", Profiles.isHundUrl(storedUrl));
        if (!book.optBoolean("renamed") && !feed.info.optString("title").isEmpty()) {
         book.put("title", feed.info.getString("title"));
        }
        save();
        times = null;
        query = "";
        stars = false;
        sort = false;
        page(k < 0 ? 0 : tab);
        toast("Загружено локаций: " + feed.rows.length());
       } catch (Exception e) { toast("Ошибка сохранения"); }
      }
     });
    } catch (final Exception e) {
     final String errMsg = e.getMessage() == null ? "" : e.getMessage();
     runOnUiThread(new Runnable() {
      public void run() {
       if (!isDestroyed()) {
        busy = false;
        refresh();
        toast(errMsg.contains("Неподдерживаемое приложение") ? "Неподдерживаемое приложение" : "Не удалось добавить. Проверь код, ссылку и сеть.");
       }
      }
     });
    }
   }
  });
 }

 void scan(final Uri uri, final boolean photo) {
  pool.execute(new Runnable() {
   public void run() {
    try {
     ImageDecoder.Source s = ImageDecoder.createSource(getContentResolver(), uri);
     Bitmap b = ImageDecoder.decodeBitmap(s, new ImageDecoder.OnHeaderDecodedListener() {
      public void onHeaderDecoded(ImageDecoder decoder, ImageDecoder.ImageInfo info, ImageDecoder.Source source) {
       decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
       int max = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
       decoder.setTargetSampleSize(Math.max(1, (max + 1279) / 1280));
      }
     });
     if (photo) {
      File tmpImg = new File(getFilesDir(), "back.jpg.tmp");
      File dstImg = new File(getFilesDir(), "back.jpg");
      try (java.io.FileOutputStream f = new java.io.FileOutputStream(tmpImg)) {
       if (!b.compress(Bitmap.CompressFormat.JPEG, 86, f)) throw new java.io.IOException();
      }
      if (!tmpImg.renameTo(dstImg)) { dstImg.delete(); tmpImg.renameTo(dstImg); }
      b.recycle();
      runOnUiThread(new Runnable() {
       public void run() {
        if (!isDestroyed()) {
         if (cachedPhoto != null) { if (root != null) root.photo = null; cachedPhoto.recycle(); cachedPhoto = null; }
         store.edit().putInt("background", 7).apply();
         applyTheme();
         page(tab);
        }
       }
      });
      return;
     }
     int w = b.getWidth(), h = b.getHeight();
     int[] pixels = new int[w * h];
     b.getPixels(pixels, 0, w, 0, 0, w, h);
     b.recycle();
     final String raw = Scan.read(w, h, pixels);
     runOnUiThread(new Runnable() { public void run() { if (!isDestroyed()) entry(raw); } });
    } catch (Exception e) {
     runOnUiThread(new Runnable() { public void run() { toast("Не удалось прочитать изображение"); } });
    }
   }
  });
 }

 void apps() {
  final android.content.pm.PackageManager pm = getPackageManager();
  final Set<String> selected = new HashSet<String>(store.getStringSet("bypass", Collections.<String>emptySet()));
  final Map<String, String> labels = new HashMap<String, String>();
  final Map<String, android.graphics.drawable.Drawable> icons = new HashMap<String, android.graphics.drawable.Drawable>();
  final List<String> allKeys = new ArrayList<String>();
  final boolean[] loaded = new boolean[]{false};

  final Sheet sh = new Sheet(this, "Напрямую, без VPN (" + selected.size() + ")", BG, TEXT, DIM, ACCENT, LIGHT);
  final EditText search = sh.inputField("", "Поиск по названию или пакету…", InputType.TYPE_CLASS_TEXT);
  final LinearLayout listBox = new LinearLayout(this);
  listBox.setOrientation(LinearLayout.VERTICAL);
  sh.view(listBox, 10);

  final String[] q = new String[]{""};
  final Runnable renderList = new Runnable() {
   public void run() {
    if (!loaded[0]) return;
    listBox.removeAllViews();
    List<String> shown = new ArrayList<String>();
    for (String pkg : allKeys) {
     String lbl = labels.get(pkg).toLowerCase(Locale.ROOT);
     if (q[0].isEmpty() || lbl.contains(q[0]) || pkg.toLowerCase(Locale.ROOT).contains(q[0])) shown.add(pkg);
    }
    Collections.sort(shown, new Comparator<String>() {
     public int compare(String a, String b) {
      boolean sa = selected.contains(a), sb = selected.contains(b);
      if (sa != sb) return sa ? -1 : 1;
      return labels.get(a).compareToIgnoreCase(labels.get(b));
     }
    });
    if (shown.isEmpty()) {
     TextView empty = makeText("Ничего не найдено", 13, DIM, false);
     empty.setGravity(Gravity.CENTER);
     empty.setPadding(0, dp(16), 0, dp(16));
     listBox.addView(empty);
     return;
    }
    for (final String pkg : shown) {
     LinearLayout row = new LinearLayout(Home.this);
     row.setGravity(Gravity.CENTER_VERTICAL);
     row.setPadding(dp(8), dp(7), dp(8), dp(7));
     android.graphics.drawable.Drawable ic = icons.get(pkg);
     if (ic != null) {
      ImageView iv = new ImageView(Home.this);
      iv.setImageDrawable(ic);
      row.addView(iv, new LinearLayout.LayoutParams(dp(28), dp(28)));
      row.addView(new View(Home.this), new LinearLayout.LayoutParams(dp(10), 1));
     }
     LinearLayout col = new LinearLayout(Home.this);
     col.setOrientation(LinearLayout.VERTICAL);
     col.addView(makeText(labels.get(pkg), 14, TEXT, false));
     col.addView(makeText(pkg, 10, DIM, false));
     row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
     final CheckBox cb = new CheckBox(Home.this);
     cb.setChecked(selected.contains(pkg));
     cb.setButtonTintList(ColorStateList.valueOf(ACCENT));
     cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
      public void onCheckedChanged(CompoundButton b, boolean on) {
       if (on) selected.add(pkg); else selected.remove(pkg);
      }
     });
     row.addView(cb);
     row.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { cb.setChecked(!cb.isChecked()); } });
     listBox.addView(row);
    }
   }
  };

  final ProgressBar appLoad = new ProgressBar(Home.this);
  listBox.addView(appLoad, new LinearLayout.LayoutParams(-2, -2));
  pool.execute(new Runnable() {
   public void run() {
    final Map<String, String> tmpLabels = new HashMap<String, String>();
    final Map<String, android.graphics.drawable.Drawable> tmpIcons = new HashMap<String, android.graphics.drawable.Drawable>();
    for (android.content.pm.ResolveInfo a : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
     String pkg = a.activityInfo.packageName;
     if (!pkg.equals(getPackageName())) {
      tmpLabels.put(pkg, a.loadLabel(pm).toString());
      tmpIcons.put(pkg, a.loadIcon(pm));
     }
    }
    for (String pkg : selected) if (!tmpLabels.containsKey(pkg)) tmpLabels.put(pkg, pkg);
    final List<String> tmpKeys = new ArrayList<String>(tmpLabels.keySet());
    runOnUiThread(new Runnable() {
     public void run() {
      if (isDestroyed()) return;
      labels.putAll(tmpLabels);
      icons.putAll(tmpIcons);
      allKeys.clear();
      allKeys.addAll(tmpKeys);
      loaded[0] = true;
      renderList.run();
     }
    });
   }
  });

  search.addTextChangedListener(new TextWatcher() {
   public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
   public void onTextChanged(CharSequence s, int start, int before, int count) {
    q[0] = s.toString().trim().toLowerCase(Locale.ROOT);
    renderList.run();
   }
   public void afterTextChanged(Editable s) {}
  });
  sh.button("Режим: " + (store.getBoolean("allow_mode", false) ? "Только выбранные" : "Все кроме выбранных"), false, new Runnable() {
   public void run() {
    store.edit().putBoolean("allow_mode", !store.getBoolean("allow_mode", false)).apply();
    if (Tunnel.state > 0) toast("Переподключись, чтобы применить");
    apps();
   }
  });
  sh.button("Сбросить все", false, new Runnable() {
   public void run() { store.edit().putStringSet("bypass", new HashSet<String>()).apply(); page(3); }
  });
  sh.button("Сохранить", true, new Runnable() {
   public void run() { store.edit().putStringSet("bypass", selected).apply(); page(3); }
  });
  sh.show();
 }

 void paintPingBadge(int idx, long ms) {
  TextView tv = pingBadges.get(idx);
  if (tv == null) return;
  String txt = ms == -4 ? "…" : (ms == -3 ? "—" : (ms == -2 ? "Авто" : (ms < 0 ? "Тайм-аут" : ms + " мс")));
  int col = ms == -4 ? ACCENT : (ms == -2 ? ACCENT : (ms >= 0 && ms < 200 ? ACCENT : (ms >= 200 && ms < 500 ? 0xfffbbf24 : (ms < 0 && ms != -3 ? 0xffff6b6b : DIM))));
  tv.setText(txt);
  tv.setTextColor(col);
  tv.setBackground(Glass.pill(Glass.alpha(col, ms == -3 ? 18 : 38), dp(10), Glass.alpha(col, ms == -3 ? 0 : 90), ms == -3 ? 0 : 1));
 }

 String probeUrl() {
  String custom = store.getString("probe_custom", "").trim();
  if (!custom.isEmpty() && custom.startsWith("https://")) return custom;
  int p = store.getInt("probe", 0);
  if (p == 1) return "https://cp.cloudflare.com/generate_204";
  if (p == 2) return "https://captive.apple.com/hotspot-detect.html";
  return "https://www.gstatic.com/generate_204";
 }

 void probeOne(final int k) {
  final JSONObject p = profiles.optJSONObject(k);
  if (p == null) return;
  if (Profiles.group(p)) { paintPingBadge(k, -2); return; }
  paintPingBadge(k, -4);
  if (times == null || times.length != profiles.length()) {
   times = new long[profiles.length()];
   Arrays.fill(times, -3);
  }
  final String url = probeUrl();
  pool.execute(new Runnable() {
   public void run() {
    long val = -1;
    try {
     Profiles.ensureAssets(getApplicationContext());
     go.Seq.setContext(getApplicationContext());
     Libv2ray.initCoreEnv(getFilesDir().getPath(), "");
     String cfg = Profiles.config(p, store.getInt("mtu", 1400)).toString();
     val = Libv2ray.measureOutboundDelay(cfg, url);
    } catch (Exception | LinkageError ignored) {}
    final long res = val;
    runOnUiThread(new Runnable() {
     public void run() {
      if (isDestroyed()) return;
      if (times != null && k < times.length) times[k] = res;
      paintPingBadge(k, res);
     }
    });
   }
  });
 }

 void probe(final boolean connectAfter) {
  completed.set(0);
  total = 0;
  for (int j = 0; j < profiles.length(); j++) {
   if (!connectAfter || Library.eligible(profiles.optJSONObject(j).optString("name"))) total++;
  }
  busy = true;
  if (times == null || times.length != profiles.length()) {
   times = new long[profiles.length()];
   Arrays.fill(times, -3);
  }
  for (int j = 0; j < profiles.length(); j++) {
   if (!connectAfter || Library.eligible(profiles.optJSONObject(j).optString("name"))) {
    paintPingBadge(j, Profiles.group(profiles.optJSONObject(j)) ? -2 : -4);
   }
  }
  refresh();

  final JSONArray data = profiles;
  final long[] values = new long[data.length()];
  Arrays.fill(values, -1);
  final String url = probeUrl();
  final int parallel = Math.min(6, Math.max(2, data.length()));
  final ExecutorService pingPool = Executors.newFixedThreadPool(parallel);
  activePingPool = pingPool;

  new Thread(new Runnable() {
   public void run() {
    try {
     Profiles.ensureAssets(getApplicationContext());
     go.Seq.setContext(getApplicationContext());
     Libv2ray.initCoreEnv(getFilesDir().getPath(), "");
     List<Future<?>> tasks = new ArrayList<Future<?>>();
     for (int j = 0; j < data.length(); j++) {
      final int k = j;
      final JSONObject p = data.optJSONObject(j);
      if (p == null) { completed.incrementAndGet(); continue; }
      if (connectAfter && !Library.eligible(p.optString("name"))) continue;
      if (Profiles.group(p)) {
       values[k] = -2;
       completed.incrementAndGet();
       runOnUiThread(new Runnable() { public void run() { if (!isDestroyed() && profiles == data) paintPingBadge(k, -2); } });
       continue;
      }
      final String cfg;
      try {
       cfg = Profiles.config(p, store.getInt("mtu", 1400)).toString();
      } catch (Exception bad) {
       completed.incrementAndGet();
       continue;
      }
      tasks.add(pingPool.submit(new Runnable() {
       public void run() {
        long res = -1;
        try { res = Libv2ray.measureOutboundDelay(cfg, url); }
        catch (Exception | LinkageError ignored) {}
        final long outVal = res;
        values[k] = outVal;
        completed.incrementAndGet();
        runOnUiThread(new Runnable() {
         public void run() {
          if (isDestroyed() || profiles != data) return;
          if (times != null && k < times.length) times[k] = outVal;
          paintPingBadge(k, outVal);
         }
        });
       }
      }));
     }
     for (Future<?> f : tasks) {
      try { f.get(); } catch (Exception ignored) {}
     }
    } catch (Exception | LinkageError ignored) {
    } finally {
     pingPool.shutdownNow();
     if (activePingPool == pingPool) activePingPool = null;
    }
    runOnUiThread(new Runnable() {
     public void run() {
      if (isDestroyed()) return;
      busy = false;
      if (profiles != data) { refresh(); return; }
      times = values;
      int best = Library.best(data, values);
      if (connectAfter && best >= 0) {
       toast("Лучший: " + data.optJSONObject(best).optString("name") + " (" + values[best] + " мс)");
       boolean autoPick = store.getBoolean("autoconnect_pick", false);
       onSelectServer(best);
       if (Tunnel.state <= 0 && !autoPick) authorize();
      } else {
       if (connectAfter) toast("Серверы не ответили на HTTPS-пинг");
       int sm = lib.current() == null ? 0 : lib.current().optInt("sort_mode", 0);
       if (sm == 1 && tab == 1) page(1);
       else refresh();
      }
     }
    });
   }
  }, "ping-all").start();
 }

 void toggle() {
  if (store.getBoolean("haptic", true) && powerBox != null) powerBox.performHapticFeedback(1);
  if (Tunnel.state > 0) {
   try { startService(new Intent(this, Tunnel.class).setAction("stop")); } catch (RuntimeException ex) { stopService(new Intent(this, Tunnel.class)); }
   Tunnel.detail = "Отключение…";
   refresh();
   return;
  }
  if (profiles.length() == 0) { edit(); return; }
  if (store.getBoolean("proxy_only", false)) connect();
  else authorize();
 }

 void authorize() {
  if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
   requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 12);
   return;
  }
  if (store.getBoolean("proxy_only", false)) { connect(); return; }
  Intent consent = android.net.VpnService.prepare(this);
  if (consent != null) { waiting = true; startActivityForResult(consent, 7); }
  else connect();
 }

 protected void onActivityResult(int request, int result, Intent data) {
  super.onActivityResult(request, result, data);
  if (request == 14) {
   if (result == RESULT_OK) appUnlocked = true;
   else { finishAffinity(); return; }
  }
  if (request == 15 && result == RESULT_OK && data != null && data.getData() != null) {
   exportThemeTo(data.getData());
  }
  if (request == 16 && result == RESULT_OK && data != null && data.getData() != null) {
   importThemeFrom(data.getData());
  }
  if (request == 13 && result == RESULT_OK && data != null && data.getData() != null) {
   loadCustomFont(data.getData());
  }
  if (request == 11) {
   if (result == RESULT_OK && data != null && data.hasExtra("qr")) entry(data.getStringExtra("qr"));
   else if (result == RESULT_FIRST_USER) {
    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 8);
   }
  }
  if ((request == 8 || request == 9) && result == RESULT_OK && data != null && data.getData() != null) {
   scan(data.getData(), request == 9);
  }
  if (request == 7) {
   waiting = false;
   if (result == RESULT_OK) connect();
   else toast("Android не дал разрешение на VPN");
  }
 }

 void connect() {
  final JSONObject p = profiles.optJSONObject(index);
  if (p == null) return;
  int mode = store.getInt("engine", 0);
  if (mode != 0) {
   try {
    if (mode == 1) Box.convert(p, 1080, "check");
    else Profiles.single(p);
   } catch (Exception e) {
    new Sheet(this, "Нужен Xray", BG, TEXT, DIM, ACCENT, LIGHT)
     .message("Выбранный сервер не поддерживается в этом режиме (например XHTTP). Переключиться на Xray?")
     .button("Выбрать Xray", true, new Runnable() {
      public void run() { store.edit().putInt("engine", 0).apply(); page(0); connect(); }
     })
     .button("Отмена", false, null).show();
    return;
   }
  }
  try {
   startForegroundService(new Intent(this, Tunnel.class)
     .putExtra("name", p.optString("name")).putExtra("index", index));
  } catch (RuntimeException e) {
   toast("Android заблокировал запуск VPN");
  }
 }

 void syncPulse() {
  boolean shouldPulse = animLevel > 0 && store.getBoolean("pulse", true) && Tunnel.state > 0 && tab == 0 && currentLens != null;
  if (shouldPulse) {
   if (pulseAnim == null) {
    pulseAnim = ValueAnimator.ofFloat(0f, 1f);
    pulseAnim.setDuration(Tunnel.state == 1 ? 900 : 2200);
    pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
    pulseAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
     public void onAnimationUpdate(ValueAnimator a) {
      float f = (Float) a.getAnimatedValue();
      curPulse = (float) Math.sin(f * Math.PI);
      curSpin = (curSpin + 2.4f) % 360f;
      if (currentLens != null) currentLens.setAnim(f, curSpin);
     }
    });
    pulseAnim.start();
   }
  } else if (pulseAnim != null) {
   pulseAnim.cancel();
   pulseAnim = null;
   if (currentLens != null) currentLens.setAnim(0f, 0f);
  }
  boolean shouldFlow = animLevel >= 1 && store.getInt("perf_mode", 1) > 0 && (store.getBoolean("gradient_flow", true) || store.getInt("scene", 0) > 0);
  if (shouldFlow) {
   if (gradAnim == null) {
    gradAnim = ValueAnimator.ofFloat(0f, 1f);
    gradAnim.setDuration(14000);
    gradAnim.setRepeatCount(ValueAnimator.INFINITE);
    gradAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
     public void onAnimationUpdate(ValueAnimator a) {
      long now = SystemClock.elapsedRealtime();
      if (now - lastBgShift < 65) return;
      lastBgShift = now;
      float v = (Float) a.getAnimatedValue();
      int pm = store.getInt("perf_mode", 1);
      if (pm == 0) return;
      android.os.PowerManager pw = getSystemService(android.os.PowerManager.class);
      if (pw != null && pw.isPowerSaveMode()) return;
      float sp = store.getInt("scene_speed", 10) / 10f;
      if (root != null) root.tickScene(0.065f, sp, v);
     }
    });
    gradAnim.start();
   }
  } else if (gradAnim != null) {
   gradAnim.cancel();
   gradAnim = null;
  }
 }

 void refresh() {
  if (busyBanner != null) {
   busyBanner.setVisibility(busy ? View.VISIBLE : View.GONE);
   if (busy) busyBanner.setText(total > 0 ? tr("Замер пинга · ", "Pinging · ") + completed.get() + " / " + total : tr("Загрузка…", "Loading…"));
  }
  if (tab != 0 || statusText == null || powerBox == null) return;
  int s = Tunnel.state;

  if (busy) {
   statusText.setText(total > 0 ? tr("Проверка серверов · ", "Checking servers · ") + completed.get() + " / " + total : tr("Загрузка…", "Loading…"));
   statusText.setTextColor(ACCENT);
  } else if (s == 2) {
   statusText.setText(Tunnel.detail + elapsed());
   statusText.setTextColor(Tunnel.detail.contains("не отвечает") ? 0xffff956e : ACCENT);
  } else if (s == 1) {
   statusText.setText(Tunnel.detail.isEmpty() ? tr("Запуск VPN…", "Starting VPN…") : Tunnel.detail);
   statusText.setTextColor(TEXT);
  } else if (s < 0) {
   statusText.setText(Tunnel.detail);
   statusText.setTextColor(0xffff6b6b);
  } else {
   statusText.setText(profiles.length() == 0 ? tr("Подписка не добавлена", "No subscription added") : tr("Готово к подключению", "Ready to connect"));
   statusText.setTextColor(TEXT);
  }

  Meter m = Tunnel.meter;
  if (s == 2) {
   speedText.setVisibility(View.VISIBLE);
   speedText.setText("↓ " + Meter.bytes(m.down) + "/с   ·   ↑ " + Meter.bytes(m.up) + "/с   ·   " + Meter.bytes(m.rx + m.tx));
   if (speedGraph != null) speedGraph.push(m.down + m.up);
  } else if (s == 0 && profiles.length() > 0) {
   speedText.setVisibility(View.VISIBLE);
   speedText.setText(store.getBoolean("proxy_only", false) ? tr("Режим: локальный прокси 10808/10809", "Mode: local proxy 10808/10809") : (tr("Ядро: ", "Core: ") + engineName()));
  } else {
   speedText.setVisibility(View.GONE);
  }

  String pTxt = busy ? tr("Проверка", "Checking") : (s == 2 ? tr("Отключить", "Disconnect") : (s == 1 ? tr("Запуск", "Starting") : (profiles.length() == 0 ? tr("Начать", "Start") : tr("Подключить", "Connect"))));
  int iconColor = s == 2 ? ACCENT : (s < 0 ? 0xffff6b6b : TEXT);
  if (powerLabel != null) {
   powerLabel.setText(pTxt);
   powerLabel.setTextColor(iconColor);
   powerLabel.setVisibility(store.getBoolean("btn_icon_only", false) ? View.GONE : View.VISIBLE);
  }
  int curStyle = store.getInt("btn_style", 0);
  int lensKey = ACCENT ^ (ACCENT2 * 31) ^ (curStyle * 997) ^ buttonRadius ^ (LIGHT ? 1 : 0);
  if (lastPowerState != s || lastPowerAccent != lensKey) {
   lastPowerState = s;
   lastPowerAccent = lensKey;
   if (powerIcon != null) powerIcon.setImageDrawable(new Symbol(Symbol.POWER, iconColor, dp(compact ? 38 : 48)));
   currentLens = new Lens(ACCENT, ACCENT2, s, dp(buttonRadius), LIGHT, curStyle);
   powerBox.setBackground(currentLens);
   if (pulseAnim != null) { pulseAnim.cancel(); pulseAnim = null; }
  }
  syncPulse();
 }

 String elapsed() {
  if (!store.getBoolean("timer", true)) return "";
  long t = Math.max(0, (SystemClock.elapsedRealtime() - Tunnel.since) / 1000);
  return String.format(Locale.ROOT, " · %02d:%02d:%02d", t / 3600, (t / 60) % 60, t % 60);
 }

 final Runnable tick = new Runnable() {
  public void run() { if (Tunnel.state != 0 || busy || lastPowerState != Tunnel.state) refresh(); timer.postDelayed(this, 1000); }
 };


 void openColorStudio() {
  new Sheet(this, "Палитра цветов (RGB / HEX)", BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.BOLT, "Второй цвет градиента", ColorPicker.toHex(ACCENT2), false, false, new Runnable() {
    public void run() {
     ColorPicker.show(Home.this, "Второй цвет градиента", ACCENT2, BG, TEXT, DIM, ACCENT, LIGHT, new ColorPicker.OnPick() {
      public void picked(int c) { store.edit().putInt("custom_accent2", c).apply(); applyTheme(); page(3); }
     });
    }
   })
   .item(Symbol.LAYERS, "Переливание градиента: " + (store.getBoolean("gradient_flow", true) ? "Вкл" : "Выкл"), "Плавный перелив фона, кнопки и активных карт", store.getBoolean("gradient_flow", true), false, new Runnable() {
    public void run() { store.edit().putBoolean("gradient_flow", !store.getBoolean("gradient_flow", true)).apply(); applyTheme(); syncPulse(); page(3); }
   })
   .item(Symbol.BOLT, "Акцент и неон", ColorPicker.toHex(ACCENT), false, false, new Runnable() {
    public void run() {
     ColorPicker.show(Home.this, "Акцент и неон", ACCENT, BG, TEXT, DIM, ACCENT, LIGHT, new ColorPicker.OnPick() {
      public void picked(int c) { store.edit().putInt("custom_accent", c).apply(); applyTheme(); page(3); }
     });
    }
   })
   .item(Symbol.IMAGE, "Цвет фона", ColorPicker.toHex(BG), false, false, new Runnable() {
    public void run() {
     ColorPicker.show(Home.this, "Цвет фона", BG, BG, TEXT, DIM, ACCENT, LIGHT, new ColorPicker.OnPick() {
      public void picked(int c) { store.edit().putInt("custom_bg", c).apply(); applyTheme(); page(3); }
     });
    }
   })
   .item(Symbol.CARD, "Цвет карточек", ColorPicker.toHex(CARD), false, false, new Runnable() {
    public void run() {
     ColorPicker.show(Home.this, "Цвет карточек", CARD, BG, TEXT, DIM, ACCENT, LIGHT, new ColorPicker.OnPick() {
      public void picked(int c) { store.edit().putInt("custom_card", c).apply(); applyTheme(); page(3); }
     });
    }
   })
   .item(Symbol.TYPE, "Цвет текста", ColorPicker.toHex(TEXT), false, false, new Runnable() {
    public void run() {
     ColorPicker.show(Home.this, "Цвет текста", TEXT, BG, TEXT, DIM, ACCENT, LIGHT, new ColorPicker.OnPick() {
      public void picked(int c) { store.edit().putInt("custom_text", c).apply(); applyTheme(); page(3); }
     });
    }
   })
   .item(Symbol.PALETTE, "Подобрать цвета из фото", "Авто-палитра из установленного фона", false, false, new Runnable() {
    public void run() { applyPhotoPalette(); }
   })
   .item(Symbol.REFRESH, "Сбросить свои цвета", "Вернуть стандартную палитру темы", false, true, new Runnable() {
    public void run() {
     store.edit().remove("custom_accent").remove("custom_accent2").remove("custom_bg").remove("custom_card").remove("custom_text").apply();
     applyTheme(); page(3);
    }
   }).show();
 }

 void openLogs() {
  if (lastCrashText.isEmpty()) {
   File sc = new File(getFilesDir(), "crash_saved.txt");
   if (sc.exists() && sc.length() > 0) {
    try {
     byte[] cb = new byte[(int) Math.min(8192, sc.length())];
     try (java.io.FileInputStream fis = new java.io.FileInputStream(sc)) { fis.read(cb); }
     lastCrashText = new String(cb, "UTF-8");
    } catch (Exception ignored) {}
   }
  }
  final String text = AppLog.dump() + "\nПротоколы: " + Profiles.protocolSummary(profiles)
    + (Tunnel.lastError.isEmpty() ? "" : "\nПоследняя ошибка: " + Tunnel.lastError)
    + (lastCrashText.isEmpty() ? "" : "\nПоследний краш:\n" + lastCrashText);
  Sheet sh = new Sheet(this, "Логи и диагностика", BG, TEXT, DIM, ACCENT, LIGHT);
  TextView tv = new TextView(this);
  tv.setText(text);
  tv.setTextSize(11);
  tv.setTypeface(Typeface.MONOSPACE);
  tv.setTextColor(TEXT);
  tv.setPadding(dp(10), dp(10), dp(10), dp(10));
  tv.setBackground(Glass.pill(LIGHT ? 0x10000000 : 0x66000000, dp(12), LIGHT ? 0x18000000 : 0x22ffffff, 1));
  sh.view(tv, 10);
  sh.button("Скопировать логи", true, new Runnable() {
   public void run() {
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("logs", text));
   }
  });
  sh.button("Скопировать конфиг (без ключей)", false, new Runnable() {
   public void run() {
    String cfg = AppLog.lastConfigMasked.isEmpty() ? "Конфиг ещё не запускался" : AppLog.lastConfigMasked;
    getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("cfg", cfg));
    toast("Замаскированный конфиг скопирован");
   }
  });
  sh.button("Очистить логи", false, new Runnable() {
   public void run() { AppLog.clear(); lastCrashText = ""; new File(getFilesDir(), "crash_saved.txt").delete(); toast("Очищено"); }
  });
  sh.show();
 }

 void openUpdates() {
  final String readyVer = Updater.readyCachedVersion(this);
  Sheet sh = new Sheet(this, tr("Обновления", "Updates"), BG, TEXT, DIM, ACCENT, LIGHT);
  sh.message(tr("Текущая версия: ", "Current version: ") + Updater.currentVersion(this) + "\nРепозиторий: HundredLTD/HundredOne"
    + (readyVer != null ? "\nГотово к установке: " + readyVer : ""));
  if (readyVer != null) {
   sh.item(Symbol.BOLT, tr("Установить скачанную " + readyVer, "Install downloaded " + readyVer), null, true, false, new Runnable() {
    public void run() { Updater.launchInstaller(Home.this); }
   });
  }
  sh.item(Symbol.REFRESH, tr("Проверить сейчас", "Check now"), null, false, false, new Runnable() {
   public void run() { checkUpdate(true); }
  });
  sh.item(Symbol.CHECK, tr("Автопроверка при запуске: ", "Auto check on start: ") + (store.getBoolean("auto_update", true) ? tr("Вкл", "On") : tr("Выкл", "Off")),
    null, store.getBoolean("auto_update", true), false, new Runnable() {
   public void run() {
    store.edit().putBoolean("auto_update", !store.getBoolean("auto_update", true)).apply();
    openUpdates();
   }
  });
  sh.show();
 }

 void checkUpdate(final boolean manual) {
  pool.execute(new Runnable() {
   public void run() {
    try {
     final Updater.Info info = Updater.fetchLatest(Updater.DEFAULT_SOURCE);
     final String cur = Updater.currentVersion(Home.this);
     final boolean newer = Updater.compareVersions(info.version, cur) > 0;
     AppLog.i("Update", "Локально=" + cur + " на сервере=" + info.version);
     if (!newer) {
      Updater.clearCachedApk(Home.this);
      if (manual) {
       runOnUiThread(new Runnable() {
        public void run() { if (!isDestroyed()) toast(tr("У тебя последняя версия (", "Latest version installed (") + cur + ")"); }
       });
      }
      return;
     }

     // Если не скачана эта версия — качаем тихо в фоне без лишних диалогов!
     String cachedVer = Updater.readyCachedVersion(Home.this);
     if (cachedVer == null || Updater.compareVersions(info.version, cachedVer) > 0) {
      if (manual) {
       runOnUiThread(new Runnable() {
        public void run() { if (!isDestroyed()) toast(tr("Найдена " + info.version + ", скачиваю в фоне…", "Found " + info.version + ", downloading…")); }
       });
      }
      Updater.downloadSilently(Home.this, info);
     }

     readyUpdateInfo = info;
     runOnUiThread(new Runnable() {
      public void run() {
       if (isDestroyed() || isFinishing()) return;
       if (tab == 0) page(0);
       if (!manual) return;
       new Sheet(Home.this, tr("Обновление " + info.version + " готово", "Update " + info.version + " ready"), BG, TEXT, DIM, ACCENT, LIGHT)
        .message(info.notes.isEmpty() ? tr("Файл уже скачан и проверен по SHA-256.", "APK downloaded and verified.") : info.notes)
        .button(tr("Установить сейчас", "Install now"), true, new Runnable() {
         public void run() { Updater.launchInstaller(Home.this); }
        })
        .button(tr("Позже", "Later"), false, null)
        .show();
      }
     });
    } catch (final Exception e) {
     AppLog.e("Update", "Проверка: " + e.getMessage());
     if (manual) {
      runOnUiThread(new Runnable() {
       public void run() { if (!isDestroyed()) toast(tr("Ошибка обновления: ", "Update error: ") + e.getMessage()); }
      });
     }
    }
   }
  });
 }


 void loadCustomFont(final Uri uri) {
  pool.execute(new Runnable() {
   public void run() {
    File tmp = new File(getFilesDir(), "custom_font.ttf.tmp");
    File target = new File(getFilesDir(), "custom_font.ttf");
    try {
     long total = 0;
     try (java.io.InputStream in = getContentResolver().openInputStream(uri);
          java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
      byte[] buf = new byte[16384];
      int n;
      while ((n = in.read(buf)) != -1) {
       total += n;
       if (total > 15 * 1024 * 1024) throw new java.io.IOException("Файл слишком большой");
       out.write(buf, 0, n);
      }
     }
     byte[] hdr = new byte[4];
     int readN;
     try (java.io.FileInputStream fis = new java.io.FileInputStream(tmp)) { readN = fis.read(hdr); }
     boolean okMagic = readN == 4 && ((hdr[0]==0 && hdr[1]==1 && hdr[2]==0 && hdr[3]==0)
       || (hdr[0]=='O' && hdr[1]=='T' && hdr[2]=='T' && hdr[3]=='O')
       || (hdr[0]=='t' && hdr[1]=='r' && hdr[2]=='u' && hdr[3]=='e')
       || (hdr[0]=='t' && hdr[1]=='t' && hdr[2]=='c' && hdr[3]=='f'));
     if (!okMagic) throw new java.io.IOException("Неверный формат шрифта");
     if (!tmp.renameTo(target)) { target.delete(); if (!tmp.renameTo(target)) throw new java.io.IOException(); }
     final Typeface tf = Typeface.createFromFile(target);
     runOnUiThread(new Runnable() {
      public void run() {
       if (isDestroyed()) return;
       customFont = tf;
       store.edit().putInt("font", 4).apply();
       applyTheme();
       page(3);
       toast("Шрифт загружен!");
      }
     });
    } catch (Exception e) {
     if (tmp.exists()) tmp.delete();
     runOnUiThread(new Runnable() {
      public void run() { toast("Не удалось загрузить шрифт (нужен .ttf или .otf)"); }
     });
    }
   }
  });
 }

 void openFaq() {
  new Sheet(this, tr("Справка", "Help & FAQ"), BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.KEY, tr("Как добавить подписку", "How to add a subscription"),
     tr("Введи код активации, отсканируй QR-код камерой или вставь любую https://, vless://, hy2://, trojan://, vmess://, ss:// ссылку.",
        "Enter an activation code, scan a QR code, or paste any https://, vless://, hy2://, trojan://, vmess:// or ss:// link."), false, false, null)
   .item(Symbol.BOLT, tr("Как работает «Лучший пинг»", "How Best Ping works"),
     tr("Приложение параллельно проверяет все доступные локации и автоматически переключает на самую быструю.",
        "The app pings all available locations in parallel and connects to the fastest one."), false, false, null)
   .item(Symbol.LAYERS, tr("Xray vs sing-box", "Xray vs sing-box"),
     tr("Рекомендуется Xray — он поддерживает все современные транспорты, включая XHTTP и группы автовыбора.",
        "Xray is recommended as it supports all modern transports including XHTTP and balancer groups."), false, false, null)
   .item(Symbol.SPEED, tr("Не грузит сайт или таймаут", "Site won't load or timeout"),
     tr("Нажми «Замер пинга» и выбери рабочую локацию — переключение происходит бесшовно без разрыва VPN.",
        "Run a ping test and pick a working location — switching is seamless without dropping VPN."), false, false, null)
   .item(Symbol.APPS, tr("Не открываются локальные сервисы", "Local apps won't open"),
     tr("Добавь банки или нужные приложения в «Приложения без VPN» — они пойдут напрямую.",
        "Add banking or local apps to Bypass VPN so they connect directly."), false, false, null)
   .button(tr("Понятно", "Got it"), true, null)
   .show();
 }

 void openSchemes() {
  final String[] list = new String[]{
   "hundredone://connect",
   "hundredone://disconnect",
   "hundredone://toggle",
   "hundredone://code/XXXXX-XXXXX",
   "hundredone://add/https://..."
  };
  final String[] desc = new String[]{
   "Запустить VPN туннель",
   "Остановить VPN туннель",
   "Переключить состояние VPN",
   "Сразу активировать 5-минутный код с сайта/бота",
   "Импортировать подписку или vless:// ссылку"
  };
  Sheet sh = new Sheet(this, "URL-схемы (нажми чтобы скопировать)", BG, TEXT, DIM, ACCENT, LIGHT);
  for (int i = 0; i < list.length; i++) {
   final String s = list[i];
   sh.item(Symbol.LINK, s, desc[i], false, false, new Runnable() {
    public void run() {
     getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("scheme", s));
     toast("Скопировано: " + s);
    }
   });
  }
  sh.show();
 }

 protected void onNewIntent(Intent intent) {
  super.onNewIntent(intent);
  setIntent(intent);
  handleDeepLink(intent);
 }

 void handleDeepLink(Intent intent) {
  if (intent != null && intent.hasExtra("open_tab")) {
   int ot = Math.max(0, Math.min(3, intent.getIntExtra("open_tab", 0)));
   intent.removeExtra("open_tab");
   page(ot);
  }
  if (intent != null && intent.getBooleanExtra("quick_start", false)) {
   intent.removeExtra("quick_start");
   if (Tunnel.state <= 0 && profiles.length() > 0) authorize();
  }
  if (intent == null || intent.getData() == null) return;
  Uri u = intent.getData();
  if (!"hundredone".equalsIgnoreCase(u.getScheme())) return;
  intent.setData(null);
  String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
  String path = u.getPath() == null ? "" : u.getPath();
  if (path.startsWith("/")) path = path.substring(1);
  boolean autoCtl = store.getBoolean("allow_deeplink_ctl", false);

  if ("connect".equals(host) || "disconnect".equals(host) || "toggle".equals(host)) {
   final String act = host;
   Runnable runAct = new Runnable() {
    public void run() {
     if ("connect".equals(act)) { if (Tunnel.state <= 0 && profiles.length() > 0) authorize(); }
     else if ("disconnect".equals(act)) { if (Tunnel.state > 0) toggle(); }
     else toggle();
    }
   };
   if (autoCtl) { runAct.run(); return; }
   String msg = "connect".equals(act) ? tr("Запустить VPN?", "Start VPN?") : ("disconnect".equals(act) ? tr("Отключить VPN?", "Disconnect VPN?") : tr("Переключить VPN?", "Toggle VPN?"));
   new Sheet(this, msg, BG, TEXT, DIM, ACCENT, LIGHT)
    .button(tr("Подтвердить", "Confirm"), true, runAct)
    .button(tr("Отмена", "Cancel"), false, null).show();
  } else if ("theme".equals(host) && !path.isEmpty()) {
   final String tid = path;
   new Sheet(this, "Применить тему?", BG, TEXT, DIM, ACCENT, LIGHT)
    .message("Встроенная тема: " + tid)
    .button("Применить", true, new Runnable() {
     public void run() {
      if (ThemeStore.applyPresetById(store, tid)) { applyTheme(); page(0); toast("Тема применена!"); }
      else toast("Тема не найдена: " + tid);
     }
    }).button("Отмена", false, null).show();
  } else if ("code".equals(host) && !path.isEmpty()) {
   final String cVal = path;
   new Sheet(this, tr("Активировать код?", "Activate code?"), BG, TEXT, DIM, ACCENT, LIGHT)
    .message(cVal)
    .button(tr("Активировать", "Activate"), true, new Runnable() { public void run() { fetch(cVal, -1); } })
    .button(tr("Отмена", "Cancel"), false, null).show();
  } else if ("add".equals(host)) {
   String raw = u.getQueryParameter("url");
   if (raw == null || raw.isEmpty()) {
    raw = path;
    if (u.getEncodedQuery() != null && !u.getEncodedQuery().isEmpty()) raw += "?" + u.getEncodedQuery();
    if (u.getEncodedFragment() != null && !u.getEncodedFragment().isEmpty()) raw += "#" + u.getEncodedFragment();
   }
   if (raw.startsWith("https://") || raw.startsWith("vless://") || raw.startsWith("hy2://")
       || raw.startsWith("hysteria2://") || raw.startsWith("trojan://") || raw.startsWith("vmess://")
       || raw.startsWith("ss://") || raw.startsWith("socks://")) {
    final String safeUrl = raw;
    new Sheet(this, tr("Добавить подписку из ссылки?", "Add subscription from link?"), BG, TEXT, DIM, ACCENT, LIGHT)
     .message(safeUrl.length() > 140 ? safeUrl.substring(0, 140) + "…" : safeUrl)
     .button(tr("Добавить", "Add"), true, new Runnable() { public void run() { fetch(safeUrl, -1); } })
     .button(tr("Отмена", "Cancel"), false, null).show();
   } else if (!raw.isEmpty()) {
    toast(tr("Небезопасная ссылка отклонена", "Unsafe link rejected"));
   }
  }
 }


 void openThemeGallery() {
  Sheet sh = new Sheet(this, "Готовые темы (12)", BG, TEXT, DIM, ACCENT, LIGHT);
  for (final ThemeStore.Preset pr : ThemeStore.PRESETS) {
   sh.item(Symbol.PALETTE, pr.name, null, false, false, new Runnable() {
    public void run() { ThemeStore.applyPreset(store, pr); applyTheme(); page(3); }
   });
  }
  sh.show();
 }

 void applyPhotoPalette() {
  if (cachedPhoto == null || cachedPhoto.isRecycled()) {
   File pf = new File(getFilesDir(), "back.jpg");
   if (!pf.exists()) { toast("Сначала выбери своё фото в «Фон экрана»"); return; }
   BitmapFactory.Options opts = new BitmapFactory.Options();
   opts.inPreferredConfig = Bitmap.Config.RGB_565;
   cachedPhoto = BitmapFactory.decodeFile(pf.getPath(), opts);
  }
  if (cachedPhoto == null) { toast("Не удалось прочитать фото"); return; }
  Bitmap small = Bitmap.createScaledBitmap(cachedPhoto, 24, 24, true);
  int best1 = 0xff58efb9, best2 = 0xff00d4ff;
  float maxScore = -1f;
  float[] hsv = new float[3];
  for (int y = 0; y < 24; y++) {
   for (int x = 0; x < 24; x++) {
    int px = small.getPixel(x, y);
    Color.colorToHSV(px, hsv);
    float score = hsv[1] * 1.4f + hsv[2] * 0.6f;
    if (hsv[2] > 0.25f && score > maxScore) { maxScore = score; best1 = px | 0xff000000; }
   }
  }
  Color.colorToHSV(best1, hsv);
  hsv[0] = (hsv[0] + 45f) % 360f;
  hsv[1] = Math.max(0.55f, hsv[1]);
  hsv[2] = Math.max(0.80f, hsv[2]);
  best2 = Color.HSVToColor(hsv);
  small.recycle();
  store.edit().putInt("custom_accent", best1).putInt("custom_accent2", best2).apply();
  applyTheme();
  page(3);
  toast("Цвета подобраны из фото!");
 }



 void openScenePicker() {
  final String[] perfNames = new String[]{"Экономия (выкл)", "Баланс (30 FPS)", "Максимум (60 FPS)"};
  Sheet sh = new Sheet(this, "Живые сцены и батарея", BG, TEXT, DIM, ACCENT, LIGHT);
  sh.choiceList(SceneEngine.NAMES, Math.max(0, Math.min(6, store.getInt("scene", 0))), new Sheet.OnPick() {
   public void pick(int idx) { store.edit().putInt("scene", idx).apply(); applyTheme(); syncPulse(); page(3); }
  });
  sh.slider("Плотность (0-мало, 2-много)", 0, 2, store.getInt("scene_density", 1), "", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("scene_density", v).apply(); applyTheme(); }
  });
  sh.slider("Скорость сцены", 5, 20, store.getInt("scene_speed", 10), "x0.1", new Sheet.OnSlide() {
   public void change(int v) { store.edit().putInt("scene_speed", v).apply(); }
  });
  sh.button("Режим: " + perfNames[Math.max(0, Math.min(2, store.getInt("perf_mode", 1)))], false, new Runnable() {
   public void run() { pickSheet("Производительность", "perf_mode", perfNames, new int[]{0, 1, 2}, 1); }
  });
  sh.show();
 }

 void openDashboardBuilder() {
  new Sheet(this, "Конструктор Главной", BG, TEXT, DIM, ACCENT, LIGHT)
   .item(Symbol.LAYERS, "Макет: Classic", "Все карточки + график", "Classic".equals(store.getString("dash_preset", "Classic")), false, new Runnable() {
    public void run() { store.edit().putString("dash_preset", "Classic").putBoolean("dash_show_graph", true).putBoolean("compact", false).apply(); applyTheme(); page(0); }
   })
   .item(Symbol.BOLT, "Макет: Minimal", "Чистый экран, компактно, без графика", "Minimal".equals(store.getString("dash_preset", "Classic")), false, new Runnable() {
    public void run() { store.edit().putString("dash_preset", "Minimal").putBoolean("dash_show_graph", false).putBoolean("compact", true).apply(); applyTheme(); page(0); }
   })
   .item(Symbol.SPEED, "График скорости: " + (store.getBoolean("dash_show_graph", true) ? "Показан" : "Скрыт"), null, store.getBoolean("dash_show_graph", true), false, new Runnable() {
    public void run() { store.edit().putBoolean("dash_show_graph", !store.getBoolean("dash_show_graph", true)).apply(); page(0); }
   }).show();
 }

 void openIconPicker() {
  final String[] names = new String[]{"Classic", "Black", "Neon", "Minimal"};
  final String[] cls = new String[]{".IconClassic", ".IconBlack", ".IconNeon", ".IconMinimal"};
  String cur = store.getString("app_icon_name", "Classic");
  Sheet sh = new Sheet(this, "Иконка приложения", BG, TEXT, DIM, ACCENT, LIGHT);
  sh.message("Ярлык на рабочем столе обновится через пару секунд.");
  for (int i = 0; i < names.length; i++) {
   final int k = i;
   sh.item(Symbol.CARD, names[i], null, cur.equals(names[i]), false, new Runnable() {
    public void run() {
     android.content.pm.PackageManager pm = getPackageManager();
     pm.setComponentEnabledSetting(new ComponentName(Home.this, getPackageName() + cls[k]),
       android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP);
     for (int j = 0; j < cls.length; j++) {
      if (j != k) pm.setComponentEnabledSetting(new ComponentName(Home.this, getPackageName() + cls[j]),
        android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP);
     }
     store.edit().putString("app_icon_name", names[k]).apply();
     toast("Иконка изменена на " + names[k]);
     page(3);
    }
   });
  }
  sh.show();
 }

 void openThemeFiles() {
  new Sheet(this, "Темы .hundredtheme", BG, TEXT, DIM, ACCENT, LIGHT)
   .message("Экспортируются только цвета, стекло и шрифт — без подписок, HWID, логов и паролей.")
   .item(Symbol.EXT, "Экспортировать текущую тему", "Сохранить файл .hundredtheme", false, false, new Runnable() {
    public void run() {
     Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "my-theme.hundredtheme");
     startActivityForResult(i, 15);
    }
   })
   .item(Symbol.LINK, "Импортировать .hundredtheme", "Открыть сохранённый файл темы", false, false, new Runnable() {
    public void run() {
     Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
     startActivityForResult(i, 16);
    }
   }).show();
 }

 void exportThemeTo(final Uri uri) {
  pool.execute(new Runnable() {
   public void run() {
    try {
     String json = ThemeStore.exportJson(store, "Hundred Theme");
     try (java.io.OutputStream os = getContentResolver().openOutputStream(uri)) {
      os.write(json.getBytes("UTF-8"));
     }
     runOnUiThread(new Runnable() { public void run() { toast("Тема сохранена!"); } });
    } catch (Exception e) {
     runOnUiThread(new Runnable() { public void run() { toast("Ошибка экспорта темы"); } });
    }
   }
  });
 }

 void importThemeFrom(final Uri uri) {
  pool.execute(new Runnable() {
   public void run() {
    try {
     java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
     try (java.io.InputStream in = getContentResolver().openInputStream(uri)) {
      byte[] buf = new byte[4096];
      int n;
      while ((n = in.read(buf)) != -1) {
       if (bos.size() + n > 65536) throw new java.io.IOException("Слишком большой файл");
       bos.write(buf, 0, n);
      }
     }
     final String name = ThemeStore.importJson(bos.toString("UTF-8"), store);
     runOnUiThread(new Runnable() {
      public void run() { if (!isDestroyed()) { applyTheme(); syncPulse(); page(3); toast("Применена тема: " + name); } }
     });
    } catch (Exception e) {
     runOnUiThread(new Runnable() { public void run() { toast("Неверный файл .hundredtheme"); } });
    }
   }
  });
 }

 void openNetCheck() {
  final Sheet sh = new Sheet(this, "Проверка IP и сервисов", BG, TEXT, DIM, ACCENT, LIGHT);
  final TextView tv = makeText("Запрос выполняется на ipwho.is, YouTube, Telegram, Discord и ChatGPT…", 13, DIM, false);
  sh.view(tv, 12);
  sh.show();
  pool.execute(new Runnable() {
   public void run() {
    final String rep = NetCheck.runReport();
    runOnUiThread(new Runnable() {
     public void run() {
      if (!isDestroyed()) { tv.setText(rep); tv.setTextColor(TEXT); }
     }
    });
   }
  });
 }

 protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }
 protected void onResume() {
  super.onResume();
  if (store.getBoolean("app_lock", false) && AppLock.isDeviceSecure(this) && !appUnlocked && (SystemClock.elapsedRealtime() - lastPauseMs > 15000 || lastPauseMs == 0)) {
   if (AppLock.prompt(this, 14)) return;
  }
  tick.run();
  syncPulse();
 }
 protected void onPause() {
  lastPauseMs = SystemClock.elapsedRealtime();
  appUnlocked = false;
  timer.removeCallbacks(tick);
  if (pulseAnim != null) { pulseAnim.cancel(); pulseAnim = null; }
  if (gradAnim != null) { gradAnim.cancel(); gradAnim = null; }
  super.onPause();
 }
 protected void onDestroy() {
  if (pulseAnim != null) { pulseAnim.cancel(); pulseAnim = null; }
  if (gradAnim != null) { gradAnim.cancel(); gradAnim = null; }
  if (cachedPhoto != null) { cachedPhoto.recycle(); cachedPhoto = null; }
  if (activePingPool != null) activePingPool.shutdownNow();
  pool.shutdownNow();
  super.onDestroy();
 }
 public void onBackPressed() { if (tab != 0) page(0); else super.onBackPressed(); }
}
