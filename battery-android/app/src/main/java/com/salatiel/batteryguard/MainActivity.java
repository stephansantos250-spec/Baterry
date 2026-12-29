package com.salatiel.batteryguard;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.provider.Telephony;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import rikka.shizuku.Shizuku;

public final class MainActivity extends androidx.appcompat.app.AppCompatActivity {
private int BG=0xff09131d, CARD=0xff142632, TEXT=0xffedf7f8,
MUTED=0xffb6ccd1, ACCENT=0xff72dfc4, WARNING=0xffffb4ab, LINE=0xff294550;
private boolean glass;
private final Handler themeHandler=new Handler(Looper.getMainLooper());
private final Runnable syncTheme=new Runnable(){public void run(){if(glass==Appearance.isGlass(MainActivity.this))return;if(!busy&&!downloadingUpdate)recreate();else themeHandler.postDelayed(this,500);}};
private final ExecutorService worker=Executors.newSingleThreadExecutor();
private final ArrayList<App> apps=new ArrayList<>(), shown=new ArrayList<>();
// Small bounded cache: avoid repeatedly loading package icons while scrolling.
private final android.util.LruCache<String,android.graphics.drawable.Drawable.ConstantState> iconCache=new android.util.LruCache<>(64);
// Selection survives filtering; confirmation always lists the complete selection.
private final Set<String> selectedPackages=new LinkedHashSet<>();
private int batchProfile=-1;
private boolean batchRunning=false;
private LinearLayout batchPanel;
private TextView batchCount;
private RadioGroup batchChoices;
private Button batchApply;
private final String[] filters={"Todos", "Sem restrições", "Otimizado", "Restrito", "Alterados"};
private static final int[] MODE_COLORS={0xff31ed96,0xff59d2ff,0xffff9b91};
private static final int[] MODE_TINTS={0xff093b2b,0xff093b50,0xff4c2b2c};
private SharedPreferences prefs;
private volatile IBatteryService remote;
private volatile int generation=0;
private volatile boolean busy=false;
private boolean binding=false;
private int filter=0, userId, appKind=AppPolicy.INSTALLED;
private volatile boolean scanning=false;
private final List<Button> typeButtons=new ArrayList<>();
private String query="";
private TextView connectionTitle, connectionBody, counts, progress, empty;
private LinearLayout connectionCard;
private IconView connectionIcon;
private TextView metricExtra, batteryOverview;
private final TextView[] metricValues=new TextView[3],metricPercent=new TextView[3];
private DistributionBar distributionBar;
private AppAdapter adapter;
private final List<LinearLayout> filterButtons=new ArrayList<>();
private final List<TextView> filterLabels=new ArrayList<>(),filterCounts=new ArrayList<>();
private Shizuku.UserServiceArgs serviceArgs;
private final ExecutorService updateWorker=Executors.newSingleThreadExecutor();
private SharedPreferences updatePrefs;
private UpdateInfo availableUpdate;
private java.io.File readyUpdate;
private boolean checkingUpdates=false,downloadingUpdate=false,pendingInstallPermission=false;
private LinearLayout updateCard;
private TextView updateTitle,updateDetail;
private Button updateAction;
private View updateGap;

private static final class App {
final String pkg,label,searchIndex; final ApplicationInfo info;
String cachedMode; BatteryState cachedState;
final boolean system;
String mode="unknown",protectionReason;
boolean hardProtected,sharedUid;
App(ApplicationInfo i, PackageManager pm) {
    info=i;pkg=i.packageName;label=i.loadLabel(pm).toString();searchIndex=(label+" "+pkg).toLowerCase(Locale.ROOT);system=AppPolicy.system(i.flags);
    protectionReason=AppPolicy.reason(pkg,i.uid,1,i.enabled,false);hardProtected=AppPolicy.hardReason(pkg,i.uid,1)!=null;
}
}

private final ServiceConnection serviceConnection=new ServiceConnection() {
@Override public void onServiceConnected(ComponentName n, IBinder binder) {
    binding=false;
    remote=IBatteryService.Stub.asInterface(binder);
    updateConnection(); scan();
}
@Override public void onServiceDisconnected(ComponentName n) { disconnected(); }
};
private final Shizuku.OnBinderReceivedListener received=() -> runOnUiThread(() -> { updateConnection(); autoConnect(); });
private final Shizuku.OnBinderDeadListener dead=() -> runOnUiThread(this::disconnected);
private final Shizuku.OnRequestPermissionResultListener permission=(request,result) -> runOnUiThread(() -> {
if(result==PackageManager.PERMISSION_GRANTED) bind();
else message("Permissão não concedida", "Nenhuma configuração foi alterada. Autorize o Battery Mode Checker no Shizuku para continuar.");
});

@Override public void onCreate(Bundle state) {
glass=Appearance.isGlass(this);
setTheme(glass?R.style.GlassTheme:R.style.AppTheme);
super.onCreate(state);
if(glass){BG=0xff0b1020;CARD=0xff202e48;TEXT=0xffecf3ff;MUTED=0xffb9c8df;ACCENT=0xff9bceff;LINE=0xff344663;}
userId=android.os.Process.myUid()/100000;
prefs=getSharedPreferences("previous_modes",MODE_PRIVATE);
appKind=prefs.getInt("app_kind",AppPolicy.INSTALLED);if(appKind<0||appKind>2)appKind=0;
serviceArgs=new Shizuku.UserServiceArgs(new ComponentName(this,BatteryService.class))
    .daemon(true).processNameSuffix("battery_ops").tag("battery_guard_v1").version(5).debuggable(BuildConfig.DEBUG);
if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
buildUi();
Shizuku.addBinderReceivedListenerSticky(received);
Shizuku.addBinderDeadListener(dead);
Shizuku.addRequestPermissionResultListener(permission);
updateConnection();
loadApps();
// Atualizações automáticas desativadas nesta prévia independente.
}

private int dp(float value) { return (int)(value*getResources().getDisplayMetrics().density+.5f); }
private GradientDrawable shape(int color,int radius) {
GradientDrawable d;
if(glass && color==CARD){d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff334562,0xff1b2941});d.setStroke(dp(1),0xff7186a5);}
else {d=new GradientDrawable(); d.setColor(color);}
d.setCornerRadius(dp(radius)); return d;
}
private TextView text(String value,int size,int color,boolean bold) {
TextView t=new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
if(bold)t.setTypeface(null,Typeface.BOLD); return t;
}
private LinearLayout vertical() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
private void gap(LinearLayout l,int h) { Space s=new Space(this); l.addView(s,new LinearLayout.LayoutParams(1,dp(h))); }
private Button button(String label,boolean accent) {
Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(14); b.setMinHeight(dp(48)); b.setMinimumHeight(dp(48));
b.setPadding(dp(14),dp(8),dp(14),dp(8)); b.setTextColor(accent?BG:TEXT); b.setBackground(shape(accent?ACCENT:LINE,10)); return b;
}
private IconView icon(int kind,int color,int size) {
IconView view=new IconView(kind,color);view.setLayoutParams(new LinearLayout.LayoutParams(dp(size),dp(size)));return view;
}
private void buildUi() {
LinearLayout root=vertical(); root.setBackgroundColor(BG); root.setPadding(dp(14),0,dp(14),0);
if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,insets)-> {
    android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.ime());
    v.setPadding(dp(14)+bars.left,bars.top,dp(14)+bars.right,bars.bottom);return insets;
});
setContentView(root);
LinearLayout toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);
IconView brand=icon(0,0xffa0e4ee,32);brand.setPadding(dp(7),dp(7),dp(7),dp(7));brand.setBackground(shape(0xff25636e,32));toolbar.addView(brand);
TextView title=text("Aplicativos",19,TEXT,true);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.END);
LinearLayout.LayoutParams titleLp=new LinearLayout.LayoutParams(0,-2,1);titleLp.leftMargin=dp(10);toolbar.addView(title,titleLp);
IconView menu=icon(3,MUTED,48);menu.setPadding(dp(14),dp(14),dp(14),dp(14));menu.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);menu.setContentDescription("Mais opções");menu.setFocusable(true);menu.setOnClickListener(v->{
    PopupMenu popup=new PopupMenu(this,menu);popup.getMenu().add(0,1,0,remote==null?"Conectar Shizuku":"Atualizar verificação");
    popup.getMenu().add(0,2,2,"Ver apps alterados");popup.getMenu().add(0,3,3,"Ajuda e limitações");
    popup.setOnMenuItemClickListener(item->{if(item.getItemId()==1)authorize();else if(item.getItemId()==4)checkUpdates(true);else if(item.getItemId()==2){filter=4;refresh();}else help();return true;});popup.show();
});toolbar.addView(menu);root.addView(toolbar,new LinearLayout.LayoutParams(-1,dp(58)));

