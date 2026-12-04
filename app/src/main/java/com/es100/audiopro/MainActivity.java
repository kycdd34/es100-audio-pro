package com.es100.audiopro;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.*;
import android.graphics.Color;
import java.util.*;
public class MainActivity extends Activity {
 TextView status, log; BluetoothLeScanner scanner; BluetoothGatt gatt; boolean scanning;
 final Handler handler=new Handler(android.os.Looper.getMainLooper());
 final Runnable timeout=()->{if(scanning){stopScan();status.setText("검색 종료: ES100을 찾지 못했습니다.");}};
 final ScanCallback callback=new ScanCallback(){
 @Override public void onScanResult(int type, ScanResult r){
 if(!scanning)return;
 BluetoothDevice d=r.getDevice(); String name=d.getName();
 if(name==null && r.getScanRecord()!=null) name=r.getScanRecord().getDeviceName();
 if(name!=null && name.toUpperCase(Locale.ROOT).contains("ES100")){
 stopScan(); status.setText("ES100 BLE 발견: "+name+" / 연결 중");
 gatt=d.connectGatt(MainActivity.this,false,gattCallback,BluetoothDevice.TRANSPORT_LE);
 }} @Override public void onScanFailed(int error){scanning=false;status.setText("검색 오류: "+error);}
 };
 final BluetoothGattCallback gattCallback=new BluetoothGattCallback(){
 @Override public void onConnectionStateChange(BluetoothGatt g,int s,int state){
 runOnUiThread(()->{if(g==gatt)status.setText("BLE 상태: "+state+" / 결과: "+s);});
 if(s==0 && state==BluetoothProfile.STATE_CONNECTED)g.discoverServices();
 }
 @Override public void onServicesDiscovered(BluetoothGatt g,int s){
 StringBuilder b=new StringBuilder("GATT 서비스 결과: "+s+"\n");
 for(BluetoothGattService service:g.getServices()){b.append(service.getUuid()).append("\n");
 for(BluetoothGattCharacteristic c:service.getCharacteristics())b.append("  ").append(c.getUuid()).append(" / ").append(c.getProperties()).append("\n");}
 runOnUiThread(()->{if(g==gatt)log.setText(b.toString());});
 }};
 @Override public void onCreate(Bundle b){super.onCreate(b);
 ScrollView scroll=new ScrollView(this); LinearLayout l=new LinearLayout(this); l.setOrientation(1); l.setPadding(32,80,32,40); l.setBackgroundColor(Color.rgb(16,21,30)); scroll.addView(l); setContentView(scroll);
 TextView title=new TextView(this);title.setText("ES100 Audio Pro");title.setTextSize(28);l.addView(title);
 status=new TextView(this);status.setText("연결 대기");status.setTextSize(18);l.addView(status);
 Button scan=new Button(this);scan.setText("ES100 검색 및 연결");l.addView(scan);scan.setOnClickListener(v->startScan());
 Button stop=new Button(this);stop.setText("연결 해제");l.addView(stop);stop.setOnClickListener(v->{stopScan();if(gatt!=null){gatt.close();gatt=null;}status.setText("연결 해제");});
 log=new TextView(this);log.setTextIsSelectable(true);log.setText("진단 버전: 볼륨 및 DSP 변경 없음");l.addView(log);
 }
 void startScan(){if(checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)!=PackageManager.PERMISSION_GRANTED||checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},1);return;}
 stopScan();if(gatt!=null){gatt.close();gatt=null;} BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();if(a==null||!a.isEnabled()){status.setText("블루투스를 켜 주세요.");return;}scanner=a.getBluetoothLeScanner();if(scanner==null)return;status.setText("ES100 검색 중");scanning=true;scanner.startScan(callback);handler.postDelayed(timeout,15000);}
 void stopScan(){handler.removeCallbacks(timeout);if(scanning&&scanner!=null){scanning=false;scanner.stopScan(callback);}}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(g.length==2&&g[0]==0&&g[1]==0)startScan();else status.setText("주변 기기 권한이 필요합니다.");}
 @Override protected void onDestroy(){stopScan();if(gatt!=null)gatt.close();super.onDestroy();}
}
