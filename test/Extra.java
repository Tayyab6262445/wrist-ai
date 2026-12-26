package com.alphabyte.wristai;
import java.util.*;import org.json.*;import java.nio.file.*;
class Extra{static void run()throws Exception{
int n=0,worst=0;if(!Files.exists(Paths.get("/tmp/adhan.txt")))System.out.println("prayer reference file missing, comparison skipped");else for(String l:Files.readAllLines(Paths.get("/tmp/adhan.txt"))){String[] a=l.split(",");long[] t=PrayerCalc.day(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),Double.parseDouble(a[3]),Double.parseDouble(a[4]),0,true);
 for(int i=0;i<6;i++){int d=(int)Math.abs(t[i]/60000-Long.parseLong(a[5+i])/60);worst=Math.max(worst,d);T.ok(d<=2,"prayer "+l+" #"+i+" off "+d);n++;}}System.out.println("prayer times compared: "+n+", worst difference "+worst+" min");
JSONArray ps=new JSONArray().put(new JSONObject().put("id","h").put("name","Home").put("lat",30.2).put("lon",71.47)).put(new JSONObject().put("id","o").put("name","Office").put("lat",30.23).put("lon",71.5));
PlaceLogic p=new PlaceLogic("{}");long m=60000,t=0;T.ok(p.update(ps,30.2001,71.4701,30,t)==0,"first silent");T.ok(p.update(ps,30.2,71.47,30,t+=3*m)==0,"still");T.ok(p.update(ps,30.215,71.485,40,t+=10*m)==0,"drive");
p=new PlaceLogic(p.s.toString());T.ok(p.update(ps,30.2302,71.5002,30,t+=5*m)==1&&p.place.getString("name").equals("Office"),"arrive");T.ok(p.update(ps,30.2315,71.5010,60,t+=5*m)==0,"wobble");T.ok(p.update(ps,30.2301,71.5,30,t+=5*m)==0,"no repeat");
T.ok(p.update(ps,30.25,71.52,30,t+=9*m)==0,"new0");T.ok(p.update(ps,30.2503,71.5203,40,t+=6*m)==0,"6min");T.ok(p.update(ps,30.2501,71.5201,40,t+=5*m)==2,"ask");T.ok(p.update(ps,30.25,71.52,40,t+=30*m)==0,"ask once");
T.ok(p.update(ps,30.2,71.47,30,t+=20*m)==1,"home");T.ok(p.update(ps,30.25,71.52,2000,t+=20*m)==0,"bad gps");T.ok(p.s.getString("in").equals("h"),"stay in");
for(int i=0;i<30;i++)T.ok(p.update(ps,30.3+i*.01,71.6,30,t+=3*m)==0,"driving never asks");
T.ok(Lines.tempSpeak(18,14.9,3,12)&&!Lines.tempSpeak(18,15.4,3,12)&&!Lines.tempSpeak(18,10,3,2)&&!Lines.tempSpeak(Double.NaN,10,3,12),"temp speak");T.ok(Lines.tempRemember(Double.NaN,10,3,12)&&Lines.tempRemember(18,17,3,2)&&!Lines.tempRemember(18,17,3,12),"temp remember");
T.ok(Lines.temp(3,-1,false).equals("TJ, the weather is changing. It went down from 3 to minus 1 degrees."),"temp text");T.ok(Brain.sky(30.15,71.52)[0]==12&&Double.isNaN(Brain.sky(30,71)[2]),"sky");
{long H=3600000L,d0=Books.at(System.currentTimeMillis(),0,0);String td=Books.ymd(d0),tm=Books.ymd(Books.at(d0,1,12));JSONArray a=new JSONArray();
int i1=Books.addTask(a,"Bill",td,d0+8*H),i2=Books.addTask(a,"Bank",tm,d0+8*H);T.ok(i1==1&&i2==2,"ids");
T.ok(Books.next(a,d0+8*H,2)==d0+9*H,"first at 9");T.ok(Books.dueNow(a,d0+8*H,2).isEmpty(),"not at 8");T.ok(Books.dueNow(a,d0+9*H,2).size()==1,"at 9");
a.getJSONObject(0).put("said",d0+9*H);T.ok(Books.next(a,d0+9*H+1,2)==d0+11*H,"then 11");T.ok(Books.dueNow(a,d0+10*H,2).isEmpty(),"not 10");
a.getJSONObject(0).put("said",d0+21*H);T.ok(Books.next(a,d0+21*H,2)==Books.at(d0,1,9),"night stops, tomorrow task next");
T.ok(Books.done(a,1,td,true)==1&&Books.dueNow(a,d0+11*H,2).isEmpty(),"done stops");T.ok(Books.done(a,-1,tm,true)==1&&Books.next(a,d0+9*H,2)==0,"all done");
JSONArray b=new JSONArray();Books.addTask(b,"x",td,d0+15*H+600000);T.ok(Books.next(b,d0+15*H+600001,2)==d0+17*H+600000,"added midday waits 2h");T.ok(Books.late(b,tm).size()==1,"late");T.ok(!Books.goodDate("2026-02-31")&&Books.goodDate("2026-12-27"),"date");
long nw=System.currentTimeMillis();
JSONArray c=new JSONArray();Books.addTask(c,"Call",td,d0+H,7*60+30,true);Books.addTask(c,"Gym",td,d0+H,18*60,false);Books.addTask(c,"Read",td,d0+H);
T.ok(Books.hhmm(1730)==1050&&Books.hhmm(0)==-1&&Books.hhmm(2460)==-1&&Books.hhmm(1299)==-1,"hhmm");T.ok(Books.clock(1050).equals("5:30 PM")&&Books.clock(0).equals("12:00 AM"),"clock");
T.ok(c.getJSONObject(0).optBoolean("star")&&!c.getJSONObject(2).has("at"),"star and no time");T.ok(Books.dueNow(c,d0+7*H+30*60000,2).size()==1,"timed task before 9 AM");
T.ok(Books.speakable(c,d0+9*H).size()==2,"evening task not read out in the morning");T.ok(!Books.dueNow(c,d0+17*H,2).contains(c.getJSONObject(1))&&Books.dueNow(c,d0+18*H,2).contains(c.getJSONObject(1)),"due at its time");
T.ok(Books.names(Books.open(c,td)).equals("Call at 7:30 AM, Gym at 6:00 PM, Read"),Books.names(Books.open(c,td)));
JSONArray l=new JSONArray();Books.addTask(l,"Late show",td,d0+8*H,23*60,false);T.ok(Books.dueNow(l,d0+23*H,2).size()==1&&Books.dueNow(l,d0+22*H,2).isEmpty(),"late time works after 10 PM");
JSONArray f=new JSONArray();Books.addTask(f,"Meet",tm,d0+8*H,15*60,false);T.ok(Books.next(f,d0+12*H,2)==Books.at(d0,1,15),"tomorrow at its time");
T.ok(Books.done(c,1,td,true)==1&&c.getJSONObject(0).optLong("doneAt")>0,"done time kept");
T.ok(Books.battery(20,false,0)==20&&Books.battery(18,false,20)==0&&Books.battery(9,false,20)==10&&Books.battery(8,false,10)==0&&Books.battery(5,true,0)==0,"battery");T.ok(Books.rain(70,12,nw,0)&&!Books.rain(70,2,nw,0)&&!Books.rain(70,12,nw,nw-H)&&!Books.rain(40,12,nw,0),"rain");
System.out.println(Lines.briefing(8,new double[]{12,0,21,8,60},Arrays.asList("3:00 PM Client call"),"Bill, Bank",1,false));}
{String key="abc123",host=System.getenv("PC_HOST");if(host!=null){JSONObject r=Pc.send(host,System.getenv("PC_KEY"),new JSONObject().put("do","run").put("text","list the files here; $(touch /tmp/pwned)"));String id=r.getString("id");for(int i=0;i<60;i++){r=Pc.send(host,System.getenv("PC_KEY"),new JSONObject().put("do","status").put("id",id));if(r.getString("state").equals("done"))break;Thread.sleep(500);}
System.out.println("ultron: "+r.getBoolean("ok")+" | "+r.getString("text").replace("\n"," ").substring(0,Math.min(90,r.getString("text").length())));T.ok(r.getString("state").equals("done"),"pc job");try{Pc.send(host,"wrong",new JSONObject().put("do","ping"));T.ok(false,"bad key accepted");}catch(java.io.IOException z){T.ok(z.getMessage().contains("refused the key"),"key msg");}T.ok(!new java.io.File("/tmp/pwned").exists(),"shell safe");}}
T.ok(Lines.kind("com.whatsapp","call").equals("calls")&&Lines.kind("com.whatsapp","msg").equals("whatsapp")&&Lines.kind("com.spotify.music","transport").equals(""),"kind");
T.ok(Lines.clean("Family 🎉 (3 messages)").equals("Family"),"clean "+Lines.clean("Family 🎉 (3 messages)"));T.ok(Lines.call("+92 300 1234567","Phone",false).contains("unknown"),"num");T.ok(Lines.call("Ali","WhatsApp",true).equals("ٹی جے، Ali کی واٹس ایپ کال آ رہی ہے۔"),"call ur");
T.ok(Brain.parse("{\"action\":\"place_save\",\"value\":\"Office\",\"note\":\"file le jao\"}","x").note.equals("file le jao"),"note");
}}
