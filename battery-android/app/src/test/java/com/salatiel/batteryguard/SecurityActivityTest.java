package com.salatiel.batteryguard;

import static org.junit.Assert.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.File;
import java.nio.file.Files;
import java.lang.reflect.Method;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SecurityActivityTest {
    private boolean contains(View v,String text) {
        if(v instanceof TextView && ((TextView)v).getText().toString().contains(text))return true;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;}
        return false;
    }
    @Test public void screenHasLocalScannerAndClearLimitations() {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {View view=c.get().getWindow().getDecorView();assertTrue(contains(view,"Não verificado"));assertTrue(contains(view,"Limpeza"));
            view.measure(View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(844,View.MeasureSpec.EXACTLY));view.layout(0,0,390,844);
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(390,844,android.graphics.Bitmap.Config.ARGB_8888);view.draw(new android.graphics.Canvas(bitmap));
            File output=new File("build/ui-previews/security-390.png");output.getParentFile().mkdirs();try(java.io.FileOutputStream out=new java.io.FileOutputStream(output)){assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}bitmap.recycle();
        }catch(Exception e){throw new AssertionError(e);}finally{c.pause().stop().destroy();}
    }
    @Test public void cleanupPreservesUpdatesAndDoesNotFollowSymlinks() throws Exception {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {
            File root=Files.createTempDirectory("cache-test").toFile();File updates=new File(root,"updates");assertTrue(updates.mkdir());
            File apk=new File(updates,"update.apk");Files.write(apk.toPath(),new byte[]{1,2,3});
            File temp=new File(root,"temp.tmp");Files.write(temp.toPath(),new byte[]{1,2});
            File outside=Files.createTempDirectory("outside-cache").toFile();File saved=new File(outside,"saved");Files.write(saved.toPath(),new byte[]{4});
            Files.createSymbolicLink(new File(root,"link").toPath(),outside.toPath());
            Method m=SecurityActivity.class.getDeclaredMethod("countOrDelete",File.class,boolean.class,boolean.class);m.setAccessible(true);
            assertEquals(2L,m.invoke(c.get(),root,false,true));assertEquals(2L,m.invoke(c.get(),root,true,true));
            assertFalse(temp.exists());assertTrue(apk.exists());assertTrue(saved.exists());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void themePreferencePersists(){
        android.content.Context context=org.robolectric.RuntimeEnvironment.getApplication();context.getSharedPreferences("appearance",0).edit().putBoolean("glass",true).commit();
        assertTrue(Appearance.isGlass(context));context.getSharedPreferences("appearance",0).edit().clear().commit();assertFalse(Appearance.isGlass(context));
    }
    @Test @Config(qualifiers="w320dp-h720dp-mdpi") public void glassOnNarrowScreen() throws Exception {
        android.content.Context ctx=org.robolectric.RuntimeEnvironment.getApplication();ctx.getSharedPreferences("appearance",0).edit().putBoolean("glass",true).commit();
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {View v=c.get().getWindow().getDecorView();v.measure(View.MeasureSpec.makeMeasureSpec(320,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY));v.layout(0,0,320,720);
            assertTrue(contains(v,"Verificar segurança"));android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(320,720,android.graphics.Bitmap.Config.ARGB_8888);v.draw(new android.graphics.Canvas(b));
            File out=new File("build/ui-previews/security-glass-320.png");out.getParentFile().mkdirs();try(java.io.FileOutputStream f=new java.io.FileOutputStream(out)){assertTrue(b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,f));}b.recycle();
        }finally{c.pause().stop().destroy();ctx.getSharedPreferences("appearance",0).edit().clear().commit();}
    }

    @Test public void packagedResearchSignaturesAreLoaded() throws Exception {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {java.lang.reflect.Method m=SecurityActivity.class.getDeclaredMethod("signatures");m.setAccessible(true);
            @SuppressWarnings("unchecked") java.util.Map<String,String> signatures=(java.util.Map<String,String>)m.invoke(c.get());
            assertEquals(839,signatures.size());assertTrue(signatures.containsKey(ScanEngine.EICAR));
            long count=signatures.values().stream().filter(v->v.startsWith("Indicador histórico MH-100K")).count();assertEquals(835,count);
        } finally {c.pause().stop().destroy();}
    }

    private TextView findText(View v,String exact){
        if(v instanceof TextView && exact.contentEquals(((TextView)v).getText()))return (TextView)v;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){TextView found=findText(group.getChildAt(i),exact);if(found!=null)return found;}}
        return null;
    }
    @Test public void fileCardOpensAndroidDocumentPicker(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {TextView b=findText(c.get().getWindow().getDecorView(),"Verificar arquivo");assertNotNull(b);((View)b.getParent()).performClick();
            android.content.Intent launched=org.robolectric.Shadows.shadowOf(c.get()).getNextStartedActivity();
            assertNotNull(launched);assertEquals(android.content.Intent.ACTION_OPEN_DOCUMENT,launched.getAction());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void scanControlsShowBusyState() throws Exception {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {java.lang.reflect.Method set=SecurityActivity.class.getDeclaredMethod("setScanning",boolean.class);set.setAccessible(true);
            View root=c.get().getWindow().getDecorView();java.lang.reflect.Field field=SecurityActivity.class.getDeclaredField("scanApps");field.setAccessible(true);View scan=(View)field.get(c.get());TextView cancel=findText(root,"Cancelar varredura");
            assertNotNull(scan);assertNotNull(cancel);set.invoke(c.get(),true);assertFalse(scan.isEnabled());assertEquals(View.VISIBLE,cancel.getVisibility());
            set.invoke(c.get(),false);assertTrue(scan.isEnabled());assertEquals(View.GONE,cancel.getVisibility());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void batteryCardOpensSystemBatterySettings(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {TextView b=findText(c.get().getWindow().getDecorView(),"Bateria");assertNotNull(b);((View)b.getParent()).performClick();
            android.content.Intent i=org.robolectric.Shadows.shadowOf(c.get()).getNextStartedActivity();assertNotNull(i);
            assertEquals(android.content.Intent.ACTION_POWER_USAGE_SUMMARY,i.getAction());assertNull(i.getComponent());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void cleaningOpensDedicatedScreen(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {TextView b=findText(c.get().getWindow().getDecorView(),"Limpeza");assertNotNull(b);((View)b.getParent()).performClick();
            android.content.Intent i=org.robolectric.Shadows.shadowOf(c.get()).getNextStartedActivity();assertNotNull(i);assertEquals("clean",i.getStringExtra("mode"));
        }finally{c.pause().stop().destroy();}
    }

    @Test public void initialSphereAndResultDetailsDoNotInventAScore(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try {View root=c.get().getWindow().getDecorView();assertNotNull(findText(root,"—"));assertNotNull(findText(root,"Não verificado"));
            TextView status=findText(root,"Nenhuma verificação nesta sessão");assertNotNull(status);((View)status.getParent()).performClick();
            android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());
            assertTrue(contains(dialog.getWindow().getDecorView(),"ausência de achados não garante segurança"));dialog.dismiss();
        } finally {c.pause().stop().destroy();}
    }

    @Test public void scanScreenReportsActualProgressAndHonestLimits() throws Exception {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();
        try{SecurityActivity a=c.get();Method set=SecurityActivity.class.getDeclaredMethod("setScanning",boolean.class);set.setAccessible(true);set.invoke(a,true);Method show=SecurityActivity.class.getDeclaredMethod("showScanScreen");show.setAccessible(true);show.invoke(a);
            Method progress=SecurityActivity.class.getDeclaredMethod("scanProgress",int.class,int.class,String.class);progress.setAccessible(true);progress.invoke(a,2,5,"Aplicativo");View root=a.getWindow().getDecorView();assertNotNull(findText(root,"40%"));assertNotNull(findText(root,"Apps processados: 2 / 5"));assertNotNull(findText(root,"Ambiente de pagamentos"));assertNotNull(findText(root,"Não verificado"));
            root.measure(View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(844,View.MeasureSpec.EXACTLY));root.layout(0,0,390,844);android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(390,844,android.graphics.Bitmap.Config.ARGB_8888);root.draw(new android.graphics.Canvas(b));File out=new File("build/ui-previews/security-scan.png");out.getParentFile().mkdirs();try(java.io.FileOutputStream f=new java.io.FileOutputStream(out)){assertTrue(b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,f));}b.recycle();
            Method finish=SecurityActivity.class.getDeclaredMethod("finishScanScreen",String.class,int.class,int.class,boolean.class);finish.setAccessible(true);finish.invoke(a,"Erro de leitura",2,5,false);assertNotNull(findText(root,"Verificação parcial"));assertNull(findText(root,"100%"));root.measure(View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(844,View.MeasureSpec.EXACTLY));root.layout(0,0,390,844);android.graphics.Bitmap result=android.graphics.Bitmap.createBitmap(390,844,android.graphics.Bitmap.Config.ARGB_8888);root.draw(new android.graphics.Canvas(result));try(java.io.FileOutputStream f=new java.io.FileOutputStream(new File("build/ui-previews/security-result.png"))){assertTrue(result.compress(android.graphics.Bitmap.CompressFormat.PNG,100,f));}result.recycle();
        }finally{c.pause().stop().destroy();}
    }
}