ListView list=new ListView(this);list.setDivider(null);list.setVerticalScrollBarEnabled(false);list.setClipToPadding(false);list.setPadding(0,0,0,dp(90));list.setItemsCanFocus(true);list.setSelector(android.R.color.transparent);
LinearLayout summary=vertical();gap(summary,8);
updateCard=vertical();updateCard.setPadding(dp(16),dp(14),dp(16),dp(14));updateCard.setBackground(shape(0xff123644,22));
updateTitle=text("Atualização disponível",16,0xff7bdaff,true);updateCard.addView(updateTitle);
updateDetail=text("",14,TEXT,false);updateDetail.setPadding(0,dp(6),0,dp(10));updateCard.addView(updateDetail);
updateAction=button("Atualizar",true);updateAction.setOnClickListener(v->downloadUpdate());updateCard.addView(updateAction,new LinearLayout.LayoutParams(-1,dp(48)));
updateCard.setVisibility(View.GONE);summary.addView(updateCard);updateGap=new Space(this);updateGap.setVisibility(View.GONE);summary.addView(updateGap,new LinearLayout.LayoutParams(1,dp(12)));
connectionCard=new LinearLayout(this);connectionCard.setGravity(Gravity.CENTER_VERTICAL);connectionCard.setPadding(dp(16),dp(16),dp(16),dp(16));connectionCard.setBackground(shape(0xff092b22,24));connectionCard.setMinimumHeight(dp(88));
connectionIcon=icon(1,ACCENT,48);connectionIcon.setPadding(dp(10),dp(10),dp(10),dp(10));connectionIcon.setBackground(shape(0xff064a30,15));connectionCard.addView(connectionIcon);
LinearLayout connectText=vertical();LinearLayout.LayoutParams clp=new LinearLayout.LayoutParams(0,-2,1);clp.leftMargin=dp(14);connectionCard.addView(connectText,clp);
connectionTitle=text("Shizuku desconectado",16,WARNING,true);connectText.addView(connectionTitle);
connectionBody=text("Toque para conectar e autorizar o acesso.",14,MUTED,false);connectionBody.setLineSpacing(dp(1),1);connectText.addView(connectionBody);
connectionCard.setFocusable(true);connectionCard.setOnClickListener(v->authorize());summary.addView(connectionCard);gap(summary,12);

batteryOverview=text("Bateria: verificando…",15,TEXT,true);batteryOverview.setPadding(dp(20),dp(20),dp(20),dp(20));batteryOverview.setLineSpacing(dp(3),1.05f);batteryOverview.setBackground(shape(0xff10464c,24));batteryOverview.setFocusable(true);batteryOverview.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY));}catch(Exception e){Toast.makeText(this,"Ajustes de bateria indisponíveis.",Toast.LENGTH_SHORT).show();}});summary.addView(batteryOverview);gap(summary,12);
LinearLayout metrics=vertical();metrics.setPadding(dp(16),dp(16),dp(16),dp(16));metrics.setBackground(shape(CARD,24));
LinearLayout metricsHeading=new LinearLayout(this);metricsHeading.setGravity(Gravity.CENTER_VERTICAL);
IconView smallBrand=icon(0,0xffa0e4ee,30);smallBrand.setPadding(dp(7),dp(7),dp(7),dp(7));smallBrand.setBackground(shape(0xff25636e,30));metricsHeading.addView(smallBrand);
TextView metricsTitle=text("Modos dos aplicativos",16,TEXT,true);LinearLayout.LayoutParams mt=new LinearLayout.LayoutParams(0,-2,1);mt.leftMargin=dp(10);metricsHeading.addView(metricsTitle,mt);
counts=text("0 apps",14,MUTED,true);counts.setPadding(dp(8),dp(3),dp(8),dp(3));counts.setBackground(shape(LINE,20));LinearLayout.LayoutParams countLp=new LinearLayout.LayoutParams(-2,-2);countLp.leftMargin=dp(8);metricsHeading.addView(counts,countLp);metrics.addView(metricsHeading);gap(metrics,16);
LinearLayout metricRow=new LinearLayout(this);metricRow.setBaselineAligned(false);
for(int i=0;i<3;i++) {
    LinearLayout tile=vertical();tile.setPadding(dp(6),dp(10),dp(6),dp(10));tile.setBackground(shape(MODE_TINTS[i],14));
    LinearLayout line=new LinearLayout(this);line.setGravity(Gravity.CENTER_VERTICAL);line.addView(icon(i==0?2:4,MODE_COLORS[i],16));
    metricPercent[i]=text("0%",14,MODE_COLORS[i],true);metricPercent[i].setGravity(Gravity.END);line.addView(metricPercent[i],new LinearLayout.LayoutParams(0,-2,1));tile.addView(line);gap(tile,3);
    metricValues[i]=text("0",22,TEXT,true);tile.addView(metricValues[i]);
    TextView label=text(BatteryState.LABELS[i],14,MUTED,false);tile.addView(label);
    LinearLayout.LayoutParams mlp=new LinearLayout.LayoutParams(0,-1,1);if(i>0)mlp.leftMargin=dp(8);metricRow.addView(tile,mlp);
}
metrics.addView(metricRow,new LinearLayout.LayoutParams(-1,-2));gap(metrics,14);
distributionBar=new DistributionBar();metrics.addView(distributionBar,new LinearLayout.LayoutParams(-1,dp(12)));
metricExtra=text("Aguardando leitura",14,MUTED,false);metricExtra.setPadding(0,dp(8),0,0);metrics.addView(metricExtra);
summary.addView(metrics);gap(summary,12);

