package com.alphabyte.wristai;
import android.content.*;
/** Prayer alarms, and putting them back after a restart, an update or a clock change. */
public class Wake extends BroadcastReceiver {
  public void onReceive(Context c,Intent i){
    String a=String.valueOf(i.getAction());
    if(a.equals("weather")){Hub.weather(c);Day.plan(c);return;}
    if(a.equals("cloud")){Cloud.check(c,null);return;}
    if(a.equals("body")){if(Guard.me==null)Hub.start(c);Guard.check(c);return;}
    if(a.equals("safety")){Guard.safetyDue(c);return;}
    if(a.equals("okay")){Guard.alive(c);return;}
    if(a.equals("tasks")){Day.tasksDue(c);return;}
    if(a.equals("event")){Day.eventDue(c);return;}
    if(a.equals("brief")){Day.briefNow(c);return;}
    if(a.equals("recap")){Day.plan(c);Mind.nightAsk(c);return;}
    if(a.equals("week")){Day.plan(c);Mind.weekNow(c);return;}
    if(a.equals("taskdone")){Day.doneFromNote(c,i.getIntExtra("id",0));return;}
    if(a.equals("prayer")){
      int n=i.getIntExtra("i",0);long late=System.currentTimeMillis()-i.getLongExtra("t",0);Prayer.schedule(c);
      if(late<10*60000L&&Store.p(c).getBoolean("azan",true)){boolean fri=java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)==java.util.Calendar.FRIDAY;
        Hub.note(c,"azan",50,Lines.prayer(n,fri,false),null);Hub.say(c,Lines.prayer(n,fri,Store.urdu(c)),Hub.AZAN);Store.log(c,"Prayer alert "+Lines.PRAYER[n]);}
      return;
    }
    Prayer.schedule(c);Day.plan(c);Hub.planWeather(c);Guard.plan(c);Cloud.plan(c);
    if(a.equals(Intent.ACTION_BOOT_COMPLETED)){if(Store.p(c).getBoolean("hub",true))Hub.note(c,"answers",51,"Phone restarted. Tap here once so I can speak calls and messages again.",HomeActivity.class);}
    else if(a.equals(Intent.ACTION_MY_PACKAGE_REPLACED))Hub.start(c);
  }
}
