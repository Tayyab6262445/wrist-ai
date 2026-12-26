package com.alphabyte.wristai;
import android.content.*;import java.text.SimpleDateFormat;import java.util.*;import org.json.*;
final class Store {
  static final String[] NAMES={"Google Gemini (hears you directly)","OpenAI","Groq","My own server (Ollama)"};
  static final String[] URLS={"https://generativelanguage.googleapis.com/v1beta/openai","https://api.openai.com/v1","https://api.groq.com/openai/v1","http://192.168.1.10:11434/v1"};
  static SharedPreferences p(Context c){return c.getSharedPreferences("wristai",0);}
  static String base(Context c){return p(c).getString("base",URLS[0]);}
  static String key(Context c){return p(c).getString("key","");}
  static String model(Context c){return p(c).getString("model","gemini-3.8-flash");}
  static String lang(Context c){return p(c).getString("lang","en-US");}
  static String city(Context c){return p(c).getString("city","");}
  static boolean direct(Context c){return p(c).getBoolean("direct",true)&&Brain.gemini(base(c));}
  static boolean fast(Context c){return p(c).getBoolean("fast",true);}
  static boolean butler(Context c){return p(c).getBoolean("butler",false);}
  static String greet(Context c){return p(c).getString("greet",butler(c)?"At your service, TJ.":"I'm listening, TJ.").replaceAll("\\b[Bb]oss\\b","TJ");}
  static final int[] PAUSE={1000,1500,3000};static int pause(Context c){return PAUSE[Math.max(0,Math.min(2,p(c).getInt("pause",1)))];}
  static String next(Context c){return butler(c)?"What else, TJ?":"Go ahead, TJ.";}
  static String live(Context c){return butler(c)?"Checking my sources, TJ.":"Checking the latest for you, TJ.";}
  static String still(Context c){return butler(c)?"This one needs a moment longer, TJ.":"Still working on it, TJ.";}
  static String[] fills(Context c){return butler(c)?new String[]{"Right away, TJ.","One moment, TJ.","Let me see to that.","Already on it.","As you wish, TJ."}:new String[]{"Okay TJ, let me check.","One second, TJ.","Let me see, TJ.","Hmm, let me look at that.","Got it, TJ. One moment."};}
  static boolean secret(Context c){return p(c).getBoolean("private",false);}
  static boolean fill(Context c){return p(c).getBoolean("fill",true);}
  static boolean notify(Context c){return p(c).getBoolean("notify",true);}
  static boolean ready(Context c){return !model(c).isEmpty()&&(!key(c).isEmpty()||base(c).startsWith("http://"));}
  static void log(Context c,String s){
    String l=new SimpleDateFormat("HH:mm:ss",Locale.US).format(new Date())+"  "+s+"\n"+p(c).getString("log","");
    p(c).edit().putString("log",l.length()>7000?l.substring(0,7000):l).apply();
  }
  static boolean urdu(Context c){return p(c).getBoolean("alertsUrdu",true);}
  static boolean says(Context c,String kind){return p(c).getBoolean("hub",true)&&p(c).getBoolean("say_"+kind,true);}
  static void location(Context c,android.location.Location l){
    boolean far=!p(c).contains("lat")||PlaceLogic.dist(p(c).getFloat("lat",0),p(c).getFloat("lon",0),l.getLatitude(),l.getLongitude())>5000;
    p(c).edit().putFloat("lat",(float)l.getLatitude()).putFloat("lon",(float)l.getLongitude()).putLong("locAt",l.getTime()).putFloat("locAcc",l.getAccuracy()).apply();if(far)Prayer.schedule(c);
  }
  /** Freshest location any app on the phone got recently. */
  static void refreshLocation(Context c){if(c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0)return;try{android.location.LocationManager m=(android.location.LocationManager)c.getSystemService(Context.LOCATION_SERVICE);android.location.Location b=null;
    for(String s:m.getAllProviders()){android.location.Location l=m.getLastKnownLocation(s);if(l!=null&&(b==null||l.getTime()>b.getTime()))b=l;}if(b!=null&&b.getTime()>p(c).getLong("locAt",0))location(c,b);}catch(RuntimeException e){}}
  static JSONArray places(Context c){try{return new JSONArray(p(c).getString("places_list","[]"));}catch(JSONException e){return new JSONArray();}}
  static void places(Context c,JSONArray a){p(c).edit().putString("places_list",a.toString()).apply();}
  /** Saves where you are now. Returns a problem to tell the user, or null. */
  static String savePlace(Context c,String name,String note){
    refreshLocation(c);long now=System.currentTimeMillis();double la,lo;
    if(now-p(c).getLong("locAt",0)<15*60000L&&p(c).getFloat("locAcc",999)<=200){la=p(c).getFloat("lat",0);lo=p(c).getFloat("lon",0);}
    else if(now-p(c).getLong("askAt",0)<20*60000L){la=p(c).getFloat("askLat",0);lo=p(c).getFloat("askLon",0);}
    else return "I don't have a fresh location yet. Check that location is on, then try again in a minute.";
    try{JSONArray a=places(c),o=new JSONArray();for(int i=0;i<a.length();i++)if(!a.getJSONObject(i).optString("name").equalsIgnoreCase(name))o.put(a.getJSONObject(i));
      String id="p"+now;o.put(new JSONObject().put("id",id).put("name",name).put("note",note).put("lat",la).put("lon",lo));places(c,o);
      PlaceLogic g=new PlaceLogic(p(c).getString("placeState","{}"));g.s.put("in",id).put("cLat",la).put("cLon",lo).put("since",now);p(c).edit().putString("placeState",g.s.toString()).remove("askAt").apply();return null;}catch(JSONException e){return "I couldn't save that place.";}
  }
  static String facts(Context c){
    JSONArray pr=Protocols.all(c);String rt=pr.length()==0?"":" Saved protocols: "+Protocols.names(pr)+".";
    if(secret(c))return rt+(System.currentTimeMillis()-p(c).getLong("askAt",0)<60*60000L?" The user was just asked to name the new place they are at. If they say a name, use place_save.":"");
    StringBuilder s=new StringBuilder(Prayer.facts(c));JSONArray a=places(c);String in="";try{in=new JSONObject(p(c).getString("placeState","{}")).optString("in","");}catch(JSONException e){}
    if(a.length()>0){s.append("Saved places: ");for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);s.append(o.optString("name")).append(o.optString("id").equals(in)?" (the user is here now)":"").append(o.optString("note").isEmpty()?"":", note: "+o.optString("note")).append("; ");}}
    if(System.currentTimeMillis()-p(c).getLong("askAt",0)<60*60000L)s.append("The user was just asked to name the new place they are at. If they say a name, use place_save.");
    return s.append(Day.facts(c)).append(Mind.facts(c)).append(rt).toString();
  }
  static List<String[]> history(Context c){
    List<String[]> l=new ArrayList<String[]>();if(System.currentTimeMillis()-p(c).getLong("histAt",0)>30*60000L)return l;
    try{JSONArray a=new JSONArray(p(c).getString("hist","[]"));for(int i=0;i<a.length();i++)l.add(new String[]{a.getJSONArray(i).getString(0),a.getJSONArray(i).getString(1)});}catch(JSONException e){}return l;
  }
  static void history(Context c,List<String[]> l){JSONArray a=new JSONArray();for(String[] s:l)a.put(new JSONArray().put(s[0]).put(s[1]));p(c).edit().putString("hist",a.toString()).putLong("histAt",System.currentTimeMillis()).apply();}
}
