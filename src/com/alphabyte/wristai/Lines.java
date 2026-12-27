package com.alphabyte.wristai;
import java.util.*;
/** Everything the app announces, in Urdu and English, and the rules for which notifications count. Pure Java. */
final class Lines {
  static final String[] PRAYER={"Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha"},PRAYER_UR={"فجر","طلوع","ظہر","عصر","مغرب","عشاء"};
  static String prayer(int i,boolean friday,boolean ur){return ur?"ٹی جے، "+(i==2&&friday?"جمعہ":PRAYER_UR[i])+" کا وقت ہو گیا ہے۔":"TJ, it's time for "+(i==2&&friday?"Jummah":PRAYER[i])+".";}
  static String call(String who,String app,boolean ur){
    boolean num=who.matches("[+\\d][\\d\\s()-]{4,}"),none=who.isEmpty()||who.equalsIgnoreCase("unknown")||who.equalsIgnoreCase("private number");
    String via=app.equals("WhatsApp")?ur?"واٹس ایپ ":"WhatsApp ":"";
    if(num||none)return ur?"ٹی جے، ایک انجان نمبر سے "+via+"کال آ رہی ہے۔":"TJ, an unknown number is calling"+(via.isEmpty()?"":" on WhatsApp")+".";
    return ur?"ٹی جے، "+who+" کی "+via+"کال آ رہی ہے۔":"TJ, "+who+" is calling"+(via.isEmpty()?"":" on WhatsApp")+".";
  }
  static String message(String who,String group,String app,String kind,String text,boolean ur){
    if(who.matches("[+\\d][\\d\\s()-]{4,}"))who=ur?"ایک نئے نمبر":"a new number";
    String a=ur?app.equals("WhatsApp")?"واٹس ایپ":app:app,s;
    if(kind.equals("mail"))s=ur?"ٹی جے، "+who+" کی ای میل آئی ہے۔":"TJ, you have an email from "+who+".";
    else if(!group.isEmpty())s=ur?"ٹی جے، "+a+" پر "+group+" گروپ میں "+who+" کا میسج آیا ہے۔":"TJ, "+who+" sent a message in "+group+" on "+a+".";
    else s=ur?"ٹی جے، "+who+" کا "+a+" پر میسج آیا ہے۔":"TJ, "+who+" sent you a message on "+a+".";
    return text.isEmpty()?s:s+" "+(text.length()>220?text.substring(0,220):text);
  }
  /** Speak only for a real change, and never at night: then the new value is just remembered. */
  static boolean tempSpeak(double last,double now,int step,int hour){return hour>=7&&hour<23&&Math.abs(now-last)>=step;}
  static boolean tempRemember(double last,double now,int step,int hour){return Double.isNaN(last)||hour<7||hour>=23||Math.abs(now-last)>=step;}
  static String temp(double last,double now,boolean ur){long a=Math.round(last),b=Math.round(now);boolean up=b>a;
    return ur?"ٹی جے، موسم بدل رہا ہے۔ درجہ حرارت "+n(a,true)+" سے "+(up?"بڑھ کر ":"گر کر ")+n(b,true)+" ڈگری ہو گیا ہے۔":"TJ, the weather is changing. It went "+(up?"up":"down")+" from "+n(a,false)+" to "+n(b,false)+" degrees.";}
  private static String n(long v,boolean ur){return v<0?(ur?"منفی ":"minus ")+(-v):""+v;}
  static String tasks(String names,boolean many,boolean ur){return ur?"ٹی جے، آج "+(many?"یہ کام باقی ہیں: ":"یہ کام باقی ہے: ")+names+"۔ ہو جائے تو گھڑی دبا کر بتا دیں۔":"TJ, still to do today: "+names+". Tap the watch and tell me when it's done.";}
  static String rain(boolean ur){return ur?"ٹی جے، اگلے دو گھنٹوں میں بارش کا امکان ہے۔":"TJ, rain is likely in the next two hours.";}
  static String charged(boolean ur){return ur?"ٹی جے، فون پوری طرح چارج ہو گیا ہے۔":"TJ, your phone is fully charged.";}
  static String unplugged(int l,boolean ur){return ur?"ٹی جے، فون "+l+" فیصد پر چارجر سے نکل گیا ہے۔":"TJ, the charger came out at "+l+" percent.";}
  static String battery(int l,boolean ur){return ur?"ٹی جے، فون کی بیٹری "+l+" فیصد رہ گئی ہے۔":"TJ, your phone battery is down to "+l+" percent.";}
  static String event(String t,int min,boolean ur){return ur?"ٹی جے، "+min+" منٹ بعد "+t+" ہے۔":"TJ, "+t+" starts in "+min+" minutes.";}
  /** sky from Brain.sky or null; events like "3:00 PM Client call". */
  static String briefing(int hour,double[] sky,List<String> events,String tasks,int late,boolean ur){
    StringBuilder s=new StringBuilder(ur?hour<12?"صبح بخیر ٹی جے۔ ":"السلام علیکم ٹی جے۔ ":hour<12?"Good morning TJ. ":"Hello TJ. ");
    if(sky!=null){s.append(ur?"ابھی "+n(Math.round(sky[0]),true)+" ڈگری ہے":"It's "+n(Math.round(sky[0]),false)+" degrees now");if(!Double.isNaN(sky[2]))s.append(ur?"، آج زیادہ سے زیادہ "+n(Math.round(sky[2]),true):", with a high of "+n(Math.round(sky[2]),false));s.append(ur?"۔ ":". ");if(sky[4]>=50)s.append(ur?"بارش کا امکان "+Math.round(sky[4])+" فیصد ہے۔ ":"There's a "+Math.round(sky[4])+" percent chance of rain. ");}
    if(events.isEmpty())s.append(ur?"آج کیلنڈر خالی ہے۔ ":"Your calendar is clear. ");else{s.append(ur?"کیلنڈر میں: ":"On your calendar: ");for(int i=0;i<Math.min(4,events.size());i++)s.append(i==0?"":", ").append(events.get(i));s.append(ur?"۔ ":". ");}
    s.append(tasks.isEmpty()?ur?"آج کوئی کام باقی نہیں۔":"No tasks for today.":ur?"آج کے کام: "+tasks+"۔":"Tasks for today: "+tasks+".");
    if(late>0)s.append(ur?" پچھلے دنوں کے "+late+" کام بھی رہتے ہیں۔":" "+late+" older "+(late==1?"task is":"tasks are")+" still open.");return s.toString();
  }
  static String arrived(String name,String note,boolean ur){return (ur?"ٹی جے، آپ "+name+" پہنچ گئے ہیں۔":"TJ, you've reached "+name+".")+(note.isEmpty()?"":" "+note);}
  static String newPlace(boolean ur){return ur?"ٹی جے، یہ نئی جگہ ہے۔ اس کا نام کیا ہے؟ گھڑی کا وائس بٹن دبا کر مجھے بتائیں۔":"TJ, this is a new place. What is it called? Tap the voice icon on your watch and tell me.";}
  /** calls, whatsapp, sms, mail, chat, or "" for notifications we never announce. */
  static String kind(String pkg,String category){
    if("call".equals(category))return "calls";
    if(pkg.startsWith("com.whatsapp"))return "whatsapp";
    if(pkg.equals("com.google.android.apps.messaging")||pkg.equals("com.samsung.android.messaging")||pkg.equals("com.android.mms"))return "sms";
    if(pkg.equals("com.google.android.gm")||pkg.equals("com.microsoft.office.outlook")||"email".equals(category))return "mail";
    return "msg".equals(category)?"chat":"";
  }
  static String clean(String s){return s==null?"":s.replaceAll("\\s*\\(\\d+ (new )?messages?\\)","").replaceAll("[\\p{So}\\p{Cs}\\u200B-\\u200F\\u202A-\\u202E\\uFE0F]","").replaceAll("\\s+"," ").trim();}
}
