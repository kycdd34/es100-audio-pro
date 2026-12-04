package com.es100.audiopro;
import android.app.Activity;
import android.os.*;
import android.bluetooth.*;
import android.bluetooth.le.*;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.*;
import android.graphics.Color;
import android.view.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView status,log; LinearLayout devices,root; BluetoothLeScanner scanner; BluetoothGatt gatt;
 boolean scanning; final Handler h=new Handler(Looper.getMainLooper()); final Set<String> seen=new HashSet<>();
 final Runnable timeout=()->{stopScan();status.setText("검색 완료. 목록에서 ES100 또는 EarStudio를 선택하세요.");};
 final Runnable connectTimeout=()->{closeGatt();status.setText("BLE 연결 시간 초과. 공식 앱을 종료하고 다시 시도하세요.");};
 final ScanCallback cb=new ScanCallback(){
 public void onScanResult(int t,ScanResult r){runOnUiThread(()->{if(scanning){String n=r.getScanRecord()==null?null:r.getScanRecord().getDeviceName();addDevice(r.getDevice(),n,"BLE "+r.getRssi()+" dBm");}});}
 public void onScanFailed(int e){runOnUiThread(()->{stopScan();status.setText("검색 오류 "+e+" / 등록 기기를 선택하세요.");});}
 };
 final BluetoothGattCallback gc=new BluetoothGattCallback(){
 public void onConnectionStateChange(BluetoothGatt g,int s,int state){h.post(()->{if(g!=gatt)return;h.removeCallbacks(connectTimeout);status.setText("BLE 상태 "+state+" / 결과 "+s);if(s==0&&state==BluetoothProfile.STATE_CONNECTED){if(!g.discoverServices())status.setText("서비스 검색 시작 실패");}else{closeGatt();}});}
 public void onServicesDiscovered(BluetoothGatt g,int s){h.post(()->{if(g!=gatt)return;StringBuilder b=new StringBuilder("GATT 서비스 결과: "+s+"\n");for(BluetoothGattService v:g.getServices()){b.append(v.getUuid()).append("\n");for(BluetoothGattCharacteristic c:v.getCharacteristics())b.append("  ").append(c.getUuid()).append(" / ").append(c.getProperties()).append("\n");}log.setText(b.toString());});}
 };
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 public void onCreate(Bundle b){super.onCreate(b);ScrollView sc=new ScrollView(this);sc.setFillViewport(true);root=new LinearLayout(this);root.setOrientation(1);root.setBackgroundColor(Color.rgb(16,21,30));sc.addView(root);setContentView(sc);
 root.setOnApplyWindowInsetsListener((v,i)->{android.graphics.Insets x=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(dp(16)+x.left,dp(16)+x.top,dp(16)+x.right,dp(16)+x.bottom);return i;});root.requestApplyInsets();
 TextView title=new TextView(this);title.setText("ES100 Audio Pro · 0.2");title.setTextSize(25);root.addView(title);
 status=new TextView(this);status.setText("연결 대기");root.addView(status);button(root,"등록 기기 및 BLE 검색",()->search());button(root,"연결 해제",()->{stopScan();closeGatt();status.setText("연결 해제");});
 devices=new LinearLayout(this);devices.setOrientation(1);root.addView(devices);log=new TextView(this);log.setTextIsSelectable(true);log.setText("진단용: 볼륨 및 DSP 변경 없음");root.addView(log);}
 void button(LinearLayout l,String s,Runnable r){Button b=new Button(this);b.setAllCaps(false);b.setText(s);l.addView(b);b.setOnClickListener(v->r.run());}
 boolean allowed(){return checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)==PackageManager.PERMISSION_GRANTED&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
 void search(){if(!allowed()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT},1);return;}stopScan();closeGatt();seen.clear();devices.removeAllViews();BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();if(a==null||!a.isEnabled()){status.setText("블루투스를 켜 주세요.");return;}
 for(BluetoothDevice d:a.getBondedDevices())addDevice(d,null,"등록 기기");
 scanner=a.getBluetoothLeScanner();if(scanner==null){status.setText("BLE 검색 불가. 등록 기기를 선택하세요.");return;}
 status.setText("BLE 검색 중 (25초). 목록에서 기기를 선택할 수 있습니다.");scanning=true;scanner.startScan(null,new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),cb);h.postDelayed(timeout,25000);}
 void addDevice(BluetoothDevice d,String n,String source){if(!seen.add(d.getAddress()))return;if(n==null)n=d.getName();if(n==null)n="이름 없음";button(devices,n+" · "+source+"\n"+d.getAddress(),()->connect(d));}
 void connect(BluetoothDevice d){stopScan();closeGatt();status.setText("BLE 연결 중: "+d.getName());log.setText("서비스 확인 대기");gatt=d.connectGatt(this,false,gc,BluetoothDevice.TRANSPORT_LE);if(gatt==null){status.setText("연결 시작 실패");return;}h.postDelayed(connectTimeout,20000);}
 void stopScan(){h.removeCallbacks(timeout);if(scanning&&scanner!=null){scanning=false;if(allowed())scanner.stopScan(cb);}}
 void closeGatt(){h.removeCallbacks(connectTimeout);if(gatt!=null){if(checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED)gatt.close();gatt=null;}}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(allowed())search();else status.setText("주변 기기 권한을 허용하세요.");}
 protected void onDestroy(){stopScan();closeGatt();super.onDestroy();}
}
