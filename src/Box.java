package work.hund.one;
import java.io.*;
import java.net.*;
import java.util.ArrayDeque;
import java.util.UUID;
import org.json.*;

final class Box {
 private Process child;
 volatile String lastOutput = "";

 static JSONObject convert(JSONObject row, int port, String secret) throws JSONException {
  return convertWithHttp(row, port, 0, secret, false);
 }

 static JSONObject convertWithHttp(JSONObject row, int socksPort, int httpPort, String secret, boolean lanAccess) throws JSONException {
  JSONObject o = Profiles.single(row).getJSONObject("out");
  String proto = o.optString("protocol");
  JSONObject stream = o.optJSONObject("streamSettings");
  if (stream == null) stream = new JSONObject();
  String net = stream.optString("network", "tcp");
  String sec = stream.optString("security", "none");

  if (o.has("proxySettings") || (stream.has("sockopt") && stream.getJSONObject("sockopt").has("dialerProxy"))) {
   throw new UnsupportedOperationException();
  }
  if ("xhttp".equals(net) || "splithttp".equals(net)) {
   throw new UnsupportedOperationException();
  }

  JSONObject out = new JSONObject();
  JSONObject settings = o.getJSONObject("settings");

  if ("vless".equals(proto)) {
   if (!("tcp".equals(net) || "raw".equals(net) || "ws".equals(net) || "grpc".equals(net) || "httpupgrade".equals(net))) {
    throw new UnsupportedOperationException();
   }
   JSONObject server = settings.has("vnext") ? settings.getJSONArray("vnext").getJSONObject(0) : settings;
   JSONObject user = settings.has("vnext") ? server.getJSONArray("users").getJSONObject(0) : settings;
   if (!"none".equals(user.optString("encryption", "none"))) throw new UnsupportedOperationException();
   out.put("type", "vless")
    .put("server", server.getString("address"))
    .put("server_port", server.getInt("port"))
    .put("uuid", user.getString("id"));
   String flow = user.optString("flow", "");
   if (!flow.isEmpty()) out.put("flow", flow);
   applyTls(out, stream, sec, server.getString("address"));
   applyTransport(out, stream, net);
  } else if ("trojan".equals(proto)) {
   JSONObject server = settings.has("servers") ? settings.getJSONArray("servers").getJSONObject(0) : settings;
   out.put("type", "trojan")
    .put("server", server.getString("address"))
    .put("server_port", server.getInt("port"))
    .put("password", server.getString("password"));
   applyTls(out, stream, sec, server.getString("address"));
   applyTransport(out, stream, net);
  } else if ("vmess".equals(proto)) {
   JSONObject server = settings.has("vnext") ? settings.getJSONArray("vnext").getJSONObject(0) : settings;
   JSONObject user = settings.has("vnext") ? server.getJSONArray("users").getJSONObject(0) : settings;
   out.put("type", "vmess")
    .put("server", server.getString("address"))
    .put("server_port", server.getInt("port"))
    .put("uuid", user.getString("id"))
    .put("security", user.optString("security", "auto"))
    .put("alter_id", user.optInt("alterId", 0));
   applyTls(out, stream, sec, server.getString("address"));
   applyTransport(out, stream, net);
  } else if ("shadowsocks".equals(proto)) {
   JSONObject server = settings.has("servers") ? settings.getJSONArray("servers").getJSONObject(0) : settings;
   out.put("type", "shadowsocks")
    .put("server", server.getString("address"))
    .put("server_port", server.getInt("port"))
    .put("method", server.getString("method"))
    .put("password", server.getString("password"));
  } else if ("hysteria2".equals(proto) || "hysteria".equals(proto)) {
   String host = settings.optString("address", "");
   int p = settings.optInt("port", 443);
   if (settings.has("servers")) {
    JSONObject s = settings.getJSONArray("servers").getJSONObject(0);
    host = s.getString("address");
    p = s.getInt("port");
   }
   out.put("type", "hysteria2")
    .put("server", host)
    .put("server_port", p)
    .put("password", settings.optString("auth", settings.optString("password", "")));
   applyTls(out, stream, "tls", host);
  } else if ("socks".equals(proto)) {
   JSONObject server = settings.has("servers") ? settings.getJSONArray("servers").getJSONObject(0) : settings;
   out.put("type", "socks")
    .put("server", server.getString("address"))
    .put("server_port", server.getInt("port"));
   if (server.has("users") && server.getJSONArray("users").length() > 0) {
    JSONObject u = server.getJSONArray("users").getJSONObject(0);
    out.put("username", u.optString("user", "")).put("password", u.optString("pass", ""));
   }
  } else {
   throw new UnsupportedOperationException();
  }

  String listenAddr = lanAccess ? "0.0.0.0" : "127.0.0.1";
  JSONArray inbounds = new JSONArray();
  JSONObject socksIn = new JSONObject().put("type", "socks").put("listen", listenAddr).put("listen_port", socksPort);
  JSONArray usersArr = (secret != null && !secret.isEmpty())
    ? new JSONArray().put(new JSONObject().put("username", "one").put("password", secret))
    : null;
  if (usersArr != null) socksIn.put("users", usersArr);
  inbounds.put(socksIn);
  if (httpPort > 0) {
   JSONObject httpIn = new JSONObject().put("type", "http").put("listen", listenAddr).put("listen_port", httpPort);
   if (usersArr != null) httpIn.put("users", usersArr);
   inbounds.put(httpIn);
  }

  return new JSONObject()
   .put("log", new JSONObject().put("disabled", true))
   .put("inbounds", inbounds)
   .put("outbounds", new JSONArray().put(out));
 }

