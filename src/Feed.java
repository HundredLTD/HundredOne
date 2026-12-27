package work.hund.one;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

final class Feed {
 final JSONArray rows;
 final JSONObject info = new JSONObject();

 static String text(String raw, int limit) {
  if (raw == null) return "";
  try {
   if (raw.startsWith("base64:")) {
    String encoded = raw.substring(7).trim().replaceAll("\\s+", "").replace('-', '+').replace('_', '/');
    while (encoded.length() % 4 != 0) encoded += "=";
    raw = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
   }
   raw = raw.replaceAll("[\\p{Cntrl}&&[^\\n]]", "").trim();
   return raw.length() > limit ? raw.substring(0, limit) + "…" : raw;
  } catch (IllegalArgumentException ex) { return ""; }
 }

 Feed(JSONArray profiles, String title, String message, String usage, String interval) throws JSONException {
  rows = profiles;
  info.put("title", text(title, 90)).put("message", text(message, 1500));
  if (usage != null) for (String pair : usage.split(";")) {
   String[] kv = pair.trim().split("=", 2);
   if (kv.length != 2 || !kv[0].matches("upload|download|total|expire")) continue;
   try {
    long value = Long.parseLong(kv[1].trim());
    if (value >= 0 && value <= Long.MAX_VALUE / 1000) info.put(kv[0], value);
   } catch (NumberFormatException ignored) {}
  }
  try {
   int hours = Integer.parseInt(interval);
   if (hours > 0 && hours <= 168) info.put("hours", hours);
  } catch (NumberFormatException ignored) {}
 }

 void setLinks(String pageUrl, String supportUrl) {
  try {
   if (pageUrl != null && pageUrl.trim().startsWith("https://")) info.put("page_url", pageUrl.trim());
   if (supportUrl != null && supportUrl.trim().startsWith("https://")) info.put("support_url", supportUrl.trim());
  } catch (JSONException ignored) {}
 }

 static String protocol(JSONObject item) {
  JSONObject cfg = item.optJSONObject("profile");
  JSONArray outs = cfg == null ? null : cfg.optJSONArray("outbounds");
  JSONObject out = item.optJSONObject("out");
  if (outs != null) for (int i = 0; i < outs.length(); i++) {
   JSONObject candidate = outs.optJSONObject(i);
   if (candidate != null && !candidate.optString("protocol").matches("freedom|blackhole|dns|loopback")) {
    out = candidate;
    break;
   }
  }
  if (out == null) return "XRAY";
  String proto = out.optString("protocol", "xray");
  JSONObject stream = out.optJSONObject("streamSettings");
  String network = stream == null ? "" : stream.optString("network", "");
  String security = stream == null ? "" : stream.optString("security", "");
  return (proto + (network.isEmpty() ? "" : " / " + network) + (security.isEmpty() ? "" : " / " + security)
    + (Profiles.group(item) ? "  ·  группа" : "")).toUpperCase(Locale.ROOT);
 }
}
