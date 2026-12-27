package work.hund.one;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.*;
import android.widget.*;

final class Sheet {
 final Context ctx;
 final int bg, text, dim, accent;
 final boolean light;
 final Dialog dialog;
 final LinearLayout root;
 final LinearLayout content;

 interface OnPick { void pick(int index); }
 interface OnSlide { void change(int value); }

 Sheet(Context ctx, String title, int bg, int text, int dim, int accent, boolean light) {
  this.ctx = ctx;
  this.bg = bg;
  this.text = text;
  this.dim = dim;
  this.accent = accent;
  this.light = light;

  dialog = new Dialog(ctx);
  dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout wrap = new LinearLayout(ctx);
  wrap.setOrientation(LinearLayout.VERTICAL);
  wrap.setPadding(dp(12), dp(12), dp(12), dp(14));

  root = new LinearLayout(ctx);
  root.setOrientation(LinearLayout.VERTICAL);
  root.setPadding(dp(18), dp(12), dp(18), dp(16));
  GradientDrawable panel = new GradientDrawable(
    GradientDrawable.Orientation.TOP_BOTTOM,
    light ? new int[]{0xfaffffff, 0xf2f0f4fc} : new int[]{0xf2131e1b, 0xf60a100e}
  );
  panel.setCornerRadius(dp(26));
  panel.setStroke(dp(1), light ? 0x24000000 : Glass.alpha(accent, 90));
  root.setBackground(panel);

  View handle = new View(ctx);
  GradientDrawable hBg = new GradientDrawable();
  hBg.setColor(light ? 0x38000000 : 0x44ffffff);
  hBg.setCornerRadius(dp(3));
  handle.setBackground(hBg);
  LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(4));
  hlp.gravity = Gravity.CENTER_HORIZONTAL;
  hlp.bottomMargin = dp(12);
  root.addView(handle, hlp);

  if (title != null && !title.isEmpty()) {
   TextView tv = new TextView(ctx);
   tv.setText(title);
   tv.setTextSize(18);
   tv.setTextColor(text);
   tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
   tv.setPadding(dp(2), 0, dp(2), dp(10));
   root.addView(tv);
  }

  ScrollView sv = new ScrollView(ctx);
  sv.setVerticalScrollBarEnabled(false);
  content = new LinearLayout(ctx);
  content.setOrientation(LinearLayout.VERTICAL);
  sv.addView(content);
  root.addView(sv, new LinearLayout.LayoutParams(-1, -2));

  wrap.addView(root, new LinearLayout.LayoutParams(-1, -2));
  dialog.setContentView(wrap);

