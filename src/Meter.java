package work.hund.one;
import java.util.Locale;
final class Meter {
 volatile long rx,tx,down,up;
 private long last;
 Meter(long now){last=now;}
 void add(String stats,long now){
  long d=0,u=0;
  for(String row:stats.split(";")){
   String[] fields=row.split(",");
   if(fields.length!=3)continue;
   try{
    long count=Long.parseLong(fields[2]);
    if(count<=0)continue;
    if("downlink".equals(fields[1]))d+=count;
    if("uplink".equals(fields[1]))u+=count;
   }catch(NumberFormatException ignored){}
  }
  long dt=Math.max(1,now-last);
  down=d*1000/dt;up=u*1000/dt;last=now;rx+=d;tx+=u;
 }
 static String bytes(long n){
  String[] units={"Б","КБ","МБ","ГБ","ТБ"};
  int i=0;double v=n;
  while(v>=1024&&i<4){i++;v/=1024;}
  return String.format(Locale.ROOT,i==0?"%.0f %s":"%.1f %s",v,units[i]);
 }
}
