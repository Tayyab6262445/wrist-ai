package com.alphabyte.wristai;
import android.content.Context;import android.graphics.*;import android.os.SystemClock;import android.view.View;
/** Rings that react to your voice. */
final class OrbView extends View {
  static final int WAIT=0,LISTEN=1,THINK=2,SPEAK=3;private int mode;private float level,smooth;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final RectF r=new RectF();
  OrbView(Context c){super(c);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);}
  void mode(int m){mode=m;level=0;invalidate();}void level(float v){level=v;}
  @Override protected void onDraw(Canvas c){
    float t=(SystemClock.uptimeMillis()%600000)/1000f,cx=getWidth()/2f,cy=getHeight()/2f,b=Math.min(cx,cy)*.62f;
    float want=mode==LISTEN?level:mode==SPEAK?.35f+.25f*(float)Math.sin(t*9)*(float)Math.sin(t*3.7):.08f;smooth+=(want-smooth)*.25f;
    int col=mode==LISTEN?0xFFA8245B:mode==THINK?0xFFD6457E:mode==SPEAK?0xFFFCE8ED:0xFFC9AFBA;
    for(int i=0;i<4;i++){
      float q=b*(1+i*.11f+smooth*.35f*(i+1)/4);p.setColor(col);p.setAlpha(230-i*52);p.setStrokeWidth(b*(.045f-i*.008f));r.set(cx-q,cy-q,cx+q,cy+q);
      float sp=(mode==THINK?170:28)*(i%2==0?1:-1);c.drawArc(r,(t*sp+i*70)%360,mode==THINK?95:300,false,p);
    }
    postInvalidateOnAnimation();
  }
}
