package com.es100.audiopro;
final class VolumePolicy {
 static final int MIN=-60*256, MAX=6*256, STEP=128, GESTURE=512;
 static boolean valid(int n){return n>=MIN&&n<=MAX;}
 static int ceiling(boolean high,int limit){return Math.min((high?-20:-15)*256,limit);}
 static int target(int initial,int requested,int current,int cap){
  if(!valid(current)||initial==requested)return current;
  if(requested<initial)return Math.min(current,Math.max(MIN,requested));
  if(cap<=current||requested<=current)return current;
  // Use fresh device volume; never exceed the absolute target the user selected.
  // A changed readback allows at most one step, not a stale multi-step increase.
  int allowance=initial==current?GESTURE:STEP;
  int delta=Math.min(allowance,requested-initial);
  return Math.min(Math.min(cap,current+delta),requested);
 }
 static int next(int current,int target){return target<=current?target:Math.min(current+STEP,target);}
}