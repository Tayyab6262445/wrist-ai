package com.alphabyte.wristai;
/** Small original bell sounds, made in code. */
final class Chime {
  static byte[] wav(boolean azan){
    double[] f=azan?new double[]{392,523.25,659.25}:new double[]{659.25,880};int step=azan?9600:2600,tail=azan?26000:7000,n=step*(f.length-1)+tail;double[] x=new double[n];
    for(int k=0;k<f.length;k++)for(int i=0;i<tail&&k*step+i<n;i++){double t=i/16000.0,e=Math.exp(-t*(azan?2.6:7))*Math.min(1,i/90.0);x[k*step+i]+=e*(Math.sin(2*Math.PI*f[k]*t)+.35*Math.sin(4*Math.PI*f[k]*t)*Math.exp(-t*3));}
    java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(44+n*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    b.putInt(0x46464952).putInt(36+n*2).putInt(0x45564157).putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(n*2);
    for(int i=0;i<n;i++)b.putShort((short)(Math.max(-1,Math.min(1,x[i]*.38))*32000*Math.min(1,(n-i)/800.0)));return b.array();
  }
}
