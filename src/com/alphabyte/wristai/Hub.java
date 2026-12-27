package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.location.*;import android.media.*;import android.net.Uri;import android.os.*;import android.speech.tts.*;import android.widget.Toast;import java.io.*;import java.util.*;import org.json.*;
/**
 * Runs while spoken alerts are on. It owns the speaking queue and the location checks.
 * Android 17 mutes background sound unless a foreground service like this one is running.
 */
public class Hub extends Service implements TextToSpeech.OnInitListener,LocationListener {
  static final int CALL=0,AZAN=1,PLACE=2,MESSAGE=3,TEST=4,WEATHER=5,TASK=6,INFO=7,BODY=8,HEART=9,RIDE=10;private static final int[] RANK={0,2,3,4,5,6,8,9,7,1,1};static Hub me;
  private static final class Item{String text;int kind;long at=SystemClock.elapsedRealtime();}
  private final Handler h=new Handler(Looper.getMainLooper());private final List<Item> q=new ArrayList<Item>();private Item now;private int run;private boolean second,bellOnly;
  private TextToSpeech tts;private boolean ready;private Link link;private MediaPlayer mp;private AudioManager am;private LocationManager lm;private String ringText="";private int ringCount;private boolean locOn;private PowerManager.WakeLock wake;private Guard guard;
  /** True when the watch can play sound now. */
  static boolean watchNear(Context c){for(AudioDeviceInfo d:((AudioManager)c.getSystemService(AUDIO_SERVICE)).getDevices(AudioManager.GET_DEVICES_OUTPUTS))if(d.getType()==Link.SCO||d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)return true;return false;}

  static void start(Context c){if(!Store.p(c).getBoolean("hub",true)||me!=null)return;go(c,new Intent(c,Hub.class));}
  private static void go(Context c,Intent i){try{if(Build.VERSION.SDK_INT>=26)Context.class.getMethod("startForegroundService",Intent.class).invoke(c,i);else c.startService(i);}catch(Exception e){Store.log(c,"Android blocked the background start. Open the app once.");}}
  static void say(Context c,String t,int kind){if(me!=null)me.add(t,kind);else go(c,new Intent(c,Hub.class).putExtra("text",t).putExtra("kind",kind));}
  static void call(Context c,String t){if(me!=null)me.ring(t);else go(c,new Intent(c,Hub.class).putExtra("ring",t));}
  /** Guardian was switched on or off, or got new permissions. */
  static void guard(){if(me!=null){if(me.guard!=null)me.guard.stop();me.guard=new Guard(me);}}
  static void callOver(){if(me!=null)me.ringEnd();}
  /** The AI session needs the watch: stop talking and let go of it. */
  static void yield(){if(me!=null)me.cancel(true);}