  Window w = dialog.getWindow();
  if (w != null) {
   w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
   w.setGravity(Gravity.BOTTOM);
   w.setLayout(-1, -2);
   w.setWindowAnimations(android.R.style.Animation_InputMethod);
   w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
   w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
   w.setDimAmount(0.58f);
   if (Build.VERSION.SDK_INT >= 31) {
    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
    w.getAttributes().setBlurBehindRadius(dp(22));
   }
  }
 }

 int dp(int n) { return Math.round(ctx.getResources().getDisplayMetrics().density * n); }

 Sheet message(String msg) {
  if (msg != null && !msg.isEmpty()) {
   TextView tv = new TextView(ctx);
   tv.setText(msg);
   tv.setTextSize(13);
   tv.setTextColor(dim);
   tv.setPadding(dp(2), 0, dp(2), dp(12));
   content.addView(tv);
  }
  return this;
 }

 Sheet view(View v, int bottomMarginDp) {
  LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
  lp.bottomMargin = dp(bottomMarginDp);
  content.addView(v, lp);
  return this;
 }

 Sheet item(int iconKind, String title, String subtitle, boolean selected, boolean danger, final Runnable action) {
  LinearLayout row = new LinearLayout(ctx);
  row.setOrientation(LinearLayout.HORIZONTAL);
  row.setGravity(Gravity.CENTER_VERTICAL);
  row.setPadding(dp(14), dp(13), dp(14), dp(13));
  GradientDrawable bg = new GradientDrawable();
  bg.setColor(selected ? Glass.alpha(accent, light ? 36 : 46) : (light ? 0x0e000000 : 0x14ffffff));
  bg.setCornerRadius(dp(16));
  if (selected) bg.setStroke(dp(1), Glass.alpha(accent, 160));
  row.setBackground(bg);

  int mainColor = danger ? 0xffff6b6b : (selected ? accent : text);
  if (iconKind >= 0) {
   ImageView iv = new ImageView(ctx);
   iv.setImageDrawable(new Symbol(iconKind, mainColor, dp(20)));
   row.addView(iv, new LinearLayout.LayoutParams(dp(20), dp(20)));
   row.addView(new View(ctx), new LinearLayout.LayoutParams(dp(12), 1));
  }

  LinearLayout col = new LinearLayout(ctx);
  col.setOrientation(LinearLayout.VERTICAL);
  TextView tv = new TextView(ctx);
  tv.setText(title);
  tv.setTextSize(15);
  tv.setTextColor(mainColor);
  tv.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
  col.addView(tv);
  if (subtitle != null && !subtitle.isEmpty()) {
   TextView sv = new TextView(ctx);
   sv.setText(subtitle);
   sv.setTextSize(12);
   sv.setTextColor(dim);
   col.addView(sv);
  }
  row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

  if (selected) {
   ImageView ch = new ImageView(ctx);
   ch.setImageDrawable(new Symbol(Symbol.CHECK, accent, dp(18)));
   row.addView(ch, new LinearLayout.LayoutParams(dp(18), dp(18)));
  }

  row.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) {
    dialog.dismiss();
    if (action != null) action.run();
   }
  });
  return view(row, 8);
 }

 Sheet choiceList(String[] labels, int selectedIndex, final OnPick onPick) {
  for (int i = 0; i < labels.length; i++) {
   final int idx = i;
   item(-1, labels[i], null, i == selectedIndex, false, new Runnable() {
    public void run() { onPick.pick(idx); }
   });
  }
  return this;
 }

 Sheet slider(String label, int min, int max, int current, final String suffix, final OnSlide onChange) {
  final TextView header = new TextView(ctx);
  header.setText(label + ": " + current + suffix);
  header.setTextSize(14);
  header.setTextColor(text);
  header.setPadding(dp(2), dp(2), dp(2), dp(4));
  content.addView(header);

  SeekBar bar = new SeekBar(ctx);
  bar.setMax(Math.max(1, max - min));
  bar.setProgress(Math.max(0, Math.min(max - min, current - min)));
  ColorStateList tint = ColorStateList.valueOf(accent);
  bar.setProgressTintList(tint);
  bar.setThumbTintList(tint);
  bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
   public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
    int val = min + p;
    header.setText(label + ": " + val + suffix);
    if (fromUser) onChange.change(val);
   }
   public void onStartTrackingTouch(SeekBar sb) {}
   public void onStopTrackingTouch(SeekBar sb) {}
  });
  return view(bar, 10);
 }

 Sheet button(String label, boolean primary, final Runnable action) {
  TextView btn = new TextView(ctx);
  btn.setText(label);
  btn.setTextSize(15);
  btn.setGravity(Gravity.CENTER);
  btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
  btn.setTextColor(primary ? (light ? Color.WHITE : 0xff05140e) : text);
  btn.setPadding(0, dp(13), 0, dp(13));
  GradientDrawable bg = new GradientDrawable();
  bg.setColor(primary ? accent : (light ? 0x12000000 : 0x18ffffff));
  bg.setCornerRadius(dp(16));
  if (!primary) bg.setStroke(dp(1), light ? 0x20000000 : 0x2cffffff);
  btn.setBackground(bg);
  btn.setOnClickListener(new View.OnClickListener() {
   public void onClick(View v) {
    dialog.dismiss();
    if (action != null) action.run();
   }
  });
  return view(btn, 8);
 }

 EditText inputField(String initial, String hint, int inputType) {
  EditText et = new EditText(ctx);
  et.setText(initial == null ? "" : initial);
  et.setHint(hint);
  et.setHintTextColor(Glass.alpha(dim, 160));
  et.setTextColor(text);
  et.setTextSize(15);
  et.setInputType(inputType);
  et.setPadding(dp(14), dp(13), dp(14), dp(13));
  GradientDrawable bg = new GradientDrawable();
  bg.setColor(light ? 0x10000000 : 0x1affffff);
  bg.setCornerRadius(dp(14));
  bg.setStroke(dp(1), Glass.alpha(accent, 110));
  et.setBackground(bg);
  view(et, 12);
  return et;
 }

 void show() { dialog.show(); }
}
