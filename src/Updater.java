package work.hund.one;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.*;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Проверка и установка обновлений из GitHub Releases или JSON-манифеста */
final class Updater {
 static final String DEFAULT_SOURCE = "https://api.github.com/repos/HundredLTD/HundredOne/releases/latest";

 static final class Info {
  final String version;
  final String url;
  final String notes;
  Info(String v, String u, String n) { version = v; url = u; notes = n; }
 }

 static int compareVersions(String a, String b) {
  String[] pa = a.replaceAll("[^0-9.]", "").split("\\.");
  String[] pb = b.replaceAll("[^0-9.]", "").split("\\.");
  int len = Math.max(pa.length, pb.length);
  for (int i = 0; i < len; i++) {
   int va = i < pa.length && !pa[i].isEmpty() ? safeInt(pa[i]) : 0;
   int vb = i < pb.length && !pb[i].isEmpty() ? safeInt(pb[i]) : 0;
   if (va != vb) return Integer.compare(va, vb);
  }
  return 0;
 }

 private static int safeInt(String s) {
  try { return Integer.parseInt(s); } catch (Exception e) { return 0; }
 }

 static String currentVersion(Context ctx) {
  try { return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; }
  catch (Exception e) { return "0.9"; }
 }

 static Info fetchLatest(String sourceUrl) throws Exception {
  String url = sourceUrl.trim();
  if (url.matches("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+")) {
   url = "https://api.github.com/repos/" + url + "/releases/latest";
  }
  HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
  c.setInstanceFollowRedirects(true);
  c.setConnectTimeout(8000);
  c.setReadTimeout(10000);
  c.setRequestProperty("Accept", "application/vnd.github+json, application/json");
  c.setRequestProperty("User-Agent", "HundredOne-Updater/1.0.0");
  try {
   int code = c.getResponseCode();
   if (code != 200) throw new IOException("HTTP " + code);
   ByteArrayOutputStream out = new ByteArrayOutputStream();
   try (InputStream in = c.getInputStream()) {
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
   }
   JSONObject j = new JSONObject(out.toString("UTF-8"));
   // GitHub Release формат
   if (j.has("tag_name")) {
    String tag = j.optString("tag_name", "").replaceFirst("^[vV]", "");
    String notes = j.optString("body", "");
    String apkUrl = "";
    JSONArray assets = j.optJSONArray("assets");
    if (assets != null) {
     for (int i = 0; i < assets.length(); i++) {
      JSONObject a = assets.getJSONObject(i);
      if (a.optString("name", "").toLowerCase().endsWith(".apk")) {
       apkUrl = a.optString("browser_download_url", "");
       break;
      }
     }
    }
    if (tag.isEmpty() || apkUrl.isEmpty()) throw new IOException("В релизе нет APK");
    return new Info(tag, apkUrl, notes);
   }
   // Обычный JSON-манифест {"version": "0.10", "url": "https://...", "notes": "..."}
   String ver = j.optString("version", j.optString("versionName", ""));
   String dl = j.optString("url", j.optString("apk", ""));
   if (ver.isEmpty() || dl.isEmpty()) throw new IOException("Неверный формат манифеста");
   return new Info(ver, dl, j.optString("notes", ""));
  } finally {
   c.disconnect();
  }
 }

 static void downloadAndInstall(final Activity act, final String apkUrl, ExecutorService pool,
   final ProgressBar bar, final TextView label, final Runnable onDone) {
  pool.execute(new Runnable() {
   public void run() {
    File out = new File(act.getCacheDir(), "update.apk");
    HttpsURLConnection c = null;
    try {
     if (apkUrl == null || !apkUrl.startsWith("https://")) throw new IOException("Только HTTPS");
     c = (HttpsURLConnection) new URL(apkUrl).openConnection();
     c.setInstanceFollowRedirects(true);
     c.setConnectTimeout(10000);
     c.setReadTimeout(30000);
     c.setRequestProperty("User-Agent", "HundredOne-Updater/1.0.0");
     int code = c.getResponseCode();
     if (code != 200) throw new IOException("HTTP " + code);
     final long total = c.getContentLengthLong();
     long got = 0;
     try (InputStream in = c.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
      byte[] buf = new byte[16384];
      int n;
      long lastUi = 0;
      while ((n = in.read(buf)) != -1) {
       fos.write(buf, 0, n);
       got += n;
       if (got > 150L * 1024 * 1024) throw new IOException("APK слишком большой");
       long now = System.currentTimeMillis();
       if (now - lastUi > 120) {
        lastUi = now;
        final int pct = total > 0 ? (int) (got * 100 / total) : -1;
        final long mb = got / (1024 * 1024);
        act.runOnUiThread(new Runnable() {
         public void run() {
          if (pct >= 0) {
           bar.setIndeterminate(false);
           bar.setProgress(pct);
           label.setText("Загрузка: " + pct + "%");
          } else {
           label.setText("Загружено: " + mb + " МБ");
          }
         }
        });
       }
      }
     }
     AppLog.i("Update", "APK загружен: " + (out.length() / 1024) + " KB");
     act.runOnUiThread(new Runnable() {
      public void run() {
       onDone.run();
       launchInstaller(act);
      }
     });
    } catch (final Exception e) {
     AppLog.e("Update", "Ошибка скачивания: " + e.getMessage());
     act.runOnUiThread(new Runnable() {
      public void run() {
       onDone.run();
       android.widget.Toast.makeText(act, "Не удалось скачать: " + e.getMessage(), android.widget.Toast.LENGTH_LONG).show();
      }
     });
    } finally {
     if (c != null) c.disconnect();
    }
   }
  });
 }

 static void launchInstaller(Activity act) {
  if (!act.getPackageManager().canRequestPackageInstalls()) {
   android.widget.Toast.makeText(act, "Разреши установку для Hundred One", android.widget.Toast.LENGTH_LONG).show();
   act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName())));
   return;
  }
  Uri uri = ApkProvider.uriFor(act);
  Intent i = new Intent(Intent.ACTION_VIEW);
  i.setDataAndType(uri, "application/vnd.android.package-archive");
  i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
  act.startActivity(i);
 }
}
