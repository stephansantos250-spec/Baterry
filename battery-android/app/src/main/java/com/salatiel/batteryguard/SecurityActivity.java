package com.salatiel.batteryguard;

import android.app.AlertDialog;
import android.animation.ValueAnimator;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.text.TextWatcher;
import android.text.Editable;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import android.content.pm.ApplicationInfo;
import android.database.Cursor;
import android.provider.OpenableColumns;
import android.util.AtomicFile;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** On-demand Android scanner. This is not real-time protection. */
public final class SecurityActivity extends AppCompatActivity {
    private boolean glass;
    private int bg,card,fg,muted,accent;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView cacheLabel,batterySummary,storageSummary;
    private View cleanButton;
    private boolean cleaning;
    private volatile boolean cancelScan;
    private boolean scanning;
    private boolean visualScan, activityResumed;
    private FrameLayout screenHost;
    private LinearLayout dashboard, scanScreen;
    private StatusOrb scanOrb;
    private TextView scanStage,scanDetail,scanIndicator;
    private MaterialButton scanStop,scanReview;
    private ValueAnimator scanAnimator;
    private ImageView heroImage;
    private TextView scanStatus, statusSummary, heroValue, heroCaption;
    private View scanFiles,scanApps,importSignatures;
    private MaterialButton cancelButton,reviewButton;
    private final LinkedHashMap<String,String> matchedApps=new LinkedHashMap<>();
    private static final int PICK_FILE=201,PICK_SIGNATURES=202;
    private int dp(int n){return Appearance.dp(this,n);}
    private GradientDrawable surface(){
        GradientDrawable d=glass?new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff30343e,0xff1e2026}):new GradientDrawable();
        if(glass)d.setStroke(dp(1),0xff464b55);else d.setColor(0xff202022);d.setCornerRadius(dp(18));return d;
    }
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private void space(LinearLayout l,int h){l.addView(new Space(this),new LinearLayout.LayoutParams(1,dp(h)));}
    private GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private MaterialButton secondary(String text,Runnable task){MaterialButton b=new MaterialButton(this);b.setText(text);b.setAllCaps(false);b.setTextColor(0xffe7e7e9);b.setBackgroundTintList(ColorStateList.valueOf(0xff303034));b.setMinHeight(dp(48));b.setCornerRadius(dp(18));b.setOnClickListener(v->task.run());return b;}
    private LinearLayout card(int icon,int color,String title,String description,Runnable task){
        LinearLayout box=vertical();box.setPadding(dp(16),dp(15),dp(14),dp(14));box.setBackground(surface());box.setMinimumHeight(dp(123));
        box.setFocusable(true);box.setClickable(true);box.setContentDescription(title+". "+description);box.setOnClickListener(v->task.run());
        Glyph glyph=new Glyph(icon,color);glyph.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);box.addView(glyph,new LinearLayout.LayoutParams(dp(25),dp(25)));space(box,9);
        TextView t=label(title,16,fg,true);box.addView(t);space(box,3);TextView sub=label(description,12,muted,false);sub.setLineSpacing(dp(1),1f);box.addView(sub);return box;
    }
    private void addRow(LinearLayout parent,View left,View right){LinearLayout row=new LinearLayout(this);row.setBaselineAligned(false);LinearLayout.LayoutParams a=new LinearLayout.LayoutParams(0,-1,1);a.rightMargin=dp(6);row.addView(left,a);LinearLayout.LayoutParams b=new LinearLayout.LayoutParams(0,-1,1);b.leftMargin=dp(6);row.addView(right,b);parent.addView(row);space(parent,12);}
    private void resourceRow(LinearLayout body,String[] names,int[] colors,String[] modes){LinearLayout row=new LinearLayout(this);row.setPadding(dp(4),dp(2),dp(4),dp(2));for(int i=0;i<names.length;i++){final String mode=modes[i];LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);tile.setPadding(dp(2),dp(5),dp(2),dp(5));tile.setFocusable(true);tile.setContentDescription(names[i]);Glyph glyph=new Glyph(mode.equals("deep")?9:mode.equals("apk")||mode.equals("photos")?0:4,colors[i]);tile.addView(glyph,new LinearLayout.LayoutParams(dp(24),dp(24)));TextView title=label(names[i],12,muted,false);title.setGravity(Gravity.CENTER);title.setPadding(0,dp(6),0,0);tile.addView(title);tile.setOnClickListener(v->openTool(mode));row.addView(tile,new LinearLayout.LayoutParams(0,dp(82),1));}body.addView(row);}
    private void popular(LinearLayout body,String title,int color,String mode){LinearLayout row=new LinearLayout(this);row.setPadding(dp(15),dp(13),dp(15),dp(13));row.setGravity(Gravity.CENTER_VERTICAL);row.setBackground(rounded(color,14));row.setFocusable(true);row.setContentDescription(title);row.setOnClickListener(v->openTool(mode));row.addView(label(title,13,fg,true),new LinearLayout.LayoutParams(0,-2,1));row.addView(label("›",24,0xffffffff,true));body.addView(row,new LinearLayout.LayoutParams(-1,dp(56)));space(body,8);}
    private void leaveSecurity(){
        if(cleaning){Toast.makeText(this,"Aguarde a limpeza terminar.",Toast.LENGTH_SHORT).show();return;}
        if(scanning){new AlertDialog.Builder(this).setTitle("Sair da verificação?").setMessage("A operação em andamento será interrompida ao trocar de aba.").setNegativeButton("Continuar aqui",null).setPositiveButton("Trocar de aba",(d,w)->finish()).show();return;}
        finish();
    }
    private void showResult(){
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Detalhes da verificação").setMessage(scanStatus.getText()+"\n\nCobertura limitada; ausência de achados não garante segurança. Não há proteção em tempo real.").setPositiveButton("Fechar",null);
        if(!matchedApps.isEmpty())dialog.setNeutralButton("Revisar apps",(d,w)->reviewMatches());dialog.show();
    }
    @Override public void onCreate(Bundle state){
        glass=Appearance.isGlass(this);setTheme(glass?R.style.GlassTheme:R.style.AppTheme);super.onCreate(state);
        bg=0xff000000;card=0xff202022;fg=0xfff4f4f5;muted=0xffa5a5a8;accent=0xff27aaff;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        LinearLayout root=vertical();dashboard=root;root.setBackgroundColor(bg);root.setPadding(dp(12),0,dp(12),0);screenHost=new FrameLayout(this);screenHost.setBackgroundColor(bg);setContentView(screenHost);screenHost.addView(root,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        Glyph settings=new Glyph(6,0xffeeeeef);settings.setPadding(dp(12),dp(12),dp(12),dp(12));settings.setContentDescription("Configurações e tema");settings.setFocusable(true);settings.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        settings.setOnClickListener(v->chooseTheme());
        header.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(header,new LinearLayout.LayoutParams(-1,dp(50)));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body=vertical();body.setPadding(0,0,0,dp(92));scroll.addView(body);
        FrameLayout orb=new FrameLayout(this);ImageView image=new ImageView(this);heroImage=image;image.setImageResource(R.drawable.security_orb);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);image.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,orr,ob)->updateOrbAnimation());image.getViewTreeObserver().addOnScrollChangedListener(this::updateOrbAnimation);orb.addView(image,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout center=vertical();center.setGravity(Gravity.CENTER);heroValue=label("—",54,fg,false);heroValue.setGravity(Gravity.CENTER);center.addView(heroValue);heroCaption=label("Não verificado",14,muted,false);heroCaption.setGravity(Gravity.CENTER);center.addView(heroCaption);MaterialButton optimize=secondary("Otimizar",()->openTool("optimize"));optimize.setTextColor(0xff55aaff);optimize.setBackgroundTintList(ColorStateList.valueOf(0xff122954));optimize.setMinHeight(dp(38));LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(dp(124),dp(38));op.topMargin=dp(8);center.addView(optimize,op);
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER);cp.topMargin=-dp(27);orb.addView(center,cp);body.addView(orb,new LinearLayout.LayoutParams(-1,dp(270)));
        space(body,32);
        LinearLayout status=new LinearLayout(this);status.setGravity(Gravity.CENTER_VERTICAL);status.setPadding(dp(14),0,dp(14),0);status.setBackground(rounded(0xff212123,30));status.setFocusable(true);status.setOnClickListener(v->showResult());status.setContentDescription("Abrir detalhes da verificação");
        Glyph statusIcon=new Glyph(7,0xff9a87ff);status.addView(statusIcon,new LinearLayout.LayoutParams(dp(26),dp(26)));
        statusSummary=label("Nenhuma verificação nesta sessão",14,muted,false);statusSummary.setSingleLine(true);statusSummary.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams summaryLp=new LinearLayout.LayoutParams(0,-2,1);summaryLp.leftMargin=dp(10);status.addView(statusSummary,summaryLp);
        TextView arrow=label("›",28,0xff9b9b9e,false);status.addView(arrow);body.addView(status,new LinearLayout.LayoutParams(-1,dp(48)));space(body,12);
        scanStatus=label("Nenhuma verificação nesta sessão.",14,fg,false);scanStatus.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){String text=s.toString();int end=text.indexOf('\n');statusSummary.setText(end<0?text:text.substring(0,end));}public void afterTextChanged(Editable e){}});
        cancelButton=secondary("Cancelar varredura",()->{cancelScan=true;scanStatus.setText("Cancelando…");});cancelButton.setVisibility(View.GONE);body.addView(cancelButton,new LinearLayout.LayoutParams(-1,dp(52)));
        reviewButton=secondary("Revisar aplicativos encontrados",this::reviewMatches);reviewButton.setVisibility(View.GONE);body.addView(reviewButton,new LinearLayout.LayoutParams(-1,dp(52)));
        LinearLayout clean=card(1,0xffff780b,"Limpeza","Cache deste app",()->openTool("clean"));cacheLabel=label("Calculando…",12,muted,false);clean.addView(cacheLabel);cleanButton=clean;
        scanApps=card(2,0xff30d85c,"Verificar segurança","Procurar indicadores nos aplicativos",this::startAppScan);addRow(body,clean,scanApps);
        LinearLayout battery=card(3,0xff30d85c,"Bateria",batteryDescription(),this::openSystemBattery);batterySummary=(TextView)battery.getChildAt(battery.getChildCount()-1);
        LinearLayout speed=card(8,0xff408dff,"Otimizar velocidade","Consultar memória e ajustes",()->openTool("speed"));addRow(body,battery,speed);
        LinearLayout apps=card(4,0xff98aab8,"Gerenciar apps","Revisar e desinstalar apps",()->openTool("apps"));
        LinearLayout deep=card(9,0xffff780b,"Limpeza profunda",storageDescription(),()->openTool("deep"));storageSummary=(TextView)deep.getChildAt(deep.getChildCount()-1);addRow(body,apps,deep);
        LinearLayout resources=vertical();resources.setPadding(dp(12),dp(16),dp(12),dp(12));resources.setBackground(surface());TextView common=label("Recursos comuns",18,fg,true);resources.addView(common);space(resources,8);
        resourceRow(resources,new String[]{"Limpeza profunda","Excluir APKs","Segundo espaço"},new int[]{0xffff780b,0xffffc22a,0xff448fff},new String[]{"deep","apk","vendor:Segundo espaço"});
        resourceRow(resources,new String[]{"Lista de bloqueio","Bloqueio de apps","Limpar Facebook"},new int[]{0xffffb428,0xff30d85c,0xff448fff},new String[]{"vendor:Lista de bloqueio","vendor:Bloqueio de apps","facebook"});
        resourceRow(resources,new String[]{"Limpar WhatsApp","Game Turbo","Excluir fotos"},new int[]{0xff30d85c,0xff977cff,0xff977cff},new String[]{"whatsapp","vendor:Game Turbo","photos"});body.addView(resources);space(body,16);
        body.addView(label("Recursos populares",18,fg,true));space(body,12);
        popular(body,"Utilize várias contas ao mesmo tempo",0xff504510,"vendor:Dual apps");popular(body,"Jogue como um profissional",0xff2d2456,"vendor:Game Turbo");popular(body,"Para novos usuários",0xff504510,"vendor:Para novos usuários");popular(body,"Monitore a velocidade da conexão de rede",0xff242426,"network");
        scanFiles=card(0,0xff408dff,"Verificar arquivo","Analisar arquivo selecionado",()->pick(PICK_FILE));
        importSignatures=card(4,0xff98aab8,"Assinaturas","Importar lista de hashes",this::explainImport);addRow(body,scanFiles,importSignatures);
        LinearLayout extras=card(5,0xff30d85c,"Mais recursos","WhatsApp, fotos e opções do aparelho",()->openTool("extras"));
        LinearLayout storage=card(5,0xffff780b,"Armazenamento","Abrir ajustes do Android",this::openStorage);addRow(body,extras,storage);
        root.addView(Appearance.wrapWithDock(this,scroll,false,this::leaveSecurity),new LinearLayout.LayoutParams(-1,0,1));
        orb.setAlpha(0f);orb.setScaleX(.97f);orb.setScaleY(.97f);orb.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(250).start();
        worker.execute(()->{File[] stale=getCacheDir().listFiles((dir,name)->name.startsWith("apk-scan-")&&name.endsWith(".tmp"));if(stale!=null)for(File staleFile:stale)staleFile.delete();});refreshCache();if(getIntent().getBooleanExtra("start_scan",false))root.post(this::startAppScan);
    }
    private void showScanScreen(){
        scanScreen=vertical();scanScreen.setPadding(dp(20),dp(4),dp(20),dp(12));scanScreen.setBackgroundColor(bg);screenHost.addView(scanScreen,new FrameLayout.LayoutParams(-1,-1));dashboard.setVisibility(View.GONE);updateOrbAnimation();
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);TextView back=label("‹",36,fg,false);back.setContentDescription("Voltar");back.setFocusable(true);back.setOnClickListener(v->closeScanScreen());toolbar.addView(back,new LinearLayout.LayoutParams(0,dp(48),1));Glyph settings=new Glyph(6,0xffeeeeef);settings.setPadding(dp(10),dp(10),dp(10),dp(10));settings.setContentDescription("Sobre a verificação");settings.setFocusable(true);settings.setOnClickListener(v->aboutScanner());toolbar.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));scanScreen.addView(toolbar);
        TextView title=label("Verificar segurança",23,fg,false);scanScreen.addView(title);space(scanScreen,8);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scanScreen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout contents=vertical();scroll.addView(contents);
        scanOrb=new StatusOrb(this,0xff27d45b,"—","Preparando verificação");contents.addView(scanOrb,new LinearLayout.LayoutParams(-1,dp(245)));space(contents,28);
        scanStage=label("Preparando…",13,muted,false);scanStage.setGravity(Gravity.CENTER);contents.addView(scanStage);space(contents,26);
        scanLine(contents,"Ambiente de pagamentos","Não verificado");scanLine(contents,"Privacidade e segurança","Não verificado");
        LinearLayout virusLine=new LinearLayout(this);virusLine.setGravity(Gravity.CENTER_VERTICAL);virusLine.setPadding(0,dp(14),0,dp(14));virusLine.addView(label("Vírus",15,fg,true),new LinearLayout.LayoutParams(0,-2,1));scanIndicator=label("Em andamento",12,muted,false);virusLine.addView(scanIndicator);contents.addView(virusLine);space(contents,12);
        scanDetail=label("Cobertura limitada; não há proteção em tempo real.",13,muted,false);contents.addView(scanDetail);space(contents,12);
        scanReview=secondary("Revisar aplicativos encontrados",this::reviewMatches);scanReview.setVisibility(View.GONE);contents.addView(scanReview,new LinearLayout.LayoutParams(-1,dp(52)));
        scanStop=secondary("Parar",()->{if(scanning){cancelScan=true;scanStop.setEnabled(false);scanStage.setText("Cancelando…");}else closeScanScreen();});scanScreen.addView(scanStop,new LinearLayout.LayoutParams(-1,dp(52)));startScanAnimation();
    }
    private void scanLine(LinearLayout contents,String title,String detail){LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(14),0,dp(14));line.addView(label(title,15,fg,true),new LinearLayout.LayoutParams(0,-2,1));line.addView(label(detail,12,muted,false));contents.addView(line);}
    private void startScanAnimation(){if(scanOrb==null||!activityResumed||!ValueAnimator.areAnimatorsEnabled())return;if(scanAnimator!=null)scanAnimator.cancel();scanAnimator=ValueAnimator.ofFloat(0f,360f);scanAnimator.setDuration(2400);scanAnimator.setRepeatCount(ValueAnimator.INFINITE);scanAnimator.setInterpolator(new android.view.animation.LinearInterpolator());scanAnimator.addUpdateListener(a->{if(scanOrb!=null)scanOrb.setPhase((float)a.getAnimatedValue());});scanAnimator.start();}
    private void stopScanAnimation(){if(scanAnimator!=null){scanAnimator.cancel();scanAnimator=null;}}
    private void scanProgress(int done,int total,String name){if(scanScreen==null||!scanning)return;scanOrb.value.setText(total>0?(done*100/total)+"%":"—");scanOrb.caption.setText("Verificando… "+name);scanStage.setText("Apps processados: "+done+" / "+total);}
    private void resultCard(LinearLayout parent,String symbol,int color,String title,String description,String action,Runnable run){LinearLayout row=vertical();row.setBackground(surface());row.setPadding(dp(16),dp(15),dp(16),dp(15));LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);TextView icon=label(symbol,24,color,true);icon.setGravity(Gravity.CENTER);top.addView(icon,new LinearLayout.LayoutParams(dp(34),dp(42)));LinearLayout labels=vertical();labels.setPadding(dp(10),0,0,0);labels.addView(label(title,16,fg,true));labels.addView(label(description,13,muted,false));top.addView(labels,new LinearLayout.LayoutParams(0,-2,1));row.addView(top);MaterialButton button=secondary(action,run);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(8);row.addView(button,lp);parent.addView(row);space(parent,10);}
    private void finishScanScreen(String report,int processed,int total,boolean interrupted){if(scanScreen==null)return;stopScanAnimation();scanScreen.removeAllViews();
        LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);TextView back=label("‹",36,fg,false);back.setContentDescription("Voltar");back.setFocusable(true);back.setOnClickListener(v->closeScanScreen());toolbar.addView(back,new LinearLayout.LayoutParams(0,dp(48),1));Glyph settings=new Glyph(6,0xffeeeeef);settings.setPadding(dp(10),dp(10),dp(10),dp(10));settings.setContentDescription("Sobre a verificação");settings.setFocusable(true);settings.setOnClickListener(v->aboutScanner());toolbar.addView(settings,new LinearLayout.LayoutParams(dp(48),dp(48)));scanScreen.addView(toolbar);
        TextView title=label("Verificar segurança",20,fg,true);title.setGravity(Gravity.CENTER);scanScreen.addView(title);
        ScrollView scroll=new ScrollView(this);scanScreen.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));LinearLayout results=vertical();scroll.addView(results);space(results,15);
        StatusOrb resultOrb=new StatusOrb(this,0xff95bfff,"◆","Análise local");resultOrb.value.setTextColor(0xff438cff);results.addView(resultOrb,new LinearLayout.LayoutParams(-1,dp(190)));TextView outcome=label(interrupted||processed<total?"Verificação parcial":"Verificação concluída",17,0xff40aaff,true);outcome.setGravity(Gravity.CENTER);results.addView(outcome);space(results,10);
        TextView caution=label("Cobertura limitada. O resultado não garante que o aparelho esteja seguro.",13,muted,false);caution.setGravity(Gravity.CENTER);results.addView(caution);space(results,20);
        resultCard(results,"ⓘ",0xff50a6ff,"Resultado da análise","Veja os achados, erros e arquivos não lidos.","Ver detalhes",this::showResult);
        if(!matchedApps.isEmpty())resultCard(results,"!",0xffffad4c,"Aplicativos para revisão","Confira os achados antes de tomar qualquer decisão.","Revisar apps",this::reviewMatches);
        resultCard(results,"▤",0xffff8a28,"Limpeza","Revisar o cache deste aplicativo.","Abrir limpeza",()->openTool("clean"));
        resultCard(results,"▦",0xffff545c,"Desinstalar","Gerencie aplicativos nas configurações do Android.","Continuar",()->openTool("apps"));
        scanStop=secondary("Voltar",this::closeScanScreen);scanScreen.addView(scanStop,new LinearLayout.LayoutParams(-1,dp(52)));
    }
    private void closeScanScreen(){if(scanScreen==null)return;if(scanning){new AlertDialog.Builder(this).setTitle("Parar verificação?").setMessage("A análise será interrompida e o resultado será parcial.").setNegativeButton("Continuar",null).setPositiveButton("Parar",(d,w)->{cancelScan=true;scanStop.setEnabled(false);scanStage.setText("Cancelando…");}).show();return;}stopScanAnimation();screenHost.removeView(scanScreen);scanScreen=null;scanOrb=null;dashboard.setVisibility(View.VISIBLE);updateOrbAnimation();}
    @Override public void onBackPressed(){if(scanScreen!=null){closeScanScreen();return;}super.onBackPressed();}
    private String batteryDescription(){Intent b=registerReceiver(null,new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));if(b==null)return "Ver estado da bateria";int level=b.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(android.os.BatteryManager.EXTRA_SCALE,-1);return level>=0&&scale>0?Math.round(level*100f/scale)+"% de bateria":"Ver estado da bateria";}
    private String storageDescription(){try{android.os.StatFs fs=new android.os.StatFs(android.os.Environment.getDataDirectory().getPath());long total=fs.getTotalBytes();return total>0?Formatter.formatFileSize(this,Math.max(0,total-fs.getFreeBytes()))+" / "+Formatter.formatFileSize(this,total)+" em uso":"Revisar arquivos e apps";}catch(Exception e){return "Revisar arquivos e apps";}}
    private void openSystemBattery(){
        if(scanning||cleaning){Toast.makeText(this,"Aguarde a operação terminar.",Toast.LENGTH_SHORT).show();return;}
        try { startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); }
        catch(android.content.ActivityNotFoundException | SecurityException e){
            new AlertDialog.Builder(this).setTitle("Tela de bateria indisponível")
                .setMessage("Não foi possível abrir diretamente a tela de bateria. Abra Configurações e toque em Bateria.")
                .setNegativeButton("Cancelar",null)
                .setPositiveButton("Abrir configurações",(d,w)->{
                    try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                    catch(android.content.ActivityNotFoundException | SecurityException failure){
                        alert("Configurações indisponíveis","Abra as configurações de bateria manualmente no aparelho.");
                    }
                }).show();
        }
    }
    private void openTool(String mode){
        if(scanning||cleaning){Toast.makeText(this,"Aguarde a operação terminar.",Toast.LENGTH_SHORT).show();return;}
        startActivity(new Intent(this,ToolsActivity.class).putExtra("mode",mode));
    }
    private void chooseTheme(){String[] items={"Material 4 (inspirado)","Liquid Glass"};new AlertDialog.Builder(this).setTitle("Configurações do app — tema").setSingleChoiceItems(items,glass?1:0,(d,which)->{if(cleaning||scanning){Toast.makeText(this,"Aguarde a operação terminar.",Toast.LENGTH_SHORT).show();return;}d.dismiss();boolean next=which==1;if(next!=glass){getSharedPreferences("appearance",MODE_PRIVATE).edit().putBoolean("glass",next).apply();recreate();}}).setNeutralButton("Sobre o motor e as fontes",(d,w)->aboutScanner()).setNegativeButton("Cancelar",null).show();}
    private void aboutScanner(){
        new AlertDialog.Builder(this).setTitle("Fontes e limitações")
            .setMessage("Este motor local usa um subconjunto modificado de 835 hashes históricos MH-100K, de Bragança, Rocha, Barcellos, Souto, Kreutz e Feitosa (2023), licença CC BY 4.0; três hashes e uma regra de indicadores publicados pela Unit 42; e o teste inofensivo EICAR. Dados de 2010–2022 não cobrem ameaças recentes. Indicadores podem ser falsos positivos. Não é proteção em tempo real nem uma garantia de segurança.")
            .setNeutralButton("Fonte MH-100K",(d,w)->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/Malware-Hunter/MH-100K-dataset")));}catch(Exception e){alert("Não foi possível abrir", "Abra github.com/Malware-Hunter/MH-100K-dataset no navegador.");}})
            .setPositiveButton("Entendi",null).show();
    }
    private void explainImport(){
        if(scanning||cleaning)return;
        new AlertDialog.Builder(this).setTitle("Importar assinaturas")
            .setMessage("Selecione um arquivo .txt em UTF-8 com um hash SHA-256 por linha e, opcionalmente, uma descrição após um espaço. A lista substitui a importada anteriormente, mas preserva as assinaturas internas. Limite: 10.000 hashes ou 1 MiB. Use apenas fontes confiáveis; listas incorretas podem gerar alertas falsos.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Selecionar arquivo",(d,w)->pick(PICK_SIGNATURES)).show();
    }
    private void pick(int request){
        if(scanning||cleaning)return;
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(request==PICK_SIGNATURES?"text/*":"*/*");
        try{startActivityForResult(i,request);}catch(Exception e){alert("Seletor indisponível",e.getMessage());}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(request==PICK_FILE)startFileScan(uri);else if(request==PICK_SIGNATURES)importList(uri);
    }
    private void alert(String title,String detail){if(!isFinishing()&&!isDestroyed())new AlertDialog.Builder(this).setTitle(title).setMessage(detail).setPositiveButton("OK",null).show();}
    private Map<String,String> signatures() throws IOException {
        Map<String,String> result=new LinkedHashMap<>();File f=new File(getFilesDir(),"sha256-signatures.txt");
        if(f.exists()||new File(f.getPath()+".bak").exists())try(InputStream in=new AtomicFile(f).openRead()){result.putAll(ScanEngine.parseSignatures(new String(ScanEngine.readLimited(in,ScanEngine.MAX_SIGNATURE_BYTES),StandardCharsets.UTF_8)));}
        try(InputStream in=getAssets().open("signatures/mh100k-sha256.txt")){
            Map<String,String> historical=ScanEngine.parseSignatures(new String(ScanEngine.readLimited(in,ScanEngine.MAX_SIGNATURE_BYTES),StandardCharsets.UTF_8));
            for(String hash:historical.keySet())result.putIfAbsent(hash,"Indicador histórico MH-100K (requer revisão)");
        }
        // Built-in definitions always win, especially the harmless EICAR test label.
        result.putAll(ScanEngine.builtIn());return result;
    }
    private void importList(Uri uri){
        if(scanning||cleaning)return;setScanning(true);cancelButton.setVisibility(View.GONE);scanStatus.setText("Importando lista local…");
        worker.execute(()->{String message;try(InputStream in=getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Não foi possível ler a lista");byte[] bytes=ScanEngine.readLimited(in,ScanEngine.MAX_SIGNATURE_BYTES);
            Map<String,String> imported=ScanEngine.parseSignatures(new String(bytes,StandardCharsets.UTF_8));
            AtomicFile destination=new AtomicFile(new File(getFilesDir(),"sha256-signatures.txt"));FileOutputStream out=destination.startWrite();
            try{out.write(bytes);destination.finishWrite(out);}catch(IOException e){destination.failWrite(out);throw e;}
            message="Lista substituída: "+imported.size()+" assinatura(s) importada(s). Nenhum arquivo foi verificado.";
        }catch(Exception e){message="Importação falhou; a lista anterior foi mantida: "+e.getMessage();}
        final String text=message;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){setScanning(false);scanStatus.setText(text);}});});
    }
    static boolean shouldAnimateOrb(boolean scanning,boolean actualScan,boolean resumed,boolean motionEnabled,boolean visible){return resumed&&motionEnabled&&visible;}
    private void updateOrbAnimation(){
        if(heroImage==null)return;
        boolean visible=heroImage.isShown()&&heroImage.getGlobalVisibleRect(new Rect());
        boolean play=shouldAnimateOrb(scanning,visualScan,activityResumed,ValueAnimator.areAnimatorsEnabled(),visible);
        Drawable current=heroImage.getDrawable();
        if(play){
            if(!(current instanceof AnimatedImageDrawable)){
                try{current=ImageDecoder.decodeDrawable(ImageDecoder.createSource(getResources(),R.raw.security_orb_scan));if(current instanceof AnimatedImageDrawable)heroImage.setImageDrawable(current);}
                catch(Exception ignored){return;}
            }
            if(current instanceof AnimatedImageDrawable){AnimatedImageDrawable a=(AnimatedImageDrawable)current;a.setRepeatCount(AnimatedImageDrawable.REPEAT_INFINITE);if(!a.isRunning())a.start();}
        }else if(current instanceof AnimatedImageDrawable){
            ((AnimatedImageDrawable)current).stop();if(!ValueAnimator.areAnimatorsEnabled())heroImage.setImageResource(R.drawable.security_orb);
        }
    }
    @Override protected void onResume(){super.onResume();activityResumed=true;updateOrbAnimation();if(scanScreen!=null&&scanning)startScanAnimation();if(cacheLabel!=null)refreshCache();if(batterySummary!=null)batterySummary.setText(batteryDescription());if(storageSummary!=null)storageSummary.setText(storageDescription());}
    @Override protected void onPause(){activityResumed=false;updateOrbAnimation();stopScanAnimation();super.onPause();}
    private void setScanning(boolean active){scanning=active;if(!active)visualScan=false;cancelScan=false;View[] controls={scanApps,scanFiles,importSignatures,cleanButton};for(View v:controls){v.setEnabled(!active);v.setAlpha(active?.45f:1f);}cancelButton.setVisibility(active?View.VISIBLE:View.GONE);updateOrbAnimation();}
    private String displayName(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()){String n=c.getString(0);if(n!=null&&!n.isEmpty())return n;}}catch(Exception ignored){}return "Arquivo selecionado";}
    private File snapshot(Uri uri) throws IOException {
        File tmp=File.createTempFile("apk-scan-",".tmp",getCacheDir());boolean ok=false;
        try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
            if(in==null)throw new IOException("Arquivo indisponível");byte[] buffer=new byte[65536];long bytes=0;int n;
            while((n=in.read(buffer))!=-1){if(cancelScan||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Varredura cancelada");bytes+=n;if(bytes>ScanEngine.MAX_FILE)throw new IOException("Arquivo maior que 256 MiB");out.write(buffer,0,n);}ok=true;return tmp;
        }finally{if(!ok)tmp.delete();}
    }
    private void startFileScan(Uri uri){
        if(scanning||cleaning)return;matchedApps.clear();reviewButton.setVisibility(View.GONE);String name=displayName(uri);visualScan=true;setScanning(true);heroValue.setText("—");heroCaption.setText("Analisando arquivo…");scanStatus.setText("Verificando "+name+"…");
        worker.execute(()->{String text;File tmp=null;boolean completed=false;try{
            tmp=snapshot(uri);ScanEngine.Analysis a=ScanEngine.inspect(tmp,signatures(),()->cancelScan);
            boolean apkUnrecognized=name.toLowerCase(Locale.ROOT).endsWith(".apk")&&!a.archive;
            String verdict=a.file.match==null?"Sem correspondência de hash — isso NÃO significa que o arquivo seja seguro.":"CORRESPONDÊNCIA EXATA: "+a.file.match+".";
            StringBuilder report=new StringBuilder(name).append("\n").append(verdict);
            for(String item:a.indicators)report.append("\nIndicador: ").append(item);
            if(a.archive)report.append("\nEntradas analisadas: ").append(a.inspected);
            if(a.partial||apkUnrecognized)report.append("\nAnálise do conteúdo incompleta ou APK inválido; não foi possível verificar todas as entradas.");
            report.append("\nSHA-256: ").append(a.file.sha256).append("\nEntropia: ").append(String.format(Locale.ROOT,"%.2f",a.file.entropy)).append(" bits/byte (informativa, não é diagnóstico). Nenhuma ação automática foi executada.");text=report.toString();completed=true;
        }catch(Exception e){text="Não foi possível concluir a verificação de "+name+": "+e.getMessage();}finally{if(tmp!=null)tmp.delete();}
        final String report=text;final boolean success=completed;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){setScanning(false);scanStatus.setText(report);heroValue.setText(success?"1":"—");heroCaption.setText(success?"Arquivo processado":"Não concluída");}});});
    }
    private void startAppScan(){
        if(scanning||cleaning)return;matchedApps.clear();reviewButton.setVisibility(View.GONE);visualScan=true;setScanning(true);heroValue.setText("0");heroCaption.setText("APKs lidos");scanStatus.setText("Preparando verificação de APKs instalados…");showScanScreen();
        worker.execute(()->{int checked=0,failures=0,partial=0,hits=0;StringBuilder details=new StringBuilder();boolean stopped=false;int processed=0,totalApps=0;LinkedHashMap<String,String> matches=new LinkedHashMap<>();
            try{Map<String,String> sigs=signatures();List<ApplicationInfo> applications=getPackageManager().getInstalledApplications(0);totalApps=applications.size();
                for(ApplicationInfo app:applications){if(cancelScan||Thread.currentThread().isInterrupted()){stopped=true;break;}
                    String label=app.loadLabel(getPackageManager()).toString();List<String> paths=new ArrayList<>();
                    if(app.publicSourceDir!=null)paths.add(app.publicSourceDir);if(app.splitPublicSourceDirs!=null)Collections.addAll(paths,app.splitPublicSourceDirs);
                    if(paths.isEmpty()){failures++;if(failures<=10)details.append("\nIndisponível: ").append(label);processed++;final int done=processed,total=totalApps;if(done%5==0||done==total)runOnUiThread(()->scanProgress(done,total,label));continue;}
                    for(String path:paths){if(cancelScan||Thread.currentThread().isInterrupted()){stopped=true;break;}try{
                        File apk=new File(path);long beforeLength=apk.length(),beforeTime=apk.lastModified();
                        ScanEngine.Analysis a=ScanEngine.inspect(apk,sigs,()->cancelScan);
                        if(beforeLength!=apk.length()||beforeTime!=apk.lastModified())throw new IOException("APK foi alterado durante a varredura");
                        checked++;if(a.partial||!a.archive)partial++;
                        if(a.file.match!=null||!a.indicators.isEmpty()){
                            hits++;if(matches.size()<20)matches.put(app.packageName,label);
                            if(hits<=20){details.append("\nRevisar: ").append(label).append(" (").append(app.packageName).append(")");
                                if(a.file.match!=null)details.append("\nCorrespondência exata: ").append(a.file.match);
                                for(String item:a.indicators)details.append("\nIndicador: ").append(item);
                                details.append("\nSHA-256: ").append(a.file.sha256);
                            }
                        }
                    }catch(InterruptedIOException e){stopped=true;break;}catch(Exception e){failures++;if(failures<=10)details.append("\nNão lido: ").append(label).append(" (").append(app.packageName).append(")");}}
                    if(!stopped)processed++;final int n=checked,done=processed,total=totalApps;if(done%5==0||done==total)runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){scanStatus.setText("Verificando APKs… "+n+" arquivo(s) lido(s)");heroValue.setText(String.valueOf(n));scanProgress(done,total,label);}});
                }
            }catch(Exception e){failures++;details.append("\nFalha: ").append(e.getMessage());}
            String result=(stopped?"Varredura cancelada — resultado parcial.":"Varredura encerrada.")+"\nAPKs lidos: "+checked+" • Achados para revisão: "+hits+" • Análises parciais: "+partial+" • Não lidos: "+failures+details+
                (hits>20||failures>10?"\nLista de detalhes limitada.":"")+"\nCobertura limitada; ausência de achados NÃO significa que o aparelho esteja seguro. Nenhuma ação automática foi executada.";
            final int totalChecked=checked,processedApps=processed,appCount=totalApps;final boolean interrupted=stopped,partialResult=stopped||failures>0||partial>0||processed<totalApps;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){setScanning(false);scanStatus.setText(result);heroValue.setText(String.valueOf(totalChecked));heroCaption.setText(interrupted?"Análise interrompida":"APKs lidos");matchedApps.clear();matchedApps.putAll(matches);reviewButton.setVisibility(matchedApps.isEmpty()?View.GONE:View.VISIBLE);finishScanScreen(result,processedApps,appCount,partialResult);}});
        });
    }
    private void reviewMatches(){
        if(matchedApps.isEmpty()||scanning)return;String[] packages=matchedApps.keySet().toArray(new String[0]);String[] labels=new String[packages.length];
        for(int i=0;i<packages.length;i++)labels[i]=matchedApps.get(packages[i])+" ("+packages[i]+")";
        new AlertDialog.Builder(this).setTitle("Revisar correspondências").setMessage("Abra os detalhes do Android para revisar o aplicativo. Nenhuma remoção será feita automaticamente.")
            .setItems(labels,(dialog,which)->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+packages[which])));}catch(Exception e){alert("Configurações indisponíveis","Não foi possível abrir os detalhes do aplicativo.");}}).setNegativeButton("Cancelar",null).show();
    }
    private void openStorage(){try{startActivity(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS));}catch(Exception e){new AlertDialog.Builder(this).setMessage("As configurações de armazenamento não estão disponíveis neste aparelho.").setPositiveButton("OK",null).show();}}
    private void refreshCache(){worker.execute(()->{long size=countOrDelete(getCacheDir(),false,true);runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())cacheLabel.setText(Formatter.formatFileSize(this,size)+" de cache");});});}
    private void confirmClean(){if(cleaning||scanning)return;new AlertDialog.Builder(this).setTitle("Limpar cache deste app?").setMessage("Serão removidos arquivos temporários do Battery Mode Checker, exceto os arquivos de atualização. Arquivos pessoais e caches de outros apps não serão apagados.").setNegativeButton("Cancelar",null).setPositiveButton("Limpar",(d,w)->clean()).show();}
    private void clean(){cleaning=true;cleanButton.setEnabled(false);cacheLabel.setText("Limpando…");worker.execute(()->{long removed=countOrDelete(getCacheDir(),true,true);runOnUiThread(()->{if(isFinishing()||isDestroyed())return;cleaning=false;cleanButton.setEnabled(true);Toast.makeText(this,"Removidos: "+Formatter.formatFileSize(this,removed),Toast.LENGTH_LONG).show();refreshCache();});});}
    // Never traverse symlinks, and never touch the update directory or its in-progress downloads.
    static long countOrDelete(File file,boolean delete,boolean root){
        try{if(Files.isSymbolicLink(file.toPath()))return 0;if(root||file.isDirectory()){long n=0;File[] children=file.listFiles();if(children==null)return 0;for(File child:children){if(root&&child.getName().equals("updates"))continue;n+=countOrDelete(child,delete,false);}if(delete&&!root)file.delete();return n;}if(!file.isFile())return 0;long size=file.length();return !delete||file.delete()?size:0;}catch(SecurityException e){return 0;}
    }
    @Override protected void onDestroy(){cancelScan=true;stopScanAnimation();worker.shutdownNow();super.onDestroy();}
    private final class Glyph extends View {
        private final int kind,color;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(int kind,int color){super(SecurityActivity.this);this.kind=kind;this.color=color;}
        @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();c.translate(getPaddingLeft(),getPaddingTop());c.scale((getWidth()-getPaddingLeft()-getPaddingRight())/24f,(getHeight()-getPaddingTop()-getPaddingBottom())/24f);p.setColor(color);p.setStrokeWidth(1.8f);p.setStyle(Paint.Style.STROKE);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            if(kind==0){Path f=new Path();f.moveTo(5,3);f.lineTo(14,3);f.lineTo(19,8);f.lineTo(19,21);f.lineTo(5,21);f.close();c.drawPath(f,p);c.drawLine(14,3,14,8,p);c.drawLine(14,8,19,8,p);c.drawLine(8,12,16,12,p);c.drawLine(8,16,15,16,p);}
            else if(kind==1){c.drawLine(5,7,19,7,p);c.drawLine(9,4,15,4,p);c.drawRoundRect(7,8,17,21,2,2,p);c.drawLine(10,11,10,18,p);c.drawLine(14,11,14,18,p);}
            else if(kind==2){p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,10,p);p.setColor(0xff202022);p.setStyle(Paint.Style.STROKE);c.drawLine(7,12,10,15,p);c.drawLine(10,15,17,8,p);}
            else if(kind==3){c.drawRoundRect(6,5,18,21,2,2,p);c.drawLine(10,2,14,2,p);p.setStyle(Paint.Style.FILL);Path bolt=new Path();bolt.moveTo(13,8);bolt.lineTo(9,14);bolt.lineTo(12,14);bolt.lineTo(11,18);bolt.lineTo(16,12);bolt.lineTo(13,12);bolt.close();c.drawPath(bolt,p);}
            else if(kind==4){p.setStyle(Paint.Style.FILL);for(int x=3;x<=15;x+=9)for(int y=3;y<=15;y+=9)c.drawRoundRect(x,y,x+6,y+6,1.5f,1.5f,p);}
            else if(kind==5){c.drawRoundRect(4,8,20,20,2,2,p);c.drawLine(8,8,8,5,p);c.drawLine(16,8,16,5,p);c.drawLine(4,12,20,12,p);}
            else if(kind==8){p.setStyle(Paint.Style.FILL);Path rocket=new Path();rocket.moveTo(12,2);rocket.cubicTo(17,4,19,8,19,14);rocket.lineTo(22,18);rocket.lineTo(17,18);rocket.lineTo(15,20);rocket.lineTo(9,20);rocket.lineTo(7,18);rocket.lineTo(2,18);rocket.lineTo(5,14);rocket.cubicTo(5,8,7,4,12,2);rocket.close();c.drawPath(rocket,p);p.setColor(0xff202022);c.drawCircle(12,10,2.5f,p);}
            else if(kind==9){p.setStrokeWidth(2.2f);c.drawLine(12,3,12,10,p);c.drawLine(9,3,15,3,p);p.setStyle(Paint.Style.FILL);Path broom=new Path();broom.moveTo(7,10);broom.lineTo(17,10);broom.lineTo(20,21);broom.lineTo(4,21);broom.close();c.drawPath(broom,p);}
            else if(kind==6){Path gear=new Path();for(int i=0;i<6;i++){double a=Math.PI/3*i-Math.PI/2;float x=12+(float)Math.cos(a)*10,y=12+(float)Math.sin(a)*10;if(i==0)gear.moveTo(x,y);else gear.lineTo(x,y);}gear.close();c.drawPath(gear,p);c.drawCircle(12,12,4,p);}
            else {p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,11,p);p.setColor(0xffffffff);p.setTextSize(15);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);c.drawText("i",12,17,p);}
            c.restore();
        }
    }
}
