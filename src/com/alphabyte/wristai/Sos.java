package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.location.*;import android.os.*;import android.telephony.SmsManager;import java.util.*;
/** Texts your location to the people you chose. */
final class Sos {
  static List<String> numbers(Context c){List<String> o=new ArrayList<String>();for(String s:Store.p(c).getString("sos","").split("[,\\n]")){s=s.replaceAll("[^+\\d]","");if(s.length()>=7&&o.size()<3)o.add(s);}return o;}
  static String problem(Context c){if(numbers(c).isEmpty())return "Add your emergency numbers in Wrist AI settings first.";if(c.checkSelfPermission("android.permission.SEND_SMS")!=0)return "Allow SMS in the Wrist AI app first.";return null;}
  static void send(Context c,boolean test){send(c,test?"TEST only, I am fine. ":"EMERGENCY. I need help. ");}
  static void send(final Context c,final String first){
    final Handler h=new Handler(Looper.getMainLooper());final LocationManager m=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);final Location[] best={null};final boolean[] gone={false};
    final LocationListener l=new LocationListener(){public void onLocationChanged(Location x){if(best[0]==null||x.getAccuracy()<best[0].getAccuracy())best[0]=x;}public void onStatusChanged(String p,int s,Bundle b){}public void onProviderEnabled(String p){}public void onProviderDisabled(String p){}};
    final Runnable go=new Runnable(){public void run(){if(gone[0])return;gone[0]=true;try{m.removeUpdates(l);}catch(RuntimeException e){}
      SharedPreferences p=Store.p(c);String at;if(best[0]!=null)at="My location now: https://maps.google.com/?q="+best[0].getLatitude()+","+best[0].getLongitude();
      else if(p.contains("lat"))at="My last known location, "+(System.currentTimeMillis()-p.getLong("locAt",0))/60000+" min ago: https://maps.google.com/?q="+p.getFloat("lat",0)+","+p.getFloat("lon",0);else at="My location is not available.";
      text(c,first+at);}};
    try{for(String p:new String[]{LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER})if(m.isProviderEnabled(p))m.requestLocationUpdates(p,1000,0,l,Looper.getMainLooper());}catch(RuntimeException e){}
    h.postDelayed(new Runnable(){public void run(){if(best[0]!=null&&best[0].getAccuracy()<=60)go.run();else if(!gone[0])h.postDelayed(this,1000);}},2000);h.postDelayed(go,10000);
  }
  private static void text(final Context c,String msg){
    final List<String> ns=numbers(c);final int[] left={ns.size()},ok={0};final String act="com.alphabyte.wristai.SMS"+System.nanoTime();
    c.registerReceiver(new BroadcastReceiver(){public void onReceive(Context x,Intent i){if(getResultCode()==Activity.RESULT_OK)ok[0]++;if(--left[0]>0)return;c.unregisterReceiver(this);boolean u=Store.urdu(c);
      Store.log(c,"Emergency SMS sent to "+ok[0]+" of "+ns.size());String s=ok[0]==0?(u?"باس، ایس ایم ایس نہیں جا سکا۔ براہ راست کال کریں۔":"Boss, the text could not be sent. Please call directly."):u?"باس، "+ok[0]+" لوگوں کو آپ کی لوکیشن بھیج دی ہے۔":"Boss, your location went to "+ok[0]+(ok[0]==1?" person.":" people.");
      Hub.note(c,"answers",58,s,null);Hub.say(c,s,Hub.TEST);}},new IntentFilter(act));
    int k=0;for(String n:ns)try{SmsManager s=SmsManager.getDefault();s.sendTextMessage(n,null,msg,PendingIntent.getBroadcast(c,2000+k++,new Intent(act).setPackage(c.getPackageName()),PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_IMMUTABLE),null);}
      catch(RuntimeException e){Store.log(c,"SMS failed: "+e.getClass().getSimpleName());c.sendBroadcast(new Intent(act).setPackage(c.getPackageName()));}
  }
}
