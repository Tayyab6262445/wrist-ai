package com.alphabyte.wristai;
import android.media.*;import android.os.*;
/** Opens the mic, waits for real sound to arrive (a new Bluetooth channel starts with pure zeros), then records one sentence. */
final class Recorder extends Thread {
  interface Out{void maybe(byte[] wav);void resumed();void ready(int ms,String route);void level(float v,boolean speaking);void result(int state,byte[] wav,String route);}
  private final AudioDeviceInfo dev;private final boolean watch;private final Out out;private volatile boolean stop;private final Handler h=new Handler(Looper.getMainLooper());
  private final int pause,steady;
  /** steadyMs: how long sound must flow before we trust a newly opened channel. */
  Recorder(AudioDeviceInfo d,boolean w,int pauseMs,int steadyMs,Out o){steady=Math.max(3,steadyMs/20);pause=pauseMs/20;dev=d;watch=w;out=o;}
  void cancel(){stop=true;}
  private volatile boolean go;
  /** Called when the spoken cue has finished; only then does the listening time start. */
  void go(){go=true;}
  private static String name(AudioDeviceInfo d){return d==null?"unknown":d.getType()==Link.SCO?"watch":d.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC?"phone":"type "+d.getType();}
  private void post(final Runnable r){h.post(new Runnable(){public void run(){if(!stop)r.run();}});}
  public void run(){
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
    AudioRecord r=null;int st=Vad.DEAD;byte[] wav=null;String route="no";
    try{
      int min=AudioRecord.getMinBufferSize(Vad.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
      // For Bluetooth, only the voice-communication source reaches the watch mic; the others quietly use the phone.
      r=new AudioRecord(watch&&Link.MODERN?MediaRecorder.AudioSource.VOICE_COMMUNICATION:MediaRecorder.AudioSource.VOICE_RECOGNITION,Vad.RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(min*2,Vad.RATE*2));
      if(r.getState()==AudioRecord.STATE_INITIALIZED){
        if(dev!=null)r.setPreferredDevice(dev);r.startRecording();
        Vad v=new Vad();v.pause=pause;short[] f=new short[Vad.FRAME];int got=0,n=0,alive=0,skip=-1;final long t0=SystemClock.elapsedRealtime();long last=t0,readyAt=0;
        while(!stop){
          int k=r.read(f,got,f.length-got,AudioRecord.READ_NON_BLOCKING);if(k<0)break;got+=k;long now=SystemClock.elapsedRealtime(),t=now-t0;
          if(k>0)last=now;else SystemClock.sleep(6);
          if(skip>=0&&now-last>2500)break;
          if(skip<0){
            if(t>(watch?8500:2500))break;
          }
          if(got<f.length)continue;got=0;
          if(skip<0){
            boolean any=false;for(short s:f)if(s!=0){any=true;break;}
            alive=any?alive+1:0;
            if(alive>=steady){route=name(r.getRoutedDevice());if(watch&&!route.equals("watch")){alive=0;continue;}
              skip=14;readyAt=SystemClock.elapsedRealtime();final int ms=(int)t;final String ro=route;post(new Runnable(){public void run(){out.ready(ms,ro);}});}
            continue;
          }
          if(!go&&now-readyAt<8000)continue;   // our own voice cue
          if(skip>0){skip--;continue;}         // our own beep
          st=v.feed(f);
          if(n++%3==0){final float lv=v.level;final boolean sp=v.speaking();post(new Runnable(){public void run(){out.level(lv,sp);}});}
          if(st==Vad.HALF){st=Vad.WAIT;final byte[] w=v.wav();post(new Runnable(){public void run(){out.maybe(w);}});}
          if(v.resumed){v.resumed=false;post(new Runnable(){public void run(){out.resumed();}});}
          if(st!=Vad.WAIT)break;
        }
        if(st==Vad.WAIT)st=v.speaking()?Vad.DONE:Vad.DEAD;
        if(st==Vad.DONE)wav=v.wav();if(v.background()>0){Vad.heard=v.background();Vad.heardAt=System.currentTimeMillis();}if(skip>=0)route+=" mic ("+v.levels()+")";else route+=" mic";
      }
    }catch(RuntimeException e){st=Vad.DEAD;route=e.getClass().getSimpleName();}
    finally{if(r!=null){try{r.stop();}catch(RuntimeException e){}r.release();}}
    final int s=st;final byte[] w=wav;final String ro=route;
    post(new Runnable(){public void run(){out.result(s,w,ro);}});
  }
}
