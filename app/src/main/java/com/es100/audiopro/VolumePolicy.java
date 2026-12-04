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
 // Latest gesture only: direct attenuation, confirmed 0.5 dB upward steps.
 // On release, finish attenuation and allow one final explicitly requested 0.5 dB increase.
 static int dragStep(int current,int wanted,int cap,boolean held,boolean releaseIncreaseSent){
  if(!valid(current))return current;
  if(wanted<current)return Math.max(MIN,wanted);
  if(wanted<=current||current>=cap||(!held&&releaseIncreaseSent))return current;
  return Math.min(Math.min(cap,wanted),current+STEP);
 }
 // Limit the upward UI target to one confirmed step ahead; do not discard rapid downward input.
 static float trackDial(float previous,float delta,float low,float high,float actual){
  float wanted=Math.max(low,Math.min(high,previous+delta));
  if(delta>0)return Math.min(wanted,Math.max(low,actual+0.5f));
  return wanted;
 }
 static int next(int current,int target){return target<=current?target:Math.min(current+STEP,target);}
}