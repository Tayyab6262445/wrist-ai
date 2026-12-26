package com.alphabyte.wristai;
import java.util.*;import org.json.*;
/** What Guardian knows and says about your body. Pure Java, no Android, so every rule can be tested. */
final class Body {
  static final long MIN=60000L,DAY=86400000L;

  /** One reading of the phone's health store. Times are in milliseconds. */
  static final class Snap{
    long at,today=-1,yesterday=-1;String problem="";final TreeSet<String> from=new TreeSet<String>();
    /** {time, bpm}, {start, end}, {start, end, steps}, {time, percent*10}, all oldest first. */
    final List<long[]> heart=new ArrayList<long[]>(),sleep=new ArrayList<long[]>(),steps=new ArrayList<long[]>(),oxygen=new ArrayList<long[]>();
    void sort(){Comparator<long[]> c=new Comparator<long[]>(){public int compare(long[] a,long[] b){return Long.compare(a[0],b[0]);}};Collections.sort(heart,c);Collections.sort(sleep,c);Collections.sort(steps,c);Collections.sort(oxygen,c);}
  }

  // ---- noticing a walk from the phone's step counter
  static final class Walk{long start,last;int steps;private long base;double gps;int riding;
    int minutes(){return (int)Math.max(1,Math.round((last-start)/60000.0));}
    /** GPS when it agrees with the steps, otherwise steps times stride. */
    double metres(double stride){double e=steps*stride;return gps>e*.7&&gps<e*1.35?gps:e;}}
  static final class Detector{
    static final int NONE=0,STARTED=1;private final ArrayDeque<long[]> q=new ArrayDeque<long[]>();Walk walk;long lastMove;
    private long back(long t,long ms){long v=-1;for(long[] x:q){if(v<0||x[0]<=t-ms)v=x[1];else break;}return v;}
    int feed(long t,long total){
      if(!q.isEmpty()&&(total<q.peekLast()[1]||t<q.peekLast()[0]-5000)){q.clear();if(walk!=null){walk.base=total-walk.steps;}}
      q.addLast(new long[]{t,total});while(q.size()>1&&q.peekFirst()[0]<t-5*MIN)q.removeFirst();while(q.size()>1500)q.removeFirst();
      if(total-q.peekFirst()[1]>=30)lastMove=t;long minute=total-back(t,MIN);
      if(walk!=null){walk.steps=(int)(total-walk.base);if(minute>=20)walk.last=t;return NONE;}
      // The walk begins at the first moment that was followed by a real minute of walking, not at the fidgeting before it.
      long[] a=null;for(long[] x:q)if(x[0]>=t-4*MIN-5000){long m=-1;for(long[] y:q)if(y[0]>=x[0]+55000){m=y[1]-x[1];break;}if(m>=40){a=x;break;}}if(a==null)return NONE;long d=t-a[0],n=total-a[1];
      if(d>=3*MIN-10000&&n>=d/1000&&minute>=40){walk=new Walk();walk.start=a[0];walk.base=a[1];walk.steps=(int)n;walk.last=t;return STARTED;}
      return NONE;
    }
    /** The finished walk once you have stood still for four minutes, else null. */
    Walk tick(long t){if(walk==null||t-walk.last<4*MIN)return null;Walk w=walk;walk=null;q.clear();return w;}
  }
  /** Learns your stride from a walk where GPS was good. */
  static double stride(double old,double gps,int steps){if(gps<800||steps<600)return old;double s=gps/steps;return s<.45||s>1.1?old:old*.7+s*.3;}

