package com.alphabyte.wristai;
import android.content.*;import android.media.*;import android.os.*;import android.provider.Settings;import java.util.*;import org.json.*;
/** "Run diagnostics": checks everything Wrist AI depends on. Call it off the main thread. */
final class Diag {
  static String run(Context c){
    List<String> ok=new ArrayList<String>(),bad=new ArrayList<String>();SharedPreferences p=Store.p(c);
    int b=((BatteryManager)c.getSystemService(Context.BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);if(b<=20)bad.add("phone battery is only "+b+" percent");else ok.add("phone at "+b+" percent");
    try{long g=new StatFs(c.getFilesDir().getPath()).getAvailableBytes()/1000000000L;if(g<2)bad.add("phone storage is almost full");else ok.add(g+" gigabytes free");}catch(RuntimeException e){}
    if(!Store.ready(c))bad.add("the AI key is missing");
    else{long t=SystemClock.elapsedRealtime();try{new Brain(Store.base(c),Store.key(c),"",false).models();ok.add("AI link answering in "+(SystemClock.elapsedRealtime()-t)+" milliseconds");}catch(java.net.UnknownHostException e){bad.add("there is no internet");}catch(Exception e){bad.add(e.getMessage()!=null&&e.getMessage().contains("key was refused")?"the AI key was refused":"the AI service is not answering");}}
    boolean talk=false,media=false;for(AudioDeviceInfo d:((AudioManager)c.getSystemService(Context.AUDIO_SERVICE)).getDevices(AudioManager.GET_DEVICES_OUTPUTS)){talk|=d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO;media|=d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP;}
    if(talk&&media)ok.add("watch connected");else bad.add(talk?"the watch speaker for alerts is not connected":media?"the watch microphone is not connected":"the watch is not connected");
    String e=Settings.Secure.getString(c.getContentResolver(),"enabled_notification_listeners");if(e==null||!e.contains(c.getPackageName()+"/"))bad.add("notification access is off, so I can't announce messages");
    if(c.checkSelfPermission("android.permission.RECORD_AUDIO")!=0)bad.add("the microphone is not allowed");
    if(c.checkSelfPermission("android.permission.ACCESS_FINE_LOCATION")!=0)bad.add("location is not allowed");
    if(!((PowerManager)c.getSystemService(Context.POWER_SERVICE)).isIgnoringBatteryOptimizations(c.getPackageName()))bad.add("Android may put me to sleep in the background");
    if(p.getBoolean("hub",true)&&Hub.me==null)bad.add("spoken alerts are not running, open the app once");
    if(!p.getString("pcHost","").isEmpty())try{Pc.send(p.getString("pcHost",""),p.getString("pcKey",""),new JSONObject().put("do","ping"));ok.add("PC online");}catch(Exception x){bad.add("your PC is not reachable");}
    StringBuilder s=new StringBuilder("Diagnostics complete. ");if(bad.isEmpty())s.append("All systems normal. ");else s.append(bad.size()==1?"One problem: ":bad.size()+" problems: ").append(join(bad)).append(". ");
    if(!ok.isEmpty())s.append(bad.isEmpty()?"":"The rest is fine: ").append(join(ok)).append('.');String t=s.toString();Store.log(c,"Diagnostics: "+(bad.isEmpty()?"all normal":join(bad)));return t;
  }
  private static String join(List<String> l){StringBuilder s=new StringBuilder();for(int i=0;i<l.size();i++)s.append(i==0?"":", ").append(l.get(i));return s.toString();}
}
