package com.alphabyte.wristai;
import java.util.*;import org.json.*;
/** Decides when you arrived somewhere you named, and when a new spot is worth asking about. Pure Java. */
final class PlaceLogic {
  static final int NONE=0,ARRIVED=1,NEW=2;static final double IN=150,OUT=300,SAME=130;static final long STAY=10*60000L;
  /** state: in (place id or ""), cLat,cLon,since (where you are standing), asked [[lat,lon]..], first */
  final JSONObject s;JSONObject place;
  PlaceLogic(String json){JSONObject o;try{o=new JSONObject(json);}catch(JSONException e){o=new JSONObject();}s=o;}
  static double dist(double a,double b,double c,double d){double x=Math.toRadians(d-b)*Math.cos(Math.toRadians((a+c)/2)),y=Math.toRadians(c-a);return Math.sqrt(x*x+y*y)*6371000;}
  static JSONObject near(JSONArray ps,double lat,double lon,double r){JSONObject b=null;double bd=r;for(int i=0;i<ps.length();i++){JSONObject p=ps.optJSONObject(i);double d=dist(lat,lon,p.optDouble("lat"),p.optDouble("lon"));if(d<=bd){bd=d;b=p;}}return b;}
  int update(JSONArray ps,double lat,double lon,double acc,long t)throws JSONException{
    if(acc>250)return NONE;place=null;String in=s.optString("in","");boolean first=!s.has("since");
    if(!in.isEmpty()){JSONObject cur=null;for(int i=0;i<ps.length();i++)if(ps.getJSONObject(i).optString("id").equals(in))cur=ps.getJSONObject(i);
      if(cur==null||dist(lat,lon,cur.getDouble("lat"),cur.getDouble("lon"))>OUT+acc){in="";s.put("in","");}}
    if(first||dist(lat,lon,s.getDouble("cLat"),s.getDouble("cLon"))>SAME+Math.min(acc,120)){s.put("cLat",lat).put("cLon",lon).put("since",t);}
    JSONObject p=near(ps,lat,lon,IN);
    if(p!=null&&acc<=150){boolean fresh=!p.optString("id").equals(in);s.put("in",p.optString("id"));place=p;return fresh&&!first?ARRIVED:NONE;}
    if(in.isEmpty()&&p==null&&t-s.getLong("since")>=STAY&&near(ps,lat,lon,OUT)==null){
      JSONArray a=s.optJSONArray("asked");if(a==null)s.put("asked",a=new JSONArray());
      for(int i=0;i<a.length();i++)if(dist(lat,lon,a.getJSONArray(i).getDouble(0),a.getJSONArray(i).getDouble(1))<250)return NONE;
      a.put(new JSONArray().put(s.getDouble("cLat")).put(s.getDouble("cLon")));if(a.length()>200)a.remove(0);return NEW;
    }
    return NONE;
  }
}