 private static void applyTls(JSONObject out, JSONObject stream, String sec, String fallbackHost) throws JSONException {
  if (!("tls".equals(sec) || "reality".equals(sec))) {
   if ("vless".equals(out.optString("type"))) throw new UnsupportedOperationException();
   return;
  }
  JSONObject opts = stream.optJSONObject(sec + "Settings");
  if (opts == null) opts = new JSONObject();
  JSONObject tls = new JSONObject().put("enabled", true)
   .put("server_name", opts.optString("serverName", fallbackHost));
  if (opts.optBoolean("allowInsecure", false)) tls.put("insecure", true);
  String fp = opts.optString("fingerprint", "chrome");
  if (!fp.isEmpty()) tls.put("utls", new JSONObject().put("enabled", true).put("fingerprint", fp));
  if (opts.has("alpn")) tls.put("alpn", opts.getJSONArray("alpn"));
  if ("reality".equals(sec)) {
   String pub = !opts.optString("password", "").isEmpty() ? opts.getString("password") : opts.optString("publicKey", "");
   tls.put("reality", new JSONObject().put("enabled", true)
    .put("public_key", pub).put("short_id", opts.optString("shortId")));
  }
  out.put("tls", tls);
 }

 private static void applyTransport(JSONObject out, JSONObject stream, String net) throws JSONException {
  if ("ws".equals(net)) {
   JSONObject ws = stream.optJSONObject("wsSettings");
   if (ws == null) ws = new JSONObject();
   JSONObject tr = new JSONObject().put("type", "ws").put("path", ws.optString("path", "/"));
   JSONObject headers = ws.optJSONObject("headers");
   if (headers != null && headers.length() > 0) tr.put("headers", headers);
   else if (!ws.optString("host", "").isEmpty()) {
    tr.put("headers", new JSONObject().put("Host", ws.getString("host")));
   }
   out.put("transport", tr);
  } else if ("grpc".equals(net)) {
   JSONObject gr = stream.optJSONObject("grpcSettings");
   if (gr == null) gr = new JSONObject();
   out.put("transport", new JSONObject().put("type", "grpc")
    .put("service_name", gr.optString("serviceName", "")));
  } else if ("httpupgrade".equals(net)) {
   JSONObject hu = stream.optJSONObject("httpupgradeSettings");
   if (hu == null) hu = new JSONObject();
   JSONObject tr = new JSONObject().put("type", "httpupgrade").put("path", hu.optString("path", "/"));
   if (!hu.optString("host", "").isEmpty()) tr.put("host", hu.getString("host"));
   out.put("transport", tr);
  }
 }

 JSONObject start(File exe, JSONObject row, int mtu) throws Exception {
  int port;
  try (ServerSocket s = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) {
   port = s.getLocalPort();
  }
  String pass = UUID.randomUUID().toString();
  JSONObject cfg = convert(row, port, pass);
  launch(exe, cfg, port, true);
  JSONObject server = new JSONObject().put("address", "127.0.0.1").put("port", port)
   .put("users", new JSONArray().put(new JSONObject().put("user", "one").put("pass", pass)));
  JSONObject out = new JSONObject().put("protocol", "socks")
   .put("settings", new JSONObject().put("servers", new JSONArray().put(server)));
  return Profiles.config(new JSONObject().put("out", out), mtu);
 }

 void startProxyOnly(File exe, JSONObject row, int socksPort, int httpPort, boolean lanAccess, String lanPass) throws Exception {
  String secret = lanAccess ? lanPass : null;
  JSONObject cfg = convertWithHttp(row, socksPort, httpPort, secret, lanAccess);
  launch(exe, cfg, socksPort, lanAccess && secret != null && !secret.isEmpty());
 }

 private void launch(File exe, JSONObject cfg, int port, boolean requireAuth) throws Exception {
  child = new ProcessBuilder(exe.getPath(), "run", "-c", "stdin").redirectErrorStream(true).start();
  try {
   final ArrayDeque<String> lines = new ArrayDeque<String>();
   Thread drain = new Thread(new Runnable() {
    public void run() {
     try (BufferedReader br = new BufferedReader(new InputStreamReader(child.getInputStream(), "UTF-8"))) {
      String line;
      while ((line = br.readLine()) != null) {
       String t = line.trim();
       if (t.isEmpty()) continue;
       synchronized (lines) {
        lines.addLast(t);
        while (lines.size() > 8) lines.removeFirst();
        StringBuilder sb = new StringBuilder();
        for (String s : lines) { if (sb.length() > 0) sb.append(" | "); sb.append(s); }
        lastOutput = sb.toString();
       }
      }
     } catch (Exception ignored) {}
    }
   }, "singbox-log");
   drain.setDaemon(true);
   drain.start();

   try (OutputStream os = child.getOutputStream()) {
    os.write(cfg.toString().getBytes("UTF-8"));
   }
   for (int n = 0; n < 100; n++) {
    if (!child.isAlive()) throw new IOException(lastOutput.isEmpty() ? "sing-box exited" : lastOutput);
    try (Socket sock = new Socket()) {
     sock.connect(new InetSocketAddress("127.0.0.1", port), 100);
     sock.setSoTimeout(300);
     sock.getOutputStream().write(requireAuth ? new byte[]{5, 1, 2} : new byte[]{5, 1, 0});
     int ver = sock.getInputStream().read();
     int method = sock.getInputStream().read();
     if (ver != 5 || method != (requireAuth ? 2 : 0)) throw new IOException("SOCKS handshake failed");
     return;
    } catch (ConnectException e) {
     Thread.sleep(40);
    }
   }
   throw new IOException("sing-box timeout");
  } catch (Exception e) {
   stop();
   throw e;
  }
 }

 boolean alive() { return child != null && child.isAlive(); }
 void stop() { if (child != null) { child.destroyForcibly(); child = null; } }
}
