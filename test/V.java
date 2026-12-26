package com.alphabyte.wristai;
import java.util.*;
/** Voice names: male, female, friendly names, and the phone and online copies of one voice. */
public class V{static int n,f;static void ok(boolean b,String s){n++;if(!b){f++;System.out.println("FAIL "+s);}}
public static void main(String[] a){
 String[] fem={"en-us-x-sfg-local","en-us-x-iob-network","en-gb-x-gba-local","en-gb-x-gbc-network","en-in-x-ahp-local","en-au-x-aua-local","en-US-SMTf00","en-us-female-2"};
 String[] male={"en-us-x-iol-local","en-us-x-iom-network","en-gb-x-rjs-local","en-gb-x-gbd-local","en-in-x-end-network","en-au-x-aud-local","en-US-SMTm00","en-us-male-1"};
 for(String s:fem)ok(Speech.gender(s)==Speech.FEMALE,"female "+s);
 for(String s:male)ok(Speech.gender(s)==Speech.MALE,"male "+s);
 for(String s:new String[]{"","en-us-1","ur-pk-x-cfn-local","x","en-us-x-","de-de-german-1"})ok(Speech.gender(s)==Speech.OTHER,"unknown "+s);
 ok(Speech.nick("en-us-x-iol-local",1).equals("Ryan")&&Speech.nick("en-gb-x-rjs-local",1).equals("James")&&Speech.nick("en-us-x-sfg-local",1).equals("Ava"),"names");
 ok(Speech.nick("ur-pk-x-cfn-local",3).equals("Voice 3"),"unknown voice numbered");
 Set<String> seen=new HashSet<String>();for(String s:fem)if(Speech.code(s).length()==3)ok(seen.add(Speech.nick(s,0)),"female names differ");for(String s:male)if(Speech.code(s).length()==3)ok(seen.add(Speech.nick(s,0)),"male names differ");
 ok(Speech.same("en-us-x-iol-local","en-us-x-iol-network"),"phone and online copy are one voice");
 ok(!Speech.same("en-us-x-iol-local","en-us-x-iom-local"),"two voices differ");ok(!Speech.same("en-us-1","en-us-2"),"unknown names differ");ok(Speech.same("en-us-1","en-us-1"),"same name");
 ok(Speech.accent(Locale.US).equals("American")&&Speech.accent(Locale.UK).equals("British")&&Speech.accent(new Locale("en","IN")).equals("Indian")&&Speech.accent(new Locale("ur","PK")).equals("Pakistani"),"accents");
 for(String s:new String[]{Lines.rain(false),Lines.battery(15,false),Lines.event("Meeting",10,false)})ok(!s.toLowerCase(Locale.ROOT).contains("boss"),"no boss: "+s);
 ok(Lines.rain(false).startsWith("TJ"),"called TJ: "+Lines.rain(false));ok(Lines.rain(true).contains("ٹی جے")&&!Lines.rain(true).contains("باس"),"called TJ in Urdu: "+Lines.rain(true));
 System.out.println(n+" voice checks, "+f+" failed");System.exit(f==0?0:1);}}
