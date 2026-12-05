package com.btd700.monitor;
import java.io.*;
import java.util.*;
import java.util.regex.*;
final class SessionProbe {
 private static final Pattern SESSION=Pattern.compile("\\bsessionId:\\s*(\\d+)");
 private static final Pattern UID=Pattern.compile("\\bu/pid:\\s*(\\d+)/\\d+");
 private static final Pattern DEV=Pattern.compile("\\bdeviceIds:\\s*\\[([^]]*)\\]|\\bdeviceId:\\s*(\\d+)");
 static TreeMap<Integer,Integer> parse(Reader source,int route,int ownUid)throws IOException {
  BufferedReader reader=new BufferedReader(source);TreeMap<Integer,Integer> result=new TreeMap<>();
  Set<Integer> ambiguous=new HashSet<>(); boolean players=false;int total=0;
  String line;
  while((line=reader.readLine())!=null){
   total+=line.length()+1;if(total>4_000_000)throw new IOException("Audio diagnostic exceeds limit");
   String l=line.trim();
   if(l.equals("players:")){players=true;continue;}
   if(players&&(l.startsWith("ducked players")||l.startsWith("faded out players")||l.startsWith("muted player")||l.startsWith("banned uids")))players=false;
   if(!players||!l.startsWith("AudioPlaybackConfiguration piid:")&&!l.startsWith("(not logged) AudioPlaybackConfiguration piid:"))continue;
   if(!Pattern.compile("\\bstate:\\s*started\\b",Pattern.CASE_INSENSITIVE).matcher(l).find()||!Pattern.compile("\\busage\\s*[:=]\\s*USAGE_MEDIA\\b").matcher(l).find())continue;
   Matcher sm=SESSION.matcher(l),um=UID.matcher(l),dm=DEV.matcher(l);
   if(!sm.find()||!um.find()||!dm.find())continue;
   try{
    int id=Integer.parseInt(sm.group(1)),uid=Integer.parseInt(um.group(1));if(id<=0||uid==ownUid||uid%100000<10000)continue;
    String devices=dm.group(1)!=null?dm.group(1):dm.group(2);boolean matches=false;
    for(String v:devices.split(","))if(v.trim().equals(Integer.toString(route)))matches=true;
    if(!matches)continue;
    Integer previous=result.get(id);if(previous!=null&&previous!=uid){result.remove(id);ambiguous.add(id);}
    if(!ambiguous.contains(id))result.put(id,uid);
   }catch(NumberFormatException ignored){}
  }
  return result;
 }
 static void check(boolean ok){if(!ok)throw new AssertionError("SessionProbe fixture");}
 public static void main(String[] args)throws Exception{
  String a="AudioPlaybackConfiguration piid:11 deviceIds:[42] type:android.media.AudioTrack u/pid:10123/200 state:started attr:AudioAttributes: usage=USAGE_MEDIA content=CONTENT_TYPE_MUSIC sessionId:77 mutedState:none";
  String b=a.replace("sessionId:77","sessionId:88").replace("deviceIds:[42]","deviceIds:[99]");
  String c=a.replace("sessionId:77","sessionId:99").replace("state:started","state:paused");
  String d=a.replace("sessionId:77","sessionId:111").replace("USAGE_MEDIA","USAGE_ALARM");
  TreeMap<Integer,Integer> r=parse(new StringReader("players:\n"+a+"\n"+b+"\n"+c+"\n"+d+"\nducked players piids:\n"+a.replace("sessionId:77","sessionId:222")),42,10999);
  check(r.size()==1&&r.get(77)==10123);
  check(parse(new StringReader("players:\n"+a),42,10123).isEmpty());
  check(parse(new StringReader("players:\n"+a+"\n"+a.replace("10123/200","10124/201")),42,10999).isEmpty());
  check(parse(new StringReader(a),42,10999).isEmpty());
  System.out.println("SessionProbe synthetic fixtures passed");
 }
}
