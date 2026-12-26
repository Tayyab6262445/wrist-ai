package com.alphabyte.wristai;
import java.io.*;import java.net.*;import java.nio.charset.StandardCharsets;import javax.crypto.Mac;import javax.crypto.spec.SecretKeySpec;import org.json.*;
/** Talks to wrist_ultron.py on your PC. Every message is signed with the shared key, so nobody else on the Wi-Fi can give it work. */
final class Pc {
  static String sign(String key,String s)throws Exception{Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));StringBuilder o=new StringBuilder();for(byte b:m.doFinal(s.getBytes(StandardCharsets.UTF_8)))o.append(String.format("%02x",b&255));return o.toString();}
  static JSONObject send(String host,String key,JSONObject body)throws Exception{
    String b=body.toString(),t=System.currentTimeMillis()/1000+"."+Long.toHexString(new java.security.SecureRandom().nextLong());
    HttpURLConnection c=(HttpURLConnection)new URL("http://"+(host.contains(":")?host:host+":8765")+"/").openConnection();
    try{c.setConnectTimeout(5000);c.setReadTimeout(12000);c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");c.setRequestProperty("X-Stamp",t);c.setRequestProperty("X-Sign",sign(key,t+"\n"+b));
      OutputStream o=c.getOutputStream();o.write(b.getBytes(StandardCharsets.UTF_8));o.close();int code=c.getResponseCode();
      if(code==403)throw new IOException("The PC refused the key. Check it in Wrist AI, and that both clocks are right.");if(code==409)throw new IOException("Ultron is still busy with the last job.");if(code!=200)throw new IOException("The PC answered with error "+code+".");
      ByteArrayOutputStream r=new ByteArrayOutputStream();byte[] f=new byte[8192];int n;InputStream in=c.getInputStream();while((n=in.read(f))>0)r.write(f,0,n);return new JSONObject(new String(r.toByteArray(),StandardCharsets.UTF_8));
    }finally{c.disconnect();}
  }
}
