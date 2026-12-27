package work.hund.one;
import java.text.SimpleDateFormat;
import java.util.*;

/** Кольцевой буфер логов с маскировкой секретов и адресов */
final class AppLog {
 private static final int MAX_LINES = 240;
 private static final ArrayDeque<String> LINES = new ArrayDeque<String>();
 private static final SimpleDateFormat FMT = new SimpleDateFormat("HH:mm:ss", Locale.ROOT);
 static volatile String lastConfigMasked = "";
 static volatile String xrayVersion = "—";

 static void i(String tag, String msg) { add("I", tag, msg); }
 static void e(String tag, String msg) { add("E", tag, msg); }

 private static synchronized void add(String lvl, String tag, String msg) {
  if (msg == null) msg = "";
  String line = FMT.format(new Date()) + " [" + lvl + "/" + tag + "] " + msg.replace('\n', ' ');
  LINES.addLast(line);
  while (LINES.size() > MAX_LINES) LINES.removeFirst();
 }

 static synchronized String dump() {
  if (LINES.isEmpty()) return "Xray: " + xrayVersion + "\nЛогов пока нет\n";
  StringBuilder sb = new StringBuilder();
  sb.append("Xray: ").append(xrayVersion).append('\n');
  for (String l : LINES) sb.append(l).append('\n');
  return sb.toString();
 }

 static synchronized void clear() { LINES.clear(); }

 static String maskSecrets(String json) {
  if (json == null) return "";
  return json
   .replaceAll("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}", "****-UUID-****")
   .replaceAll("(\"(?:password|publicKey|public_key|privateKey|private_key|auth|pass|shortId|short_id|address|server|serverName|server_name|sni|username|user|id)\"\\s*:\\s*\")[^\"]+(\")", "$1***$2");
 }
}
