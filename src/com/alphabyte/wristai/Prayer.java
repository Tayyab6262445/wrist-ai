package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.os.Build;import java.text.SimpleDateFormat;import java.util.*;
final class Prayer {
  static final int[] FIVE={0,2,3,4,5};
  static boolean hasPlace(Context c){return Store.p(c).contains("lat");}
  static long[] day(Context c,int plus){SharedPreferences p=Store.p(c);Calendar d=Calendar.getInstance();d.add(Calendar.DATE,plus);
    return PrayerCalc.day(d.get(Calendar.YEAR),d.get(Calendar.MONTH)+1,d.get(Calendar.DATE),p.getFloat("lat",0),p.getFloat("lon",0),p.getInt("method",0),p.getBoolean("hanafi",true));}
  static boolean on(Context c,int i){return Store.p(c).getBoolean("pray"+i,true);}
  static String clock(long t){return new SimpleDateFormat("h:mm a",Locale.ENGLISH).format(new Date(t));}
  /** {index, time} of the next prayer; when alertsOnly, skips the ones you switched off. */
  static long[] next(Context c,boolean alertsOnly){if(!hasPlace(c))return null;long n=System.currentTimeMillis()+1000;for(int d=0;d<2;d++){long[] t=day(c,d);for(int i:FIVE)if(t[i]>n&&(!alertsOnly||on(c,i)))return new long[]{i,t[i]};}return null;}
  static PendingIntent intent(Context c,int i,long t){return PendingIntent.getBroadcast(c,1,new Intent(c,Wake.class).setAction("prayer").putExtra("i",i).putExtra("t",t),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
  static void schedule(Context c){
    AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);long[] n=Store.p(c).getBoolean("azan",true)?next(c,true):null;
    if(n==null){a.cancel(intent(c,0,0));return;}PendingIntent p=intent(c,(int)n[0],n[1]);
    try{a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,n[1],p);}catch(SecurityException e){Store.log(c,"Exact alarms not allowed, azan may be late");a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,n[1],p);}
  }
  static String facts(Context c){if(!hasPlace(c))return "";long[] t=day(c,0);StringBuilder s=new StringBuilder("Today's prayer times here: ");for(int i:FIVE)s.append(Lines.PRAYER[i]).append(' ').append(clock(t[i])).append(", ");s.append("sunrise ").append(clock(t[1])).append(". ");return s.toString();}
}
