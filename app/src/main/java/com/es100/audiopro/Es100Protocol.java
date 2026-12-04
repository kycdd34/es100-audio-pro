package com.es100.audiopro;
import java.util.Arrays;
final class Es100Protocol {
 static final int MAIN=7,CALL=9,USB=11;
 static int u(byte x){return x&255;}
 static int s16(byte[] p,int i){return (short)((u(p[i])<<8)|u(p[i+1]));}
 static byte[] word(int n){return new byte[]{(byte)(n>>8),(byte)n};}
 static int input(byte[] p){return (u(p[4])>>6)&3;}
 static boolean high(byte[] p){return (p[6]&1)!=0?(p[6]&64)!=0:(p[6]&32)!=0;}
 static boolean samePath(byte[] a,byte[] b){return input(a)==input(b)&&(a[6]&97)==(b[6]&97)&&((a[3]^b[3])&128)==0;}
 static boolean sourceMaxEligible(byte[] p){
 return p!=null&&p.length>=16&&p[0]==0&&input(p)!=1&&(p[3]&128)==0&&(p[5]&128)!=0&&s16(p,MAIN)==-60*256;
 }
 static int queryFor(int id){switch(id){
 case 0x0120:return 0;case 0x0157:case 0x01A0:return 1;
 case 0x0151:case 0x0110:case 0x0111:case 0x0102:case 0x0121:case 0x0123:case 0x0180:return 0x10;
 case 0x0141:case 0x0142:case 0x0143:case 0x0144:case 0x0146:return 0x50;
 default:return -1;}}
 static boolean validCommand(int id,byte[] p){if(p==null)return false;switch(id){
 case 0x0110:return p.length==2&&s16(p,0)>=-60*256&&s16(p,0)<=6*256;
 case 0x0151:case 0x0111:case 0x0141:case 0x0157:case 0x0180:return p.length==1&&u(p[0])<=1;
 case 0x0102:case 0x0120:return p.length==1&&u(p[0])<=10;
 case 0x01A0:case 0x0121:return p.length==1&&u(p[0])<=2;
 case 0x0123:return p.length==1&&u(p[0])<=3;
 case 0x0142:return p.length==1&&p[0]>=-120&&p[0]<=120;
 case 0x0143:return p.length==2&&u(p[0])>=1&&u(p[0])<=10&&p[1]>=-120&&p[1]<=120;
 case 0x0144:if(p.length!=11)return false;for(byte x:p)if(x< -120||x>120)return false;return true;
 case 0x0146:return p.length==2&&(s16(p,0)==2896||s16(p,0)==5791);
 default:return false;}}
 static byte[] frame(int id,byte[] p){if(p.length>254)throw new IllegalArgumentException("payload");byte[] b=new byte[8+p.length];b[0]=(byte)255;b[1]=1;b[3]=(byte)p.length;b[4]=(byte)0xa5;b[5]=0x5a;b[6]=(byte)(id>>8);b[7]=(byte)id;System.arraycopy(p,0,b,8,p.length);return b;}
 static void check(boolean ok){if(!ok)throw new AssertionError("ES100 protocol fixture");}
 public static void main(String[] args){
 byte[] p=new byte[16];p[4]=(byte)128;p[6]=33;
 System.arraycopy(word(-8192),0,p,MAIN,2);System.arraycopy(word(-1280),0,p,USB,2);
 check(s16(p,MAIN)==-8192&&s16(p,USB)==-1280);check(!high(p));p[6]=65;check(high(p));
 byte[] old=p.clone();p[4]=64;check(!samePath(old,p));
 check(Arrays.equals(frame(0x0110,word(-8320)),new byte[]{(byte)255,1,0,2,(byte)165,90,1,16,(byte)223,(byte)128}));
 check(validCommand(0x0143,new byte[]{8,21}));check(!validCommand(0x0143,new byte[]{0,21}));
 check(validCommand(0x0144,new byte[11]));check(!validCommand(0x0144,new byte[10]));
 check(!validCommand(0x0160,new byte[]{65}));check(!validCommand(0x0110,word(32767)));
 check(queryFor(0x0110)==0x10&&queryFor(0x0143)==0x50&&queryFor(0x0157)==1&&queryFor(0x0120)==0);
 byte[] m=new byte[16];m[4]=(byte)128;m[5]=(byte)128;System.arraycopy(word(-60*256),0,m,MAIN,2);
 check(sourceMaxEligible(m));m[5]=0;check(!sourceMaxEligible(m));m[5]=(byte)128;m[4]=64;check(!sourceMaxEligible(m));m[4]=(byte)128;m[3]=(byte)128;check(!sourceMaxEligible(m));m[3]=0;System.arraycopy(word(-32*256),0,m,MAIN,2);check(!sourceMaxEligible(m));check(!sourceMaxEligible(new byte[5]));
 check(queryFor(0x01A0)==1&&queryFor(0x0151)==0x10);check(validCommand(0x01A0,new byte[]{2})&&!validCommand(0x01A0,new byte[]{3}));check(validCommand(0x0151,new byte[]{0})&&!validCommand(0x0151,new byte[]{2}));check(validCommand(0x0144,new byte[]{-60,10,20,30,40,50,60,70,80,90,100}));
 System.out.println("ES100 protocol, USB, EQ and source maximum conditions passed");
 }}