LinearLayout searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);searchRow.setPadding(dp(14),0,dp(10),0);searchRow.setBackground(shape(0xff1d2c30,28));
searchRow.addView(icon(5,0xffa0d9e1,22));
EditText search=new EditText(this);search.setSingleLine(true);search.setTextColor(TEXT);search.setHintTextColor(MUTED);search.setTextSize(16);
search.setHint("Buscar apps ou pacote…");search.setContentDescription("Buscar aplicativos por nome ou pacote");search.setBackgroundColor(Color.TRANSPARENT);search.setPadding(dp(12),0,0,0);
search.setInputType(android.text.InputType.TYPE_CLASS_TEXT);search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
searchRow.addView(search,new LinearLayout.LayoutParams(0,dp(54),1));summary.addView(searchRow);
search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();refresh();}public void afterTextChanged(Editable e){}});gap(summary,8);
LinearLayout types=new LinearLayout(this);types.setPadding(dp(4),dp(4),dp(4),dp(4));types.setBackground(shape(0xff1d2d31,22));types.setBaselineAligned(false);
for(int i=0;i<3;i++){
    final int kind=i;Button choice=button(AppPolicy.TYPES[i],false);choice.setPadding(dp(4),dp(6),dp(4),dp(6));choice.setMinimumWidth(0);choice.setMinWidth(0);choice.setOnClickListener(v->selectAppKind(kind));
    LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(0,dp(48),1);if(i>0)tlp.leftMargin=dp(2);types.addView(choice,tlp);typeButtons.add(choice);
}
summary.addView(types);gap(summary,8);
HorizontalScrollView filterScroller=new HorizontalScrollView(this);filterScroller.setHorizontalScrollBarEnabled(false);filterScroller.setClipToPadding(false);
LinearLayout tabs=new LinearLayout(this);tabs.setGravity(Gravity.CENTER_VERTICAL);
for(int i=0;i<filters.length;i++) {
    final int index=i;
    LinearLayout tab=new LinearLayout(this);tab.setGravity(Gravity.CENTER_VERTICAL);tab.setPadding(dp(12),0,dp(10),0);tab.setBackground(shape(i==0?0xff25424a:0xff17262b,22));tab.setFocusable(true);
    tab.addView(icon(i==0?6:i==1?2:4,i==0?0xffb2e4ea:MUTED,16));
    TextView label=text(filters[i],14,i==0?0xffb2e4ea:MUTED,false);LinearLayout.LayoutParams llp=new LinearLayout.LayoutParams(-2,-2);llp.leftMargin=dp(6);tab.addView(label,llp);
    TextView number=text("0",14,MUTED,true);number.setGravity(Gravity.CENTER);number.setPadding(dp(5),0,dp(5),0);number.setBackground(shape(LINE,12));LinearLayout.LayoutParams nlp=new LinearLayout.LayoutParams(-2,-2);nlp.leftMargin=dp(6);tab.addView(number,nlp);
    tab.setOnClickListener(v->{filter=index;refresh();});LinearLayout.LayoutParams tlp=new LinearLayout.LayoutParams(-2,dp(44));if(i>0)tlp.leftMargin=dp(8);tabs.addView(tab,tlp);
    filterButtons.add(tab);filterLabels.add(label);filterCounts.add(number);
}
filterScroller.addView(tabs);summary.addView(filterScroller);
progress=text("Conecte o Shizuku para verificar os modos.",14,MUTED,false);progress.setPadding(dp(2),dp(6),dp(2),dp(6));summary.addView(progress);
list.addHeaderView(summary,null,false);
empty=text("Nenhum app nesta lista.\nAltere a busca ou o filtro.",16,MUTED,false);empty.setGravity(Gravity.CENTER);empty.setPadding(dp(20),dp(40),dp(20),dp(40));list.addFooterView(empty,null,false);
adapter=new AppAdapter();list.setAdapter(adapter);
root.addView(Appearance.wrapWithBatteryDock(this,list,1,tab->{
    if(batchRunning){Toast.makeText(this,"Aguarde o lote terminar.",Toast.LENGTH_SHORT).show();return;}
    Intent i=new Intent(this,BatteryHomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
    i.putExtra("tab",tab);startActivity(i);finish();
}),new LinearLayout.LayoutParams(-1,0,1));
batchPanel=vertical();batchPanel.setPadding(dp(12),dp(8),dp(12),dp(8));batchPanel.setBackground(shape(CARD,16));
batchCount=text("",14,TEXT,true);batchPanel.addView(batchCount);
batchChoices=new RadioGroup(this);batchChoices.setOrientation(RadioGroup.HORIZONTAL);
for(int i=0;i<3;i++){
    RadioButton choice=new RadioButton(this);choice.setId(1000+i);choice.setText(BatteryState.LABELS[i]);choice.setTextSize(12);choice.setTextColor(TEXT);choice.setPadding(0,0,0,0);choice.setMinHeight(dp(48));
    batchChoices.addView(choice,new RadioGroup.LayoutParams(0,-2,1));
}
batchChoices.setOnCheckedChangeListener((group,id)->{batchProfile=id>=1000&&id<=1002?id-1000:-1;updateBatchPanel();});
batchPanel.addView(batchChoices);
LinearLayout learnRow=new LinearLayout(this);learnRow.setBaselineAligned(false);
for(int i=0;i<3;i++){
    final int profile=i;
    Button learn=button("Saiba mais",false);learn.setTextSize(12);learn.setPadding(0,0,0,0);learn.setMinimumWidth(0);learn.setMinWidth(0);
    learn.setTextColor(ACCENT);learn.setBackgroundColor(Color.TRANSPARENT);
    learn.setContentDescription("Saiba mais sobre "+BatteryState.LABELS[i]);
    learn.setOnClickListener(v->modeInformation(profile));
    learnRow.addView(learn,new LinearLayout.LayoutParams(0,dp(48),1));
}
batchPanel.addView(learnRow);
batchApply=button("Revisar e confirmar",true);batchApply.setOnClickListener(v->confirmBatch());batchPanel.addView(batchApply,new LinearLayout.LayoutParams(-1,dp(48)));
root.addView(batchPanel,new LinearLayout.LayoutParams(-1,-2));updateBatchPanel();
}
private void updateConnection() {
if(connectionTitle==null)return;
boolean ready=remote!=null;
connectionTitle.setText(ready?"Shizuku ativo":"Shizuku desconectado");connectionTitle.setTextColor(ready?ACCENT:WARNING);
connectionBody.setText(ready?"Inspeção de três modos e troca com confirmação.":"Toque para conectar e autorizar o acesso.");
connectionCard.setBackground(shape(ready?0xff092b22:0xff292626,24));
connectionIcon.color=ready?ACCENT:WARNING;connectionIcon.invalidate();
if(ready&&!busy)progress.setText("Toque no app para ver detalhes e ajustar o modo.");
connectionCard.setContentDescription(ready?"Shizuku ativo. Toque para atualizar a verificação.":"Shizuku desconectado. Toque para conectar.");
if(adapter!=null)adapter.notifyDataSetChanged();
}

private void disconnected() {
generation++; remote=null; binding=false; if(!batchRunning)busy=false;scanning=false;
for(App app:apps) app.mode="unknown";
progress.setText(R.string.connection_lost);
updateConnection(); refresh();
}
private void autoConnect() {
try {if(Shizuku.pingBinder() && Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)bind();}
catch(Exception ignored){}
}
private void authorize() {
if(remote!=null){scan();return;}
try {
    if(!Shizuku.pingBinder()) {message("Inicie o Shizuku", "Instale e inicie o Shizuku. Em Android 11 ou superior, ele pode ser iniciado pela depuração sem fio. Depois volte aqui e toque em Conectar."); return;}
    if(Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED)bind();
    else if(Shizuku.shouldShowRequestPermissionRationale())message("Autorize no Shizuku", "Abra o Shizuku, entre em aplicativos autorizados e permita o acesso do Battery Mode Checker.");
    else Shizuku.requestPermission(41);
}catch(Exception e){message("Falha de conexão",safeError(e));}
}
private void bind() {
if(binding||remote!=null)return;
binding=true;
try {Shizuku.bindUserService(serviceArgs,serviceConnection); connectionBody.setText(R.string.connecting_service);}
catch(Exception e){binding=false;message("Falha de conexão",safeError(e));}
}

