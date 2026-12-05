package com.btd700.monitor;
import java.util.Arrays;
final class Protocol {
 static final int VID=0x3542,PID=0x3001,REPORT=0x34;
 static int u(byte b){return b&255;}
 static boolean allowed(int cmd){return cmd==1||cmd==5||cmd==6||cmd==7||cmd==8||cmd==0x12;}
 static byte[] request(int cmd){if(!allowed(cmd))throw new IllegalArgumentException("Read-only");byte[] p=new byte[64];p[0]=REPORT;p[1]=(byte)0xfe;p[2]=(byte)cmd;return p;}
 static byte[] payload(byte[] b,int n,int cmd,int min){
  if(n<4+min||n>b.length||u(b[0])!=REPORT||u(b[1])!=0xff||u(b[2])!=cmd)return null;
  int len=u(b[3]);if(len<min||len>n-4)return null;
  return Arrays.copyOfRange(b,4,4+len);
 }
 static boolean vendorHid(byte[] d,int n){
  // Parse HID short items; look for the documented vendor usage page and report ID.
  boolean page=false,id=false,input=false,output=false;int i=0,usagePage=0,reportId=0,sizeBits=0,count=0;
  while(i<n){int prefix=u(d[i++]);if(prefix==0xfe){if(i+2>n)return false;int size=u(d[i]);i+=2;if(i+size>n)return false;i+=size;continue;}
   int size=prefix&3;if(size==3)size=4;if(i+size>n)return false;
   int value=0;for(int j=0;j<size;j++)value|=u(d[i+j])<<(8*j);
   int type=prefix&0xfc;
   if(type==0x04){usagePage=value;if(value==0xffa2)page=true;}
   if(type==0x84){reportId=value;if(value==REPORT&&usagePage==0xffa2)id=true;}
   if(type==0x74)sizeBits=value;if(type==0x94)count=value;
   if(usagePage==0xffa2&&reportId==REPORT&&sizeBits==8&&count==63){if(type==0x80)input=true;if(type==0x90)output=true;}
   i+=size;
  }return page&&id&&input&&output;
 }
 // Control IF 0: interrupt IN, output via SET_REPORT.
 static boolean candidate(int id,int cls,int alt,int count,int in,int out){return id==0&&cls==3&&alt==0&&count==1&&in>=64&&out==0;}
 static int reportLength(byte[] d,int id,int alt){
 if(d==null)return -1;boolean match=false;
 for(int i=0;i+2<=d.length;){int len=u(d[i]),type=u(d[i+1]);if(len<2||i+len>d.length)return -1;
 if(type==4&&len>=9)match=u(d[i+2])==id&&u(d[i+3])==alt;
 if(match&&type==0x21&&len>=9){int count=u(d[i+5]);for(int k=0;k<count&&6+3*k+2<len;k++){int x=i+6+3*k;if(u(d[x])==0x22)return u(d[x+1])|(u(d[x+2])<<8);}}
 i+=len;
 }return -1;
 }
 static int mask(byte[] p){return p==null||p.length<1||p.length>2?-1:u(p[0])|(p.length==2?u(p[1])<<8:0);}
 static String firmware(byte[] p){if(p==null||p.length<3||p.length>4)return "미확인";return u(p[0])+"."+u(p[1])+"."+(u(p[2])|(p.length==4?u(p[3])<<8:0));}
 static String codec(int m){if(m<0)return "조회 실패";if(m==0)return "보고된 코덱 없음";if(Integer.bitCount(m)!=1)return "복수 코덱 비트: "+String.format("0x%04X",m);
  String[] a={"SBC","aptX Classic","aptX Adaptive","aptX Lossless","aptX Lite","LC3"};int i=Integer.numberOfTrailingZeros(m);return i<a.length?a[i]:"알 수 없음: "+String.format("0x%04X",m);}
 static String rate(int n){return n==1?"44.1 kHz":n==2?"48 kHz":n==3?"96 kHz":"미확인";}
 static String bits(int n){return n==1?"16 bit":n==2?"24 bit":"미확인";}
 static String state(int n){return n==1?"연결 안 됨":n==2?"연결됨 · 대기":n==3?"음악 스트리밍":n==4?"음성 통화":"미확인";}
 static String transport(int n){return n==0?"연결 안 됨":n==1?"Bluetooth Classic":n==2?"LE Audio":n==3?"Multipoint":"미확인";}
 static String mode(int n){return n==0?"고음질":n==1?"게임":n==2?"방송":"미확인";}
 static byte[] hex(String s){byte[] b=new byte[s.length()/2];for(int i=0;i<b.length;i++)b[i]=(byte)Integer.parseInt(s.substring(i*2,i*2+2),16);return b;}
 static void check(boolean b){if(!b)throw new AssertionError("Protocol fixture");}
 public static void main(String[] args){
 byte[] a=request(5);check(a.length==64&&u(a[0])==0x34&&u(a[1])==0xfe&&u(a[2])==5&&a[3]==0);
 try{request(4);throw new AssertionError("Write accepted");}catch(IllegalArgumentException expected){}
 byte[] r={0x34,(byte)0xff,5,2,4,0};check(mask(payload(r,6,5,2))==4);check(codec(4).equals("aptX Adaptive"));check(codec(8).equals("aptX Lossless"));check(codec(32).equals("LC3"));check(!codec(12).equals("aptX Adaptive"));check(payload(r,5,5,2)==null);check(payload(r,6,6,2)==null);r[1]=(byte)0xfc;check(payload(r,6,5,2)==null);
 byte[] d=hex("06a2ff0901a10185347508953f09028102953f09019102c0");check(vendorHid(d,d.length));check(!vendorHid(d,4));check(bits(2).equals("24 bit")&&rate(3).equals("96 kHz"));
 check(candidate(0,3,0,1,64,0));check(!candidate(1,3,0,2,64,64));check(!candidate(3,1,0,2,64,64));check(!candidate(0,3,0,1,32,0));
 byte[] config={9,4,1,0,2,3,0,0,0,9,0x21,0x11,1,0,1,0x22,0x34,0};
 check(reportLength(config,1,0)==52);check(reportLength(config,0,0)==-1);
 byte[] control=hex("050c0901a10185011500250109cd09b509b609b77501950481021500250109b009b109b309b47501950481221500250109e909ea75019502810209e2750195018106750195058101c006a1ff0901a10185030901150026ff007508953f910009027508950f8100c006a2ff0901a10185340901150026ff007508953f910009027508953f8100c00699ff0901a101859a150026ff007508953f0903b102859b15002501750195010904810695078101c0050b0905a1011500250175018502092f95018106092009219502812205090907090195018102950c81010508850909099501912295079101852009209501912295079101851709179501912295079101851809189501912295079101c0");
 byte[] upgrade=hex("0600ff0901a101150026ff0075080902963e0085019102090296fe008505910209029510850281020902960c00850681020902953e8503b1020902953e8504b102c00903a101090296be0185079102090296be01850881020902950b85098102c00903a101090295ff8520b102c0");
 check(vendorHid(control,control.length));check(!vendorHid(upgrade,upgrade.length));check(upgrade.length==110);
 // Actual Galaxy S25 Ultra / BTD700 3.11.0 log supplied by the user.
 byte[] actualCodec=hex("34ff050104000000");
 byte[] actualMode=hex("34ff010300030100");
 byte[] actualQuality=hex("34ff080202020000");
 byte[] actualFw=hex("34ff1203030b0000");
 check(codec(mask(payload(actualCodec,actualCodec.length,5,1))).equals("aptX Adaptive"));
 check(payload(actualCodec,actualCodec.length,5,2)==null);
 check(payload(actualCodec,actualCodec.length,1,2)==null);
 check(mask(new byte[]{4,0})==4&&mask(new byte[]{4})==4&&mask(new byte[0])==-1);
 byte[] m=payload(actualMode,actualMode.length,1,2);check(mode(u(m[0])).equals("고음질")&&u(m[1])==3);
 byte[] q=payload(actualQuality,actualQuality.length,8,2);check(rate(u(q[1])).equals("48 kHz")&&bits(u(q[0])).equals("24 bit"));
 check(firmware(payload(actualFw,actualFw.length,0x12,3)).equals("3.11.0"));check(firmware(new byte[]{3,11,0,0}).equals("3.11.0"));
 check(firmware(new byte[]{3,11}).equals("미확인"));
 System.out.println("BTD700 HID and actual user packet fixtures passed");
 }
}
