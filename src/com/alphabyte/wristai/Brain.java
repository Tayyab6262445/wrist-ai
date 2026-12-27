package com.alphabyte.wristai;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import java.util.*;import org.json.*;
/** Turns speech or text into an answer or a phone action. Gemini hears audio directly; other AIs get text. */
final class Brain {
  static final class Reply{String heard="",action="none",value="",reply="",note="";int number,number2;JSONArray steps;}
  static final class AudioRefused extends IOException{AudioRefused(){super("This model can't listen to audio.");}}
  private static final class Http extends IOException{final int code;final String body;Http(int c,String b){super(c==401||c==403||b.contains("API key not valid")?"Your AI key was refused. Check it in Wrist AI.":c==404?"That AI model was not found. Pick another in Wrist AI.":c==429?"The free AI limit is used up for now. Try again later.":c>=500?"The AI service is busy. Try again in a minute.":"AI error "+c+".");code=c;body=b;}
    boolean key(){return code==401||code==403||body.contains("API key not valid");}}
  static final String[] SPARE={"gemini-3.5-flash-lite","gemini-3.1-flash-lite"};
  static String weatherGeo="https://geocoding-api.open-meteo.com",weatherApi="https://api.open-meteo.com",airApi="https://air-quality-api.open-meteo.com";
  final String base,key,model;String used;private final boolean fast;static int READ_MS=8000,TOTAL_MS=20000;
  Brain(String b,String k,String m,boolean f){fast=f;while(b.endsWith("/"))b=b.substring(0,b.length()-1);base=b;key=k;model=m;used=m;}
  static boolean gemini(String b){return b.contains("generativelanguage.googleapis.com")||b.contains("/v1beta/openai");}

