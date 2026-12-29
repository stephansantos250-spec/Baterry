package com.salatiel.batteryguard;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.RadioGroup;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w320dp-h720dp-mdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
public class BatchSelectionTest {
    static Field field(String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
    static void call(MainActivity a,String name)throws Exception{Method m=MainActivity.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(a);}
    static void idle(MainActivity a)throws Exception{((ExecutorService)field("worker").get(a)).submit(()->{}).get(20,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();}
    static Object app(MainActivity a,String pkg,int uid,String state)throws Exception {
        Class<?> c=Class.forName("com.salatiel.batteryguard.MainActivity$App");Constructor<?> ctor=c.getDeclaredConstructor(ApplicationInfo.class,PackageManager.class);ctor.setAccessible(true);
        ApplicationInfo info=new ApplicationInfo();info.packageName=pkg;info.nonLocalizedLabel=pkg;info.uid=uid;info.enabled=true;
        Object app=ctor.newInstance(info,a.getPackageManager());Field m=c.getDeclaredField("mode");m.setAccessible(true);m.set(app,state);return app;
    }
    static class Fake extends IBatteryService.Stub {
        final Map<String,String> state=new HashMap<>();int writes=0,clears=0;
        public String getState(String pkg,int user){return state.getOrDefault(pkg,"ERROR:indisponível");}
        public String setProfile(String pkg,int user,int profile){writes++;state.put(pkg,profile==2?"ignore|0|0":profile==0?"allow|1|0":"allow|0|0");return "OK";}
        public String restoreState(String p,int u,String s){return "ERROR:not used";}public void destroy(){}
    }
    @SuppressWarnings("unchecked")
    static void prepare(MainActivity a,Fake fake,Object... items)throws Exception{
        idle(a);List<Object> apps=(List<Object>)field("apps").get(a);apps.clear();apps.addAll(Arrays.asList(items));field("remote").set(a,fake);field("userId").setInt(a,0);call(a,"refresh");
    }
    static ActivityController<MainActivity> launch(){org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("previous_modes",0).edit().clear().commit();org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("updates",0).edit().putLong("last_check",System.currentTimeMillis()).commit();return Robolectric.buildActivity(MainActivity.class).setup();}
    @Test public void selectionNeedsProfileAndConfirmation()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();f.state.put("org.example.alpha","allow|0|0");Object one=app(a,"org.example.alpha",12001,"allow|0|0");prepare(a,f,one);
            android.widget.BaseAdapter adapter=(android.widget.BaseAdapter)field("adapter").get(a);
            View row=adapter.getView(0,null,new android.widget.LinearLayout(a));CheckBox box=findCheck(row);assertNotNull(box);assertTrue(box.isEnabled());box.performClick();
            View panel=(View)field("batchPanel").get(a);Button apply=(Button)field("batchApply").get(a);assertEquals(View.VISIBLE,panel.getVisibility());assertFalse(apply.isEnabled());
            ((RadioGroup)field("batchChoices").get(a)).check(1002);assertTrue(apply.isEnabled());
            View decor=a.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY));decor.layout(0,0,320,720);
            android.graphics.Bitmap image=android.graphics.Bitmap.createBitmap(320,720,android.graphics.Bitmap.Config.ARGB_8888);decor.draw(new android.graphics.Canvas(image));
            java.io.File preview=new java.io.File("build/ui-previews/batch-320.png");preview.getParentFile().mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(preview)){image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}image.recycle();
            apply.performClick();assertEquals(0,f.writes);
            android.app.AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());dialog.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();assertEquals(0,f.writes);
        }finally{c.pause().stop().destroy();}
    }
    private static CheckBox findCheck(View v){if(v instanceof CheckBox)return(CheckBox)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){CheckBox x=findCheck(g.getChildAt(i));if(x!=null)return x;}}return null;}
    @Test @SuppressWarnings("unchecked") public void batchSavesOriginalAndSkipsFixedExemption()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();f.state.put("org.example.alpha","allow|0|0");f.state.put("org.example.fixed","allow|0|1");
            Object one=app(a,"org.example.alpha",12001,"allow|0|0"),fixed=app(a,"org.example.fixed",12002,"allow|0|1");prepare(a,f,one,fixed);
            Set<String> selected=(Set<String>)field("selectedPackages").get(a);selected.add("org.example.alpha");selected.add("org.example.fixed");call(a,"refresh");((RadioGroup)field("batchChoices").get(a)).check(1001);
            ((Button)field("batchApply").get(a)).performClick();assertEquals(0,f.writes);
            ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();idle(a);
            assertEquals(1,f.writes);assertEquals("allow|0|0",f.state.get("org.example.alpha"));assertEquals("allow|0|1",f.state.get("org.example.fixed"));
            assertEquals("allow|0|0",a.getSharedPreferences("previous_modes",0).getString("original:0:org.example.alpha",null));
            assertFalse(a.getSharedPreferences("previous_modes",0).contains("original:0:org.example.fixed"));
            assertFalse(selected.contains("org.example.alpha"));assertTrue(selected.contains("org.example.fixed"));
        }finally{c.pause().stop().destroy();}
    }
    @Test public void protectedAppCannotBeSelected()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();Object system=app(a,"com.android.systemui",1000,"allow|0|0");prepare(a,f,system);field("appKind").setInt(a,2);call(a,"refresh");
            android.widget.BaseAdapter adapter=(android.widget.BaseAdapter)field("adapter").get(a);CheckBox box=findCheck(adapter.getView(0,null,new android.widget.LinearLayout(a)));assertNotNull(box);assertFalse(box.isEnabled());
        }finally{c.pause().stop().destroy();}
    }
    private static View described(View v,String text){if(text.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View found=described(g.getChildAt(i),text);if(found!=null)return found;}}return null;}
    @Test @SuppressWarnings("unchecked") public void learnMoreExplainsAllModesWithoutChangingSettings()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake fake=new Fake();Object one=app(a,"org.example.alpha",12001,"allow|0|0");fake.state.put("org.example.alpha","allow|0|0");prepare(a,fake,one);
            ((Set<String>)field("selectedPackages").get(a)).add("org.example.alpha");call(a,"refresh");
            View panel=(View)field("batchPanel").get(a);
            for(String label:new String[]{"Sem restrições","Otimizado","Restrito"}){
                View learn=described(panel,"Saiba mais sobre "+label);assertNotNull(learn);learn.performClick();
                android.app.AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());
                android.widget.TextView detail=dialog.findViewById(android.R.id.message);assertNotNull(detail);String text=detail.getText().toString();
                assertTrue(text.contains("O que faz"));assertTrue(text.contains("Quando age"));assertTrue(text.contains("Cuidados"));assertTrue(text.contains("Como desfazer"));
                dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();assertEquals(0,fake.writes);
            }
        }finally{c.pause().stop().destroy();}
    }
    @Test @SuppressWarnings("unchecked") public void recycledRowsDoNotMoveSelectionsBetweenApps()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();f.state.put("org.example.alpha","allow|0|0");f.state.put("org.example.beta","ignore|0|0");
            Object alpha=app(a,"org.example.alpha",12001,"allow|0|0"),beta=app(a,"org.example.beta",12002,"ignore|0|0");prepare(a,f,alpha,beta);
            android.widget.BaseAdapter adapter=(android.widget.BaseAdapter)field("adapter").get(a);android.widget.LinearLayout parent=new android.widget.LinearLayout(a);
            View first=adapter.getView(0,null,parent);findCheck(first).performClick();Set<String> selected=(Set<String>)field("selectedPackages").get(a);assertTrue(selected.contains("org.example.alpha"));
            View reused=adapter.getView(1,first,parent);assertSame(first,reused);assertFalse(findCheck(reused).isChecked());assertTrue(selected.contains("org.example.alpha"));
            assertNotNull(described(reused,"Selecionar org.example.beta para alteração em lote"));findCheck(reused).performClick();assertTrue(selected.contains("org.example.beta"));
            adapter.getView(0,reused,parent);assertTrue(findCheck(reused).isChecked());findCheck(reused).performClick();assertFalse(selected.contains("org.example.alpha"));assertTrue(selected.contains("org.example.beta"));
        }finally{c.pause().stop().destroy();}
    }
    @Test @SuppressWarnings("unchecked") public void scanBatchesApplyEveryResultAndPreserveErrors()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();ArrayList<Object> rows=new ArrayList<>();
            for(int i=0;i<11;i++){String pkg="org.example.app"+i;rows.add(app(a,pkg,12001+i,"unknown"));if(i!=7)f.state.put(pkg,i%2==0?"allow|0|0":"ignore|0|0");}
            prepare(a,f,rows.toArray());call(a,"scan");idle(a);
            Field mode=rows.get(0).getClass().getDeclaredField("mode");mode.setAccessible(true);
            for(int i=0;i<11;i++){String value=(String)mode.get(rows.get(i));assertEquals(i==7?"ERROR:indisponível":(i%2==0?"allow|0|0":"ignore|0|0"),value);}
            assertFalse(field("busy").getBoolean(a));assertFalse(field("scanning").getBoolean(a));
        }finally{c.pause().stop().destroy();}
    }

    @Test @SuppressWarnings("unchecked") public void restrictedBatchConfirmsAndOnlySetsProfile()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();f.state.put("org.example.alpha","allow|0|0");f.state.put("org.example.beta","allow|0|0");
            Object one=app(a,"org.example.alpha",12001,"allow|0|0"),two=app(a,"org.example.beta",12002,"allow|0|0");prepare(a,f,one,two);
            Set<String> selected=(Set<String>)field("selectedPackages").get(a);selected.add("org.example.alpha");selected.add("org.example.beta");call(a,"refresh");
            ((RadioGroup)field("batchChoices").get(a)).check(1002);((Button)field("batchApply").get(a)).performClick();
            android.app.AlertDialog review=ShadowAlertDialog.getLatestAlertDialog();
            String text=((android.widget.TextView)review.findViewById(android.R.id.message)).getText().toString();
            assertTrue(text.contains("org.example.alpha"));assertTrue(text.contains("org.example.beta"));assertTrue(text.contains("não apaga dados"));assertEquals(0,f.writes);
            review.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick();idle(a);
            for(Method method:IBatteryService.class.getDeclaredMethods())assertNotEquals("restrictAndClear",method.getName());
            assertEquals(0,f.clears);assertEquals(2,f.writes);assertEquals("ignore|0|0",f.state.get("org.example.alpha"));assertEquals("ignore|0|0",f.state.get("org.example.beta"));
        }finally{c.pause().stop().destroy();}
    }
    @Test @SuppressWarnings("unchecked") public void cancelRestrictedDoesNotChangeProfile()throws Exception{
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=c.get();Fake f=new Fake();f.state.put("org.example.alpha","allow|0|0");Object one=app(a,"org.example.alpha",12001,"allow|0|0");prepare(a,f,one);
            ((Set<String>)field("selectedPackages").get(a)).add("org.example.alpha");call(a,"refresh");((RadioGroup)field("batchChoices").get(a)).check(1002);
            ((Button)field("batchApply").get(a)).performClick();ShadowAlertDialog.getLatestAlertDialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();idle(a);
            assertEquals(0,f.clears);assertEquals(0,f.writes);
        }finally{c.pause().stop().destroy();}
    }
}
