package com.alphabyte.wristai;
import java.text.SimpleDateFormat;import java.util.*;import org.json.*;
/** Your tasks and expenses, and when to remind. Pure Java. */
final class Books {
  static final int FROM=9,TO=22;
  static String ymd(long t){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(t));}
  static JSONArray arr(String s){try{return new JSONArray(s);}catch(JSONException e){return new JSONArray();}}
  static boolean goodDate(String d){if(!d.matches("\\d{4}-\\d{2}-\\d{2}"))return false;SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);try{f.parse(d);return true;}catch(java.text.ParseException e){return false;}}
  static int addTask(JSONArray a,String text,String day,long now)throws JSONException{int id=1;for(int i=0;i<a.length();i++)id=Math.max(id,a.getJSONObject(i).getInt("id")+1);a.put(new JSONObject().put("id",id).put("text",text).put("day",day).put("done",false).put("said",now));return id;}
  /** id, or -1 for everything due today. Returns how many were ticked. */
  static int done(JSONArray a,int id,String today,boolean v)throws JSONException{int n=0;for(int i=0;i<a.length();i++){JSONObject t=a.getJSONObject(i);if(t.getBoolean("done")!=v&&(t.getInt("id")==id||id==-1&&t.getString("day").equals(today))){t.put("done",v);n++;}}return n;}
  static List<JSONObject> open(JSONArray a,String day){List<JSONObject> o=new ArrayList<JSONObject>();for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&!t.optBoolean("done")&&t.optString("day").equals(day))o.add(t);}return o;}
  static List<JSONObject> late(JSONArray a,String today){List<JSONObject> o=new ArrayList<JSONObject>();for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&!t.optBoolean("done")&&t.optString("day").compareTo(today)<0)o.add(t);}return o;}
  static long at(long now,int plusDays,int hour){Calendar c=Calendar.getInstance();c.setTimeInMillis(now);c.add(Calendar.DATE,plusDays);c.set(Calendar.HOUR_OF_DAY,hour);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c.getTimeInMillis();}
  /** When one task should be spoken next on its own day: 9 AM, then every few hours until 10 PM. 0 = not today. */
  static long due(JSONObject t,long now,int every){
    if(t.optBoolean("done")||!t.optString("day").equals(ymd(now)))return 0;long start=at(now,0,FROM),end=at(now,0,TO),said=t.optLong("said");
    long d=said<start?start:said+every*3600000L;return d>end?0:d;
  }
  static List<JSONObject> dueNow(JSONArray a,long now,int every){List<JSONObject> o=new ArrayList<JSONObject>();if(now<at(now,0,FROM)||now>at(now,0,TO)+60000)return o;for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);long d=due(t,now,every);if(d>0&&d<=now+5*60000L)o.add(t);}return o;}
  static long next(JSONArray a,long now,int every){long b=0;for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t.optBoolean("done"))continue;long d=due(t,now,every);if(d==0&&t.optString("day").compareTo(ymd(now))>0)d=dayStart(t.optString("day"));if(d>0&&(b==0||d<b))b=d;}return b==0?0:Math.max(b,now+1000);}
  private static long dayStart(String d){try{return at(new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(d).getTime(),0,FROM);}catch(java.text.ParseException e){return 0;}}
  static String names(List<JSONObject> l){StringBuilder s=new StringBuilder();for(int i=0;i<Math.min(4,l.size());i++)s.append(i==0?"":", ").append(l.get(i).optString("text"));if(l.size()>4)s.append(", +").append(l.size()-4);return s.toString();}
  /** Rows: total, then "what: amount" for the biggest ones, since a moment. */
  static double sum(JSONArray a,long from,final Map<String,Double> by){double s=0;for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o.optLong("t")<from)continue;double v=o.optDouble("amt");s+=v;String k=o.optString("what").toLowerCase(Locale.ROOT).trim();if(k.isEmpty())k="other";by.put(k,(by.containsKey(k)?by.get(k):0)+v);}return s;}
  static long since(String period,long now){Calendar c=Calendar.getInstance();c.setTimeInMillis(at(now,0,0));if(period.equals("week"))c.add(Calendar.DATE,-6);else if(period.equals("month"))c.set(Calendar.DAY_OF_MONTH,1);return c.getTimeInMillis();}
  static String report(JSONArray a,String period,long now,boolean ur){
    if(!period.equals("today")&&!period.equals("week"))period="month";final Map<String,Double> by=new HashMap<String,Double>();double s=sum(a,since(period,now),by);
    String when=ur?period.equals("today")?"آج":period.equals("week")?"پچھلے سات دن میں":"اس مہینے":period.equals("today")?"today":period.equals("week")?"in the last seven days":"this month";
    if(s==0)return ur?"ٹی جے، "+when+" کوئی خرچہ نہیں لکھا۔":"No expenses noted "+when+", TJ.";
    List<String> k=new ArrayList<String>(by.keySet());Collections.sort(k,new Comparator<String>(){public int compare(String x,String y){return Double.compare(by.get(y),by.get(x));}});
    StringBuilder t=new StringBuilder();for(int i=0;i<Math.min(3,k.size());i++)t.append(i==0?"":ur?"، ":", ").append(k.get(i)).append(' ').append(Math.round(by.get(k.get(i))));
    return ur?"ٹی جے، "+when+" کل "+Math.round(s)+" روپے خرچ ہوئے۔ "+(k.size()>1?"سب سے زیادہ: ":"")+t+"۔":"TJ, you spent "+Math.round(s)+" rupees "+when+". "+(k.size()>1?"Mostly: ":"")+t+".";
  }
  /** True once per dry spell: rain likely soon, daytime, not mentioned in the last six hours. */
  static boolean rain(double chance,int hour,long now,long last){return chance>=60&&hour>=7&&hour<23&&now-last>6*3600000L;}
  /** Battery level to announce, or 0. told = the last level announced since charging. */
  static int battery(int level,boolean charging,int told){if(charging)return 0;if(level<=10&&told!=10)return 10;if(level<=20&&told==0)return 20;return 0;}
}
