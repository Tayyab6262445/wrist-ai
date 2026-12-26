package sim;
import android.app.*;import android.content.*;import android.media.*;import android.os.*;import java.util.*;import java.util.concurrent.*;
public class World{
 public static double SPEED=8;static final long n0=System.nanoTime();public static long now(){return 1000000+(long)((System.nanoTime()-n0)/1e6*SPEED);}
 public static void vsleep(long ms){try{Thread.sleep(Math.max(0,(long)(ms/SPEED)),(int)((ms/SPEED%1)*999999));}catch(InterruptedException e){}}
 public static final List<String> log=Collections.synchronizedList(new ArrayList<String>());public static final List<String> bad=Collections.synchronizedList(new ArrayList<String>());public static boolean verbose=false;
 public static void ev(String s){log.add(s);if(verbose)System.out.println("   ["+(now()-1000000)/1000.0+"] "+s);}
 public static void err(String s,Throwable t){java.io.StringWriter w=new java.io.StringWriter();if(t!=null)t.printStackTrace(new java.io.PrintWriter(w));String x=w.toString();bad.add(s+" "+(x.length()>900?x.substring(0,900):x));System.out.println("!! "+s+" "+(x.length()>1500?x.substring(0,1500):x));}
 // permissions, state
 public static final Set<String> denied=Collections.synchronizedSet(new HashSet<String>());public static final Map<String,Object> prefs=new ConcurrentHashMap<String,Object>();public static final Map<String,String> secure=new HashMap<String,String>();
 public static volatile boolean watch=true,scoRefuse=false,micMute=false,online=true,ringing=false,a2dp=true,ttsUrdu=true,batteryOk=true,vrOk=true;public static volatile int mode=0,ringer=2,battery=64,ringVol=6,alarmVol=5,musicVol=7;
 public static volatile AudioDeviceInfo comm;public static final AudioDeviceInfo SCO=new AudioDeviceInfo(7,"NERV"),A2DP=new AudioDeviceInfo(8,"NERV"),MIC=new AudioDeviceInfo(15,"Pixel"),SPK=new AudioDeviceInfo(2,"Pixel");
 public static final Set<Object> scoUsers=Collections.newSetFromMap(new ConcurrentHashMap<Object,Boolean>());public static volatile boolean sco;public static volatile long scoAt,wantAt,noAt;public static volatile boolean vr,vrDead,callOk,callCold;public static volatile int ducks=0;public static volatile long vrAt,vrLife=24000,scoEnd=-99999;public static volatile int vrFail=0;
 static{Thread t=new Thread("sco"){public void run(){while(true){vsleep(20);long n=now();if(vr&&n-vrAt>=vrLife)vr=false;boolean w=comm!=null&&comm.getType()==7&&!scoUsers.isEmpty()&&watch&&!scoRefuse&&!ringing&&(vr&&!vrDead&&n-vrAt<vrLife||mode==3&&callOk||mode==1);if(w){noAt=0;if(wantAt==0)wantAt=n;if(!sco&&n-wantAt>900){sco=true;scoAt=n;ev("SCO open");}}else{wantAt=0;if(noAt==0)noAt=n;if(sco&&(n-noAt>250||!watch)){sco=false;scoEnd=n;ev("SCO closed");}}}}};t.setDaemon(true);t.start();}
 // user
 public static final ConcurrentLinkedQueue<String> turns=new ConcurrentLinkedQueue<String>();public static volatile long talkFrom=-1,talkTo=-1;public static volatile int beeps;public static volatile boolean gap;
 public static void beep(String where){beeps++;ev("BEEP "+where);String t=turns.poll();if(t!=null){gap=t.equals("pause");talkFrom=now()+450;talkTo=talkFrom+(gap?3900:1700);}}
 static final Random rnd=new Random(7);
 public static short sample(long ms,int k){double g=rnd.nextGaussian()*70;if(ms>=talkFrom&&ms<talkTo&&!(gap&&ms-talkFrom>1400&&ms-talkFrom<2450))g+=2600*Math.pow(Math.abs(Math.sin((ms-talkFrom)/140.0)),1.5)*Math.sin(2*Math.PI*180*k/16000.0);return (short)(g==0?1:g);}
 // sound out
 public static final Set<Object> playing=Collections.newSetFromMap(new ConcurrentHashMap<Object,Boolean>());
 public static String out(Object who,String text,int usage,AudioDeviceInfo dev){
  boolean fg=visible>0||fgs>0;String r=!fg?"MUTED":usage==2?(sco?"WATCH":"LOST"):usage==1&&dev!=null&&dev.getType()==8?(a2dp?"A2DP":"PHONE"):"PHONE";if(!playing.isEmpty()){bad.add("two sounds at once: "+text);ev("!!OVERLAP "+text+" while "+playing);}playing.add(who);if(usage==1&&sco&&dev!=null&&dev.getType()==8)r="LOST";ev((r.equals("A2DP")?"WATCH":r)+": "+text);return r;}
 public static volatile int visible=0,fgs=0;
 // system
 public static final Map<PendingIntent,Long> alarms=new ConcurrentHashMap<PendingIntent,Long>();public static final Map<Integer,Notification> notes=new ConcurrentHashMap<Integer,Notification>();
 public static final List<Intent> started=Collections.synchronizedList(new ArrayList<Intent>());public static final List<String> toasts=Collections.synchronizedList(new ArrayList<String>());public static final List<String[]> sms=Collections.synchronizedList(new ArrayList<String[]>());public static int smsResult=-1;
 public static final Map<String,String> contacts=new LinkedHashMap<String,String>();public static final List<Object[]> calendar=new ArrayList<Object[]>();public static final Map<BroadcastReceiver,IntentFilter> recv=new ConcurrentHashMap<BroadcastReceiver,IntentFilter>();
 public static AlertDialog.Builder dialog;public static final List<Activity> acts=Collections.synchronizedList(new ArrayList<Activity>());public static Service service;public static android.location.LocationListener loc,gps;public static android.location.Location lastLoc;public static boolean serviceBlocked=false;
 public static final Context app=new ContextWrapper(null);public static final Handler main=new Handler(Looper.getMainLooper());
 public static void ui(final Runnable r){if(Thread.currentThread()==Looper.T){r.run();return;}final CountDownLatch l=new CountDownLatch(1);main.post(new Runnable(){public void run(){try{r.run();}finally{l.countDown();}}});try{if(!l.await(20,TimeUnit.SECONDS))bad.add("main thread stuck (ANR)");}catch(InterruptedException e){}}
 public static boolean until(long ms,Callable<Boolean> c){long t=now();try{while(now()-t<ms){if(c.call())return true;Thread.sleep(2);}return c.call();}catch(Exception e){throw new RuntimeException(e);}}
 public static void send(final Intent i){main.post(new Runnable(){public void run(){dispatch(i,-1);}});}
 public static void dispatch(Intent i,int code){try{if(i.cls!=null){BroadcastReceiver b=(BroadcastReceiver)i.cls.newInstance();b.code=code;b.onReceive(app,i);return;}for(Map.Entry<BroadcastReceiver,IntentFilter> e:recv.entrySet())if(e.getValue().acts.contains(i.getAction())){e.getKey().code=code;e.getKey().onReceive(app,i);}}catch(Throwable t){err("receiver crashed",t);}}
 public static boolean fire(String action){PendingIntent p=null;for(PendingIntent q:alarms.keySet())if(q.i.getAction().equals(action))p=q;if(p==null)return false;alarms.remove(p);send(p.i);return true;}
 public static Long alarm(String action){for(Map.Entry<PendingIntent,Long> q:alarms.entrySet())if(q.getKey().i.getAction().equals(action))return q.getValue();return null;}
 public static Activity launch(final Class<?> k,final Intent i){final Activity[] r={null};ui(new Runnable(){public void run(){try{for(Activity a:new ArrayList<Activity>(acts))if(a.getClass()==k&&!a.fin){a.newIntent(i);r[0]=a;return;}Activity a=(Activity)k.newInstance();r[0]=a;acts.add(a);a.create(i,null);}catch(Throwable t){err("activity crashed",t);}}});return r[0];}
 public static void startSvc(final Intent i,final boolean fg){if(serviceBlocked)throw new IllegalStateException("background start not allowed");main.post(new Runnable(){public void run(){try{if(service==null){service=(Service)i.cls.newInstance();service.onCreate();}service.onStartCommand(i,0,1);if(fg&&fgs==0&&service!=null)bad.add("service did not go foreground");}catch(Throwable t){err("service crashed",t);}}});}
 public static void stopSvc(){main.post(new Runnable(){public void run(){if(service!=null){Service s=service;service=null;fgs=0;try{s.onDestroy();}catch(Throwable t){err("service destroy",t);}}}});}
}