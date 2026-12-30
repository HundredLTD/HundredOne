package work.hund.one;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

class Profiles {
 static volatile String deviceOs = "Android";
 static volatile String verOs = "";
 static volatile String deviceModel = "";
 static final String APP_VER = "1.1.0";

 static void applyDeviceHeaders(HttpsURLConnection c, String id) {
  c.setRequestProperty("x-hwid", id);
  c.setRequestProperty("x-device-os", deviceOs);
  if (!verOs.isEmpty()) c.setRequestProperty("x-ver-os", verOs);
  if (!deviceModel.isEmpty()) c.setRequestProperty("x-device-model", deviceModel);
  c.setRequestProperty("x-app-version", APP_VER);
 }

 static void ensureAssets(Context ctx) {
  File dir = ctx.getFilesDir();
  File stamp = new File(dir, "geo_stamp.txt");
  File geoip = new File(dir, "geoip.dat");
  File geosite = new File(dir, "geosite.dat");
  String wantStamp = APP_VER + ":" + geoip.length() + ":" + geosite.length();
  if (stamp.exists() && geoip.length() > 100000 && geosite.length() > 100000) {
   try (BufferedReader br = new BufferedReader(new FileReader(stamp))) {
    String cur = br.readLine();
    if (cur != null && cur.startsWith(APP_VER + ":")) return;
   } catch (Exception ignored) {}
  }

  String[] files = new String[]{"geoip.dat", "geosite.dat"};
  boolean ok = true;
  for (String name : files) {
   File target = new File(dir, name);
   File tmp = new File(dir, name + ".tmp");
   try {
    InputStream in = ctx.getAssets().open(name);
    try (OutputStream out = new FileOutputStream(tmp)) {
     byte[] buf = new byte[16384];
     int n;
     while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
    } finally {
     in.close();
    }
    if (!tmp.renameTo(target)) {
     target.delete();
     if (!tmp.renameTo(target)) ok = false;
    }
   } catch (Exception e) { ok = false; }
  }
  if (ok) {
   wantStamp = APP_VER + ":" + geoip.length() + ":" + geosite.length();
   try (FileOutputStream fos = new FileOutputStream(stamp)) {
    fos.write(wantStamp.getBytes("UTF-8"));
   } catch (Exception ignored) {}
  }
 }

 static String protocolSummary(JSONArray rows) {
  Map<String, Integer> counts = new LinkedHashMap<String, Integer>();
  for (int i = 0; i < rows.length(); i++) {
   JSONObject item = rows.optJSONObject(i);
   if (item == null) continue;
   String p = Feed.protocol(item);
   Integer cur = counts.get(p);
   counts.put(p, cur == null ? 1 : cur + 1);
  }
  StringBuilder sb = new StringBuilder();
  for (Map.Entry<String, Integer> e : counts.entrySet()) {
   if (sb.length() > 0) sb.append(", ");
   sb.append(e.getKey()).append(": ").append(e.getValue());
  }
  return sb.length() == 0 ? "пусто" : sb.toString();
 }

 static boolean isHundUrl(String link) {
  return link != null && link.matches("https://api[.]hund[.]work/sub/[a-zA-Z0-9_-]{8,64}(/json)?");
 }

 static String url(String link) {
  if (!isHundUrl(link)) throw new IllegalArgumentException();
  return link.endsWith("/json") ? link : link + "/json";
 }

 static String redeem(String code) throws Exception { return redeem(code, ""); }

 static String redeem(String code, String hwid) throws Exception {
  if (!code.matches("[A-Z2-9]{10}")) throw new IllegalArgumentException();
  HttpsURLConnection c = (HttpsURLConnection) new URL("https://cabinet.hund.work/api/cabinet/one/redeem").openConnection();
  c.setInstanceFollowRedirects(false);
  c.setConnectTimeout(10000);
  c.setReadTimeout(20000);
  c.setDoOutput(true);
  c.setRequestMethod("POST");
  c.setRequestProperty("Content-Type", "application/json");
  try {
   JSONObject payload = new JSONObject().put("code", code);
   if (hwid != null && !hwid.isEmpty()) {
    payload.put("hwid", hwid).put("device_os", deviceOs).put("ver_os", verOs)
           .put("device_model", deviceModel).put("app_version", APP_VER);
   }
   try (OutputStream out = c.getOutputStream()) {
    out.write(payload.toString().getBytes("UTF-8"));
   }
   if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
   ByteArrayOutputStream bos = new ByteArrayOutputStream();
   try (InputStream in = c.getInputStream()) {
    byte[] buf = new byte[4096];
    int n;
    while ((n = in.read(buf)) != -1) {
     if (bos.size() + n > 65536) throw new IOException();
     bos.write(buf, 0, n);
    }
   }
   return new JSONObject(bos.toString("UTF-8")).getString("url");
  } finally {
   c.disconnect();
  }
 }