  static Notification build(Context c,String ch,String text,Class<?> open,boolean ongoing){return builder(c,ch,text,open,ongoing?0:text.contains("place")?2:0).setAutoCancel(!ongoing).setOngoing(ongoing).build();}
  static Notification.Builder builder(Context c,String ch,String text,Class<?> open,int tab){
    Notification.Builder b;try{
      if(Build.VERSION.SDK_INT>=26){Class<?> k=Class.forName("android.app.NotificationChannel");String nm=ch.equals("status")?"Running":ch.equals("azan")?"Prayer times":ch.equals("away")?"Watch left behind":"Answers and places";
        Object o=k.getConstructor(String.class,CharSequence.class,int.class).newInstance(ch,nm,ch.equals("status")?2:ch.equals("away")?4:3);if(!ch.equals("away"))k.getMethod("setSound",Uri.class,AudioAttributes.class).invoke(o,null,null);
        NotificationManager.class.getMethod("createNotificationChannel",k).invoke(c.getSystemService(NOTIFICATION_SERVICE),o);b=Notification.Builder.class.getConstructor(Context.class,String.class).newInstance(c,ch);}
      else b=new Notification.Builder(c);
    }catch(Exception e){b=new Notification.Builder(c);}
    b.setSmallIcon(R.drawable.ic_mic).setContentTitle("Wrist AI").setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true);
    if(open!=null)b.setContentIntent(PendingIntent.getActivity(c,(ch.equals("status")?20:30)+tab,new Intent(c,open).putExtra("tab",tab).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
    return b;
  }
  static void note(Context c,String ch,int id,String text,Class<?> open){try{((NotificationManager)c.getSystemService(NOTIFICATION_SERVICE)).notify(id,build(c,ch,text,open,false));}catch(RuntimeException e){}}

  @Override public IBinder onBind(Intent i){return null;}
  @Override public void onCreate(){super.onCreate();me=this;
    try{startForeground(9,build(this,"status","Ready to speak calls, messages, azan and places",HomeActivity.class,true));}catch(RuntimeException e){Store.log(this,"Android did not allow the background service. Open the app once.");stopSelf();}
    wake=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:alert");wake.setReferenceCounted(false);
    am=(AudioManager)getSystemService(AUDIO_SERVICE);lm=(LocationManager)getSystemService(LOCATION_SERVICE);restoreRing();tts=new TextToSpeech(this,this);Prayer.schedule(this);watchPlaces();weather(this);Day.plan(this);registerReceiver(power,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));pollPc();Cloud.plan(this);watchDevices();Store.log(this,"Background service started");guard=new Guard(this);}
  @Override public int onStartCommand(Intent i,int f,int id){
    if(i!=null&&i.hasExtra("text"))add(i.getStringExtra("text"),i.getIntExtra("kind",MESSAGE));if(i!=null&&i.hasExtra("ring"))ring(i.getStringExtra("ring"));if(i!=null&&i.hasExtra("siren"))alarm(i.getStringExtra("siren"));if(i!=null&&i.getBooleanExtra("find",false))findToggle();
    watchPlaces();if(guard!=null)guard.sense();return Store.p(this).getBoolean("hub",true)?START_STICKY:START_NOT_STICKY;}
  @Override public void onDestroy(){me=null;h.removeCallbacks(sirenTick);findStop();h.removeCallbacks(away);if(devices!=null)try{am.unregisterAudioDeviceCallback((AudioDeviceCallback)devices);}catch(Throwable e){}if(sm!=null){sm.release();sm=null;}if(guard!=null){guard.stop();guard=null;}cancel(false);restoreRing();try{unregisterReceiver(power);}catch(RuntimeException e){}h.removeCallbacksAndMessages(null);if(tts!=null)tts.shutdown();try{lm.removeUpdates(this);}catch(RuntimeException e){}if(wake!=null&&wake.isHeld())wake.release();super.onDestroy();}

