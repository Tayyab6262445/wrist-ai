package com.alphabyte.wristai;
import android.bluetooth.*;import android.content.Context;import android.media.*;import android.os.*;import java.util.*;
/**
 * Audio channel to the watch.
 * Android 12+: we select the watch as communication device and keep a quiet stream running. On Android 17 the
 * channel exists only while a stream uses it, so nothing here waits for "connected" before streaming.
 * Older Android: ask for the channel, wait until it is connected.
 */
final class Link {
  interface Ready{void ready(boolean watch);}
  static final boolean MODERN=Build.VERSION.SDK_INT>=31;static final int SCO=AudioDeviceInfo.TYPE_BLUETOOTH_SCO;
  private final Context c;private final Handler h=new Handler(Looper.getMainLooper());final AudioManager am;
  private BluetoothHeadset hs;private BluetoothDevice dev;private Ready cb;private long t0;private int step,limit;private boolean closed,call,asked,vr;private Primer primer;
  private final boolean voice;
  Link(Context x){this(x,true);}
  /** Set while a call rings: borrow the open channel without switching the phone into call mode. */
  boolean gentle;
  /** voice=true opens the channel the way the watch's own voice button does. */
  Link(Context x,boolean v){voice=v;c=x;am=(AudioManager)x.getSystemService(Context.AUDIO_SERVICE);}
  boolean connected(){if(hs==null)return false;try{for(BluetoothDevice d:hs.getConnectedDevices())if(hs.isAudioConnected(d)){dev=d;return true;}}catch(SecurityException e){}return false;}
  boolean up(){return MODERN?primer!=null:connected();}
  /** True when the channel was really open earlier and is closed now: the user ended it on the watch. */
  boolean ended(){return !connected()&&(!MODERN||was);}
  void open(int maxMs,Ready r){
    cb=r;t0=SystemClock.elapsedRealtime();step=0;limit=maxMs;vr=false;BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
    if(a==null||MODERN&&c.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0||!a.isEnabled()){Store.log(c,"Bluetooth off or not allowed");done(false);return;}
    if(hs==null)a.getProfileProxy(c,new BluetoothProfile.ServiceListener(){
      public void onServiceConnected(int p,BluetoothProfile x){hs=(BluetoothHeadset)x;if(closed)drop();}
      public void onServiceDisconnected(int p){hs=null;}},BluetoothProfile.HEADSET);
    h.removeCallbacks(poll);h.post(poll);
  }
  /** Answers the watch's request, so it stays in voice mode. */
  void ack(){if(hs!=null)try{for(BluetoothDevice d:hs.getConnectedDevices())if(hs.startVoiceRecognition(d)){dev=d;vr=true;return;}}catch(SecurityException e){}}
  private final Runnable poll=new Runnable(){public void run(){
    if(closed||cb==null)return;long t=SystemClock.elapsedRealtime()-t0;
    if(!MODERN&&connected()){Store.log(c,"Watch audio ready in "+t+" ms");done(true);return;}
    if(hs!=null)try{
      if(hs.getConnectedDevices().isEmpty()){if(t>1200){Store.log(c,"No calling device connected. Is the watch's call Bluetooth paired?");done(false);return;}}
      else{
        if(step==0){step=1;if(voice){ack();Store.log(c,"Voice request "+(vr?"accepted":"not accepted"));}}
        if(MODERN){if(select()){
            // Voice request first, and no call mode yet: setting both at once made Android open neither for seconds.
            if(!voice&&!gentle)callMode();
            started=SystemClock.elapsedRealtime();gear=0;live=false;h.removeCallbacks(keep);h.post(keep);
            primer=new Primer(output());primer.start();if(voice)Store.log(c,"Watch selected in "+t+" ms");done(true);return;}}
        else if(step==1&&(!vr||t>1500)){step=2;call=true;am.setMode(AudioManager.MODE_IN_COMMUNICATION);am.startBluetoothSco();am.setBluetoothScoOn(true);}
      }
    }catch(SecurityException e){Store.log(c,"Bluetooth permission missing");done(false);return;}
    if(t>(MODERN?2500:limit)){Store.log(c,"Watch audio not offered by Android"+(MODERN?". Devices: "+types():""));done(false);return;}
    h.postDelayed(this,100);
  }};
  private void done(final boolean ok){final Ready r=cb;cb=null;if(r!=null)h.postDelayed(new Runnable(){public void run(){if(!closed)r.ready(ok);}},ok&&!MODERN?200:0);}
  private List<?> devices(){try{return (List<?>)AudioManager.class.getMethod("getAvailableCommunicationDevices").invoke(am);}catch(Exception e){return new ArrayList<Object>();}}
  private String types(){StringBuilder s=new StringBuilder();for(Object o:devices())s.append(((AudioDeviceInfo)o).getType()).append(' ');return s.toString();}
  private boolean select(){
    for(Object o:devices())if(((AudioDeviceInfo)o).getType()==SCO)try{asked=true;return Boolean.TRUE.equals(AudioManager.class.getMethod("setCommunicationDevice",AudioDeviceInfo.class).invoke(am,o));}
      catch(Exception e){Store.log(c,"Select failed: "+e.getClass().getSimpleName());return false;}
    return false;
  }
  private void callMode(){call=true;am.setMode(AudioManager.MODE_IN_COMMUNICATION);select();}
  private void askAgain(){
    if(hs!=null&&dev!=null)try{hs.stopVoiceRecognition(dev);}catch(SecurityException e){}vr=false;
    h.postDelayed(new Runnable(){public void run(){if(!closed&&primer!=null){ack();select();}}},120);
  }
  // ---- keeps the channel alive for the whole session
  private long started,lost,steady;private int gear,reopened,drops;private boolean live,was;
  /** The mic really delivers sound. */
  void live(){live=true;}
  int drops(){return drops;}
  private final Runnable keep=new Runnable(){public void run(){
    if(closed||primer==null||!MODERN)return;long now=SystemClock.elapsedRealtime(),t=now-started;boolean on=connected();
    if(voice&&!live&&!on){   // still opening: the voice request, again, then call mode, then once more
      if(gear==0&&t>1900){gear=1;Store.log(c,"No channel yet, asking the watch again");askAgain();}
      else if(gear==1&&t>4000){gear=2;Store.log(c,"Trying call mode");if(vr&&dev!=null)try{hs.stopVoiceRecognition(dev);}catch(SecurityException e){}vr=false;callMode();}
      else if(gear==2&&t>6200){gear=3;askAgain();}
    }
    if(on){if(!was||lost!=0)steady=now;was=true;lost=0;if(now-steady>6000)reopened=0;}
    else if(voice&&was){
      if(lost==0){lost=now;drops++;}
      if(reopened<2&&now-lost>350+reopened*2200){reopened++;Store.log(c,"Watch channel dropped, reopening ("+reopened+")");if(reopened==1&&!call){if(dev!=null)try{hs.stopVoiceRecognition(dev);}catch(SecurityException e){}vr=false;callMode();}else askAgain();}
    }
    h.postDelayed(this,200);
  }};
  AudioDeviceInfo output(){return find(AudioManager.GET_DEVICES_OUTPUTS,SCO);}
  AudioDeviceInfo mic(int type){return find(AudioManager.GET_DEVICES_INPUTS,type);}
  private AudioDeviceInfo find(int dir,int type){for(AudioDeviceInfo d:am.getDevices(dir))if(d.getType()==type)return d;return null;}
  void tone(int hz,int ms,double vol){
    if(primer!=null){primer.tone(hz,ms,vol);return;}
    try{final ToneGenerator g=new ToneGenerator(!MODERN&&connected()?AudioManager.STREAM_VOICE_CALL:AudioManager.STREAM_MUSIC,(int)(vol*200));g.startTone(ToneGenerator.TONE_PROP_BEEP,ms);h.postDelayed(new Runnable(){public void run(){g.release();}},ms+250);}catch(RuntimeException e){}
  }
  private void drop(){if(hs!=null){BluetoothAdapter.getDefaultAdapter().closeProfileProxy(BluetoothProfile.HEADSET,hs);hs=null;}}
  /** Frees the watch audio so music or a phone call can use it. */
  void release(){
    cb=null;h.removeCallbacks(poll);h.removeCallbacks(keep);if(primer!=null){primer.quit();primer=null;}
    if(MODERN){if(asked)try{AudioManager.class.getMethod("clearCommunicationDevice").invoke(am);}catch(Exception e){}asked=false;}
    else if(call){am.setBluetoothScoOn(false);am.stopBluetoothSco();}
    if(call){am.setMode(AudioManager.MODE_NORMAL);call=false;}
    if(vr&&hs!=null&&dev!=null)try{hs.stopVoiceRecognition(dev);}catch(SecurityException e){}
    was=false;
  }
  void close(){if(closed)return;release();closed=true;drop();}

