package com.alphabyte.wristai;
import java.util.*;import org.json.*;
/** Remember this, place reminders, recaps, news headlines and tasks moving to the next day. */
public class M{static int n,f;static void ok(boolean b,String s){n++;if(!b){f++;System.out.println("FAIL "+s);}}
public static void main(String[] x)throws Exception{long now=System.currentTimeMillis(),D=86400000L;
 JSONArray m=new JSONArray();Mind.remember(m,"Passport is in the blue bag",now-D);Mind.remember(m,"Locker code is 4512",now);Mind.remember(m,"Car keys in the kitchen drawer",now);
 ok(Mind.recall(m,"where's my passport",3).get(0).optString("text").startsWith("Passport"),"recall passport");ok(Mind.recall(m,"what is my locker code",1).get(0).optString("text").contains("4512"),"recall code");
 ok(Mind.recall(m,"passports",1).size()==1,"plural");ok(Mind.recall(m,"where is it",3).isEmpty(),"no guessing on stop words");ok(Mind.recall(m,"",3).isEmpty(),"empty");
 ok("Car keys in the kitchen drawer".equals(Mind.forget(m,"car keys"))&&m.length()==2,"forget");ok(Mind.forget(m,"spaceship")==null&&m.length()==2,"forget nothing");
 JSONArray ps=new JSONArray("[{\"id\":\"a\",\"name\":\"Home\"},{\"id\":\"b\",\"name\":\"Office DHA\"},{\"id\":\"c\",\"name\":\"Gym\"}]");
 ok(Mind.place(ps,"home").optString("id").equals("a")&&Mind.place(ps,"my home").optString("id").equals("a")&&Mind.place(ps,"ghar").optString("id").equals("a"),"home");
 ok(Mind.place(ps,"office").optString("id").equals("b")&&Mind.place(ps,"daftar").optString("id").equals("b"),"office");ok(Mind.place(ps,"Mars")==null&&Mind.place(ps,"")==null,"unknown");
 JSONArray r=new JSONArray();Mind.addRem(r,"take the charger",ps.getJSONObject(0),true,now);Mind.addRem(r,"lock the door",ps.getJSONObject(0),true,now);Mind.addRem(r,"water plants",ps.getJSONObject(0),false,now);Mind.addRem(r,"bring towel",ps.getJSONObject(2),true,now);
 List<JSONObject> l=Mind.take(r,"a",true);ok(l.size()==2&&r.length()==2,"leave home takes two");ok(Mind.take(r,"a",true).isEmpty(),"once only");
 ok(Mind.spoken("Home",l,true,false).equals("TJ, you're leaving Home. Remember: take the charger. And lock the door."),Mind.spoken("Home",l,true,false));
 ok(Mind.spoken("Home",Mind.take(r,"a",false),false,false).equals("TJ, you've reached Home. Remember: water plants."),"arrive text");ok(Mind.spoken("Home",l,true,true).contains("ٹی جے"),"urdu");
 JSONArray rc=new JSONArray();rc.put(new JSONObject().put("t",now-9*D).put("day",Books.ymd(now-9*D)).put("text","old"));rc.put(new JSONObject().put("t",now-D).put("day",Books.ymd(now-D)).put("text","Shipped ERP"));rc.put(new JSONObject().put("t",now).put("day",Books.ymd(now)).put("text","Gym"));
 String w=Mind.week(rc,now);ok(w.contains("Shipped ERP")&&w.contains("Gym")&&!w.contains("old")&&w.split("\n").length==2,w);ok(Mind.week(new JSONArray(),now).isEmpty(),"empty week");
 String xml="<rss><channel><title>Top</title><item><title>Pakistan beat India by 5 wickets - Dawn News</title></item><item><title><![CDATA[Gold falls &amp; dollar steady in Karachi market - Geo]]></title></item><item><title>Pakistan beat India by 5 wickets - Dawn News</title></item><item><title>Short - X</title></item></channel></rss>";
 List<String> t=Mind.titles(xml,10);ok(t.size()==3&&t.get(0).equals("Pakistan beat India by 5 wickets")&&t.get(1).equals("Gold falls & dollar steady in Karachi market")&&t.get(2).equals("Short - X"),t.toString());ok(Mind.titles(xml,1).size()==1&&Mind.titles("junk",5).isEmpty(),"limits");
 ok(Mind.newsUrl("",false).endsWith("/rss?hl=en-PK&gl=PK&ceid=PK:en")&&Mind.newsUrl("pakistan cricket",true).contains("/rss/search?q=pakistan+cricket&hl=ur"),"urls");
 String td=Books.ymd(now),y=Books.ymd(now-D),y2=Books.ymd(now-2*D);JSONArray a=new JSONArray();Books.addTask(a,"Old",y2,now);Books.addTask(a,"Done old",y,now);Books.addTask(a,"Later",Books.ymd(now+3*D),now);a.getJSONObject(1).put("done",true);
 ok(Books.roll(a,td)==1&&a.getJSONObject(0).optString("day").equals(td)&&a.getJSONObject(0).optString("from").equals(y2),"unfinished task moves to today");
 ok(a.getJSONObject(1).optString("day").equals(y)&&a.getJSONObject(2).optString("day").equals(Books.ymd(now+3*D)),"done and future stay");ok(Books.roll(a,td)==0,"rolls once");
 ok(Books.roll(a,Books.ymd(now+D))==1&&a.getJSONObject(0).optString("from").equals(y2),"keeps the first day");
 long sun=Books.weekly(now,Calendar.SUNDAY,20*60);Calendar c=Calendar.getInstance();c.setTimeInMillis(sun);ok(sun>now&&sun-now<=7*D&&c.get(Calendar.DAY_OF_WEEK)==Calendar.SUNDAY&&c.get(Calendar.HOUR_OF_DAY)==20,"next Sunday 8 PM");
 ok(Mind.readFor("h","h","")==Boolean.FALSE&&Mind.readFor("h","","h")==Boolean.TRUE&&Mind.readFor("h","o","h")==Boolean.TRUE&&Mind.readFor("h","h","o")==Boolean.FALSE,"home switch");
 ok(Mind.readFor("h","h","h")==null&&Mind.readFor("h","o","")==null&&Mind.readFor(null,"h","")==null&&Mind.readFor("","","x")==null,"no change");
 System.out.println(n+" mind checks, "+f+" failed");System.exit(f==0?0:1);}}
