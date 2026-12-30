package work.hund.one;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.net.VpnService;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Виджет на рабочий стол Android (1 тап вкл/выкл + статус и локация) */
public class HomeWidget extends AppWidgetProvider {
 static final String ACTION_TOGGLE = "work.hund.one.WIDGET_TOGGLE";

 public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
  for (int id : ids) updateOne(ctx, mgr, id);
 }

 public void onReceive(Context ctx, Intent intent) {
  super.onReceive(ctx, intent);
  if (ACTION_TOGGLE.equals(intent.getAction())) {
   if (Tunnel.state > 0) {
    try { ctx.startService(new Intent(ctx, Tunnel.class).setAction("stop")); } catch (Exception ignored) {}
   } else {
    SharedPreferences p = ctx.getSharedPreferences("private", 0);
    boolean proxyOnly = p.getBoolean("proxy_only", false);
    Intent prep = proxyOnly ? null : VpnService.prepare(ctx);
    boolean started = false;
    if (prep == null) {
     try {
      Library lib = new Library(p.getString("library", "[]"), p.getInt("active", 0));
      JSONObject cur = lib.current();
      if (cur != null && lib.rows().length() > 0) {
       int idx = Math.min(lib.rows().length() - 1, Math.max(0, cur.optInt("index")));
       String name = lib.rows().getJSONObject(idx).optString("name", "");
       ctx.startForegroundService(new Intent(ctx, Tunnel.class).putExtra("name", name).putExtra("index", idx));
       started = true;
      }
     } catch (Exception ignored) {}
    }
    if (!started) {
     ctx.startActivity(new Intent(ctx, Home.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("quick_start", true));
    }
   }
   updateAll(ctx);
  }
 }

 static void updateAll(Context ctx) {
  AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
  if (mgr == null) return;
  int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, HomeWidget.class));
  for (int id : ids) updateOne(ctx, mgr, id);
 }

 private static void updateOne(Context ctx, AppWidgetManager mgr, int id) {
  RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_one);
  int s = Tunnel.state;
  String sub = s == 2 ? (Tunnel.selected.isEmpty() ? "Подключено" : Tunnel.selected)
    : (s == 1 ? "Запуск…" : (s < 0 ? "Ошибка" : "Отключён"));
  rv.setTextViewText(R.id.w_sub, sub);
  rv.setTextViewText(R.id.w_btn, s > 0 ? "Выкл" : "Вкл");
  rv.setTextColor(R.id.w_btn, s > 0 ? 0xff05140e : 0xffffffff);
  rv.setInt(R.id.w_btn, "setBackgroundResource", s > 0 ? R.drawable.widget_btn_on : R.drawable.widget_btn_off);

  Intent open = new Intent(ctx, Home.class);
  rv.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(ctx, 10, open, PendingIntent.FLAG_IMMUTABLE));
  Intent tog = new Intent(ctx, HomeWidget.class).setAction(ACTION_TOGGLE);
  rv.setOnClickPendingIntent(R.id.w_btn, PendingIntent.getBroadcast(ctx, 11, tog, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
  mgr.updateAppWidget(id, rv);
 }
}
