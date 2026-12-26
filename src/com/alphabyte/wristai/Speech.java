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
