package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.database.Cursor;import android.net.Uri;import android.os.*;import java.util.*;import org.json.*;
/** Your day: task reminders, calendar alerts and the morning briefing. */
final class Day {
  /** Today's list. Unfinished tasks from earlier days move to today by themselves. */
  static JSONArray tasks(Context c){JSONArray a=Books.arr(Store.p(c).getString("tasks","[]"));if(Books.roll(a,today())>0)Store.p(c).edit().putString("tasks",a.toString()).commit();return a;}
  static void tasks(Context c,JSONArray a){
    JSONArray k=new JSONArray();String old=Books.ymd(System.currentTimeMillis()-14*86400000L);for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&!(t.optBoolean("done")&&t.optString("day").compareTo(old)<0))k.put(t);}
    Store.p(c).edit().putString("tasks",k.toString()).commit();plan(c);board(c,false);}
  /** The task list on the watch: a phone notification that GloryFit shows on the watch screen. It is posted again only when the list changes, or when forced (reminders, "show my tasks"). */
  static void board(Context c,boolean force){SharedPreferences p=Store.p(c);NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
    List<JSONObject> l=Books.board(tasks(c),today());JSONArray ids=new JSONArray();for(JSONObject t:l)ids.put(t.optInt("id"));String txt=Books.boardText(l);
    p.edit().putString("boardIds",ids.toString()).apply();
    if(l.isEmpty()){if(!p.getString("boardText","").isEmpty()){p.edit().putString("boardText","").apply();try{nm.cancel(55);}catch(RuntimeException e){}}return;}
    if(!p.getBoolean("taskWatch",true)&&!force)return;if(!force&&txt.equals(p.getString("boardText","")))return;p.edit().putString("boardText",txt).apply();
    Notification.Builder b=Hub.builder(c,"answers",txt,HomeActivity.class,5);b.setContentTitle("To do \u00B7 "+l.size()+" left");
    for(int i=0;i<Math.min(3,l.size());i++){int id=l.get(i).optInt("id");String t=l.get(i).optString("text");b.addAction(new Notification.Action.Builder(null,"Done: "+(t.length()>18?t.substring(0,18)+"\u2026":t),PendingIntent.getBroadcast(c,1000+id,new Intent(c,Wake.class).setAction("taskdone").putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build());}
    try{nm.notify(55,b.build());}catch(RuntimeException e){}}
  /** The task behind a number on the watch list, or null. */
  static JSONObject atNumber(Context c,int n){JSONArray a=tasks(c),ids=Books.arr(Store.p(c).getString("boardIds","[]"));
    if(ids.length()==0){List<JSONObject> l=Books.board(a,today());return n>=1&&n<=l.size()?l.get(n-1):null;}
    if(n<1||n>ids.length())return null;int id=ids.optInt(n-1);for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&t.optInt("id")==id&&!t.optBoolean("done"))return t;}return null;}
  static int every(Context c){return Math.max(1,Store.p(c).getInt("taskEvery",2));}
  static String today(){return Books.ymd(System.currentTimeMillis());}

  static final class Event{long id,at;String title;boolean all;}
  static List<Event> events(Context c,long from,long to){
    List<Event> o=new ArrayList<Event>();if(c.checkSelfPermission("android.permission.READ_CALENDAR")!=0)return o;
    try{Uri.Builder b=Uri.parse("content://com.android.calendar/instances/when").buildUpon();ContentUris.appendId(b,from);ContentUris.appendId(b,to);
      Cursor q=c.getContentResolver().query(b.build(),new String[]{"event_id","begin","title","allDay","selfAttendeeStatus"},"visible=1",null,"begin ASC");
      if(q!=null){while(q.moveToNext()){if(q.getInt(4)==2)continue;Event e=new Event();e.id=q.getLong(0);e.at=q.getLong(1);e.title=q.getString(2)==null||q.getString(2).isEmpty()?"an event":q.getString(2);e.all=q.getInt(3)==1;if(e.all||e.at>=from)o.add(e);}q.close();}
    }catch(RuntimeException e){Store.log(c,"Calendar: "+e.getClass().getSimpleName());}return o;
  }
  static List<String> lines(Context c,long from,long to){List<String> o=new ArrayList<String>();for(Event e:events(c,from,to)){String s=(e.all?"":Prayer.clock(e.at)+" ")+e.title;if(!o.contains(s))o.add(s);}return o;}

  private static void alarm(Context c,int code,String action,long at){
    AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent p=PendingIntent.getBroadcast(c,code,new Intent(c,Wake.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    if(at==0){a.cancel(p);return;}try{a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,p);}catch(SecurityException e){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,p);}}
  static void plan(Context c){
    SharedPreferences p=Store.p(c);long now=System.currentTimeMillis();alarm(c,5,"tasks",p.getBoolean("say_tasks",true)?Books.next(tasks(c),now,every(c)):0);
    long next=0;if(p.getBoolean("say_events",true)){int before=p.getInt("eventMin",15);for(Event e:events(c,now,now+24*3600000L)){if(e.all)continue;long t=e.at-before*60000L;if(t<=now||told(c,e))continue;next=t;break;}}alarm(c,6,"event",next);
    long b=0;if(p.getBoolean("say_brief",true)){int m=p.getInt("briefAt",8*60);b=Books.at(now,0,0)+m*60000L;if(b<=now)b=Books.at(now,1,0)+m*60000L;}alarm(c,7,"brief",b);
    long r=0;if(p.getBoolean("say_recap",true)){int m=p.getInt("recapAt",22*60);r=Books.at(now,0,0)+m*60000L;if(r<=now)r=Books.at(now,1,0)+m*60000L;}alarm(c,13,"recap",r);
    alarm(c,14,"week",p.getBoolean("say_week",true)?Books.weekly(now,Calendar.SUNDAY,20*60):0);
  }
  private static boolean told(Context c,Event e){return Store.p(c).getString("eventsTold","").contains("|"+e.id+"@"+e.at);}
  static void eventDue(Context c){
    int before=Store.p(c).getInt("eventMin",15);long now=System.currentTimeMillis();for(Event e:events(c,now,now+(before+1)*60000L)){if(e.all||told(c,e))continue;
      String t=Store.p(c).getString("eventsTold","");t="|"+e.id+"@"+e.at+t;Store.p(c).edit().putString("eventsTold",t.length()>1500?t.substring(0,1500):t).commit();int min=(int)Math.max(1,Math.round((e.at-now)/60000.0));
      Hub.note(c,"answers",56,Lines.event(e.title,min,false),null);Hub.say(c,Lines.event(e.title,min,Store.urdu(c)),Hub.INFO);}
    plan(c);
  }
  static void tasksDue(Context c){
    if(!Store.p(c).getBoolean("say_tasks",true)){plan(c);return;}long now=System.currentTimeMillis();JSONArray a=tasks(c);List<JSONObject> d=Books.dueNow(a,now,every(c));
    if(!d.isEmpty()){d=Books.speakable(a,now);try{for(JSONObject t:d)t.put("said",now);}catch(JSONException e){}Store.p(c).edit().putString("tasks",a.toString()).commit();
      remind(c,d);Hub.say(c,Lines.tasks(Books.names(d),d.size()>1,Store.urdu(c)),Hub.TASK);}
    plan(c);
  }
  private static void remind(Context c,List<JSONObject> d){board(c,true);}
  static void doneFromNote(Context c,int id){JSONArray a=tasks(c);try{Books.done(a,id,today(),true);}catch(JSONException e){}tasks(c,a);}

  /** Runs off the main thread because it fetches the weather. */
  static String briefing(Context c){
    double[] sky=null;SharedPreferences p=Store.p(c);if(p.contains("lat"))try{sky=Brain.sky(p.getFloat("lat",0),p.getFloat("lon",0));}catch(Exception e){Store.log(c,"Briefing without weather: "+e.getClass().getSimpleName());}
    long now=System.currentTimeMillis();JSONArray a=tasks(c);return Lines.briefing(Calendar.getInstance().get(Calendar.HOUR_OF_DAY),sky,lines(c,now,Books.at(now,1,0)),Books.names(Books.open(a,today())),Books.late(a,today()).size(),Store.urdu(c));
  }
  static void briefNow(final Context c){
    plan(c);final PowerManager.WakeLock w=((PowerManager)c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:brief");w.acquire(60000);
    new Thread(){public void run(){try{final String b=briefing(c),s=b+Guard.morning(c);Hub.note(c,"answers",57,b,null);new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){Hub.say(c,s,Hub.INFO);}});}finally{if(w.isHeld())w.release();}}}.start();
  }
  static String facts(Context c){
    StringBuilder s=new StringBuilder();JSONArray a=tasks(c);int n=0;for(int i=0;i<a.length()&&n<20;i++){JSONObject t=a.optJSONObject(i);if(t.optBoolean("done"))continue;if(n++==0)s.append(" Open tasks by number: ");s.append(t.optInt("id")).append(") ").append(t.optString("text")).append(" [").append(t.optString("day")).append("]; ");}
    JSONArray ids=Books.arr(Store.p(c).getString("boardIds","[]"));if(ids.length()>0){s.append(" The watch shows the tasks as a numbered list: ");for(int i=0;i<ids.length();i++)s.append(i+1).append(" is task ").append(ids.optInt(i)).append("; ");s.append("when they say a list number such as 'done 2', use the task number it stands for.");}
    List<String> e=Ears.people();if(!e.isEmpty())s.append(" People who wrote recently and can be answered with message: ").append(e).append('.');return s.toString();
  }
}
