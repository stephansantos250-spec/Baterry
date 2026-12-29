package com.salatiel.batteryguard;

import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UiReferenceTest {
    private ActivityController<MainActivity> launch(){org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("previous_modes",0).edit().clear().commit();org.robolectric.RuntimeEnvironment.getApplication().getSharedPreferences("updates",0).edit().clear().putLong("last_check",System.currentTimeMillis()).commit();return Robolectric.buildActivity(MainActivity.class).setup();}
    private static Field field(String name)throws Exception {Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
    private static void call(MainActivity a,String name)throws Exception {Method m=MainActivity.class.getDeclaredMethod(name);m.setAccessible(true);m.invoke(a);}
    @SuppressWarnings("unchecked")
    private MainActivity prepare(ActivityController<MainActivity> controller,boolean connected)throws Exception {
        MainActivity a=controller.get();
        ((ExecutorService)field("worker").get(a)).submit(()->{}).get(15,TimeUnit.SECONDS);
        shadowOf(Looper.getMainLooper()).idle();
        ArrayList<Object> apps=(ArrayList<Object>)field("apps").get(a);apps.clear();
        Class<?> appClass=Class.forName("com.salatiel.batteryguard.MainActivity$App");
        Constructor<?> ctor=appClass.getDeclaredConstructor(ApplicationInfo.class,PackageManager.class);ctor.setAccessible(true);
        Field mode=appClass.getDeclaredField("mode");mode.setAccessible(true);
        String[] names={"Bloqueador de Spam","Leitor de livros","Editor de fotos"};
        String[] pkgs={"spam.blocker","com.example.reader","com.example.photos"};
        String[] states={"allow|0|0","allow|1|0","ignore|0|0"};
        for(int i=0;i<names.length;i++) {ApplicationInfo info=new ApplicationInfo();info.packageName=pkgs[i];info.nonLocalizedLabel=names[i];info.uid=11000+i;info.enabled=true;Object app=ctor.newInstance(info,a.getPackageManager());mode.set(app,connected?states[i]:"unknown");apps.add(app);}
        if(connected)field("remote").set(a,new IBatteryService.Stub(){public String getState(String pkg,int user){return "allow|0|0";}public String setProfile(String p,int u,int profile){return "ERROR:Preview only";}public String restoreState(String p,int u,String saved){return "ERROR:Preview only";}public void destroy(){}});
        call(a,"updateConnection");call(a,"refresh");shadowOf(Looper.getMainLooper()).idle();return a;
    }
    private void capture(MainActivity a,String name,int width,int height)throws Exception {
        View decor=a.getWindow().getDecorView();decor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));decor.layout(0,0,width,height);
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);decor.draw(new Canvas(bitmap));
        File output=new File("build/ui-previews");output.mkdirs();try(FileOutputStream stream=new FileOutputStream(new File(output,name))){assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,stream));}bitmap.recycle();
        assertEquals(width,decor.getWidth());assertEquals(height,decor.getHeight());
    }
    private android.widget.TextView namedText(View v,String name){if(v instanceof android.widget.TextView&&((android.widget.TextView)v).getText().toString().equals(name))return(android.widget.TextView)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){android.widget.TextView found=namedText(g.getChildAt(i),name);if(found!=null)return found;}}return null;}
    private EditText search(View v){if(v instanceof EditText)return(EditText)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText found=search(g.getChildAt(i));if(found!=null)return found;}}return null;}
    private Object fixture(MainActivity a,String name,String pkg,int flags,int uid)throws Exception {
        Class<?> type=Class.forName("com.salatiel.batteryguard.MainActivity$App");Constructor<?> ctor=type.getDeclaredConstructor(ApplicationInfo.class,PackageManager.class);ctor.setAccessible(true);
        ApplicationInfo info=new ApplicationInfo();info.packageName=pkg;info.nonLocalizedLabel=name;info.flags=flags;info.uid=uid;info.enabled=true;
        Object app=ctor.newInstance(info,a.getPackageManager());Field mode=type.getDeclaredField("mode");mode.setAccessible(true);mode.set(app,"allow|0|0");return app;
    }
    private android.widget.ListView list(View v){if(v instanceof android.widget.ListView)return(android.widget.ListView)v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){android.widget.ListView found=list(g.getChildAt(i));if(found!=null)return found;}}return null;}
    private View described(View v,String value){if(value.contentEquals(v.getContentDescription()==null?"":v.getContentDescription()))return v;if(v instanceof android.view.ViewGroup){android.view.ViewGroup g=(android.view.ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View found=described(g.getChildAt(i),value);if(found!=null)return found;}}return null;}
    private void idleWorker(MainActivity a)throws Exception{((ExecutorService)field("worker").get(a)).submit(()->{}).get(15,TimeUnit.SECONDS);shadowOf(Looper.getMainLooper()).idle();}
    @Test @SuppressWarnings("unchecked") public void appTypesAndProtectedSystemRow()throws Exception {
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=prepare(c,true);List<Object> apps=(List<Object>)field("apps").get(a);
            apps.add(fixture(a,"Notas do sistema","com.vendor.notes",ApplicationInfo.FLAG_SYSTEM,13000));
            apps.add(fixture(a,"Interface do sistema","com.android.systemui",ApplicationInfo.FLAG_SYSTEM,1000));call(a,"refresh");
            assertEquals(3,((List<?>)field("shown").get(a)).size());
            List<View> types=(List<View>)field("typeButtons").get(a);types.get(1).performClick();idleWorker(a);
            assertEquals(2,((List<?>)field("shown").get(a)).size());capture(a,"type-system-390.png",390,844);
            android.widget.ListView list=list(a.getWindow().getDecorView());assertNotNull(list);list.setSelection(2);capture(a,"type-protected-390.png",390,844);
            View restrict=described(a.getWindow().getDecorView(),"Restrito para Interface do sistema");assertNotNull(restrict);assertFalse(restrict.isEnabled());
            list.setSelection(0);types.get(2).performClick();idleWorker(a);assertEquals(5,((List<?>)field("shown").get(a)).size());
            capture(a,"type-all-320.png",320,720);assertEquals(2,a.getSharedPreferences("previous_modes",0).getInt("app_kind",-1));
        }finally{c.pause().stop().destroy();}
    }
    @Test public void connectedReferenceAndFilters()throws Exception {
        ActivityController<MainActivity> c=launch();
        try {MainActivity a=prepare(c,true);capture(a,"connected-390.png",390,844);
            assertEquals(3,((List<?>)field("shown").get(a)).size());
            @SuppressWarnings("unchecked") List<View> filters=(List<View>)field("filterButtons").get(a);filters.get(2).performClick();assertEquals(1,((List<?>)field("shown").get(a)).size());
            filters.get(0).performClick();EditText search=search(a.getWindow().getDecorView());assertNotNull(search);search.setText("spam");assertEquals(1,((List<?>)field("shown").get(a)).size());
        } finally{c.pause().stop().destroy();}
    }
    @Test @Config(qualifiers="w320dp-h720dp-mdpi") public void narrowReference()throws Exception {
        ActivityController<MainActivity> c=launch();try{MainActivity a=prepare(c,true);capture(a,"connected-320.png",320,720);android.widget.TextView optimized=namedText(a.getWindow().getDecorView(),"Otimizado");assertNotNull(optimized);assertEquals(1,optimized.getLayout().getLineCount());}finally{c.pause().stop().destroy();}
    }
    @Test public void updateNoticeAndAction()throws Exception {
        ActivityController<MainActivity> c=launch();try{
            MainActivity a=prepare(c,true);
            field("availableUpdate").set(a,new UpdateInfo(23,"0.21.0",28,"Battery-Mode-Checker.apk","https://github.com/stephansantos250-spec/Baterry/releases/download/v0.17.0/Battery-Mode-Checker.apk","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",10));
            call(a,"showAvailableUpdate");capture(a,"update-390.png",390,844);assertNotNull(namedText(a.getWindow().getDecorView(),"Atualizar"));assertEquals(View.VISIBLE,((View)field("updateCard").get(a)).getVisibility());
            capture(a,"update-320.png",320,720);
        }finally{c.pause().stop().destroy();}
    }
    @Test public void emptySearchState()throws Exception {
        ActivityController<MainActivity> c=launch();try{MainActivity a=prepare(c,true);capture(a,"empty-390.png",390,844);search(a.getWindow().getDecorView()).setText("no-such-app");capture(a,"empty-390.png",390,844);assertEquals(0,((List<?>)field("shown").get(a)).size());}finally{c.pause().stop().destroy();}
    }
    @Test public void disconnectedState()throws Exception {
        ActivityController<MainActivity> c=launch();try{MainActivity a=prepare(c,false);capture(a,"disconnected-390.png",390,844);}finally{c.pause().stop().destroy();}
    }
}