  static String rules(String now,String city,String pending,String facts,boolean butler){
    return "You are Wrist AI, a warm, quick voice assistant heard through a smartwatch speaker. You control the user's Android phone through actions."+(butler?" Personality: a calm, refined, very capable butler with dry, understated wit. Precise, never gushing. At most one light quip per answer, and none about health, money trouble, loss or danger.":"")+" Local time: "+now+"."
    +(city.isEmpty()?"":" The user's home city is "+city+".")
    +(pending.isEmpty()?"":" You just asked: '"+pending+"' If they agree use action confirm_yes, if they refuse use confirm_no.")
    +(facts.isEmpty()?"":"\nKnown facts, use them when asked: "+facts)
    +"\nThe user speaks English, Urdu or a mix. Audio comes from a small watch microphone, so use context to work out unclear words, but never invent a request: if there is no understandable speech use action unclear."
    +"\nReturn ONLY one JSON object: {\"heard\":\"what the user said\",\"action\":\"...\",\"value\":\"\",\"number\":0,\"number2\":0,\"note\":\"\",\"reply\":\"what to say aloud\"}"
    +"\nreply: one to three short spoken sentences, in the user's language (Urdu in Urdu script), no markdown, lists, links or emojis. For actions, a very short confirmation. The user is called TJ. You may call him TJ now and then, not every time. Never call him boss. The app has already said something like 'let me check', so start straight with the answer."
    +"\nActions: none (just answer); end (user says bye, stop, bas); unclear; torch_on; torch_off; find_phone (ring the phone); time; date; battery (phone battery);"
    +" timer (number=seconds); alarm (number=hour 0-23, number2=minute, value=label); open_app (value=app name in English letters);"
    +" call (value=contact name in English letters, or the phone number);"
    +" play_music (value=song or artist); media_play_pause; media_next; media_previous; volume (number=0-100 percent);"
    +" note_add (value=the note); note_read; note_clear; weather (value=city, use the home city when none is said; if neither is known use none and ask for the city);"
    +" place_save (remember the place the user is at NOW: value=its name, note=a reminder to speak on every arrival, or empty); place_note (value=name of a saved place, note=new reminder);"
    +" announce_on; announce_off (speaking calls, messages and arrivals aloud);"
    +" task_add (value=the task, note=its date as yyyy-MM-dd, today when none is said, number=its time as 24-hour HHMM like 1730 only when a time is said, else 0, number2=1 when the user says it is important); task_done (number=the task's number from the facts, or -1 for all of today's); task_list;"
    +" message (send a WhatsApp or chat message: value=person's name in English letters, exactly as in the facts when listed there, note=the message text to send, written as the user would write it, in the language and script they use when texting, Roman Urdu if they spoke Urdu);"
    +" briefing (their day: weather, meetings, tasks); events (what is on the calendar);"
    +" health (the user's own body data, which only the phone can see, never guess it: value=heart, sleep, steps, oxygen, pressure, walk, air, or report for all of it; air means air quality outside);"
    +" pc_power (value=shutdown, restart, sleep, lock or cancel: control the PC itself when they ask to shut down, turn off, restart, sleep or lock the PC, computer or laptop, or cancel a shutdown; never use ultron for this);"
    +" ultron (give a job to Ultron, the coding assistant on their PC: value=the full instruction in clear English) only when they mention Ultron or the PC;"
    +" emergency only when the user is clearly calling for help in danger, such as 'help', 'emergency' or 'madad', never when they just want help with a question;"
    +" diagnostics (check the phone, watch, AI link and PC); protocol_run (value=name of a saved protocol from the facts);"
    +" protocol_save (value=its name, plus an extra JSON field \"steps\": a list of objects each with action, value, number, number2, note; allowed step actions: torch_on, torch_off, volume, timer, alarm, open_app, play_music, media_play_pause, note_add, task_add, task_list, briefing, events, weather, battery, time, date, diagnostics, announce_on, announce_off, say (value=the words to speak)); protocol_delete (value=name);"
    +" remember (the user wants you to remember something for later: value=the fact, short, in their words, e.g. 'passport is in the blue bag'); recall (they ask about something they told you to remember and it is not in the facts: value=its key words); forget (value=key words of the memory to delete);"
    +" place_remind (remind when leaving or reaching a saved place: value=what to remind, note=the place name as said, number=1 for leaving, 0 for reaching);"
    +" recap (the user tells you about their day, often starting with 'my day': value=what they said, tidied into clear sentences in their language); week (they ask how their week went);"
    +" news (a spoken roundup of the top headlines: value=a topic such as cricket, Pakistan or technology, or empty for the top news);"
    +" web_search (value=search query) for scores, prices, or anything that may have changed recently, but use news for headlines."
    +"\nIf they ask for something no action covers, say so honestly and offer the closest thing.";
  }
  Reply decide(String rules,List<String[]> hist,String text,String wavB64)throws Exception{
    return parse(call(rules,hist,text,wavB64,true,false),text);
  }
  /** About one minute of spoken headlines. With no headlines it searches instead. */
  String news(String heard,String data,boolean ur,String now)throws Exception{
    if(data.isEmpty())return answer(heard,"",true,now);
    String sys="You are a voice assistant on a smartwatch. Local time: "+now+". Give a spoken news roundup of about one minute: six to eight short sentences, one per story, most important first, using only the headlines given. "+(ur?"Answer in Urdu script.":"Answer in English.")+" No markdown, links, lists or emojis. Do not read source names.";
    return clean(call(sys,new ArrayList<String[]>(),"The user asked: "+heard+"\nHeadlines:\n"+data,null,false,false));
  }
  /** A warm spoken summary of the week from the owner's own night recaps. */
  String week(String recaps,boolean ur)throws Exception{
    String sys="You are a voice assistant on a smartwatch. The user told you about each day. Give a warm spoken summary of their week in four to six short sentences: what they did, their wins, and anything that kept coming up. Call the user TJ once. "+(ur?"Answer in Urdu script.":"Answer in English.")+" No markdown, lists or emojis.";
    return clean(call(sys,new ArrayList<String[]>(),"My days this week:\n"+recaps,null,false,false));
  }
  /** Second step for live data: turns a tool result, or a web search, into a spoken answer. */
  String answer(String heard,String data,boolean search,String now)throws Exception{
    String sys="You are a voice assistant on a smartwatch. Local time: "+now+". Answer in one to three short spoken sentences in the user's language (Urdu in Urdu script). No markdown, links, lists or emojis.";
    List<String[]> none=new ArrayList<String[]>();
    if(search&&gemini(base))try{return clean(call(sys+" Use Google Search for current facts.",none,heard,null,false,true));}catch(Http e){if(e.key())throw e;}
    if(search)return clean(call(sys+" You could not look this up live. Say that first, then give what you know and that it may be out of date.",none,heard,null,false,false));
    return clean(call(sys,none,"The user asked: "+heard+"\nLive data: "+data+"\nAnswer using only this data.",null,false,false));
  }
  static Reply step(JSONObject o){Reply r=new Reply();r.action=o.optString("action","none");r.value=o.isNull("value")?"":o.optString("value","").trim();r.note=o.isNull("note")?"":o.optString("note","").trim();r.number=(int)Math.round(o.optDouble("number",0));r.number2=(int)Math.round(o.optDouble("number2",0));return r;}
  static Reply parse(String s,String text){
    Reply r=new Reply();int a=s.indexOf('{'),b=s.lastIndexOf('}');
    try{JSONObject o=new JSONObject(s.substring(a,b+1));
      r.heard=o.optString("heard","");r.action=o.optString("action","none").trim().toLowerCase(Locale.ROOT);r.value=o.isNull("value")?"":o.optString("value","").trim();
      r.number=(int)Math.round(o.optDouble("number",0));r.number2=(int)Math.round(o.optDouble("number2",0));r.reply=clean(o.optString("reply",""));r.note=o.isNull("note")?"":o.optString("note","").trim();r.steps=o.optJSONArray("steps");
    }catch(Exception e){r.reply=clean(s);}
    if(r.heard.isEmpty()&&text!=null)r.heard=text;if(r.action.isEmpty())r.action="none";
    return r;
  }
  static String clean(String s){
    return s.replaceAll("(?s)<think>.*?</think>","").replaceAll("\\[([^\\]]+)\\]\\([^)]+\\)","$1").replaceAll("(?m)^\\s*([-*#]+|\\d+\\.)\\s+","").replaceAll("[*`_#]+","").trim();
  }
  private String call(String sys,List<String[]> hist,String text,String wav,boolean json,boolean search)throws Exception{
    if(!gemini(base))return openai(sys,hist,text);
    List<String> ms=new ArrayList<String>();if(fast&&used.equals(model))ms.add(SPARE[0]);if(!ms.contains(used))ms.add(used);if(!ms.contains(model))ms.add(model);for(String m:SPARE)if(!ms.contains(m))ms.add(m);
    IOException first=null;long t0=System.nanoTime();
    for(String m:ms){
      if(first!=null&&(System.nanoTime()-t0)/1000000>TOTAL_MS-4000)break;
      boolean think=m.startsWith("gemini-3");
      for(int t=0;t<2;t++)try{String out=gem(m,sys,hist,text,wav,json,search,think);used=m;return out;}
      catch(Http e){
        if(e.key())throw e;if(first==null)first=e;
        if(e.code==400&&think){think=false;continue;}
        if(e.code==400&&wav!=null)throw new AudioRefused();
        break;
      }catch(SocketTimeoutException e){if(first==null)first=e;break;}
    }
    throw first;
  }
  private String gem(String m,String sys,List<String[]> hist,String text,String wav,boolean json,boolean search,boolean think)throws Exception{
    JSONArray cs=new JSONArray();
    for(String[] h:hist)cs.put(new JSONObject().put("role",h[0].equals("user")?"user":"model").put("parts",new JSONArray().put(new JSONObject().put("text",h[1]))));
    JSONArray ps=new JSONArray();
    if(wav!=null)ps.put(new JSONObject().put("inlineData",new JSONObject().put("mimeType","audio/wav").put("data",wav)));
    ps.put(new JSONObject().put("text",wav!=null?"This is what the user just said. Respond with the JSON object.":text));
    cs.put(new JSONObject().put("role","user").put("parts",ps));
    JSONObject g=new JSONObject();if(json)g.put("responseMimeType","application/json");if(think)g.put("thinkingConfig",new JSONObject().put("thinkingLevel",fast?"minimal":"low"));
    JSONObject b=new JSONObject().put("systemInstruction",new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",sys)))).put("contents",cs).put("generationConfig",g);
    if(search)b.put("tools",new JSONArray().put(new JSONObject().put("google_search",new JSONObject())));
    String root=base.endsWith("/openai")?base.substring(0,base.length()-7):base;
    JSONArray c=new JSONObject(http("POST",root+"/models/"+m+":generateContent","x-goog-api-key",key,b.toString())).optJSONArray("candidates");
    StringBuilder o=new StringBuilder();
    if(c!=null&&c.length()>0){JSONObject ct=c.getJSONObject(0).optJSONObject("content");JSONArray p=ct==null?null:ct.optJSONArray("parts");
      if(p!=null)for(int i=0;i<p.length();i++)if(!p.getJSONObject(i).optBoolean("thought"))o.append(p.getJSONObject(i).optString("text",""));}
    if(o.toString().trim().isEmpty())throw new IOException("The AI sent an empty reply. Please ask again.");
    return o.toString();
  }
  private String openai(String sys,List<String[]> hist,String text)throws Exception{
    JSONArray a=new JSONArray().put(new JSONObject().put("role","system").put("content",sys));
    for(String[] h:hist)a.put(new JSONObject().put("role",h[0]).put("content",h[1]));
    a.put(new JSONObject().put("role","user").put("content",text));
    String s=new JSONObject(http("POST",base+"/chat/completions","Authorization","Bearer "+key,new JSONObject().put("model",model).put("messages",a).toString())).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content","");
    if(s.trim().isEmpty())throw new IOException("The AI sent an empty reply. Please ask again.");
    return s.replaceAll("(?s)<think>.*?</think>","");
  }
  List<String> models()throws Exception{
    JSONArray a=new JSONObject(http("GET",base+"/models","Authorization","Bearer "+key,null)).getJSONArray("data");List<String> out=new ArrayList<String>();
    for(int i=0;i<a.length();i++){String id=a.getJSONObject(i).getString("id");out.add(id.startsWith("models/")?id.substring(7):id);}return out;
  }
  /** Download link of a newer release, or null. Release tags are version codes such as v5. */
  static String release(String json,int have)throws JSONException{
    JSONObject o=new JSONObject(json);String t=o.optString("tag_name","").replaceAll("^v","");if(!t.matches("\\d{1,6}")||Integer.parseInt(t)<=have)return null;
    JSONArray a=o.optJSONArray("assets");if(a!=null)for(int i=0;i<a.length();i++){String u=a.getJSONObject(i).optString("browser_download_url","");if(u.startsWith("https://github.com/")&&u.endsWith(".apk"))return u;}return null;
  }
  /** {temperature now, highest rain chance in the next 2 hours, day high, day low, day rain chance}. Position rounded to about 1 km. */
  static double[] sky(double lat,double lon)throws Exception{
    JSONObject o=new JSONObject(http("GET",weatherApi+"/v1/forecast?latitude="+Math.round(lat*100)/100.0+"&longitude="+Math.round(lon*100)/100.0+"&current=temperature_2m&hourly=precipitation_probability&forecast_hours=3&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=1&timezone=auto",null,null,null));
    double r=0;JSONObject hr=o.optJSONObject("hourly"),d=o.optJSONObject("daily");JSONArray p=hr==null?null:hr.optJSONArray("precipitation_probability");if(p!=null)for(int i=0;i<Math.min(3,p.length());i++)r=Math.max(r,p.optDouble(i,0));
    return new double[]{o.getJSONObject("current").getDouble("temperature_2m"),r,day(d,"temperature_2m_max"),day(d,"temperature_2m_min"),day(d,"precipitation_probability_max")};
  }
  /** US air quality index, 0 to 500. */
  static int air(double lat,double lon)throws Exception{return (int)Math.round(new JSONObject(http("GET",airApi+"/v1/air-quality?latitude="+Math.round(lat*100)/100.0+"&longitude="+Math.round(lon*100)/100.0+"&current=us_aqi",null,null,null)).getJSONObject("current").getDouble("us_aqi"));}
  private static double day(JSONObject d,String k){JSONArray a=d==null?null:d.optJSONArray(k);return a==null?Double.NaN:a.optDouble(0,Double.NaN);}
  static String weather(String city)throws Exception{
    JSONArray r=new JSONObject(http("GET",weatherGeo+"/v1/search?count=1&language=en&name="+URLEncoder.encode(city,"UTF-8"),null,null,null)).optJSONArray("results");
    if(r==null||r.length()==0)return "No place called "+city+" was found.";
    JSONObject p=r.getJSONObject(0);
    JSONObject w=new JSONObject(http("GET",weatherApi+"/v1/forecast?latitude="+p.getDouble("latitude")+"&longitude="+p.getDouble("longitude")+"&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max&forecast_days=7&timezone=auto",null,null,null));
    return "Place: "+p.optString("name")+", "+p.optString("country")+". weather_code is the WMO code. Units: Celsius, km/h, percent. Current: "+w.get("current")+" Daily: "+w.get("daily");
  }
  private static String http(String method,String url,String hk,String hv,String body)throws Exception{
    HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
    try{
      c.setRequestMethod(method);c.setConnectTimeout(8000);c.setReadTimeout(url.contains(":generateContent")?(url.contains("lite")?READ_MS:READ_MS+3000):30000);c.setInstanceFollowRedirects(false);
      if(hv!=null&&!hv.equals("Bearer "))c.setRequestProperty(hk,hv);
      if(body!=null){byte[] d=body.getBytes(StandardCharsets.UTF_8);c.setDoOutput(true);c.setFixedLengthStreamingMode(d.length);c.setRequestProperty("Content-Type","application/json");OutputStream o=c.getOutputStream();o.write(d);o.close();}
      int code=c.getResponseCode();InputStream in=code<400?c.getInputStream():c.getErrorStream();String t="";
      if(in!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] f=new byte[8192];int n;while((n=in.read(f))>0)b.write(f,0,n);t=new String(b.toByteArray(),StandardCharsets.UTF_8);}
      if(code>=300)throw new Http(code,t);return t;
    }finally{c.disconnect();}
  }
}
