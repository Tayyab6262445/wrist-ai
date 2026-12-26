package com.alphabyte.wristai;
import com.sun.net.httpserver.*;import java.net.*;import java.util.*;import org.json.*;
public class T{static int bad=0;static void ok(boolean b,String s){if(!b){bad++;System.out.println("FAIL "+s);}}
static int[] vad(double noise,double voice,int gapMs){Vad v=new Vad();Random r=new Random(3);int s=0,i=0;for(;i<2600&&s==0;i++){double t=i*20;boolean on=t>1000&&t<1800||t>1800+gapMs&&t<2800+gapMs;short[] f=new short[320];for(int k=0;k<320;k++)f[k]=(short)(r.nextGaussian()*noise+(on?voice*1.414*Math.sin(2*Math.PI*180*(i*320+k)/16000.0)*(0.6+0.4*Math.sin(t/60)):0));s=v.feed(f);if(s==Vad.HALF)s=0;}return new int[]{s,i*20,s==1?(v.wav().length-44)/32:0};}
// Watch-like: near silence at first, then steady background appears, 1.6 s of uneven speech from 2 s, background stays.
static int[] watch(double amb,double voice){Vad v=new Vad();v.pause=75;Random r=new Random(5);int s=0,i=0;for(;i<2600&&s==0;i++){double t=i*20,g=t<500?1:amb;boolean on=voice>0&&t>2000&&t<3600;double e=on?voice*Math.pow(Math.abs(Math.sin(t/130)),1.5):0;short[] f=new short[320];for(int k=0;k<320;k++)f[k]=(short)(r.nextGaussian()*g+e*1.4*Math.sin(2*Math.PI*170*(i*320+k)/16000.0));s=v.feed(f);if(s==Vad.HALF)s=0;}return new int[]{s,i*20,s==1?(v.wav().length-44)/32:0};}
public static void main(String[] x)throws Exception{
for(double[] c:new double[][]{{5,60},{15,150},{40,400},{150,1500},{300,1500},{600,4000}}){int[] r=vad(c[0],c[1],500);ok(r[0]==1&&r[2]>2200&&r[2]<5500,"vad "+Arrays.toString(c)+Arrays.toString(r));System.out.println("vad noise "+c[0]+" voice "+c[1]+" -> end "+r[1]+"ms, clip "+r[2]+"ms");}
{int[] r=vad(40,400,1400);ok(r[0]==1&&r[2]>4300,"pause "+Arrays.toString(r));System.out.println("1.4 s pause kept, clip "+r[2]+"ms");r=vad(100,0,0);ok(r[1]>=14900,"wait");System.out.println("waits "+r[1]+" ms for speech");}
for(double[] c:new double[][]{{60,500},{120,900},{250,2500},{20,150}}){int[] r=watch(c[0],c[1]);ok(r[0]==1&&r[1]<5700&&r[2]<4300,"watch "+Arrays.toString(c)+Arrays.toString(r));System.out.println("watch-like bg "+c[0]+" -> speech ends 3600, stopped "+r[1]+", clip "+r[2]);}
for(double a:new double[]{60,120,250})ok(watch(a,0)[0]==Vad.SILENT,"noise only "+a+Arrays.toString(watch(a,0)));
ok(vad(100,0,0)[0]==Vad.SILENT,"silent");ok(vad(0,0,0)[0]==Vad.DEAD,"dead");
HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);final List<String> log=new ArrayList<>();final String[] mode={""};
s.createContext("/",e->{String b=new String(e.getRequestBody().readAllBytes(),"UTF-8"),p=e.getRequestURI().getPath();log.add(p+" "+b);int code=200;String o;
 if(mode[0].equals("slow")&&p.contains("main"))try{Thread.sleep(6000);}catch(InterruptedException q){}
 if(p.contains("/search"))o="{\"results\":[{\"name\":\"Multan\",\"country\":\"Pakistan\",\"latitude\":30.2,\"longitude\":71.5}]}";else if(p.contains("/forecast"))o="{\"current\":{\"temperature_2m\":12},\"daily\":{}}";
 else if(mode[0].equals("busy")&&p.contains("main")){code=503;o="{}";}else if(mode[0].equals("quota")&&p.contains("main")){code=429;o="{}";}else if(mode[0].equals("think")&&b.contains("thinkingLevel")){code=400;o="{}";}
 else if(mode[0].equals("noaudio")&&b.contains("inlineData")){code=400;o="{}";}else if(mode[0].equals("key")){code=400;o="{\"error\":{\"message\":\"API key not valid.\"}}";}else if(mode[0].equals("nosearch")&&b.contains("google_search")){code=429;o="{}";}
 else if(p.endsWith("/chat/completions"))o="{\"choices\":[{\"message\":{\"content\":\"<think>{x}</think>```json\\n{\\\"action\\\":\\\"timer\\\",\\\"number\\\":300,\\\"reply\\\":\\\"Ok\\\"}```\"}}]}";
 else o="{\"candidates\":[{\"content\":{\"parts\":[{\"thought\":true,\"text\":\"hmm\"},{\"text\":\"{\\\"heard\\\":\\\"موسم\\\",\\\"action\\\":\\\"weather\\\",\\\"value\\\":\\\"Multan\\\",\\\"number\\\":0,\\\"reply\\\":\\\"**ok**\\\"}\"}]}}]}";
 byte[] z=o.getBytes("UTF-8");e.sendResponseHeaders(code,z.length);e.getResponseBody().write(z);e.close();});s.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());s.start();
