package com.alphabyte.wristai;
import java.io.*;import java.util.*;
/** Finds the start and end of speech in 16 kHz mono audio, whatever the mic's loudness. Pure Java. */
final class Vad {
  static final int RATE=16000,FRAME=320,WAIT=0,DONE=1,SILENT=2,DEAD=3,HALF=4;
  private final ArrayDeque<short[]> pre=new ArrayDeque<short[]>();private final List<short[]> keep=new ArrayList<short[]>();
  private final double[] first=new double[15];private double floor=-1;private int n,voiced,quiet,total,run,peak;private boolean on;
  /** True when you went on talking after HALF was reported. */
  boolean resumed;private boolean half;private int back;
  /** How long a pause may be before we decide you have finished, in 20 ms steps. */
  int pause=90;
  float level;
  boolean speaking(){return on;}
  private final double[] win=new double[75];private int wn;private double smooth,top,lo=1e9,hi;
  /** Numbers for the log: background level and voice level. */
  /** The background noise heard in the last voice session, for louder alerts in noisy places. */
  static volatile double heard=-1;static volatile long heardAt;
  double background(){return floor;}
  /** 0 not known or older than 30 minutes, 1 quiet, 2 normal, 3 noisy. */
  static int loudness(long now){if(heardAt==0||now-heardAt>30*60000L||heard<0)return 0;return heard<=30?1:heard>=300?3:2;}
  String levels(){return "background "+Math.round(floor)+", voice "+Math.round(top);}
  int feed(short[] f){
    double sum=0;for(short v:f){sum+=(double)v*v;peak=Math.max(peak,Math.abs((int)v));}
    double r=Math.sqrt(sum/f.length);level=(float)Math.min(1,r/Math.max(1200,peak*.5));
    smooth=n==0?r:smooth*.8+r*.2;win[wn++%win.length]=smooth;
    if(n<first.length){first[n]=r;if(n==first.length-1){double[] c=first.clone();Arrays.sort(c);floor=Math.max(4,Math.min(c[7],600));}}
    n++;
    // The quietest moment of the last 1.5 s is the real background, even if noise reduction hid it at first.
    if(floor>0&&wn>=win.length){double m=1e9;for(double w:win)m=Math.min(m,w);if(m>floor)floor+=(m-floor)*.2;}
    boolean loud=floor>0&&r>Math.max(floor*2.3,floor+35);
    if(floor>0&&!loud)floor=floor*.97+r*.03;
    if(!on){
      pre.add(f.clone());if(pre.size()>30)pre.poll();
      run=loud?run+1:Math.max(0,run-1);
      if(run>=5){on=true;keep.addAll(pre);voiced=run;total=quiet=0;top=smooth;lo=1e9;hi=0;}
      else if(n==75&&peak<=3)return DEAD;
      else if(n>=750)return SILENT;
      return WAIT;
    }
    keep.add(f.clone());total++;top=Math.max(top*.9985,smooth);
    if(total>10){lo=Math.min(lo,smooth);hi=Math.max(hi,smooth);}
    // Steady sound without the ups and downs of speech is a fan or a road, not you: keep waiting.
    if(total==70&&hi<lo*1.8&&n<700){on=false;keep.clear();pre.clear();run=0;floor=Math.max(floor,(lo+hi)/2);return WAIT;}
    if(loud&&r>top*.13){voiced++;if(half&&++back>=4){half=false;resumed=true;}quiet=0;}else quiet++;
    if(quiet>=pause||total>=2250)return voiced<9?SILENT:DONE;
    if(quiet==30&&pause>=45&&voiced>=12&&!half){half=true;back=0;return HALF;}
    return WAIT;
  }
  /** Speech as a WAV file, turned up when the mic is quiet. */
  byte[] wav(){
    int len=keep.size()*FRAME,pk=1;for(short[] f:keep)for(short v:f)pk=Math.max(pk,Math.abs((int)v));
    double g=Math.max(1,Math.min(20,22000.0/pk));byte[] b=new byte[44+len*2];
    s(b,0,"RIFF");i(b,4,36+len*2,4);s(b,8,"WAVEfmt ");i(b,16,16,4);i(b,20,1,2);i(b,22,1,2);i(b,24,RATE,4);i(b,28,RATE*2,4);i(b,32,2,2);i(b,34,16,2);s(b,36,"data");i(b,40,len*2,4);
    int p=44;for(short[] f:keep)for(short v:f){int x=(int)Math.max(-32768,Math.min(32767,v*g));b[p++]=(byte)x;b[p++]=(byte)(x>>8);}
    return b;
  }
  private static void s(byte[] b,int p,String t){for(int k=0;k<t.length();k++)b[p+k]=(byte)t.charAt(k);}
  private static void i(byte[] b,int p,int v,int c){for(int k=0;k<c;k++)b[p+k]=(byte)(v>>(8*k));}
}
