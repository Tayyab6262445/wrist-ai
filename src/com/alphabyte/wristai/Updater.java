package com.alphabyte.wristai;
import android.app.*;import android.content.*;import android.content.pm.*;import android.net.Uri;import android.os.*;import android.widget.Toast;import java.io.*;import java.net.*;
/** Updates the app in place from the latest release of a public GitHub repo. Android itself refuses any file not signed with our key. */
final class Updater {
  /** Where updates come from. The setting in Settings, About and help wins over this. */
  static final String REPO="Tayyab6262445/wrist-ai";static String api="https://api.github.com";static String repo(Context c){String r=Store.p(c).getString("repo","");return r.isEmpty()?REPO:r;}
  /** A newer version found earlier and not installed yet. */
  static boolean waiting(Context c){return Store.p(c).getInt("newCode",0)>current(c)&&!Store.p(c).getString("newUrl","").isEmpty();}
  static String name(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){return "";}}
  static void now(Activity a){install(a,Store.p(a).getString("newUrl",""));}
  /** You went to Settings to allow installing: carry on by itself when you come back. */
  static void resumed(Activity a){if(!Store.p(a).getBoolean("newGo",false))return;Store.p(a).edit().remove("newGo").apply();if(waiting(a)&&allowed(a))now(a);}
  private static boolean allowed(Context a){if(Build.VERSION.SDK_INT<26)return true;try{return Boolean.TRUE.equals(PackageManager.class.getMethod("canRequestPackageInstalls").invoke(a.getPackageManager()));}catch(Exception e){return true;}}
  private static boolean busy;private static final String DONE="com.alphabyte.wristai.INSTALL";
  static int current(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}catch(Exception e){return 0;}}
  private static HttpURLConnection get(String u)throws IOException{HttpURLConnection c=(HttpURLConnection)new URL(u).openConnection();c.setConnectTimeout(10000);c.setReadTimeout(30000);c.setRequestProperty("User-Agent","WristAI");if(c.getResponseCode()!=200)throw new IOException(c.getResponseCode()==404?"No release found in that GitHub repo.":"Update server error "+c.getResponseCode()+".");return c;}
  static void check(final Activity a,final boolean loud,final Runnable found){
    final String repo=repo(a);if(repo.isEmpty()||busy){if(loud)Toast.makeText(a,repo.isEmpty()?"Enter the GitHub repo in Settings, About and help first":"Already checking",Toast.LENGTH_LONG).show();return;}
    if(!repo.matches("[\\w.-]+/[\\w.-]+")){if(loud)Toast.makeText(a,"Write the repo as name/repo",Toast.LENGTH_LONG).show();return;}
    busy=true;final Handler h=new Handler(Looper.getMainLooper());
    new Thread(){public void run(){
      String m=null,url=null;try{HttpURLConnection c=get(api+"/repos/"+repo+"/releases/latest");InputStream in=c.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] f=new byte[8192];int n;while((n=in.read(f))>0)b.write(f,0,n);in.close();
        String js=b.toString("UTF-8");url=Brain.release(js,current(a));SharedPreferences.Editor e=Store.p(a).edit();if(url==null)e.remove("newCode").remove("newUrl").remove("newNotes");else{org.json.JSONObject o=new org.json.JSONObject(js);String t=o.isNull("body")?"":Brain.clean(o.optString("body",""));e.putInt("newCode",Integer.parseInt(o.getString("tag_name").replaceAll("^v",""))).putString("newUrl",url).putString("newNotes",t.length()>600?t.substring(0,600)+"…":t);}e.commit();if(url==null)m="You have the newest version.";}
      catch(UnknownHostException e){m="No internet.";}catch(Exception e){m=e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Could not read the update.";}
      busy=false;final String msg=m,u=url;
      h.post(new Runnable(){public void run(){if(a.isFinishing()||a.isDestroyed())return;
        if(u==null){if(loud)Toast.makeText(a,msg,Toast.LENGTH_LONG).show();return;}
        found.run();if(!loud)return;String nt=Store.p(a).getString("newNotes","");
        new AlertDialog.Builder(a).setTitle("Update ready").setMessage((nt.isEmpty()?"":nt+"\n\n")+"Your key and settings stay.").setNegativeButton("Later",null).setPositiveButton("Update",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int i){install(a,u);}}).show();}});
    }}.start();
  }
  private static void install(final Activity a,final String url){
    if(url.isEmpty())return;if(!allowed(a))try{
      Toast.makeText(a,"Allow Wrist AI to install updates, then come back",Toast.LENGTH_LONG).show();Store.p(a).edit().putBoolean("newGo",true).apply();a.startActivity(new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES",Uri.parse("package:"+a.getPackageName())));return;}catch(RuntimeException e){}
    Toast.makeText(a,"Downloading update…",Toast.LENGTH_LONG).show();final Context c=a.getApplicationContext();final Handler h=new Handler(Looper.getMainLooper());
    new Thread(){public void run(){
      PackageInstaller.Session s=null;String err=null;
      try{
        PackageInstaller pi=c.getPackageManager().getPackageInstaller();PackageInstaller.SessionParams p=new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);p.setAppPackageName(c.getPackageName());
        if(Build.VERSION.SDK_INT>=31)try{PackageInstaller.SessionParams.class.getMethod("setRequireUserAction",int.class).invoke(p,2);}catch(Exception e){}
        s=pi.openSession(pi.createSession(p));InputStream in=get(url).getInputStream();OutputStream o=s.openWrite("app",0,-1);byte[] f=new byte[32768];int n;while((n=in.read(f))>0)o.write(f,0,n);s.fsync(o);o.close();in.close();
        c.registerReceiver(new BroadcastReceiver(){public void onReceive(Context x,Intent i){
          int st=i.getIntExtra(PackageInstaller.EXTRA_STATUS,99);
          if(st==PackageInstaller.STATUS_PENDING_USER_ACTION){Intent ask=i.getParcelableExtra(Intent.EXTRA_INTENT);if(ask!=null)try{(a.isDestroyed()?c:a).startActivity(a.isDestroyed()?ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK):ask);}catch(RuntimeException e){Store.log(c,"Update prompt blocked");}return;}
          c.unregisterReceiver(this);if(st!=PackageInstaller.STATUS_SUCCESS){String m=i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);Store.log(c,"Update failed: "+m);Toast.makeText(c,"Update not installed",Toast.LENGTH_LONG).show();}
        }},new IntentFilter(DONE),null,h);
        s.commit(PendingIntent.getBroadcast(c,7,new Intent(DONE).setPackage(c.getPackageName()),PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?0x02000000:0)).getIntentSender());
      }catch(Exception e){if(s!=null)s.abandon();err="Update failed. Check your internet and try again.";Store.log(c,"Update: "+e);}
      finally{if(s!=null)s.close();}
      final String m=err;if(m!=null)h.post(new Runnable(){public void run(){Toast.makeText(c,m,Toast.LENGTH_LONG).show();}});
    }}.start();
  }
}
