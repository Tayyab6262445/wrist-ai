package com.alphabyte.wristai;
import java.util.*;
/** Vercel and Railway: reading their replies, payment emails, and the alarm sound. */
public class C{static int n,f;static void ok(boolean b,String s){n++;if(!b){f++;System.out.println("FAIL "+s);}}
public static void main(String[] a)throws Exception{
 // Vercel: both reply shapes, paused, failed production, preview failures ignored, a newer good deploy clears the failure.
 String arr="[{\"id\":\"p1\",\"name\":\"shop\",\"paused\":true},{\"id\":\"p2\",\"name\":\"blog\",\"latestDeployments\":[{\"uid\":\"d1\",\"target\":\"production\",\"readyState\":\"ERROR\",\"createdAt\":9},{\"uid\":\"d0\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":5}]},"
  +"{\"id\":\"p3\",\"name\":\"docs\",\"latestDeployments\":[{\"uid\":\"d2\",\"target\":null,\"readyState\":\"ERROR\",\"createdAt\":9},{\"uid\":\"d3\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":3}]},"
  +"{\"id\":\"p4\",\"name\":\"api\",\"latestDeployments\":[{\"uid\":\"d4\",\"target\":\"production\",\"readyState\":\"ERROR\",\"createdAt\":1},{\"uid\":\"d5\",\"target\":\"production\",\"readyState\":\"READY\",\"createdAt\":2}]}]";
 List<Cloud.Issue> v=Cloud.vercel(arr);ok(v.size()==2,"vercel issues "+v);ok(v.get(0).text.equals("Vercel project shop is paused")&&v.get(0).loud,"paused");ok(v.get(1).text.equals("Vercel project blog failed to deploy")&&v.get(1).key.contains("d1"),"failed production");
 ok(Cloud.vercel("{\"projects\":"+arr+",\"pagination\":{\"count\":4}}").size()==2,"object reply shape");ok(Cloud.vercel("{\"pagination\":{}}").isEmpty()&&Cloud.vercel("[]").isEmpty(),"empty");
 ok(Cloud.vercel("[{\"id\":\"p\",\"name\":\"x\",\"latestDeployments\":[{\"uid\":\"q\",\"target\":\"production\",\"state\":\"ERROR\",\"createdAt\":1}]}]").size()==1,"state used when readyState is missing");
 // Railway
 String pr="{\"data\":{\"projects\":{\"edges\":[{\"node\":{\"id\":\"r1\",\"name\":\"api\",\"services\":{\"edges\":[{\"node\":{\"id\":\"s1\",\"name\":\"web\"}},{\"node\":{\"id\":\"s2\",\"name\":\"worker\"}}]}}},{\"node\":{\"id\":\"r2\",\"name\":\"empty\"}}]}}}";
 List<String[]> s=Cloud.services(pr);ok(s.size()==2&&s.get(1)[3].equals("worker")&&s.get(0)[0].equals("r1"),"services");
 ok(Cloud.deployment("{\"data\":{\"deployments\":{\"edges\":[{\"node\":{\"id\":\"x\",\"status\":\"CRASHED\"}}]}}}","api","web").text.equals("Railway service web in api has crashed"),"crashed");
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
 // Alarm sound: one second of 16 kHz audio with a real WAV header
 byte[] w=Cloud.beep();ok(w.length==44+32000&&w[0]=='R'&&w[8]=='W',"beep wav");
 System.out.println(n+" cloud checks, "+f+" failed");System.exit(f==0?0:1);}}
