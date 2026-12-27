package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.content.pm.*;import android.database.Cursor;import android.graphics.*;import android.hardware.camera2.*;
import android.media.*;import android.net.*;import android.os.*;import android.provider.*;import android.speech.*;import android.speech.tts.*;import android.util.Base64;
import android.view.*;import android.widget.*;import java.text.SimpleDateFormat;import java.util.*;
/** One voice session. Android starts it when the watch asks for the voice assistant. */
public class VoiceActivity extends Activity implements RecognitionListener,TextToSpeech.OnInitListener {
  private final Handler h=new Handler(Looper.getMainLooper());private List<String[]> history;
  private TextView status,said,reply;private OrbView orb;private Link link;private AudioManager am;private TextToSpeech tts;private Recorder rec;private SpeechRecognizer sr;private Ringtone ring;
  private MediaPlayer player;private boolean dead,hidden,busy,talking,ttsReady,ttsFailed,srOn,viaWatch,phoneMic,audioRefused;private int misses;
  private String pending,lastReply="",askCall="",callNumber="",callName="";private boolean pendingEnd;
  private final Runnable close=new Runnable(){public void run(){if(!sos)finish();}};
  /** What to do when you answer yes, and what to say on no. */
  private Runnable onYes;private String onNo="";private boolean sos;
  private void ask(String question,String no,Runnable yes){say(question,false);askCall=question;onYes=yes;onNo=no;}
  private final Runnable fireSos=new Runnable(){public void run(){if(!sos)return;sos=false;log("Emergency SMS going out");Sos.send(getApplicationContext(),false);finish();}};

