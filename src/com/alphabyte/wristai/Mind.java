package com.alphabyte.wristai;
import android.content.*;import java.io.*;import java.net.*;import java.text.SimpleDateFormat;import java.util.*;import org.json.*;
/**
 * Things the owner asked to remember, reminders tied to leaving or reaching a saved place, the night recap and the news.
 * The parts that take a JSONArray or a String are pure Java and tested off the phone.
 */
final class Mind {
  // ---- "remember this"
  static final int MAX_MEM=150;
  private static final Set<String> STOP=new HashSet<String>(Arrays.asList("the","and","where","what","did","put","kept","keep","kahan","kya","hai","mera","meri","mere","was","are","you","your","that","this","for","have","has","when","which","who","tell","remember","about","with","from","its","it's","can","please"));
  static JSONArray mem(Context c){return Books.arr(Store.p(c).getString("memory","[]"));}
  static void mem(Context c,JSONArray a){while(a.length()>MAX_MEM)a.remove(0);Store.p(c).edit().putString("memory",a.toString()).apply();}
  static void remember(JSONArray a,String text,long now)throws JSONException{a.put(new JSONObject().put("t",now).put("text",text.trim()));}
  static Set<String> words(String s){Set<String> o=new HashSet<String>();for(String w:s.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")){if(w.length()<3||STOP.contains(w))continue;o.add(w.length()>3&&w.endsWith("s")?w.substring(0,w.length()-1):w);}return o;}
  /** The memories that share the most words with the question, best first, newest first when equal. */
  static List<JSONObject> recall(JSONArray a,String q,int max){
    Set<String> qw=words(q);final Map<JSONObject,Integer> score=new HashMap<JSONObject,Integer>();List<JSONObject> o=new ArrayList<JSONObject>();
    for(int i=a.length()-1;i>=0;i--){JSONObject m=a.optJSONObject(i);if(m==null)continue;int s=0;for(String w:words(m.optString("text")))if(qw.contains(w))s++;if(s>0){score.put(m,s);o.add(m);}}
    Collections.sort(o,new Comparator<JSONObject>(){public int compare(JSONObject x,JSONObject y){return score.get(y)-score.get(x);}});
    return o.subList(0,Math.min(max,o.size()));
  }
  /** Removes the best match. Returns its text, or null. */
  static String forget(JSONArray a,String q){List<JSONObject> l=recall(a,q,1);if(l.isEmpty())return null;for(int i=0;i<a.length();i++)if(a.optJSONObject(i)==l.get(0)){a.remove(i);break;}return l.get(0).optString("text");}
  static String day(long t){return new SimpleDateFormat("d MMM",Locale.ENGLISH).format(new Date(t));}
  static String facts(Context c){JSONArray a=mem(c);if(a.length()==0)return "";StringBuilder s=new StringBuilder(" Things the user asked you to remember (date: what): ");
    for(int i=Math.max(0,a.length()-40);i<a.length();i++){JSONObject m=a.optJSONObject(i);s.append(day(m.optLong("t"))).append(": ").append(m.optString("text")).append("; ");}return s.toString();}

  // ---- reminders for leaving or reaching a place
  static JSONArray rem(Context c){return Books.arr(Store.p(c).getString("placeRem","[]"));}
  static void rem(Context c,JSONArray a){Store.p(c).edit().putString("placeRem",a.toString()).apply();}
  /** The saved place a spoken name means, or null. "Home" and "ghar" find a place with home in its name. */
  static JSONObject place(JSONArray ps,String name){
    String n=name.toLowerCase(Locale.ROOT).trim().replaceAll("^(my|the|mera|meri)\\s+","");if(n.isEmpty())return null;if(n.equals("ghar")||n.equals("house"))n="home";if(n.equals("daftar"))n="office";
    for(int i=0;i<ps.length();i++){JSONObject p=ps.optJSONObject(i);if(p!=null&&p.optString("name").toLowerCase(Locale.ROOT).trim().equals(n))return p;}
    for(int i=0;i<ps.length();i++){JSONObject p=ps.optJSONObject(i);String m=p==null?"":p.optString("name").toLowerCase(Locale.ROOT).trim();if(!m.isEmpty()&&(m.contains(n)||n.contains(m)))return p;}
    return null;
  }
  static void addRem(JSONArray a,String text,JSONObject place,boolean leave,long now)throws JSONException{
    int id=1;for(int i=0;i<a.length();i++)id=Math.max(id,a.getJSONObject(i).optInt("id")+1);
    a.put(new JSONObject().put("id",id).put("text",text.trim()).put("place",place.optString("id")).put("name",place.optString("name")).put("leave",leave).put("t",now));
  }
  /** Reminders for this place and direction. They are taken out of the list, so each is spoken once. */
  static List<JSONObject> take(JSONArray a,String placeId,boolean leave){List<JSONObject> o=new ArrayList<JSONObject>();
    for(int i=a.length()-1;i>=0;i--){JSONObject r=a.optJSONObject(i);if(r!=null&&r.optString("place").equals(placeId)&&r.optBoolean("leave")==leave){o.add(0,r);a.remove(i);}}return o;}
  static String spoken(String place,List<JSONObject> l,boolean leave,boolean ur){StringBuilder t=new StringBuilder();for(JSONObject r:l)t.append(t.length()==0?"":ur?"۔ اور ":". And ").append(r.optString("text"));
    if(ur)return "ٹی جے، "+(leave?"آپ "+place+" سے نکل رہے ہیں۔":"آپ "+place+" پہنچ گئے۔")+" یاد رکھیں: "+t+"۔";
    return "TJ, "+(leave?"you're leaving "+place+".":"you've reached "+place+".")+" Remember: "+t+".";}
  /** Called after every location update with where you were and where you are now. */
  static void moved(Context c,String was,String now,boolean arrived){
    homeRead(c,was,now);if(arrived&&!now.isEmpty()&&!now.equals(was))welcome(c,now);
    JSONArray a=rem(c);if(a.length()==0)return;List<JSONObject> l=new ArrayList<JSONObject>();String name="";boolean leave=false;
    if(!was.isEmpty()&&!was.equals(now)){l=take(a,was,true);leave=true;}
    List<JSONObject> in=now.isEmpty()||now.equals(was)?new ArrayList<JSONObject>():take(a,now,false);
    if(!l.isEmpty()){name=l.get(0).optString("name");tell(c,name,l,true);}
    if(!in.isEmpty())tell(c,in.get(0).optString("name"),in,false);
    if(!l.isEmpty()||!in.isEmpty())rem(c,a);
  }
  static boolean atHome(Context c){JSONObject h=place(Store.places(c),"home");if(h==null)return false;try{return new JSONObject(Store.p(c).getString("placeState","{}")).optString("in","").equals(h.optString("id"));}catch(JSONException e){return false;}}
  /** True when reaching this place gives the welcome-home summary instead of the plain arrival line. */
  static boolean welcomes(Context c,JSONObject p){JSONObject h=place(Store.places(c),"home");return p!=null&&h!=null&&Store.p(c).getBoolean("homeSummary",true)&&p.optString("id").equals(h.optString("id"));}
  /** The spoken summary when you get home. Missed calls are left out on purpose. */
  static String welcomeLine(String note,List<String> tasks,String event,int rain,int bad,boolean ur){StringBuilder s=new StringBuilder(ur?"گھر میں خوش آمدید، ٹی جے۔":"Welcome home, TJ.");
    if(!note.isEmpty())s.append(' ').append(note.trim()).append(note.trim().matches(".*[.!?۔]$")?"":".");
    if(ur)s.append(tasks.isEmpty()?" آج کا کوئی کام باقی نہیں۔":" آج کے "+tasks.size()+" کام باقی ہیں: "+join(tasks,"، ")+"۔");
    else s.append(tasks.isEmpty()?" No tasks left today.":tasks.size()==1?" One task left: "+tasks.get(0)+".":" "+tasks.size()+" tasks left: "+join(tasks,", ")+".");
    if(!event.isEmpty())s.append(ur?" اگلا: "+event+"۔":" Next: "+event+".");
    if(rain>=60)s.append(ur?" جلد بارش کا امکان ہے۔":" Rain is likely soon.");
    if(bad>0)s.append(ur?" "+bad+" پروجیکٹ مسئلے دیکھنے ہیں۔":bad==1?" One project problem needs a look.":" "+bad+" project problems need a look.");
    return s.toString();}
  private static String join(List<String> l,String sep){StringBuilder s=new StringBuilder();for(int i=0;i<Math.min(3,l.size());i++)s.append(i==0?"":sep).append(l.get(i));if(l.size()>3)s.append(sep).append(l.size()-3).append(" more");return s.toString();}
  private static void welcome(Context c,String placeId){JSONObject p=null;JSONArray ps=Store.places(c);for(int i=0;i<ps.length();i++)if(ps.optJSONObject(i).optString("id").equals(placeId))p=ps.optJSONObject(i);if(!welcomes(c,p))return;
    long t=System.currentTimeMillis();if(t-Store.p(c).getLong("welcomeAt",0)<2*3600000L)return;Store.p(c).edit().putLong("welcomeAt",t).apply();
    List<String> tasks=new ArrayList<String>();for(JSONObject o:Books.open(Day.tasks(c),Books.ymd(t)))tasks.add(o.optString("text"));
    List<String> ev=new ArrayList<String>();try{ev=Day.lines(c,t,Books.at(t,1,0));}catch(RuntimeException e){}
    int rain=Math.round(Store.p(c).getFloat("rainNow",-1)),bad=Cloud.on(c)?Store.p(c).getInt("cloudBad",0):0;boolean ur=Store.urdu(c);
    String s=welcomeLine(p.optString("note"),tasks,ev.isEmpty()?"":ev.get(0),rain,bad,ur);Store.log(c,"Welcome home summary");Hub.note(c,"answers",52,welcomeLine(p.optString("note"),tasks,ev.isEmpty()?"":ev.get(0),rain,bad,false),null);Hub.say(c,s,Hub.PLACE);}
  /** Reading messages aloud: TRUE on reaching home, FALSE on leaving it, null for no change. */
  static Boolean readFor(String home,String was,String now){if(home==null||home.isEmpty())return null;if(home.equals(now)&&!home.equals(was))return Boolean.TRUE;if(home.equals(was)&&!home.equals(now))return Boolean.FALSE;return null;}
  /** The "Only at home" switch: message text is read out at home and kept private outside. The owner can still flip it by hand. */
  static void homeRead(Context c,String was,String now){if(!Store.p(c).getBoolean("readAuto",true))return;JSONObject h=place(Store.places(c),"home");Boolean v=readFor(h==null?null:h.optString("id"),was,now);
    if(v==null||Store.p(c).getBoolean("readText",false)==v)return;Store.p(c).edit().putBoolean("readText",v).apply();Store.log(c,v?"Reached home: reading messages aloud":"Left home: messages no longer read aloud");}
  private static void tell(Context c,String name,List<JSONObject> l,boolean leave){String t=spoken(name,l,leave,false);Store.log(c,"Place reminder: "+t);Hub.note(c,"answers",54,t,null);Hub.say(c,spoken(name,l,leave,Store.urdu(c)),Hub.PLACE);}

  // ---- night recap and the week
  static JSONArray recaps(Context c){return Books.arr(Store.p(c).getString("recaps","[]"));}
  static void recap(Context c,String text,long now){JSONArray a=recaps(c);try{a.put(new JSONObject().put("t",now).put("day",Books.ymd(now)).put("text",text.trim()));}catch(JSONException e){}while(a.length()>60)a.remove(0);Store.p(c).edit().putString("recaps",a.toString()).apply();}
  /** The last seven days of recaps as "Mon 21 Dec: ...", oldest first. */
  static String week(JSONArray a,long now){StringBuilder s=new StringBuilder();String from=Books.ymd(now-6*86400000L);
    for(int i=0;i<a.length();i++){JSONObject r=a.optJSONObject(i);if(r==null||r.optString("day").compareTo(from)<0)continue;s.append(new SimpleDateFormat("EEE d MMM",Locale.ENGLISH).format(new Date(r.optLong("t")))).append(": ").append(r.optString("text")).append("\n");}return s.toString().trim();}
  static String weekSummary(Context c,boolean ur)throws Exception{
    String w=week(recaps(c),System.currentTimeMillis());if(w.isEmpty())return ur?"ٹی جے، اس ہفتے آپ نے مجھے اپنے کسی دن کے بارے میں نہیں بتایا۔":"TJ, you didn't tell me about any day this week.";
    if(Store.secret(c)||!Store.ready(c)){int n=w.split("\n").length;return ur?"ٹی جے، اس ہفتے آپ نے "+n+" دن کا حال بتایا۔":"TJ, you told me about "+n+(n==1?" day":" days")+" this week.";}
    return new Brain(Store.base(c),Store.key(c),Store.model(c),Store.fast(c)).week(w,ur);
  }
  static void nightAsk(Context c){Hub.note(c,"answers",58,"How was your day? Tap the watch and say \u201cMy day\u201d.",null);Hub.say(c,Store.urdu(c)?"ٹی جے، آج کا دن کیسا رہا؟ گھڑی پر ٹیپ کریں اور کہیں، میرا دن، پھر بتائیں۔":"TJ, how was your day? Tap the watch, say my day, and tell me about it.",Hub.INFO);}
  static void weekNow(final Context c){new Thread(){public void run(){String s;try{s=weekSummary(c,Store.urdu(c));}catch(Exception e){s="TJ, I couldn't make your week summary this time.";}final String t=s;
    Hub.note(c,"answers",59,t,null);new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){public void run(){Hub.say(c,t,Hub.INFO);}});}}.start();}