String u="http://127.0.0.1:"+s.getAddress().getPort();Brain.weatherGeo=Brain.weatherApi=u;List<String[]> h=new ArrayList<>();h.add(new String[]{"user","a"});h.add(new String[]{"assistant","b"});
Brain b=new Brain(u+"/v1beta/openai","k","gemini-3-main",false);Brain.Reply r=b.decide(Brain.rules("now","Multan","","",false),h,null,"QUJD");
ok(r.action.equals("weather")&&r.heard.equals("موسم")&&r.value.equals("Multan")&&r.reply.equals("ok"),"parse");
JSONObject q=new JSONObject(log.get(0).substring(log.get(0).indexOf(' ')+1));ok(log.get(0).startsWith("/v1beta/models/gemini-3-main:generateContent"),"url");ok(q.getJSONArray("contents").getJSONObject(1).getString("role").equals("model"),"role");ok(q.getJSONArray("contents").getJSONObject(2).getJSONArray("parts").getJSONObject(0).getJSONObject("inlineData").getString("data").equals("QUJD"),"audio");
for(String m:new String[]{"busy","quota","think"}){mode[0]=m;b=new Brain(u+"/v1beta/openai","k","gemini-3-main",false);ok(b.decide("r",h,"hi",null).action.equals("weather"),m);ok(b.used.equals(m.equals("think")?"gemini-3-main":Brain.SPARE[0]),m+" used "+b.used);}
mode[0]="slow";Brain.READ_MS=-2500;long t0=System.nanoTime();b=new Brain(u+"/v1beta/openai","k","gemini-3-main",false);Brain.READ_MS=500-3000+3000;ok(b.decide("r",h,"hi",null).action.equals("weather")&&b.used.equals(Brain.SPARE[0]),"slow "+b.used);System.out.println("slow model skipped after "+(System.nanoTime()-t0)/1000000+" ms");Brain.READ_MS=8000;
mode[0]="";log.clear();b=new Brain(u+"/v1beta/openai","k","gemini-3-main",true);b.decide("r",h,"hi",null);ok(log.get(0).contains("flash-lite")&&log.get(0).contains("minimal"),"fast first");
mode[0]="noaudio";try{b.decide("r",h,null,"QQ");ok(false,"noaudio");}catch(Brain.AudioRefused e){}
mode[0]="key";try{b.decide("r",h,null,"QQ");ok(false,"key");}catch(java.io.IOException e){ok(e.getMessage().contains("key was refused"),"key msg");}
mode[0]="nosearch";ok(b.answer("news","",true,"now").length()>0,"nosearch");mode[0]="";ok(Brain.weather("Multan").contains("\"temperature_2m\":12"),"weather");
r=new Brain(u+"/v1","k","llama",true).decide("r",h,"five min timer",null);ok(r.action.equals("timer")&&r.number==300&&r.heard.equals("five min timer"),"openai");
String rj="{\"tag_name\":\"v6\",\"assets\":[{\"browser_download_url\":\"https://github.com/a/b/releases/download/v6/Wrist_AI.apk\"}]}";ok(Brain.release(rj,5)!=null&&Brain.release(rj,6)==null&&Brain.release(rj.replace("github.com","evil.com"),5)==null,"release");
mode[0]="";Extra.run();
ok(Brain.parse("plain answer","q").reply.equals("plain answer"),"plain");s.stop(0);System.out.println(bad==0?"ALL PASS":"FAILED "+bad);System.exit(0);}}
