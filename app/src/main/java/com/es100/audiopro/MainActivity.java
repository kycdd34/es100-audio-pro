package com.es100.audiopro;
import android.app.*;
import android.os.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.Manifest;
import android.media.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 final int BG=0xff0b1019,CARD=0xff182331,GOLD=0xffe1c48c,WHITE=0xffedf2f8,GRAY=0xffa7b6c8,GREEN=0xff72dbb5;
 final Handler h=new Handler(Looper.getMainLooper());
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 int preferredTransport=0; volatile BluetoothSocket socket; volatile BluetoothGatt activeGatt; volatile int generation; volatile Session session;
 ScrollView sc; LinearLayout root,body,nav; TextView status; final Map<String,TextView> liveRows=new HashMap<>(); Dial liveDial; EqGraph liveEqGraph; byte[] eqDraft; TextView eqDraftStatus; boolean polling=false; int tab=0; volatile boolean busy=false,ready=false; String message="연결 대기";
 volatile byte[] details,extra,state,eq,battery; String deviceAddress="";
 AudioManager audio; volatile boolean sourceAttempted=false; String sourceStatus="100% 목표 · 조건 확인 중"; volatile boolean foreground=false;
 final String[] bands={"31.5","63","125","250","500","1k","2k","4k","8k","16k"};
 final String[] codecs={"SBC","AAC","aptX","aptX HD","LDAC"};
 interface Task {void run(Session s)throws Exception;}
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 int u(byte b){return Es100Protocol.u(b);} int s16(byte[] p,int i){return Es100Protocol.s16(p,i);}
 byte[] word(int n){return Es100Protocol.word(n);}
 int input(byte[] p){return Es100Protocol.input(p);} int activeVolume(byte[] p){return s16(p,Es100Protocol.MAIN);} int volume(){return activeVolume(state);} String db(int n){return String.format(Locale.ROOT,"%.1f dB",n/256.0);}
 boolean valid(byte[] p,int n){return p!=null&&p.length>=n;}
 String controlBlock(){if(!ready||session==null)return "기기 연결 필요";if(!supported())return "펌웨어 2.0.2만 지원";if(session.ble!=null)return "Classic 연결 필요 · BLE 제어 미검증";if(!foreground)return "앱 화면 활성화 필요";return "";} boolean canWrite(){return controlBlock().isEmpty();}
 boolean activeHigh(byte[] p){return Es100Protocol.high(p);}
 int volumeCeiling(byte[] p,byte[] lim){return VolumePolicy.ceiling(activeHigh(p),s16(lim,8));}
 boolean volumeContext(byte[] p){return valid(p,16)&&(p[3]&128)==0;}
 boolean supported(){return valid(details,9)&&u(details[6])==2&&u(details[7])==0&&u(details[8])==2;}
 GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
 TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,dp(4),0,dp(4));return t;}
 String help(String k){
 if(k.contains("ANALOG VOLUME")||k.contains("아날로그 볼륨"))return "ES100 내부 아날로그 증폭단의 음량입니다. 값이 0 dB에 가까울수록 소리가 커집니다. 다이얼 회전 중 설정을 순차 전송하며 실제 기기 응답을 확인합니다. 표시값은 실제 출력 음압을 보장하지 않습니다.";
 if(k.contains("DIGITAL SOURCE")||k.contains("휴대폰 미디어")||k.contains("자동 최대화"))return "휴대폰 소스 음량의 목표는 100%입니다. ES100의 음소거, 낮은 메인 볼륨, 재생 중지 및 출력 경로를 확인한 경우에만 연결당 한 번 자동 설정합니다. 실제 음량은 아날로그 다이얼로 조절합니다.";
 
 if(k.contains("음소거"))return "ES100의 출력 음소거를 켜거나 끕니다. 해제하면 이전 음량이 복원됩니다. 별도 확인창은 표시하지 않으며 높은 음량에서는 안전 제한이 적용됩니다.";
 if(k.contains("Bluetooth codec"))return "블루투스 오디오 압축 방식입니다. SBC, AAC, aptX, aptX HD, LDAC 등은 송신기와 수신기 모두 지원해야 합니다. USB PCM은 블루투스 코덱을 사용하지 않습니다.";
 if(k.contains("샘플레이트")||k.contains("비트 / 출력")||k.contains("LIVE AUDIO"))return "입력 방식, 초당 샘플 수(kHz), 비트 깊이와 아날로그 출력 모드를 표시합니다. 높은 숫자만으로 음질이 보장되지는 않습니다.";
 if(k.contains("USB 오디오 형식"))return "ES100의 USB PCM 형식 설정입니다. 변경 후 재연결 또는 기기 재시작이 필요할 수 있습니다.";if(k.contains("USB 충전"))return "USB 연결 시 ES100 충전 기능을 켜거나 끕니다.";if(k.contains("오디오 연결")||k.contains("EARSTUDIO CONNECTION"))return "ES100은 음악 입력(USB 또는 Bluetooth)과 설정 제어(Bluetooth Classic 또는 BLE)를 별도로 사용합니다. USB로 듣더라도 제어 연결이 필요합니다.";
 if(k.contains("Preamp"))return "EQ 전체의 디지털 게인을 조절합니다. 특정 대역을 올릴 때 프리앰프를 낮추면 디지털 클리핑 방지에 도움이 됩니다.";
 if(k.endsWith(" Hz")){String f=k.replace(" Hz","");String[] desc={"초저역과 깊은 울림","저음의 무게감","베이스와 킥의 펀치","따뜻함과 저중역","중역의 두께","보컬 중심과 악기 질감","보컬 명료도와 존재감","선명도와 자음","고음의 반짝임과 치찰음","공기감과 초고역"};for(int i=0;i<bands.length;i++)if(bands[i].equals(f))return f+" Hz 대역: "+desc[i]+". 올리면 해당 대역이 강조되고 내리면 줄어듭니다.";}
 if(k.contains("EQ Q"))return "EQ 필터가 영향을 주는 주파수 폭입니다. Wide는 넓고 완만하게, Narrow는 좁고 집중적으로 보정합니다.";
 if(k.contains("EQ")||k.contains("HARDWARE DSP")||k.contains("Flat")||k.contains("프리셋"))return "ES100 내부 DSP의 10밴드 그래픽 이퀄라이저입니다. Flat은 모든 게인을 0 dB로 설정합니다. 프리셋은 프리앰프와 10개 대역을 저장하거나 불러옵니다.";
 if(k.contains("DAC 필터")||k.contains("AK4375A"))return "DAC의 디지털 재구성 필터입니다. Sharp는 급격한 감쇠, Slow는 완만한 감쇠, Short Delay는 짧은 지연을 목표로 합니다. 차이는 음원과 청취 조건에 따라 작을 수 있습니다.";
 if(k.contains("오버샘플링"))return "DSP 내부 샘플링 처리 배율을 1×, 2×, 4×로 설정합니다. 원본 음원의 정보량이 늘어나는 것은 아닙니다.";
 if(k.contains("DCT"))return "Radsone의 디지털 음향 처리 기능(Distinctive Clear Technology)입니다. 처리 강도를 0~10으로 선택합니다. 취향에 따라 낮은 값부터 비교하세요.";
 if(k.contains("Crossfeed"))return "좌우 채널 신호를 일부 섞어 헤드폰의 과도한 좌우 분리감을 완화합니다. 스피커와 유사한 공간감을 목표로 하며 0은 끄기입니다.";
 if(k.contains("주변 소리")||k.contains("AMBIENT"))return "ES100 내장 마이크로 주변 소리를 음악에 혼합하는 기능입니다. 주변 위험을 완전히 감지할 수 있다는 의미는 아닙니다.";
 if(k.contains("배터리 보호"))return "배터리의 수명 관리를 위한 ES100 자체 충전 관리 기능입니다. 기기 펌웨어 설정을 변경합니다.";
 if(k.contains("배터리"))return "ES100에서 읽어온 배터리 잔량 또는 전압입니다. 휴대폰 배터리와 별개이며 연결 상태에 따라 갱신됩니다.";
 if(k.contains("펌웨어")||k.contains("DEVICE INFORMATION"))return "ES100 내부 소프트웨어 버전과 하드웨어 상태입니다. 현재 제어 기능은 2.0.2 기준으로 구현되었습니다.";
 if(k.contains("앰프 모드")||k.contains("출력 모드"))return "3.5 mm 싱글엔드 및 2.5 mm 밸런스 출력의 증폭 모드입니다. High 모드는 출력이 커질 수 있습니다. 현재는 조회만 지원합니다.";
 if(k.contains("볼륨 제한"))return "ES100 펌웨어의 최대 볼륨 제한입니다. 수동 음량 증가 상한은 Normal -15 dB, High -20 dB이며 기기 제한도 함께 적용됩니다.";
 if(k.contains("새로 읽기"))return "기기에 설정 조회 명령을 보내 현재 실제 설정으로 화면을 갱신합니다.";
 if(k.contains("연결 해제"))return "앱의 설정 제어 연결을 종료합니다. 음악 재생 연결과는 별개입니다.";
 return "현재 기기의 "+k+" 설정입니다. 연결된 기기에서 읽어오거나 지원되는 경우 변경할 수 있습니다.";
 }
 void explain(String k){new AlertDialog.Builder(this).setTitle(k).setMessage(help(k)).setPositiveButton("닫기",null).show();}
 TextView infoIcon(String k){TextView t=label("ⓘ",19,GOLD);t.setGravity(Gravity.CENTER);t.setContentDescription(k+" 설명");t.setOnClickListener(v->explain(k));return t;}
 void heading(LinearLayout l,String s){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);TextView t=label(s,12,GOLD);r.addView(t,new LinearLayout.LayoutParams(0,-2,1));r.addView(infoIcon(s),new LinearLayout.LayoutParams(dp(44),dp(44)));t.setOnClickListener(v->explain(s));l.addView(r);}
 LinearLayout card(LinearLayout parent){LinearLayout c=col();c.setBackground(bg(CARD,18));c.setPadding(dp(16),dp(13),dp(16),dp(13));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);parent.addView(c,p);return c;}
 Button button(LinearLayout p,String s,Runnable action,boolean enable){Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextColor(enable?WHITE:GRAY);b.setBackgroundTintList(ColorStateList.valueOf(0xff29394b));b.setEnabled(enable);LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);r.addView(b,new LinearLayout.LayoutParams(0,dp(50),1));r.addView(infoIcon(s),new LinearLayout.LayoutParams(dp(40),dp(48)));p.addView(r);b.setOnClickListener(v->action.run());b.setOnLongClickListener(v->{explain(s);return true;});return b;}
 void row(LinearLayout p,String a,String b){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);TextView x=label(a,14,GRAY),y=label(b,15,WHITE);r.addView(x,new LinearLayout.LayoutParams(0,-2,1));r.addView(y);liveRows.put(a,y);r.addView(infoIcon(a),new LinearLayout.LayoutParams(dp(40),dp(44)));x.setOnClickListener(v->explain(a));p.addView(r);}
 @Override public void onCreate(Bundle b){super.onCreate(b);audio=getSystemService(AudioManager.class);
 root=col();root.setBackgroundColor(BG);setContentView(root);
 root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(16)+x.left,dp(8)+x.top,dp(16)+x.right,dp(8)+x.bottom);return i;});root.requestApplyInsets();
 root.addView(label("HIGH FIDELITY  /  REFERENCE SERIES",11,GOLD));TextView title=label("ES100 PRO 3.6",30,WHITE);title.setTypeface(Typeface.create("sans-serif-medium",0));root.addView(title);status=label(message,13,GREEN);root.addView(status);
 sc=new DialScrollView(this);body=col();sc.addView(body);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));nav=new LinearLayout(this);root.addView(nav);render();
 }
 void render(){if(body==null)return;int savedY=sc==null?0:sc.getScrollY();status.setText(message);liveRows.clear();liveDial=null;liveEqGraph=null;eqDraftStatus=null;body.removeAllViews();nav.removeAllViews();String[] tabs={"볼륨","EQ","사운드","기기"};for(int i=0;i<4;i++){final int t=i;TextView v=label(tabs[i],14,tab==i?GOLD:GRAY);v.setGravity(Gravity.CENTER);v.setBackground(bg(tab==i?CARD:BG,12));nav.addView(v,new LinearLayout.LayoutParams(0,dp(52),1));v.setOnClickListener(w->{if(!rotating&&!busy){tab=t;if(sc!=null)sc.scrollTo(0,0);render();}});}
 if(!ready){LinearLayout c=card(body);heading(c,"EARSTUDIO CONNECTION");c.addView(label("ES100 제어 연결",23,WHITE));button(c,"EarStudio 연결",()->{preferredTransport=0;start();},!busy);button(c,"USB DAC 연동 (자동 제어 연결)",()->{preferredTransport=0;start();},!busy);button(c,"BLE 조회 연결",()->{preferredTransport=1;start();},!busy);button(c,"Bluetooth Classic 연결",()->{preferredTransport=2;start();},!busy);c.addView(label("USB DAC 음악 입력과 설정 통신은 별개입니다. USB 사용 시에도 Classic 제어를 먼저 연결합니다. 다른 EarStudio 앱은 종료해 주세요.",12,GRAY));button(c,"연결 해제",()->disconnect(),true);return;}
 boolean can=canWrite()&&!busy;
 if(tab==0){LinearLayout c=card(body);heading(c,"LIVE AUDIO");int codec=u(extra[3])&15;row(c,"오디오 연결",input(state)==1?"USB DAC":input(state)>=2?"Bluetooth":"대기");row(c,"제어 통신",session!=null&&session.ble!=null?"BLE · 조회 전용":"Classic");row(c,"Android USB 출력",usbAudioActive()?"감지됨":"미감지");row(c,"Bluetooth codec",input(state)==1?"USB PCM":input(state)==0?"대기 (마지막: "+(codec<codecs.length?codecs[codec]:"미확인")+")":codec<codecs.length?codecs[codec]:"알 수 없음");row(c,"입력 / 샘플레이트",new String[]{"대기","USB","Bluetooth 1","Bluetooth 2"}[(u(state[4])>>6)&3]+" / "+new String[]{"44.1","48","88.2","96"}[(u(state[4])>>2)&3]+" kHz");row(c,"비트 / 출력",((state[5]&8)!=0?"24":"16")+" bit / "+((state[6]&1)!=0?"3.5 mm":"2.5 mm"));row(c,"배터리",(u(state[1])&127)+"%");
 c=card(body);heading(c,input(state)==1?"USB DAC / ANALOG VOLUME":"PRECISION ANALOG VOLUME");liveDial=new Dial(this,s16(state,7)/256f,!busy);c.addView(liveDial,new LinearLayout.LayoutParams(-1,dp(240)));c.addView(label("원형 테두리를 따라 회전 · 반시계 감소 / 시계 증가 · 조작 중 기기에 순차 적용",12,GRAY));row(c,"메인 볼륨",db(s16(state,7)));row(c,"앱 증가 상한",db(volumeCeiling(state,extra)));row(c,"통화 볼륨",db(s16(state,9)));row(c,"USB 소스 볼륨",db(s16(state,11)));if(input(state)==1)c.addView(label("USB PCM 재생 · 본체 메인 아날로그 볼륨 제어는 Classic 연결 사용. USB 소스 볼륨은 별도 조회값입니다.",12,GRAY));c.addView(label("소스 100% 목표 · 아날로그 다이얼로 음량 조절",14,GOLD));button(c,"입력 및 볼륨 새로 읽기",()->task(s->{refresh(s);}),!busy);
 LinearLayout buttons=new LinearLayout(this);c.addView(buttons);for(int delta:new int[]{-128,128}){Button b=new Button(this);b.setAllCaps(false);b.setText(delta<0?"− 0.5 dB":"+ 0.5 dB");b.setTextColor(GOLD);b.setEnabled(can&&volumeContext(state));buttons.addView(b,new LinearLayout.LayoutParams(0,dp(52),1));b.setOnClickListener(v->changeVolume(delta));}
 button(c,(state[5]&128)!=0?"음소거 해제":"음소거",()->mute((state[5]&128)==0),can&&volumeContext(state));
 c=card(body);heading(c,"DIGITAL SOURCE");row(c,"휴대폰 미디어 볼륨",sourcePercent()+"%");row(c,"디지털 최대화 상태",sourceStatus);c.addView(label("목표 100% · 음량 조절은 아날로그 다이얼 사용. 재생 중 또는 음소거 미확인 시 자동 상승하지 않습니다.",12,GRAY));}

 else if(tab==1){LinearLayout c=card(body);heading(c,"HARDWARE DSP / 10 BAND");if(!valid(eq,13)){c.addView(label("EQ 읽기 실패",16,WHITE));button(c,"EQ 다시 조회",()->task(a->{eq=a.query(0x50);}),!busy);return;}if(eqDraft==null)eqDraft=Arrays.copyOfRange(eq,2,13);liveEqGraph=new EqGraph(this,eq.clone());liveEqGraph.preview(eqDraft);c.addView(liveEqGraph,new LinearLayout.LayoutParams(-1,dp(145)));eqDraftStatus=label(eqStatus(),12,GOLD);c.addView(eqDraftStatus);button(c,eq[1]!=0?"EQ 사용 중 · 끄기":"EQ 꺼짐 · 켜기",()->{int n=eq[1]==0?1:0;write(0x0141,new byte[]{(byte)n},0x0050,p->valid(p,13)&&p[1]==n);},can);
 gain(c,"Preamp",0,eqDraft[0],can);for(int i=0;i<10;i++)gain(c,bands[i]+" Hz",i+1,eqDraft[i+1],can);button(c,"EQ 적용 · 전체 11개 값 전송",()->applyDraft(),can);button(c,"편집 취소 · 기기값 복원",()->{eqDraft=Arrays.copyOfRange(eq,2,13);render();},!busy);
 if(valid(eq,16))choice(c,"EQ Q",new String[]{"Wide 0.707","Narrow 1.414"},s16(eq,14)==2896?0:1,i->{int q=i==0?2896:5791;write(0x0146,word(q),0x0050,p->valid(p,16)&&s16(p,14)==q);},can);
 button(c,"Flat 초기화 (편집)",()->{eqDraft=new byte[11];render();},can);button(c,"현재 편집 EQ 프리셋 저장",()->savePreset(),!busy);button(c,"저장 프리셋 불러오기",()->loadPreset(),can);}
 else if(tab==2){LinearLayout c=card(body);heading(c,"AK4375A / DIGITAL PROCESSING");choice(c,"DAC 필터",new String[]{"Sharp","Slow","Short Delay Sharp","Short Delay Slow"},u(state[3])&3,i->write(0x0123,new byte[]{(byte)i},0x0010,p->valid(p,16)&&(u(p[3])&3)==i),can);
 choice(c,"오버샘플링",new String[]{"1×","2×","4×"},(u(state[2])>>5)&3,i->write(0x0121,new byte[]{(byte)i},0x0010,p->valid(p,16)&&((u(p[2])>>5)&3)==i),can);
 level(c,"DCT",(state[2]&128)!=0?u(state[2])&15:0,i->write(0x0102,new byte[]{(byte)i},0x0010,p->valid(p,16)&&((p[2]&128)!=0?u(p[2])&15:0)==i),can);
 if(valid(details,16))level(c,"Crossfeed",u(details[13])&15,i->write(0x0120,new byte[]{(byte)i},0,p->valid(p,16)&&(u(p[13])&15)==i),can);
 c=card(body);heading(c,"AMBIENT / BATTERY");button(c,(state[14]&128)!=0?"주변 소리 끄기":"주변 소리 켜기",()->{int n=(state[14]&128)==0?1:0;write(0x0180,new byte[]{(byte)n},0x0010,p->valid(p,16)&&((p[14]&128)!=0?1:0)==n);},can);button(c,(extra[3]&128)!=0?"배터리 보호 끄기":"배터리 보호 켜기",()->{int n=(extra[3]&128)==0?1:0;write(0x0157,new byte[]{(byte)n},1,p->valid(p,11)&&((p[3]&128)!=0?1:0)==n);},can);}
 else {LinearLayout c=card(body);heading(c,"DEVICE INFORMATION");row(c,"펌웨어",u(details[6])+"."+u(details[7])+"."+u(details[8]));row(c,"기기 볼륨 제한",db(s16(extra,8)));if(valid(battery,4))row(c,"배터리 전압",((u(battery[2])<<8)|u(battery[3]))+" mV");row(c,"앰프 모드",(state[6]&1)!=0?((state[6]&64)!=0?"3.5 mm High":"3.5 mm Normal"):((state[6]&32)!=0?"2.5 mm High":"2.5 mm Normal"));c.addView(label("출력 모드 및 최대 음량 제한 변경은 이번 버전에서 제외했습니다.",12,GRAY));LinearLayout usb=card(body);heading(usb,"USB DAC SETTINGS");row(usb,"USB 입력",input(state)==1?"사용 중":"대기");row(usb,"USB 소스 음량 조회",db(s16(state,11)));row(usb,"제어 연결",session!=null&&session.ble!=null?"BLE · 조회 전용":"Classic");if(valid(extra,11)){choice(usb,"USB 오디오 형식",new String[]{"48 kHz / 16 bit","48 kHz / 24 bit (Mac)","44.1 / 48 kHz / 16 bit"},(u(extra[10])>>1)&3,i->write(0x01A0,new byte[]{(byte)i},1,p->valid(p,11)&&((u(p[10])>>1)&3)==i),can);}button(usb,(state[5]&1)!=0?"USB 충전 끄기":"USB 충전 켜기",()->{int n=(state[5]&1)==0?1:0;write(0x0151,new byte[]{(byte)n},0x10,p->valid(p,16)&&(u(p[5])&1)==n);},can);usb.addView(label("USB 형식 변경은 재연결/재시작이 필요할 수 있습니다. 앱은 기기를 자동 재시작하지 않습니다.",12,GRAY));button(c,"기기 설정 새로 읽기",()->task(s->{refresh(s);}),!busy);button(c,"연결 해제",()->disconnect(),true);}
 if(busy)body.addView(label("기기 응답 확인 중…",12,GREEN));if(sc!=null)sc.post(()->sc.scrollTo(0,savedY));
 }
 interface Check{boolean ok(byte[] p);} interface Pick{void run(int n);}
 void choice(LinearLayout c,String title,String[] opts,int current,Pick pick,boolean enabled){button(c,title+"  ·  "+(current>=0&&current<opts.length?opts[current]:"알 수 없음"),()->new AlertDialog.Builder(this).setTitle(title).setSingleChoiceItems(opts,current,(d,i)->{d.dismiss();pick.run(i);}).setNegativeButton("취소",null).show(),enabled);}
 void level(LinearLayout c,String title,int n,Pick pick,boolean enabled){String[] opts=new String[11];for(int i=0;i<=10;i++)opts[i]=""+i;choice(c,title,opts,n,pick,enabled);}
 String eqStatus(){return eqDraft==null||!valid(eq,13)?"기기 EQ 조회 필요":Arrays.equals(eqDraft,Arrays.copyOfRange(eq,2,13))?"기기값과 편집값 일치":"편집 중 · 적용 버튼으로 기기에 전송";}
 void refreshEqPreview(){if(liveEqGraph!=null&&eqDraft!=null)liveEqGraph.preview(eqDraft);if(eqDraftStatus!=null)eqDraftStatus.setText(eqStatus());}
 void gain(LinearLayout c,String name,int index,int value,boolean enabled){
 LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);
 TextView a=label(name,12,GRAY),v=label(String.format(Locale.ROOT,"%+.1f",value/10f),13,GOLD);
 r.addView(a,new LinearLayout.LayoutParams(dp(64),-2));SeekBar bar=new SeekBar(this);bar.setMax(240);bar.setProgress(Math.max(0,Math.min(240,value+120)));bar.setEnabled(enabled);bar.setProgressTintList(ColorStateList.valueOf(GOLD));r.addView(bar,new LinearLayout.LayoutParams(0,dp(42),1));r.addView(v,new LinearLayout.LayoutParams(dp(48),-2));r.addView(infoIcon(name),new LinearLayout.LayoutParams(dp(36),dp(44)));a.setOnClickListener(w->explain(name));c.addView(r);
 bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int x,boolean user){v.setText(String.format(Locale.ROOT,"%+.1f",(x-120)/10f));if(user&&eqDraft!=null&&!busy){eqDraft[index]=(byte)(x-120);refreshEqPreview();}}public void onStartTrackingTouch(SeekBar b){b.getParent().requestDisallowInterceptTouchEvent(true);}public void onStopTrackingTouch(SeekBar b){b.getParent().requestDisallowInterceptTouchEvent(false);}});
 }
 void applyDraft(){if(eqDraft==null||!canWrite()||busy)return;applyGains(eqDraft.clone());}
 void applyGains(byte[] gains){if(!Es100Protocol.validCommand(0x0144,gains)){message="EQ 범위 오류";render();return;}final byte[] desired=gains.clone();write(0x0144,desired,0x0050,p->valid(p,13)&&Arrays.equals(desired,Arrays.copyOfRange(p,2,13)));}
 void savePreset(){if(!valid(eq,13))return;EditText t=new EditText(this);t.setSingleLine();new AlertDialog.Builder(this).setTitle("프리셋 이름").setView(t).setPositiveButton("저장",(d,w)->{String n=t.getText().toString().trim();if(!n.isEmpty())getSharedPreferences("presets",0).edit().putString(n,android.util.Base64.encodeToString(eqDraft==null?Arrays.copyOfRange(eq,2,13):eqDraft.clone(),2)).apply();}).setNegativeButton("취소",null).show();}
 void loadPreset(){Map<String,?> m=getSharedPreferences("presets",0).getAll();String[] names=m.keySet().toArray(new String[0]);Arrays.sort(names);if(names.length==0){message="저장된 프리셋 없음";render();return;}new AlertDialog.Builder(this).setTitle("프리셋 선택").setItems(names,(d,i)->{byte[] a=android.util.Base64.decode((String)m.get(names[i]),2);if(Es100Protocol.validCommand(0x0144,a)){eqDraft=a.clone();render();}}).show();}
 // A single coalesced, user-driven gesture. No queue of old volume commands.
 final class VolumeDrag {
  final Session link; final int gen; final byte[] path; final Dial dial;
  volatile int target; volatile boolean held=true,cancelled=false;
  boolean started=false;
  VolumeDrag(Dial d,int initial){dial=d;target=initial;link=session;gen=generation;path=state.clone();}
 }
 VolumeDrag dragCommand;
 void updateDrag(VolumeDrag d,int target){
  if(d==null||d.cancelled||d.gen!=generation||d!=dragCommand)return;
  d.target=target;
  if(d.started)return;
  if(busy||!canWrite()||target==activeVolume(d.path))return;
  d.started=true;busy=true;status.setText("볼륨 연속 조절 중");
  worker.execute(()->runDrag(d));
 }
 void finishDrag(VolumeDrag d,boolean cancel){
  if(d==null)return;
  if(cancel)d.cancelled=true;
  d.held=false;
  if(!d.started&&dragCommand==d){dragCommand=null;if(valid(state,16))d.dial.sync(activeVolume(state)/256f);}
 }
 boolean liveDrag(VolumeDrag d){return d.gen==generation&&!d.cancelled&&canWrite()&&session==d.link;}
 void runDrag(VolumeDrag d){
  String result="볼륨 조절 완료";boolean releaseIncreaseSent=false;
  try{
   if(!liveDrag(d))return;
   byte[] f=d.link.query(0x10),lim=d.link.query(1);
   if(!valid(f,16)||!valid(lim,10))throw new IOException("볼륨 조회 실패");
   state=f;extra=lim;
   if(!volumeContext(f)||!Es100Protocol.samePath(d.path,f)||!VolumePolicy.valid(activeVolume(f))){result="출력 상태 변경 · 현재 값으로 갱신";return;}
   int confirmed=activeVolume(f);long verifiedAt=SystemClock.elapsedRealtime();
   while(liveDrag(d)){
    int desired=d.target;
    boolean held=d.held;
    int next=VolumePolicy.dragStep(confirmed,desired,volumeCeiling(f,lim),held,releaseIncreaseSent);
    if(next==confirmed){if(!held){if(desired>confirmed)result=confirmed>=volumeCeiling(f,lim)?"증가 상한 "+db(volumeCeiling(f,lim)):"볼륨 적용: "+db(confirmed)+" · 추가 증가 시 계속 회전";break;}Thread.sleep(25);continue;}
    // A recent confirmed reply is already a hardware state read. Refresh after an idle gap.
    if(SystemClock.elapsedRealtime()-verifiedAt>300){
     byte[] fresh=d.link.query(0x10);
     if(!valid(fresh,16))throw new IOException("볼륨 조회 실패");
     state=fresh;verifiedAt=SystemClock.elapsedRealtime();
     if(!volumeContext(fresh)||!Es100Protocol.samePath(f,fresh)||activeVolume(fresh)!=confirmed||(input(f)==1&&s16(fresh,Es100Protocol.USB)!=s16(f,Es100Protocol.USB))){result="기기 상태 변경 · 조절 중지";break;}
     if(!liveDrag(d))break;
     next=VolumePolicy.dragStep(confirmed,d.target,volumeCeiling(fresh,lim),d.held,releaseIncreaseSent);
     if(next==confirmed){if(!d.held)break;continue;}
    }
    if(!liveDrag(d))break;
    // Latest user target only, with at most one final 0.5 dB increase after release.
    int latest=VolumePolicy.dragStep(confirmed,d.target,volumeCeiling(f,lim),d.held,releaseIncreaseSent);
    if(latest!=next)continue;
    if(!d.held&&next>confirmed)releaseIncreaseSent=true;
    byte[] reply=d.link.change(0x0110,word(next),0x10);
    if(!valid(reply,16))throw new IOException("볼륨 응답 오류");
    state=reply;
    if(!Es100Protocol.samePath(f,reply)||activeVolume(reply)!=next||(input(f)==1&&s16(reply,Es100Protocol.USB)!=s16(f,Es100Protocol.USB))){result="볼륨 응답 불일치 · 요청 "+db(next)+" / 실제 "+db(activeVolume(reply));break;}
    confirmed=next;verifiedAt=SystemClock.elapsedRealtime();
    final int actual=confirmed;
    h.post(()->{if(d.gen==generation&&dragCommand==d){setLive("메인 볼륨",db(actual));status.setText("볼륨 적용: "+db(actual));d.dial.invalidate();}});
    result="볼륨 적용: "+db(confirmed);
    // On release, finish the newest attenuation target, not an old in-flight target.
    // A release allows at most one explicitly requested upward step, never a queued ramp.
   }
  }catch(Exception e){
   if(d.gen==generation){d.cancelled=true;fail(d.gen,e);}return;
  }finally{
   final String end=result;
   h.post(()->{if(d.gen!=generation||dragCommand!=d)return;dragCommand=null;busy=false;
    if(d.dial.dragging)d.dial.endTouch(false);if(valid(state,16)){d.dial.sync(activeVolume(state)/256f);setLive("메인 볼륨",db(activeVolume(state)));setLive("앱 증가 상한",db(volumeCeiling(state,extra)));}
    message=end;status.setText(end);});
  }
 }
 void changeVolume(int delta){requestVolume(activeVolume(state),activeVolume(state)+delta);}
 void requestVolume(int initial,int requested){
 if(busy||requested==initial)return;
 if(!canWrite()){message=controlBlock();render();return;}
 final byte[] gestureState=state.clone();
 task(s->{
 byte[] f=s.query(0x0010),lim=s.query(1);
 if(!valid(f,16)||!valid(lim,10))throw new IOException("볼륨 조회 실패");
 state=f;extra=lim;int cur=activeVolume(f);
 if(!canWrite()||!volumeContext(f)||!VolumePolicy.valid(cur)){message=!canWrite()?controlBlock():(f[3]&128)!=0?"통화 중 메인 볼륨 조절 불가":"기기 볼륨 범위 오류";return;}
 
 if(!Es100Protocol.samePath(gestureState,f)){message="출력 상태 변경 · 현재 값 갱신";return;}
 int cap=volumeCeiling(f,lim),target=VolumePolicy.target(initial,requested,cur,cap);
 if(target==cur){message=requested>initial?(cur>=cap?"증가 상한 "+db(cap)+" · 현재 "+db(cur)+" · 기기 제한 "+db(s16(lim,8)):"현재 기기값이 요청값 이상 · "+db(cur)):"최저 볼륨 또는 이미 감소됨 · "+db(cur);return;}
 int confirmed=cur;
 while(confirmed!=target){
 if(!canWrite()){message=controlBlock();return;}
 byte[] before=s.query(0x0010);
 if(!valid(before,16))throw new IOException("볼륨 상태 응답 오류");
 state=before;
 if(!volumeContext(before)||!Es100Protocol.samePath(before,f)||activeVolume(before)!=confirmed||(input(f)==1&&s16(before,Es100Protocol.USB)!=s16(f,Es100Protocol.USB))){message="기기 상태 변경 · 예상 "+db(confirmed)+" / 실제 "+db(activeVolume(before))+" · 추가 전송 중지";return;}
 int step=VolumePolicy.next(confirmed,target);
 byte[] p=s.change(0x0110,word(step),0x0010);
 if(!valid(p,16))throw new IOException("볼륨 응답 길이 오류");
 state=p;
 if(!Es100Protocol.samePath(p,f)||activeVolume(p)!=step||(input(f)==1&&s16(p,Es100Protocol.USB)!=s16(f,Es100Protocol.USB))){message="볼륨 응답 불일치 · 요청 "+db(step)+" / 기기 "+db(activeVolume(p))+" · 추가 전송 중지";return;}
 confirmed=activeVolume(p);
 }
 message="볼륨 적용: "+db(confirmed);
 });
 }
 void mute(boolean m){if(!canWrite())return;write(0x0111,new byte[]{(byte)(m?1:0)},0x0010,p->valid(p,16)&&((p[5]&128)!=0)==m);}
 void sourceInfo(String text){sourceStatus=text;setLive("디지털 최대화 상태",text);setLive("휴대폰 미디어 볼륨",sourcePercent()+"%");}
 boolean sourceRouteReady(int g){return g==generation&&canWrite()&&routeMode()==2&&!audio.isVolumeFixed()&&!audio.isMusicActive()&&audio.getMode()==AudioManager.MODE_NORMAL;}
 void maybeMaxSource(){
 if(!ready||busy||rotating||polling||session==null||!foreground)return;
 if(sourcePercent()==100){sourceInfo(sourceAttempted?"100% · 실제 출력값 확인 필요":"100% · 현재 음량 유지");return;}
 if(sourceAttempted){sourceInfo("자동 상승 재시도 안 함 · 현재 음량 유지");return;}
 if(!canWrite()||routeMode()!=2||audio.isVolumeFixed()){sourceInfo("ES100 Bluetooth 오디오 경로 확인 필요");return;}
 if(audio.isMusicActive()||audio.getMode()!=AudioManager.MODE_NORMAL){sourceInfo("재생 중 · 자동 상승 보류");return;}
 if(!valid(state,16)||!Es100Protocol.sourceMaxEligible(state)){sourceInfo("재생 중지 · 음소거 · 메인 -60 dB 필요");return;}
 task(s->{
 int g=s.g;byte[] f=s.query(0x10);
 if(!valid(f,16))throw new IOException("디지털 설정 전 기기 조회 실패");
 state=f;
 if(!sourceRouteReady(g)||!Es100Protocol.sourceMaxEligible(f)){sourceStatus="조건 변경 · 현재 음량 유지";message=sourceStatus;return;}
 int old=audio.getStreamVolume(AudioManager.STREAM_MUSIC),max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
 if(old>=max){sourceStatus="100% · 기존 음량 유지";return;}
 sourceAttempted=true;
 try{
 if(!sourceRouteReady(g)){sourceStatus="경로 변경 · 최대화 취소";return;}
 audio.setStreamVolume(AudioManager.STREAM_MUSIC,max,0);
 Thread.sleep(350);
 byte[] after=s.query(0x10);
 if(valid(after,16))state=after;
 if(!valid(after,16)||!sourceRouteReady(g)||!Es100Protocol.sourceMaxEligible(after)||!Es100Protocol.samePath(f,after)||activeVolume(after)!=activeVolume(f)||audio.getStreamVolume(AudioManager.STREAM_MUSIC)!=max){
 if(g==generation&&routeMode()==2&&audio.getStreamVolume(AudioManager.STREAM_MUSIC)>old)audio.setStreamVolume(AudioManager.STREAM_MUSIC,old,0);
 sourceStatus="최대화 검증 불일치 · 이전 소스값 복구 시도";
 message=sourceStatus+" · 기기 음소거 상태 확인";return;}
 sourceStatus="100% · 아날로그 값 유지 확인";message="소스 100% · 음소거 유지";
 }catch(Exception e){
 if(g==generation&&routeMode()==2){try{if(audio.getStreamVolume(AudioManager.STREAM_MUSIC)>old)audio.setStreamVolume(AudioManager.STREAM_MUSIC,old,0);}catch(Exception ignored){}}
 sourceStatus="최대화 확인 실패 · 자동 재시도 안 함";message=sourceStatus;throw e;
 }
 });
 }
 int sourcePercent(){int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);return max==0?0:100*audio.getStreamVolume(AudioManager.STREAM_MUSIC)/max;}
 boolean usbAudioActive(){try{for(AudioDeviceInfo d:audio.getAudioDevicesForAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()))if(d.getType()==AudioDeviceInfo.TYPE_USB_DEVICE||d.getType()==AudioDeviceInfo.TYPE_USB_HEADSET)return true;}catch(Exception e){}return false;}
 int routeMode(){try{java.util.List<AudioDeviceInfo> active=audio.getAudioDevicesForAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());if(active.size()!=1)return 0;AudioDeviceInfo d=active.get(0);String name=d.getProductName().toString().toLowerCase(Locale.ROOT);if(d.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP&&deviceAddress.equalsIgnoreCase(d.getAddress()))return 2;if(!name.contains("earstudio")&&!name.contains("es100"))return 0;if(d.getType()==AudioDeviceInfo.TYPE_USB_DEVICE||d.getType()==AudioDeviceInfo.TYPE_USB_HEADSET)return 1;}catch(Exception e){}return 0;}
 final Runnable monitor=new Runnable(){public void run(){if(!foreground)return;if(ready&&!busy&&!rotating){pollLive();}h.postDelayed(this,4000);}};
 void setLive(String k,String v){TextView t=liveRows.get(k);if(t!=null)t.setText(v);}
 void pollLive(){if(polling||session==null)return;polling=true;Session s=session;int g=generation;worker.execute(()->{try{if(g!=generation)return;byte[] a=s.query(0x10),x=s.query(1);if(!valid(a,16)||!valid(x,10))throw new IOException("상태 조회 응답 불완전");h.post(()->{if(g!=generation)return;polling=false;if(!foreground||!ready||busy||rotating)return;int previousInput=input(state);state=a;extra=x;if(tab==0&&previousInput!=input(a)){render();return;}int in=input(a),codec=u(x[3])&15;setLive("오디오 연결",in==1?"USB DAC":in>=2?"Bluetooth":"대기");setLive("Android USB 출력",usbAudioActive()?"감지됨":"미감지");setLive("Bluetooth codec",in==1?"USB PCM":in==0?"대기 (마지막: "+(codec<codecs.length?codecs[codec]:"미확인")+")":codec<codecs.length?codecs[codec]:"알 수 없음");setLive("입력 / 샘플레이트",new String[]{"대기","USB","Bluetooth 1","Bluetooth 2"}[in]+" / "+new String[]{"44.1","48","88.2","96"}[(u(a[4])>>2)&3]+" kHz");setLive("비트 / 출력",((a[5]&8)!=0?"24":"16")+" bit / "+((a[6]&1)!=0?"3.5 mm":"2.5 mm"));setLive("배터리",(u(a[1])&127)+"%");setLive("메인 볼륨",db(activeVolume(a)));setLive("앱 증가 상한",db(volumeCeiling(a,x)));setLive("통화 볼륨",db(s16(a,9)));setLive("USB 소스 볼륨",db(s16(a,11)));setLive("휴대폰 미디어 볼륨",sourcePercent()+"%");setLive("제어 상태",canWrite()?"연결됨":controlBlock());if(liveDial!=null)liveDial.sync(activeVolume(a)/256f);maybeMaxSource();});}catch(Exception e){h.post(()->{if(g!=generation)return;polling=false;if(!busy)fail(g,e);});}});}

 @Override protected void onResume(){super.onResume();foreground=true;if(ready&&!busy)render();h.post(monitor);if(!ready&&!busy&&getPreferences(0).getBoolean("connectedBefore",false)&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED)start();}
 @Override protected void onPause(){foreground=false;if(dragCommand!=null){dragCommand.cancelled=true;dragCommand.held=false;}h.removeCallbacks(monitor);super.onPause();}
 void start(){if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},1);return;}BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();if(a==null||!a.isEnabled()){message="블루투스를 켜 주세요.";render();return;}ArrayList<BluetoothDevice> l=new ArrayList<>();for(BluetoothDevice d:a.getBondedDevices()){String n=d.getName();if(n!=null&&(n.toLowerCase(Locale.ROOT).contains("earstudio")||n.toLowerCase(Locale.ROOT).contains("es100")))l.add(d);}if(l.isEmpty()){message="등록된 EarStudio 없음";render();return;}if(l.size()==1)open(l.get(0));else{String[] names=new String[l.size()];for(int i=0;i<names.length;i++)names[i]=l.get(i).getName();new AlertDialog.Builder(this).setItems(names,(d,i)->open(l.get(i))).show();}}
 void open(BluetoothDevice d){disconnect();int g=generation;busy=true;message="제어 채널 연결 중";deviceAddress=d.getAddress();render();worker.execute(()->{Session s=null;try{s=new Session(d,g);if(g!=generation)return;session=s;s.auth();refresh(s);if(g!=generation)return;h.post(()->{if(g!=generation)return;ready=true;busy=false;message=supported()?(session.ble!=null?"● BLE 연결 · 조회 전용":"● ES100 연결됨 · Classic"):"연결됨 · 미검증 펌웨어 조회 전용";getPreferences(0).edit().putBoolean("connectedBefore",true).apply();render();maybeMaxSource();});}catch(Exception e){fail(g,e);}});}
 void refresh(Session s)throws Exception{byte[] d=s.query(0),x=s.query(1),a=s.query(0x10),b=s.query(0x70),q=s.query(0x50);if(!valid(d,9)||!valid(x,10)||!valid(a,16)||!valid(q,13))throw new IOException("기기 설정 응답 불완전");details=d;extra=x;state=a;battery=b;eq=q;}
 void task(Task t){if(busy||!ready||session==null)return;Session s=session;int g=generation;busy=true;message="기기 확인 중";status.setText(message);worker.execute(()->{try{if(g!=generation)return;t.run(s);h.post(()->{if(g!=generation)return;busy=false;if(message.equals("기기 확인 중"))message=canWrite()?"● ES100 연결됨":"● 조회 전용";render();});}catch(Exception e){fail(g,e);}});}
 void write(int cmd,byte[] data,int query,Check check){
 if(!canWrite()){message=controlBlock();render();return;}
 task(s->{
 if(!canWrite()){message=controlBlock();return;}
 if(cmd==0x0111){
 byte[] f=s.query(0x0010),lim=s.query(1);
 if(!valid(f,16)||!valid(lim,10))throw new IOException("상태 조회 실패");
 state=f;extra=lim;
 if(!volumeContext(f)){message="통화 중 메인 음소거 미지원";return;}
 if(data[0]==0&&activeVolume(f)>volumeCeiling(f,lim)){message="음소거 해제 전 메인 볼륨을 "+db(volumeCeiling(f,lim))+" 이하로 낮추세요.";return;}
 }
 byte[] p=s.change(cmd,data,query);
 if(query==0&&valid(p,9))details=p;else if(query==1&&valid(p,10))extra=p;else if(query==0x10&&valid(p,16))state=p;else if(query==0x50&&valid(p,13))eq=p;
 message=check.ok(p)?(cmd==0x01A0?"USB 형식 적용 확인 · 재시작 필요 가능":"설정 적용 확인"):"설정 응답 불일치 (0x"+Integer.toHexString(cmd)+") · 실제 조회값 표시";
 });
 }
 void fail(int g,Exception e){h.post(()->{if(g!=generation)return;disconnect();message="연결 종료 · "+(e.getMessage()==null?"응답 오류":e.getMessage());render();});}
 void disconnect(){eqDraft=null;if(dragCommand!=null){dragCommand.cancelled=true;dragCommand.held=false;dragCommand=null;}sourceAttempted=false;sourceStatus="100% 목표 · 조건 확인 중";polling=false;generation++;ready=false;busy=false;rotating=false;BluetoothSocket x=socket;socket=null;session=null;if(x!=null)try{x.close();}catch(Exception e){}BluetoothGatt gg=activeGatt;activeGatt=null;if(gg!=null)try{gg.close();}catch(Exception e){}message="연결 해제";render();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] a){super.onRequestPermissionsResult(r,p,a);if(a.length>0&&a[0]==0)start();}
 @Override protected void onDestroy(){disconnect();worker.shutdownNow();super.onDestroy();}
 class Session {
 final int g; final BluetoothDevice d; BluetoothSocket sock; DataInputStream in; OutputStream out; BleLink ble;
 Session(BluetoothDevice d,int g)throws Exception{this.d=d;this.g=g;
 if(preferredTransport==1){try{openBle();return;}catch(Exception e){if(g!=generation||preferredTransport==1)throw e;if(ble!=null)ble.close();ble=null;}}
 try{sock=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));if(g!=generation){sock.close();throw new IOException("취소");}socket=sock;Runnable timer=deadline(10000);try{sock.connect();}finally{h.removeCallbacks(timer);}in=new DataInputStream(sock.getInputStream());out=sock.getOutputStream();}
 catch(Exception e){if(sock!=null)try{sock.close();}catch(Exception ignored){}sock=null;socket=null;if(g!=generation||preferredTransport==2)throw e;openBle();}
 }
 void openBle()throws Exception{ble=new BleLink(d,g);ble.open();}
 Runnable deadline(long ms){Runnable r=()->{try{if(sock!=null)sock.close();if(ble!=null)ble.close();}catch(Exception e){}};h.postDelayed(r,ms);return r;}
 void send(int id,byte[] p)throws Exception{if(g!=generation)throw new IOException("취소");if(id>=0x0100&&id<0x0300&&(!Es100Protocol.validCommand(id,p)||!canWrite()))throw new IOException("설정 쓰기 차단");if(ble!=null){ble.send(id,p);return;}out.write(Es100Protocol.frame(id,p));out.flush();}
 Frame read()throws Exception{if(ble!=null)return ble.read();while(g==generation){if(in.readUnsignedByte()!=255)continue;byte[] a=new byte[7];in.readFully(a);int flags=u(a[1]);byte[] p=new byte[u(a[2])];in.readFully(p);if((flags&1)!=0){int xor=255;for(byte v:a)xor^=u(v);for(byte v:p)xor^=u(v);if(in.readUnsignedByte()!=xor)continue;}if(u(a[0])!=1||(flags&~1)!=0||u(a[3])!=165||u(a[4])!=90||(a[5]&128)==0||p.length==0)continue;return new Frame(((u(a[5])<<8)|u(a[6]))&0x7fff,p);}throw new IOException("취소");}
 void auth()throws Exception{int key=getSharedPreferences("keys",0).getInt(d.getAddress(),0);Runnable timer=deadline(180000);try{send(0x0300,word(key));while(true){Frame f=read();if(f.id==0x0304||(f.id==0x0300&&f.p[0]!=0)){getSharedPreferences("keys",0).edit().remove(d.getAddress()).apply();throw new IOException("인증 거절 · 다시 연결");}if(f.id==0x0302&&f.p[0]==0)h.post(()->{if(g==generation){message="기기가 최초 인증을 요구합니다. 전원 버튼을 짧게 한 번 눌러 주세요.";status.setText(message);}});if(f.id==0x0303&&f.p[0]==0&&f.p.length>=3){getSharedPreferences("keys",0).edit().putInt(d.getAddress(),(u(f.p[1])<<8)|u(f.p[2])).apply();return;}}}finally{h.removeCallbacks(timer);}}
 byte[] query(int id)throws Exception{Runnable t=deadline(5000);try{send(id,new byte[0]);while(true){Frame f=read();if(f.id==id){if(f.p[0]!=0)throw new IOException("조회 거절 "+Integer.toHexString(id));return f.p;}}}finally{h.removeCallbacks(t);}}
 byte[] change(int cmd,byte[] data,int id)throws Exception{if(Es100Protocol.queryFor(cmd)!=id||!Es100Protocol.validCommand(cmd,data))throw new IOException("잘못된 설정 명령");if(!canWrite())throw new IOException("제어 연결 확인 필요");Runnable t=deadline(6000);try{send(cmd,data);Thread.sleep(cmd==0x0110?150:180);send(id,new byte[0]);while(true){Frame f=read();if(f.id==cmd&&f.p[0]!=0)throw new IOException("설정 거절 "+Integer.toHexString(cmd));if(f.id==id){if(f.p[0]!=0)throw new IOException("확인 조회 실패");return f.p;}}}finally{h.removeCallbacks(t);}}
 }
 class BleLink {
 final BluetoothDevice device; final int gen; BluetoothGatt gatt; BluetoothGattCharacteristic command; volatile boolean closed;
 final BlockingQueue<Integer> setup=new LinkedBlockingQueue<>(),writes=new LinkedBlockingQueue<>();final BlockingQueue<Frame> frames=new LinkedBlockingQueue<>();
 UUID id(String s){return UUID.fromString("0000"+s+"-d102-11e1-9b23-00025b00a5a5");}
 BleLink(BluetoothDevice d,int g){device=d;gen=g;}
 final BluetoothGattCallback cb=new BluetoothGattCallback(){
 @Override public void onConnectionStateChange(BluetoothGatt g,int s,int n){if(s!=0||n==BluetoothProfile.STATE_DISCONNECTED){closed=true;setup.offer(-1);writes.offer(-1);return;}if(n==BluetoothProfile.STATE_CONNECTED){if(!g.requestMtu(64)&&!g.discoverServices())setup.offer(-1);}}
 @Override public void onMtuChanged(BluetoothGatt g,int mtu,int status){if(!g.discoverServices())setup.offer(-1);}
 @Override public void onServicesDiscovered(BluetoothGatt g,int s){if(s!=0){setup.offer(-1);return;}BluetoothGattService svc=g.getService(id("1100"));if(svc==null){setup.offer(-1);return;}command=svc.getCharacteristic(id("1101"));BluetoothGattCharacteristic response=svc.getCharacteristic(id("1102"));if(command==null||response==null||(command.getProperties()&BluetoothGattCharacteristic.PROPERTY_WRITE)==0){setup.offer(-1);return;}BluetoothGattDescriptor ccc=response.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"));if(ccc==null||!g.setCharacteristicNotification(response,true)){setup.offer(-1);return;}byte[] value=(response.getProperties()&BluetoothGattCharacteristic.PROPERTY_NOTIFY)!=0?BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE:BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;if(android.os.Build.VERSION.SDK_INT>=33){if(g.writeDescriptor(ccc,value)!=0)setup.offer(-1);}else{ccc.setValue(value);if(!g.writeDescriptor(ccc))setup.offer(-1);}}
 @Override public void onDescriptorWrite(BluetoothGatt g,BluetoothGattDescriptor d,int s){setup.offer(s);}
 @Override public void onCharacteristicWrite(BluetoothGatt g,BluetoothGattCharacteristic c,int s){writes.offer(s);}
 @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c,byte[] value){receive(c,value);}
 @Override public void onCharacteristicChanged(BluetoothGatt g,BluetoothGattCharacteristic c){receive(c,c.getValue());}
 };
 void receive(BluetoothGattCharacteristic c,byte[] v){if(!c.getUuid().equals(id("1102"))||v==null||v.length<5||u(v[0])!=165||u(v[1])!=90||(v[2]&128)==0)return;frames.offer(new Frame(((u(v[2])<<8)|u(v[3]))&0x7fff,Arrays.copyOfRange(v,4,v.length)));}
 void open()throws Exception{if(gen!=generation)throw new IOException("취소");h.post(()->{if(gen==generation)status.setText("BLE 제어 연결 중");});gatt=device.connectGatt(MainActivity.this,false,cb,BluetoothDevice.TRANSPORT_LE);activeGatt=gatt;Integer result=setup.poll(15,TimeUnit.SECONDS);if(result==null||result!=0||closed){close();throw new IOException("BLE 제어 연결 실패");}}
 void send(int cmd,byte[] data)throws Exception{if(closed||gen!=generation)throw new IOException("BLE 연결 종료");byte[] v=new byte[4+data.length];v[0]=(byte)165;v[1]=90;v[2]=(byte)(cmd>>8);v[3]=(byte)cmd;System.arraycopy(data,0,v,4,data.length);writes.clear();if(android.os.Build.VERSION.SDK_INT>=33){if(gatt.writeCharacteristic(command,v,BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)!=0)throw new IOException("BLE 전송 실패");}else{command.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);command.setValue(v);if(!gatt.writeCharacteristic(command))throw new IOException("BLE 전송 실패");}Integer result=writes.poll(4,TimeUnit.SECONDS);if(result==null||result!=0)throw new IOException("BLE 쓰기 응답 실패");}
 Frame read()throws Exception{while(!closed&&gen==generation){Frame f=frames.poll(200,TimeUnit.MILLISECONDS);if(f!=null)return f;}throw new IOException("BLE 연결 종료");}
 void close(){closed=true;if(gatt!=null)try{gatt.close();}catch(Exception e){}if(activeGatt==gatt)activeGatt=null;}
 }
 static class Frame{final int id;final byte[] p;Frame(int i,byte[] a){id=i;p=a;}}
 boolean rotating=false;
 class DialScrollView extends ScrollView {
 DialScrollView(Context c){super(c);}
 @Override public boolean onInterceptTouchEvent(MotionEvent e){if(rotating)return false;return super.onInterceptTouchEvent(e);}
 }
 class Dial extends View {
 float original,ceiling; float v,accum; VolumeDrag gesture; double lastAngle; boolean dragging=false,moved=false,angleValid=false; int pointer=-1; final boolean enabled; Paint p=new Paint(3);
 Dial(Context c,float value,boolean enabled){super(c);original=v=value;this.enabled=enabled;ceiling=volumeCeiling(state,extra)/256f;setContentDescription("아날로그 볼륨 "+value+" dB. 원형 테두리를 따라 회전");setClickable(true);}
 void sync(float n){if(dragging)return;original=v=accum=n;ceiling=volumeCeiling(state,extra)/256f;setContentDescription("아날로그 볼륨 "+n+" dB. 원형 테두리를 따라 회전");invalidate();}
 float radius(){return Math.min(getWidth(),getHeight())*.395f;}
 float distance(float x,float y){return (float)Math.hypot(x-getWidth()/2f,y-getHeight()/2f);}
 double angle(float x,float y){return Math.atan2(y-getHeight()/2f,x-getWidth()/2f);}
 void lockScroll(boolean lock){rotating=lock;android.view.ViewParent parent=getParent();if(parent!=null)parent.requestDisallowInterceptTouchEvent(lock);}
 void endTouch(boolean cancel){VolumeDrag d=gesture;gesture=null;dragging=false;pointer=-1;lockScroll(false);finishDrag(d,cancel);if(cancel&&valid(state,16))sync(activeVolume(state)/256f);invalidate();}
 void cancelGesture(){endTouch(true);}
 @Override protected void onDetachedFromWindow(){if(dragging)cancelGesture();super.onDetachedFromWindow();}
 @Override public boolean onTouchEvent(MotionEvent e){
 int action=e.getActionMasked();
 if(action==MotionEvent.ACTION_DOWN){
 if(!canWrite()||!volumeContext(state)||busy)return false;
 float d=distance(e.getX(),e.getY()),r=radius();
 if(d<r*.48f||d>r+dp(16))return false;
 pointer=e.getPointerId(0);dragging=true;moved=false;angleValid=true;original=activeVolume(state)/256f;accum=original;v=original;gesture=new VolumeDrag(this,Math.round(original*256));dragCommand=gesture;lastAngle=angle(e.getX(),e.getY());lockScroll(true);invalidate();return true;
 }
 if(!dragging)return false;
 if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_POINTER_UP){cancelGesture();return true;}
 if(action==MotionEvent.ACTION_MOVE){
 int k=e.findPointerIndex(pointer);if(k<0){cancelGesture();return true;}
 float x=e.getX(k),y=e.getY(k);float d=distance(x,y);
 if(d<radius()*.35f){angleValid=false;return true;}
 double a=angle(x,y);if(!angleValid){lastAngle=a;angleValid=true;return true;}
 double diff=a-lastAngle;while(diff>Math.PI)diff-=2*Math.PI;while(diff< -Math.PI)diff+=2*Math.PI;lastAngle=a;
 if(Math.abs(diff)>Math.PI/2)return true;
 float low=Math.min(-60f,original),high=Math.max(original,ceiling);
 accum=VolumePolicy.trackDial(accum,(float)(diff*28/Math.toRadians(280)),low,high,activeVolume(state)/256f);
 v=accum;moved=true;updateDrag(gesture,Math.round(accum*2)*128);postInvalidateOnAnimation();return true;
 }
 if(action==MotionEvent.ACTION_UP){
 if(moved&&gesture!=null)updateDrag(gesture,Math.round(accum*2)*128);else performClick();
 endTouch(false);return true;
 }
 return true;
 }
 @Override public boolean performClick(){super.performClick();return true;}
 protected void onDraw(Canvas c){super.onDraw(c);float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y)*.79f;float shown=valid(state,16)?activeVolume(state)/256f:v;float fraction=Math.max(0,Math.min(1,(shown+60)/Math.max(1,ceiling+60)));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));for(int i=0;i<=56;i++){double a=Math.toRadians(140+i*5);p.setColor(i/56f<=fraction?GOLD:0xff394657);float len=dp(i%4==0?10:5);c.drawLine(x+(float)Math.cos(a)*r,y+(float)Math.sin(a)*r,x+(float)Math.cos(a)*(r+len),y+(float)Math.sin(a)*(r+len),p);}p.setStyle(Paint.Style.FILL);p.setShader(new RadialGradient(x,y,r,new int[]{0xff344456,0xff141e2b},null,Shader.TileMode.CLAMP));c.drawCircle(x,y,r-dp(9),p);p.setShader(null);double a=Math.toRadians(140+280*fraction);p.setColor(GOLD);c.drawCircle(x+(float)Math.cos(a)*(r-dp(20)),y+(float)Math.sin(a)*(r-dp(20)),dp(4),p);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(dp(37));c.drawText(String.format(Locale.ROOT,"%.1f",valid(state,16)?activeVolume(state)/256f:v),x,y+dp(8),p);p.setColor(GRAY);p.setTextSize(dp(13));c.drawText(dragging||busy&&dragCommand!=null?String.format(Locale.ROOT,"목표 %.1f dB",v):"dB  /  기기 조회값",x,y+dp(32),p);}
 }
 class EqGraph extends View{final byte[] e;Paint p=new Paint(3);EqGraph(Context c,byte[] e){super(c);this.e=e;}void preview(byte[] gains){if(gains!=null&&gains.length==11){System.arraycopy(gains,0,e,2,11);invalidate();}}protected void onDraw(Canvas c){float w=getWidth(),h=getHeight(),left=dp(12),step=(w-2*left)/9,mid=h*.43f,scale=h*.032f;p.setColor(0xff384859);p.setStrokeWidth(dp(1));for(int i=-12;i<=12;i+=6)c.drawLine(left,mid-i*scale,w-left,mid-i*scale,p);Path path=new Path();for(int i=0;i<10;i++){float x=left+step*i,y=mid-e[i+3]/10f*scale;if(i==0)path.moveTo(x,y);else path.lineTo(x,y);}p.setColor(GOLD);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(2));c.drawPath(path,p);p.setStyle(Paint.Style.FILL);p.setTextSize(dp(9));p.setTextAlign(Paint.Align.CENTER);for(int i=0;i<10;i++){float x=left+step*i;c.drawCircle(x,mid-e[i+3]/10f*scale,dp(3),p);c.drawText(bands[i],x,h-dp(5),p);}}}
}
