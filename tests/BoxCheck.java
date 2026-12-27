package work.hund.one;
import org.json.*;
import java.io.File;
public class BoxCheck {
 public static void main(String[] args)throws Exception{
  JSONObject o=new JSONObject("{protocol:vless,settings:{address:'127.0.0.1',port:443,id:'11000000-0000-4000-8000-000000000001'},streamSettings:{security:tls,tlsSettings:{serverName:'example.org'}}}");
  JSONObject row=new JSONObject().put("out",o);
  Box b=new Box();
  JSONObject multi=new JSONObject().put("profile",new JSONObject().put("outbounds",new JSONArray().put(o).put(o)));
  try{Profiles.single(multi);throw new AssertionError();}catch(UnsupportedOperationException ok){}
  assert Profiles.single(row).getJSONObject("out")==o;
  try{
   JSONObject cfg=b.start(new File(args[0]),row,1400);
   assert b.alive()&&cfg.getJSONArray("outbounds").getJSONObject(0).getString("protocol").equals("socks");
  }finally{b.stop();}
  o.getJSONObject("streamSettings").put("security","reality").put("realitySettings",
   new JSONObject().put("serverName","example.org").put("publicKey","AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA").put("shortId","0112"));
  try{
   b.start(new File(args[0]),row,1400);
   assert b.alive();
  }finally{b.stop();}
  o.getJSONObject("streamSettings").put("network","xhttp");
  try{Box.convert(row,1080,"test");throw new AssertionError();}catch(UnsupportedOperationException ok){}
  System.out.println("OK");
 }
}