private void selectAppKind(int kind) {
if(kind==appKind)return;
if(busy&&!scanning){android.widget.Toast.makeText(this,"Aguarde a alteração terminar.",android.widget.Toast.LENGTH_SHORT).show();return;}
if(scanning){generation++;scanning=false;busy=false;}
appKind=kind;prefs.edit().putInt("app_kind",kind).apply();refresh();
if(remote!=null)scan();
}
private void loadApps() {
worker.execute(()-> {
    PackageManager pm=getPackageManager();
    Set<String> protectedPkgs=new HashSet<>(Arrays.asList(getPackageName(),"moe.shizuku.privileged.api"));
    ResolveInfo launcher=pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
    if(launcher!=null)protectedPkgs.add(launcher.activityInfo.packageName);
    String keyboard=Settings.Secure.getString(getContentResolver(),Settings.Secure.DEFAULT_INPUT_METHOD);if(keyboard!=null)protectedPkgs.add(keyboard.split("/")[0]);
    String sms=Telephony.Sms.getDefaultSmsPackage(this);if(sms!=null)protectedPkgs.add(sms);
    try{android.telecom.TelecomManager tm=getSystemService(android.telecom.TelecomManager.class);String dialer=tm.getDefaultDialerPackage();if(dialer!=null)protectedPkgs.add(dialer);}catch(Exception ignored){}
    try{List<ComponentName> admins=getSystemService(android.app.admin.DevicePolicyManager.class).getActiveAdmins();if(admins!=null)for(ComponentName admin:admins)protectedPkgs.add(admin.getPackageName());}catch(Exception ignored){}
    String accessibility=Settings.Secure.getString(getContentResolver(),Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    if(accessibility!=null)for(String component:accessibility.split(":")){ComponentName name=ComponentName.unflattenFromString(component);if(name!=null)protectedPkgs.add(name.getPackageName());}
    List<ApplicationInfo> installed=pm.getInstalledApplications(0);Map<Integer,Integer> peers=new HashMap<>();
    for(ApplicationInfo info:installed)peers.put(info.uid,peers.getOrDefault(info.uid,0)+1);
    ArrayList<App> result=new ArrayList<>();
    for(ApplicationInfo info:installed){
        App app=new App(info,pm);int count=peers.getOrDefault(info.uid,1);app.sharedUid=count>1;
        app.hardProtected=AppPolicy.hardReason(app.pkg,info.uid,count)!=null;
        app.protectionReason=AppPolicy.reason(app.pkg,info.uid,count,info.enabled,protectedPkgs.contains(app.pkg));result.add(app);
    }
    java.text.Collator collator=java.text.Collator.getInstance(new Locale("pt","BR"));result.sort((a,b)->collator.compare(a.label,b.label));
    ui(()->{apps.clear();apps.addAll(result);refresh();if(remote!=null)scan();});
});
}
private void scan() {
if(remote==null||busy||apps.isEmpty())return;
final IBatteryService service=remote;
final int token=++generation;
final ArrayList<App> snapshot=new ArrayList<>();for(App app:apps)if(AppPolicy.matches(appKind,app.system))snapshot.add(app);
if(snapshot.isEmpty())return;
scanning=true;busy=true; refresh(); progress.setText(R.string.checking);
worker.execute(()-> {
    int done=0, errors=0;
    ArrayList<App> batchApps=new ArrayList<>(5);ArrayList<String> batchModes=new ArrayList<>(5);
    for(App app:snapshot) {
        if(token!=generation||Thread.currentThread().isInterrupted())return;
        String mode;
        try{mode=app.sharedUid?"ERROR:Leitura por pacote não confiável para UID compartilhado":service.getState(app.pkg,userId);if(mode==null)mode="ERROR:Resposta vazia";}catch(Exception e){mode="ERROR:"+safeError(e);}
        if(mode.startsWith("ERROR:"))errors++;done++;batchApps.add(app);batchModes.add(mode);
        if(batchApps.size()==20||done==snapshot.size()){
            final ArrayList<App> readyApps=new ArrayList<>(batchApps);final ArrayList<String> readyModes=new ArrayList<>(batchModes);final int n=done;
            batchApps.clear();batchModes.clear();
            ui(()->{if(token==generation){for(int i=0;i<readyApps.size();i++)readyApps.get(i).mode=readyModes.get(i);progress.setText(getString(R.string.checking_progress,n,snapshot.size()));refresh();}});
        }
    }
    final int failures=errors;
    ui(()-> {if(token==generation){scanning=false;busy=false;progress.setText(failures==0?"AppOps + Doze verificados • toque no app para detalhes":failures+" app(s) sem leitura • toque para ver o erro");refresh();}});
});
}
private BatteryState state(App app) {
if(!Objects.equals(app.cachedMode,app.mode)){
    app.cachedMode=app.mode;try{app.cachedState=BatteryState.decode(app.mode);}catch(Exception e){app.cachedState=null;}
}
return app.cachedState;
}
private boolean restricted(App app) {BatteryState s=state(app);return s!=null&&s.profile()==BatteryState.RESTRICTED;}
private String key(App app){return "original:"+userId+":"+app.pkg;}
private boolean changed(App app){return prefs.contains(key(app));}
private String status(App app) {
if(app.mode.equals("unknown"))return "Aguardando verificação";
if(app.mode.startsWith("ERROR:"))return "Leitura indisponível";
BatteryState s=state(app); return s==null?"Leitura indisponível":BatteryState.LABELS[s.profile()];
}
private void refresh() {
if(adapter==null)return;
String q=query.toLowerCase(Locale.ROOT);shown.clear();int[] totals=new int[5];int changes=0,unread=0,scope=0,locked=0;
for(App app:apps) {
    if(!AppPolicy.matches(appKind,app.system))continue;scope++;
    if(app.protectionReason!=null)locked++;
    BatteryState state=state(app);int profile=state==null?-1:state.profile();if(profile<0)unread++;else totals[profile]++;
    boolean modified=changed(app);if(modified)changes++;
    boolean matches=filter==0||(filter>=1&&filter<=3&&profile==filter-1)||(filter==4&&modified);
    if(matches&&app.searchIndex.contains(q))shown.add(app);
}
counts.setText(getString(R.string.app_count,scope));
for(int i=0;i<3;i++){metricValues[i].setText(String.valueOf(totals[i]));metricPercent[i].setText(getString(R.string.percentage,scope==0?0:Math.round(100f*totals[i]/scope)));}
String extra=AppPolicy.TYPES[appKind]+(locked>0?" · "+locked+" protegidos":"")+(unread>0?" · "+getString(R.string.unread_count,unread):"")+(totals[3]>0?" · "+getString(R.string.custom_count,totals[3]):"");
metricExtra.setText(extra);metricExtra.setVisibility(View.VISIBLE);distributionBar.setValues(totals,scope);
int[] filterTotals={scope,totals[0],totals[1],totals[2],changes};
for(int i=0;i<filterButtons.size();i++){filterButtons.get(i).setBackground(shape(i==filter?0xff25424a:0xff17262b,22));filterButtons.get(i).setSelected(i==filter);filterLabels.get(i).setTextColor(i==filter?0xffb9eaf0:MUTED);filterCounts.get(i).setText(String.valueOf(filterTotals[i]));filterButtons.get(i).setContentDescription(filters[i]+", "+filterTotals[i]+" apps"+(i==filter?", filtro ativo":""));}
for(int i=0;i<typeButtons.size();i++){Button choice=typeButtons.get(i);choice.setSelected(i==appKind);choice.setTextColor(i==appKind?0xffb9eaf0:MUTED);choice.setTypeface(null,i==appKind?Typeface.BOLD:Typeface.NORMAL);choice.setBackground(shape(i==appKind?0xff25424a:Color.TRANSPARENT,18));choice.setContentDescription("Mostrar apps "+AppPolicy.TYPES[i]+(i==appKind?", selecionado":""));}
empty.setVisibility(shown.isEmpty()?View.VISIBLE:View.GONE);adapter.notifyDataSetChanged();updateBatchPanel();
}
private void updateBatchPanel() {
if(batchPanel==null)return;
int n=selectedPackages.size();batchPanel.setVisibility(n>0?View.VISIBLE:View.GONE);
batchCount.setText(n+" app(s) selecionado(s) • a seleção inclui apps fora do filtro");
for(int i=0;i<batchChoices.getChildCount();i++)batchChoices.getChildAt(i).setEnabled(!busy);
batchApply.setEnabled(n>0&&batchProfile>=0&&remote!=null&&!busy&&userId==0);
batchApply.setAlpha(batchApply.isEnabled()?1f:.5f);
}
private void modeInformation(int profile) {
String text;
if(profile==BatteryState.UNRESTRICTED){
    text="O que faz\nPermite a atividade em segundo plano no AppOp controlado e adiciona uma isenção Doze do usuário. Isso reduz algumas limitações de economia de energia; não remove todas as restrições do Android.\n\nQuando age\nDepois da confirmação, com o Shizuku conectado e autorizado.\n\nCuidados\nPode aumentar o consumo de bateria. A isenção Doze pode afetar o mesmo app em outros perfis do aparelho. O resultado pode diferir das opções do fabricante.\n\nComo desfazer\nUse Restaurar estado anterior no cartão do app para recuperar a configuração salva antes da primeira alteração feita por esta cópia.";
}else if(profile==BatteryState.OPTIMIZED){
    text="O que faz\nPermite a atividade no AppOp controlado e remove a isenção Doze adicionada pelo usuário, deixando a otimização padrão do Android atuar. Não remove isenções fixas do sistema.\n\nQuando age\nDepois da confirmação, com o Shizuku conectado e autorizado.\n\nCuidados\nO Android pode limitar atividade em segundo plano e atrasar tarefas conforme o aparelho e o uso. Uma isenção fixa do sistema impede selecionar este modo. O resultado pode diferir das opções do fabricante.\n\nComo desfazer\nUse Restaurar estado anterior no cartão do app para recuperar a configuração salva antes da primeira alteração feita por esta cópia.";
}else if(profile==BatteryState.RESTRICTED){
    text="O que faz\nRestringe o AppOp de atividade em segundo plano e remove a isenção Doze do usuário. Não apaga dados e não força a parada do app.\n\nQuando age\nDepois da confirmação, com o Shizuku conectado e autorizado.\n\nCuidados\nNotificações, alarmes e sincronizações podem atrasar. O efeito varia conforme Android e fabricante. A isenção Doze pode afetar outros perfis.\n\nComo desfazer\nUse Restaurar estado anterior para recuperar a configuração de bateria salva antes da primeira alteração feita por esta cópia.";
}else return;
new AlertDialog.Builder(this).setTitle(BatteryState.LABELS[profile]).setMessage(text).setPositiveButton("Fechar",null).show();
}
private void confirmBatch() {
if(remote==null||busy||batchProfile<0||userId!=0)return;
final ArrayList<App> targets=new ArrayList<>();
for(App app:apps)if(selectedPackages.contains(app.pkg))targets.add(app);
if(targets.isEmpty())return;
final int profile=batchProfile;
StringBuilder detail=new StringBuilder("Aplicar ").append(BatteryState.LABELS[profile]).append(" aos ").append(targets.size()).append(" apps selecionados?\n\n");
boolean system=false;
for(App app:targets){detail.append("• ").append(app.label).append(" (").append(app.pkg).append(")\n");system|=app.system;}
detail.append("\nOs estados anteriores serão salvos antes de cada alteração. Falhas e apps incompatíveis serão informados individualmente. Mantenha esta tela aberta até o lote terminar; se o app for encerrado, confira os estados antes de tentar novamente.");
if(profile==BatteryState.RESTRICTED){
    if(system){message("Apps do sistema bloqueados","Restrito só está disponível para apps instalados. Remova os apps do sistema da seleção.");return;}
    detail.append("\n\nRestrito pode atrasar notificações e tarefas. Ele não apaga dados nem força a parada dos apps.");
}
if(system)detail.append("\n\nATENÇÃO: há apps do sistema. Alterá-los pode afetar o aparelho; a proteção não detecta todos os componentes essenciais.");
detail.append("\n\nA isenção Doze pode afetar outros perfis. Os modos podem diferir das opções do fabricante.");
new AlertDialog.Builder(this).setTitle("Confirmar alteração em lote").setMessage(detail.toString())
    .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",(d,w)->applyBatch(targets,profile)).show();
}
private void applyBatch(ArrayList<App> targets,int profile) {
if(remote==null||busy||userId!=0)return;
final IBatteryService service=remote;
final int token=++generation;
batchRunning=true;busy=true;refresh();progress.setText("Aplicando aos aplicativos selecionados…");
worker.execute(()->{
    final LinkedHashMap<App,String> results=new LinkedHashMap<>();
    final Map<App,String> modes=new HashMap<>();
    for(App app:targets){
        if(token!=generation||Thread.currentThread().isInterrupted())break;
        String result;
        try{
            if(app.protectionReason!=null)throw new IllegalStateException("Aplicativo protegido: "+app.protectionReason);
            String before=service.getState(app.pkg,userId);
            if(before==null||before.startsWith("ERROR:"))throw new IllegalStateException(before==null?"Leitura indisponível":before.substring(6));
            BatteryState current=BatteryState.decode(before);
            // Validate the target before persisting a baseline or applying anything.
            current.target(profile);
            String original=prefs.getString(key(app),null);
            if(original==null||!original.contains("|")){
                String baseline=original==null?before:BatteryState.migrateBaseline(original,current).encode();
                if(!prefs.edit().putString(key(app),baseline).commit())throw new IllegalStateException("Não foi possível salvar o estado anterior; nenhuma alteração foi feita.");
            }
            result=service.setProfile(app.pkg,userId,profile);
            if(result==null)result="ERROR:Resposta vazia do serviço";
            String after=service.getState(app.pkg,userId);
            if(after!=null)modes.put(app,after);
            if(result.equals("OK")){
                BatteryState verified=BatteryState.decode(after);
                if(verified.profile()!=profile)result="ERROR:O modo não pôde ser confirmado na leitura final";
            }
        }catch(Exception e){result="ERROR:"+safeError(e);}
        results.put(app,result);
    }
    ui(()->{
        batchRunning=false;busy=false;
        int ok=0;StringBuilder issues=new StringBuilder();
        for(App app:targets){
            String result=results.get(app);
            if(remote==service&&token==generation&&modes.containsKey(app))app.mode=modes.get(app);
            if("OK".equals(result)){ok++;selectedPackages.remove(app.pkg);}
            else issues.append("• ").append(app.label).append(" (").append(app.pkg).append("): ").append(result==null?"não executado — conexão interrompida":result.replaceFirst("^ERROR:","")).append("\n");
        }
        refresh();progress.setText("Lote concluído: "+ok+" de "+targets.size()+" confirmados.");
        String summary=ok+" de "+targets.size()+" alterações confirmadas.";
        if(issues.length()>0)summary+="\n\nNão confirmados (continuam selecionados):\n"+issues+"\nRestaurar recupera somente a configuração de bateria salva.";
        message("Resultado do lote",summary);
        if(remote!=null&&token!=generation)scan();
    });
});
}
private void settings(App app) {
try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+app.pkg)));}
catch(Exception e){message("Configurações indisponíveis",safeError(e));}
}
private void details(App app) {
BatteryState s=state(app);
String detail=s==null?app.mode:"RUN_ANY_IN_BACKGROUND: "+s.op+"\nIsenção Doze do usuário: "+(s.user?"sim":"não")+"\nIsenção Doze do sistema: "+(s.system?"sim":"não");
new AlertDialog.Builder(this).setTitle(app.label).setMessage(app.pkg+"\nTipo: "+(app.system?"Sistema":"Instalado")+(app.protectionReason!=null?"\nProtegido: "+app.protectionReason:"")+"\n\n"+status(app)+"\n"+detail+"\n\nClassificação por AppOps + Doze. Pode diferir do modo exibido pelo fabricante. Personalizado indica controles em combinação não equivalente a um dos três perfis.")
    .setPositiveButton("Configurações Android",(d,w)->settings(app)).setNegativeButton("Fechar",null).show();
}
private void confirm(App app,int profile) {
if(busy||remote==null)return;
boolean restore=profile==-1;
if((!restore&&app.protectionReason!=null)||(restore&&app.hardProtected)){message("Aplicativo protegido",app.protectionReason+". Os controles estão disponíveis somente para consulta.");return;}
if(!restore&&profile==BatteryState.RESTRICTED&&app.system){message("App do sistema bloqueado","Restrito só está disponível para apps instalados.");return;}
String description=restore?"Restaurar os valores salvos antes da primeira alteração feita por este app? Mudanças posteriores feitas em outra ferramenta poderão ser sobrescritas.":
    profile==BatteryState.UNRESTRICTED?"Sem restrições: permite atividade neste AppOp e adiciona uma isenção Doze. Pode aumentar o consumo. Não remove todas as limitações do Android.":
    profile==BatteryState.OPTIMIZED?"Otimizado: permite atividade neste AppOp e remove a isenção Doze do usuário. O Android continua aplicando sua otimização padrão.":
    "Restrito: limita a atividade em segundo plano e remove a isenção Doze do usuário. Pode atrasar notificações e tarefas. Não apaga dados nem força a parada.";
new AlertDialog.Builder(this).setTitle(restore?"Restaurar "+app.label+"?":BatteryState.LABELS[profile]+" — "+app.label)
    .setMessage(description+(!restore&&app.system?"\n\nATENÇÃO: APP DO SISTEMA. Alterar este app pode comprometer funções do aparelho, notificações ou serviços do fabricante. A proteção preventiva não identifica todos os componentes essenciais.":"")+"\n\nA isenção Doze pode afetar o mesmo app em outros perfis. Não é um bloqueio total de processos nem uma equivalência garantida aos controles do fabricante.")
    .setNegativeButton("Cancelar",null).setPositiveButton(restore?"Restaurar":"Aplicar",(d,w)->apply(app,profile)).show();
}
private void apply(App app,int profile) {
if(remote==null||busy)return;
boolean restore=profile==-1;
if((!restore&&app.protectionReason!=null)||(restore&&app.hardProtected)){message("Aplicativo protegido",app.protectionReason);return;}
busy=true;refresh();progress.setText(restore?"Restaurando configuração…":"Aplicando modo de bateria…");
final IBatteryService service=remote;
worker.execute(()-> {
    String result; String mode="unknown";
    try {
        if(restore) {
            String saved=prefs.getString(key(app),null);
            if(saved==null)throw new IllegalStateException("Não há configuração salva");
            result=service.restoreState(app.pkg,userId,saved);
        } else {
            String before=service.getState(app.pkg,userId);
            BatteryState current=BatteryState.decode(before);
            String original=prefs.getString(key(app),null);
            // Enrich v0.1 snapshots before the first Doze mutation; never replace a v0.2 baseline.
            if(original==null||!original.contains("|")) {
                String baseline=original==null?before:BatteryState.migrateBaseline(original,current).encode();
                if(!prefs.edit().putString(key(app),baseline).commit())
                    throw new IllegalStateException("Não foi possível salvar o estado anterior. Nenhuma alteração foi feita.");
            }
            result=service.setProfile(app.pkg,userId,profile);
        }
        mode=service.getState(app.pkg,userId);
        if(result.equals("OK") && restore && !prefs.edit().remove(key(app)).commit())
            throw new IllegalStateException("A configuração foi restaurada, mas não foi possível limpar o registro local.");
    }catch(Exception e){result="ERROR:"+safeError(e);}
    final String response=result, current=mode;
    ui(()->{busy=false;app.mode=current;refresh();progress.setText(response.equals("OK")?"Configuração confirmada pelo Android":"Não foi possível confirmar a alteração");
        if(!response.equals("OK"))message("Alteração não confirmada",response.replaceFirst("^ERROR:","")+"\n\nAntes de repetir, confira as configurações do Android. Restaurar recupera apenas a configuração de bateria salva.");});
});
}
private void help() {
new AlertDialog.Builder(this).setTitle("Três modos de bateria")
    .setMessage("1. Inicie o Shizuku e autorize o acesso.\n2. Escolha Sem restrições, Otimizado ou Restrito.\n3. Confirme a alteração.\n4. Use Restaurar para voltar ao estado salvo antes da primeira mudança.\n\nSem restrições: AppOp allow + isenção Doze.\nOtimizado: AppOp allow sem isenção Doze do usuário.\nRestrito: AppOp ignore sem isenção Doze do usuário. Não apaga dados nem força a parada.\n\nCombinações diferentes aparecem como Personalizado. Isenções fixas do sistema não são removidas. A isenção Doze é global por appId e pode afetar outros perfis. Os três modos são alteráveis somente no usuário principal.\n\nO resultado pode diferir da tela de bateria do fabricante. Não há promessa de economia. Restrito é bloqueado para apps do sistema. Selecione Instalados, Sistema ou Todos. Apps essenciais, com UID reservado/compartilhado e alguns apps padrão aparecem protegidos para novas alterações. A proteção é parcial e não identifica todos os serviços essenciais. A leitura por pacote pode ficar indisponível para UID compartilhado. Sem telemetria. A internet é usada apenas para buscar e baixar atualizações no GitHub.\n\nRestaure as alterações antes de desinstalar ou limpar os dados. Elas podem persistir mesmo com o app fechado.")
    .setPositiveButton("Obter Shizuku",(d,w)->startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://shizuku.rikka.app/download/"))))
    .setNegativeButton("Entendi",null).show();
}
private void initializeUpdates() {
updatePrefs=getSharedPreferences("updates",MODE_PRIVATE);
if(!getPackageName().equals(UpdateInfo.PACKAGE))return;
try{UpdateInfo cached=UpdateInfo.cached(updatePrefs.getString("available",""));if(cached.newerThan(BuildConfig.VERSION_CODE))availableUpdate=cached;else updatePrefs.edit().remove("available").apply();}catch(Exception ignored){}
showAvailableUpdate();checkUpdates(false);
}
private void showAvailableUpdate() {
boolean show=availableUpdate!=null&&availableUpdate.newerThan(BuildConfig.VERSION_CODE);
updateCard.setVisibility(show?View.VISIBLE:View.GONE);updateGap.setVisibility(show?View.VISIBLE:View.GONE);
if(!show)return;
updateTitle.setText("Atualização disponível • "+availableUpdate.versionName);
boolean compatible=availableUpdate.minSdk<=Build.VERSION.SDK_INT;
updateDetail.setText(compatible?"Você usa "+BuildConfig.VERSION_NAME+". Baixe do GitHub; o Android pedirá confirmação para instalar.":"Esta versão exige Android API "+availableUpdate.minSdk+" ou superior. Seu aparelho usa API "+Build.VERSION.SDK_INT+".");
updateAction.setText(compatible?(readyUpdate!=null?"Instalar":"Atualizar"):"Android incompatível");updateAction.setEnabled(compatible&&!downloadingUpdate);updateAction.setAlpha(compatible&&!downloadingUpdate?1f:.45f);
}
private void checkUpdates(boolean manual) {
if(!getPackageName().equals(UpdateInfo.PACKAGE)){if(manual)message("Versão de teste", "O atualizador está desativado nesta instalação de teste separada.");return;}
if(checkingUpdates||downloadingUpdate){if(manual)message("Atualização em andamento","Aguarde a consulta ou o download terminar.");return;}
if(updatePrefs==null)updatePrefs=getSharedPreferences("updates",MODE_PRIVATE);
long now=System.currentTimeMillis();
if(!manual&&now-updatePrefs.getLong("last_check",0)<6L*60*60*1000)return;
updatePrefs.edit().putLong("last_check",now).apply();checkingUpdates=true;
if(manual)android.widget.Toast.makeText(this,"Buscando atualização no GitHub…",android.widget.Toast.LENGTH_SHORT).show();
updateWorker.execute(()-> {
    UpdateInfo found=null;String error=null;boolean noRelease=false;
    try{found=new GitHubUpdater().latest();}catch(GitHubUpdater.NoRelease e){noRelease=true;}catch(Exception e){error=safeError(e);}
    final UpdateInfo result=found;final String failure=error;final boolean emptyRelease=noRelease;
    ui(()->{
        checkingUpdates=false;
        if(failure!=null){if(manual)message("Não foi possível buscar atualização",failure+"\n\nIsso não significa que o aplicativo está atualizado. Tente novamente mais tarde.");return;}
        if(result!=null&&result.newerThan(BuildConfig.VERSION_CODE)) {
            if(availableUpdate==null||!availableUpdate.sha256.equals(result.sha256))readyUpdate=null;
            availableUpdate=result;try{updatePrefs.edit().putString("available",result.cache()).apply();}catch(Exception ignored){}
            showAvailableUpdate();
            if(manual)message("Nova versão encontrada","A versão "+result.versionName+" está disponível. Toque em Atualizar no cartão acima do Shizuku.");
        }else{availableUpdate=null;readyUpdate=null;updatePrefs.edit().remove("available").apply();showAvailableUpdate();if(manual)message(emptyRelease?"Nenhuma versão publicada":"Aplicativo atualizado",emptyRelease?"Ainda não há uma Release pública disponível em "+UpdateInfo.REPOSITORY+". É preciso publicar um APK e o arquivo update.json.":"Você já usa uma versão igual ou mais nova que a última Release estável publicada.");}
    });
});
}
private void downloadUpdate() {
if(availableUpdate==null||downloadingUpdate)return;
if(readyUpdate!=null&&readyUpdate.isFile()){installReadyUpdate();return;}
final UpdateInfo info=availableUpdate;downloadingUpdate=true;updateAction.setEnabled(false);updateAction.setText("Baixando…");
updateDetail.setText("Baixando do GitHub. Aguarde a verificação do APK.");
updateWorker.execute(()-> {
    java.io.File downloaded=null;String error=null;
    try {
        downloaded=new GitHubUpdater().download(new java.io.File(getCacheDir(),"updates"),info,(done,total)->ui(()->updateDetail.setText("Baixando atualização… "+Math.min(100,done*100/total)+"%")));
        UpdateInstaller.validate(this,downloaded,info);
    }catch(Exception e){error=safeError(e);if(downloaded!=null)downloaded.delete();}
    final java.io.File file=downloaded;final String failure=error;
    ui(()->{downloadingUpdate=false;if(failure!=null){readyUpdate=null;showAvailableUpdate();message("Atualização não instalada",failure+"\n\nO aplicativo atual e os ajustes salvos foram mantidos.");}
        else{readyUpdate=file;showAvailableUpdate();installReadyUpdate();}});
});
}
private void installReadyUpdate() {
if(readyUpdate==null||!readyUpdate.isFile()){message("Arquivo indisponível","Baixe a atualização novamente.");return;}
if(!getPackageManager().canRequestPackageInstalls()) {
    new AlertDialog.Builder(this).setTitle("Autorizar instalação")
        .setMessage("Para instalar o APK baixado do seu repositório, permita a instalação por este aplicativo na próxima tela. Depois o Android ainda pedirá confirmação da atualização.")
        .setNegativeButton("Agora não",null).setPositiveButton("Abrir configuração",(d,w)->{
            pendingInstallPermission=true;try{startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())));}catch(Exception e){pendingInstallPermission=false;message("Configuração indisponível",safeError(e));}
        }).show();return;
}
try {
    Uri apk=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".updates",readyUpdate);
    Intent install=new Intent(Intent.ACTION_VIEW).setDataAndType(apk,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    startActivity(install);
}catch(Exception e){message("Não foi possível abrir o instalador",safeError(e));}
}
private void refreshBatteryOverview(){
if(batteryOverview==null)return;
Intent battery=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
if(battery==null){batteryOverview.setText("BATERIA\nInformações indisponíveis  ›");return;}
int level=battery.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=battery.getIntExtra(BatteryManager.EXTRA_SCALE,-1),status=battery.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
int temp=battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
String percent=level>=0&&scale>0?Math.round(level*100f/scale)+"%":"Nível indisponível";
String state=status==BatteryManager.BATTERY_STATUS_CHARGING?"Carregando":status==BatteryManager.BATTERY_STATUS_FULL?"Carregada":status==BatteryManager.BATTERY_STATUS_DISCHARGING?"Descarregando":"Estado indisponível";
String temperature=temp==Integer.MIN_VALUE?"Temperatura indisponível":String.format(Locale.getDefault(),"%.1f °C",temp/10f);
batteryOverview.setText("BATERIA  •  "+percent+"\n"+state+"  ·  "+temperature+"\nAbrir ajustes do Android  ›");
batteryOverview.setContentDescription("Bateria: "+percent+", "+state+", "+temperature+". Abrir ajustes do Android.");
}
@Override protected void onResume(){super.onResume();if(remote==null)autoConnect();refreshBatteryOverview();if(glass!=Appearance.isGlass(this)){if(!busy&&!downloadingUpdate){recreate();return;}themeHandler.postDelayed(syncTheme,500);}if(pendingInstallPermission){pendingInstallPermission=false;if(getPackageManager().canRequestPackageInstalls())installReadyUpdate();}}

