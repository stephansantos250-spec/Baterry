package com.salatiel.batteryguard;

import android.app.ActivityManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.webkit.WebView;
import com.example.liquidglass.LiquidGlassView;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import java.util.Locale;
import rikka.shizuku.Shizuku;

/** Battery-only entry point. Expensive package scanning remains on the original worker. */
public final class BatteryHomeActivity extends AppCompatActivity {
    private static final int BG=0xff071627, TEXT=0xfff5faff, MUTED=0xffb5cadb, ACCENT=0xff80d8e5;
    private int tab=0;
    private View backdrop;
    private BatteryGauge gauge;
    private TextView batteryValue, batteryDetail, memoryValue, storageValue, connectionValue, cpuValue, gpuValue;
    private final java.util.concurrent.ExecutorService sensorWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final java.util.concurrent.atomic.AtomicBoolean sensorPending=new java.util.concurrent.atomic.AtomicBoolean(false);
    private boolean receiverRegistered=false;
    private final BroadcastReceiver batteryReceiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){renderBattery(i);}};

    @Override public void onCreate(Bundle state){
        if (!getSharedPreferences("appearance", MODE_PRIVATE).contains("glass"))
            getSharedPreferences("appearance", MODE_PRIVATE).edit().putBoolean("glass", true).apply();
        setTheme(Appearance.isGlass(this)?R.style.GlassTheme:R.style.AppTheme);
        super.onCreate(state);
        tab=state!=null?state.getInt("tab",0):getIntent().getIntExtra("tab",0);
        if(tab!=2)tab=0;
        build();
    }
    @Override protected void onSaveInstanceState(Bundle out){out.putInt("tab",tab);super.onSaveInstanceState(out);}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);tab=intent.getIntExtra("tab",0)==2?2:0;build();refreshData();}
    @Override protected void onStart(){super.onStart();registerReceiver(batteryReceiver,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));receiverRegistered=true;}
    @Override protected void onResume(){super.onResume();refreshData();}
    @Override protected void onStop(){if(receiverRegistered){unregisterReceiver(batteryReceiver);receiverRegistered=false;}super.onStop();}
    @Override protected void onDestroy(){sensorWorker.shutdownNow();if(backdrop instanceof WebView){if(backdrop.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)backdrop.getParent()).removeView(backdrop);((WebView)backdrop).destroy();backdrop=null;}super.onDestroy();}
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable background(int c,int radius){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(radius));d.setStroke(dp(1),0xff34566a);return d;}
    private GradientDrawable panel(){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,Appearance.isGlass(this)?new int[]{0xff294966,0xff123044}:new int[]{0xff1d303b,0xff172630});d.setCornerRadius(dp(22));d.setStroke(dp(1),0xff496878);return d;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private void space(LinearLayout p,int h){p.addView(new Space(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void click(View v,String description,Runnable action){v.setContentDescription(description);v.setFocusable(true);v.setClickable(true);v.setOnClickListener(w->action.run());}
    private LinearLayout card(){LinearLayout p=vertical();p.setPadding(dp(17),dp(15),dp(17),dp(15));if(!Appearance.isGlass(this))p.setBackground(panel());return p;}
    private void attachCard(LinearLayout parent, LinearLayout content, LinearLayout.LayoutParams params){
        if(!Appearance.isGlass(this)){parent.addView(content,params);return;}
        LiquidGlassView glass = new LiquidGlassView(this);
        glass.setCornerRadius(dp(22)); glass.setGlassTint(0xff9ddfff, .11f);
        glass.setBackdropSource(backdrop); glass.setEnableDynamicBackground(true);
        glass.addView(content,new FrameLayout.LayoutParams(-1,-2)); parent.addView(glass,params);
    }
    private void attachCard(LinearLayout parent, LinearLayout content){attachCard(parent, content, new LinearLayout.LayoutParams(-1,-2));}
    private void openApps(){startActivity(new Intent(this,MainActivity.class));}
    private void build(){
        View previousBackdrop=backdrop;
        gauge=null;batteryValue=null;batteryDetail=null;memoryValue=null;storageValue=null;connectionValue=null;cpuValue=null;gpuValue=null;
        FrameLayout root=new FrameLayout(this);
        WebView background=new WebView(this); background.setBackgroundColor(BG);
        background.getSettings().setJavaScriptEnabled(false); background.getSettings().setBlockNetworkLoads(true);
        background.setFocusable(false); background.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        background.loadUrl("file:///android_asset/figma/background.html"); backdrop=background;
        root.addView(background,new FrameLayout.LayoutParams(-1,-1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setPadding(dp(20),dp(18),dp(20),dp(88));
        LinearLayout body=vertical();scroll.addView(body,new ScrollView.LayoutParams(-1,-2));
        LinearLayout brandRow=new LinearLayout(this);brandRow.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout mark=new FrameLayout(this);mark.setBackground(background(0x55395a78,14));
        try { android.widget.ImageView logo=new android.widget.ImageView(this); logo.setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            logo.setImageDrawable(new android.graphics.drawable.PictureDrawable(com.caverock.androidsvg.SVG.getFromAsset(getAssets(),"figma/imgIconeBateriaReferenciaEnviada1.svg").renderToPicture()));
            mark.addView(logo,new FrameLayout.LayoutParams(dp(28),dp(15),Gravity.CENTER));
        } catch(Exception ignored) { }
        brandRow.addView(mark,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout brandLabels=vertical();LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.leftMargin=dp(12);
        brandLabels.addView(text("Battery",22,TEXT,true));brandLabels.addView(text("CONTROLE DE BATERIA",10,MUTED,true));brandRow.addView(brandLabels,bp);
        body.addView(brandRow);space(body,24);
        if(tab==2)buildSettings(body);else buildBattery(body);
        root.addView(Appearance.wrapWithBatteryDock(this,scroll,tab,selected->{if(selected==1)openApps();else{tab=selected;build();refreshData();}}),new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        if(previousBackdrop instanceof WebView) ((WebView)previousBackdrop).destroy();
    }
    private void buildBattery(LinearLayout body){
        body.addView(text("Sua bateria,",24,TEXT,false));
        body.addView(text("sob controle.",27,TEXT,true));space(body,18);
        LinearLayout conn=card(); connectionValue=text("●  Shizuku: verificando…",14,ACCENT,true);conn.addView(connectionValue);
        space(conn,3);conn.addView(text("Atualizar e gerenciar aplicativos  ›",12,MUTED,false));
        click(conn,"Abrir aplicativos e conexão Shizuku",this::openApps);attachCard(body,conn);space(body,14);
        LinearLayout battery=card();battery.addView(text("BATERIA DO DISPOSITIVO",11,MUTED,true));space(battery,14);
        LinearLayout details=new LinearLayout(this);details.setGravity(Gravity.CENTER_VERTICAL);
        gauge=new BatteryGauge(this);batteryValue=gauge.valueView();details.addView(gauge,new LinearLayout.LayoutParams(dp(142),dp(142)));
        LinearLayout data=vertical();LinearLayout.LayoutParams dlp=new LinearLayout.LayoutParams(0,-2,1);dlp.leftMargin=dp(16);
        batteryDetail=text("Verificando bateria…",14,TEXT,true);batteryDetail.setLineSpacing(dp(4),1f);data.addView(batteryDetail);details.addView(data,dlp);battery.addView(details);
        space(battery,14);battery.addView(text("Abrir ajustes do Android  ↗",13,ACCENT,true));
        click(battery,"Abrir ajustes de bateria do Android",()->{try{startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY));}catch(Exception e){android.widget.Toast.makeText(this,"Ajustes de bateria indisponíveis",android.widget.Toast.LENGTH_SHORT).show();}});
        attachCard(body,battery);space(body,23);
        body.addView(text("Informações do telefone",18,TEXT,true));space(body,10);
        LinearLayout row=new LinearLayout(this);row.setBaselineAligned(false);memoryValue=tile(row,"RAM","—");storageValue=tile(row,"ARMAZENAMENTO","—");body.addView(row);space(body,10);
        LinearLayout temps=new LinearLayout(this);temps.setBaselineAligned(false);cpuValue=tile(temps,"TEMPERATURA CPU","Indisponível");gpuValue=tile(temps,"TEMPERATURA GPU","Indisponível");body.addView(temps);space(body,8);
        body.addView(text("Temperaturas dependem dos sensores e do aparelho.",11,MUTED,false));space(body,24);
        body.addView(text("Modos por aplicativo",18,TEXT,true));space(body,10);
        LinearLayout apps=card();apps.addView(text("Gerenciar aplicativos",17,TEXT,true));space(apps,6);apps.addView(text("Consultar e alterar com Shizuku  ›",13,MUTED,false));
        click(apps,"Abrir modos por aplicativo",this::openApps);attachCard(body,apps);space(body,14);
    }
    private TextView tile(LinearLayout row,String label,String value){LinearLayout c=card();c.addView(text(label,10,MUTED,true));space(c,5);TextView v=text(value,16,TEXT,true);c.addView(v);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(82),1);if(row.getChildCount()>0)lp.leftMargin=dp(10);attachCard(row,c,lp);return v;}
    private void buildSettings(LinearLayout body){
        body.addView(text("Ajustes",25,TEXT,true));space(body,7);body.addView(text("Personalize a aparência do aplicativo.",14,MUTED,false));space(body,18);
        LinearLayout visual=card();visual.addView(text("Tema visual",17,TEXT,true));space(visual,7);visual.addView(text(Appearance.isGlass(this)?"Liquid Glass (escuro)":"Material (escuro)",14,ACCENT,true));space(visual,7);visual.addView(text("Toque para mudar o estilo visual.",12,MUTED,false));click(visual,"Alterar estilo visual",this::chooseTheme);attachCard(body,visual);space(body,12);
        LinearLayout lang=card();lang.addView(text("Idioma",17,TEXT,true));space(lang,7);lang.addView(text("Português • outras traduções ainda não implementadas",13,MUTED,false));attachCard(body,lang);space(body,12);
        LinearLayout android=card();android.addView(text("Configurações do Android",17,TEXT,true));space(android,7);android.addView(text("Abrir ajustes do aparelho  ›",13,MUTED,false));click(android,"Abrir configurações do Android",()->startActivity(new Intent(Settings.ACTION_SETTINGS)));attachCard(body,android);space(body,12);
        body.addView(text("O modo claro e os idiomas adicionais ainda não estão disponíveis.",12,MUTED,false));
    }
    private void chooseTheme(){String[] choices={"Material (escuro)","Liquid Glass (escuro)"};new android.app.AlertDialog.Builder(this).setTitle("Tema visual").setSingleChoiceItems(choices,Appearance.isGlass(this)?1:0,(dialog,which)->{getSharedPreferences("appearance",MODE_PRIVATE).edit().putBoolean("glass",which==1).apply();dialog.dismiss();recreate();}).setNegativeButton("Cancelar",null).show();}
    private void refreshData(){
        if(tab!=0)return;
        if(connectionValue!=null){boolean ready=false;try{ready=Shizuku.pingBinder()&&Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED;}catch(Exception ignored){}connectionValue.setText(ready?"Shizuku autorizado":"Shizuku não conectado ou não autorizado");}
        if(memoryValue!=null){ActivityManager m=(ActivityManager)getSystemService(ACTIVITY_SERVICE);if(m!=null){ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();m.getMemoryInfo(info);memoryValue.setText(Formatter.formatShortFileSize(this,Math.max(0,info.totalMem-info.availMem))+" / "+Formatter.formatShortFileSize(this,info.totalMem));}}
        if(storageValue!=null){try{StatFs s=new StatFs(Environment.getDataDirectory().getPath());long total=s.getTotalBytes(),used=Math.max(0,total-s.getAvailableBytes());storageValue.setText(Formatter.formatShortFileSize(this,used)+" / "+Formatter.formatShortFileSize(this,total));}catch(RuntimeException e){storageValue.setText("Indisponível");}}
        renderBattery(registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
        if(sensorPending.compareAndSet(false,true)){sensorWorker.execute(()->{try{TemperatureReader.Result r=TemperatureReader.readAvailable();runOnUiThread(()->{if(isFinishing()||isDestroyed()||tab!=0)return;if(cpuValue!=null)cpuValue.setText(r.cpu==null?"Indisponível":String.format(Locale.getDefault(),"%.1f °C",r.cpu));if(gpuValue!=null)gpuValue.setText(r.gpu==null?"Indisponível":String.format(Locale.getDefault(),"%.1f °C",r.gpu));});}finally{sensorPending.set(false);}});}

    }
    private void renderBattery(Intent i){if(i==null||batteryValue==null||batteryDetail==null)return;int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,-1),state=i.getIntExtra(BatteryManager.EXTRA_STATUS,-1),temp=i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);int pct=level>=0&&scale>0?Math.max(0,Math.min(100,Math.round(100f*level/scale))):-1; if(gauge!=null)gauge.setLevel(pct);else batteryValue.setText(pct<0?"—%":pct+"%");String status=state==BatteryManager.BATTERY_STATUS_CHARGING?"Carregando":state==BatteryManager.BATTERY_STATUS_FULL?"Carregada":state==BatteryManager.BATTERY_STATUS_DISCHARGING?"Descarregando":"Estado indisponível";String temperature=temp==Integer.MIN_VALUE?"Temperatura indisponível":String.format(Locale.getDefault(),"%.1f °C",temp/10f);batteryDetail.setText(status+"\nTemperatura da bateria: "+temperature);}
}
