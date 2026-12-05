package com.btd700.monitor;
import android.app.*;
import android.os.*;
import android.content.*;
import android.hardware.usb.*;
import android.media.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.nio.ByteBuffer;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final String PERMISSION="com.btd700.monitor.USB_PERMISSION";
 final int BG=0xff0b111b,CARD=0xff182432,WHITE=0xffecf2f7,GOLD=0xffe1c48c,GRAY=0xffa6b6c6,GREEN=0xff79d8b5;
 final Handler ui=new Handler(Looper.getMainLooper());
 final ExecutorService io=Executors.newSingleThreadExecutor();
 UsbManager usb; AudioManager audio; LinearLayout body; TextView title,status,codec,sub,connection,transport,quality,mode,firmware,route,updated,raw; Button allow,refresh;
 boolean foreground=false,working=false,asked=false,initialScanDone=false,permissionPending=false,permissionReady=false; int generation=0; String deviceKey="";
 String diagnostic="";
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 TextView txt(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(4),0,dp(4));return t;}
 GradientDrawable bg(int c){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(18));return d;}
 LinearLayout card(String label){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(16),dp(12),dp(16),dp(12));c.setBackground(bg(CARD));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);body.addView(c,lp);c.addView(txt(label,12,GOLD));return c;}
 TextView line(LinearLayout c,String k){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.addView(txt(k,14,GRAY),new LinearLayout.LayoutParams(0,-2,1));TextView v=txt("—",14,WHITE);v.setGravity(Gravity.END);r.addView(v,new LinearLayout.LayoutParams(0,-2,1));c.addView(r);return v;}
 Button button(LinearLayout c,String s,Runnable f){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(v->f.run());c.addView(b,new LinearLayout.LayoutParams(-1,dp(50)));return b;}
 // No timer: one initial scan, then explicit refresh only.
 final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
 String a=i.getAction();if(PERMISSION.equals(a)){if(!permissionPending)return;permissionPending=false;if(i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false)){if(foreground)scan(false);else permissionReady=true;}else{status.setText("USB 접근 권한이 필요합니다.");allow.setEnabled(true);}}else if(UsbManager.ACTION_USB_DEVICE_DETACHED.equals(a)||UsbManager.ACTION_USB_DEVICE_ATTACHED.equals(a)){UsbDevice d=find();String key=d==null?"":d.getDeviceName();if(!key.equals(deviceKey)){deviceKey=key;generation++;asked=false;permissionPending=false;permissionReady=false;reset(d==null?"BTD700 분리됨":"BTD700 연결됨 · 조회 버튼을 누르세요");allow.setEnabled(d!=null&&!usb.hasPermission(d));}}
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);usb=getSystemService(UsbManager.class);audio=getSystemService(AudioManager.class);
 LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(BG);setContentView(root);
 root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(16)+x.left,dp(8)+x.top,dp(10)+x.right,dp(8)+x.bottom);return i;});root.requestApplyInsets();
 root.addView(txt("WIRELESS AUDIO  /  STATUS MONITOR",11,GOLD));title=txt("BTD700 Monitor 2.0",27,WHITE);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);root.addView(title);
 status=txt("USB 연결 확인 중",14,GREEN);root.addView(status);
 ScrollView sc=new ScrollView(this);body=new LinearLayout(this);body.setOrientation(1);sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
 LinearLayout c=card("ACTIVE BLUETOOTH CODEC");codec=txt("미확인",32,GOLD);codec.setTypeface(Typeface.DEFAULT,Typeface.BOLD);c.addView(codec);sub=txt("BTD700에서 직접 조회합니다.",13,GRAY);c.addView(sub);
 c=card("SIGNAL PATH");route=line(c,"휴대폰 → USB");connection=line(c,"동글 → 이어폰");transport=line(c,"동글 보고 전송 모드");quality=line(c,"동글 보고 음질");mode=line(c,"송신 모드");firmware=line(c,"펌웨어");updated=line(c,"최근 조회");
 c=card("USB ACCESS");allow=button(c,"BTD700 USB 권한 허용",()->scan(true));refresh=button(c,"지금 다시 조회",()->scan(true));c.addView(txt("최초 1회 조회 후 수동 조회만 수행합니다. 표시값은 마지막 조회 시점 기준입니다.",12,GRAY));
 c=card("DIAGNOSTICS");raw=txt("USB 응답 대기",12,GRAY);raw.setTextIsSelectable(true);raw.setVisibility(View.GONE);button(c,"상세 통신 로그 보기 / 닫기",()->raw.setVisibility(raw.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));c.addView(raw);
 button(c,"진단 정보 복사",()->{ClipboardManager clip=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);clip.setPrimaryClip(ClipData.newPlainText("BTD700 diagnostic",diagnostic));Toast.makeText(this,"복사됨",Toast.LENGTH_SHORT).show();});
 c.addView(txt("코덱은 동글 응답 기준이며 XZ10 기기명이나 실제 비트레이트·무손실 전송 여부는 별도로 검증되지 않습니다. 조회 실패 시 추측하지 않습니다.",12,GRAY));
 IntentFilter f=new IntentFilter(PERMISSION);f.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED);f.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(receiver,f);
 }
 @Override protected void onResume(){super.onResume();foreground=true;if(!initialScanDone||permissionReady){initialScanDone=true;permissionReady=false;scan(false);}else{UsbDevice d=find();String key=d==null?"":d.getDeviceName();if(!key.equals(deviceKey)){deviceKey=key;generation++;asked=false;reset(d==null?"BTD700 분리됨":"BTD700 연결됨 · 조회 버튼을 누르세요");allow.setEnabled(d!=null&&!usb.hasPermission(d));}}}
 @Override protected void onPause(){foreground=false;super.onPause();}
 @Override protected void onDestroy(){generation++;unregisterReceiver(receiver);io.shutdownNow();super.onDestroy();}
 UsbDevice find(){for(UsbDevice d:usb.getDeviceList().values())if(d.getVendorId()==Protocol.VID&&d.getProductId()==Protocol.PID)return d;return null;}
 void reset(String text){status.setText(text);codec.setText("미확인");sub.setText("BTD700 응답 없음");connection.setText("—");transport.setText("—");quality.setText("—");mode.setText("—");firmware.setText("—");updated.setText("—");diagnostic=text;raw.setText(text);}
 String audioRoute(){try{java.util.List<AudioDeviceInfo> list=audio.getAudioDevicesForAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());for(AudioDeviceInfo a:list)if(a.getType()==AudioDeviceInfo.TYPE_USB_DEVICE||a.getType()==AudioDeviceInfo.TYPE_USB_HEADSET)return "USB 오디오 · "+a.getProductName();return "USB 재생 경로 미확인";}catch(Exception e){return "경로 조회 미지원";}}
 void scan(boolean explicit){if(!foreground)return;UsbDevice d=find();route.setText(audioRoute());String key=d==null?"":d.getDeviceName();
 if(!key.equals(deviceKey)){deviceKey=key;generation++;asked=false;reset(d==null?"BTD700 USB 연결 필요":"BTD700 감지됨");}
 if(d==null){allow.setEnabled(false);return;}
 if(!usb.hasPermission(d)){reset("BTD700 감지 · USB 권한 필요");allow.setEnabled(true);if(!permissionPending&&(explicit||!asked)){asked=true;permissionPending=true;try{Intent intent=new Intent(PERMISSION).setPackage(getPackageName());usb.requestPermission(d,PendingIntent.getBroadcast(this,0,intent,PendingIntent.FLAG_MUTABLE|PendingIntent.FLAG_UPDATE_CURRENT));}catch(Exception e){permissionPending=false;status.setText("USB 권한 요청 실패: "+e.getClass().getSimpleName());}}return;}
 allow.setEnabled(false);if(working)return;working=true;refresh.setEnabled(false);status.setText("BTD700 조회 중");final int g=generation;
 io.execute(()->{Result result=read(d);ui.post(()->{working=false;refresh.setEnabled(true);if(g!=generation||isDestroyed())return;show(result);});});
 }
 static class Result{StringBuilder log=new StringBuilder();String error;boolean coherent=false;int state=-1,codec=-1,transport=-1,mode=-1,rate=-1,bits=-1,le=-1;String fw="미확인";}
 Result read(UsbDevice d){Result r=new Result();r.log.append("USB VID:PID 3542:3001\n");UsbDeviceConnection c=null;UsbInterface claimed=null;try{
 c=usb.openDevice(d);if(c==null)throw new Exception("USB 장치를 열 수 없음");
 UsbEndpoint in=null,out=null;
 // Restrict all claims to the exact BTD700 VID/PID and the observed vendor interface.
 // IF 0 is control HID, including consumer controls. Never claim IF 1 or audio interfaces.
 if(d.getVendorId()!=Protocol.VID||d.getProductId()!=Protocol.PID)throw new Exception("BTD700 ID 불일치");
 int candidates=0;
 for(int k=0;k<d.getInterfaceCount();k++){
 UsbInterface f=d.getInterface(k);
 r.log.append("IF ").append(f.getId()).append(" class ").append(f.getInterfaceClass()).append(" subclass ").append(f.getInterfaceSubclass()).append(" protocol ").append(f.getInterfaceProtocol()).append(" alt ").append(f.getAlternateSetting()).append("\n");
 UsbEndpoint fi=null,fo=null;
 for(int e=0;e<f.getEndpointCount();e++){
 UsbEndpoint x=f.getEndpoint(e);
 r.log.append(String.format(Locale.ROOT,"  EP %02X type=%d max=%d\n",x.getAddress(),x.getType(),x.getMaxPacketSize()));
 if(x.getType()==UsbConstants.USB_ENDPOINT_XFER_INT){if(x.getDirection()==UsbConstants.USB_DIR_IN)fi=x;else fo=x;}
 }
 if(!Protocol.candidate(f.getId(),f.getInterfaceClass(),f.getAlternateSetting(),f.getEndpointCount(),fi==null?0:fi.getMaxPacketSize(),fo==null?0:fo.getMaxPacketSize()))continue;
 candidates++;
 boolean ok=c.claimInterface(f,false);
 r.log.append("  claim(false)=").append(ok).append("\n");
 if(!ok){ok=c.claimInterface(f,true);r.log.append("  claim(true)=").append(ok).append("\n");}
 if(!ok)continue;
 claimed=f;in=fi;out=fo;
 int length=Protocol.reportLength(c.getRawDescriptors(),f.getId(),f.getAlternateSetting());
 if(length<=0||length>4096)length=256;
 byte[] desc=new byte[length];
 int n=c.controlTransfer(0x81,6,0x2200,f.getId(),desc,desc.length,700);
 r.log.append("  report descriptor requested=").append(length).append(" received=").append(n).append("\n");
 if(n<=0||!Protocol.vendorHid(desc,n)){if(n>0){r.log.append("  descriptor HEX: ");for(int z=0;z<n;z++)r.log.append(String.format(Locale.ROOT,"%02X",Protocol.u(desc[z])));r.log.append("\n");}
 r.log.append("  report signature mismatch; reject interface\n");
 c.releaseInterface(f);claimed=null;in=null;out=null;continue;
 }
 r.log.append("  control report 0x34 verified\n");
 break;
 }
 if(claimed==null)throw new Exception(candidates==0?"IF 0 제어 구조 불일치":"IF 0 접근 또는 리포트 검증 실패");
 r.log.append("HID IF ").append(claimed.getId()).append("\n");
 byte[] p=query(c,claimed,in,out,6,1,r);
 if(p==null||Protocol.u(p[0])>4)throw new Exception("HID 접근 완료 · BTD700 상태 응답 없음");
 r.state=Protocol.u(p[0]);
 p=query(c,claimed,in,out,5,1,r);r.codec=Protocol.mask(p);
 p=query(c,claimed,in,out,8,2,r);if(p!=null){r.bits=Protocol.u(p[0]);r.rate=Protocol.u(p[1]);}
 p=query(c,claimed,in,out,1,2,r);if(p!=null){r.mode=Protocol.u(p[0]);r.transport=Protocol.u(p[1]);}
 if(r.transport==2){p=query(c,claimed,in,out,7,1,r);if(p!=null)r.le=Protocol.u(p[0]);}
 p=query(c,claimed,in,out,0x12,3,r);r.fw=Protocol.firmware(p);
 p=query(c,claimed,in,out,6,1,r);if(Protocol.u(p[0])!=r.state){r.state=-1;r.codec=-1;r.log.append("State changed during scan; wait for next scan\n");}else r.coherent=true;
 if(r.codec<0)r.error="코덱 응답 미확인";
 }catch(Exception e){r.error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();r.log.append(r.error);}
 finally{if(c!=null){if(claimed!=null)c.releaseInterface(claimed);c.close();}}return r;}
 // USB Host interrupt transfers use UsbRequest rather than bulk endpoints.
 int interrupt(UsbDeviceConnection c,UsbEndpoint ep,byte[] data,int timeout)throws Exception{
 UsbRequest req=new UsbRequest();boolean queued=false;
 try{
 if(!req.initialize(c,ep))return -1;
 ByteBuffer buffer=ByteBuffer.allocateDirect(data.length);
 boolean input=ep.getDirection()==UsbConstants.USB_DIR_IN;
 if(!input){buffer.put(data);buffer.flip();}
 if(!req.queue(buffer))return -1;queued=true;
 long deadline=SystemClock.elapsedRealtime()+timeout;
 while(true){
 long remaining=deadline-SystemClock.elapsedRealtime();
 if(remaining<=0)throw new TimeoutException("HID interrupt timeout");
 UsbRequest done=c.requestWait(remaining);
 if(done==null)throw new java.io.IOException("HID request disconnected");
 if(done!=req)continue;
 queued=false;int n=buffer.position();
 if(input){buffer.flip();buffer.get(data,0,Math.min(n,data.length));}
 return n;
 }
 }finally{if(queued)req.cancel();req.close();}
 }
 byte[] query(UsbDeviceConnection c,UsbInterface f,UsbEndpoint in,UsbEndpoint out,int cmd,int min,Result r)throws Exception{
 byte[] q=Protocol.request(cmd);
 int sent;
 // Control interface has no OUT endpoint; HID output report uses SET_REPORT on EP0.
 sent=c.controlTransfer(0x21,9,0x0234,f.getId(),q,q.length,900);
 r.log.append("SET_REPORT IF ").append(f.getId()).append(" ");
 r.log.append(String.format(Locale.ROOT,"GET %02X send=%d ",cmd,sent));
 if(sent!=q.length){r.log.append("send failed\n");throw new java.io.IOException("HID 명령 전송 실패");}
 long until=SystemClock.elapsedRealtime()+2500;byte[] buf=new byte[64];int empty=0;
 while(SystemClock.elapsedRealtime()<until){
 int n;
 try{n=interrupt(c,in,buf,Math.max(1,(int)(until-SystemClock.elapsedRealtime())));}catch(TimeoutException e){r.log.append("IN timeout\n");throw new java.io.IOException("GET "+String.format(Locale.ROOT,"%02X",cmd)+" 응답 시간 초과",e);}
 if(n<0)throw new java.io.IOException("HID 입력 요청 실패");
 if(n==0){empty++;Thread.sleep(8);continue;}
 byte[] p=Protocol.payload(buf,n,cmd,min);
 if(p!=null){for(byte x:p)r.log.append(String.format(Locale.ROOT,"%02X ",Protocol.u(x)));r.log.append(" [payload=").append(p.length).append(", empty=").append(empty).append("]\n");return p;}
 r.log.append("ignored packet ");for(int x=0;x<Math.min(n,8);x++)r.log.append(String.format(Locale.ROOT,"%02X ",Protocol.u(buf[x])));r.log.append("\n");
 }
 r.log.append("no valid reply; empty completions=").append(empty).append("\n");throw new java.io.IOException("GET "+String.format(Locale.ROOT,"%02X",cmd)+" 응답 불일치/시간 초과");
 }
 void show(Result r){boolean music=r.state==3||(r.transport==2&&r.le==3&&r.state>=2);
 status.setText(r.error==null?"● BTD700 조회 완료 · 마지막 조회값":"● "+r.error);
 codec.setText(music?Protocol.codec(r.codec):r.state==2?"재생 대기":r.state==4?"음성 통화":r.state==1?"연결 안 됨":"미확인");
 sub.setText(music?(r.coherent?"마지막 조회 코덱 · 실제 비트레이트 별도":"부분 조회 · 마지막 연결 상태 재확인 전"):r.state==2?"동글 보고: "+Protocol.codec(r.codec)+" · 음악 재생 시 확인":"실시간 음악 코덱 확인 불가");
 connection.setText(Protocol.state(r.state));transport.setText(Protocol.transport(r.transport));quality.setText(music?Protocol.rate(r.rate)+" / "+Protocol.bits(r.bits):"재생 중 확인");mode.setText(Protocol.mode(r.mode));firmware.setText(r.fw);updated.setText(new java.text.SimpleDateFormat("HH:mm:ss",Locale.getDefault()).format(new Date()));route.setText(audioRoute());
 diagnostic=r.log.toString();raw.setText(diagnostic);
 }
}
