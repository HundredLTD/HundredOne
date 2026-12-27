package work.hund.one;
import org.json.*;
import java.util.*;

final class Library {
 final List<JSONObject> items=new ArrayList<>();
 int active;
 Library(String data,int position)throws JSONException{
  JSONArray arr=new JSONArray(data);
  for(int i=0;i<arr.length();i++)items.add(arr.getJSONObject(i));
  active=position>=0&&position<items.size()?position:0;
 }
 JSONObject current(){return items.isEmpty()?null:items.get(active);}
 JSONArray rows(){return current()==null?new JSONArray():current().optJSONArray("rows");}
 void put(String url,JSONArray rows,boolean select)throws JSONException{
  if(rows.length()==0)throw new JSONException("empty");
  int i=0;
  while(i<items.size()&&!url.equals(items.get(i).optString("url")))i++;
  JSONObject sub=i==items.size()?new JSONObject().put("title","Hundred "+(i+1)).put("auto",false):items.get(i);
  JSONArray old=sub.optJSONArray("rows");
  int chosen=sub.optInt("index",0);
  int target=-1,automatic=-1;
  for(int j=0;j<rows.length();j++){
   JSONObject p=rows.getJSONObject(j);
   String label=p.optString("name").toLowerCase(Locale.ROOT);
   if(automatic<0&&!label.contains("lte")&&(label.contains("автовыбор")||label.contains("auto")))automatic=j;
   for(int k=0;old!=null&&k<old.length();k++){
    JSONObject prev=old.getJSONObject(k);
    if(p.getString("name").equals(prev.getString("name"))){
     p.put("star",prev.optBoolean("star"));
     if(k==chosen)target=j;
     break;
    }
   }
  }
  if(sub.optBoolean("auto")||target<0)target=Math.max(0,automatic);
  sub.put("auto",false).put("index",target);
  sub.put("rows",rows).put("url",url).put("updated",System.currentTimeMillis());
  if(i==items.size())items.add(sub);
  if(select)active=i;
 }
 void remove(int i){
  items.remove(i);
  if(i<active||active>=items.size())active=Math.max(0,active-1);
 }
 static boolean eligible(String name){
  return !name.toLowerCase(Locale.ROOT).matches(".*(lte|только|автовыбор|telegram|телеграм|only tg).*");
 }
 static int best(JSONArray rows,long[] delays){
  int result=-1;
  for(int i=0;i<rows.length();i++)
   if(eligible(rows.optJSONObject(i).optString("name"))&&delays[i]>=0&&(result<0||delays[i]<delays[result]))result=i;
  return result;
 }
}