  /** Plays silence (and our beeps) so Android keeps the watch channel open for the whole session. */
  private static final class Primer extends Thread {
    private final AudioDeviceInfo d;private volatile boolean stop;private volatile short[] next;
    Primer(AudioDeviceInfo x){d=x;}void quit(){stop=true;}
    void tone(int hz,int ms,double vol){short[] s=new short[16*ms];for(int i=0;i<s.length;i++)s[i]=(short)(32767*vol*Math.sin(2*Math.PI*hz*i/16000.0)*Math.min(1,Math.min(i,s.length-i)/80.0));next=s;}
    public void run(){
      AudioTrack t=null;
      try{
        int min=AudioTrack.getMinBufferSize(16000,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
        t=new AudioTrack(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),new AudioFormat.Builder().setSampleRate(16000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build(),Math.max(min,6400),AudioTrack.MODE_STREAM,AudioManager.AUDIO_SESSION_ID_GENERATE);
        if(d!=null)t.setPreferredDevice(d);t.play();short[] q=new short[320];
        while(!stop){short[] s=next;if(s!=null){next=null;if(t.write(s,0,s.length)<0)break;}else if(t.write(q,0,q.length)<0)break;}
      }catch(RuntimeException e){}finally{if(t!=null){try{t.pause();t.flush();}catch(RuntimeException e){}t.release();}}
    }
  }
}
