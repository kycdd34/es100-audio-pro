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
 // Latest gesture only. 0.5 dB upward per confirmation, up to 2 dB downward while held.
 // Release permits a final bounded decrease or one explicit tap step, never a backlog of raises.
 static int dragStep(int current,int wanted,int cap,boolean held,boolean sent){
  if(!valid(current))return current;
  if(wanted<current)return Math.max(MIN,Math.max(wanted,current-(held?512:512)));
  if(wanted<=current||current>=cap||(!held&&sent))return current;
  return Math.min(Math.min(cap,wanted),current+STEP);
 }
 static int next(int current,int target){return target<=current?target:Math.min(current+STEP,target);}
}