@Override protected void onPause(){themeHandler.removeCallbacks(syncTheme);super.onPause();}

private void message(String title,String body){if(!isFinishing())new AlertDialog.Builder(this).setTitle(title).setMessage(body).setPositiveButton("OK",null).show();}
private String safeError(Exception e){return e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}
private void ui(Runnable task){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())task.run();});}

private android.graphics.drawable.Drawable appIcon(App app){
android.graphics.drawable.Drawable.ConstantState cached=iconCache.get(app.pkg);
if(cached!=null){try{return cached.newDrawable();}catch(Exception ignored){iconCache.remove(app.pkg);}}
try{android.graphics.drawable.Drawable loaded=app.info.loadIcon(getPackageManager());
    if(loaded!=null&&loaded.getConstantState()!=null)iconCache.put(app.pkg,loaded.getConstantState());return loaded;
}catch(Exception ignored){return null;}
}
private final class AppRow {
final LinearLayout outer,card,row;
final ImageView icon;final TextView name,pkg,kind,badge;
final IconView details;final CheckBox select;final Button[] choices=new Button[3];final Button undo;
AppRow(){
    outer=vertical();outer.setPadding(0,dp(4),0,dp(4));
    card=vertical();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(shape(CARD,22));
    row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);
    icon=new ImageView(MainActivity.this);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);row.addView(icon,new LinearLayout.LayoutParams(dp(40),dp(40)));
    LinearLayout labels=vertical();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(12);row.addView(labels,lp);
    name=text("",16,TEXT,true);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);labels.addView(name);
    pkg=text("",14,MUTED,false);pkg.setMaxLines(1);pkg.setEllipsize(TextUtils.TruncateAt.END);labels.addView(pkg);
    details=icon(7,MUTED,48);details.setPadding(dp(14),dp(14),dp(14),dp(14));details.setFocusable(true);details.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);row.addView(details,new LinearLayout.LayoutParams(dp(48),dp(48)));
    select=new CheckBox(MainActivity.this);row.addView(select,new LinearLayout.LayoutParams(dp(48),dp(48)));card.addView(row);
    kind=text("",14,MUTED,false);kind.setPadding(0,dp(6),0,0);card.addView(kind);gap(card,8);
    badge=text("",14,MUTED,true);badge.setPadding(dp(10),dp(4),dp(10),dp(4));card.addView(badge,new LinearLayout.LayoutParams(-2,-2));gap(card,10);
    LinearLayout box=new LinearLayout(MainActivity.this);box.setPadding(dp(4),dp(4),dp(4),dp(4));box.setBackground(shape(0xff1d2d31,22));box.setBaselineAligned(false);
    for(int i=0;i<3;i++){
        Button option=button(BatteryState.LABELS[i],false);option.setPadding(dp(4),dp(6),dp(4),dp(6));option.setMinimumWidth(0);option.setMinWidth(0);choices[i]=option;
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);if(i>0)cp.leftMargin=dp(2);box.addView(option,cp);
    }
    card.addView(box);
    undo=button("Restaurar estado anterior",false);undo.setTextColor(0xffa1dce7);undo.setBackgroundColor(Color.TRANSPARENT);
    LinearLayout.LayoutParams undoLp=new LinearLayout.LayoutParams(-1,-2);undoLp.topMargin=dp(8);card.addView(undo,undoLp);
    outer.addView(card,new LinearLayout.LayoutParams(-1,-2));outer.setTag(this);
}
void bind(App app){
    BatteryState state=state(app);icon.setImageDrawable(appIcon(app));name.setText(app.label);pkg.setText(app.pkg);
    details.setContentDescription("Abrir configurações de "+app.label);details.setOnClickListener(v->settings(app));row.setOnClickListener(v->details(app));
    select.setOnCheckedChangeListener(null);select.setContentDescription("Selecionar "+app.label+" para alteração em lote");select.setChecked(selectedPackages.contains(app.pkg));
    boolean selectable=!busy&&app.protectionReason==null;select.setEnabled(selectable);select.setAlpha(selectable?1f:.45f);
    select.setOnCheckedChangeListener((view,checked)->{if(checked)selectedPackages.add(app.pkg);else selectedPackages.remove(app.pkg);updateBatchPanel();});
    kind.setText((app.system?"Sistema":"Instalado")+(app.protectionReason!=null?(app.hardProtected?" • Protegido — somente consulta":" • Protegido — sem novos ajustes"):""));kind.setTextColor(app.protectionReason!=null?WARNING:MUTED);
    int selected=state==null?-1:state.profile(),color=selected>=0&&selected<3?MODE_COLORS[selected]:MUTED;
    String current=status(app);badge.setText((selected==0?"ϟ ":selected==1||selected==2?"▣ ":"○ ")+current);badge.setTextColor(color);badge.setBackground(shape(selected>=0&&selected<3?MODE_TINTS[selected]:LINE,16));badge.setContentDescription("Modo atual: "+current);
    for(int i=0;i<3;i++){
        final int profile=i;Button option=choices[i];option.setTextColor(selected==i?MODE_COLORS[i]:MUTED);option.setBackground(shape(selected==i?MODE_TINTS[i]:Color.TRANSPARENT,18));
        option.setSelected(selected==i);option.setContentDescription(BatteryState.LABELS[i]+" para "+app.label+(selected==i?", modo atual":""));
        boolean enabled=remote!=null&&!busy&&state!=null&&userId==0&&app.protectionReason==null&&!(state.system&&i!=0)&&!(app.system&&i==BatteryState.RESTRICTED);
        option.setEnabled(enabled);option.setAlpha(enabled?1f:.45f);option.setOnClickListener(v->confirm(app,profile));
    }
    boolean modified=changed(app);undo.setVisibility(modified?View.VISIBLE:View.GONE);undo.setEnabled(remote!=null&&!busy&&!app.hardProtected);undo.setAlpha(remote!=null&&!busy&&!app.hardProtected?1f:.45f);undo.setOnClickListener(v->confirm(app,-1));
}
}
private final class AppAdapter extends BaseAdapter {
public int getCount(){return shown.size();} public App getItem(int p){return shown.get(p);} public long getItemId(int p){return p;}
public View getView(int position,View recycled,android.view.ViewGroup parent){
    AppRow row=recycled!=null&&recycled.getTag() instanceof AppRow?(AppRow)recycled.getTag():new AppRow();
    row.bind(getItem(position));return row.outer;
}
}

