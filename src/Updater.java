package work.hund.one;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.ProgressBar;
import android.widget.TextView;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Фоновая проверка, скачивание с SHA-256 и кэширование готового APK */
final class Updater {
 static final String DEFAULT_SOURCE = "https://api.github.com/repos/HundredLTD/HundredOne/releases/latest";

 static final class Info {
  final String version;
  final String url;
  final String notes;
  final String sha256;
  Info(String v, String u, String n, String h) { version = v; url = u; notes = n; sha256 = h; }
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
  catch (Exception e) { return "1.1.0"; }
 }

 static String readyCachedVersion(Context ctx) {
  File apk = new File(ctx.getCacheDir(), "update.apk");
  File verFile = new File(ctx.getCacheDir(), "update_ver.txt");
  if (!apk.exists() || apk.length() < 1000000 || !verFile.exists()) return null;
  try (BufferedReader br = new BufferedReader(new FileReader(verFile))) {
   String v = br.readLine();
   if (v != null && compareVersions(v.trim(), currentVersion(ctx)) > 0) return v.trim();
  } catch (Exception ignored) {}
  clearCachedApk(ctx);
  return null;
 }

 static void clearCachedApk(Context ctx) {
  new File(ctx.getCacheDir(), "update.apk").delete();
  new File(ctx.getCacheDir(), "update.apk.tmp").delete();
  new File(ctx.getCacheDir(), "update_ver.txt").delete();
 }

 static Info fetchLatest(String sourceUrl) throws Exception {
  String url = sourceUrl.trim();
  if (url.matches("[a-zA-Z0-9_.-]+/[a-zA-Z0-9_.-]+")) {
   url = "https://api.github.com/repos/" + url + "/releases/latest";
  }
  if (!url.startsWith("https://")) throw new IOException("Нужен HTTPS");
  HttpsURLConnection c = (HttpsURLConnection) new URL(url).openConnection();
  c.setInstanceFollowRedirects(true);
  c.setConnectTimeout(8000);
  c.setReadTimeout(10000);
  c.setRequestProperty("Accept", "application/vnd.github+json, application/json");
  c.setRequestProperty("User-Agent", "HundredOne-Updater/1.1.0");
  try {
   int code = c.getResponseCode();
   if (code != 200) throw new IOException("HTTP " + code);
   if (!"https".equalsIgnoreCase(c.getURL().getProtocol())) throw new IOException("Нужен HTTPS");
   ByteArrayOutputStream out = new ByteArrayOutputStream();
   try (InputStream in = c.getInputStream()) {
    byte[] buf = new byte[8192];
    int n;
    while ((n = in.read(buf)) != -1) {
     if (out.size() + n > 2 * 1024 * 1024) throw new IOException("Манифест слишком большой");
     out.write(buf, 0, n);
    }
   }
   JSONObject j = new JSONObject(out.toString("UTF-8"));
   if (j.has("tag_name")) {
    String tag = j.optString("tag_name", "").replaceFirst("^[vV]", "");
    String notes = j.optString("body", "");
    String apkUrl = "", sha = "";
    JSONArray assets = j.optJSONArray("assets");
    if (assets != null) {
     for (int i = 0; i < assets.length(); i++) {
      JSONObject a = assets.getJSONObject(i);
      if (a.optString("name", "").toLowerCase().endsWith(".apk")) {
       apkUrl = a.optString("browser_download_url", "");
       String dig = a.optString("digest", "");
       if (dig.startsWith("sha256:")) sha = dig.substring(7).trim();
       break;
      }
     }
    }
    if (tag.isEmpty() || !apkUrl.startsWith("https://")) throw new IOException("В релизе нет корректного APK");
    return new Info(tag, apkUrl, notes, sha);
   }
   String ver = j.optString("version", j.optString("versionName", ""));
   String dl = j.optString("url", j.optString("apk", ""));
   String sha = j.optString("sha256", "");
   if (ver.isEmpty() || !dl.startsWith("https://")) throw new IOException("Неверный формат манифеста");
   return new Info(ver, dl, j.optString("notes", ""), sha);
  } finally {
   c.disconnect();
  }
 }

