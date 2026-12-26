package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.os.*;import java.io.*;import java.net.*;import java.util.*;import org.json.*;
/**
 * Watches the owner's Vercel and Railway projects. A crashed, failed or paused project sounds a one-minute beep on the watch.
 * A payment problem gives a notification and a spoken alert. The tokens stay on this phone and only go to vercel.com and railway.com.
 */
final class Cloud {
  static String vercelApi="https://api.vercel.com",railwayApi="https://backboard.railway.com/graphql/v2";
  static final int EVERY_MIN=5;
  /** Something wrong with a project. loud: beep for a minute. key: the same problem is reported once until it goes away. */
  static final class Issue{final String key,text;final boolean loud;Issue(String k,String t,boolean l){key=k;text=t;loud=l;}public String toString(){return text;}}

  // ---- Vercel (pure parsing, tested off the phone)
  /** Projects from GET /v10/projects: paused projects, and projects whose newest production deployment failed. */
  static List<Issue> vercel(String json)throws JSONException{
    List<Issue> o=new ArrayList<Issue>();Object v=new JSONTokener(json).nextValue();
    JSONArray a=v instanceof JSONArray?(JSONArray)v:((JSONObject)v).optJSONArray("projects");if(a==null)return o;
    for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p==null)continue;String id=p.optString("id",p.optString("name")),name=p.optString("name","a project");
      if(p.optBoolean("paused",false))o.add(new Issue("vercel:"+id+":paused","Vercel project "+name+" is paused",true));
      JSONArray d=p.optJSONArray("latestDeployments");JSONObject best=null;
      if(d!=null)for(int k=0;k<d.length();k++){JSONObject x=d.optJSONObject(k);if(x==null||!"production".equals(x.optString("target")))continue;if(best==null||x.optLong("createdAt")>best.optLong("createdAt"))best=x;}
      if(best!=null&&"ERROR".equals(best.optString("readyState",best.optString("state"))))o.add(new Issue("vercel:"+id+":error:"+best.optString("uid",best.optString("id")),"Vercel project "+name+" failed to deploy",true));
    }
    return o;
  }

  // ---- Railway (pure parsing)
  static final String PROJECTS="query { projects { edges { node { id name services { edges { node { id name } } } } } } }";
  static final String DEPLOY="query d($input: DeploymentListInput!) { deployments(input: $input, first: 1) { edges { node { id status } } } }";
  /** {projectId, projectName, serviceId, serviceName} for every service. */
  static List<String[]> services(String json)throws JSONException{
    List<String[]> o=new ArrayList<String[]>();JSONObject d=new JSONObject(json).optJSONObject("data");if(d==null)return o;JSONObject ps=d.optJSONObject("projects");if(ps==null)return o;JSONArray e=ps.optJSONArray("edges");if(e==null)return o;
    for(int i=0;i<e.length();i++){JSONObject p=e.optJSONObject(i)==null?null:e.optJSONObject(i).optJSONObject("node");if(p==null)continue;JSONObject ss=p.optJSONObject("services");JSONArray se=ss==null?null:ss.optJSONArray("edges");if(se==null)continue;
      for(int k=0;k<se.length();k++){JSONObject s=se.optJSONObject(k)==null?null:se.optJSONObject(k).optJSONObject("node");if(s!=null)o.add(new String[]{p.optString("id"),p.optString("name"),s.optString("id"),s.optString("name")});}}
    return o;
  }
  /** The newest deployment of one service: an issue when it crashed or failed, otherwise null. */
  static Issue deployment(String json,String project,String service)throws JSONException{
    JSONObject d=new JSONObject(json).optJSONObject("data");if(d==null)return null;JSONObject ds=d.optJSONObject("deployments");JSONArray e=ds==null?null:ds.optJSONArray("edges");if(e==null||e.length()==0)return null;
    JSONObject n=e.optJSONObject(0).optJSONObject("node");if(n==null)return null;String st=n.optString("status");
    if(st.equals("CRASHED"))return new Issue("railway:"+n.optString("id")+":crashed","Railway service "+service+" in "+project+" has crashed",true);
    if(st.equals("FAILED"))return new Issue("railway:"+n.optString("id")+":failed","Railway service "+service+" in "+project+" failed to deploy",true);
    return null;
  }
  /** Railway answers errors inside the reply. A closed or unpaid workspace is reported as a payment issue. */
  static String trouble(String json){try{JSONArray e=new JSONObject(json).optJSONArray("errors");if(e==null||e.length()==0)return null;return e.optJSONObject(0)==null?"error":e.optJSONObject(0).optString("message","error");}catch(JSONException x){return "bad reply";}}
  static boolean unpaid(String message){String m=message.toLowerCase(Locale.ROOT);return m.contains("subscription")||m.contains("inactive")||m.contains("payment")||m.contains("billing")||m.contains("unpaid")||m.contains("past due");}

  // ---- payment emails (pure)
  /** "Vercel" or "Railway" when an email or notification from them is about a payment problem, otherwise null. */
  static String bill(String sender,String text){
    String s=sender==null?"":sender.toLowerCase(Locale.ROOT).trim(),t=text==null?"":text.toLowerCase(Locale.ROOT),all=s+" "+t;
    String who=s.contains("vercel")||t.contains("vercel")?"Vercel":s.equals("railway")||s.startsWith("railway ")||t.contains("railway.com")||t.contains("railway.app")?"Railway":null;if(who==null)return null;
    return all.matches("(?s).*(payment|invoice|past due|overdue|billing|card (was )?declined|declined|failed to charge|charge failed|unpaid|update your card|update your payment).*")?who:null;
  }

  // ---- the one-second beep pattern, looped for a minute
  static byte[] beep(){
    int n=16000;double[] x=new double[n];for(int i=0;i<n;i++){double t=i/16000.0;boolean on=t<.18||t>=.25&&t<.43;if(on){double e=Math.min(1,Math.min((t<.25?t:t-.25)*200,((t<.25?.18:.43)-t)*200));x[i]=e*(Math.sin(2*Math.PI*1046.5*t)*.8+Math.sin(2*Math.PI*2093*t)*.2);}}
    java.nio.ByteBuffer b=java.nio.ByteBuffer.allocate(44+n*2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
    b.putInt(0x46464952).putInt(36+n*2).putInt(0x45564157).putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000).putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(n*2);
    for(int i=0;i<n;i++)b.putShort((short)(x[i]*.6*32000));return b.array();
  }

  // ---- talking to Vercel and Railway
  private static String http(String url,String token,String body)throws IOException{
    HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(20000);c.setRequestProperty("Authorization","Bearer "+token);c.setRequestProperty("User-Agent","WristAI");
    if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");OutputStream o=c.getOutputStream();o.write(body.getBytes("UTF-8"));o.close();}
    int code=c.getResponseCode();InputStream in=code>=400?c.getErrorStream():c.getInputStream();String s="";
    if(in!=null){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] f=new byte[8192];int k;while((k=in.read(f))>0)b.write(f,0,k);in.close();s=b.toString("UTF-8");}
    if(code==401||code==403){if(body!=null&&trouble(s)!=null)return s;throw new IOException("token");}
    if(code>=400&&body==null)throw new IOException("http "+code);return s;
  }
  static List<Issue> vercelCheck(String token)throws IOException,JSONException{
    List<Issue> o=new ArrayList<Issue>(vercel(http(vercelApi+"/v10/projects?limit=100",token,null)));
    try{JSONArray t=new JSONObject(http(vercelApi+"/v2/teams?limit=20",token,null)).optJSONArray("teams");
      if(t!=null)for(int i=0;i<t.length();i++){String id=t.optJSONObject(i)==null?"":t.optJSONObject(i).optString("id");if(!id.isEmpty())o.addAll(vercel(http(vercelApi+"/v10/projects?limit=100&teamId="+URLEncoder.encode(id,"UTF-8"),token,null)));}}
    catch(IOException e){}catch(JSONException e){}
    return o;
  }
  static List<Issue> railwayCheck(String token)throws IOException,JSONException{
    List<Issue> o=new ArrayList<Issue>();String r=http(railwayApi,token,new JSONObject().put("query",PROJECTS).toString());String bad=trouble(r);
    if(bad!=null){if(unpaid(bad)){o.add(new Issue("railway:billing","Railway says your workspace is inactive. A payment may be pending.",false));return o;}throw new IOException("railway: "+bad);}
    for(String[] s:services(r)){String d=http(railwayApi,token,new JSONObject().put("query",DEPLOY).put("variables",new JSONObject().put("input",new JSONObject().put("projectId",s[0]).put("serviceId",s[2]))).toString());
      if(trouble(d)!=null)continue;Issue i=deployment(d,s[1],s[3]);if(i!=null)o.add(i);}
    return o;
  }

  // ---- running the check every few minutes
  static boolean on(Context c){SharedPreferences p=Store.p(c);return p.getBoolean("cloud",true)&&(!p.getString("vercelToken","").isEmpty()||!p.getString("railwayToken","").isEmpty());}
  static void plan(Context c){AlarmManager a=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);PendingIntent i=PendingIntent.getBroadcast(c,12,new Intent(c,Wake.class).setAction("cloud"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    if(on(c))a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+EVERY_MIN*60000L,i);else a.cancel(i);}
  private static volatile boolean busy;
  interface Done{void done(String summary);}
  /** Checks both services now. New problems sound the alarm once; a problem that clears can alarm again next time. */
  static void check(final Context x,final Done after){
    final Context c=x.getApplicationContext();plan(c);if(!on(c)||busy){if(after!=null)after.done(on(c)?"Already checking":"Add a Vercel or Railway token first");return;}busy=true;
    final PowerManager.WakeLock w=((PowerManager)c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"wristai:cloud");w.acquire(90000);
    new Thread(){public void run(){final StringBuilder sum=new StringBuilder();final List<Issue> all=new ArrayList<Issue>();List<String> failed=new ArrayList<String>();SharedPreferences p=Store.p(c);
      try{
        String vt=p.getString("vercelToken",""),rt=p.getString("railwayToken","");
        if(!vt.isEmpty())try{all.addAll(vercelCheck(vt));}catch(Exception e){failed.add("Vercel"+(e.getMessage()!=null&&e.getMessage().equals("token")?" (token not accepted)":""));Store.log(c,"Vercel check failed: "+e.getClass().getSimpleName());}
        if(!rt.isEmpty())try{all.addAll(railwayCheck(rt));}catch(Exception e){failed.add("Railway"+(e.getMessage()!=null&&e.getMessage().equals("token")?" (token not accepted)":""));Store.log(c,"Railway check failed: "+e.getClass().getSimpleName());}
        JSONArray seen;try{seen=new JSONArray(p.getString("cloudSeen","[]"));}catch(JSONException e){seen=new JSONArray();}Set<String> old=new HashSet<String>();for(int i=0;i<seen.length();i++)old.add(seen.optString(i));
        JSONArray keep=new JSONArray();final List<Issue> fresh=new ArrayList<Issue>();for(Issue i:all){keep.put(i.key);if(!old.contains(i.key))fresh.add(i);}
        // A service that could not be checked keeps its old problems, so a network hiccup does not alarm twice.
        for(String k:old)if(!contains(all,k)&&(failed.toString().contains("Vercel")&&k.startsWith("vercel:")||failed.toString().contains("Railway")&&k.startsWith("railway:")))keep.put(k);
        for(Issue i:all)sum.append(sum.length()>0?"\n":"").append(i.text);if(all.isEmpty())sum.append(failed.isEmpty()?"All projects running":"");
        if(!failed.isEmpty())sum.append(sum.length()>0?"\n":"").append("Could not check ").append(android.text.TextUtils.join(" and ",failed));
        p.edit().putString("cloudSeen",keep.toString()).putString("cloudState",sum.toString()).putLong("cloudAt",System.currentTimeMillis()).putInt("cloudBad",all.size()).apply();
        if(!fresh.isEmpty())new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){for(Issue i:fresh)raise(c,i);}});
      }finally{busy=false;if(w.isHeld())w.release();final String s=sum.toString();if(after!=null)new Handler(Looper.getMainLooper()).post(new Runnable(){public void run(){after.done(s);}});}
    }}.start();
  }
  private static boolean contains(List<Issue> l,String k){for(Issue i:l)if(i.key.equals(k))return true;return false;}
  /** Tells the owner: a notification always, then the minute-long beep for loud problems or a spoken line for the rest. */
  static void raise(Context c,Issue i){
    Store.log(c,"Project alert: "+i.text);Hub.note(c,"answers",70+Math.abs(i.key.hashCode()%20),i.text,HomeActivity.class);
    if(i.loud)Hub.siren(c,"TJ, "+i.text+".");else Hub.say(c,"TJ, "+i.text,Hub.INFO);
  }
  /** Called by Ears for every email or message: a Vercel or Railway payment problem is told once a day. */
  static void heard(Context c,String sender,String text){
    String who=bill(sender,text);if(who==null)return;SharedPreferences p=Store.p(c);if(System.currentTimeMillis()-p.getLong("bill"+who,0)<20*3600000L)return;p.edit().putLong("bill"+who,System.currentTimeMillis()).apply();
    raise(c,new Issue("bill:"+who,who+" sent an email about a payment. Please check your billing.",false));
  }
}
