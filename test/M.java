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
 String[] rr=Ride.alert("sinet.startup.inDriver",null,"Driver has arrived","White Alto, LEB 1234",false);ok(rr!=null&&rr[0].equals("arrived")&&rr[1].equals("TJ, your inDrive driver has arrived. White Alto, LEB 1234"),rr==null?"null":rr[1]);
 rr=Ride.alert("com.careem.acma",null,"Captain accepted","On the way, 4 min away",false);ok(rr!=null&&rr[0].equals("coming")&&rr[1].startsWith("TJ, Careem: your driver is on the way."),"careem coming");
 rr=Ride.alert("com.global.foodpanda.android",null,"Your rider is outside","",false);ok(rr!=null&&rr[1].equals("TJ, your foodpanda rider has arrived."),"food rider");
 rr=Ride.alert("x.y",null,"Ride cancelled","Your driver cancelled",false);ok(rr==null,"unknown app");rr=Ride.alert("x.y","inDrive","Your ride was canceled","",false);ok(rr!=null&&rr[1].equals("TJ, your inDrive ride was cancelled."),"label match and cancel");
 ok(Ride.alert("sinet.startup.inDriver",null,"Get 30% off","Driver has arrived promo",false)==null&&Ride.alert("com.ubercab",null,"Rate your trip","",false)==null&&Ride.alert("com.ubercab",null,"Thanks for riding","",false)==null,"ads and receipts ignored");
 ok(Ride.alert("sinet.startup.inDriver",null,"Driver has arrived","",true)[1].contains("ٹی جے"),"urdu ride");
 ok(Mind.welcomeLine("",new ArrayList<String>(),"",-1,0,false).equals("Welcome home, TJ. No tasks left today."),"welcome empty");
 ok(Mind.welcomeLine("Charge the watch",Arrays.asList("Pay bill","Call Ali","Gym","Read","Cook"),"9:00 PM Client call",70,2,false).equals("Welcome home, TJ. Charge the watch. 5 tasks left: Pay bill, Call Ali, Gym, 2 more. Next: 9:00 PM Client call. Rain is likely soon. 2 project problems need a look."),Mind.welcomeLine("Charge the watch",Arrays.asList("Pay bill","Call Ali","Gym","Read","Cook"),"9:00 PM Client call",70,2,false));
 ok(Mind.welcomeLine("",Arrays.asList("x"),"",0,0,true).startsWith("گھر میں خوش آمدید"),"welcome urdu");
 Vad.heardAt=0;ok(Vad.loudness(now)==0,"noise unknown");Vad.heard=10;Vad.heardAt=now;ok(Vad.loudness(now)==1,"quiet");Vad.heard=100;ok(Vad.loudness(now)==2,"normal");Vad.heard=800;ok(Vad.loudness(now)==3&&Vad.loudness(now+31*60000L)==0,"noisy, then stale");
 ok("full".equals(Books.charge(100,true,1,false,14))&&Books.charge(100,true,1,true,14)==null&&Books.charge(99,true,1,false,14)==null,"full once");
 ok(Books.charge(100,true,1,false,3)==null&&Books.charge(100,true,1,false,23)==null&&"full".equals(Books.charge(100,true,1,false,7)),"quiet at night");
 ok("early".equals(Books.charge(30,false,1,false,14))&&Books.charge(31,false,1,false,14)==null&&Books.charge(20,false,0,false,14)==null&&Books.charge(20,false,-1,false,14)==null,"unplugged early, only on the change");
 ok(Lines.charged(false).equals("TJ, your phone is fully charged.")&&Lines.unplugged(25,false).equals("TJ, the charger came out at 25 percent.")&&Lines.unplugged(25,true).contains("ٹی جے"),"charge lines");
 ok(Pc.power("shutdown").equals("shutdown")&&Pc.power("turn off my computer").equals("shutdown")&&Pc.power("PC band karo").equals("shutdown")&&Pc.power("cancel the shutdown").equals("cancel")&&Pc.power("don't shut down").equals("cancel"),"pc power words");
 ok(Pc.power("restart").equals("")&&Pc.power("sleep").equals("")&&Pc.power("lock it").equals("")&&Pc.power("").equals("")&&Pc.power(null).equals(""),"only shutdown for now");
 ok(Pc.powerAsk("shutdown").startsWith("Shut down your PC in one minute?")&&Pc.powerDone("shutdown").contains("cancel PC shutdown"),"pc power lines");
{JSONArray ta=new JSONArray();String tdy=Books.ymd(now),ydy=Books.ymd(now-86400000L);
  ta.put(new JSONObject().put("id",4).put("text","Pay bill").put("day",tdy).put("done",false)).put(new JSONObject().put("id",5).put("text","Gym").put("day",tdy).put("done",false).put("at",18*60))
    .put(new JSONObject().put("id",6).put("text","Old one").put("day",ydy).put("done",false)).put(new JSONObject().put("id",7).put("text","Done one").put("day",tdy).put("done",true));
  List<JSONObject> bd=Books.board(ta,tdy);ok(bd.size()==3&&bd.get(0).optInt("id")==6,"board: late first, done left out");
  ok(Books.boardText(bd).equals("1. Old one\n2. Pay bill\n3. Gym 6:00 PM"),Books.boardText(bd));
  JSONArray many=new JSONArray();for(int i=0;i<10;i++)many.put(new JSONObject().put("id",i).put("text","A very long task name that keeps going "+i).put("day",tdy).put("done",false));String mt=Books.boardText(Books.board(many,tdy));ok(mt.endsWith("\n+2 more")&&mt.split("\n")[0].length()<=32,"board cut: "+mt.split("\n")[0]);}
 ok(Books.doneNumber("done 2")==2&&Books.doneNumber("Done 2.")==2&&Books.doneNumber("2 done")==2&&Books.doneNumber("mark number 3 as done")==3&&Books.doneNumber("tick 4")==4&&Books.doneNumber("task one done")==1&&Books.doneNumber("2 ho gaya")==2&&Books.doneNumber("mark task number 3 done")==3&&Books.doneNumber("done ten")==10,"done numbers");
 ok(Books.doneNumber("2")==-1&&Books.doneNumber("done")==-1&&Books.doneNumber("call 2")==-1&&Books.doneNumber("set a timer for 2 minutes")==-1&&Books.doneNumber("someone is done")==-1&&Books.doneNumber(null)==-1&&Books.doneNumber("done 50")==-1,"not done numbers");
 System.out.println(n+" mind checks, "+f+" failed");System.exit(f==0?0:1);}}
