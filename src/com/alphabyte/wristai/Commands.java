package com.alphabyte.wristai;
import java.util.regex.*;
/** On-phone commands that need no internet. Pure Java, so it can be tested off-device. */
final class Commands {
  static final int NONE=0,STOP=1,TIME=2,DATE=3,BATTERY=4,TORCH_ON=5,TORCH_OFF=6,FIND=7,TIMER=8;
  static final class Result{final int type,seconds;Result(int t,int s){type=t;seconds=s;}}
  private static boolean has(String s,String re){return Pattern.compile(re).matcher(s).find();}
  static Result parse(String in){
    String s=in.toLowerCase(java.util.Locale.ROOT).replaceAll("[.,!?\u061F\u06D4]"," ").replaceAll("\\s+"," ").trim();
    if(s.matches("(ok |okay )?(stop|bye|goodbye|good bye|exit|cancel|never mind|that's all|bas|khuda hafiz|allah hafiz|بس|خدا حافظ|اللہ حافظ|بند کرو)( thanks| thank you)?"))return r(STOP);
    if(has(s,"^(please )?(find|ring|where is|where's|locate) my (phone|mobile)( please)?$|(فون|موبائل) (ڈھونڈو|ڈھونڈیں|کہاں ہے)"))return r(FIND);
    if(has(s,"(flashlight|torch|flash light|ٹارچ|لائٹ)")){
      if(has(s,"\\b(off|band)\\b|بند"))return r(TORCH_OFF);
      if(has(s,"\\b(on|jalao)\\b|آن|جلاؤ|جلا"))return r(TORCH_ON);
    }
    Matcher m=Pattern.compile("^(?:please )?(?:set |start )?(?:a |an |the )?(?:timer (?:for |of )?)?(\\d+|one|two|three|four|five|ten|fifteen|twenty|thirty|an|a|half an)[ -](second|minute|hour)s?( timer)?( please)?$").matcher(s);
    if(s.contains("timer")&&m.find()){
      int n=num(m.group(1));int sec=m.group(1).equals("half an")?1800:n*(m.group(2).equals("second")?1:m.group(2).equals("minute")?60:3600);
      if(sec>0&&sec<=86400)return new Result(TIMER,sec);
    }
    m=Pattern.compile("(\\d+) (سیکنڈ|منٹ|گھنٹے|گھنٹہ).*ٹائمر").matcher(s);
    if(m.find()){int n=num(m.group(1));int sec=n*(m.group(2).equals("سیکنڈ")?1:m.group(2).equals("منٹ")?60:3600);if(sec>0&&sec<=86400)return new Result(TIMER,sec);}
    if(has(s,"^(what time is it|what's the time|what is the time|tell me the time|time)( now| right now| please)?$|(کیا ٹائم|ٹائم کیا|وقت کیا|کیا وقت)"))return r(TIME);
    if(has(s,"^(what's|what is|tell me)? ?(today's date|the date|the date today|what day is it|day is it today)( today)?$|^what day is it( today)?$|آج.*تاریخ"))return r(DATE);
    if(has(s,"^(what's |what is |how much is |tell me )?(my |the )?(phone |mobile |phone's )?battery( level| percentage| status)?$|how much battery|بیٹری کتنی"))return r(BATTERY);
    return r(NONE);
  }
  private static Result r(int t){return new Result(t,0);}
  private static int num(String w){
    String[] k={"one","two","three","four","five","ten","fifteen","twenty","thirty","an","a","half an"};int[] v={1,2,3,4,5,10,15,20,30,1,1,1};
    for(int i=0;i<k.length;i++)if(k[i].equals(w))return v[i];
    try{return Integer.parseInt(w);}catch(NumberFormatException e){return 0;}
  }
}