 static Feed load(String link, String id) throws Exception {
  return loadWithPrefs(link, id, true, 10);
 }

 static Feed loadWithPrefs(String link, String id, boolean sendHwid, int timeoutSec) throws Exception {
  boolean isHund = isHundUrl(link);
  if (isHund && !sendHwid) throw new IOException("Неподдерживаемое приложение");
  String currentUrl = isHund ? url(link) : link;
  if (!currentUrl.startsWith("https://")) throw new IllegalArgumentException();
  String origHost = new URL(currentUrl).getHost();
  int toMs = Math.max(3, Math.min(30, timeoutSec)) * 1000;

  for (int hop = 0; hop < 5; hop++) {
   URL u = new URL(currentUrl);
   if (!"https".equalsIgnoreCase(u.getProtocol())) throw new IOException("Нужен HTTPS");
   boolean sameHost = u.getHost().equalsIgnoreCase(origHost);
   HttpsURLConnection c = (HttpsURLConnection) u.openConnection();
   c.setInstanceFollowRedirects(false);
   c.setConnectTimeout(toMs);
   c.setReadTimeout(toMs);
   String ua = isHund
     ? "HundredOne-App/" + APP_VER + " (Android; Happ-compatible)"
     : "v2rayNG/1.9.10 (HundredOne-App/" + APP_VER + ")";
   c.setRequestProperty("User-Agent", ua);
   if (sendHwid && sameHost) applyDeviceHeaders(c, id);
   if (isHund) c.setRequestProperty("Accept", "application/json");
   try {
    int code = c.getResponseCode();
    if (code >= 300 && code < 400 && !isHund) {
     String loc = c.getHeaderField("Location");
     if (loc == null || loc.isEmpty()) throw new IOException("Empty redirect");
     currentUrl = new URL(u, loc).toString();
     continue;
    }
    if (code == 403 || code == 426) throw new IOException("Неподдерживаемое приложение");
    if (code != 200) throw new IOException("HTTP " + code);
    try (InputStream in = c.getInputStream()) {
     return readFeed(in, c);
    }
   } finally {
    c.disconnect();
   }
  }
  throw new IOException("Слишком много редиректов");
 }

 private static Feed readFeed(InputStream in, HttpsURLConnection c) throws Exception {
  ByteArrayOutputStream data = new ByteArrayOutputStream();
  byte[] buf = new byte[8192];
  int n;
  while ((n = in.read(buf)) != -1) {
   if (data.size() + n > 4194304) throw new IOException();
   data.write(buf, 0, n);
  }
  String raw = data.toString("UTF-8");
  JSONArray rows = decodeFlexible(raw);
  Feed f = new Feed(
   rows,
   c.getHeaderField("profile-title"),
   c.getHeaderField("announce"),
   c.getHeaderField("subscription-userinfo"),
   c.getHeaderField("profile-update-interval")
  );
  f.setLinks(c.getHeaderField("profile-web-page-url"), c.getHeaderField("support-url"));
  return f;
 }

 static JSONArray decode(String text) throws Exception {
  String json = text.replace("\ufeff", "").trim();
  return parse(json.startsWith("{") ? new JSONArray().put(new JSONObject(json)) : new JSONArray(json));
 }

