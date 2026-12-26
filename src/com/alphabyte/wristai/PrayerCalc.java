package com.alphabyte.wristai;
import java.util.*;
/** Prayer times from the sun's position. Pure Java. Order: Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha (epoch ms). */
final class PrayerCalc {
  static final String[] METHOD={"Karachi (Pakistan)","Muslim World League","Umm al-Qura (Makkah)","Egypt","North America (ISNA)"};
  private static final double[][] ANGLE={{18,18,0},{18,17,0},{18.5,0,90},{19.5,17.5,0},{15,15,0}};
  private static double sin(double d){return Math.sin(Math.toRadians(d));}private static double cos(double d){return Math.cos(Math.toRadians(d));}
  private static double fix(double a,double b){a=a-b*Math.floor(a/b);return a<0?a+b:a;}
  private static double[] sun(double jd){
    double D=jd-2451545,g=fix(357.529+.98560028*D,360),q=fix(280.459+.98564736*D,360),L=fix(q+1.915*sin(g)+.020*sin(2*g),360),e=23.439-.00000036*D;
    double ra=Math.toDegrees(Math.atan2(cos(e)*sin(L),cos(L)))/15;return new double[]{Math.toDegrees(Math.asin(sin(e)*sin(L))),q/15-fix(ra,24)};
  }
  private static double noon(double jd,double t){return fix(12-sun(jd+t)[1],24);}
  private static double angle(double jd,double a,double t,double lat,boolean before){
    double d=sun(jd+t)[0],x=(-sin(a)-sin(d)*sin(lat))/(cos(d)*cos(lat));double h=Math.toDegrees(Math.acos(x))/15;return noon(jd,t)+(before?-h:h);
  }
  private static double asr(double jd,double f,double t,double lat){double d=sun(jd+t)[0];return angle(jd,-Math.toDegrees(Math.atan(1/(f+Math.tan(Math.toRadians(Math.abs(lat-d)))))),t,lat,false);}
  static long[] day(int y,int m,int d,double lat,double lon,int method,boolean hanafi){
    int Y=y,M=m;if(M<=2){Y--;M+=12;}double A=Math.floor(Y/100.0),B=2-A+Math.floor(A/4);
    double jd=Math.floor(365.25*(Y+4716))+Math.floor(30.6001*(M+1))+d+B-1524.5-lon/360;double[] an=ANGLE[Math.max(0,Math.min(4,method))];
    double[] t={5,6,12,13,18,18};
    for(int k=0;k<3;k++){for(int i=0;i<6;i++)t[i]/=24;
      double n=t[2];t=new double[]{angle(jd,an[0],t[0],lat,true),angle(jd,.833,t[1],lat,true),noon(jd,n),asr(jd,hanafi?2:1,t[3],lat),angle(jd,.833,t[4],lat,false),an[2]>0?0:angle(jd,an[1],t[5],lat,false)};
      if(an[2]>0)t[5]=t[4]+an[2]/60;
      double night=fix(t[1]-t[4],24);   // far north or south: limit twilight to a share of the night
      double fp=night*an[0]/60;if(Double.isNaN(t[0])||t[1]-t[0]>fp)t[0]=t[1]-fp;
      if(an[2]==0){double ip=night*an[1]/60;if(Double.isNaN(t[5])||t[5]-t[4]>ip)t[5]=t[4]+ip;}
    }
    GregorianCalendar c=new GregorianCalendar(TimeZone.getTimeZone("UTC"));c.clear();c.set(y,m-1,d);long[] o=new long[6];
    for(int i=0;i<6;i++)o[i]=Double.isNaN(t[i])?0:(c.getTimeInMillis()+Math.round((t[i]-lon/15+(i==2?1/60.0:0))*60)*60000L);
    return o;
  }
}
