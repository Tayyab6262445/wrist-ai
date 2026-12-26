package com.alphabyte.wristai;
import android.content.*;import android.speech.tts.*;import java.util.*;
/** The voice you picked, its speed and pitch, used everywhere the app speaks. */
final class Speech {
  static boolean urdu(String t){return t.matches("(?s).*[\u0600-\u06FF].*");}
  static String tag(Context c){SharedPreferences p=Store.p(c);return p.getString("voiceEn","")+p.getString("voiceUr","")+p.getInt("rate",50)+"/"+p.getInt("pitch",50);}
  static List<Voice> list(TextToSpeech t,boolean ur){
    List<Voice> o=new ArrayList<Voice>();try{Set<Voice> all=t.getVoices();if(all!=null)for(Voice v:all){
      if(v.getFeatures()!=null&&v.getFeatures().contains("notInstalled"))continue;String l=v.getLocale().getLanguage();
      if(ur?l.equals("ur")||l.equals("urd"):l.equals("en")||l.equals("eng"))o.add(v);}}catch(RuntimeException e){}
    Collections.sort(o,new Comparator<Voice>(){public int compare(Voice a,Voice b){int x=a.getLocale().getDisplayCountry().compareTo(b.getLocale().getDisplayCountry());return x!=0?x:a.getName().compareTo(b.getName());}});return o;
  }

  // ---- Male and female voices. Android does not say which is which, so Google's voice codes are mapped by hand.
  static final int OTHER=0,FEMALE=1,MALE=2;
  private static final String[] CODES={"sfg","iob","iog","tpc","tpf","gba","gbc","gbg","ahp","cxx","ene","aua","auc", "iol","iom","tpd","gbb","gbd","rjs","end","aub","aud"};
  private static final String[] NICKS={"Ava","Bella","Chloe","Daisy","Emma","Olivia","Grace","Sophie","Priya","Anaya","Meera","Mia","Ruby", "Ryan","Noah","Jack","Oliver","Harry","James","Arjun","Lucas","Ethan"};
  private static final int FEMALES=13;
  /** The short voice code in a Google voice name, such as "iol" in "en-us-x-iol-local", or "". */
  static String code(String name){String n=name.toLowerCase(Locale.ROOT);int i=n.indexOf("-x-");if(i<0||n.length()<i+6)return "";String c=n.substring(i+3,i+6);return c.matches("[a-z]{3}")?c:"";}
  static int gender(String name){
    String c=code(name);for(int i=0;i<CODES.length;i++)if(CODES[i].equals(c))return i<FEMALES?FEMALE:MALE;
    String n=name.toLowerCase(Locale.ROOT);if(n.contains("female")||n.contains("woman"))return FEMALE;if(n.contains("male"))return MALE;
    java.util.regex.Matcher m=java.util.regex.Pattern.compile("smt([fm])\\d").matcher(n);if(m.find())return m.group(1).equals("f")?FEMALE:MALE;
    return OTHER;
  }
  /** A friendly name, or "Voice n" when the voice is not one we know. */
  static String nick(String name,int n){String c=code(name);for(int i=0;i<CODES.length;i++)if(CODES[i].equals(c))return NICKS[i];return "Voice "+n;}
  static String accent(Locale l){String c=l.getCountry();return c.equals("US")?"American":c.equals("GB")?"British":c.equals("IN")?"Indian":c.equals("AU")?"Australian":c.equals("PK")?"Pakistani":c.equals("NG")?"Nigerian":l.getDisplayCountry(Locale.ENGLISH);}
  /** Two names that are the same voice, one on the phone and one online. */
  static boolean same(String a,String b){if(a.equals(b))return true;String x=code(a);return !x.isEmpty()&&x.equals(code(b))&&a.length()>=5&&b.length()>=5&&a.substring(0,5).equalsIgnoreCase(b.substring(0,5));}
  /** Voices to offer: one entry per voice (the offline copy when there are two), women first, then men, then the rest. */
  static List<Voice> choices(TextToSpeech t,boolean ur){
    List<Voice> o=new ArrayList<Voice>();
    for(Voice v:list(t,ur)){int at=-1;for(int i=0;i<o.size();i++)if(same(o.get(i).getName(),v.getName()))at=i;if(at<0)o.add(v);else if(o.get(at).isNetworkConnectionRequired()&&!v.isNetworkConnectionRequired())o.set(at,v);}
    final Map<String,Integer> rank=new HashMap<String,Integer>();for(int i=0;i<o.size();i++)rank.put(o.get(i).getName(),i);
    Collections.sort(o,new Comparator<Voice>(){public int compare(Voice a,Voice b){int ga=gender(a.getName()),gb=gender(b.getName());int x=(ga==OTHER?3:ga)-(gb==OTHER?3:gb);return x!=0?x:rank.get(a.getName())-rank.get(b.getName());}});
    return o;
  }
  static String about(Voice v){int g=gender(v.getName());return accent(v.getLocale())+(g==FEMALE?", female":g==MALE?", male":"")+(v.isNetworkConnectionRequired()?", needs internet":"")+(v.getQuality()>=Voice.QUALITY_VERY_HIGH?", best quality":"");}

  static String label(Voice v,int n){return v.getLocale().getDisplayLanguage()+" ("+v.getLocale().getDisplayCountry()+") "+n+(v.isNetworkConnectionRequired()?", online":"")+(v.getQuality()>=Voice.QUALITY_VERY_HIGH?", best quality":"");}
  /** The best British voice on this phone, or null. */
  static Voice british(TextToSpeech t){Voice b=null;int bs=-1;for(Voice v:list(t,false)){if(!v.getLocale().getCountry().equals("GB"))continue;String n=v.getName();int s=(v.isNetworkConnectionRequired()?0:4)+(n.contains("rjs")?3:n.contains("gbd")||n.contains("gbb")?2:0);if(s>bs){bs=s;b=v;}}return b;}
  /** False when the phone has no voice for this text's language. */
  static boolean apply(Context c,TextToSpeech t,String text){
    boolean ur=urdu(text);SharedPreferences p=Store.p(c);t.setSpeechRate(.6f+p.getInt("rate",50)/125f);t.setPitch(.6f+p.getInt("pitch",50)/125f);
    if(t.setLanguage(ur?new Locale("ur","PK"):Locale.US)<0)return false;
    String want=p.getString(ur?"voiceUr":"voiceEn","");if(!want.isEmpty())for(Voice v:list(t,ur))if(v.getName().equals(want)){t.setVoice(v);break;}
    return true;
  }
}
