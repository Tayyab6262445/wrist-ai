package com.alphabyte.wristai;
import java.util.*;
/** Vercel and Railway: reading their replies, payment emails, and the alarm sound. */
public class C{static int n,f;static void ok(boolean b,String s){n++;if(!b){f++;System.out.println("FAIL "+s);}}
public static void main(String[] a)throws Exception{
 // Vercel: both reply shapes, paused, failed production, preview failures ignored, a newer good deploy clears the failure.
 String arr="[{\"id\":\"p1\",\"name\":\"shop\",\"paused\":true},{\"id\":\"p2\",\"name\":\"blog\",\"latestDeployments\":[{\"uid\":\"d1\",\"target\":\"production\",\"readyState\":\"ERROR\",\"createdAt\":9},{\"uid\":\"d0\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":5}]},"
  +"{\"id\":\"p3\",\"name\":\"docs\",\"latestDeployments\":[{\"uid\":\"d2\",\"target\":null,\"readyState\":\"ERROR\",\"createdAt\":9},{\"uid\":\"d3\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":3}]},"
  +"{\"id\":\"p4\",\"name\":\"api\",\"latestDeployments\":[{\"uid\":\"d4\",\"target\":\"production\",\"readyState\":\"ERROR\",\"createdAt\":1},{\"uid\":\"d5\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":2}]}]";
 List<Cloud.Issue> v=Cloud.vercel(arr);ok(v.size()==2,"vercel issues "+v);ok(v.get(0).text.equals("shop on Vercel is paused")&&v.get(0).loud,"paused");ok(v.get(1).text.equals("blog on Vercel failed to deploy")&&v.get(1).key.contains("d1"),"failed production");
 ok(Cloud.vercel("{\"projects\":"+arr+",\"pagination\":{\"count\":4}}").size()==2,"object reply shape");ok(Cloud.vercel("{\"pagination\":{}}").isEmpty()&&Cloud.vercel("[]").isEmpty(),"empty");
 ok(Cloud.vercel("[{\"id\":\"p\",\"name\":\"x\",\"latestDeployments\":[{\"uid\":\"q\",\"target\":\"production\",\"state\":\"ERROR\",\"createdAt\":1}]}]").size()==1,"state used when readyState is missing");
 // Railway
 String pr="{\"data\":{\"projects\":{\"edges\":[{\"node\":{\"id\":\"r1\",\"name\":\"api\",\"services\":{\"edges\":[{\"node\":{\"id\":\"s1\",\"name\":\"web\"}},{\"node\":{\"id\":\"s2\",\"name\":\"worker\"}}]}}},{\"node\":{\"id\":\"r2\",\"name\":\"empty\"}}]}}}";
 List<String[]> s=Cloud.services(pr);ok(s.size()==2&&s.get(1)[3].equals("worker")&&s.get(0)[0].equals("r1"),"services");
 ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[{\"node\":{\"id\":\"x\",\"status\":\"CRASHED\"}}]}}}","api","web").text.equals("api on Railway: the web service has crashed"),"crashed");
 ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[{\"node\":{\"id\":\"x\",\"status\":\"FAILED\"}}]}}}","api","web").text.contains("failed to deploy"),"failed");
 for(String st:new String[]{"SUCCESS","BUILDING","DEPLOYING","SLEEPING","REMOVED"})ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[{\"node\":{\"id\":\"x\",\"status\":\""+st+"\"}}]}}}","a","b")==null,"fine: "+st);
 ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[]}}}","a","b")==null,"no deployments");
 ok(Cloud.trouble("{\"errors\":[{\"message\":\"Not Authorized\"}]}").equals("Not Authorized")&&Cloud.trouble(pr)==null,"errors read");
 ok(Cloud.unpaid("Workspace subscription is inactive")&&!Cloud.unpaid("Not Authorized"),"unpaid");
 // Payment emails
 ok("Vercel".equals(Cloud.bill("Vercel","Your payment failed")),"vercel payment");ok("Vercel".equals(Cloud.bill("Vercel Billing","Invoice past due")),"vercel invoice");
 ok("Railway".equals(Cloud.bill("Railway","Your card was declined")),"railway card");ok("Railway".equals(Cloud.bill("Team","Unpaid invoice at railway.com")),"railway link");
 ok(Cloud.bill("Pakistan Railways","Payment received for your ticket")==null,"train ticket ignored");ok(Cloud.bill("Vercel","Your deployment is ready")==null,"not about money");
 ok(Cloud.bill("Ali","Pay me back for lunch")==null,"other people");ok(Cloud.bill(null,null)==null,"empty");
 // GitHub
 long now=System.currentTimeMillis();String iso=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US){{setTimeZone(TimeZone.getTimeZone("UTC"));}}.format(new Date(now-3600000)),old="2020-01-01T00:00:00Z";
 List<Cloud.Issue> g=Cloud.github("[{\"id\":\"1\",\"unread\":true,\"reason\":\"review_requested\",\"updated_at\":\"x\",\"subject\":{\"title\":\"Fix login\",\"type\":\"PullRequest\"},\"repository\":{\"name\":\"erp\"}},"
  +"{\"id\":\"2\",\"unread\":true,\"reason\":\"assign\",\"updated_at\":\"y\",\"subject\":{\"title\":\"Crash on save\",\"type\":\"Issue\"},\"repository\":{\"name\":\"erp\"}},"
  +"{\"id\":\"3\",\"unread\":true,\"reason\":\"subscribed\",\"updated_at\":\"z\",\"subject\":{\"title\":\"Noise\",\"type\":\"Issue\"},\"repository\":{\"name\":\"erp\"}},"
  +"{\"id\":\"4\",\"unread\":false,\"reason\":\"mention\",\"updated_at\":\"z\",\"subject\":{\"title\":\"Read\",\"type\":\"Issue\"},\"repository\":{\"name\":\"erp\"}}]");
 ok(g.size()==2&&g.get(0).text.equals("erp on GitHub: you're asked to review Fix login")&&g.get(1).text.equals("erp on GitHub: the issue Crash on save is assigned to you")&&!g.get(0).loud&&g.get(0).key.equals("gh:n:1:x"),"github notes "+g);
 List<String[]> rp=Cloud.repos("[{\"full_name\":\"tj/erp\",\"name\":\"erp\",\"pushed_at\":\""+iso+"\"},{\"full_name\":\"tj/old\",\"name\":\"old\",\"pushed_at\":\""+old+"\"},{\"full_name\":\"tj/arch\",\"name\":\"arch\",\"archived\":true,\"pushed_at\":\""+iso+"\"}]",now);
 ok(rp.size()==1&&rp.get(0)[0].equals("tj/erp"),"recent repos");
 List<Cloud.Issue> ru=Cloud.runs("{\"workflow_runs\":[{\"id\":10,\"name\":\"CI\",\"workflow_id\":1,\"head_branch\":\"main\",\"status\":\"completed\",\"conclusion\":\"success\",\"updated_at\":\""+iso+"\"},"
  +"{\"id\":9,\"name\":\"CI\",\"workflow_id\":1,\"head_branch\":\"main\",\"status\":\"completed\",\"conclusion\":\"failure\",\"updated_at\":\""+iso+"\"},"
  +"{\"id\":8,\"name\":\"Release\",\"workflow_id\":2,\"head_branch\":\"main\",\"status\":\"completed\",\"conclusion\":\"failure\",\"updated_at\":\""+iso+"\"},"
  +"{\"id\":7,\"name\":\"Deploy\",\"workflow_id\":3,\"head_branch\":\"dev\",\"status\":\"completed\",\"conclusion\":\"failure\",\"updated_at\":\""+old+"\"},"
  +"{\"id\":6,\"name\":\"Lint\",\"workflow_id\":4,\"head_branch\":\"main\",\"status\":\"in_progress\",\"conclusion\":null,\"updated_at\":\""+iso+"\"}]}","erp",now);
 ok(ru.size()==1&&ru.get(0).text.equals("erp on GitHub: Release failed on main")&&ru.get(0).key.equals("gh:run:8"),"runs "+ru);ok(Cloud.when("2026-12-27T10:00:00Z")>0&&Cloud.when("bad")==0,"iso");
 // Alarm sound: one second of 16 kHz audio with a real WAV header
 byte[] w=Cloud.beep();ok(w.length==44+32000&&w[0]=='R'&&w[8]=='W',"beep wav");
 ok("team acme".equals(Cloud.billName("Payment failed for your team acme. Update your card."))&&"project shop".equals(Cloud.billName("Your project \"shop\" was paused because the invoice is past due")),"bill names "+Cloud.billName("Payment failed for your team acme."));
 ok(Cloud.billName("Your team payment failed")==null&&Cloud.billName("Update your billing details")==null&&Cloud.billName(null)==null,"no made-up names");
 ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[{\"node\":{\"id\":\"x\",\"status\":\"FAILED\"}}]}}}","api","web").text.equals("api on Railway: the web service failed to deploy"),"railway name first");
 System.out.println(n+" cloud checks, "+f+" failed");System.exit(f==0?0:1);}}
