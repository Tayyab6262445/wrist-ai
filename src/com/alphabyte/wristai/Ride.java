package com.alphabyte.wristai;
import java.util.*;
/** Ride and delivery apps: turns their notifications into one clear spoken line. Pure Java. */
final class Ride {
  /** Package or app name to the name spoken. */
  static String app(String pkg,String label){
    String p=(pkg==null?"":pkg).toLowerCase(Locale.ROOT),l=(label==null?"":label).toLowerCase(Locale.ROOT);
    if(p.startsWith("sinet.startup.indriver")||l.contains("indrive"))return "inDrive";
    if(p.startsWith("com.careem")||l.contains("careem"))return "Careem";
    if(p.equals("com.ubercab.eats")||l.contains("uber eats"))return "Uber Eats";
    if(p.startsWith("com.ubercab")||l.equals("uber"))return "Uber";
    if(p.startsWith("com.bykea")||l.contains("bykea"))return "Bykea";
    if(p.contains("yango")||l.contains("yango"))return "Yango";
    if(p.contains("foodpanda")||l.contains("foodpanda"))return "foodpanda";
    if(p.startsWith("com.daraz")||l.contains("daraz"))return "Daraz";
    return null;
  }
  static boolean food(String app){return app.equals("foodpanda")||app.equals("Uber Eats")||app.equals("Daraz");}
  private static boolean any(String t,String... w){for(String x:w)if(t.contains(x))return true;return false;}
  /** {event, spoken line}, or null when it is not worth telling (ads, receipts, ratings). event: arrived, coming or cancelled. */
  static String[] alert(String pkg,String label,String title,String text,boolean ur){
    String a=app(pkg,label);if(a==null)return null;String t=((title==null?"":title)+" "+(text==null?"":text)).toLowerCase(Locale.ROOT);
    if(any(t,"% off","promo","discount","offer","voucher","cashback"," deal","rate your","rating","receipt","invoice","free delivery"))return null;
    String ev=any(t,"cancelled","canceled")?"cancelled":any(t,"arrived","is here","is waiting","waiting for you","at your location","is outside","outside your","has reached","reached your","pahunch")?"arrived"
      :any(t,"on the way","on its way","is coming","accepted","driver found","captain found","heading to you","picked up","will arrive","min away","minutes away")?"coming":null;
    if(ev==null)return null;boolean f=food(a);String who=f?(ur?"رائیڈر":"rider"):(ur?"ڈرائیور":"driver"),d=text==null?"":text.trim();if(d.length()>110)d=d.substring(0,110).trim()+"…";
    String s;
    if(ur)s=ev.equals("arrived")?"ٹی جے، آپ کا "+a+" "+who+" پہنچ گیا ہے۔":ev.equals("coming")?"ٹی جے، "+a+": "+who+" آ رہا ہے۔":"ٹی جے، آپ کی "+a+" بکنگ منسوخ ہو گئی ہے۔";
    else s=ev.equals("arrived")?"TJ, your "+a+" "+who+" has arrived.":ev.equals("coming")?"TJ, "+a+": your "+(f?"order":"driver")+" is on the way.":"TJ, your "+a+" "+(f?"order":"ride")+" was cancelled.";
    if(!ev.equals("cancelled")&&!d.isEmpty())s+=" "+d;
    return new String[]{ev,s};
  }
}
