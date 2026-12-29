package com.salatiel.batteryguard;

import android.app.ActivityManager;
import android.os.PowerManager;
import android.animation.ValueAnimator;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.content.res.ColorStateList;
import com.google.android.material.button.MaterialButton;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.ImageDecoder;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.AnimatedImageDrawable;
import android.widget.FrameLayout;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.net.TrafficStats;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.PopupMenu;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.text.TextWatcher;
import android.text.Editable;
import android.content.pm.ApplicationInfo;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** User-controlled maintenance: no cross-app cache access or automatic deletion. */
public final class ToolsActivity extends AppCompatActivity {
    private static final int PICK_APK=301,PICK_VIDEO=302,PICK_PHOTO=303,PICK_FILE=304;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private LinearLayout body;
    private TextView cache;
    private StatusOrb cacheOrb,animatedOrb;
    private ImageView optimizeImage;
    private ValueAnimator orbAnimator;
    private boolean resumed,animateOrb,cacheScanning,cacheReady;
    private volatile boolean cancelCacheScan;
    private long cacheBytes;
    private MaterialButton cacheAction;
    private TextView cacheRowStatus;
    private android.widget.CheckBox cacheSelected;
    private LinearLayout screenRoot;
    private boolean busy;
    private final Handler networkHandler=new Handler(Looper.getMainLooper());
    private Runnable networkTick;
    private long previousRx=-1,previousTx=-1,previousTime;
    private int dp(int x){return Appearance.dp(this,x);}
    private TextView text(String value,int size,int color,boolean bold){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(null,Typeface.BOLD);return v;}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private void space(int h){body.addView(new View(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private void heading(String title){TextView h=text(title,24,0xfff4f4f5,false);body.addView(h);space(12);}
    private void note(String value){TextView t=text(value,14,0xffacacb0,false);body.addView(t);space(15);}
    private void item(String symbol,int color,String title,String desc,Runnable action){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(16),dp(16),dp(16));row.setBackground(shape(0xff202022,18));row.setFocusable(true);row.setClickable(true);row.setContentDescription(title+". "+desc);
        TextView icon=text(symbol,23,color,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(38),dp(42)));
        LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(12),0,dp(8),0);words.addView(text(title,16,0xfff5f5f6,true));TextView detail=text(desc,13,0xffa4a4a8,false);words.addView(detail);row.addView(words,new LinearLayout.LayoutParams(0,-2,1));row.addView(text("›",26,0xff929298,false));row.setOnClickListener(v->{if(busy){Toast.makeText(this,"Aguarde a operação terminar.",Toast.LENGTH_SHORT).show();return;}action.run();});body.addView(row,new LinearLayout.LayoutParams(-1,-2));space(10);
    }
    @Override public void onCreate(Bundle state){
        setTheme(Appearance.isGlass(this)?R.style.GlassTheme:R.style.AppTheme);super.onCreate(state);getWindow().setStatusBarColor(0xff000000);getWindow().setNavigationBarColor(0xff000000);
        LinearLayout root=new LinearLayout(this);screenRoot=root;root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff000000);setContentView(root);
        String mode=getIntent().getStringExtra("mode");LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(52)));
        TextView back=text("‹",36,0xffeeeeef,false);back.setContentDescription("Voltar");back.setGravity(Gravity.CENTER);back.setFocusable(true);back.setOnClickListener(v->onBackPressed());toolbar.addView(back,new LinearLayout.LayoutParams(dp(52),-1));
        TextView toolbarTitle=text("apps".equals(mode)?"Gerenciar apps":"deep".equals(mode)?"Limpeza profunda":"",17,0xfff5f5f5,true);toolbarTitle.setGravity(Gravity.CENTER);toolbar.addView(toolbarTitle,new LinearLayout.LayoutParams(0,-1,1));
        TextView settingsButton=text("⚙",23,0xffeeeeef,false);settingsButton.setGravity(Gravity.CENTER);settingsButton.setContentDescription("Configurações");settingsButton.setFocusable(true);settingsButton.setOnClickListener(v->{if(busy)return;PopupMenu menu=new PopupMenu(this,settingsButton);menu.getMenu().add("Tema visual").setOnMenuItemClickListener(item->{new AlertDialog.Builder(this).setTitle("Tema visual").setSingleChoiceItems(new String[]{"Material Design 3","Liquid Glass"},Appearance.isGlass(this)?1:0,(dialog,which)->{dialog.dismiss();boolean next=which==1;if(next!=Appearance.isGlass(this)){getSharedPreferences("appearance",MODE_PRIVATE).edit().putBoolean("glass",next).apply();recreate();}}).setNegativeButton("Cancelar",null).show();return true;});menu.getMenu().add("Configurações do Android").setOnMenuItemClickListener(item->{settings(Settings.ACTION_SETTINGS);return true;});menu.show();});toolbar.addView(settingsButton,new LinearLayout.LayoutParams(dp(52),-1));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(6),dp(16),dp(30));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if("clean".equals(mode))showClean();else if("speed".equals(mode))showSpeed();else if("battery".equals(mode))showBattery();else if("optimize".equals(mode))showOptimize();else if("network".equals(mode))showNetwork();else if("apps".equals(mode))showApps();else if("deep".equals(mode))showDeep();else if("apk".equals(mode)){showDeep();pick(PICK_APK);}else if("photos".equals(mode)){showDeep();pick(PICK_PHOTO);}else if("whatsapp".equals(mode)){showExtras();openAppDetails("WhatsApp","com.whatsapp");}else if("facebook".equals(mode)){showExtras();openAppDetails("Facebook","com.facebook.katana");}else if(mode!=null&&mode.startsWith("vendor:")){showExtras();vendor(mode.substring(7));}else showExtras();
    }
    private void category(String title,String detail){LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(2),dp(13),dp(2),dp(13));TextView label=text(title,15,0xfff5f5f5,true);line.addView(label,new LinearLayout.LayoutParams(0,-2,1));line.addView(text(detail,12,0xffa5a5aa,false));body.addView(line);}
    private void categoryAction(String title,String detail,Runnable action){LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(2),dp(13),dp(2),dp(13));line.setFocusable(true);line.setClickable(true);line.setContentDescription(title+". "+detail);line.addView(text(title,15,0xfff5f5f5,true),new LinearLayout.LayoutParams(0,-2,1));line.addView(text(detail+"  ›",12,0xffa5a5aa,false));line.setOnClickListener(v->{if(!busy)action.run();});body.addView(line);}
    private void showClean(){
        heading("Limpeza");cacheOrb=new StatusOrb(this,0xffe15142,"—","Inicializando…");body.addView(cacheOrb,new LinearLayout.LayoutParams(-1,dp(245)));space(18);cache=cacheOrb.value;
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(2),dp(8),dp(2),dp(8));row.addView(text("Arquivos em cache",15,0xfff5f5f5,true),new LinearLayout.LayoutParams(0,-2,1));cacheRowStatus=text("Verificando…",12,0xffa5a5aa,false);row.addView(cacheRowStatus);cacheSelected=new android.widget.CheckBox(this);cacheSelected.setButtonTintList(ColorStateList.valueOf(0xffff831f));cacheSelected.setChecked(true);cacheSelected.setContentDescription("Selecionar cache deste aplicativo");row.addView(cacheSelected);body.addView(row);
        categoryAction("Arquivos obsoletos","Não verificados",()->alert("Arquivos obsoletos","Este aplicativo não tem acesso para identificar arquivos privados de outros aplicativos."));categoryAction("Pacotes","Revisão manual",()->pick(PICK_APK));categoryAction("Resíduos","Não verificados",()->alert("Resíduos","Este aplicativo não tem acesso para procurar resíduos privados de outros aplicativos."));space(10);
        note("A análise e a limpeza cobrem apenas o cache deste app. Arquivos obsoletos e resíduos de outros apps não são incluídos.");
        cacheAction=new MaterialButton(this);cacheAction.setAllCaps(false);cacheAction.setCornerRadius(dp(14));cacheAction.setBackgroundTintList(ColorStateList.valueOf(0xff202022));cacheAction.setTextColor(0xffeeeeef);LinearLayout.LayoutParams button=new LinearLayout.LayoutParams(-1,dp(52));button.setMargins(dp(16),dp(3),dp(16),dp(14));screenRoot.addView(cacheAction,button);
        cacheSelected.setOnCheckedChangeListener((b,checked)->updateCacheAction());cacheAction.setOnClickListener(v->{if(cacheScanning){cancelCacheScan=true;cacheAction.setEnabled(false);cacheOrb.caption.setText("Interrompendo…");}else if(cacheReady&&cacheSelected.isChecked())confirmClean();else if(!cacheReady)beginCacheScan();});beginCacheScan();
    }
    private void updateCacheAction(){if(cacheAction==null)return;if(cacheScanning){cacheAction.setText("Parar");cacheAction.setEnabled(true);cacheAction.setBackgroundTintList(ColorStateList.valueOf(0xff202022));}else if(!cacheReady){cacheAction.setText("Verificar novamente");cacheAction.setEnabled(true);cacheAction.setBackgroundTintList(ColorStateList.valueOf(0xff303034));}else{cacheAction.setText("Limpar "+Formatter.formatFileSize(this,cacheSelected.isChecked()?cacheBytes:0));cacheAction.setEnabled(cacheSelected.isChecked());cacheAction.setBackgroundTintList(ColorStateList.valueOf(0xffe97820));}}
    private void beginCacheScan(){if(busy)return;busy=true;cacheScanning=true;cacheReady=false;cancelCacheScan=false;cacheOrb.value.setText("0 B");cacheOrb.caption.setText("Verificando cache deste app…");cacheRowStatus.setText("Verificando…");updateCacheAction();startOrb(cacheOrb);
        worker.execute(()->{final long[] last={0};CacheWalker.Result result=CacheWalker.count(getCacheDir(),()->cancelCacheScan,bytes->{long now=SystemClock.elapsedRealtime();if(now-last[0]>=100){last[0]=now;runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()&&cacheScanning)cacheOrb.value.setText(Formatter.formatFileSize(this,bytes));});}});
            runOnUiThread(()->{if(isDestroyed()||isFinishing())return;busy=false;cacheScanning=false;stopOrb();cacheBytes=result.bytes;cacheReady=!result.cancelled&&result.unreadable==0;cacheOrb.value.setText(Formatter.formatFileSize(this,result.bytes));cacheOrb.caption.setText(result.cancelled?"Análise interrompida":result.unreadable>0?"Análise parcial":"Cache deste app");cacheRowStatus.setText(result.cancelled?"Interrompida":result.unreadable>0?"Acesso parcial":Formatter.formatFileSize(this,result.bytes));updateCacheAction();});});
    }
    private void confirmClean(){if(busy||!cacheReady||!cacheSelected.isChecked())return;new AlertDialog.Builder(this).setTitle("Limpar cache deste app?").setMessage("Serão removidos arquivos temporários do Battery Mode Checker, exceto os arquivos de atualização. Arquivos pessoais e caches de outros apps não serão apagados.").setNegativeButton("Cancelar",null).setPositiveButton("Limpar",(d,w)->{busy=true;cacheAction.setEnabled(false);cacheAction.setText("Limpando…");cacheOrb.caption.setText("Limpando cache deste app…");startOrb(cacheOrb);worker.execute(()->{long removed=SecurityActivity.countOrDelete(getCacheDir(),true,true);CacheWalker.Result remaining=CacheWalker.count(getCacheDir(),()->false,n->{});boolean partial=remaining.bytes>0||remaining.unreadable>0;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;busy=false;stopOrb();showCleanComplete(removed,partial);});});}).show();}
    private void showCleanComplete(long removed,boolean partial){body.removeAllViews();cacheAction.setText("Voltar");cacheAction.setEnabled(true);cacheAction.setBackgroundTintList(ColorStateList.valueOf(0xff303034));cacheAction.setOnClickListener(v->finish());heading("Limpeza");StatusOrb done=new StatusOrb(this,0xff95bfff,"✦","Cache deste app");done.value.setTextColor(0xff438cff);body.addView(done,new LinearLayout.LayoutParams(-1,dp(180)));TextView complete=text(partial?"Limpeza parcial":"Limpeza concluída",17,0xff40aaff,true);complete.setGravity(Gravity.CENTER);body.addView(complete);space(20);item("✓",0xff50a6ff,partial?"Cache restante":"Limpeza concluída",Formatter.formatFileSize(this,removed)+" removidos do cache deste app."+(partial?" Alguns itens permanecem ou não puderam ser lidos.":""),()->settings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));appItem("WhatsApp","com.whatsapp");appItem("Facebook","com.facebook.katana");item("▦",0xffff9b27,"Limpeza profunda","Revise apps, fotos, vídeos, APKs e arquivos.",this::openDeep);}
    private void startOrb(StatusOrb orb){animatedOrb=orb;animateOrb=true;if(!resumed||!ValueAnimator.areAnimatorsEnabled())return;stopAnimatorOnly();orbAnimator=ValueAnimator.ofFloat(0,360);orbAnimator.setDuration(2400);orbAnimator.setInterpolator(new android.view.animation.LinearInterpolator());orbAnimator.setRepeatCount(ValueAnimator.INFINITE);orbAnimator.addUpdateListener(a->{if(animatedOrb!=null)animatedOrb.setPhase((Float)a.getAnimatedValue());});orbAnimator.start();}
    private void stopAnimatorOnly(){if(orbAnimator!=null){orbAnimator.cancel();orbAnimator=null;}}
    private void stopOrb(){animateOrb=false;stopAnimatorOnly();animatedOrb=null;}
    private void showSpeed(){
        heading("Acelerar velocidade");ActivityManager.MemoryInfo memory=new ActivityManager.MemoryInfo();((ActivityManager)getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(memory);
        StatusOrb orb=new StatusOrb(this,0xff696969,Formatter.formatFileSize(this,memory.availMem),"Memória disponível");body.addView(orb,new LinearLayout.LayoutParams(-1,dp(250)));startOrb(orb);space(18);
        category("Apps de terceiros em execução","Não disponível");category("Apps de sistema em execução","Não disponível");category("Apps em execução bloqueados","Não disponível");space(8);
        note("Memória disponível no momento. O Android gerencia processos; este app não encerra outros aplicativos nem garante aumento de velocidade.");
        item("▦",0xff448fff,"Gerenciar apps","Revise os aplicativos nas configurações do sistema.",()->settings(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        item("ϟ",0xff30d85c,"Bateria","Abra os ajustes de bateria do Android.",()->settings(Intent.ACTION_POWER_USAGE_SUMMARY));
    }
    private void showOptimize(){
        FrameLayout orb=new FrameLayout(this);optimizeImage=new ImageView(this);optimizeImage.setScaleType(ImageView.ScaleType.FIT_CENTER);try{Drawable d=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getResources(),R.raw.security_orb_scan));optimizeImage.setImageDrawable(d);}catch(Exception e){optimizeImage.setImageResource(R.drawable.security_orb);}orb.addView(optimizeImage,new FrameLayout.LayoutParams(-1,-1));TextView label=text("Revisar",30,0xffffffff,true);label.setGravity(Gravity.CENTER);orb.addView(label,new FrameLayout.LayoutParams(-1,-1));body.addView(orb,new LinearLayout.LayoutParams(-1,dp(260)));space(28);
        note("Escolha o que deseja revisar. Nenhuma alteração ou limpeza é feita automaticamente.");
        item("☂",0xff27aaff,"Segurança do sistema","Revisar as configurações de segurança do Android.",()->settings(Settings.ACTION_SECURITY_SETTINGS));
        item("✦",0xff27aaff,"Limpar cache","Analisar o cache deste aplicativo antes de limpar.",()->startActivity(new Intent(this,ToolsActivity.class).putExtra("mode","clean")));
        item("◆",0xff27aaff,"Segurança","Iniciar uma verificação local de APKs.",()->startActivity(new Intent(this,SecurityActivity.class).putExtra("start_scan",true)));
    }
    private void updateOptimizeAnimation(){if(optimizeImage==null)return;Drawable d=optimizeImage.getDrawable();if(d instanceof AnimatedImageDrawable){AnimatedImageDrawable animation=(AnimatedImageDrawable)d;if(resumed&&ValueAnimator.areAnimatorsEnabled()){animation.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);if(!animation.isRunning())animation.start();}else animation.stop();}}
    private void showBattery(){
        heading("Bateria");Intent info=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));int level=info==null?-1:info.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=info==null?-1:info.getIntExtra(BatteryManager.EXTRA_SCALE,-1),status=info==null?-1:info.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
        String percent=level>=0&&scale>0?Math.round(level*100f/scale)+"%":"—";String state=status==BatteryManager.BATTERY_STATUS_CHARGING?"Carregando":status==BatteryManager.BATTERY_STATUS_FULL?"Carregada":status==BatteryManager.BATTERY_STATUS_DISCHARGING?"Descarregando":"Estado indisponível";
        LinearLayout levelCard=new LinearLayout(this);levelCard.setOrientation(LinearLayout.VERTICAL);levelCard.setPadding(dp(18),dp(15),dp(18),dp(15));levelCard.setBackground(shape(0xff075521,16));levelCard.addView(text(percent,40,0xffffffff,true));levelCard.addView(text(state+" · nível informado pelo Android",13,0xffdcffe3,false));body.addView(levelCard);space(14);
        PowerManager pm=(PowerManager)getSystemService(Context.POWER_SERVICE);String mode=pm!=null&&pm.isPowerSaveMode()?"Economia ativada":"Economia desativada";
        categoryAction("Modo atual",mode,()->settings(Settings.ACTION_BATTERY_SAVER_SETTINGS));
        categoryAction("Check-up da bateria","Estado do Android",()->batteryDetails(info));
        categoryAction("Proteção da bateria","Ajustes do aparelho",()->settings(Intent.ACTION_POWER_USAGE_SUMMARY));
        categoryAction("Recursos adicionais","Modos por aplicativo",this::openBatteryTab);space(15);
        item("ϟ",0xff36a9ff,"Uso de bateria","Ver histórico e consumo nas configurações do Android, quando disponíveis.",()->settings(Intent.ACTION_POWER_USAGE_SUMMARY));
        note("O tempo restante e o consumo detalhado não são estimados por este aplicativo. A disponibilidade das opções depende do aparelho.");
    }
    private void batteryDetails(Intent info){if(info==null){alert("Check-up da bateria","O Android não forneceu os dados da bateria.");return;}int health=info.getIntExtra(BatteryManager.EXTRA_HEALTH,BatteryManager.BATTERY_HEALTH_UNKNOWN);String condition=health==BatteryManager.BATTERY_HEALTH_GOOD?"Boa":health==BatteryManager.BATTERY_HEALTH_OVERHEAT?"Superaquecimento":health==BatteryManager.BATTERY_HEALTH_DEAD?"Falha":health==BatteryManager.BATTERY_HEALTH_COLD?"Fria":"Desconhecida";int temp=info.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE),voltage=info.getIntExtra(BatteryManager.EXTRA_VOLTAGE,-1);String details="Estado informado pelo Android: "+condition+"\nTemperatura: "+(temp==Integer.MIN_VALUE?"indisponível":String.format(Locale.getDefault(),"%.1f °C",temp/10f))+"\nTensão: "+(voltage<0?"indisponível":voltage+" mV")+"\n\nEstes dados não medem a capacidade ou o desgaste da bateria.";alert("Check-up da bateria",details);}
    private void openBatteryTab(){Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(i);finish();}
    private void showNetwork(){heading("Velocidade da rede");note("Tráfego total do aparelho por segundo, incluindo os apps e as interfaces de rede. Não mede a velocidade contratada.");TextView receive=text("Recebendo: —",21,0xffffffff,true),send=text("Enviando: —",21,0xffffffff,true);receive.setPadding(dp(18),dp(18),dp(18),dp(10));send.setPadding(dp(18),dp(10),dp(18),dp(18));LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setBackground(shape(0xff202022,20));box.addView(receive);box.addView(send);body.addView(box);space(16);
        networkTick=new Runnable(){public void run(){long now=SystemClock.elapsedRealtime(),rx=TrafficStats.getTotalRxBytes(),tx=TrafficStats.getTotalTxBytes();if(rx<0||tx<0){receive.setText("Tráfego indisponível neste aparelho");send.setText("O Android não forneceu os contadores.");return;}if(previousRx>=0&&now>previousTime&&rx>=previousRx&&tx>=previousTx){long ms=now-previousTime;receive.setText("Recebendo: "+Formatter.formatFileSize(ToolsActivity.this,(rx-previousRx)*1000/ms)+"/s");send.setText("Enviando: "+Formatter.formatFileSize(ToolsActivity.this,(tx-previousTx)*1000/ms)+"/s");}previousRx=rx;previousTx=tx;previousTime=now;networkHandler.postDelayed(this,1000);}};
        item("◉",0xff448fff,"Configurações de rede","Abrir as conexões do Android.",()->settings(Settings.ACTION_WIRELESS_SETTINGS));}
    @Override protected void onResume(){super.onResume();resumed=true;updateOptimizeAnimation();if(animateOrb&&animatedOrb!=null)startOrb(animatedOrb);if(networkTick!=null){previousRx=-1;previousTx=-1;networkHandler.post(networkTick);}}
    @Override protected void onPause(){resumed=false;updateOptimizeAnimation();stopAnimatorOnly();if(networkTick!=null)networkHandler.removeCallbacks(networkTick);super.onPause();}
    private void showApps(){
        screenRoot.removeView((View)body.getParent());
        LinearLayout top=new LinearLayout(this);top.setOrientation(LinearLayout.VERTICAL);top.setPadding(dp(16),0,dp(16),dp(8));screenRoot.addView(top);
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(0xffffffff);search.setHintTextColor(0xff99999f);search.setTextSize(15);search.setHint("Pesquisar apps");search.setContentDescription("Pesquisar aplicativos instalados");search.setPadding(dp(15),0,dp(15),0);search.setBackground(shape(0xff222225,24));LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,dp(48));sp.topMargin=dp(14);top.addView(search,sp);
        LinearLayout shortcuts=new LinearLayout(this);shortcuts.setGravity(Gravity.CENTER);shortcuts.setPadding(dp(4),dp(6),dp(4),dp(6));shortcuts.setBackground(shape(0xff202022,18));LinearLayout.LayoutParams sh=new LinearLayout.LayoutParams(-1,dp(72));sh.topMargin=dp(10);top.addView(shortcuts,sh);
        String[] shortcutTitles={"Bloqueio de apps","Dual apps","Início automático"};int[] shortcutColors={0xff2bdc59,0xffffc428,0xff36aafa};String[] shortcutSymbols={"◆","●","☷"};for(int i=0;i<shortcutTitles.length;i++){String titleText=shortcutTitles[i];LinearLayout choice=new LinearLayout(this);choice.setOrientation(LinearLayout.VERTICAL);choice.setGravity(Gravity.CENTER);choice.setFocusable(true);choice.setContentDescription(titleText);choice.setOnClickListener(v->vendor(titleText));TextView symbol=text(shortcutSymbols[i],22,shortcutColors[i],true);symbol.setGravity(Gravity.CENTER);choice.addView(symbol);TextView label=text(titleText,12,0xffe7e7ea,false);label.setGravity(Gravity.CENTER);choice.addView(label);shortcuts.addView(choice,new LinearLayout.LayoutParams(0,-1,1));}
        TextView loading=text("Carregando aplicativos…",13,0xffa4a4aa,false);loading.setPadding(0,dp(10),0,0);top.addView(loading);
        ListView list=new ListView(this);list.setDivider(null);list.setBackground(shape(0xff202022,16));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.setMargins(dp(16),0,dp(16),dp(14));screenRoot.addView(list,lp);
        ArrayList<ApplicationInfo> all=new ArrayList<>(),shown=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){public int getCount(){return shown.size();}public Object getItem(int p){return shown.get(p);}public long getItemId(int p){return p;}public View getView(int p,View old,android.view.ViewGroup parent){LinearLayout row=old instanceof LinearLayout?(LinearLayout)old:new LinearLayout(ToolsActivity.this);row.removeAllViews();row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(12),dp(12),dp(12));ApplicationInfo a=shown.get(p);ImageView icon=new ImageView(ToolsActivity.this);try{icon.setImageDrawable(a.loadIcon(getPackageManager()));}catch(Exception ignored){}row.addView(icon,new LinearLayout.LayoutParams(dp(36),dp(36)));LinearLayout words=new LinearLayout(ToolsActivity.this);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(12),0,dp(8),0);words.addView(text(a.loadLabel(getPackageManager()).toString(),15,0xfff3f3f4,true));words.addView(text(a.packageName,12,0xff99999f,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));row.addView(text("›",24,0xffa5a5a8,false));return row;}};list.setAdapter(adapter);list.setOnItemClickListener((parent,view,pos,id)->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+shown.get(pos).packageName))));
        Runnable filter=()->{String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);shown.clear();for(ApplicationInfo a:all)if(a.packageName.toLowerCase(Locale.ROOT).contains(q)||a.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT).contains(q))shown.add(a);adapter.notifyDataSetChanged();loading.setText(shown.size()+" apps visíveis · toque para abrir informações");};
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){filter.run();}public void afterTextChanged(Editable e){}});
        worker.execute(()->{try{ArrayList<ApplicationInfo> apps=new ArrayList<>(getPackageManager().getInstalledApplications(0));Collections.sort(apps,Comparator.comparing(a->a.loadLabel(getPackageManager()).toString().toLowerCase(Locale.ROOT)));runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()){all.addAll(apps);filter.run();}});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&!isFinishing())loading.setText("Não foi possível listar aplicativos.");});}});
    }
    private void groupedItem(LinearLayout group,String symbol,int color,String title,String detail,Runnable action){LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(12),dp(12),dp(12));row.setFocusable(true);row.setClickable(true);row.setContentDescription(title+". "+detail);TextView icon=text(symbol,21,color,true);icon.setGravity(Gravity.CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(37),dp(40)));LinearLayout words=new LinearLayout(this);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(10),0,dp(8),0);words.addView(text(title,15,0xfff4f4f5,true));words.addView(text(detail,12,0xffa4a4a8,false));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));row.addView(text("›",22,0xffa5a5aa,false));row.setOnClickListener(v->{if(!busy)action.run();});group.addView(row);}
    private void showDeep(){
        if(!"deep".equals(getIntent().getStringExtra("mode")))heading("Limpeza profunda");
        try{StatFs fs=new StatFs(Environment.getDataDirectory().getPath());long total=fs.getTotalBytes(),available=fs.getAvailableBytes(),used=Math.max(0,total-fs.getFreeBytes());int percent=total>0?(int)Math.min(100,Math.round(100d*used/total)):0;TextView usage=text(total>0?percent+"%":"—",40,0xffffffff,true);body.addView(usage);body.addView(text("Espaço em uso",13,0xffa4a4aa,false));space(10);android.widget.ProgressBar bar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);bar.setProgress(percent);bar.setProgressTintList(ColorStateList.valueOf(0xff26aaff));body.addView(bar,new LinearLayout.LayoutParams(-1,dp(12)));space(7);body.addView(text(total>0?Formatter.formatFileSize(this,available)+" disponível de "+Formatter.formatFileSize(this,total):"Armazenamento indisponível",12,0xffa4a4aa,false));space(20);}catch(Exception e){note("Não foi possível consultar o armazenamento.");}
        TextView hint=text("Revisar itens para liberar espaço",14,0xffa4a4aa,false);body.addView(hint);space(10);
        LinearLayout group=new LinearLayout(this);group.setOrientation(LinearLayout.VERTICAL);group.setBackground(shape(0xff202022,16));body.addView(group);space(16);
        groupedItem(group,"▧",0xffff8618,"Excluir pacotes de instalação","Selecionar um arquivo APK para revisão.",()->pick(PICK_APK));
        groupedItem(group,"▷",0xff9677ff,"Excluir vídeos","Selecionar um vídeo para revisão.",()->pick(PICK_VIDEO));
        groupedItem(group,"▦",0xffff535b,"Desinstalar apps","Revisar aplicativos no Android.",()->settings(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        groupedItem(group,"◷",0xff33d76c,"Limpar dados do app","Selecionar um app nas configurações do sistema.",()->settings(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS));
        groupedItem(group,"▤",0xffff9c27,"Excluir arquivos grandes","Escolher manualmente um arquivo para revisão.",()->pick(PICK_FILE));
        groupedItem(group,"▧",0xff9577ff,"Excluir fotos","Selecionar uma foto para revisão.",()->pick(PICK_PHOTO));
        body.addView(text("Apps",14,0xffa4a4aa,false));space(10);LinearLayout apps=new LinearLayout(this);apps.setOrientation(LinearLayout.VERTICAL);apps.setBackground(shape(0xff202022,16));body.addView(apps);space(12);groupedItem(apps,"●",0xff34d36b,"Limpeza do WhatsApp","Abrir informações do WhatsApp.",()->openAppDetails("WhatsApp","com.whatsapp"));groupedItem(apps,"●",0xff448fff,"Limpar Facebook","Abrir informações do Facebook.",()->openAppDetails("Facebook","com.facebook.katana"));
        note("Arquivos selecionados só são excluídos após confirmação e se o provedor permitir. O aplicativo não procura arquivos grandes automaticamente.");
    }
    private void showExtras(){heading("Recursos comuns");note("Algumas opções são exclusivas de certos fabricantes; quando indisponíveis, abra as configurações do aparelho.");item("▦",0xffff8618,"Limpeza profunda","Fotos, vídeos, APKs e apps.",this::openDeep);item("▧",0xffffb52b,"Excluir APKs","Escolher e confirmar um pacote de instalação.",()->pick(PICK_APK));item("▧",0xff9577ff,"Excluir fotos","Escolher e confirmar uma foto.",()->pick(PICK_PHOTO));appItem("WhatsApp","com.whatsapp");appItem("Facebook","com.facebook.katana");for(String feature:new String[]{"Segundo espaço","Lista de bloqueio","Bloqueio de apps","Dual apps","Game Turbo","Início automático"})item("◆",0xff448fff,feature,"Recurso dependente do fabricante.",()->vendor(feature));item("◆",0xff448fff,"Proteção à privacidade","Abrir ajustes de privacidade do Android.",()->settings(Settings.ACTION_PRIVACY_SETTINGS));}
    private void appItem(String name,String pkg){item("●",0xff34d36b,"Limpar "+name,"Abrir informações do app para revisar armazenamento.",()->openAppDetails(name,pkg));}
    private void openAppDetails(String name,String pkg){try{getPackageManager().getApplicationInfo(pkg,0);}catch(Exception e){alert("Aplicativo não encontrado",name+" não está disponível neste aparelho.");return;}new AlertDialog.Builder(this).setTitle("Limpar "+name).setMessage("O Android não permite limpar dados ou cache de outro app diretamente. Nas informações do aplicativo, revise as opções disponíveis antes de continuar.").setNegativeButton("Cancelar",null).setPositiveButton("Abrir informações",(d,w)->launch(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+pkg)))).show();}
    private void vendor(String feature){new AlertDialog.Builder(this).setTitle(feature).setMessage("Este recurso depende do fabricante e pode não existir neste aparelho. O Battery Mode Checker não ativa nem modifica essa função. Procure-a nas configurações do Android.").setNegativeButton("Fechar",null).setPositiveButton("Abrir configurações",(d,w)->settings(Settings.ACTION_SETTINGS)).show();}
    private void openDeep(){startActivity(new Intent(this,ToolsActivity.class).putExtra("mode","deep"));}
    private void settings(String action){launch(new Intent(action));}
    private void launch(Intent intent){try{startActivity(intent);}catch(ActivityNotFoundException|SecurityException e){alert("Opção indisponível","Esta tela de configurações não está disponível neste aparelho.");}}
    private void pick(int request){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(request==PICK_PHOTO?"image/*":request==PICK_VIDEO?"video/*":"*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);try{startActivityForResult(i,request);}catch(ActivityNotFoundException|SecurityException e){alert("Seletor indisponível","Não foi possível abrir o seletor de arquivos do Android.");}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request<PICK_APK||request>PICK_FILE||result!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();String name=null,mime=null;int flags=0;try{
        if(!DocumentsContract.isDocumentUri(this,uri))throw new IllegalArgumentException("O provedor não retornou um documento compatível.");
        try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS},null,null,null)){if(c==null||!c.moveToFirst())throw new IllegalArgumentException("Não foi possível consultar o arquivo.");name=c.getString(0);mime=c.getString(1);flags=c.getInt(2);}
        if(name==null||name.trim().isEmpty())throw new IllegalArgumentException("O arquivo não tem um nome verificável.");
        if(!canDelete(request,name,mime,flags))throw new IllegalArgumentException("O tipo de arquivo não corresponde à escolha ou o provedor não permite exclusão. Use o app Arquivos para revisar.");
        final String selected=name;new AlertDialog.Builder(this).setTitle("Excluir arquivo?").setMessage("Excluir definitivamente o arquivo selecionado: "+selected+"? A recuperação pode não ser possível.").setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(d,w)->delete(uri)).show();
    }catch(Exception e){alert("Não foi possível selecionar",e.getMessage()==null?"Arquivo indisponível.":e.getMessage());}}
    static boolean canDelete(int request,String name,String mime,int flags){if(name==null||mime==null||DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)||(flags&DocumentsContract.Document.FLAG_SUPPORTS_DELETE)==0)return false;if(request==PICK_APK)return name.toLowerCase(Locale.ROOT).endsWith(".apk");if(request==PICK_VIDEO)return mime.startsWith("video/");if(request==PICK_PHOTO)return mime.startsWith("image/");return request==PICK_FILE;}
    private void delete(Uri uri){busy=true;worker.execute(()->{boolean ok=false;try{ok=DocumentsContract.deleteDocument(getContentResolver(),uri);}catch(Exception ignored){}final boolean deleted=ok;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){busy=false;alert(deleted?"Arquivo excluído":"Exclusão não concluída",deleted?"O provedor confirmou a exclusão do arquivo selecionado.":"O provedor não confirmou a exclusão. Nenhum outro arquivo foi selecionado.");}});});}
    private void alert(String title,String msg){if(!isFinishing()&&!isDestroyed())new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("OK",null).show();}
    @Override public void onBackPressed(){if(cacheScanning){cancelCacheScan=true;if(cacheAction!=null){cacheAction.setEnabled(false);cacheOrb.caption.setText("Interrompendo…");}return;}if(busy){Toast.makeText(this,"Aguarde a limpeza terminar.",Toast.LENGTH_SHORT).show();return;}super.onBackPressed();}
    @Override protected void onDestroy(){cancelCacheScan=true;stopOrb();worker.shutdown();super.onDestroy();}
}
