package work.hund.one;
import android.app.*;
import android.content.*;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.VpnService;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.util.Collections;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import libv2ray.*;
import org.json.*;

public class Tunnel extends VpnService implements CoreCallbackHandler {
 static final int SOCKS_PORT = 10808;
 static final int HTTP_PORT = 10809;

 static final AtomicInteger SESSION_GEN = new AtomicInteger(0);
 static volatile String detail = "";
 static volatile String lastError = "";
 static volatile long since;
 static volatile int state;
 static volatile String selected = "";
 static volatile boolean proxyMode;
 static volatile Meter meter = new Meter(0);
 static volatile long lastNotif = 0;
 static volatile CountDownLatch stopLatch = new CountDownLatch(0);

 Box box;
 volatile boolean closing;
 final ScheduledExecutorService queue = Executors.newSingleThreadScheduledExecutor();
 ScheduledFuture<?> statsTask;
 CoreController core;
 ParcelFileDescriptor tun;
 ConnectivityManager.NetworkCallback netCb;
 long lastNetCheck;

 private static String validDns(String raw) {
  if (raw == null) return "1.1.1.1";
  String s = raw.trim();
  if (s.matches("^((25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$")) return s;
  if (s.contains(":") && s.matches("^[0-9a-fA-F:]+$")) {
   try { java.net.InetAddress.getByName(s); return s; } catch (Exception ignored) {}
  }
  return "1.1.1.1";
 }

