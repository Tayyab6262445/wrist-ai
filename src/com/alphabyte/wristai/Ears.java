package com.alphabyte.wristai;
import android.app.Notification;import android.content.pm.PackageManager;import android.os.*;import android.service.notification.*;import java.util.*;
/** Hears about calls and messages through Android's notification access. Nothing is stored or sent anywhere. */
public class Ears extends NotificationListenerService {
  private final Map<String,Long> last=new HashMap<String,Long>();private String ringing="";
  /** Chats that can be answered through the notification's own Reply button. Kept in memory only. */
  private static final class Chat{String name,app;Notification.Action act;}
  private static final LinkedHashMap<String,Chat> chats=new LinkedHashMap<String,Chat>();
  static synchronized List<String> people(){List<String> o=new ArrayList<String>();for(Chat c:chats.values())o.add(0,c.name+" ("+c.app+")");return o.size()>15?o.subList(0,15):o;}
  private static synchronized void keep(String name,String app,Notification n){
    if(n.actions==null||name.isEmpty())return;for(Notification.Action a:n.actions)if(a!=null&&a.getRemoteInputs()!=null&&a.actionIntent!=null)for(android.app.RemoteInput r:a.getRemoteInputs())if(r.getAllowFreeFormInput()){Chat c=new Chat();c.name=name;c.app=app;c.act=a;chats.remove(app+name);chats.put(app+name,c);if(chats.size()>40)chats.remove(chats.keySet().iterator().next());return;}}
  private static String plain(String s){return s.toLowerCase(Locale.ROOT).replaceAll("\\(.*?\\)","").replaceAll("[^\\p{L}\\p{N}]","");}
  private static synchronized Chat find(String who){String q=plain(who);if(q.isEmpty())return null;Chat part=null;int parts=0;for(Chat c:chats.values()){String n=plain(c.name);if(n.equals(q))return c;if(n.startsWith(q)||q.startsWith(n)&&n.length()>2){part=c;parts++;}}return parts==1?part:null;}
  static String match(String who){Chat c=find(who);return c==null?null:c.name+" ("+c.app+")";}
  static boolean reply(android.content.Context x,String who,String text){
    Chat c=find(who);if(c==null)return false;try{android.content.Intent i=new android.content.Intent();Bundle b=new Bundle();for(android.app.RemoteInput r:c.act.getRemoteInputs())b.putCharSequence(r.getResultKey(),text);android.app.RemoteInput.addResultsToIntent(c.act.getRemoteInputs(),i,b);c.act.actionIntent.send(x,0,i);return true;}
    catch(Exception e){Store.log(x,"Reply failed: "+e.getClass().getSimpleName());synchronized(Ears.class){chats.values().remove(c);}return false;}}
  @Override public void onListenerConnected(){Store.log(this,"Notification access is on");Hub.start(this);}
  @Override public void onNotificationPosted(StatusBarNotification s){try{look(s);}catch(RuntimeException e){Store.log(this,"Notification skipped: "+e.getClass().getSimpleName());}}
  @Override public void onNotificationRemoved(StatusBarNotification s){if(s!=null&&s.getKey().equals(ringing)){ringing="";Hub.callOver();}}
  private static String str(Bundle b,String k){CharSequence c=b.getCharSequence(k);return c==null?"":c.toString();}
  private void look(StatusBarNotification s){
    String pkg=s.getPackageName();Notification n=s.getNotification();if(n==null||n.extras==null||pkg.equals(getPackageName()))return;
    if(Ride.app(pkg,null)!=null||Lines.kind(pkg,n.category).isEmpty()){String[] r=Ride.alert(pkg,Ride.app(pkg,null)!=null?null:app(pkg),Lines.clean(str(n.extras,"android.title")),Lines.clean(str(n.extras,"android.text")),Store.urdu(this));
      if(r!=null){if(!Store.p(this).getBoolean("say_ride",true))return;String k="ride|"+pkg+"|"+r[0];Long b=last.get(k);long t=System.currentTimeMillis();if(b!=null&&t-b<10*60000L)return;last.put(k,t);Store.log(this,"Ride alert: "+r[0]);Hub.say(this,r[1],Hub.RIDE);return;}
      if(Ride.app(pkg,null)!=null)return;}
    String kind=Lines.kind(pkg,n.category);if(kind.isEmpty())return;Bundle x=n.extras;String app=app(pkg);boolean ur=Store.urdu(this);
    if(kind.equals("calls")){
      int type=x.getInt("android.callType",0);boolean in=type==1||type==0&&n.fullScreenIntent!=null;
      if(!in){if(s.getKey().equals(ringing)){ringing="";Hub.callOver();}return;}
      VoiceActivity.stopForCall();
      if(s.getKey().equals(ringing)||!Store.says(this,"calls"))return;ringing=s.getKey();
      Hub.call(this,Lines.call(Lines.clean(str(x,"android.title")),pkg.startsWith("com.whatsapp")?"WhatsApp":app,ur));Store.log(this,"Incoming call seen");return;
    }
    if((n.flags&(Notification.FLAG_GROUP_SUMMARY|Notification.FLAG_ONGOING_EVENT|Notification.FLAG_FOREGROUND_SERVICE))!=0)return;
    if(System.currentTimeMillis()-s.getPostTime()>60000)return;
    String who=str(x,"android.title"),group="",text=str(x,"android.text");long at=0;
    Parcelable[] ms=x.getParcelableArray("android.messages");
    if(ms!=null&&ms.length>0&&ms[ms.length-1] instanceof Bundle){Bundle m=(Bundle)ms[ms.length-1];String from=str(m,"sender");if(from.isEmpty()&&m.get("sender_person")==null)return;   // your own reply
      String conv=str(x,"android.conversationTitle");boolean g=x.getBoolean("android.isGroupConversation",!conv.isEmpty());at=m.getLong("time");if(System.currentTimeMillis()-at>5*60000L)return;if(!from.isEmpty())who=from;if(g)group=conv.isEmpty()?str(x,"android.title"):conv;if(!str(m,"text").isEmpty())text=str(m,"text");}
    Cloud.heard(this,who,text);
    who=Lines.clean(who);group=Lines.clean(group);if(!group.isEmpty()&&group.endsWith(": "+who))group=group.substring(0,group.length()-who.length()-2);
    if(who.isEmpty()||who.equalsIgnoreCase(app))return;
    if(!kind.equals("mail"))keep(group.isEmpty()?who:group,app,n);if(!Store.says(this,kind))return;
    String k=pkg+"|"+(group.isEmpty()?who:group);Long before=last.get(k);long now=System.currentTimeMillis();if(before!=null&&now-before<20000)return;last.put(k,now);if(last.size()>200)last.clear();
    Hub.say(this,Lines.message(who,group,app,kind,Store.p(this).getBoolean("readText",false)?Lines.clean(text):"",ur),Hub.MESSAGE);
  }
  private String app(String p){if(p.startsWith("com.whatsapp"))return "WhatsApp";if(p.equals("com.google.android.apps.messaging"))return "SMS";try{PackageManager m=getPackageManager();return m.getApplicationLabel(m.getApplicationInfo(p,0)).toString();}catch(PackageManager.NameNotFoundException e){return "app";}}
}