  // ---- speaking queue
  public void onInit(int s){if(s!=TextToSpeech.SUCCESS){Store.log(this,"Text to speech failed");return;}ready=true;
    tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){public void onStart(String i){}
      public void onDone(final String i){h.post(new Runnable(){public void run(){if(now!=null&&i.equals("a"+run))route();}});}
      public void onError(final String i){h.post(new Runnable(){public void run(){if(now!=null&&i.equals("a"+run)){Store.log(Hub.this,"Voice failed for an alert");done();}}});}});next();}
  /** The phone is on Do Not Disturb. */
  static boolean dnd(Context c){try{return ((NotificationManager)c.getSystemService(NOTIFICATION_SERVICE)).getCurrentInterruptionFilter()>1;}catch(RuntimeException e){return false;}}
  private void add(String t,int kind){Item x=new Item();x.text=t;x.kind=kind;
    if(kind!=CALL&&kind!=RIDE&&kind!=TEST&&Store.p(this).getBoolean("dndSync",true)&&dnd(this)){Store.log(this,"Phone is on Do Not Disturb, "+KIND[kind].toLowerCase(Locale.ROOT)+" alert not spoken");return;}
    if(kind==MESSAGE){int m=0;for(Item y:q)if(y.kind==MESSAGE)m++;if(m>=4){Store.log(this,"Too many messages at once, skipped one");return;}}
    q.add(x);wake.acquire(150000);next();}
  private final Runnable retry=new Runnable(){public void run(){next();}};
  /** The phone screen's voice preview holds the queue until this time, so two sounds never play at once. */
  static volatile long hold;
  static boolean talking(){Hub x=me;return x!=null&&(x.now!=null||x.sm!=null||x.fm!=null);}
  private void next(){
    h.removeCallbacks(retry);if(now!=null||!ready)return;
    if(sm!=null||fm!=null||SystemClock.elapsedRealtime()<hold){h.postDelayed(retry,sm!=null||fm!=null?3000:1000);return;}
    if(q.isEmpty()){if(wake.isHeld()&&ringText.isEmpty())wake.release();if(!Store.p(this).getBoolean("hub",true)&&ringText.isEmpty())stopSelf();return;}
    int mode=am.getMode();boolean busy=VoiceActivity.active||mode==AudioManager.MODE_IN_CALL||mode==AudioManager.MODE_IN_COMMUNICATION;long t=SystemClock.elapsedRealtime();
    Item b=null;for(Iterator<Item> it=q.iterator();it.hasNext();){Item x=it.next();if(t-x.at>(x.kind==CALL?8000:x.kind==AZAN?8*60000:x.kind==TASK||x.kind==INFO?20*60000:x.kind==HEART?6*60000:3*60000)){it.remove();continue;}if(b==null||RANK[x.kind]<RANK[b.kind])b=x;}
    if(b==null){h.postDelayed(retry,200);return;}if(busy||!ringText.isEmpty()&&b.kind!=CALL){h.postDelayed(retry,3000);return;}
    q.remove(b);now=b;run++;second=false;final int my=run;h.postDelayed(new Runnable(){public void run(){if(run==my&&now!=null){Store.log(Hub.this,"Alert took too long");done();}}},b.kind==INFO?100000:45000);
    if(!Speech.apply(this,tts,b.text)){if(Speech.urdu(b.text))Store.log(this,"Urdu voice is not installed. Using the bell now, English next time.");Store.p(this).edit().putBoolean("alertsUrdu",false).apply();bellOnly=true;route();return;}
    bellOnly=false;
    if(tts.synthesizeToFile(b.text,null,new File(getCacheDir(),"alert.wav"),"a"+run)!=TextToSpeech.SUCCESS)done();
  }
  private void route(){
    String where=Store.p(this).getString("where","watch");final int my=run;
    if(where.equals("phone")){play(false);return;}
    // The watch plays alerts through its media speaker at once. The voice channel is only for ringing calls, or without media sound.
    if(now.kind!=CALL&&media()!=null){play(false);return;}
    if(now.kind==CALL)lowerRing();
    link=new Link(this,now.kind!=CALL);link.gentle=now.kind==CALL;link.open(3500,new Link.Ready(){public void ready(boolean ok){if(run!=my||now==null)return;if(!ok){missed();return;}live(my,SystemClock.elapsedRealtime());}});
  }
  private void live(final int my,final long t0){
    if(run!=my||now==null||link==null)return;
    if(link.connected()){h.postDelayed(new Runnable(){public void run(){if(run==my&&now!=null)play(true);}},450);return;}
    if(SystemClock.elapsedRealtime()-t0>(now.kind==CALL?3000:4000)){missed();return;}
    h.postDelayed(new Runnable(){public void run(){live(my,t0);}},120);
  }
  private AudioDeviceInfo media(){AudioDeviceInfo s=null,m=null;for(AudioDeviceInfo d:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){if(d.getType()==Link.SCO)s=d;if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)m=d;}
    return m!=null&&(s==null||String.valueOf(m.getProductName()).equals(String.valueOf(s.getProductName())))?m:null;}
  /** The watch's voice channel did not open. The phone stays quiet unless you asked for it, or it is azan. */
  private void missed(){
    String where=Store.p(this).getString("where","watch");boolean phone=where.equals("both")||now.kind==AZAN&&Store.p(this).getBoolean("azanPhone",false);
    Store.log(this,"Watch did not open for "+KIND[now.kind]);
    if(media()!=null||phone){play(false);return;}
    if(now.kind==TEST)Toast.makeText(this,"The watch did not open its speaker. Is it connected for calls?",Toast.LENGTH_LONG).show();
    done();
  }
  private static final String[] KIND={"Call","Azan","Place","Message","Test","Weather","Task","Info","Body","Heart","Ride"};
  private void play(final boolean w){
    if(!w&&link!=null){link.close();link=null;}
    final AudioDeviceInfo a2dp=w||second||Store.p(this).getString("where","watch").equals("phone")?null:media();
    if(!w&&a2dp==null&&now.kind!=AZAN&&now.kind!=TEST&&am.getRingerMode()!=AudioManager.RINGER_MODE_NORMAL){Store.log(this,"Phone is on silent, alert not spoken");done();return;}
    if(now.kind==CALL)lowerRing();
    Store.log(this,KIND[now.kind]+" spoken on "+(w?"watch":a2dp!=null?"watch speaker":"phone"));
    File chime=new File(getCacheDir(),"chime"+(now.kind==AZAN?1:0)+".wav");if(!chime.exists())try{FileOutputStream o=new FileOutputStream(chime);o.write(Chime.wav(now.kind==AZAN));o.close();}catch(IOException e){}
    file(chime,w,a2dp,new Runnable(){public void run(){Runnable end=new Runnable(){public void run(){
      if((w||a2dp!=null)&&!second&&(Store.p(Hub.this).getString("where","watch").equals("both")||now.kind==AZAN&&Store.p(Hub.this).getBoolean("azanPhone",false))){second=true;play(false);}else done();}};if(bellOnly)end.run();else file(new File(getCacheDir(),"alert.wav"),w,a2dp,end);}});
  }
  private void file(File f,boolean w,AudioDeviceInfo to,final Runnable then){
    final int my=run;try{
      final MediaPlayer m=new MediaPlayer();mp=m;m.setAudioAttributes(new AudioAttributes.Builder().setUsage(w?AudioAttributes.USAGE_VOICE_COMMUNICATION:to!=null?AudioAttributes.USAGE_MEDIA:AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
      FileInputStream in=new FileInputStream(f);try{m.setDataSource(in.getFD());m.prepare();}finally{in.close();}
      AudioDeviceInfo o=w&&link!=null?link.output():to;if(o!=null)try{MediaPlayer.class.getMethod("setPreferredDevice",AudioDeviceInfo.class).invoke(m,o);}catch(Exception e){}
      m.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer x){x.release();if(mp==x)mp=null;if(run==my&&now!=null)then.run();}});if(to!=null)noiseVolume();if(to!=null&&!ducked){ducked=true;am.requestAudioFocus(null,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);}m.start();
    }catch(Exception e){Store.log(this,"Alert sound failed: "+e.getClass().getSimpleName());if(mp!=null){mp.release();mp=null;}done();}
  }
  private boolean ducked;private int musicWas=-1;
  /** Louder in a noisy place, softer in a quiet one, from the noise the watch heard when you last talked. */
  private void noiseVolume(){if(musicWas>=0||!Store.p(this).getBoolean("noiseVol",true))return;int lv=Vad.loudness(System.currentTimeMillis());if(lv!=1&&lv!=3)return;
    try{int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC),v=am.getStreamVolume(AudioManager.STREAM_MUSIC),want=lv==3?Math.max(v,max*95/100):Math.min(v,max*45/100);if(want==v)return;musicWas=v;am.setStreamVolume(AudioManager.STREAM_MUSIC,want,0);Store.log(this,lv==3?"Noisy place, alert louder":"Quiet place, alert softer");}catch(RuntimeException e){}}
  private void noiseBack(){if(musicWas>=0){try{am.setStreamVolume(AudioManager.STREAM_MUSIC,musicWas,0);}catch(RuntimeException e){}musicWas=-1;}}
  private void stopSound(){noiseBack();if(ducked){ducked=false;am.abandonAudioFocus(null);}if(mp!=null){mp.release();mp=null;}if(link!=null){link.close();link=null;}}
  private void done(){final Item x=now;now=null;run++;stopSound();
    if(x!=null&&x.kind==CALL&&!ringText.isEmpty()&&++ringCount<5)h.postDelayed(new Runnable(){public void run(){if(!ringText.isEmpty())add(ringText,CALL);}},3500);
    h.postDelayed(retry,600);}
  private void cancel(boolean again){Item x=now;now=null;run++;stopSound();if(again&&x!=null){if(x.kind!=CALL&&x.kind!=TEST)q.add(0,x);h.postDelayed(retry,3000);}}

  // ---- project alarm: a minute of beeps that no tap, voice session or button stops. Only a real phone call stops it.
  static void siren(Context c,String t){if(me!=null)me.alarm(t);else go(c,new Intent(c,Hub.class).putExtra("siren",t));}
  static boolean sirenOn(){return me!=null&&me.sm!=null;}
  /** Find my watch: a loud beep on the watch speaker for 30 seconds. Calling it again stops it. */
  static void find(Context c){if(me!=null)me.findToggle();else go(c,new Intent(c,Hub.class).putExtra("find",true));}
  static boolean finding(){return me!=null&&me.fm!=null;}
  private MediaPlayer fm;private int findVol=-1;
  private final Runnable findEnd=new Runnable(){public void run(){findStop();}};
  private void findToggle(){if(fm!=null){findStop();return;}if(sm!=null)return;AudioDeviceInfo to=media();
    if(to==null){Store.log(this,"Find my watch: the watch is not connected");Toast.makeText(this,"Your watch is not connected to the phone",Toast.LENGTH_LONG).show();return;}
    cancel(true);try{File f=new File(getCacheDir(),"find.wav");if(!f.exists()){FileOutputStream o=new FileOutputStream(f);o.write(Cloud.beep());o.close();}
      MediaPlayer m=new MediaPlayer();m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
      FileInputStream in=new FileInputStream(f);try{m.setDataSource(in.getFD());m.prepare();}finally{in.close();}try{MediaPlayer.class.getMethod("setPreferredDevice",AudioDeviceInfo.class).invoke(m,to);}catch(Exception e){}
      int max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);findVol=am.getStreamVolume(AudioManager.STREAM_MUSIC);am.setStreamVolume(AudioManager.STREAM_MUSIC,max,0);
      m.setLooping(true);m.start();fm=m;wake.acquire(40000);Store.log(this,"Ringing the watch");h.postDelayed(findEnd,30000);
    }catch(Exception e){Store.log(this,"Find my watch failed: "+e.getClass().getSimpleName());findStop();}}
  private void findStop(){h.removeCallbacks(findEnd);boolean was=fm!=null;if(fm!=null){try{fm.stop();}catch(RuntimeException e){}fm.release();fm=null;}if(findVol>=0){try{am.setStreamVolume(AudioManager.STREAM_MUSIC,findVol,0);}catch(RuntimeException e){}findVol=-1;}if(was){Store.log(this,"Watch ringing stopped");h.postDelayed(retry,600);}}
  /** The watch's sound went away: if it is still gone after 90 seconds and you are not at home, the phone tells you. */
  private final Runnable away=new Runnable(){public void run(){watchGone();}};
  void watchGone(){SharedPreferences p=Store.p(this);if(!p.getBoolean("leftBehind",true)||watchNear(this)||Mind.atHome(this))return;long t=System.currentTimeMillis();if(t-p.getLong("awayAt",0)<30*60000L)return;
    p.edit().putLong("awayAt",t).apply();Store.log(this,"Watch disconnected away from home");try{((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).notify(56,build(this,"away","Your watch disconnected. Did you leave it behind?",HomeActivity.class,false));}catch(RuntimeException e){}}
  private Object devices;
  private void watchDevices(){try{devices=new AudioDeviceCallback(){public void onAudioDevicesRemoved(AudioDeviceInfo[] r){for(AudioDeviceInfo d:r)if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||d.getType()==Link.SCO){h.removeCallbacks(away);h.postDelayed(away,90000);return;}}};
    am.registerAudioDeviceCallback((AudioDeviceCallback)devices,h);}catch(Throwable e){devices=null;}}
  private MediaPlayer sm;private final List<String> sirenSay=new ArrayList<String>();private long sirenEnd;private int volWas=-1,volStream;
  private void alarm(String t){
    sirenSay.add(t);if(sm!=null)return;if(now!=null)cancel(true);wake.acquire(90000);
    try{File f=new File(getCacheDir(),"siren.wav");if(!f.exists()){FileOutputStream o=new FileOutputStream(f);o.write(Cloud.beep());o.close();}
      // On the watch speaker when it is there. Without the watch it beeps on the phone, because this alarm must be noticed.
      AudioDeviceInfo to=Store.p(this).getString("where","watch").equals("phone")?null:media();
      MediaPlayer m=new MediaPlayer();m.setAudioAttributes(new AudioAttributes.Builder().setUsage(to!=null?AudioAttributes.USAGE_MEDIA:AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
      FileInputStream in=new FileInputStream(f);try{m.setDataSource(in.getFD());m.prepare();}finally{in.close();}
      if(to!=null)try{MediaPlayer.class.getMethod("setPreferredDevice",AudioDeviceInfo.class).invoke(m,to);}catch(Exception e){}
      int st=to!=null?AudioManager.STREAM_MUSIC:AudioManager.STREAM_ALARM,max=am.getStreamMaxVolume(st),v=am.getStreamVolume(st);if(v<max*7/10){volWas=v;volStream=st;am.setStreamVolume(st,max*7/10,0);}
      m.setLooping(true);m.start();sm=m;sirenEnd=SystemClock.elapsedRealtime()+60000;Store.log(this,"Project alarm beeping on "+(to!=null?"watch speaker":"phone"));h.postDelayed(sirenTick,500);
    }catch(Exception e){Store.log(this,"Project alarm failed: "+e.getClass().getSimpleName());sirenDone();}
  }
  private final Runnable sirenTick=new Runnable(){public void run(){if(sm==null)return;int m=am.getMode();
    if(m==AudioManager.MODE_RINGTONE||m==AudioManager.MODE_IN_CALL||!ringText.isEmpty()){Store.log(Hub.this,"Project alarm stopped for a phone call");sirenDone();return;}
    if(SystemClock.elapsedRealtime()>=sirenEnd){Store.log(Hub.this,"Project alarm finished");sirenDone();return;}h.postDelayed(this,500);}};
  private void sirenDone(){h.removeCallbacks(sirenTick);if(sm!=null){try{sm.stop();}catch(RuntimeException e){}sm.release();sm=null;}
    if(volWas>=0){try{am.setStreamVolume(volStream,volWas,0);}catch(RuntimeException e){}volWas=-1;}
    for(String s:sirenSay)add(s,INFO);sirenSay.clear();h.postDelayed(retry,600);}

  // ---- ringing calls
  private void ring(String t){findStop();ringText=t;ringCount=0;if(now!=null)cancel(true);add(t,CALL);h.removeCallbacks(ringOver);h.postDelayed(ringOver,60000);}
  private final Runnable ringOver=new Runnable(){public void run(){ringEnd();}};
  private void ringEnd(){h.removeCallbacks(ringOver);ringText="";for(Iterator<Item> i=q.iterator();i.hasNext();)if(i.next().kind==CALL)i.remove();if(now!=null&&now.kind==CALL)cancel(false);restoreRing();h.postDelayed(retry,1000);}
  private void lowerRing(){if(!Store.p(this).getBoolean("softRing",true)||Store.p(this).contains("ringWas"))return;try{int v=am.getStreamVolume(AudioManager.STREAM_RING);if(v>1){Store.p(this).edit().putInt("ringWas",v).commit();am.setStreamVolume(AudioManager.STREAM_RING,1,0);}}catch(RuntimeException e){}}
  private void restoreRing(){int v=Store.p(this).getInt("ringWas",0);if(v>0){try{am.setStreamVolume(AudioManager.STREAM_RING,v,0);}catch(RuntimeException e){}Store.p(this).edit().remove("ringWas").commit();}}

  // ---- phone battery
  private final BroadcastReceiver power=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
    SharedPreferences p=Store.p(c);boolean ch=i.getIntExtra("plugged",0)!=0;int l=i.getIntExtra("level",100)*100/Math.max(1,i.getIntExtra("scale",100)),told=p.getInt("battTold",0);
    if((ch||l>25)&&told!=0)p.edit().putInt("battTold",0).apply();int say=Books.battery(l,ch,ch||l>25?0:told);
    if(say>0){p.edit().putInt("battTold",say).apply();if(p.getBoolean("say_battery",true)){note(c,"answers",60,Lines.battery(l,false),null);say(c,Lines.battery(l,Store.urdu(c)),INFO);}}
    int was=p.getInt("chgWas",-1);boolean full=p.getBoolean("fullTold",false);if(!ch||l<95)full=false;
    String e=Books.charge(l,ch,was,full,Calendar.getInstance().get(Calendar.HOUR_OF_DAY));if(ch&&l>=100)full=true;
    p.edit().putInt("chgWas",ch?1:0).putBoolean("fullTold",full).apply();
    if(e!=null&&p.getBoolean("say_charge",true)){boolean ur=Store.urdu(c);String t=e.equals("full")?Lines.charged(ur):Lines.unplugged(l,ur);Store.log(c,e.equals("full")?"Phone fully charged":"Charger came out at "+l+"%");say(c,t,INFO);}}};

  // ---- Ultron on the PC: ask every 15 seconds until the job is finished
  static void ultronStarted(Context c,String id){Store.p(c).edit().putString("pcJob",id).putLong("pcAt",System.currentTimeMillis()).commit();if(me!=null)me.pollPc();else go(c,new Intent(c,Hub.class));}
  private final Runnable pc=new Runnable(){public void run(){pollPc();}};
  private void pollPc(){
    h.removeCallbacks(pc);final SharedPreferences p=Store.p(this);final String id=p.getString("pcJob","");if(id.isEmpty())return;if(System.currentTimeMillis()-p.getLong("pcAt",0)>20*60000L){p.edit().remove("pcJob").apply();say(this,"TJ, I lost touch with Ultron.",INFO);return;}wake.acquire(150000);
    new Thread(){public void run(){JSONObject r=null;try{r=Pc.send(p.getString("pcHost",""),p.getString("pcKey",""),new JSONObject().put("do","status").put("id",id));}catch(Exception e){}final JSONObject o=r;
      h.post(new Runnable(){public void run(){if(me==null)return;if(o==null||o.optString("state").equals("working")){h.postDelayed(pc,15000);return;}
        p.edit().remove("pcJob").putString("pcResult",o.optString("text")).apply();boolean ok=o.optBoolean("ok"),u=Store.urdu(Hub.this);String t=o.optString("text").trim();Store.log(Hub.this,"Ultron finished: "+(ok?"done":"not completed"));
        note(Hub.this,"answers",61,"Ultron "+(ok?"finished. ":"did not finish. ")+t,HomeActivity.class);say(Hub.this,ok?u?"ٹی جے، الٹرون نے کام مکمل کر دیا ہے۔ تفصیل فون پر ہے۔":"TJ, Ultron finished the job. Details are on your phone.":u?"ٹی جے، الٹرون یہ کام پورا نہیں کر سکا۔ وجہ فون پر ہے۔":"TJ, Ultron couldn't finish that. The reason is on your phone.",INFO);}});}}.start();
  }

  // ---- temperature
  static void weather(final Context c){
    planWeather(c);final SharedPreferences p=Store.p(c);if(!p.getBoolean("hub",true)||!p.contains("lat"))return;Store.refreshLocation(c);
    final double lat=p.getFloat("lat",0),lon=p.getFloat("lon",0);final PowerManager.WakeLock w=((PowerManager)c.getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:weather");w.acquire(40000);
    new Thread(){public void run(){try{
      double[] k=Brain.sky(lat,lon);double t=k[0],last=p.contains("tempWas")?p.getFloat("tempWas",0):Double.NaN;int step=p.getInt("tempStep",3),hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
      SharedPreferences.Editor e=p.edit().putFloat("tempNow",(float)t).putLong("tempAt",System.currentTimeMillis());if(Lines.tempRemember(last,t,step,hour))e.putFloat("tempWas",(float)t);e.putFloat("rainNow",(float)k[1]).apply();
      if(Guard.on(c))try{int a=Brain.air(lat,lon);p.edit().putInt("aqi",a).putLong("aqiAt",System.currentTimeMillis()).apply();}catch(Exception x){}
      if(p.getBoolean("say_rain",true)&&Books.rain(k[1],hour,System.currentTimeMillis(),p.getLong("rainAt",0))){p.edit().putLong("rainAt",System.currentTimeMillis()).apply();note(c,"answers",59,Lines.rain(false),null);new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){say(c,Lines.rain(Store.urdu(c)),WEATHER);}});}
      if(p.getBoolean("temp",true)&&!Double.isNaN(last)&&Lines.tempSpeak(last,t,step,hour)){final String s=Lines.temp(last,t,Store.urdu(c));note(c,"answers",54,Lines.temp(last,t,false),null);new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){say(c,s,WEATHER);}});}
    }catch(Exception e){Store.log(c,"Temperature check failed: "+e.getClass().getSimpleName());}finally{if(w.isHeld())w.release();}}}.start();
  }
  static void planWeather(Context c){AlarmManager a=(AlarmManager)c.getSystemService(ALARM_SERVICE);PendingIntent i=PendingIntent.getBroadcast(c,4,new Intent(c,Wake.class).setAction("weather"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    if(Store.p(c).getBoolean("hub",true))a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+30*60000L,i);else a.cancel(i);}

  // ---- places
  private void watchPlaces(){
    if(locOn||checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0)return;
    try{for(String p:new String[]{LocationManager.NETWORK_PROVIDER,LocationManager.PASSIVE_PROVIDER})if(lm.getAllProviders().contains(p)){lm.requestLocationUpdates(p,p.equals(LocationManager.PASSIVE_PROVIDER)?60000:180000,0,this);locOn=true;}}catch(RuntimeException e){Store.log(this,"Location: "+e.getClass().getSimpleName());}
  }
  public void onLocationChanged(Location l){
    Store.location(this,l);if(!Store.p(this).getBoolean("places",true)||l.hasAccuracy()&&l.getAccuracy()>250)return;
    try{
      PlaceLogic g=new PlaceLogic(Store.p(this).getString("placeState","{}"));String was=g.s.optString("in","");int e=g.update(Store.places(this),l.getLatitude(),l.getLongitude(),l.hasAccuracy()?l.getAccuracy():100,System.currentTimeMillis());
      Store.p(this).edit().putString("placeState",g.s.toString()).apply();Guard.moved(this,g.s.optString("in",""));Mind.moved(this,was,g.s.optString("in",""),e==PlaceLogic.ARRIVED);
      if(e==PlaceLogic.ARRIVED&&Mind.welcomes(this,g.place)){}else if(e==PlaceLogic.ARRIVED){String n=g.place.optString("name"),t=g.place.optString("note");note(this,"answers",52,"You've reached "+n+". "+t,null);say(this,Lines.arrived(n,t,Store.urdu(this)),PLACE);}
      else if(e==PlaceLogic.NEW&&Store.p(this).getBoolean("askNew",true)){Store.p(this).edit().putLong("askAt",System.currentTimeMillis()).putFloat("askLat",(float)l.getLatitude()).putFloat("askLon",(float)l.getLongitude()).apply();
        note(this,"answers",53,"New place. Tap to give it a name.",HomeActivity.class);say(this,Lines.newPlace(Store.urdu(this)),PLACE);}
    }catch(JSONException e){}
  }
  public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}
}