  static boolean active;private boolean skipped;private static VoiceActivity open;
  /** A real call is coming in: stop at once and hand the watch and the audio back to the phone. */
  static void stopForCall(){if(open!=null&&!open.dead){open.log("Phone call, ending the session");open.lastReply="";open.finish();open.quiet();}}
  private void quiet(){dead=true;h.removeCallbacksAndMessages(null);if(rec!=null)rec.cancel();if(sr!=null){sr.destroy();sr=null;}if(tts!=null)tts.stop();if(player!=null){player.release();player=null;}stopFill();if(ring!=null)ring.stop();if(link!=null)link.close();}
  /** Also covers phones where notification access is off. */
  private final Runnable callCheck=new Runnable(){public void run(){int m=am.getMode();if(m==AudioManager.MODE_RINGTONE||m==AudioManager.MODE_IN_CALL){if(!sos){stopForCall();return;}}h.postDelayed(this,400);}};
  @Override protected void onCreate(Bundle b){
    super.onCreate(null);Hub.yield();Guard.alive(this);
    int mode=((AudioManager)getSystemService(AUDIO_SERVICE)).getMode();
    if(mode==AudioManager.MODE_IN_CALL||mode==AudioManager.MODE_RINGTONE){skipped=true;log("On a phone call, not starting");Toast.makeText(this,"Finish your call first",Toast.LENGTH_LONG).show();history=new ArrayList<String[]>();finish();return;}
    if(Hub.sirenOn()){skipped=true;log("Project alarm beeping, not starting");history=new ArrayList<String[]>();finish();return;}
    active=true;open=this;
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON|WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if(Build.VERSION.SDK_INT>=27)try{Activity.class.getMethod("setShowWhenLocked",boolean.class).invoke(this,true);Activity.class.getMethod("setTurnScreenOn",boolean.class).invoke(this,true);}catch(Exception e){}
    FrameLayout f=new FrameLayout(this);ImageView bg=new ImageView(this);bg.setImageResource(R.drawable.hole);bg.setScaleType(ImageView.ScaleType.CENTER_CROP);bg.setAlpha(.35f);
    LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int d=(int)(22*getResources().getDisplayMetrics().density);l.setPadding(d,d*2,d,d);
    status=text(24,HomeActivity.PINK);status.setGravity(Gravity.CENTER);said=text(16,HomeActivity.SOFT);reply=text(20,HomeActivity.INK);orb=new OrbView(this);
    l.addView(status);l.addView(orb,new LinearLayout.LayoutParams(-1,0,1));ScrollView sv=new ScrollView(this);LinearLayout in=new LinearLayout(this);in.setOrientation(LinearLayout.VERTICAL);in.addView(said);in.addView(reply);sv.addView(in);l.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    Button x=new Button(this);x.setText("Close");x.setAllCaps(false);x.setOnClickListener(new View.OnClickListener(){public void onClick(View v){finish();}});l.addView(x);
    f.addView(l,-1,-1);f.setBackgroundColor(HomeActivity.BG);setContentView(f);
    // By default the session is invisible: the window is fully see-through and touches pass to whatever is behind it.
    // It stays a real foreground activity, so Android still lets it use the mic and the watch audio.
    if(!Store.p(this).getBoolean("showSession",false)){WindowManager.LayoutParams wl=getWindow().getAttributes();wl.alpha=0f;wl.dimAmount=0f;getWindow().setAttributes(wl);getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);}
    link=new Link(this);am=link.am;h.postDelayed(callCheck,400);history=Store.history(this);
    String a=getIntent()==null?"":String.valueOf(getIntent().getAction());log("--- Session: "+a.substring(a.lastIndexOf('.')+1));
    if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){status.setText("Open Wrist AI and allow the microphone first");log("Microphone not allowed");return;}
    tts=new TextToSpeech(this,this);final String pr=getIntent()==null?null:getIntent().getStringExtra("protocol");if(pr!=null){runProtocol(pr);return;}
    status.setText("Opening the watch mic…");
    link.open(4500,new Link.Ready(){public void ready(boolean w){viaWatch=w;listen();}});
  }
  @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);Guard.alive(this);log("Tapped again");
    if(sos){sos=false;h.removeCallbacks(fireSos);talking=false;if(player!=null){player.release();player=null;}tts.stop();log("Emergency cancelled");say("Okay TJ, cancelled. Nothing was sent.",true);return;}
    // Keep the open channel. Restarting it on every tap made the watch and phone fight each other.
    link.ack();if(talking)hush();}
  private void hush(){talking=false;stopFill();afterFill=null;tts.stop();if(player!=null){player.release();player=null;}listen();}
  private final Runnable tick=new Runnable(){public void run(){if(dead||!busy||talking)return;if(filler==null)link.tone(520,60,.07);h.postDelayed(this,1800);}};
  private TextView text(int sp,int col){TextView t=new TextView(this);t.setTextSize(sp);t.setTextColor(col);t.setPadding(0,8,0,8);return t;}
  private void log(String s){Store.log(this,s);}
  private String now(){return new SimpleDateFormat("EEEE d MMMM yyyy h:mm a zzz",Locale.ENGLISH).format(new Date());}
  private boolean online(){NetworkInfo n=((ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();return n!=null&&n.isConnected();}

  // ---- listening
  private void listen(){
    if(dead)return;if(hidden){log("Screen left, closing");finish();return;}
    busy=false;boolean w=viaWatch&&!phoneMic&&link.up();
    final boolean direct=Store.direct(this)&&Store.ready(this)&&!audioRefused&&online();final boolean fw=w;
    if(direct){status.setText(w?"Waking the watch mic…":"Get ready…");orb.mode(OrbView.WAIT);record(fw);return;}
    cue(w,new Runnable(){public void run(){status.setText("Speak now");orb.mode(OrbView.LISTEN);link.tone(880,110,.35);
      h.postDelayed(new Runnable(){public void run(){if(!dead)recognize();}},260);}});
  }
  // ---- the spoken "I'm listening" cue, prepared once and kept as a file so it plays instantly
  private java.io.File cueFile(String t){return new java.io.File(getFilesDir(),cueName(t)+".wav");}
  private String cueName(String t){return "cue"+Integer.toHexString((t+Speech.tag(this)).hashCode());}
  private void makeCues(){
    List<String> all=new ArrayList<String>(Arrays.asList(Store.greet(this),Store.next(this)));if(Store.fill(this)){all.addAll(Arrays.asList(Store.fills(this)));all.add(Store.live(this));all.add(Store.still(this));}
    for(String t:all){
      if(t.isEmpty()||cueFile(t).exists())continue;
      if(!Speech.apply(this,tts,t))continue;
      tts.synthesizeToFile(t,null,new java.io.File(getFilesDir(),cueName(t)+".tmp"),cueName(t));
    }
  }
  // ---- short natural lines while the AI works. The answer waits for a line to finish, but is prepared meanwhile.
  private MediaPlayer filler;private Runnable afterFill;private static int lastFill=-1;
  private final Runnable fillStart=new Runnable(){public void run(){String[] l=Store.fills(VoiceActivity.this);int n=new Random().nextInt(l.length);if(n==lastFill)n=(n+1)%l.length;lastFill=n;fill(l[n]);}};
  private final Runnable fillStill=new Runnable(){public void run(){fill(Store.still(VoiceActivity.this));}};
  private void fill(String t){
    if(dead||!busy||talking||filler!=null||!Store.fill(this)||!cueFile(t).exists())return;
    try{
      final MediaPlayer m=load(cueFile(t),viaWatch&&link.up());filler=m;final Runnable end=new Runnable(){public void run(){if(filler!=m)return;stopFill();Runnable r=afterFill;afterFill=null;if(r!=null&&!dead)r.run();}};
      m.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer x){end.run();}});h.postDelayed(end,Math.min(6000,m.getDuration()+1200));m.start();
    }catch(Exception e){log("Filler failed: "+e.getClass().getSimpleName());stopFill();}
  }
  private void stopFill(){if(filler!=null){filler.release();filler=null;}}
  private boolean greeted,settled;
  private void cue(final boolean w,final Runnable then){cue(w,then,SystemClock.elapsedRealtime());}
  private void cue(final boolean w,final Runnable then,final long t0){
    if(dead)return;String g=Store.greet(this);if(g.isEmpty()){then.run();return;}
    final java.io.File f=cueFile(greeted?Store.next(this):g);
    if(!f.exists()){
      if(ttsFailed||SystemClock.elapsedRealtime()-t0>3500){log("Voice cue not ready, beep only");then.run();return;}
      h.postDelayed(new Runnable(){public void run(){cue(w,then,t0);}},100);return;
    }
    greeted=true;status.setText("Wait for the beep");orb.mode(OrbView.SPEAK);
    try{
      final MediaPlayer m=load(f,w);player=m;
      final boolean[] once={false};final Runnable next=new Runnable(){public void run(){if(once[0])return;once[0]=true;m.release();if(player==m)player=null;if(!dead)then.run();}};
      m.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer x){next.run();}});
      h.postDelayed(next,Math.min(6000,m.getDuration()+1500));m.start();
    }catch(Exception e){log("Voice cue failed: "+e.getClass().getSimpleName());f.delete();if(player!=null){player.release();player=null;}then.run();}
  }
  private MediaPlayer load(java.io.File f,boolean w)throws java.io.IOException{
    MediaPlayer m=new MediaPlayer();
    m.setAudioAttributes(new AudioAttributes.Builder().setUsage(w?AudioAttributes.USAGE_VOICE_COMMUNICATION:AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
    java.io.FileInputStream in=new java.io.FileInputStream(f);try{m.setDataSource(in.getFD());m.prepare();}catch(java.io.IOException e){m.release();throw e;}finally{in.close();}
    AudioDeviceInfo o=w?link.output():null;if(o!=null)try{MediaPlayer.class.getMethod("setPreferredDevice",AudioDeviceInfo.class).invoke(m,o);}catch(Exception e){}
    return m;
  }
  private void record(final boolean w){
    AudioDeviceInfo d=link.mic(w?AudioDeviceInfo.TYPE_BLUETOOTH_SCO:AudioDeviceInfo.TYPE_BUILTIN_MIC);
    rec=new Recorder(d,w,Store.pause(this),w&&!settled?300:60,new Recorder.Out(){
      public void maybe(byte[] wav){if(early<2&&!dead&&job==null){early++;job=new Job(null,Base64.encodeToString(wav,Base64.NO_WRAP));job.start();}}
      public void resumed(){job=null;}
      public void ready(int ms,String route){log("Mic live after "+ms+" ms on "+route);settled=true;link.live();
        final Recorder me=rec;cue(w,new Runnable(){public void run(){if(rec!=me||me==null)return;status.setText(w?"Speak now, on your watch":"Speak now, to your phone");orb.mode(OrbView.LISTEN);link.tone(880,120,.35);me.go();}});}
      public void level(float v,boolean sp){orb.level(v);if(sp)status.setText("I hear you");}
      public void result(int s,byte[] wav,String route){
        rec=null;if(dead)return;if(s!=Vad.DONE)job=null;
        if(s==Vad.DONE){log("Heard "+(wav.length-44)/32+" ms on "+route);early=0;if(job!=null){thinking();job.wanted=true;deliver(job);}else process(null,Base64.encodeToString(wav,Base64.NO_WRAP));}
        else if(s==Vad.DEAD){log("No sound from "+route);if(!phoneMic&&w){log("Falling back to the phone mic");phoneMic=true;viaWatch=false;link.release();listen();}else say("I can't hear the microphone. Another app may be using it.",true);}
        else{log("Silence on "+route);miss();}
      }});rec.start();
  }
  private void recognize(){
    if(sr!=null)sr.destroy();
    if(!SpeechRecognizer.isRecognitionAvailable(this)){log("No speech recognition");say("Speech recognition is missing. Turn on the Google app.",true);return;}
    sr=SpeechRecognizer.createSpeechRecognizer(this);sr.setRecognitionListener(this);srOn=true;
    sr.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,Store.lang(this)).putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,!online()).putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE,getPackageName()));
  }
  public void onResults(Bundle b){if(!srOn||dead)return;srOn=false;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
    if(r==null||r.isEmpty()||r.get(0).trim().isEmpty()){miss();return;}log("Speech service heard you");process(r.get(0).trim(),null);}
  public void onPartialResults(Bundle b){ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(srOn&&r!=null&&!r.isEmpty())said.setText(r.get(0));}
  public void onError(int e){if(!srOn||dead)return;srOn=false;log("Speech service error "+e);
    if(e==SpeechRecognizer.ERROR_NETWORK||e==SpeechRecognizer.ERROR_NETWORK_TIMEOUT)say("I need internet for that.",true);
    else if(e==12||e==13)say("That speech language is not on your phone. Change it in Wrist AI.",true);else miss();}
  public void onRmsChanged(float v){orb.level(Math.max(0,Math.min(1,v/10)));}
  public void onReadyForSpeech(Bundle b){}public void onBeginningOfSpeech(){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}public void onEvent(int t,Bundle b){}
  private void miss(){
    if(lastReply.isEmpty()&&misses++==0){say("I didn't catch that. Please say it again.",false);lastReply="";return;}
    log("Nothing said, closing");finish();
  }

  // ---- understanding. A job may start while you pause; it is dropped if you go on talking.
  private Job job;private int early;
  private void thinking(){busy=true;talking=false;status.setText("Thinking");orb.mode(OrbView.THINK);h.removeCallbacks(tick);h.postDelayed(tick,3200);h.removeCallbacks(fillStart);h.removeCallbacks(fillStill);h.postDelayed(fillStart,250);h.postDelayed(fillStill,7000);}
  private int callWas=-1;
  /** In a noisy place the answers get louder for the rest of this session. */
  private void louder(){if(callWas>=0||!Store.p(this).getBoolean("noiseVol",true)||Vad.loudness(System.currentTimeMillis())!=3)return;
    try{int max=am.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL),v=am.getStreamVolume(AudioManager.STREAM_VOICE_CALL);if(v<max*9/10){callWas=v;am.setStreamVolume(AudioManager.STREAM_VOICE_CALL,max*9/10,0);log("Noisy place, answers louder");}}catch(RuntimeException e){}}
  private void process(String text,String wav){louder();
    thinking();
    if(text!=null){said.setText(text);if(askCall.isEmpty()){Brain.Reply q=quick(text);if(q!=null){act(q);return;}}}
    if(!Store.ready(this)){say("Open Wrist AI on your phone and add your AI key first.",true);return;}
    job=new Job(text,wav);job.wanted=true;job.start();
  }
  private final class Job extends Thread {
    final String text,wav,city=Store.city(VoiceActivity.this),ask=askCall,when=now(),facts=facts();final boolean butler=Store.butler(VoiceActivity.this);final List<String[]> hist=new ArrayList<String[]>(history);
    final Brain brain=new Brain(Store.base(VoiceActivity.this),Store.key(VoiceActivity.this),Store.model(VoiceActivity.this),Store.fast(VoiceActivity.this));
    Brain.Reply r;String err,info;boolean refused,done,wanted;
    Job(String t,String w){text=t;wav=w;}
    private void live(){final Job me=this;h.post(new Runnable(){public void run(){if(job==me&&wanted)fill(Store.live(VoiceActivity.this));}});}
    public void run(){
      Brain.Reply o=null;String e1=null;boolean rf=false;long t=SystemClock.elapsedRealtime();
      try{
        o=brain.decide(Brain.rules(when,city,ask,facts,butler),hist,text,wav);
        if(o.action.equals("weather")){String c=o.value.isEmpty()?city:o.value;if(!c.isEmpty()){live();o.reply=brain.answer(o.heard,Brain.weather(c),false,when);}}
        else if(o.action.equals("web_search")){live();o.reply=brain.answer(o.heard.isEmpty()?o.value:o.heard,"",true,when);}
        else if(o.action.equals("news")){live();boolean ur=Speech.urdu(o.heard)||Speech.urdu(o.reply);o.reply=brain.news(o.heard.isEmpty()?"the news":o.heard,Mind.headlines(o.value,ur),ur,when);}
        else if(o.action.equals("week")){live();o.reply=Mind.weekSummary(getApplicationContext(),Speech.urdu(o.heard)||Speech.urdu(o.reply));}
      }catch(Brain.AudioRefused e){rf=true;}
      catch(java.net.UnknownHostException e){e1="I can't reach the internet.";}catch(java.net.ConnectException e){e1="I can't reach the AI server.";}catch(java.net.SocketTimeoutException e){e1="The AI took too long. Please try again.";}
      catch(java.io.IOException e){e1=e.getMessage()==null||e.getMessage().length()>90?"The connection failed. Please try again.":e.getMessage();}catch(Exception e){e1="The AI reply could not be read. Please try again.";}
      final Brain.Reply a=o;final String b=e1;final boolean c=rf;final String d=(SystemClock.elapsedRealtime()-t)+" ms, "+brain.used;final Job me=this;
      h.post(new Runnable(){public void run(){r=a;err=b;refused=c;info=d;done=true;deliver(me);}});
    }
  }
  private void deliver(Job j){
    if(dead||j!=job||!j.wanted||!j.done)return;job=null;
    if(j.refused){log("Model refused audio, using speech service");audioRefused=true;say("Please say that once more.",false);return;}
    if(j.err!=null){log("AI failed: "+j.err);say(j.err,true);return;}
    log("Action "+j.r.action+" in "+j.info);said.setText(j.r.heard);act(j.r);
  }
  /** Instant commands that also work without internet when text is available. */
  private Brain.Reply quick(String s){
    Commands.Result c=Commands.parse(s);String[] n={null,"end","time","date","battery","torch_on","torch_off","find_phone","timer"};if(c.type==0)return null;
    Brain.Reply r=new Brain.Reply();r.heard=s;r.action=n[c.type];r.number=c.seconds;return r;
  }
  private String facts(){Store.refreshLocation(this);return Store.facts(this);}
  private String or(String a,String b){return a==null||a.isEmpty()?b:a;}

  // ---- doing
  private void act(final Brain.Reply r){
    String a=r.action;Locale en=Locale.ENGLISH;SharedPreferences p=Store.p(this);final Runnable yes=askCall.isEmpty()?null:onYes;final String no=onNo;askCall="";onYes=null;
    if(!r.heard.isEmpty()&&!a.equals("unclear")){history.add(new String[]{"user",r.heard});}
    if(a.equals("unclear")){if(misses++==0){say("I didn't catch that. Please say it again.",false);}else say("I still couldn't hear you clearly. Hold the watch closer and tap again.",true);return;}
    misses=0;
    if(a.equals("end"))say(or(r.reply,"Goodbye."),true);
    else if(a.equals("torch_on")||a.equals("torch_off")){boolean on=a.endsWith("on");say(torch(on)?or(r.reply,on?"Flashlight on.":"Flashlight off."):"I couldn't use the flashlight.",false);}
    else if(a.equals("find_phone"))findPhone();
    else if(a.equals("time"))say("It's "+new SimpleDateFormat("h:mm a",en).format(new Date())+".",false);
    else if(a.equals("date"))say("Today is "+new SimpleDateFormat("EEEE, d MMMM yyyy",en).format(new Date())+".",false);
    else if(a.equals("battery"))say("Your phone is at "+((BatteryManager)getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+" percent.",false);
    else if(a.equals("timer")){if(r.number<1||r.number>86400)say("How long should the timer be?",false);else clock(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,r.number).putExtra(AlarmClock.EXTRA_MESSAGE,"Wrist AI"),or(r.reply,"Setting your timer."));}
    else if(a.equals("alarm")){if(r.number<0||r.number>23||r.number2<0||r.number2>59)say("What time should the alarm be?",false);else clock(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,r.number).putExtra(AlarmClock.EXTRA_MINUTES,r.number2).putExtra(AlarmClock.EXTRA_MESSAGE,or(r.value,"Wrist AI")),or(r.reply,"Setting your alarm."));}
    else if(a.equals("open_app")){final Intent i=app(r.value);if(i==null)say("I couldn't find "+r.value+" on your phone.",false);else leave(i,"Opened "+r.value+" on your phone.");}
    else if(a.equals("call"))prepareCall(r.value);
    else if(a.equals("confirm_yes")&&yes!=null)yes.run();
    else if(a.equals("confirm_no"))say(or(no,"Okay."),false);
    else if(a.equals("play_music")){Intent i=new Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH").putExtra("android.intent.extra.focus","vnd.android.cursor.item/*").putExtra(SearchManager.QUERY,r.value);
      if(i.resolveActivity(getPackageManager())==null)say("I couldn't find a music app that takes requests.",false);else leave(i,"Asked your music app for "+r.value+".");}
    else if(a.startsWith("media_")){int k=mediaKey(a);link.close();press(k);finish();}
    else if(a.equals("volume")){try{int v=Math.max(0,Math.min(100,r.number));am.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)*v/100f),0);say("Volume set to "+v+" percent.",false);}catch(RuntimeException e){say("Your phone blocked the volume change.",false);}}
    else if(a.equals("note_add")){if(r.value.isEmpty())say("What should I note down?",false);else{p.edit().putString("notes",p.getString("notes","")+r.value.replace('\n',' ')+"\n").apply();say(or(r.reply,"Noted."),false);}}
    else if(a.equals("remember")){if(r.value.isEmpty())say("What should I remember?",false);else{try{org.json.JSONArray m=Mind.mem(this);Mind.remember(m,r.value,System.currentTimeMillis());Mind.mem(this,m);}catch(org.json.JSONException e){}say(or(r.reply,"Got it, I'll remember that."),false);}}
    else if(a.equals("recall")){List<org.json.JSONObject> m=Mind.recall(Mind.mem(this),r.value.isEmpty()?r.heard:r.value,1);say(m.isEmpty()?"You haven't told me anything about that.":"On "+Mind.day(m.get(0).optLong("t"))+" you told me: "+m.get(0).optString("text")+".",false);}
    else if(a.equals("forget")){org.json.JSONArray m=Mind.mem(this);String f=Mind.forget(m,r.value.isEmpty()?r.heard:r.value);if(f!=null)Mind.mem(this,m);say(f==null?"I couldn't find that in what you asked me to remember.":"Forgotten: "+f+".",false);}
    else if(a.equals("place_remind")){org.json.JSONObject pl=Mind.place(Store.places(this),r.note);
      if(r.value.isEmpty())say("What should I remind you about?",false);else if(pl==null)say(r.note.isEmpty()?"Which place? Say for example, when I leave home.":"I don't know a place called "+r.note+" yet. Go there and say, save this place as "+r.note+".",false);
      else{try{org.json.JSONArray m=Mind.rem(this);Mind.addRem(m,r.value,pl,r.number==1,System.currentTimeMillis());Mind.rem(this,m);}catch(org.json.JSONException e){}say(or(r.reply,"I'll remind you when you "+(r.number==1?"leave ":"reach ")+pl.optString("name")+"."),false);}}
    else if(a.equals("recap")){if(r.value.isEmpty())say("Tell me about your day.",false);else{Mind.recap(this,r.value,System.currentTimeMillis());say(or(r.reply,"Saved your day. Sleep well, TJ."),false);}}
    else if(a.equals("news")||a.equals("week"))say(or(r.reply,"I couldn't get that right now."),false);
    else if(a.equals("note_read")){String n=p.getString("notes","").trim();say(n.isEmpty()?"You have no notes.":"Your notes. "+n.replace("\n",". ")+".",false);}
    else if(a.equals("place_save")){if(r.value.isEmpty())say("What should I call this place?",false);else{String bad=Store.savePlace(this,r.value,r.note);say(bad!=null?bad:or(r.reply,"Saved as "+r.value+"."),false);}}
    else if(a.equals("place_note")){boolean ok=false;try{org.json.JSONArray l=Store.places(this);for(int i=0;i<l.length();i++)if(l.getJSONObject(i).optString("name").equalsIgnoreCase(r.value)){l.getJSONObject(i).put("note",r.note);ok=true;}Store.places(this,l);}catch(org.json.JSONException e){}say(ok?or(r.reply,"Okay, I'll remind you there."):"I don't know a place called "+r.value+" yet.",false);}
    else if(a.equals("announce_on")||a.equals("announce_off")){boolean on=a.endsWith("on");announce(on);say(or(r.reply,on?"I'll speak your alerts.":"Okay, I'll stay quiet."),false);}
    else if(a.equals("task_add")){if(r.value.isEmpty())say("What is the task?",false);else try{String d=Books.goodDate(r.note)?r.note:Day.today();int at=Books.hhmm(r.number);org.json.JSONArray l=Day.tasks(this);Books.addTask(l,r.value,d,System.currentTimeMillis(),at,r.number2==1);Day.tasks(this,l);say(or(r.reply,at>=0?"Added for "+Books.clock(at)+". I'll remind you until it's done.":"Added. I'll remind you until it's done."),false);}catch(org.json.JSONException e){say("I couldn't save that task.",false);}}
    else if(a.equals("task_done")){try{org.json.JSONArray l=Day.tasks(this);int n=Books.done(l,r.number,Day.today(),true);Day.tasks(this,l);say(n==0?"I couldn't find that task in your list.":or(r.reply,"Marked as done, well done TJ."),false);}catch(org.json.JSONException e){say("I couldn't update your tasks.",false);}}
    else if(a.equals("task_list")){List<org.json.JSONObject> l=Books.open(Day.tasks(this),Day.today());say(l.isEmpty()?"Nothing left for today, TJ.":"Left for today: "+Books.names(l)+".",false);}
    else if(a.equals("events")){if(checkSelfPermission("android.permission.READ_CALENDAR")!=0)say("Allow the calendar in the Wrist AI app first.",false);else{long n=System.currentTimeMillis();List<String> l=Day.lines(this,n,Books.at(n,2,0));say(l.isEmpty()?"Nothing on your calendar today or tomorrow.":"Coming up: "+android.text.TextUtils.join(", ",l.size()>5?l.subList(0,5):l)+".",false);}}
    else if(a.equals("briefing"))later();
    else if(a.equals("health")){final String w=r.value.toLowerCase(Locale.ROOT);final boolean u=Speech.urdu(r.reply)||Speech.urdu(r.heard);new Thread(){public void run(){final String s=Guard.answer(getApplicationContext(),w,u);h.post(new Runnable(){public void run(){if(dead)return;own=true;say(s,false);}});}}.start();}
    else if(a.equals("diagnostics"))new Thread(){public void run(){final String s=Diag.run(VoiceActivity.this);h.post(new Runnable(){public void run(){if(!dead)say(s,false);}});}}.start();
    else if(a.equals("protocol_run"))runProtocol(r.value);
    else if(a.equals("protocol_save")){org.json.JSONArray l=Protocols.all(this);int n=0;try{n=Protocols.put(l,r.value,r.steps);}catch(org.json.JSONException e){}if(n==0)say("I couldn't turn that into a protocol. Tell me its name and what it should do.",false);else{Protocols.save(this,l);org.json.JSONObject x=l.optJSONObject(l.length()-1);say(x.optString("name")+" protocol saved: "+Protocols.describe(x)+".",false);}}
    else if(a.equals("protocol_delete")){org.json.JSONArray l=Protocols.all(this);boolean ok=Protocols.remove(l,r.value);if(ok)Protocols.save(this,l);say(ok?"Protocol deleted.":"I don't have a protocol called "+r.value+".",false);}
    else if(a.equals("message"))message(r.value,r.note);
    else if(a.equals("ultron"))ultron(r.value);
    else if(a.equals("pc_power"))pcPower(r.value);
    else if(a.equals("emergency"))emergency();
    else if(a.equals("note_clear")){p.edit().remove("notes").apply();say("All notes cleared.",false);}
    else say(or(r.reply,"Sorry, I have no answer for that."),false);
  }
  private void clock(Intent i,String ok){try{startActivity(i.putExtra(AlarmClock.EXTRA_SKIP_UI,true));say(ok,true);}catch(RuntimeException e){log("Clock: "+e.getClass().getSimpleName());say("Your clock app didn't accept that.",false);}}
  /** Frees the watch audio, then hands over to another app. */
  private void leave(Intent i,String note){leave(Collections.singletonList(i),-1,note);}
  private void leave(final List<Intent> l,final int key,String note){
    h.removeCallbacks(fillStart);h.removeCallbacks(fillStill);h.removeCallbacks(tick);stopFill();status.setText(note);lastReply=note;link.release();
    h.postDelayed(new Runnable(){public void run(){for(Intent i:l)try{startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){log("Open failed: "+e.getClass().getSimpleName());lastReply="Your phone blocked that.";}if(key>=0)press(key);finish();}},500);
  }
  private void press(final int k){final AudioManager m=(AudioManager)getApplicationContext().getSystemService(AUDIO_SERVICE);new Handler(Looper.getMainLooper()).postDelayed(new Runnable(){public void run(){m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,k));m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,k));}},900);}

  // ---- protocols
  private void runProtocol(String name){
    final org.json.JSONObject p=Protocols.find(Protocols.all(this),name);if(p==null){String n=Protocols.names(Protocols.all(this));say("I don't have a protocol called "+name+"."+(n.isEmpty()?"":" You have: "+n+"."),false);return;}
    log("Protocol "+p.optString("name"));busy=true;status.setText(p.optString("name")+" protocol");final List<Brain.Reply> s=new ArrayList<Brain.Reply>();org.json.JSONArray a=p.optJSONArray("steps");for(int i=0;i<a.length();i++)s.add(Brain.step(a.optJSONObject(i)));
    new Thread(){public void run(){
      final String[] t=new String[s.size()];for(int i=0;i<t.length;i++){Brain.Reply r=s.get(i);if(r.action.equals("briefing"))t[i]=Day.briefing(VoiceActivity.this);else if(r.action.equals("diagnostics"))t[i]=Diag.run(VoiceActivity.this);
        else if(r.action.equals("weather"))try{SharedPreferences q=Store.p(VoiceActivity.this);t[i]=q.contains("lat")?"It's "+Math.round(Brain.sky(q.getFloat("lat",0),q.getFloat("lon",0))[0])+" degrees outside.":"I don't know where you are for the weather.";}catch(Exception e){t[i]="I couldn't get the weather.";}}
      h.post(new Runnable(){public void run(){if(dead)return;final List<Intent> later=new ArrayList<Intent>();int key=-1;StringBuilder o=new StringBuilder(p.optString("name")+" protocol, TJ.");
        for(int i=0;i<t.length;i++){Brain.Reply r=s.get(i);String x;if(r.action.startsWith("media_")){key=mediaKey(r.action);continue;}try{x=t[i]!=null?t[i]:quietly(r,later);}catch(RuntimeException e){log("Step "+r.action+": "+e.getClass().getSimpleName());x="I couldn't do the "+r.action.replace('_',' ')+" step.";}if(!x.isEmpty())o.append(' ').append(x);}
        final int k=key;if(later.isEmpty()&&k<0){say(o.toString(),true);return;}onEnd=new Runnable(){public void run(){leave(later,k,p.optString("name")+" protocol is running.");}};say(o.toString(),true);}});
    }}.start();
  }
  private static int mediaKey(String a){return a.equals("media_next")?KeyEvent.KEYCODE_MEDIA_NEXT:a.equals("media_previous")?KeyEvent.KEYCODE_MEDIA_PREVIOUS:KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;}
  /** Does one protocol step and returns what to say about it. Screens that open are collected for the end. */
  private String quietly(Brain.Reply r,List<Intent> later){
    String a=r.action;Locale en=Locale.ENGLISH;SharedPreferences p=Store.p(this);
    if(a.startsWith("torch_"))return torch(a.endsWith("on"))?"":"The flashlight didn't work.";
    if(a.equals("volume")){am.setStreamVolume(AudioManager.STREAM_MUSIC,Math.round(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)*Math.max(0,Math.min(100,r.number))/100f),0);return "";}
    if(a.equals("timer")){if(r.number<1||r.number>86400)return "";startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,r.number).putExtra(AlarmClock.EXTRA_MESSAGE,"Wrist AI").putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Timer requested.";}
    if(a.equals("alarm")){if(r.number<0||r.number>23||r.number2<0||r.number2>59)return "";startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR,r.number).putExtra(AlarmClock.EXTRA_MINUTES,r.number2).putExtra(AlarmClock.EXTRA_MESSAGE,or(r.value,"Wrist AI")).putExtra(AlarmClock.EXTRA_SKIP_UI,true));return "Alarm requested.";}
    if(a.equals("open_app")){Intent i=app(r.value);if(i==null)return "I couldn't find "+r.value+".";later.add(i);return "";}
    if(a.equals("play_music")){later.add(new Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH").putExtra("android.intent.extra.focus","vnd.android.cursor.item/*").putExtra(SearchManager.QUERY,r.value));return "";}
    if(a.equals("note_add")){if(!r.value.isEmpty())p.edit().putString("notes",p.getString("notes","")+r.value.replace('\n',' ')+"\n").apply();return "";}
    if(a.equals("task_add")){if(!r.value.isEmpty())try{org.json.JSONArray l=Day.tasks(this);Books.addTask(l,r.value,Books.goodDate(r.note)?r.note:Day.today(),System.currentTimeMillis(),Books.hhmm(r.number),r.number2==1);Day.tasks(this,l);}catch(org.json.JSONException e){}return "";}
    if(a.equals("task_list")){List<org.json.JSONObject> l=Books.open(Day.tasks(this),Day.today());return l.isEmpty()?"No tasks left today.":"Left for today: "+Books.names(l)+".";}
    if(a.equals("events")){long n=System.currentTimeMillis();List<String> l=Day.lines(this,n,Books.at(n,1,0));return l.isEmpty()?"Your calendar is clear.":"On your calendar: "+android.text.TextUtils.join(", ",l)+".";}
    if(a.equals("time"))return "It's "+new SimpleDateFormat("h:mm a",en).format(new Date())+".";
    if(a.equals("date"))return "Today is "+new SimpleDateFormat("EEEE, d MMMM",en).format(new Date())+".";
    if(a.equals("battery"))return "Phone at "+((BatteryManager)getSystemService(BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)+" percent.";
    if(a.startsWith("announce_")){announce(a.endsWith("on"));return a.endsWith("on")?"Alerts on.":"Alerts off.";}
    return a.equals("say")?r.value:"";
  }
  private void announce(boolean on){SharedPreferences.Editor e=Store.p(this).edit();for(String k:new String[]{"calls","whatsapp","sms","mail","chat"})e.putBoolean("say_"+k,on);e.putBoolean("places",on).apply();}
  private Intent app(String name){
    String q=name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");if(q.isEmpty())return null;PackageManager m=getPackageManager();ResolveInfo best=null;int bs=0;
    for(ResolveInfo x:m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)){String l=x.loadLabel(m).toString().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]","");if(l.isEmpty())continue;int s=l.equals(q)?3:l.startsWith(q)?2:l.contains(q)||l.length()>3&&q.contains(l)?1:0;if(s>bs){bs=s;best=x;}}
    return best==null?null:m.getLaunchIntentForPackage(best.activityInfo.packageName);
  }
  private String[] contact(String v){
    String[] o=null;if(v.trim().isEmpty()||checkSelfPermission("android.permission.READ_CONTACTS")!=0)return null;
    try{Cursor c=getContentResolver().query(Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI,Uri.encode(v)),new String[]{"display_name","data1"},null,null,null);
      if(c!=null){while(c.moveToNext()){String n=c.getString(0);if(n==null||c.getString(1)==null)continue;if(o==null||n.equalsIgnoreCase(v))o=new String[]{n,c.getString(1)};if(n.equalsIgnoreCase(v))break;}c.close();}}catch(RuntimeException e){log("Contacts: "+e.getClass().getSimpleName());}
    return o;
  }
  private void message(final String who,final String text){
    if(who.isEmpty()||text.isEmpty()){say(who.isEmpty()?"Who should I send it to?":"What should the message say?",false);return;}
    final String m=Ears.match(who);
    if(m!=null){ask("To "+m+": "+text+". Should I send it?","Okay, not sent.",new Runnable(){public void run(){boolean ok=Ears.reply(VoiceActivity.this,who,text);log("Message "+(ok?"handed to the app":"failed"));say(ok?"Sent, TJ.":"That chat is no longer open for replies. Try after they write again.",false);}});return;}
    final String[] c=contact(who);if(c==null){say("I couldn't find "+who+" in your chats or contacts.",false);return;}
    String n=null;for(String r:new String[]{((android.telephony.TelephonyManager)getSystemService(TELEPHONY_SERVICE)).getNetworkCountryIso(),"pk"})if(n==null&&r!=null&&!r.isEmpty())n=android.telephony.PhoneNumberUtils.formatNumberToE164(c[1],r.toUpperCase(Locale.ROOT));
    if(n==null){say("I can't use that contact's number for WhatsApp.",false);return;}final Uri u=Uri.parse("https://wa.me/"+n.substring(1)+"?text="+Uri.encode(text));
    ask(c[0]+" hasn't written recently, so I can only prepare it. Should I open WhatsApp with the message ready?","Okay, not sent.",new Runnable(){public void run(){leave(new Intent(Intent.ACTION_VIEW,u),"Message to "+c[0]+" is ready on your phone. Tap send.");}});
  }
  private void emergency(){
    String bad=Sos.problem(this);if(bad!=null){say(bad+" To get help now, call your local emergency number.",false);return;}
    say("Emergency. I will text your location in a few seconds. Tap the watch again to cancel.",true);sos=true;h.postDelayed(fireSos,12000);
  }
  private void pcPower(String v){
    SharedPreferences p=Store.p(this);if(p.getString("pcHost","").isEmpty()||p.getString("pcKey","").isEmpty()){say("Connect your PC in Wrist AI settings first.",false);return;}
    final String w=Pc.power(v);if(w.isEmpty()){say("Should I shut down, restart, sleep or lock the PC?",false);return;}
    Runnable go=new Runnable(){public void run(){busy=true;status.setText("Calling your PC");new Thread(){public void run(){final String[] r=Pc.power(getApplicationContext(),w);
      h.post(new Runnable(){public void run(){if(dead)return;busy=false;log("PC "+w+(r[1].isEmpty()?" failed: "+r[0]:" sent"));say(r[0],false);}});}}.start();}};
    if(w.equals("lock")||w.equals("cancel"))go.run();else ask(Pc.powerAsk(w)+" Say yes to go ahead.","Okay, the PC stays on.",go);
  }
  private void ultron(final String job){
    final SharedPreferences p=Store.p(this);if(p.getString("pcHost","").isEmpty()||p.getString("pcKey","").isEmpty()){say("Connect Ultron in Wrist AI settings first.",false);return;}if(job.isEmpty()){say("What should Ultron do?",false);return;}
    ask("Job for Ultron: "+job+". Should I start it?","Okay, not started.",new Runnable(){public void run(){busy=true;status.setText("Calling your PC");
      new Thread(){public void run(){String id="",e="";try{id=Pc.send(p.getString("pcHost",""),p.getString("pcKey",""),new org.json.JSONObject().put("do","run").put("text",job)).getString("id");}catch(java.io.IOException x){e=x instanceof java.net.ConnectException||x instanceof java.net.SocketTimeoutException||x instanceof java.net.UnknownHostException||x.getMessage()==null?"I can't reach your PC. Is it on, and is the Ultron script running?":x.getMessage();}catch(Exception x){e="The PC sent an answer I couldn't read.";}
        final String i=id,er=e;h.post(new Runnable(){public void run(){if(dead)return;log("Ultron job "+(er.isEmpty()?"started":"failed: "+er));if(er.isEmpty())Hub.ultronStarted(VoiceActivity.this,i);say(er.isEmpty()?"Ultron is on it. I'll tell you when it's done.":er,er.isEmpty());}});}}.start();}});
  }
  private void later(){new Thread(){public void run(){final String s=Day.briefing(VoiceActivity.this)+Guard.morning(getApplicationContext());h.post(new Runnable(){public void run(){if(dead)return;own=true;say(s,false);}});}}.start();}
  private void prepareCall(String v){
    if(checkSelfPermission("android.permission.CALL_PHONE")!=0){say("Allow calls and contacts in the Wrist AI app first.",true);return;}
    String n=v.replaceAll("[\\s()-]","");
    if(n.matches("\\+?\\d{3,15}")){callName=v;callNumber=n;}
    else{
      if(checkSelfPermission("android.permission.READ_CONTACTS")!=0){say("Allow contacts in the Wrist AI app first.",true);return;}
      String[] f=contact(v);callName=f==null?"":f[0];callNumber=f==null?"":f[1];
      if(callNumber.isEmpty()){say("I couldn't find "+or(v,"that person")+" in your contacts.",false);return;}
    }
    final String num=callNumber,who=callName;ask("Should I call "+who+"?","Okay, I won't call.",new Runnable(){public void run(){log("Calling");leave(new Intent(Intent.ACTION_CALL,Uri.fromParts("tel",num,null)),"Calling "+who+".");}});
  }
  private boolean torch(boolean on){
    try{CameraManager m=(CameraManager)getSystemService(CAMERA_SERVICE);for(String id:m.getCameraIdList())if(Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))){m.setTorchMode(id,on);return true;}}catch(Exception e){log("Flashlight: "+e.getClass().getSimpleName());}return false;
  }
  private void findPhone(){
    h.removeCallbacks(fillStart);h.removeCallbacks(fillStill);h.removeCallbacks(tick);stopFill();status.setText("Here I am! Tap Close to stop");link.release();
    try{am.setStreamVolume(AudioManager.STREAM_ALARM,am.getStreamMaxVolume(AudioManager.STREAM_ALARM),0);Uri u=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);if(u==null)u=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
      ring=RingtoneManager.getRingtone(this,u);ring.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());ring.play();h.postDelayed(close,25000);
    }catch(RuntimeException e){ring=null;log("Ring failed");say("I couldn't ring the phone.",true);}
  }

  // ---- speaking
  public void onInit(int s){
    if(dead)return;
    if(s!=TextToSpeech.SUCCESS){ttsFailed=true;log("Text to speech failed");}
    else{ttsReady=true;tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){public void onStart(String i){}public void onDone(String i){d(i);}public void onError(String i){if(!i.startsWith("cue"))d(i);}
      private void d(final String i){if(i.startsWith("cue")){new java.io.File(getFilesDir(),i+".tmp").renameTo(new java.io.File(getFilesDir(),i+".wav"));return;}if(!i.startsWith("gap"))h.post(new Runnable(){public void run(){if(i.startsWith("file"))playFile(i.startsWith("file-end"));else spoken(i.startsWith("end"));}});}});}
    if(ttsReady)makeCues();
    if(pending!=null){String p=pending;pending=null;say(p,pendingEnd);}
  }
  /** The next answer holds health numbers: keep it out of the chat history sent to the AI, and out of notifications. */
  private boolean own,hush;
  private void say(final String t,final boolean end){
    if(dead)return;h.removeCallbacks(fillStart);h.removeCallbacks(fillStill);busy=true;reply.setText(t);lastReply=t;hush=own;
    if(!ttsReady&&!ttsFailed){pending=t;pendingEnd=end;return;}
    if(!history.isEmpty()&&history.get(history.size()-1)[0].equals("user")){history.add(new String[]{"assistant",own?"(told them, kept private on the phone)":t});while(history.size()>16)history.remove(0);Store.history(this,history);}own=false;
    if(ttsFailed){if(end&&onEnd!=null){Runnable r=onEnd;onEnd=null;r.run();return;}h.postDelayed(close,7000);return;}
    // The watch may have dropped the audio while the AI was thinking: open it again, then answer.
    if(viaWatch&&!Link.MODERN&&!link.up()){log("Watch audio dropped, reopening to answer");link.open(2500,new Link.Ready(){public void ready(boolean ok){if(!ok)log("Answering on the phone speaker");speak(t,end);}});}
    else speak(t,end);
  }
  private void speak(final String text,final boolean end){
    if(dead)return;String t=text;
    if(filler!=null&&!(viaWatch&&link.up()&&Link.MODERN)){afterFill=new Runnable(){public void run(){speak(text,end);}};return;}
    talking=true;status.setText("Speaking");orb.mode(OrbView.SPEAK);boolean w=viaWatch&&link.up(),ur=t.matches("(?s).*[\u0600-\u06FF].*");
    if(!Speech.apply(this,tts,t)){log((ur?"Urdu":"English")+" voice not installed");if(ur){status.setText("Install the Urdu voice in your phone's text-to-speech settings");h.postDelayed(close,9000);return;}}
    tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(w?AudioAttributes.USAGE_VOICE_COMMUNICATION:AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
    if(t.length()>3000)t=t.substring(0,3000);
    if(w&&Link.MODERN){java.io.File f=new java.io.File(getCacheDir(),"say.wav");if(tts.synthesizeToFile(t,null,f,(end?"file-end":"file-go")+System.nanoTime())==TextToSpeech.SUCCESS)return;log("Voice file failed, speaking directly");}
    tts.playSilentUtterance(200,TextToSpeech.QUEUE_FLUSH,"gap");
    if(tts.speak(t,TextToSpeech.QUEUE_ADD,null,(end?"end":"go")+System.nanoTime())!=TextToSpeech.SUCCESS){log("Speaking failed");h.postDelayed(close,7000);}
  }
  /** Plays the answer from our own app, pinned to the watch, instead of from the speech engine. */
  private boolean replayed;
  private void toPhone(boolean end){if(dead)return;log("Watch channel stayed closed, answering on the phone");viaWatch=false;phoneMic=true;link.release();speak(lastReply,end);}
  private void playFile(final boolean end){
    if(dead||!talking)return;final int before=link.drops();
    if(filler!=null){afterFill=new Runnable(){public void run(){playFile(end);}};return;}
    // Never talk into a closed channel: wait for it, and only if it stays shut use the phone.
    if(!link.connected()){awake(new Runnable(){public void run(){playFile(end);}},new Runnable(){public void run(){toPhone(end);}});return;}
    try{
      final MediaPlayer m=load(new java.io.File(getCacheDir(),"say.wav"),true);player=m;
      m.setOnCompletionListener(new MediaPlayer.OnCompletionListener(){public void onCompletion(MediaPlayer x){x.release();if(player==x){player=null;log("Answer played, watch channel "+(link.connected()?"open":"closed"));
        if(link.drops()!=before&&!replayed&&viaWatch){replayed=true;log("Channel dropped during the answer, saying it again");awake(new Runnable(){public void run(){playFile(end);}},new Runnable(){public void run(){replayed=false;toPhone(end);}});return;}
        replayed=false;spoken(end);}}});
      m.start();
    }catch(Exception e){log("Playing failed: "+e.getClass().getSimpleName());if(player!=null){player.release();player=null;}h.postDelayed(close,6000);}
  }
  /** Gives the watch channel a few seconds to come back. */
  private void awake(final Runnable then,final Runnable fail){final long t0=SystemClock.elapsedRealtime();h.post(new Runnable(){public void run(){if(dead)return;if(link.connected()){h.postDelayed(then,250);return;}if(SystemClock.elapsedRealtime()-t0>3200){fail.run();return;}h.postDelayed(this,100);}});}
  private Runnable onEnd;
  private void spoken(boolean end){
    if(sos)return;
    if(dead||!talking)return;busy=false;talking=false;
    if(end&&onEnd!=null){Runnable r=onEnd;onEnd=null;busy=true;r.run();return;}
    if(end||hidden){finish();return;}
    if(viaWatch&&link.ended()&&!phoneMic){awake(new Runnable(){public void run(){listen();}},new Runnable(){public void run(){log("Watch ended the session");finish();}});return;}
    h.postDelayed(new Runnable(){public void run(){listen();}},200);
  }

  /** Leaves the answer as a notification, which GloryFit can show on the watch. */
  private void post(String t){
    try{NotificationManager m=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);Notification.Builder b;
      if(Build.VERSION.SDK_INT>=26){Class<?> k=Class.forName("android.app.NotificationChannel");Object ch=k.getConstructor(String.class,CharSequence.class,int.class).newInstance("answers","Answers",3);
        k.getMethod("setSound",Uri.class,AudioAttributes.class).invoke(ch,null,null);NotificationManager.class.getMethod("createNotificationChannel",k).invoke(m,ch);b=Notification.Builder.class.getConstructor(Context.class,String.class).newInstance(this,"answers");}
      else b=new Notification.Builder(this);
      m.notify((int)(System.currentTimeMillis()/1000),b.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Wrist AI").setContentText(t).setStyle(new Notification.BigTextStyle().bigText(t)).setAutoCancel(true).build());
    }catch(Exception e){log("Notification: "+e.getClass().getSimpleName());}
  }
  @Override protected void onStart(){super.onStart();hidden=false;}
  @Override protected void onStop(){super.onStop();if(skipped||isChangingConfigurations()||isFinishing())return;hidden=true;
    h.postDelayed(new Runnable(){public void run(){if(hidden&&!busy&&ring==null&&!dead)finish();}},2500);}
  @Override protected void onDestroy(){
    dead=true;sos=false;if(!skipped)active=false;if(callWas>=0&&am!=null){try{am.setStreamVolume(AudioManager.STREAM_VOICE_CALL,callWas,0);}catch(RuntimeException e){}callWas=-1;}if(open==this)open=null;h.removeCallbacksAndMessages(null);if(player!=null)player.release();stopFill();if(rec!=null)rec.cancel();if(sr!=null)sr.destroy();if(tts!=null){tts.stop();tts.shutdown();}if(ring!=null)ring.stop();if(link!=null)link.close();
    if(!hush&&lastReply.length()>45&&Store.notify(this))post(lastReply);
    super.onDestroy();
  }
}
