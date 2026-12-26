package com.alphabyte.wristai;
import android.content.Context;import java.util.*;import org.json.*;
/** Your own named routines: one phrase, many actions. */
final class Protocols {
  /** Only harmless actions. Calls, messages, emergencies and PC jobs always need their own yes. */
  static final Set<String> SAFE=new HashSet<String>(Arrays.asList("torch_on","torch_off","volume","timer","alarm","open_app","play_music","media_play_pause","media_next","media_previous","note_add","task_add","task_list","briefing","events","weather","battery","time","date","diagnostics","announce_on","announce_off","say"));
  static JSONArray all(Context c){return Books.arr(Store.p(c).getString("protocols","[]"));}
  static void save(Context c,JSONArray a){Store.p(c).edit().putString("protocols",a.toString()).commit();}
  static String plain(String s){return s.toLowerCase(Locale.ROOT).replaceAll("\\bprotocols?\\b","").replaceAll("[^\\p{L}\\p{N}]","");}
  static JSONObject find(JSONArray a,String name){String q=plain(name);if(q.isEmpty())return null;for(int i=0;i<a.length();i++)if(plain(a.optJSONObject(i).optString("name")).equals(q))return a.optJSONObject(i);return null;}
  /** Keeps the allowed steps. Returns how many were kept, 0 when nothing was saved. */
  static int put(JSONArray a,String name,JSONArray steps)throws JSONException{
    name=name.replaceAll("(?i)\\s*protocol\\s*$","").trim();JSONArray k=new JSONArray();if(steps!=null)for(int i=0;i<steps.length()&&k.length()<12;i++){JSONObject s=steps.optJSONObject(i);if(s!=null&&SAFE.contains(s.optString("action")))k.put(s);}
    if(k.length()==0||plain(name).isEmpty())return 0;remove(a,name);a.put(new JSONObject().put("name",name).put("steps",k));return k.length();}
  static boolean remove(JSONArray a,String name){String q=plain(name);for(int i=0;i<a.length();i++)if(plain(a.optJSONObject(i).optString("name")).equals(q)){a.remove(i);return true;}return false;}
  static String describe(JSONObject p){StringBuilder b=new StringBuilder();JSONArray s=p.optJSONArray("steps");for(int i=0;i<s.length();i++){JSONObject x=s.optJSONObject(i);String a=x.optString("action"),v=x.optString("value");int n=(int)x.optDouble("number",0),m=(int)x.optDouble("number2",0);
      b.append(i==0?"":", ").append(a.equals("timer")?(n%60==0?n/60+" minute":n+" second")+" timer":a.equals("alarm")?String.format(Locale.US,"alarm at %d:%02d",n,m):a.equals("volume")?"volume "+n+"%":a.equals("open_app")?"open "+v:a.equals("play_music")?"play "+v:a.equals("say")?"say \u201c"+v+"\u201d":a.equals("announce_on")?"alerts on":a.equals("announce_off")?"alerts off":a.replace('_',' ')+(v.isEmpty()?"":" "+v));}return b.toString();}
  static String names(JSONArray a){StringBuilder b=new StringBuilder();for(int i=0;i<a.length();i++)b.append(i==0?"":", ").append(a.optJSONObject(i).optString("name"));return b.toString();}
}