private final class IconView extends View {
final int kind;int color;final android.graphics.Paint paint=new android.graphics.Paint(3);
IconView(int kind,int color){super(MainActivity.this);this.kind=kind;this.color=color;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
@Override protected void onDraw(android.graphics.Canvas c){
    super.onDraw(c);c.save();c.translate(getPaddingLeft(),getPaddingTop());c.scale((getWidth()-getPaddingLeft()-getPaddingRight())/24f,(getHeight()-getPaddingTop()-getPaddingBottom())/24f);
    paint.setColor(color);paint.setStrokeWidth(1.7f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);paint.setStyle(android.graphics.Paint.Style.STROKE);
    if(kind==0){c.drawRoundRect(7,4,17,21,2,2,paint);c.drawLine(10,2,14,2,paint);android.graphics.Path bolt=new android.graphics.Path();bolt.moveTo(13,7);bolt.lineTo(10,13);bolt.lineTo(13,13);bolt.lineTo(11,18);c.drawPath(bolt,paint);}
    else if(kind==1){c.drawRoundRect(3,3,19,19,3,3,paint);c.drawRoundRect(7,7,14,14,1,1,paint);c.drawLine(10,7,10,5,paint);c.drawLine(14,10,17,10,paint);c.drawCircle(18,18,4,paint);c.drawLine(16,18,17.5f,19.5f,paint);c.drawLine(17.5f,19.5f,21,16,paint);}
    else if(kind==2){android.graphics.Path path=new android.graphics.Path();path.moveTo(14,2);path.lineTo(6,14);path.lineTo(12,14);path.lineTo(10,22);path.lineTo(18,10);path.lineTo(12,10);path.close();paint.setStyle(android.graphics.Paint.Style.FILL);c.drawPath(path,paint);}
    else if(kind==3){paint.setStyle(android.graphics.Paint.Style.FILL);for(int y=5;y<=19;y+=7)c.drawCircle(12,y,1.6f,paint);}
    else if(kind==4){c.drawRoundRect(6,10,18,21,2,2,paint);c.drawArc(8,3,16,16,180,180,false,paint);c.drawLine(12,14,12,17,paint);}
    else if(kind==5){c.drawCircle(10,10,6.5f,paint);c.drawLine(15,15,21,21,paint);}
    else if(kind==6){paint.setStyle(android.graphics.Paint.Style.FILL);for(int x=5;x<=19;x+=7)for(int y=5;y<=19;y+=7)c.drawCircle(x,y,1.5f,paint);}
    else if(kind==7){c.drawLine(13,4,21,4,paint);c.drawLine(21,4,21,12,paint);c.drawLine(21,4,10,15,paint);c.drawPath(openBox(),paint);}
    c.restore();
}
private android.graphics.Path openBox(){android.graphics.Path p=new android.graphics.Path();p.moveTo(10,5);p.lineTo(4,5);p.lineTo(4,20);p.lineTo(19,20);p.lineTo(19,14);return p;}
}
private final class DistributionBar extends View {
final android.graphics.Paint paint=new android.graphics.Paint(3);int[] values={0,0,0,0};int total=0;
DistributionBar(){super(MainActivity.this);setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);}
void setValues(int[] values,int total){this.values=values.clone();this.total=total;setContentDescription("Distribuição: "+values[0]+" sem restrições, "+values[1]+" otimizados, "+values[2]+" restritos, "+values[3]+" personalizados, "+Math.max(0,total-values[0]-values[1]-values[2]-values[3])+" sem leitura");invalidate();}
@Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);android.graphics.Path clip=new android.graphics.Path();clip.addRoundRect(0,0,getWidth(),getHeight(),getHeight()/2f,getHeight()/2f,android.graphics.Path.Direction.CW);canvas.save();canvas.clipPath(clip);paint.setColor(LINE);canvas.drawRect(0,0,getWidth(),getHeight(),paint);float left=0;for(int i=0;i<4&&total>0;i++){float right=left+getWidth()*(float)values[i]/total;paint.setColor(i==0?0xff00db7c:i==1?0xff00b5ff:i==2?0xffff625b:0xffb6a1d8);canvas.drawRect(left,0,right,getHeight(),paint);left=right;}canvas.restore();}
}

@Override public void onBackPressed(){if(batchRunning){Toast.makeText(this,"Aguarde o lote terminar.",Toast.LENGTH_SHORT).show();return;}super.onBackPressed();}

@Override protected void onDestroy(){
generation++; worker.shutdownNow();updateWorker.shutdownNow();
Shizuku.removeBinderReceivedListener(received);Shizuku.removeBinderDeadListener(dead);Shizuku.removeRequestPermissionResultListener(permission);
try{Shizuku.unbindUserService(serviceArgs,serviceConnection,false);}catch(Exception ignored){}
super.onDestroy();
}
}
