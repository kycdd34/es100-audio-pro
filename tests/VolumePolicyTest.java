package com.es100.audiopro;
public final class VolumePolicyTest {
 static void eq(int a,int b){if(a!=b)throw new AssertionError(a+" != "+b);}
 public static void main(String[] args){
 int c=-32*256;
 eq(VolumePolicy.target(c,c-128,c,-15*256),c-128);
 eq(VolumePolicy.target(c,c+128,c,-15*256),c+128);
 eq(VolumePolicy.target(c,-10*256,c,-15*256),c+512);
 eq(VolumePolicy.target(c,c+128,c-128,-15*256),c);
 eq(VolumePolicy.target(c,c+128,c+128,-15*256),c+128);
 eq(VolumePolicy.target(c,c+512,c-256,-15*256),c-128);
 eq(VolumePolicy.target(c,c+512,c+256,-15*256),c+384);
 eq(VolumePolicy.target(c,c+512,c-256,c-256),c-256);
 eq(VolumePolicy.target(c,c-128,c-256,-15*256),c-256);
 eq(VolumePolicy.target(c,-80*256,c,-15*256),-60*256);
 eq(VolumePolicy.ceiling(true,0),-20*256);
 eq(VolumePolicy.ceiling(false,-35*256),-35*256);
 eq(VolumePolicy.target(-20*256,-19*256,-20*256,-20*256),-20*256);
 eq(VolumePolicy.next(c,c+512),c+128);
 eq(VolumePolicy.next(c,c-512),c-512);
 eq(VolumePolicy.dragStep(c,c+512,-15*256,true,false),c+128);
 eq(VolumePolicy.dragStep(c,c-1024,-15*256,true,false),c-1024);
 eq(VolumePolicy.dragStep(c,c+512,-15*256,false,true),c);
 eq(VolumePolicy.dragStep(c,c+512,-15*256,false,false),c+128);
 eq(VolumePolicy.dragStep(c,c-128,-15*256,false,true),c-128);
 eq(VolumePolicy.dragStep(-15*256,-14*256,-15*256,true,false),-15*256);
 eq(VolumePolicy.dragStep(c,-80*256,-15*256,true,false),-60*256);
 eq(VolumePolicy.dragStep(-44*256,-59*256,-20*256,false,true),-59*256);
 eq(VolumePolicy.dragStep(-50*256,-59*256,-20*256,false,true),-59*256);
 eq(VolumePolicy.dragStep(-59*256,-59*256,-20*256,false,true),-59*256);
 eq(VolumePolicy.dragStep(-40*256,-30*256,-20*256,false,true),-40*256);
 eq(VolumePolicy.dragStep(c,c+512,-15*256,false,false),c+128);
 eq(VolumePolicy.dragStep(c+128,c+512,-15*256,false,true),c+128);
 eq(Math.round(VolumePolicy.trackDial(-32f,10f,-60f,-15f,-32f)*256),-8064);
 eq(Math.round(VolumePolicy.trackDial(-32f,-15f,-60f,-15f,-32f)*256),-12032);
 System.out.println("VolumePolicy: 30 assertions passed");
 }
}