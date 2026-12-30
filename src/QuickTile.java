package work.hund.one;
import android.app.PendingIntent;
import android.content.*;
import android.net.VpnService;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import org.json.*;

/** Плитка быстрых настроек Android в верхней шторке */
public class QuickTile extends TileService {
 public void onStartListening() {
  super.onStartListening();
  syncTile();
 }

 private void syncTile() {
  Tile t = getQsTile();
  if (t == null) return;
  int s = Tunnel.state;
  t.setState(s > 0 ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
  t.setLabel("Hundred One");
  if (Build.VERSION.SDK_INT >= 29) {
   String sub = s == 2 ? (Tunnel.selected.isEmpty() ? "Подключено" : Tunnel.selected)
     : (s == 1 ? "Запуск…" : "Отключён");
   t.setSubtitle(sub);
  }
  t.updateTile();
 }

 public void onClick() {
  super.onClick();
  if (Tunnel.state > 0) {
   try { startService(new Intent(this, Tunnel.class).setAction("stop")); }
   catch (Exception ignored) {}
   Tile t = getQsTile();
   if (t != null) {
    t.setState(Tile.STATE_INACTIVE);
    if (Build.VERSION.SDK_INT >= 29) t.setSubtitle("Отключён");
    t.updateTile();
   }
   return;
  }

  SharedPreferences prefs = getSharedPreferences("private", 0);
  boolean proxyOnly = prefs.getBoolean("proxy_only", false);
  Intent prep = proxyOnly ? null : VpnService.prepare(this);
  try {
   Library lib = new Library(prefs.getString("library", "[]"), prefs.getInt("active", 0));
   JSONObject cur = lib.current();
   if (prep == null && cur != null && lib.rows().length() > 0) {
    int idx = Math.min(lib.rows().length() - 1, Math.max(0, cur.optInt("index")));
    String name = lib.rows().getJSONObject(idx).optString("name", "");
    startForegroundService(new Intent(this, Tunnel.class).putExtra("name", name).putExtra("index", idx));
    Tile t = getQsTile();
    if (t != null) {
     t.setState(Tile.STATE_ACTIVE);
     if (Build.VERSION.SDK_INT >= 29) t.setSubtitle("Запуск…");
     t.updateTile();
    }
    return;
   }
  } catch (Exception ignored) {}

  Intent open = new Intent(this, Home.class)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    .putExtra("quick_start", true);
  if (Build.VERSION.SDK_INT >= 34) {
   startActivityAndCollapse(PendingIntent.getActivity(this, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
  } else {
   startActivityAndCollapse(open);
  }
 }
}