 static JSONArray decodeFlexible(String text) throws Exception {
  String clean = text.replace("\ufeff", "").trim();
  if (clean.startsWith("[") || clean.startsWith("{")) return decode(clean);
  if (!clean.contains("://")) {
   String b64 = clean.replaceAll("\\s+", "").replace('-', '+').replace('_', '/');
   while (b64.length() % 4 != 0) b64 += "=";
   try { clean = new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8); }
   catch (IllegalArgumentException ignored) {}
  }
  JSONArray rows = parseShareLinks(clean);
  if (rows.length() == 0) throw new IOException("No valid servers");
  return rows;
 }

 static JSONArray parseShareLinks(String text) throws Exception {
  JSONArray out = new JSONArray();
  for (String raw : text.split("\\r?\\n")) {
   String line = raw.trim();
   if (line.isEmpty() || !line.contains("://")) continue;
   try {
    JSONObject row = parseSingleLink(line, out.length() + 1);
    if (row != null) out.put(row);
   } catch (Exception ignored) {}
  }
  return out;
 }

 private static String urlDec(String s) {
  if (s == null) return "";
  try { return URLDecoder.decode(s.replace("+", "%2B"), "UTF-8"); }
  catch (Exception e) { return s; }
 }

 private static Map<String, String> queryMap(String q) {
  Map<String, String> map = new HashMap<String, String>();
  if (q == null || q.isEmpty()) return map;
  for (String part : q.split("&")) {
   int eq = part.indexOf('=');
   if (eq > 0) map.put(part.substring(0, eq), urlDec(part.substring(eq + 1)));
  }
  return map;
 }

 private static boolean isInsecureFlag(Map<String, String> q) {
  String a = q.get("allowInsecure");
  String b = q.get("insecure");
  return "1".equals(a) || "true".equalsIgnoreCase(a) || "1".equals(b) || "true".equalsIgnoreCase(b);
 }

 private static JSONObject parseSingleLink(String line, int idx) throws Exception {
  String scheme = line.substring(0, line.indexOf("://")).toLowerCase(Locale.ROOT);
  if ("vmess".equals(scheme)) {
   String b64 = line.substring(8).trim().replace('-', '+').replace('_', '/');
   while (b64.length() % 4 != 0) b64 += "=";
   JSONObject v = new JSONObject(new String(Base64.getDecoder().decode(b64), StandardCharsets.UTF_8));
   String name = v.optString("ps", "VMess " + idx);
   JSONObject user = new JSONObject().put("id", v.getString("id")).put("alterId", v.optInt("aid", 0))
    .put("security", v.optString("scy", "auto"));
   JSONObject vnext = new JSONObject().put("address", v.getString("add")).put("port", Integer.parseInt(String.valueOf(v.get("port"))))
    .put("users", new JSONArray().put(user));
   JSONObject stream = new JSONObject().put("network", v.optString("net", "tcp"));
   if ("tls".equals(v.optString("tls"))) {
    stream.put("security", "tls").put("tlsSettings", new JSONObject().put("serverName", v.optString("sni", v.optString("host", v.getString("add")))));
   }
   if ("ws".equals(v.optString("net"))) {
    JSONObject ws = new JSONObject().put("path", v.optString("path", "/"));
    if (!v.optString("host", "").isEmpty()) ws.put("headers", new JSONObject().put("Host", v.getString("host")));
    stream.put("wsSettings", ws);
   }
   return wrapSingleRow(name, new JSONObject().put("tag", "proxy").put("protocol", "vmess")
    .put("settings", new JSONObject().put("vnext", new JSONArray().put(vnext))).put("streamSettings", stream));
  }

  int hash = line.indexOf('#');
  String remark = hash >= 0 ? urlDec(line.substring(hash + 1)) : (scheme.toUpperCase(Locale.ROOT) + " " + idx);
  String noFrag = hash >= 0 ? line.substring(0, hash) : line;
  URI uri = new URI(noFrag);

  if ("ss".equals(scheme) && uri.getHost() == null) {
   String raw = noFrag.substring(5).trim();
   int at = raw.indexOf('@');
   if (at < 0) {
    String b = raw.replace('-', '+').replace('_', '/');
    while (b.length() % 4 != 0) b += "=";
    String dec = new String(Base64.getDecoder().decode(b), StandardCharsets.UTF_8);
    uri = new URI("ss://" + dec);
   }
  }

  String host = uri.getHost();
  int port = uri.getPort();
  if (host == null || port <= 0) return null;
  Map<String, String> q = queryMap(uri.getRawQuery());

  if ("hysteria2".equals(scheme) || "hy2".equals(scheme)) {
   String auth = uri.getUserInfo() == null ? "" : urlDec(uri.getUserInfo());
   String sni = q.containsKey("sni") ? q.get("sni") : host;
   JSONObject tls = new JSONObject().put("serverName", sni);
   if (isInsecureFlag(q)) tls.put("allowInsecure", true);
   if (q.containsKey("pinSHA256")) tls.put("pinnedPeerCertificateChainSha256", new JSONArray().put(q.get("pinSHA256")));
   JSONObject stream = new JSONObject().put("network", "hysteria2").put("security", "tls").put("tlsSettings", tls);
   JSONObject settings = new JSONObject().put("address", host).put("port", port).put("auth", auth);
   if (q.containsKey("obfs") && !q.get("obfs").isEmpty()) {
    JSONObject hy = new JSONObject().put("obfs", new JSONObject().put("type", q.get("obfs")).put("password", q.containsKey("obfs-password") ? q.get("obfs-password") : ""));
    stream.put("hysteriaSettings", hy);
   }
   return wrapSingleRow(remark, new JSONObject().put("tag", "proxy").put("protocol", "hysteria2")
    .put("settings", settings).put("streamSettings", stream));
  }

  if ("vless".equals(scheme) || "trojan".equals(scheme)) {
   String cred = uri.getUserInfo() == null ? "" : urlDec(uri.getUserInfo());
   String net = q.containsKey("type") ? q.get("type") : "tcp";
   String sec = q.containsKey("security") ? q.get("security") : ("trojan".equals(scheme) ? "tls" : "none");
   JSONObject stream = new JSONObject().put("network", net).put("security", sec);
   String sni = q.containsKey("sni") ? q.get("sni") : host;
   String fp = q.containsKey("fp") ? q.get("fp") : "chrome";
   if ("tls".equals(sec)) {
    JSONObject tls = new JSONObject().put("serverName", sni).put("fingerprint", fp);
    if (q.containsKey("alpn") && !q.get("alpn").isEmpty()) tls.put("alpn", new JSONArray(Arrays.asList(q.get("alpn").split(","))));
    if (isInsecureFlag(q)) tls.put("allowInsecure", true);
    stream.put("tlsSettings", tls);
   } else if ("reality".equals(sec)) {
    JSONObject rl = new JSONObject().put("serverName", sni).put("fingerprint", fp)
     .put("publicKey", q.containsKey("pbk") ? q.get("pbk") : "")
     .put("shortId", q.containsKey("sid") ? q.get("sid") : "");
    if (q.containsKey("spx")) rl.put("spiderX", q.get("spx"));
    stream.put("realitySettings", rl);
   }
   if ("ws".equals(net)) {
    JSONObject ws = new JSONObject().put("path", q.containsKey("path") ? q.get("path") : "/");
    if (q.containsKey("host")) ws.put("headers", new JSONObject().put("Host", q.get("host")));
    stream.put("wsSettings", ws);
   } else if ("grpc".equals(net)) {
    stream.put("grpcSettings", new JSONObject().put("serviceName", q.containsKey("serviceName") ? q.get("serviceName") : ""));
   } else if ("xhttp".equals(net) || "splithttp".equals(net)) {
    JSONObject xh = new JSONObject().put("path", q.containsKey("path") ? q.get("path") : "/");
    if (q.containsKey("host")) xh.put("host", q.get("host"));
    if (q.containsKey("mode")) xh.put("mode", q.get("mode"));
    if (q.containsKey("extra")) {
     try { xh.put("extra", new JSONObject(q.get("extra"))); } catch (Exception ignored) {}
    }
    stream.put("xhttpSettings", xh);
   } else if ("httpupgrade".equals(net)) {
    JSONObject hu = new JSONObject().put("path", q.containsKey("path") ? q.get("path") : "/");
    if (q.containsKey("host")) hu.put("host", q.get("host"));
    stream.put("httpupgradeSettings", hu);
   }

   JSONObject outbound;
   if ("vless".equals(scheme)) {
    JSONObject user = new JSONObject().put("id", cred)
     .put("encryption", q.containsKey("encryption") ? q.get("encryption") : "none");
    if (q.containsKey("flow") && !q.get("flow").isEmpty()) user.put("flow", q.get("flow"));
    JSONObject vnext = new JSONObject().put("address", host).put("port", port).put("users", new JSONArray().put(user));
    outbound = new JSONObject().put("tag", "proxy").put("protocol", "vless")
     .put("settings", new JSONObject().put("vnext", new JSONArray().put(vnext))).put("streamSettings", stream);
   } else {
    JSONObject srv = new JSONObject().put("address", host).put("port", port).put("password", cred);
    outbound = new JSONObject().put("tag", "proxy").put("protocol", "trojan")
     .put("settings", new JSONObject().put("servers", new JSONArray().put(srv))).put("streamSettings", stream);
   }
   return wrapSingleRow(remark, outbound);
  }

  if ("ss".equals(scheme)) {
   String ui = uri.getRawUserInfo();
   String method = "", pass = "";
   if (ui != null) {
    String dec = urlDec(ui);
    if (!dec.contains(":")) {
     String b = dec.replace('-', '+').replace('_', '/');
     while (b.length() % 4 != 0) b += "=";
     dec = new String(Base64.getDecoder().decode(b), StandardCharsets.UTF_8);
    }
    int colon = dec.indexOf(':');
    if (colon > 0) {
     method = dec.substring(0, colon);
     pass = dec.substring(colon + 1);
    }
   }
   JSONObject srv = new JSONObject().put("address", host).put("port", port).put("method", method).put("password", pass);
   return wrapSingleRow(remark, new JSONObject().put("tag", "proxy").put("protocol", "shadowsocks")
    .put("settings", new JSONObject().put("servers", new JSONArray().put(srv))));
  }

  if ("socks".equals(scheme)) {
   JSONObject srv = new JSONObject().put("address", host).put("port", port);
   String ui = uri.getUserInfo();
   if (ui != null && ui.contains(":")) {
    String[] parts = ui.split(":", 2);
    srv.put("users", new JSONArray().put(new JSONObject().put("user", urlDec(parts[0])).put("pass", urlDec(parts[1]))));
   }
   return wrapSingleRow(remark, new JSONObject().put("tag", "proxy").put("protocol", "socks")
    .put("settings", new JSONObject().put("servers", new JSONArray().put(srv))));
  }
  return null;
 }

 private static JSONObject wrapSingleRow(String name, JSONObject proxyOutbound) throws JSONException {
  JSONArray outs = new JSONArray()
   .put(proxyOutbound)
   .put(new JSONObject().put("tag", "direct").put("protocol", "freedom"))
   .put(new JSONObject().put("tag", "block").put("protocol", "blackhole"));
  return new JSONObject().put("name", name.trim()).put("profile", new JSONObject().put("outbounds", outs));
 }

 static JSONArray parse(JSONArray raw) throws Exception {
  JSONArray result = new JSONArray();
  for (int j = 0; j < raw.length(); j++) {
   JSONObject p = raw.getJSONObject(j);
   JSONArray outs = p.getJSONArray("outbounds");
   if (outs.length() == 0 || outs.toString().contains("unavailable.invalid")) throw new IOException();
   for (int k = 0; k < outs.length(); k++) outs.getJSONObject(k).getString("protocol");
   String name = p.optString("remarks", p.optString("remark", p.optString("name", "Профиль " + (j + 1))));
   result.put(new JSONObject().put("name", name).put("profile", p));
  }
  if (result.length() == 0) throw new IOException();
  return result;
 }

 static boolean group(JSONObject p) {
  JSONObject cfg = p.optJSONObject("profile");
  if (cfg == null) return false;
  JSONObject routing = cfg.optJSONObject("routing");
  return cfg.has("observatory") || cfg.has("burstObservatory") || (routing != null && routing.has("balancers"));
 }

 static JSONObject single(JSONObject row) throws JSONException {
  if (group(row)) throw new UnsupportedOperationException();
  JSONObject src = row.optJSONObject("profile");
  JSONArray outs = src == null ? new JSONArray().put(row.getJSONObject("out")) : src.getJSONArray("outbounds");
  JSONObject selected = null;
  for (int i = 0; i < outs.length(); i++) {
   JSONObject o = outs.getJSONObject(i);
   if (o.optString("protocol").matches("dns|freedom|blackhole")) continue;
   JSONObject stream = o.optJSONObject("streamSettings");
   JSONObject sock = stream == null ? null : stream.optJSONObject("sockopt");
   if (selected != null || !o.optString("protocol").matches("vless|vmess|trojan|shadowsocks|hysteria|hysteria2|socks")
       || o.has("proxySettings") || (sock != null && sock.has("dialerProxy"))) {
    throw new UnsupportedOperationException();
   }
   selected = o;
  }
  if (selected == null) throw new UnsupportedOperationException();
  return new JSONObject().put("out", selected);
 }

 static JSONObject config(JSONObject row, int mtu) throws JSONException {
  return buildConfig(row, mtu, false, 10808, 10809);
 }

 static JSONObject configProxyOnly(JSONObject row, int socksPort, int httpPort) throws JSONException {
  return buildConfig(row, 1400, true, socksPort, httpPort);
 }

 private static void migrateVlessOutbound(JSONObject o) throws JSONException {
  if (!"vless".equals(o.optString("protocol"))) return;
  JSONObject settings = o.optJSONObject("settings");
  if (settings == null) return;
  if (settings.has("vnext")) {
   JSONArray vn = settings.optJSONArray("vnext");
   if (vn != null && vn.length() > 0) {
    JSONObject srv = vn.getJSONObject(0);
    JSONObject flat = new JSONObject();
    flat.put("address", srv.getString("address"));
    flat.put("port", srv.getInt("port"));
    JSONArray us = srv.optJSONArray("users");
    if (us != null && us.length() > 0) {
     JSONObject u = us.getJSONObject(0);
     flat.put("id", u.getString("id"));
     String enc = u.optString("encryption", "none");
     flat.put("encryption", enc.isEmpty() ? "none" : enc);
     String flow = u.optString("flow", "");
     if (!flow.isEmpty()) flat.put("flow", flow);
     if (u.has("level")) flat.put("level", u.getInt("level"));
     if (u.has("reverse")) flat.put("reverse", u.get("reverse"));
     if (u.has("testpre")) flat.put("testpre", u.get("testpre"));
     if (u.has("testseed")) flat.put("testseed", u.get("testseed"));
    }
    o.put("settings", flat);
    return;
   }
  }
  if (settings.optString("encryption", "").isEmpty()) settings.put("encryption", "none");
  if (settings.has("flow") && settings.optString("flow", "").isEmpty()) settings.remove("flow");
 }

 private static JSONObject buildConfig(JSONObject row, int mtu, boolean proxyOnly, int socksPort, int httpPort) throws JSONException {
  JSONObject src = row.optJSONObject("profile");
  if (src == null) src = new JSONObject().put("outbounds", new JSONArray().put(row.getJSONObject("out")));
  JSONObject cfg = new JSONObject();
  for (String key : new String[]{"outbounds", "routing", "dns", "policy", "observatory", "burstObservatory", "fakedns", "transport", "fragment"}) {
   if (src.has(key)) cfg.put(key, src.get(key));
  }
  cfg = new JSONObject(cfg.toString());
  JSONArray out = cfg.getJSONArray("outbounds");
  for (int j = 0; j < out.length(); j++) {
   JSONObject o = out.getJSONObject(j);
   if (o.optString("tag").isEmpty()) o.put("tag", "one-" + j);
   migrateVlessOutbound(o);
  }

  JSONArray inbounds = new JSONArray();
  String mainTag = proxyOnly ? "socks-in" : "hundred-tun";
  if (proxyOnly) {
   inbounds.put(new JSONObject().put("tag", "socks-in").put("port", socksPort).put("listen", "127.0.0.1")
    .put("protocol", "socks").put("settings", new JSONObject().put("auth", "noauth").put("udp", true)));
   inbounds.put(new JSONObject().put("tag", "http-in").put("port", httpPort).put("listen", "127.0.0.1")
    .put("protocol", "http"));
  } else {
   JSONObject tun = new JSONObject().put("protocol", "tun").put("tag", "hundred-tun")
    .put("settings", new JSONObject().put("name", "hundred").put("mtu", mtu));
   JSONArray in = src.optJSONArray("inbounds");
   for (int j = 0; in != null && j < in.length(); j++) {
    JSONObject entry = in.getJSONObject(j);
    if (entry.has("sniffing") && !tun.has("sniffing")) tun.put("sniffing", entry.get("sniffing"));
   }
   inbounds.put(tun);
  }

  JSONArray in = src.optJSONArray("inbounds");
  Set<String> tags = new HashSet<String>();
  for (int j = 0; in != null && j < in.length(); j++) {
   JSONObject entry = in.getJSONObject(j);
   String proto = entry.optString("protocol");
   if (!Arrays.asList("socks", "http", "tun", "mixed").contains(proto)) continue;
   if (entry.has("tag")) tags.add(entry.getString("tag"));
  }
  JSONObject routing = cfg.optJSONObject("routing");
  JSONArray rules = routing == null ? null : routing.optJSONArray("rules");
  if (rules != null) {
   JSONArray cleanRules = new JSONArray();
   for (int j = 0; j < rules.length(); j++) {
    JSONObject r = rules.optJSONObject(j);
    if (r == null) continue;
    JSONArray from = r.optJSONArray("inboundTag");
    for (int k = 0; from != null && k < from.length(); k++) {
     if (tags.contains(from.optString(k))) from.put(k, mainTag);
    }
    if (r.has("domain") && r.optJSONArray("domain") != null && r.optJSONArray("domain").length() == 0) r.remove("domain");
    if (r.has("ip") && r.optJSONArray("ip") != null && r.optJSONArray("ip").length() == 0) r.remove("ip");
    cleanRules.put(r);
   }
   routing.put("rules", cleanRules);
  }
  JSONObject policy = cfg.optJSONObject("policy");
  if (policy == null) policy = new JSONObject();
  JSONObject sys = policy.optJSONObject("system");
  if (sys == null) sys = new JSONObject();
  policy.put("system", sys.put("statsOutboundUplink", true).put("statsOutboundDownlink", true));
  return cfg.put("policy", policy)
   .put("stats", new JSONObject())
   .put("log", new JSONObject().put("loglevel", "error"))
   .put("inbounds", inbounds);
 }

 static void applyAdvanced(JSONObject cfg, SharedPreferences prefs, boolean proxyOnly, boolean lanAuth) {
  try {
   if (proxyOnly && lanAuth) {
    JSONArray ins = cfg.optJSONArray("inbounds");
    for (int i = 0; ins != null && i < ins.length(); i++) {
     JSONObject ib = ins.optJSONObject(i);
     if (ib != null) ib.put("listen", "0.0.0.0");
    }
   }
   int ipPref = prefs.getInt("ip_pref", 0);
   String domStrat = ipPref == 1 ? "UseIPv4" : (ipPref == 2 ? "UseIPv6" : "");
   boolean useMux = prefs.getBoolean("enable_mux", false);
   boolean useFrag = prefs.getBoolean("enable_fragment", false);

   String proxyTag = null;
   JSONArray outs = cfg.optJSONArray("outbounds");
   if (outs != null) {
    for (int i = 0; i < outs.length(); i++) {
     JSONObject o = outs.optJSONObject(i);
     if (o == null) continue;
     String proto = o.optString("protocol");
     if (proxyTag == null && !proto.matches("dns|freedom|blackhole|loopback")) {
      proxyTag = o.optString("tag", "one-" + i);
     }
     if ("freedom".equals(proto) && !domStrat.isEmpty()) {
      JSONObject st = o.optJSONObject("settings");
      if (st == null) st = new JSONObject();
      st.put("domainStrategy", domStrat);
      o.put("settings", st);
     }
     if ("freedom".equals(proto) && useFrag) {
      JSONObject st = o.optJSONObject("settings");
      if (st == null) st = new JSONObject();
      st.put("fragment", new JSONObject().put("packets", "tlshello").put("length", "100-200").put("interval", "10-20"));
      o.put("settings", st);
     }
     if (useMux && ("vless".equals(proto) || "vmess".equals(proto) || "trojan".equals(proto))) {
      JSONObject stream = o.optJSONObject("streamSettings");
      String net = stream == null ? "tcp" : stream.optString("network", "tcp");
      JSONObject st = o.optJSONObject("settings");
      String flow = st == null ? "" : st.optString("flow", "");
      if (!"xhttp".equals(net) && !"splithttp".equals(net) && flow.isEmpty()) {
       o.put("mux", new JSONObject().put("enabled", true).put("concurrency", 8));
      }
     }
    }
   }
   int rMode = prefs.getInt("routing_mode", 0);
   if (rMode == 1 && proxyTag != null) {
    JSONObject allRule = new JSONObject().put("type", "field").put("network", "tcp,udp").put("outboundTag", proxyTag);
    cfg.put("routing", new JSONObject().put("domainStrategy", "AsIs").put("rules", new JSONArray().put(allRule)));
   }
  } catch (Exception e) {
   AppLog.e("Config", "applyAdvanced: " + e.getMessage());
  }
 }
}
