package com.alphabyte.wristai;
import android.content.Context;import android.graphics.*;import android.view.View;import java.util.*;
/** Today's heart rate as a line. */
final class SparkView extends View {
  private final List<long[]> v;private final long from,to;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
  SparkView(Context c,List<long[]> l,long a,long b){super(c);v=l;from=a;to=b;p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeWidth(2.4f*c.getResources().getDisplayMetrics().density);}
  @Override protected void onDraw(Canvas c){long lo=300,hi=0;for(long[] x:v)if(x[0]>=from){lo=Math.min(lo,x[1]);hi=Math.max(hi,x[1]);}if(hi==0)return;if(hi-lo<20){hi+=10;lo-=10;}
    float pad=p.getStrokeWidth()*2,w=getWidth()-2*pad,h=getHeight()-2*pad,px=0,py=0;long pt=0;for(long[] x:v){if(x[0]<from)continue;float a=pad+w*(x[0]-from)/Math.max(1,to-from),b=pad+h*(hi-x[1])/(float)(hi-lo);p.setColor(0xFFFF4FA3);if(pt>0&&x[0]-pt<45*60000L)c.drawLine(px,py,a,b,p);else c.drawCircle(a,b,p.getStrokeWidth()*.6f,p);px=a;py=b;pt=x[0];}}
}
