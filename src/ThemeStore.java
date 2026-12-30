package work.hund.one;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

/** 12 готовых тем + безопасный экспорт/импорт .hundredtheme строго по белому списку */
final class ThemeStore {
 static final class Preset {
  final String id, name;
  final int theme, bg, scene, accent1, accent2, glass, corners, btnStyle;
  Preset(String id, String name, int theme, int bg, int scene, int a1, int a2, int glass, int corners, int btnStyle) {
   this.id = id; this.name = name; this.theme = theme; this.bg = bg; this.scene = scene;
   this.accent1 = a1; this.accent2 = a2; this.glass = glass; this.corners = corners; this.btnStyle = btnStyle;
  }
 }

 static final Preset[] PRESETS = new Preset[]{
  new Preset("original",  "Hundred Original", 0, 0, 0, 0xff58efb9, 0xff00d4ff, 1, 22, 0),
  new Preset("midnight",  "Midnight OLED",    1, 1, 6, 0xff00ff88, 0xff00e5ff, 2, 24, 0),
  new Preset("arctic",    "Arctic Glass",     0, 2, 2, 0xff38bdf8, 0xffa5f3fc, 2, 24, 1),
  new Preset("cyberpunk", "Cyberpunk",        2, 6, 0, 0xffc084fc, 0xfff472b6, 2, 20, 5),
  new Preset("ocean",     "Ocean",            0, 5, 1, 0xff60a5fa, 0xff34d399, 1, 22, 1),
  new Preset("white",     "Pure White",       3, 0, 0, 0xff007a5a, 0xff0284c7, 1, 20, 3),
  new Preset("sakura",    "Sakura",           2, 6, 3, 0xffffb7d5, 0xfff472b6, 2, 26, 2),
  new Preset("toxic",     "Toxic",            1, 4, 5, 0xffa3ff12, 0xff00ff88, 1, 18, 5),
  new Preset("obsidian",  "Obsidian",         1, 0, 0, 0xff94a3b8, 0xff475569, 0, 16, 3),
  new Preset("aurora",    "Aurora",           0, 3, 1, 0xff34d399, 0xff38bdf8, 2, 24, 4),
  new Preset("titanium",  "Titanium",         0, 0, 4, 0xffe2e8f0, 0xff94a3b8, 1, 22, 0),
  new Preset("bloodmoon", "Blood Moon",       1, 5, 4, 0xffff4d4d, 0xfffb923c, 1, 20, 2)
 };

 private static final String[] INT_KEYS = new String[]{
  "theme", "background", "scene", "scene_speed", "scene_density", "perf_mode",
  "custom_accent", "custom_accent2", "custom_bg", "custom_card", "custom_text",
  "glass", "glass_opacity", "corners", "shape", "btn_size", "btn_style",
  "font", "scale", "photo_dim", "anim_level", "effect", "dash_preset"
 };

 private static final String[] BOOL_KEYS = new String[]{
  "compact", "floating", "gradient_flow", "pulse", "btn_icon_only", "logo", "privacy",
  "dash_show_sub", "dash_show_loc", "dash_show_quick", "dash_show_graph"
 };

 static boolean applyPresetById(SharedPreferences store, String id) {
  for (Preset p : PRESETS) {
   if (p.id.equalsIgnoreCase(id)) {
    applyPreset(store, p);
    return true;
   }
  }
  return false;
 }

 static void applyPreset(SharedPreferences store, Preset p) {
  store.edit()
   .putInt("theme", p.theme).putInt("background", p.bg).putInt("scene", p.scene)
   .putInt("custom_accent", p.accent1).putInt("custom_accent2", p.accent2)
   .putInt("glass", p.glass).putInt("corners", p.corners).putInt("btn_style", p.btnStyle)
   .remove("custom_bg").remove("custom_card").remove("custom_text")
   .apply();
 }

 /** Экспорт СТРОГО параметров оформления — никаких подписок, HWID, логов и паролей! */
 static String exportJson(SharedPreferences store, String name) throws JSONException {
  JSONObject prefs = new JSONObject();
  for (String k : INT_KEYS) if (store.contains(k)) prefs.put(k, store.getInt(k, 0));
  for (String k : BOOL_KEYS) if (store.contains(k)) prefs.put(k, store.getBoolean(k, false));
  return new JSONObject()
   .put("format", "hundredtheme")
   .put("version", 1)
   .put("name", name == null || name.trim().isEmpty() ? "My Hundred Theme" : name.trim())
   .put("prefs", prefs)
   .toString(2);
 }

 static String importJson(String raw, SharedPreferences store) throws Exception {
  if (raw == null || raw.length() > 65536) throw new IllegalArgumentException("Файл слишком большой");
  JSONObject j = new JSONObject(raw);
  if (!"hundredtheme".equals(j.optString("format"))) throw new IllegalArgumentException("Неверный формат .hundredtheme");
  JSONObject prefs = j.getJSONObject("prefs");
  SharedPreferences.Editor ed = store.edit();
  for (String k : INT_KEYS) {
   if (prefs.has(k)) {
    int v = prefs.getInt(k);
    if ("corners".equals(k)) v = Math.max(4, Math.min(34, v));
    else if ("glass_opacity".equals(k)) v = Math.max(10, Math.min(90, v));
    else if ("scale".equals(k)) v = Math.max(85, Math.min(120, v));
    else if ("photo_dim".equals(k)) v = Math.max(20, Math.min(210, v));
    else if ("theme".equals(k)) v = Math.max(0, Math.min(3, v));
    else if ("background".equals(k)) v = Math.max(0, Math.min(6, v)); // личное фото не переносится
    else if ("scene".equals(k)) v = Math.max(0, Math.min(6, v));
    else if ("btn_style".equals(k)) v = Math.max(0, Math.min(5, v));
    else if ("glass".equals(k)) v = Math.max(0, Math.min(2, v));
    else if ("perf_mode".equals(k)) v = Math.max(0, Math.min(2, v));
    ed.putInt(k, v);
   }
  }
  for (String k : BOOL_KEYS) {
   if (prefs.has(k)) ed.putBoolean(k, prefs.getBoolean(k));
  }
  ed.apply();
  return j.optString("name", "Импортированная тема");
 }
}
