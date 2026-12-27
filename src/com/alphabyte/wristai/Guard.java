package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.hardware.*;import android.location.*;import android.os.*;import java.util.*;import org.json.*;
/** Guardian: walk coach, sitting reminders, heart rate alerts and the safety check. Lives inside Hub. Health numbers stay on the phone. */
final class Guard implements SensorEventListener,LocationListener {
  static Guard me;static long skew;static long now(){return System.currentTimeMillis()+skew;}
  static volatile Body.Snap snap;private static volatile boolean reading;
  private final Hub c;private final Handler h=new Handler(Looper.getMainLooper());private final SensorManager sm;private final LocationManager lm;private final PowerManager.WakeLock wake;final Body.Detector d=new Body.Detector();
  private boolean sensing,wakes;private Sensor motion;private Location fix;private int said;private long gpsAt;
  Guard(Hub x){c=x;me=this;sm=(SensorManager)c.getSystemService(Context.SENSOR_SERVICE);lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
    wake=((PowerManager)c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:walk");wake.setReferenceCounted(false);c.registerReceiver(unlocked,new IntentFilter(Intent.ACTION_USER_PRESENT));sense();check(c);}
  void stop(){me=null;h.removeCallbacksAndMessages(null);try{sm.unregisterListener(this);}catch(RuntimeException e){}if(motion!=null)try{sm.cancelTriggerSensor(moved,motion);}catch(RuntimeException e){}gps(false);try{c.unregisterReceiver(unlocked);}catch(RuntimeException e){}if(wake.isHeld())wake.release();}
  private final BroadcastReceiver unlocked=new BroadcastReceiver(){public void onReceive(Context x,Intent i){alive(c);}};

  static boolean on(Context c){return Store.p(c).getBoolean("guard",true);}
  static int goal(Context c){return Store.p(c).getInt("goal",8000);}static int limit(Context c){return Store.p(c).getInt("heartMax",110);}
  static double stride(Context c){return Store.p(c).getFloat("stride",.72f);}
  static boolean canSense(Context c){return Build.VERSION.SDK_INT<29||c.checkSelfPermission("android.permission.ACTIVITY_RECOGNITION")==0;}
  static final String[] ASK={"READ_HEART_RATE","READ_STEPS","READ_SLEEP","READ_OXYGEN_SATURATION"};
  static boolean may(Context c,String p){return c.checkSelfPermission("android.permission.health."+p)==0;}
  static boolean canRead(Context c){if(Build.VERSION.SDK_INT<34)return false;for(String s:ASK)if(may(c,s))return true;return false;}
  static long midnight(){return Books.at(now(),0,0);}private static int hour(){Calendar k=Calendar.getInstance();k.setTimeInMillis(now());return k.get(Calendar.HOUR_OF_DAY);}

  // ---- steps
  void sense(){
    if(sensing||!on(c)||!canSense(c)||sm==null)return;Sensor s=sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER,true);wakes=s!=null;if(s==null)s=sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);if(s==null){Store.log(c,"This phone has no step sensor");return;}
    sensing=sm.registerListener(this,s,SensorManager.SENSOR_DELAY_NORMAL,20000000);
    // Without a step sensor that can wake the phone, the first movement wakes it instead.
    if(!wakes&&(motion=sm.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION))!=null)sm.requestTriggerSensor(moved,motion);
    Store.log(c,"Step sensor "+(sensing?"on":"refused")+(wakes?"":", without wake up"));}
  private final TriggerEventListener moved=new TriggerEventListener(){public void onTrigger(TriggerEvent e){if(me==null)return;wake.acquire(5*Body.MIN);h.postDelayed(new Runnable(){public void run(){if(me!=null&&motion!=null)sm.requestTriggerSensor(moved,motion);}},4*Body.MIN);}};
  public void onAccuracyChanged(Sensor s,int a){}
  public void onSensorChanged(SensorEvent e){long ago=(SystemClock.elapsedRealtimeNanos()-e.timestamp)/1000000;steps(now()-(ago<0||ago>10*Body.MIN?0:ago),(long)e.values[0]);}
  void steps(long t,long total){
    SharedPreferences p=Store.p(c);String day=Books.ymd(t);long base=p.getLong("stepBase",-1),was=p.getLong("stepTotal",-1);
    if(!day.equals(p.getString("stepDay",""))||!p.contains("stepBase"))p.edit().putString("stepDay",day).putLong("stepBase",was>=0&&total>=was?was:total).putLong("stepTotal",total).apply();
    else if(total<was)p.edit().putLong("stepBase",total-(was-base)).putLong("stepTotal",total).apply();
    else if(total-was>=10)p.edit().putLong("stepTotal",total).apply();
    int r=d.feed(t,total);if(r==Body.Detector.STARTED&&on(c))started();if(d.lastMove>p.getLong("lastMove",0)+30000)p.edit().putLong("lastMove",d.lastMove).apply();
    if(d.walk!=null)progress();goal();
  }
  /** The larger of what the phone counted and what the watch shared. */
  static int today(Context c){SharedPreferences p=Store.p(c);int a=p.getString("stepDay","").equals(Books.ymd(now()))?(int)(p.getLong("stepTotal",0)-p.getLong("stepBase",0)):0;Body.Snap s=snap;return s!=null&&s.today>a&&s.at>=midnight()?(int)s.today:Math.max(0,a);}
  private void goal(){SharedPreferences p=Store.p(c);String day=Books.ymd(now());if(!on(c)||today(c)<goal(c)||p.getString("goalDay","").equals(day))return;p.edit().putString("goalDay",day).apply();if(p.getBoolean("say_goal",true)&&hour()>=6&&hour()<23)Hub.say(c,Body.goal(goal(c),Store.urdu(c)),Hub.BODY);}

  // ---- walks
  private boolean coach(){return Store.p(c).getBoolean("say_walk",true);}
  private static int aqi(Context c){SharedPreferences p=Store.p(c);return now()-p.getLong("aqiAt",0)<2*3600000L?p.getInt("aqi",-1):-1;}
  private static double temp(Context c){SharedPreferences p=Store.p(c);return now()-p.getLong("tempAt",0)<2*3600000L?p.getFloat("tempNow",Float.NaN):Double.NaN;}
  private void started(){said=0;fix=null;gps(true);wake.acquire(5*Body.MIN);h.removeCallbacks(beat);h.postDelayed(beat,30000);Store.log(c,"Walk noticed");
    SharedPreferences p=Store.p(c);if(coach()&&now()-p.getLong("walkSaid",0)>45*Body.MIN){p.edit().putLong("walkSaid",now()).apply();double t=temp(c);Hub.say(c,Body.started(Double.isNaN(t)?0:t,p.getBoolean("say_air",true)?aqi(c):-1,Store.urdu(c)),Hub.BODY);}}
  private final Runnable beat=new Runnable(){public void run(){tick();}};
  void tick(){h.removeCallbacks(beat);Body.Walk w=d.tick(now());if(w!=null)finished(w);else if(d.walk!=null){wake.acquire(3*Body.MIN);h.postDelayed(beat,30000);}}
  private void progress(){Body.Walk w=d.walk;int km=(int)(w.metres(stride(c))/1000);if(km<=said)return;said=km;if(!coach())return;double pace=(w.last-w.start)/60000.0/(w.metres(stride(c))/1000);JSONObject b=last(c);
    Hub.say(c,Body.kilometre(km,w.minutes(),pace,b==null?0:b.optDouble("m")<800?0:b.optDouble("min")/(b.optDouble("m")/1000),Store.urdu(c)),Hub.BODY);}
  private void finished(Body.Walk w){
    gps(false);if(wake.isHeld())wake.release();if(w.riding>=5){Store.log(c,"Not a walk, you were riding");return;}double m=w.metres(stride(c));if(m<300)return;JSONObject b=last(c);JSONArray a=walks(c),o=new JSONArray();
    try{a.put(new JSONObject().put("s",w.start).put("e",w.last).put("n",w.steps).put("m",Math.round(m)).put("min",w.minutes()));for(int i=Math.max(0,a.length()-60);i<a.length();i++)o.put(a.get(i));}catch(JSONException e){}
    Store.p(c).edit().putString("walks",o.toString()).putFloat("stride",(float)Body.stride(stride(c),w.gps,w.steps)).apply();Store.log(c,"Walk saved, "+w.minutes()+" min");
    if(coach()&&(m>=500||w.minutes()>=8))Hub.say(c,Body.finished(m,w.minutes(),b==null?0:b.optDouble("m"),today(c),Store.urdu(c)),Hub.BODY);}
  static JSONArray walks(Context c){return Books.arr(Store.p(c).getString("walks","[]"));}
  static JSONObject last(Context c){JSONArray a=walks(c);return a.length()==0?null:a.optJSONObject(a.length()-1);}
  static List<long[]> walkTimes(Context c){List<long[]> o=new ArrayList<long[]>();JSONArray a=walks(c);for(int i=0;i<a.length();i++){JSONObject w=a.optJSONObject(i);o.add(new long[]{w.optLong("s"),w.optLong("e")});}if(me!=null&&me.d.walk!=null)o.add(new long[]{me.d.walk.start,me.d.walk.last});return o;}
  private void gps(boolean on){try{lm.removeUpdates(this);if(on&&c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")==0&&lm.isProviderEnabled(LocationManager.GPS_PROVIDER))lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,8000,5,this);}catch(RuntimeException e){}}
  public void onLocationChanged(Location l){
    Body.Walk w=d.walk;if(w==null||!l.hasAccuracy()||l.getAccuracy()>30)return;long t=now();if(fix==null){fix=l;gpsAt=t;return;}
    double m=PlaceLogic.dist(fix.getLatitude(),fix.getLongitude(),l.getLatitude(),l.getLongitude()),s=Math.max(1,(t-gpsAt)/1000.0);if(m<Math.max(8,l.getAccuracy()*.6))return;
    if(m/s>4.2){w.riding++;fix=l;gpsAt=t;return;}w.riding=Math.max(0,w.riding-1);w.gps+=m;fix=l;gpsAt=t;}
  public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}

  // ---- the check every 15 minutes
  static void plan(Context c){AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent i=PendingIntent.getBroadcast(c,8,new Intent(c,Wake.class).setAction("body"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    if(on(c)&&Store.p(c).getBoolean("hub",true))a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+15*Body.MIN,i);else a.cancel(i);}
  static void check(final Context c){plan(c);if(!on(c))return;load(c,1,new Runnable(){public void run(){if(me!=null)me.judge();}});}
  /** Reads the health store on another thread, then runs the callback on the main one. */
  static void load(final Context c,final int days,final Runnable then){
    final PowerManager.WakeLock w=((PowerManager)c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:body");w.acquire(60000);
    new Thread(){public void run(){try{read(c,days);}finally{new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){try{then.run();}finally{if(w.isHeld())w.release();}}});}}}.start();}
  static Body.Snap read(Context c,int days){if(!canRead(c)){Body.Snap s=new Body.Snap();s.at=now();s.problem="permission";return snap=s;}
    Body.Snap s;try{s=Health.read(c,days,now(),midnight());}catch(Throwable e){s=new Body.Snap();s.at=now();s.problem=e.getClass().getSimpleName();}
    String l="Health data: "+(s.problem.isEmpty()?"ok":s.problem)+(s.heart.isEmpty()?", no heart rate":"")+(s.sleep.isEmpty()?", no sleep":"")+(s.oxygen.isEmpty()?", no oxygen":"")+", from "+s.from;if(!l.equals(Store.p(c).getString("bodyLog",""))){Store.p(c).edit().putString("bodyLog",l).apply();Store.log(c,l);}
    Body.Snap old=snap;if(!s.problem.isEmpty()&&old!=null&&old.problem.isEmpty()&&now()-old.at<Body.DAY)return old;return snap=s;}
  void judge(){
    SharedPreferences p=Store.p(c);long t=now();int hr=hour();boolean ur=Store.urdu(c);tick();goal();Body.Snap s=snap;if(s==null)return;
    long move=Math.max(p.getLong("lastMove",0),d.lastMove);for(long[] x:s.steps)if(x[2]>=30&&x[2]*60000.0/Math.max(Body.MIN,x[1]-x[0])>=20)move=Math.max(move,x[1]);
    if(p.getBoolean("say_heart",true)&&hr>=8&&hr<23&&t-p.getLong("heartSaid",0)>=Body.MIN*60){long[] b=Body.high(s,walkTimes(c),limit(c),t,move);
      if(b!=null){p.edit().putLong("heartSaid",t).apply();Store.log(c,"Heart rate alert");if(!worry(b))Hub.say(c,Body.heartHigh(b,ur),Hub.HEART);return;}}
    if(d.walk!=null)return;int m=p.getInt("sitMin",120);
    if(p.getBoolean("say_sit",true)&&Body.sitting(t,move,p.getLong("sitSaid",0),m,hr,midnight()+5*3600000L)){p.edit().putLong("sitSaid",t).apply();Hub.say(c,Body.sit((int)Math.min(12*60,(t-move)/Body.MIN/30*30),place(c),ur),Hub.BODY);return;}
    String day=Books.ymd(t);if(p.getBoolean("say_smart",true)&&!day.equals(p.getString("smartDay",""))&&t-p.getLong("tempAt",0)<2*3600000L){int a=aqi(c),n=a<0?0:Body.smartWalk(hr,today(c),goal(c),temp(c),p.getFloat("rainNow",0),a,t-move<Body.MIN*60);
      if(n>0){p.edit().putString("smartDay",day).apply();Hub.say(c,Body.suggest(n,today(c),temp(c),a,ur),Hub.BODY);}}
  }
  static String name(Context c,String id){JSONArray a=Store.places(c);for(int i=0;i<a.length();i++)if(a.optJSONObject(i).optString("id").equals(id))return a.optJSONObject(i).optString("name");return "";}
  static String place(Context c){try{return name(c,new JSONObject(Store.p(c).getString("placeState","{}")).optString("in",""));}catch(JSONException e){return "";}}
  /** Remembers where you were, so heart rate can be compared between places. Kept for about two weeks. */
  static void moved(Context c,String in){JSONArray a=Books.arr(Store.p(c).getString("placeLog","[]")),o=new JSONArray();JSONArray l=a.optJSONArray(a.length()-1);if(l!=null&&l.optString(1).equals(in))return;a.put(new JSONArray().put(now()).put(in));for(int i=Math.max(0,a.length()-500);i<a.length();i++)o.put(a.opt(i));Store.p(c).edit().putString("placeLog",o.toString()).apply();}

  // ---- safety check: ask, ask again after 3 minutes, text after 6. Any tap on the watch or use of the phone cancels it.
  private boolean worry(long[] b){
    SharedPreferences p=Store.p(c);if(!p.getBoolean("safety",false)||Sos.problem(c)!=null||now()-p.getLong("safeLast",0)<6*3600000L||!Hub.watchNear(c))return false;
    p.edit().putInt("safeStep",1).putLong("safeAt",now()).putLong("safeLast",now()).commit();Store.log(c,"Safety check started");note(c);boolean u=Store.urdu(c);Hub.say(c,Body.heartHigh(b,u)+" "+Body.okay(false,u),Hub.HEART);alarm(c,3*Body.MIN);return true;}
  private static void note(Context c){Notification.Builder b=Hub.builder(c,"answers","Are you okay? Tap I'm okay, or your emergency contacts get a text in a few minutes.",HomeActivity.class,6);b.addAction(new Notification.Action.Builder(null,"I'm okay",PendingIntent.getBroadcast(c,9,new Intent(c,Wake.class).setAction("okay"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build());try{((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(62,b.build());}catch(RuntimeException e){}}
  private static void alarm(Context c,long in){AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent i=PendingIntent.getBroadcast(c,10,new Intent(c,Wake.class).setAction("safety"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);if(in==0){a.cancel(i);return;}try{a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+in,i);}catch(SecurityException e){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+in,i);}}
  static void safetyDue(Context c){
    SharedPreferences p=Store.p(c);int s=p.getInt("safeStep",0);if(s==0)return;
    // An old alarm, for example after a restart, must never send a text.
    if(now()-p.getLong("safeAt",0)>20*Body.MIN||!p.getBoolean("safety",false)){alive(c);return;}
    if(s==1){p.edit().putInt("safeStep",2).commit();Hub.say(c,Body.okay(true,Store.urdu(c)),Hub.HEART);alarm(c,3*Body.MIN);return;}
    p.edit().putInt("safeStep",0).commit();cancelNote(c);Store.log(c,"No answer, texting your contacts");Sos.send(c.getApplicationContext(),"Automatic message from my phone: my watch showed a high heart rate while I was resting and I did not answer a safety check. I may be fine, please call me. ");}
  private static void cancelNote(Context c){((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(62);}
  /** You used the watch or the phone, so you are fine. */
  static void alive(Context c){SharedPreferences p=Store.p(c);if(p.getInt("safeStep",0)==0)return;p.edit().putInt("safeStep",0).commit();alarm(c,0);cancelNote(c);Store.log(c,"Safety check answered");}

  // ---- answers and the morning report. Call off the main thread.
  static String morning(Context c){
    if(!on(c)||!Store.p(c).getBoolean("say_body",true))return "";Body.Snap s=read(c,8);long t=now(),m=midnight();List<long[]> w=walkTimes(c);
    return Body.morning(Body.sleepMinutes(s,m-6*3600000L,t),Body.resting(s,w,t-Body.DAY,t),Body.resting(s,w,t-8*Body.DAY,t-Body.DAY),(int)Math.max(0,s.yesterday),Body.oxygen(s,m-6*3600000L,t),Store.urdu(c));}
  static Object[][] places(Context c,Body.Snap s){List<Object[]> l=Body.byPlace(s,walkTimes(c),Books.arr(Store.p(c).getString("placeLog","[]"))),o=new ArrayList<Object[]>();for(Object[] x:l){String n=name(c,(String)x[0]);if(!n.isEmpty())o.add(new Object[]{n,x[1]});}return o.toArray(new Object[0][]);}
  static String answer(Context c,String what,boolean ur){
    if(!on(c))return ur?"ٹی جے، گارڈین بند ہے۔ ایپ کے باڈی ٹیب سے آن کریں۔":"Guardian is off, TJ. Turn it on in the app's Health tab.";
    if(what.equals("walk")){Body.Walk w=me==null?null:me.d.walk;if(w!=null){double m=w.metres(stride(c));return ur?"ابھی تک "+Body.dist(m,true)+"، "+Body.hours(w.minutes(),true)+" میں۔":"So far "+Body.dist(m,false)+" in "+Body.hours(w.minutes(),false)+", TJ.";}JSONObject l=last(c);if(l==null)return ur?"ابھی کوئی واک ریکارڈ نہیں ہوئی۔":"I haven't recorded a walk yet.";return ur?"آخری واک "+Body.dist(l.optDouble("m"),true)+" کی تھی، "+Body.hours(l.optInt("min"),true)+" میں۔":"Your last walk was "+Body.dist(l.optDouble("m"),false)+" in "+Body.hours(l.optInt("min"),false)+".";}
    if(what.equals("air")){int a=aqi(c);if(a<0)try{SharedPreferences p=Store.p(c);if(p.contains("lat")){a=Brain.air(p.getFloat("lat",0),p.getFloat("lon",0));p.edit().putInt("aqi",a).putLong("aqiAt",now()).apply();}}catch(Exception e){}return a<0?ur?"ہوا کی معلومات ابھی نہیں مل رہیں۔":"I can't get the air quality right now.":Body.airNow(a,ur);}
    if(what.equals("pressure"))return ur?"ٹی جے، گھڑی سے بلڈ پریشر کی ریڈنگ قابلِ بھروسہ نہیں ہوتی، اس لیے میں نہیں بتاتا۔ بازو والی مشین استعمال کریں۔":"I don't report blood pressure, TJ. A watch like this isn't reliable for it, so please use an arm cuff.";
    Body.Snap s=read(c,what.equals("report")||what.equals("heart")?8:2);long t=now(),m=midnight();List<long[]> w=walkTimes(c);
    if(what.equals("steps")){int n=today(c),g=goal(c);return ur?"آج "+n+" قدم ہوئے ہیں"+(n<g?"، "+(g-n)+" باقی ہیں۔":"، ہدف پورا!"):"You're at "+n+" steps"+(n<g?", "+(g-n)+" to go.":", goal done, TJ.");}
    if(!canRead(c))return ur?"ٹی جے، پہلے ایپ کے باڈی ٹیب سے ہیلتھ ڈیٹا کی اجازت دیں۔":"First allow your health data in the app's Health tab, TJ.";
    if(what.equals("sleep")){int n=Body.sleepMinutes(s,m-6*3600000L,t);return n<30?ur?"کل رات کی نیند کا ڈیٹا نہیں ملا۔ گلوری فٹ کھول کر سنک کریں۔":"I have no sleep data for last night. Open GloryFit once to sync.":ur?"رات کو آپ "+Body.hours(n,true)+" سوئے۔":"You slept "+Body.hours(n,false)+".";}
    if(what.equals("oxygen")){long[] l=Body.last(s.oxygen);return l==null?ur?"گلوری فٹ نے آکسیجن کا ڈیٹا شیئر نہیں کیا۔":"GloryFit hasn't shared any oxygen readings.":ur?"آخری آکسیجن ریڈنگ "+Math.round(l[1]/10.0)+" فیصد تھی، "+Body.hours((int)((t-l[0])/Body.MIN),true)+" پہلے۔":"Your last oxygen reading was "+Math.round(l[1]/10.0)+" percent, "+Body.hours((int)((t-l[0])/Body.MIN),false)+" ago.";}
    if(what.equals("heart")){long[] l=Body.last(s.heart);if(l==null)return ur?"دھڑکن کا ڈیٹا نہیں ملا۔ گلوری فٹ کھول کر سنک کریں۔":"I have no heart rate data. Open GloryFit once to sync.";int r=Body.resting(s,w,t-Body.DAY,t);String o=ur?"آخری ریڈنگ "+l[1]+" تھی، "+Body.hours((int)((t-l[0])/Body.MIN),true)+" پہلے۔"+(r>0?" آرام کی دھڑکن "+r+" ہے۔":""):"Your last reading was "+l[1]+", "+Body.hours((int)((t-l[0])/Body.MIN),false)+" ago."+(r>0?" At rest you're around "+r+".":"");
      Object[][] b=places(c,s);return b.length<2||(Integer)b[0][1]-(Integer)b[b.length-1][1]<4?o:o+" "+Body.places((String)b[0][0],(Integer)b[0][1],(String)b[b.length-1][0],(Integer)b[b.length-1][1],ur);}
    String o=Body.morning(Body.sleepMinutes(s,m-6*3600000L,t),Body.resting(s,w,t-Body.DAY,t),Body.resting(s,w,t-8*Body.DAY,t-Body.DAY),0,Body.oxygen(s,t-Body.DAY,t),ur).trim();int n=today(c);
    return (ur?"آج "+n+" قدم۔ ":n+" steps today. ")+(o.isEmpty()?ur?"باقی ڈیٹا کے لیے گلوری فٹ کھول کر سنک کریں۔":"For the rest, open GloryFit once to sync.":o);}
}
