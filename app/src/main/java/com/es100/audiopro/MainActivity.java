package com.es100.audiopro;
import android.app.Activity;
import android.os.*;
import android.bluetooth.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.*;
import android.graphics.Color;
import android.view.*;
import java.io.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView status,info; LinearLayout root; Button connect; volatile BluetoothSocket socket; volatile int generation; final Handler h=new Handler(Looper.getMainLooper());
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);sc.setFillViewport(true);root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(16,21,30));sc.addView(root);setContentView(sc);
 root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(16)+x.left,dp(16)+x.top,dp(16)+x.right,dp(16)+x.bottom);return i;});root.requestApplyInsets();
 TextView title=new TextView(this);title.setText("ES100 Audio Pro · 0.3");title.setTextSize(26);root.addView(title);status=new TextView(this);status.setText("연결 대기");status.setTextSize(19);root.addView(status);
 connect=new Button(this);connect.setText("EarStudio 연결");root.addView(connect);connect.setOnClickListener(v->start());Button stop=new Button(this);stop.setText("연결 해제");root.addView(stop);stop.setOnClickListener(v->{disconnect();status.setText("연결 해제");});
 info=new TextView(this);info.setTextSize(17);info.setTextIsSelectable(true);info.setText("읽기 전용 진단: 볼륨과 EQ는 변경하지 않습니다.");root.addView(info);}
 void show(int g,String s){h.post(()->{if(g==generation)status.setText(s);});}
 void disconnect(){generation++;BluetoothSocket s=socket;socket=null;if(s!=null)try{s.close();}catch(IOException e){}}
 void start(){if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},1);return;}disconnect();BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();if(a==null||!a.isEnabled()){status.setText("블루투스를 켜 주세요.");return;}ArrayList<BluetoothDevice> list=new ArrayList<>();for(BluetoothDevice d:a.getBondedDevices()){String n=d.getName();if(n!=null&&(n.toLowerCase(Locale.ROOT).contains("earstudio")||n.toLowerCase(Locale.ROOT).contains("es100")))list.add(d);}if(list.isEmpty()){status.setText("등록된 EarStudio가 없습니다.");return;}if(list.size()==1)open(list.get(0));else{String[] names=new String[list.size()];for(int i=0;i<names.length;i++)names[i]=list.get(i).getName();new android.app.AlertDialog.Builder(this).setTitle("EarStudio 선택").setItems(names,(d,i)->open(list.get(i))).show();}}
 void open(BluetoothDevice d){disconnect();int g=generation;status.setText("제어 채널 연결 중");info.setText("기기 설정 읽기 대기");new Thread(()->session(d,g)).start();}
 void send(OutputStream o,int cmd,byte... p)throws IOException{byte[] b=new byte[8+p.length];b[0]=(byte)255;b[1]=1;b[3]=(byte)p.length;b[4]=(byte)0xa5;b[5]=0x5a;b[6]=(byte)(cmd>>8);b[7]=(byte)cmd;System.arraycopy(p,0,b,8,p.length);o.write(b);o.flush();}
 int u(byte b){return b&255;} int s16(byte[] p,int i){return (short)((u(p[i])<<8)|u(p[i+1]));}
 void session(BluetoothDevice d,int g){BluetoothSocket s=null;try{ s=d.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));if(g!=generation){s.close();return;}socket=s;final BluetoothSocket local=s;Runnable timer=()->{try{local.close();}catch(IOException e){}};h.postDelayed(timer,20000);s.connect();h.removeCallbacks(timer);if(g!=generation)return;InputStream in=s.getInputStream();OutputStream out=s.getOutputStream();show(g,"연결 성공 / 기기 인증 중");send(out,0x0300,(byte)0,(byte)0);boolean auth=false;int stage=0;StringBuilder report=new StringBuilder();int[] queries={0x0000,0x0001,0x0010,0x0070,0x0050};h.postDelayed(timer,180000);
 while(g==generation){int x=in.read();if(x<0)throw new EOFException();if(x!=255)continue;byte[] hdr=new byte[7];new DataInputStream(in).readFully(hdr);int flags=u(hdr[1]),n=u(hdr[2]);byte[] p=new byte[n];new DataInputStream(in).readFully(p);if((flags&1)!=0){int check=in.read();int xor=255;for(byte v:hdr)xor^=u(v);for(byte v:p)xor^=u(v);if(check<0||xor!=check)continue;}if(u(hdr[0])!=1||(flags&~1)!=0||u(hdr[3])!=165||u(hdr[4])!=90||(u(hdr[5])&128)==0||n==0)continue;int cmd=((u(hdr[5])<<8)|u(hdr[6]))&0x7fff;
 if(u(p[0])!=0){if(cmd==0x0300||cmd==0x0304)throw new IOException("기기 인증 거절");if(auth&&stage<queries.length&&cmd==queries[stage]){report.append(String.format(Locale.ROOT,"조회 %04X 실패: %d\n",cmd,u(p[0])));stage++;if(stage<queries.length)send(out,queries[stage]);else show(g,"조회 완료 (일부 실패)");}continue;}
 if(cmd==0x0302){show(g,"ES100 전원 버튼을 짧게 한 번 눌러 인증하세요.");continue;}if(cmd==0x0304)throw new IOException("기기 인증 거절");
 if(cmd==0x0303&&!auth&&n>=3){auth=true;h.removeCallbacks(timer);h.postDelayed(timer,30000);show(g,"인증 성공 / 설정 읽는 중");send(out,queries[0]);continue;}
 if(!auth||stage>=queries.length||cmd!=queries[stage])continue;
 if(cmd==0&&n>=9)report.append("펌웨어: "+u(p[6])+"."+u(p[7])+"."+u(p[8])+"\n");
 if(cmd==1&&n>=10)report.append(String.format(Locale.ROOT,"최대 볼륨 제한(원시 해석): %.2f dB\n",s16(p,8)/256.0));
 if(cmd==0x10&&n>=16)report.append(String.format(Locale.ROOT,"배터리: %d%%\n아날로그 볼륨(메인): %.2f dB\n출력 모드: %s\n음소거: %s\n",u(p[1])&127,s16(p,7)/256.0,(p[6]&1)==1?"3.5 mm":"2.5 mm",(p[5]&128)!=0?"ON":"OFF"));
 if(cmd==0x70&&n>=4)report.append("배터리 전압: "+((u(p[2])<<8)|u(p[3]))+" mV\n");
 if(cmd==0x50&&n>=13){report.append("EQ: "+(p[1]!=0?"ON":"OFF")+"\nPreamp: "+p[2]/10.0+" dB\n");for(int j=0;j<10;j++)report.append(new String[]{"31.5","63","125","250","500","1k","2k","4k","8k","16k"}[j]+": "+p[3+j]/10.0+" dB\n");}
 String snapshot=report.toString();h.post(()->{if(g==generation)info.setText(snapshot);});stage++;if(stage<queries.length)send(out,queries[stage]);else{h.removeCallbacks(timer);show(g,"기기 설정 읽기 완료");}
 }
 }catch(Exception e){show(g,"제어 연결 종료: "+e.getMessage());}finally{if(s!=null)try{s.close();}catch(IOException e){}if(socket==s)socket=null;}}
 public void onRequestPermissionsResult(int r,String[] p,int[] a){super.onRequestPermissionsResult(r,p,a);if(a.length>0&&a[0]==0)start();}
 protected void onDestroy(){disconnect();super.onDestroy();}
}
