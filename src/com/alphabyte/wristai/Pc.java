package com.alphabyte.wristai;
import java.io.*;import java.util.Locale;import java.net.*;import java.nio.charset.StandardCharsets;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;import org.json.*;
/** Talks to wrist_ultron.py on your PC. Every message is signed with the shared key, so nobody else on the Wi-Fi can give it work. */
final class Pc {
  static String sign(String key,String s)throws Exception{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));StringBuilder o=new StringBuilder();for(byte b:m.doFinal(s.getBytes(StandardCharsets.UTF_8)))o.append(String.format("%02x",b&255));return o.toString();}
  static JSONObject send(String host,String key,JSONObject body)throws Exception{
    String b=body.toString(),t=System.currentTimeMillis()/1000+"."+Long.toHexString(new java.security.SecureRandom().nextLong());
    HttpURLConnection c=(HttpURLConnection)new URL("http://"+(host.contains(":")?host:host+":8765")+"/").openConnection();
    try{c.setConnectTimeout(5000);c.setReadTimeout(12000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("X-Stamp",t);c.setRequestProperty("X-Sign",sign(key,t+"\n"+b));
      OutputStream o=c.getOutputStream();o.write(b.getBytes(StandardCharsets.UTF_8));o.close();int code=c.getResponseCode();
      if(code==503)throw new IOException("Ultron is not installed on the PC, so only PC power works.");if(code==403)throw new IOException("The PC refused the key. Check it in Wrist AI, and that both clocks are right.");if(code==409)throw new IOException("Ultron is still busy with the last job.");if(code!=200)throw new IOException("The PC answered with error "+code+".");
      ByteArrayOutputStream r=new ByteArrayOutputStream();byte[] f=new byte[8192];int n;InputStream in=c.getInputStream();while((n=in.read(f))>0)r.write(f,0,n);return new JSONObject(new String(r.toByteArray(),StandardCharsets.UTF_8));
    }finally{c.disconnect();}
  }
  /** The power word in what TJ said: shutdown, restart, sleep, lock or cancel, or "" when unclear. */
  static String power(String v){String s=v==null?"":v.toLowerCase(Locale.ROOT);
    if(s.matches(".*(cancel|abort|stop|don't|dont|keep).*"))return "cancel";if(s.matches(".*(restart|reboot).*"))return "restart";if(s.matches(".*(sleep|suspend|hibernate).*"))return "sleep";
    if(s.matches(".*\\block.*"))return "lock";if(s.matches(".*(shut|turn off|switch off|power off|poweroff|\\boff\\b|band).*"))return "shutdown";return "";}
  static String powerAsk(String w){return w.equals("shutdown")?"Shut down your PC in one minute? Unsaved work will be lost.":w.equals("restart")?"Restart your PC in one minute? Unsaved work will be lost.":"Put your PC to sleep now?";}
  static String powerDone(String w){return w.equals("shutdown")?"Your PC will shut down in one minute. Say cancel PC shutdown to stop it.":w.equals("restart")?"Your PC will restart in one minute. Say cancel PC shutdown to stop it.":w.equals("sleep")?"Your PC is going to sleep.":w.equals("lock")?"Your PC is locked.":"PC shutdown cancelled.";}
  /** Sends the power job. Returns {what to say, "ok" or ""}. */
  static String[] power(android.content.Context c,String w){android.content.SharedPreferences p=Store.p(c);
    try{JSONObject r=send(p.getString("pcHost",""),p.getString("pcKey",""),new JSONObject().put("do","power").put("what",w));
      if(!w.equals(r.optString("done")))return new String[]{r.optString("error").isEmpty()?"Your PC script is out of date. Download the new wrist_ultron.py and start it again.":r.optString("error"),""};
      return new String[]{powerDone(w),"ok"};}
    catch(IOException x){return new String[]{x instanceof ConnectException||x instanceof SocketTimeoutException||x instanceof UnknownHostException||x.getMessage()==null?"I can't reach your PC. Is it on, and is the Wrist AI script running?":x.getMessage(),""};}
    catch(Exception x){return new String[]{"The PC sent an answer I couldn't read.",""};}}
}