  // ---- reading the numbers
  static boolean moving(long t,Snap s,List<long[]> walks){
    for(long[] x:s.steps)if(t>=x[0]-3*MIN&&t<=x[1]+5*MIN&&x[2]>=20&&x[2]*60000.0/Math.max(MIN,x[1]-x[0])>=20)return true;
    for(long[] w:walks)if(t>=w[0]-3*MIN&&t<=w[1]+5*MIN)return true;return false;}
  static boolean asleep(long t,Snap s){for(long[] x:s.sleep)if(t>=x[0]&&t<=x[1])return true;return false;}
  /** {average bpm, minutes} when your heart has stayed at or over the limit for 8 minutes at rest, else null. */
  static long[] high(Snap s,List<long[]> walks,int limit,long now,long lastMove){
    int i=s.heart.size()-1;if(i<0||now-s.heart.get(i)[0]>30*MIN)return null;long end=s.heart.get(i)[0],start=end,sum=0;int n=0;
    for(;i>=0;i--){long[] x=s.heart.get(i);if(x[1]<limit||start-x[0]>12*MIN||end-x[0]>60*MIN)break;start=x[0];sum+=x[1];n++;}
    if(n<3||end-start<8*MIN)return null;if(lastMove>=start-10*MIN)return null;
    for(long t=start-5*MIN;t<=end;t+=MIN)if(moving(t,s,walks))return null;
    return new long[]{Math.round(sum/(double)n),(end-start)/MIN};
  }
  /** Heart rate at rest: the calmest tenth of the readings while you were not moving. 0 when there are too few. */
  static int resting(Snap s,List<long[]> walks,long from,long to){List<Long> v=new ArrayList<Long>();for(long[] x:s.heart)if(x[0]>=from&&x[0]<to&&!moving(x[0],s,walks))v.add(x[1]);if(v.size()<12)return 0;Collections.sort(v);return (int)(long)v.get(v.size()/10);}
  static int sleepMinutes(Snap s,long from,long to){long end=0,sum=0;for(long[] x:s.sleep){if(x[1]<=from||x[0]>=to)continue;long a=Math.max(Math.max(x[0],from),end),b=Math.min(x[1],to);if(b>a){sum+=b-a;end=b;}}return (int)(sum/MIN);}
  static int oxygen(Snap s,long from,long to){double a=0;int n=0;for(long[] x:s.oxygen)if(x[0]>=from&&x[0]<to){a+=x[1];n++;}return n==0?0:(int)Math.round(a/n/10);}
  static long[] last(List<long[]> l){return l.isEmpty()?null:l.get(l.size()-1);}
  static String at(JSONArray log,long t){String id="";for(int i=0;i<log.length();i++){JSONArray x=log.optJSONArray(i);if(x==null||x.optLong(0)>t)break;id=x.optString(1);}return id;}
  /** Average heart rate at each saved place, awake and not walking. {place id, bpm, readings}, highest first. */
  static List<Object[]> byPlace(Snap s,List<long[]> walks,JSONArray log){
    Map<String,double[]> m=new HashMap<String,double[]>();for(long[] x:s.heart){String id=at(log,x[0]);if(id.isEmpty()||asleep(x[0],s)||moving(x[0],s,walks))continue;Calendar c=Calendar.getInstance();c.setTimeInMillis(x[0]);if(c.get(Calendar.HOUR_OF_DAY)<7)continue;
      double[] a=m.get(id);if(a==null)m.put(id,a=new double[2]);a[0]+=x[1];a[1]++;}
    List<Object[]> o=new ArrayList<Object[]>();for(Map.Entry<String,double[]> e:m.entrySet())if(e.getValue()[1]>=20)o.add(new Object[]{e.getKey(),(int)Math.round(e.getValue()[0]/e.getValue()[1]),(int)e.getValue()[1]});
    Collections.sort(o,new Comparator<Object[]>(){public int compare(Object[] a,Object[] b){return (Integer)b[1]-(Integer)a[1];}});return o;
  }