  // ---- news
  static String newsApi="https://news.google.com";
  static String newsUrl(String topic,boolean ur){String l=ur?"hl=ur&gl=PK&ceid=PK:ur":"hl=en-PK&gl=PK&ceid=PK:en";
    try{return topic==null||topic.trim().isEmpty()?newsApi+"/rss?"+l:newsApi+"/rss/search?q="+URLEncoder.encode(topic.trim(),"UTF-8")+"&"+l;}catch(UnsupportedEncodingException e){return newsApi+"/rss?"+l;}}
  /** Headlines from an RSS feed, without the " - Source" ending. */
  static List<String> titles(String xml,int max){List<String> o=new ArrayList<String>();int i=xml.indexOf("<item");
    while(i>=0&&o.size()<max){int a=xml.indexOf("<title>",i),b=a<0?-1:xml.indexOf("</title>",a);if(b<0)break;String t=xml.substring(a+7,b).trim();
      if(t.startsWith("<![CDATA["))t=t.substring(9,t.endsWith("]]>")?t.length()-3:t.length());
      t=t.replace("&quot;","\"").replace("&#39;","'").replace("&apos;","'").replace("&lt;","<").replace("&gt;",">").replace("&amp;","&").trim();int d=t.lastIndexOf(" - ");if(d>20)t=t.substring(0,d).trim();
      if(!t.isEmpty()&&!o.contains(t))o.add(t);i=xml.indexOf("<item",b);}
    return o;}
  static String headlines(String topic,boolean ur){try{HttpURLConnection c=(HttpURLConnection)new URL(newsUrl(topic,ur)).openConnection();c.setConnectTimeout(8000);c.setReadTimeout(10000);c.setRequestProperty("User-Agent","WristAI");
    if(c.getResponseCode()!=200)return "";InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] f=new byte[8192];int k;while((k=in.read(f))>0&&b.size()<600000)b.write(f,0,k);in.close();
    List<String> t=titles(b.toString("UTF-8"),10);StringBuilder s=new StringBuilder();for(String x:t)s.append("- ").append(x).append("\n");return s.toString().trim();}catch(IOException e){return "";}}
}
