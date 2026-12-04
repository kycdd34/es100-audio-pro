package com.es100.audiopro;
final class VolumePolicy {
 static final int MIN=-60*256, MAX=6*256, STEP=128, GESTURE=512;
 static boolean valid(int n){return n>=MIN&&n<=MAX;}
 static int ceiling(boolean high,int limit){return Math.min((high?-20:-15)*256,limit);}
 static int target(int initial,int requested,int current,int cap){
  if(!valid(current)||initial==requested)return current;
  if(requested<initial)return Math.min(current,Math.max(MIN,requested));
  if(initial!=current||cap<=current)return current;
  return Math.min(Math.min(cap,current+GESTURE),requested);
 }
 static int next(int current,int target){return target<=current?target:Math.min(current+STEP,target);}
}