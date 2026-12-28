package com.alphabyte.wristai;
import java.text.SimpleDateFormat;import java.util.*;import org.json.*;
/** Your tasks, and when to remind. Pure Java. */
final class Books {
  static final int FROM=9,TO=22;
  static String ymd(long t){return new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(t));}
  static JSONArray arr(String s){try{return new JSONArray(s);}catch(JSONException e){return new JSONArray();}}
  static boolean goodDate(String d){if(!d.matches("\\d{4}-\\d{2}-\\d{2}"))return false;SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd",Locale.US);f.setLenient(false);try{f.parse(d);return true;}catch(java.text.ParseException e){return false;}}
  static int addTask(JSONArray a,String text,String day,long now)throws JSONException{return addTask(a,text,day,now,-1,false);}
  /** at = minutes after midnight, or -1 for no time. */
  static int addTask(JSONArray a,String text,String day,long now,int at,boolean star)throws JSONException{int id=1;for(int i=0;i<a.length();i++)id=Math.max(id,a.getJSONObject(i).getInt("id")+1);JSONObject t=new JSONObject().put("id",id).put("text",text).put("day",day).put("done",false).put("said",now);if(at>=0&&at<1440)t.put("at",at);if(star)t.put("star",true);a.put(t);return id;}
  /** A spoken time like 1530 into minutes after midnight, or -1. */
  static int hhmm(int n){return n<=0||n/100>23||n%100>59?-1:n/100*60+n%100;}
  static String clock(int m){return (m/60%12==0?12:m/60%12)+":"+(m%60<10?"0":"")+m%60+(m<720?" AM":" PM");}
  static long start(JSONObject t,long now){int m=t.optInt("at",-1);return m>=0?at(now,0,0)+m*60000L:at(now,0,FROM);}
  static long end(JSONObject t,long now){return Math.max(at(now,0,TO),start(t,now));}
  /** id, or -1 for everything due today. Returns how many were ticked. */
  static int done(JSONArray a,int id,String today,boolean v)throws JSONException{int n=0;for(int i=0;i<a.length();i++){JSONObject t=a.getJSONObject(i);if(t.getBoolean("done")!=v&&(t.getInt("id")==id||id==-1&&t.getString("day").equals(today))){t.put("done",v);if(v)t.put("doneAt",System.currentTimeMillis());n++;}}return n;}
  /** Moves unfinished tasks from earlier days to today, remembering the first day in "from". Returns how many moved. */
  static int roll(JSONArray a,String today){int n=0;for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t==null||t.optBoolean("done"))continue;String d=t.optString("day");if(d.isEmpty()||d.compareTo(today)>=0)continue;
    try{if(!t.has("from"))t.put("from",d);t.put("day",today);n++;}catch(JSONException e){}}return n;}
  /** The next given weekday (Calendar.SUNDAY...) at minutes after midnight, after now. */
  static long weekly(long now,int weekday,int minutes){Calendar c=Calendar.getInstance();c.setTimeInMillis(at(now,0,0));while(c.get(Calendar.DAY_OF_WEEK)!=weekday||c.getTimeInMillis()+minutes*60000L<=now)c.add(Calendar.DATE,1);return c.getTimeInMillis()+minutes*60000L;}
  static List<JSONObject> open(JSONArray a,String day){List<JSONObject> o=new ArrayList<JSONObject>();for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&!t.optBoolean("done")&&t.optString("day").equals(day))o.add(t);}return o;}
  /** The list shown on the watch: older unfinished tasks first, then today's. */
  static List<JSONObject> board(JSONArray a,String today){List<JSONObject> l=late(a,today);l.addAll(open(a,today));return l;}
  /** Short numbered lines for the watch screen, at most 8. */
  static String boardText(List<JSONObject> l){StringBuilder s=new StringBuilder();for(int i=0;i<Math.min(8,l.size());i++){String t=l.get(i).optString("text").trim();if(t.length()>28)t=t.substring(0,27)+"\u2026";int m=l.get(i).optInt("at",-1);
    s.append(i==0?"":"\n").append(i+1).append(". ").append(t);if(m>=0)s.append(" ").append(clock(m));}if(l.size()>8)s.append("\n+").append(l.size()-8).append(" more");return s.toString();}
  private static final String[] NUM={"zero","one","two","three","four","five","six","seven","eight","nine","ten"};
  /** "done 2", "2 done", "mark number 3 as done", "tick 4", "task one done", "2 ho gaya": the list number, else -1. */
  static int doneNumber(String heard){if(heard==null)return -1;String s=heard.toLowerCase(Locale.ROOT).replaceAll("[.,!?]"," ").replaceAll("\\s+"," ").trim();
    for(int i=1;i<NUM.length;i++)s=s.replaceAll("\\b"+NUM[i]+"\\b",String.valueOf(i));s=s.replaceAll("\\b(ek)\\b","1").replaceAll("\\b(teen)\\b","3").replaceAll("\\b(char|chaar)\\b","4").replaceAll("\\b(panch|paanch)\\b","5");
    java.util.regex.Matcher m=java.util.regex.Pattern.compile("^(?:(?:mark|tick|finish|complete|done)(?: off)? )?(?:task |number |task number |no )?(\\d{1,2})(?: (?:is |as )?(?:done|finished|complete|completed|ho gaya|ho gya|hogaya|kar diya|kar liya))?$").matcher(s);
    if(!m.matches())return -1;boolean verb=s.matches("^(mark|tick|finish|complete|done)\\b.*")||s.matches(".*\\b(done|finished|complete|completed|ho gaya|ho gya|hogaya|kar diya|kar liya)$");if(!verb)return -1;int n=Integer.parseInt(m.group(1));return n>=1&&n<=20?n:-1;}
  static List<JSONObject> late(JSONArray a,String today){List<JSONObject> o=new ArrayList<JSONObject>();for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&!t.optBoolean("done")&&t.optString("day").compareTo(today)<0)o.add(t);}return o;}
  static long at(long now,int plusDays,int hour){Calendar c=Calendar.getInstance();c.setTimeInMillis(now);c.add(Calendar.DATE,plusDays);c.set(Calendar.HOUR_OF_DAY,hour);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);return c.getTimeInMillis();}
  /** When one task should be spoken next on its own day: at its time or 9 AM, then every few hours until 10 PM. 0 = not today. */
  static long due(JSONObject t,long now,int every){
    if(t.optBoolean("done")||!t.optString("day").equals(ymd(now)))return 0;long start=start(t,now),end=end(t,now),said=t.optLong("said");
    long d=said<start?start:said+every*3600000L;return d>end?0:d;
  }
  static List<JSONObject> dueNow(JSONArray a,long now,int every){List<JSONObject> o=new ArrayList<JSONObject>();for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);long d=due(t,now,every);if(d>0&&d<=now+5*60000L&&now<=end(t,now)+60000)o.add(t);}return o;}
  /** Today's open tasks that may be spoken now: not ones whose time is still to come. */
  static List<JSONObject> speakable(JSONArray a,long now){List<JSONObject> o=new ArrayList<JSONObject>();for(JSONObject t:open(a,ymd(now)))if(start(t,now)<=now+5*60000L)o.add(t);return o;}
  static long next(JSONArray a,long now,int every){long b=0;for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t.optBoolean("done"))continue;long d=due(t,now,every);if(d==0&&t.optString("day").compareTo(ymd(now))>0)d=dayStart(t.optString("day"),t);if(d>0&&(b==0||d<b))b=d;}return b==0?0:Math.max(b,now+1000);}
  private static long dayStart(String d,JSONObject t){try{return start(t,new SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(d).getTime());}catch(java.text.ParseException e){return 0;}}
  static String names(List<JSONObject> l){StringBuilder s=new StringBuilder();for(int i=0;i<Math.min(4,l.size());i++){s.append(i==0?"":", ").append(l.get(i).optString("text"));int m=l.get(i).optInt("at",-1);if(m>=0)s.append(" at ").append(clock(m));}if(l.size()>4)s.append(", +").append(l.size()-4);return s.toString();}
  /** True once per dry spell: rain likely soon, daytime, not mentioned in the last six hours. */
  static boolean rain(double chance,int hour,long now,long last){return chance>=60&&hour>=7&&hour<23&&now-last>6*3600000L;}
  /** Battery level to announce, or 0. told = the last level announced since charging. */
  /** Charging news: "full" once per charge (never 11 PM to 7 AM, when the phone charges overnight), "early" when the charger comes out at 30% or less. was: -1 unknown, 0 unplugged, 1 plugged. */
  static String charge(int level,boolean plugged,int was,boolean fullTold,int hour){
    if(plugged)return level>=100&&!fullTold&&hour>=7&&hour<23?"full":null;
    return was==1&&level<=30?"early":null;}
  static int battery(int level,boolean charging,int told){if(charging)return 0;if(level<=10&&told!=10)return 10;if(level<=20&&told==0)return 20;return 0;}
}
