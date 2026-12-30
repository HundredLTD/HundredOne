package work.hund.one;
import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Опциональная проверка внешнего IP/страны и доступности популярных сервисов */
final class NetCheck {
 static String runReport() {
  StringBuilder sb = new StringBuilder();
  try {
   HttpsURLConnection c = (HttpsURLConnection) new URL("https://ipwho.is/").openConnection();
   c.setConnectTimeout(5000);
   c.setReadTimeout(5000);
   try (InputStream in = c.getInputStream()) {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    byte[] buf = new byte[4096];
    int n;
    while ((n = in.read(buf)) != -1) {
     if (bos.size() + n > 65536) break;
     bos.write(buf, 0, n);
    }
    JSONObject j = new JSONObject(bos.toString("UTF-8"));
    String ip = j.optString("ip", "?");
    String country = j.optString("country", "?");
    JSONObject conn = j.optJSONObject("connection");
    String isp = conn == null ? "" : conn.optString("isp", "");
    sb.append("IP: ").append(ip).append('\n')
      .append("Страна: ").append(country)
      .append(isp.isEmpty() ? "" : "\nПровайдер: " + isp).append("\n\n");
   } finally { c.disconnect(); }
  } catch (Exception e) {
   sb.append("IP: не удалось проверить (").append(e.getMessage()).append(")\n\n");
  }

  final String[][] targets = new String[][]{
   {"YouTube", "https://www.youtube.com/generate_204"},
   {"Telegram", "https://core.telegram.org/"},
   {"Discord", "https://discord.com/"},
   {"ChatGPT", "https://chatgpt.com/"}
  };
  ExecutorService ex = Executors.newFixedThreadPool(4);
  List<Future<String>> futs = new ArrayList<Future<String>>();
  for (final String[] t : targets) {
   futs.add(ex.submit(new Callable<String>() {
    public String call() {
     long s = System.currentTimeMillis();
     HttpsURLConnection c = null;
     try {
      c = (HttpsURLConnection) new URL(t[1]).openConnection();
      c.setInstanceFollowRedirects(true);
      c.setConnectTimeout(4500);
      c.setReadTimeout(4500);
      c.setRequestMethod("HEAD");
      int code = c.getResponseCode();
      long ms = System.currentTimeMillis() - s;
      return "✓ " + t[0] + ": HTTP " + code + " (" + ms + " мс)";
     } catch (Exception e) {
      return "✕ " + t[0] + ": недоступен";
     } finally {
      if (c != null) c.disconnect();
     }
    }
   }));
  }
  for (Future<String> f : futs) {
   try { sb.append(f.get()).append('\n'); } catch (Exception ignored) {}
  }
  ex.shutdownNow();
  return sb.toString().trim();
 }
}