  // ---- when to speak
  /** True when you have not walked for the chosen time, in the daytime, and were not told within that time. */
  static boolean sitting(long now,long lastMove,long told,int minutes,int hour,long dawn){return hour>=9&&hour<22&&lastMove>=dawn&&now-lastMove>=minutes*MIN&&now-told>=minutes*MIN;}
  /** Minutes to suggest, or 0 when now is not a good time for a walk. aqi is -1 when unknown. */
  static int smartWalk(int hour,int steps,int goal,double temp,double rain,int aqi,boolean walkedLately){
    if(hour<16||hour>=20||steps<0||steps>=goal*.75||walkedLately||Double.isNaN(temp)||temp<10||temp>33||rain>=30||aqi>100)return 0;
    return (int)Math.max(10,Math.min(40,Math.round((goal-steps)/100.0/5)*5));}

  // ---- what to say
  static String dist(double m,boolean ur){if(m<950)return Math.round(m/50)*50+(ur?" میٹر":" metres");String k=String.format(Locale.US,"%.1f",m/1000);if(k.endsWith(".0"))k=k.substring(0,k.length()-2);return k+(ur?" کلومیٹر":k.equals("1")?" kilometre":" kilometres");}
  static String hours(int min,boolean ur){int h=min/60,m=min%60;return ur?(h>0?h+" گھنٹے":"")+(h>0&&m>0?" ":"")+(m>0||h==0?m+" منٹ":""):(h>0?h+(h==1?" hour":" hours"):"")+(h>0&&m>0?" ":"")+(m>0||h==0?m+(m==1?" minute":" minutes"):"");}
  static String started(double temp,int aqi,boolean ur){String s=ur?"ٹی جے، آپ واک کر رہے ہیں۔ میں فاصلہ گن رہا ہوں۔":"I see you're walking, TJ. I'm counting.";String a=air(aqi,ur);if(!a.isEmpty())s+=" "+a;else if(temp>=36)s+=ur?" باہر بہت گرمی ہے، پانی پیتے رہیں۔":" It's very hot out, so keep drinking water.";return s;}
  static String air(int aqi,boolean ur){if(aqi<=150)return "";return aqi>200?ur?"ہوا بہت خراب ہے، بہتر ہے اندر واک کریں۔":"The air is very bad right now. Walking indoors is better.":ur?"ہوا صاف نہیں ہے، ماسک پہن لیں یا واک چھوٹی رکھیں۔":"The air is unhealthy right now. Wear a mask or keep it short.";}
  static String airName(int a){return a<=50?"good":a<=100?"moderate":a<=150?"unhealthy for sensitive people":a<=200?"unhealthy":a<=300?"very unhealthy":"hazardous";}
  private static String airUr(int a){return a<=50?"اچھی":a<=100?"درمیانی":a<=150?"حساس لوگوں کے لیے خراب":a<=200?"خراب":a<=300?"بہت خراب":"خطرناک";}
  static String airNow(int a,boolean ur){return ur?"ٹی جے، ہوا اس وقت "+airUr(a)+" ہے، انڈیکس "+a+" ہے۔":"The air here is "+airName(a)+", TJ. The index is "+a+".";}
  /** pace and best are minutes per kilometre; before is 0 when there is nothing to compare with. */
  static String kilometre(int km,int minutes,double pace,double before,boolean ur){String s=ur?km+" کلومیٹر ہو گئے ٹی جے، "+hours(minutes,true)+" میں۔":km+(km==1?" kilometre":" kilometres")+" done, TJ, in "+hours(minutes,false)+".";
    if(before>0&&pace<before*.96)s+=ur?" پچھلی واک سے تیز ہیں۔":" You're faster than last time.";else if(before>0&&pace>before*1.08)s+=ur?" پچھلی واک سے ذرا آہستہ ہیں۔":" A bit slower than last time.";return s;}
  static String finished(double m,int minutes,double before,int today,boolean ur){String s=ur?"واک مکمل ٹی جے۔ "+dist(m,true)+"، "+hours(minutes,true)+" میں۔":"Walk done, TJ. "+dist(m,false)+" in "+hours(minutes,false)+".";
    if(before>0&&m>before+100)s+=ur?" پچھلی بار سے "+dist(m-before,true)+" زیادہ!":" That's "+dist(m-before,false)+" more than last time.";if(today>0)s+=ur?" آج کے کل قدم "+today+"۔":" You're at "+today+" steps today.";return s;}
  static String goal(int g,boolean ur){return ur?"واہ ٹی جے! آج کے "+g+" قدم پورے ہو گئے۔":"That's "+g+" steps, TJ. Today's goal is done.";}
  static String sit(int minutes,String place,boolean ur){return ur?"ٹی جے، "+hours(minutes,true)+" سے آپ چلے نہیں۔ پانچ منٹ چہل قدمی کر لیں۔":"TJ, I haven't seen you walk for "+hours(minutes,false)+(place.isEmpty()?"":" at "+place)+". Take five minutes to stretch your legs.";}
  static String suggest(int minutes,int steps,double temp,int aqi,boolean ur){long t=Math.round(temp);return ur?"ٹی جے، ابھی "+t+" ڈگری ہے"+(aqi>=0?" اور ہوا ٹھیک ہے":"")+"۔ آپ کے "+steps+" قدم ہوئے ہیں۔ "+minutes+" منٹ کی واک کر لیں؟":"TJ, it's "+t+" degrees"+(aqi>=0?" and the air is fine":"")+". You're at "+steps+" steps. How about a "+minutes+" minute walk?";}
  static String heartHigh(long[] h,boolean ur){return ur?"ٹی جے، گھڑی کے مطابق آپ کی دھڑکن "+h[1]+" منٹ سے تقریباً "+h[0]+" ہے اور آپ چل نہیں رہے۔ تھوڑی دیر بیٹھ کر آرام کریں۔ طبیعت خراب لگے تو کسی کو بتائیں۔":"TJ, your watch shows your heart rate around "+h[0]+" for "+h[1]+" minutes, and you're not walking. Sit down and rest a little. If you feel unwell, tell someone.";}
  static String okay(boolean again,boolean ur){return again?ur?"ٹی جے، آپ ٹھیک ہیں؟ جواب نہ ملا تو تین منٹ میں آپ کے لوگوں کو میسج کر دوں گا۔ گھڑی دبا دیں۔":"TJ, are you okay? Tap the watch now, or I'll text your emergency contacts in three minutes.":ur?"کیا آپ ٹھیک ہیں ٹی جے؟ ٹھیک ہیں تو گھڑی کا وائس بٹن دبا دیں۔ چھ منٹ میں جواب نہ ملا تو آپ کے لوگوں کو میسج کر دوں گا۔":"Are you okay, TJ? If you're fine, tap the voice icon on your watch. If I don't hear from you in six minutes, I'll text your emergency contacts.";}
  static String morning(int sleep,int rest,int usual,int steps,int ox,boolean ur){
    StringBuilder s=new StringBuilder();if(sleep>=60){s.append(ur?" رات کو آپ "+hours(sleep,true)+" سوئے":" You slept "+hours(sleep,false));s.append(sleep<360?ur?"، تھوڑا کم ہے۔":", which is a bit short.":ur?"۔":".");}
    if(rest>0){s.append(ur?" آرام کی دھڑکن "+rest+" ہے":" Your resting heart rate is "+rest);s.append(usual>0&&rest>=usual+7?ur?"، معمول سے زیادہ ہے، آج ذرا آرام سے۔":", higher than your usual "+usual+", so take it easy today.":ur?"۔":usual>0&&Math.abs(rest-usual)<7?", normal for you.":".");}
    if(steps>0)s.append(ur?" کل آپ "+steps+" قدم چلے۔":" You walked "+steps+" steps yesterday.");if(ox>0)s.append(ur?" آکسیجن کی اوسط "+ox+" فیصد رہی۔":" Your oxygen averaged "+ox+" percent.");return s.toString();}
  static String places(String a,int x,String b,int y,boolean ur){return ur?a+" میں آپ کی دھڑکن اوسطاً "+x+" رہتی ہے اور "+b+" میں "+y+"۔":"Your heart rate averages "+x+" at "+a+" and "+y+" at "+b+".";}
}