 static void downloadSilently(Context ctx, Info info) throws Exception {
  File tmp = new File(ctx.getCacheDir(), "update.apk.tmp");
  File out = new File(ctx.getCacheDir(), "update.apk");
  File verFile = new File(ctx.getCacheDir(), "update_ver.txt");
  HttpsURLConnection c = null;
  try {
   if (info.url == null || !info.url.startsWith("https://")) throw new IOException("Только HTTPS");
   c = (HttpsURLConnection) new URL(info.url).openConnection();
   c.setInstanceFollowRedirects(true);
   c.setConnectTimeout(10000);
   c.setReadTimeout(30000);
   c.setRequestProperty("User-Agent", "HundredOne-Updater/1.1.0");
   int code = c.getResponseCode();
   if (code != 200) throw new IOException("HTTP " + code);
   if (!"https".equalsIgnoreCase(c.getURL().getProtocol())) throw new IOException("Нужен HTTPS");

   MessageDigest md = MessageDigest.getInstance("SHA-256");
   long got = 0;
   try (InputStream in = c.getInputStream(); FileOutputStream fos = new FileOutputStream(tmp)) {
    byte[] buf = new byte[16384];
    int n;
    while ((n = in.read(buf)) != -1) {
     fos.write(buf, 0, n);
     md.update(buf, 0, n);
     got += n;
     if (got > 150L * 1024 * 1024) throw new IOException("APK слишком большой");
    }
   }
   verifySha(md, info.sha256);
   if (out.exists()) out.delete();
   if (!tmp.renameTo(out)) throw new IOException("Не удалось сохранить APK");
   try (FileOutputStream fos = new FileOutputStream(verFile)) {
    fos.write(info.version.getBytes("UTF-8"));
   }
   AppLog.i("Update", "Тихо скачан APK " + info.version + " (" + (out.length() / 1024) + " KB)");
  } catch (Exception e) {
   if (tmp.exists()) tmp.delete();
   throw e;
  } finally {
   if (c != null) c.disconnect();
  }
 }

 static void downloadAndInstall(final Activity act, final Info info, ExecutorService pool,
   final ProgressBar bar, final TextView label, final Runnable onDone) {
  pool.execute(new Runnable() {
   public void run() {
    File tmp = new File(act.getCacheDir(), "update.apk.tmp");
    File out = new File(act.getCacheDir(), "update.apk");
    File verFile = new File(act.getCacheDir(), "update_ver.txt");
    HttpsURLConnection c = null;
    try {
     if (info.url == null || !info.url.startsWith("https://")) throw new IOException("Только HTTPS");
     c = (HttpsURLConnection) new URL(info.url).openConnection();
     c.setInstanceFollowRedirects(true);
     c.setConnectTimeout(10000);
     c.setReadTimeout(30000);
     c.setRequestProperty("User-Agent", "HundredOne-Updater/1.1.0");
     int code = c.getResponseCode();
     if (code != 200) throw new IOException("HTTP " + code);
     if (!"https".equalsIgnoreCase(c.getURL().getProtocol())) throw new IOException("Нужен HTTPS");

     MessageDigest md = MessageDigest.getInstance("SHA-256");
     final long total = c.getContentLengthLong();
     long got = 0;
     try (InputStream in = c.getInputStream(); FileOutputStream fos = new FileOutputStream(tmp)) {
      byte[] buf = new byte[16384];
      int n;
      long lastUi = 0;
      while ((n = in.read(buf)) != -1) {
       fos.write(buf, 0, n);
       md.update(buf, 0, n);
       got += n;
       if (got > 150L * 1024 * 1024) throw new IOException("APK слишком большой");
       long now = System.currentTimeMillis();
       if (now - lastUi > 120) {
        lastUi = now;
        final int pct = total > 0 ? (int) (got * 100 / total) : -1;
        final long mb = got / (1024 * 1024);
        act.runOnUiThread(new Runnable() {
         public void run() {
          if (act.isFinishing() || act.isDestroyed()) return;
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
     verifySha(md, info.sha256);
     if (out.exists()) out.delete();
     if (!tmp.renameTo(out)) throw new IOException("Не удалось сохранить APK");
     try (FileOutputStream fos = new FileOutputStream(verFile)) {
      fos.write(info.version.getBytes("UTF-8"));
     }
     AppLog.i("Update", "APK проверен и готов: " + (out.length() / 1024) + " KB");
     act.runOnUiThread(new Runnable() {
      public void run() {
       if (act.isFinishing() || act.isDestroyed()) return;
       onDone.run();
       launchInstaller(act);
      }
     });
    } catch (final Exception e) {
     if (tmp.exists()) tmp.delete();
     AppLog.e("Update", "Ошибка скачивания: " + e.getMessage());
     act.runOnUiThread(new Runnable() {
      public void run() {
       if (act.isFinishing() || act.isDestroyed()) return;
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

 private static void verifySha(MessageDigest md, String expected) throws IOException {
  if (expected == null || expected.isEmpty()) return;
  byte[] dig = md.digest();
  StringBuilder hex = new StringBuilder(64);
  for (byte b : dig) {
   String h = Integer.toHexString(b & 0xff);
   if (h.length() == 1) hex.append('0');
   hex.append(h);
  }
  if (!hex.toString().equalsIgnoreCase(expected)) {
   throw new IOException("Контрольная сумма SHA-256 не совпала");
  }
 }

 static void launchInstaller(Activity act) {
  if (act.isFinishing() || act.isDestroyed()) return;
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