 private void updateNotification(String text) {
  if (closing || state <= 0) return;
  NotificationManager nm = getSystemService(NotificationManager.class);
  if (nm == null) return;
  Notification pub = new Notification.Builder(this, "vpn")
   .setSmallIcon(R.drawable.ic_stat)
   .setContentTitle("Hundred One")
   .setContentText("VPN активен")
   .build();
  PendingIntent locPi = PendingIntent.getActivity(this, 2,
    new Intent(this, Home.class).putExtra("open_tab", 1),
    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
  Notification n = new Notification.Builder(this, "vpn")
   .setSmallIcon(R.drawable.ic_stat)
   .setContentTitle("Hundred One" + (selected.isEmpty() ? "" : " · " + selected))
   .setContentText(text)
   .setOngoing(true)
   .setOnlyAlertOnce(true)
   .setVisibility(Notification.VISIBILITY_PRIVATE)
   .setPublicVersion(pub)
   .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Home.class), PendingIntent.FLAG_IMMUTABLE))
   .addAction(new Notification.Action.Builder(null, "Отключить",
     PendingIntent.getService(this, 1, new Intent(this, Tunnel.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)).build())
   .addAction(new Notification.Action.Builder(null, "Локации", locPi).build())
   .build();
  nm.notify(1, n);
 }

 private void verify(final int gen) {
  String[] urls = new String[]{"https://cp.cloudflare.com/generate_204", "https://www.gstatic.com/generate_204"};
  for (String url : urls) {
   if (closing || state != 2 || SESSION_GEN.get() != gen) return;
   final CoreController c = core;
   if (proxyMode && c == null) {
    detail = "Прокси · 127.0.0.1:" + SOCKS_PORT;
    return;
   }
   if (c == null) return;
   try {
    long delay = c.measureDelay(url);
    if (delay >= 0 && SESSION_GEN.get() == gen && !closing) {
     AppLog.i("Verify", selected + " HTTPS=" + delay + "ms");
     detail = (proxyMode ? "Прокси · " : "HTTPS · ") + delay + " мс";
     updateNotification(detail);
     return;
    }
   } catch (Exception ignored) {}
  }
  if (SESSION_GEN.get() == gen && state == 2 && !closing) {
   detail = proxyMode ? ("Прокси · 127.0.0.1:" + SOCKS_PORT) : "HTTPS не отвечает · смени сервер";
  }
 }

 public int onStartCommand(Intent i, int flags, int id) {
  if (i != null && "stop".equals(i.getAction())) {
   AppLog.i("Tunnel", "Остановка VPN...");
   forceShutdown(false);
   stopSelf();
   return START_NOT_STICKY;
  }

  final boolean alwaysOn = i == null || "android.net.VpnService".equals(i.getAction());
  final boolean isSwitch = i != null && "switch".equals(i.getAction());
  SharedPreferences prefs0 = getSharedPreferences("private", 0);
  int idx = i != null && i.hasExtra("index") ? i.getIntExtra("index", -1) : -1;
  String name = i != null && i.getStringExtra("name") != null ? i.getStringExtra("name") : "";

  if (alwaysOn || idx < 0) {
   try {
    Library lib0 = new Library(prefs0.getString("library", "[]"), prefs0.getInt("active", 0));
    JSONObject cur = lib0.current();
    if (cur == null || lib0.rows().length() == 0) { stopSelf(); return START_NOT_STICKY; }
    idx = Math.min(lib0.rows().length() - 1, Math.max(0, cur.optInt("index")));
    name = lib0.rows().getJSONObject(idx).optString("name", "");
   } catch (Exception e) { stopSelf(); return START_NOT_STICKY; }
  }

  final int targetIndex = idx;
  final String targetName = name;
  if (!isSwitch && state > 0) return START_NOT_STICKY;

  final int gen = SESSION_GEN.incrementAndGet();
  closing = false;
  selected = targetName;
  detail = isSwitch ? "Переключение…" : "Запуск ядра…";
  state = 1;

  NotificationManager nm = getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("vpn", "VPN", NotificationManager.IMPORTANCE_LOW));
  startForeground(1, new Notification.Builder(this, "vpn")
   .setSmallIcon(R.drawable.ic_stat)
   .setContentTitle("Hundred One")
   .setContentText(detail)
   .setOngoing(true)
   .setOnlyAlertOnce(true)
   .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, Home.class), PendingIntent.FLAG_IMMUTABLE))
   .addAction(new Notification.Action.Builder(null, "Отключить",
     PendingIntent.getService(this, 1, new Intent(this, Tunnel.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)).build())
   .build());

  queue.execute(new Runnable() {
   public void run() {
    try {
     CountDownLatch prev = stopLatch;
     if (prev != null && prev.getCount() > 0 && !isSwitch) {
      try { prev.await(2500, TimeUnit.MILLISECONDS); } catch (InterruptedException ignored) {}
     }
     if (closing || SESSION_GEN.get() != gen) return;

     stopCoreOnly();

     Profiles.ensureAssets(getApplicationContext());
     go.Seq.setContext(getApplicationContext());
     Libv2ray.initCoreEnv(getFilesDir().getPath(), "");
     try { AppLog.xrayVersion = Libv2ray.checkVersionX(); } catch (Throwable ignored) {}

     SharedPreferences prefs = getSharedPreferences("private", 0);
     int mtu = prefs.getInt("mtu", 1400);
     int engine = prefs.getInt("engine", 0);
     boolean wantProxy = !alwaysOn && prefs.getBoolean("proxy_only", false);
     String lanPass = prefs.getString("lan_pass", "");
     boolean lanAccess = prefs.getBoolean("lan_access", false) && !lanPass.trim().isEmpty();
     proxyMode = wantProxy;

     detail = "Чтение профиля…";
     Library lib = new Library(prefs.getString("library", "[]"), prefs.getInt("active", 0));
     JSONObject row = lib.rows().getJSONObject(targetIndex);

     JSONObject cfg = null;
     if (engine == 1) {
      detail = "Запуск sing-box…";
      box = new Box();
      File sb = new File(getApplicationInfo().nativeLibraryDir, "libsingbox.so");
      if (wantProxy) box.startProxyOnly(sb, row, SOCKS_PORT, HTTP_PORT, lanAccess, lanPass);
      else cfg = box.start(sb, row, mtu);
     } else {
      JSONObject source = engine == 2 ? Profiles.single(row) : row;
      cfg = wantProxy ? Profiles.configProxyOnly(source, SOCKS_PORT, HTTP_PORT) : Profiles.config(source, mtu);
      Profiles.applyAdvanced(cfg, prefs, wantProxy, lanAccess);
      if (wantProxy && lanAccess) {
       JSONArray ins = cfg.optJSONArray("inbounds");
       for (int ii = 0; ins != null && ii < ins.length(); ii++) {
        JSONObject ib = ins.optJSONObject(ii);
        if (ib == null) continue;
        if ("socks".equals(ib.optString("protocol"))) {
         ib.put("settings", new JSONObject().put("auth", "password").put("udp", true)
           .put("accounts", new JSONArray().put(new JSONObject().put("user", "one").put("pass", lanPass))));
        } else if ("http".equals(ib.optString("protocol"))) {
         ib.put("settings", new JSONObject()
           .put("accounts", new JSONArray().put(new JSONObject().put("user", "one").put("pass", lanPass))));
        }
       }
      }
     }

     if (!wantProxy) {
      detail = isSwitch ? "Переключение…" : "Создание VPN…";
      String dnsIp = validDns(prefs.getString("dns", "1.1.1.1"));
      Builder builder = new Builder()
       .setSession("Hundred One")
       .setMtu(mtu)
       .addAddress("10.77.0.2", 30)
       .addRoute("0.0.0.0", 0)
       .addAddress("fd00:101::2", 126)
       .addRoute("::", 0)
       .addDnsServer(dnsIp)
       .addDisallowedApplication(getPackageName());
      java.util.Set<String> appSet = prefs.getStringSet("bypass", Collections.<String>emptySet());
      boolean allowOnly = prefs.getBoolean("allow_mode", false) && !appSet.isEmpty();
      if (allowOnly) {
       for (String bName : appSet) {
        if (!bName.equals(getPackageName())) {
         try { builder.addAllowedApplication(bName); }
         catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        }
       }
      } else {
       for (String bName : appSet) {
        if (!bName.equals(getPackageName())) {
         try { builder.addDisallowedApplication(bName); }
         catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        }
       }
      }
      ParcelFileDescriptor oldTun = tun;
      ParcelFileDescriptor nextTun = builder.establish();
      if (nextTun == null) throw new IllegalStateException("Android не выдал VPN-интерфейс");
      tun = nextTun;
      if (oldTun != null) {
       try { oldTun.close(); } catch (Exception ignored) {}
      }
     } else if (tun != null) {
      try { tun.close(); } catch (Exception ignored) {}
      tun = null;
     }

     if (closing || SESSION_GEN.get() != gen) return;

     if (cfg != null) {
      core = Libv2ray.newCoreController(Tunnel.this);
      String cfgStr = cfg.toString();
      AppLog.lastConfigMasked = AppLog.maskSecrets(cfgStr);
      AppLog.i("Tunnel", "Старт: " + selected + " | engine=" + engine + " | proxy=" + wantProxy);
      core.startLoop(cfgStr, wantProxy ? 0 : tun.getFd());
      if (!core.getIsRunning()) throw new IllegalStateException("Xray не стартовал");
     }

     since = android.os.SystemClock.elapsedRealtime();
     meter = new Meter(since);
     lastError = "";
     detail = wantProxy ? ("Прокси · " + (lanAccess ? "0.0.0.0:" : "127.0.0.1:") + SOCKS_PORT) : "Проверяю HTTPS…";
     state = 2;
     updateNotification(detail);
     HomeWidget.updateAll(getApplicationContext());

     if (!wantProxy) {
      new Thread(new Runnable() {
       public void run() { verify(gen); }
      }, "vpn-check-" + gen).start();
     }
     if (!wantProxy && netCb == null) {
      ConnectivityManager cm = getSystemService(ConnectivityManager.class);
      if (cm != null) {
       netCb = new ConnectivityManager.NetworkCallback() {
        public void onAvailable(Network network) {
         long now = android.os.SystemClock.elapsedRealtime();
         if (closing || state != 2 || now - since < 3500 || now - lastNetCheck < 4000) return;
         lastNetCheck = now;
         AppLog.i("Net", "Смена сети — перепроверка канала");
         final int g = SESSION_GEN.get();
         queue.schedule(new Runnable() {
          public void run() { if (!closing && state == 2) verify(g); }
         }, 1200, TimeUnit.MILLISECONDS);
        }
       };
       try { cm.registerDefaultNetworkCallback(netCb); } catch (Exception ignored) { netCb = null; }
      }
     }

     if (statsTask != null) statsTask.cancel(false);
     statsTask = queue.scheduleWithFixedDelay(new Runnable() {
      public void run() {
       if (closing || SESSION_GEN.get() != gen) return;
       boolean alive = (core == null || core.getIsRunning()) && (box == null || box.alive());
       if (!alive) {
        detail = "Ядро остановилось";
        lastError = box != null ? box.lastOutput : "core stopped";
        state = -1;
        forceShutdown(true);
        stopSelf();
        return;
       }
       if (state == 2 && core != null) {
        try {
         long nowMs = android.os.SystemClock.elapsedRealtime();
         meter.add(core.queryAllOutboundTrafficStats(), nowMs);
         if (nowMs - lastNotif >= 2000 && !closing) {
          lastNotif = nowMs;
          String base = detail.isEmpty() ? "Подключено" : detail;
          updateNotification(base + " · ↓ " + Meter.bytes(meter.down) + "/с  ↑ " + Meter.bytes(meter.up) + "/с");
         }
        } catch (Exception ignored) {}
       }
      }
     }, 1, 1, TimeUnit.SECONDS);
    } catch (Exception | LinkageError e) {
     if (closing || SESSION_GEN.get() != gen) return;
     lastError = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
     AppLog.e("Tunnel", lastError);
     String reason = lastError.toLowerCase(Locale.ROOT);
     if (e instanceof UnsupportedOperationException) detail = "Для этого профиля выбери Xray";
     else if (reason.contains("geosite") || reason.contains("geoip")) detail = "Ошибка файлов GeoIP / GeoSite";
     else if (reason.contains("config error")) detail = "Xray отклонил конфиг";
     else if (e instanceof LinkageError) detail = "Ошибка библиотеки ядра";
     else detail = "Не удалось запустить · проверь лог";
     state = -1;
     forceShutdown(true);
     stopSelf();
    }
   }
  });
  return START_NOT_STICKY;
 }

 public void onRevoke() {
  AppLog.i("Tunnel", "VPN отозван системой");
  forceShutdown(false);
  stopSelf();
 }

 private void forceShutdown(boolean preserveError) {
  if (closing && core == null && box == null && tun == null) return;
  closing = true;
  SESSION_GEN.incrementAndGet();
  if (statsTask != null) { statsTask.cancel(false); statsTask = null; }
  if (netCb != null) {
   try {
    ConnectivityManager cm = getSystemService(ConnectivityManager.class);
    if (cm != null) cm.unregisterNetworkCallback(netCb);
   } catch (Exception ignored) {}
   netCb = null;
  }
  final ParcelFileDescriptor t = tun;
  tun = null;
  if (t != null) {
   try { t.close(); } catch (Exception ignored) {}
  }
  stopForeground(STOP_FOREGROUND_REMOVE);
  NotificationManager nm = getSystemService(NotificationManager.class);
  if (nm != null) nm.cancel(1);
  final CoreController c = core;
  core = null;
  final Box b = box;
  box = null;
  if (!preserveError) {
   state = 0;
   detail = "";
  }
  HomeWidget.updateAll(getApplicationContext());
  final CountDownLatch latch = new CountDownLatch(1);
  stopLatch = latch;
  new Thread(new Runnable() {
   public void run() {
    try {
     if (b != null) try { b.stop(); } catch (Exception ignored) {}
     if (c != null) try { c.stopLoop(); } catch (Exception ignored) {}
    } finally {
     latch.countDown();
    }
   }
  }, "vpn-stop").start();
 }

 private void stopCoreOnly() {
  if (statsTask != null) { statsTask.cancel(false); statsTask = null; }
  if (netCb != null) {
   try {
    ConnectivityManager cm = getSystemService(ConnectivityManager.class);
    if (cm != null) cm.unregisterNetworkCallback(netCb);
   } catch (Exception ignored) {}
   netCb = null;
  }
  if (core != null) {
   try { core.stopLoop(); } catch (Exception ignored) {}
   core = null;
  }
  if (box != null) {
   try { box.stop(); } catch (Exception ignored) {}
   box = null;
  }
 }

 public void onDestroy() {
  forceShutdown(state < 0);
  queue.shutdownNow();
  super.onDestroy();
 }

 public long startup() { return 0; }
 public long shutdown() { return 0; }
 public long onEmitStatus(long code, String text) { return 0; }
}
