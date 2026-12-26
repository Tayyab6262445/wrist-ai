package com.alphabyte.wristai;
import android.content.*;import android.health.connect.*;import android.health.connect.datatypes.*;import android.os.OutcomeReceiver;import java.time.Instant;import java.util.*;import java.util.concurrent.*;
/** Reads what GloryFit shared with Android's own health store. Read only: it never writes there and never touches the watch. Android 14 and newer. */
final class Health {
  private static final Executor NOW=new Executor(){public void execute(Runnable r){r.run();}};
  private static final class Wait<R> implements OutcomeReceiver<R,HealthConnectException>{
    private final CountDownLatch l=new CountDownLatch(1);private R r;private HealthConnectException e;
    public void onResult(R x){r=x;l.countDown();}public void onError(HealthConnectException x){e=x;l.countDown();}
    R get()throws Exception{if(!l.await(12,TimeUnit.SECONDS))throw new TimeoutException();if(e!=null)throw e;return r;}}
  private static TimeInstantRangeFilter range(long a,long b){return new TimeInstantRangeFilter.Builder().setStartTime(Instant.ofEpochMilli(a)).setEndTime(Instant.ofEpochMilli(b)).build();}
  private static <T extends android.health.connect.datatypes.Record> List<T> all(HealthConnectManager m,Class<T> k,long a,long b,Body.Snap s)throws Exception{
    List<T> o=new ArrayList<T>();long page=-1;for(int i=0;i<40;i++){ReadRecordsRequestUsingFilters.Builder<T> q=new ReadRecordsRequestUsingFilters.Builder<T>(k).setTimeRangeFilter(range(a,b)).setPageSize(1000);if(page!=-1)q.setPageToken(page);
      Wait<ReadRecordsResponse<T>> w=new Wait<ReadRecordsResponse<T>>();m.readRecords(q.build(),NOW,w);ReadRecordsResponse<T> r=w.get();o.addAll(r.getRecords());page=r.getNextPageToken();if(page==-1)break;}
    for(T x:o)s.from.add(x.getMetadata().getDataOrigin().getPackageName());return o;}
  private static long steps(HealthConnectManager m,long a,long b)throws Exception{Wait<AggregateRecordsResponse<Long>> w=new Wait<AggregateRecordsResponse<Long>>();m.aggregate(new AggregateRecordsRequest.Builder<Long>(range(a,b)).addAggregationType(StepsRecord.STEPS_COUNT_TOTAL).build(),NOW,w);Long n=w.get().get(StepsRecord.STEPS_COUNT_TOTAL);return n==null?0:n;}
  private static boolean may(Context c,String p){return c.checkSelfPermission("android.permission.health."+p)==0;}
  private static void failed(Body.Snap s,Exception e){s.problem=e instanceof HealthConnectException&&((HealthConnectException)e).getErrorCode()==HealthConnectException.ERROR_SECURITY||e instanceof SecurityException?"permission":e.getClass().getSimpleName();}
  /** Call off the main thread. */
  static Body.Snap read(Context c,int days,long now,long midnight){
    Body.Snap s=new Body.Snap();s.at=now;HealthConnectManager m=(HealthConnectManager)c.getSystemService(Context.HEALTHCONNECT_SERVICE);if(m==null){s.problem="missing";return s;}long from=now-days*Body.DAY;
    if(may(c,"READ_HEART_RATE"))try{for(HeartRateRecord r:all(m,HeartRateRecord.class,from,now,s))for(HeartRateRecord.HeartRateSample x:r.getSamples())if(x.getBeatsPerMinute()>=30&&x.getBeatsPerMinute()<=230)s.heart.add(new long[]{x.getTime().toEpochMilli(),x.getBeatsPerMinute()});}catch(Exception e){failed(s,e);}
    if(may(c,"READ_SLEEP"))try{for(SleepSessionRecord r:all(m,SleepSessionRecord.class,from,now,s))s.sleep.add(new long[]{r.getStartTime().toEpochMilli(),r.getEndTime().toEpochMilli()});}catch(Exception e){failed(s,e);}
    if(may(c,"READ_OXYGEN_SATURATION"))try{for(OxygenSaturationRecord r:all(m,OxygenSaturationRecord.class,from,now,s)){double v=r.getPercentage().getValue();if(v>=50&&v<=100)s.oxygen.add(new long[]{r.getTime().toEpochMilli(),Math.round(v*10)});}}catch(Exception e){failed(s,e);}
    if(may(c,"READ_STEPS"))try{for(StepsRecord r:all(m,StepsRecord.class,from,now,s))s.steps.add(new long[]{r.getStartTime().toEpochMilli(),r.getEndTime().toEpochMilli(),r.getCount()});
      if(now>midnight)s.today=steps(m,midnight,now);Calendar y=Calendar.getInstance();y.setTimeInMillis(midnight);y.add(Calendar.DATE,-1);s.yesterday=steps(m,y.getTimeInMillis(),midnight);}catch(Exception e){failed(s,e);}
    s.sort();return s;
  }
}
