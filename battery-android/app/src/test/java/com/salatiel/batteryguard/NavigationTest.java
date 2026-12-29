package com.salatiel.batteryguard;

import static org.junit.Assert.*;
import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w390dp-h844dp-mdpi")
public class NavigationTest {
    private void tap(View v,float x,float y){long now=android.os.SystemClock.uptimeMillis();MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,x,y,0);MotionEvent up=MotionEvent.obtain(now,now+25,MotionEvent.ACTION_UP,x,y,0);try{v.dispatchTouchEvent(down);v.dispatchTouchEvent(up);Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();}finally{down.recycle();up.recycle();}}
    private View described(View root,String text){if(text.contentEquals(root.getContentDescription()==null?"":root.getContentDescription()))return root;if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++){View found=described(g.getChildAt(i),text);if(found!=null)return found;}}return null;}
    @Test public void touchOnIconsSwitchesTabs(){
        ActivityController<android.app.Activity> controller=Robolectric.buildActivity(android.app.Activity.class).setup(); Context ctx=controller.get();AtomicInteger changes=new AtomicInteger();LinearLayout bar=Appearance.navigation(ctx,true,changes::incrementAndGet); controller.get().setContentView(bar);
        bar.measure(View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(70,View.MeasureSpec.EXACTLY));bar.layout(0,0,390,70);
        android.widget.FrameLayout antivirus=(android.widget.FrameLayout)bar.getChildAt(1);View icon=antivirus.getChildAt(0);assertEquals(1,antivirus.getChildCount());
        tap(antivirus,icon.getLeft()+icon.getWidth()/2f,icon.getTop()+icon.getHeight()/2f);assertEquals(1,changes.get());
        tap(antivirus,antivirus.getWidth()-2,antivirus.getHeight()/2f);assertEquals(2,changes.get());
        assertFalse(antivirus.isSelected());assertEquals("Bateria, aba atual",bar.getChildAt(0).getContentDescription());
        bar.getChildAt(0).performClick();assertEquals(2,changes.get());controller.pause().stop().destroy();
    }
    @Test public void dockHidesOnScrollAndReappearsOnReverseAndTop(){
        View dock=Appearance.navigation(RuntimeEnvironment.getApplication(),true,()->{});Appearance.DockMotion motion=new Appearance.DockMotion(dock);
        motion.onScroll(5,false);assertFalse(motion.hidden);motion.onScroll(8,false);assertTrue(motion.hidden);assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,dock.getImportantForAccessibility());
        motion.onScroll(-13,false);assertFalse(motion.hidden);assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,dock.getImportantForAccessibility());
        motion.onScroll(15,false);assertTrue(motion.hidden);motion.onScroll(0,true);assertFalse(motion.hidden);
    }
    @Test public void securityScrollDrivesDock(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();try{
            View root=c.get().getWindow().getDecorView();root.measure(View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(844,View.MeasureSpec.EXACTLY));root.layout(0,0,390,844);
            View tab=described(root,"Antivírus, aba atual");assertNotNull(tab);View dock=(View)tab.getParent();android.widget.ScrollView scroller=findScroll(root);assertNotNull(scroller);
            scroller.scrollTo(0,100);assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,dock.getImportantForAccessibility());
            scroller.scrollTo(0,0);assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,dock.getImportantForAccessibility());
        }finally{c.pause().stop().destroy();}
    }
    private android.widget.ScrollView findScroll(View v){if(v instanceof android.widget.ScrollView)return (android.widget.ScrollView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){android.widget.ScrollView found=findScroll(g.getChildAt(i));if(found!=null)return found;}}return null;}
    @Test public void batteryListScrollDrivesDock(){
        ActivityController<android.app.Activity> c=Robolectric.buildActivity(android.app.Activity.class).setup();try{
            android.widget.ListView list=new android.widget.ListView(c.get());String[] rows=new String[40];java.util.Arrays.fill(rows,"Item");list.setAdapter(new android.widget.ArrayAdapter<>(c.get(),android.R.layout.simple_list_item_1,rows));
            android.widget.FrameLayout holder=Appearance.wrapWithDock(c.get(),list,true,()->{});c.get().setContentView(holder);
            int w=View.MeasureSpec.makeMeasureSpec(390,View.MeasureSpec.EXACTLY),h=View.MeasureSpec.makeMeasureSpec(400,View.MeasureSpec.EXACTLY);holder.measure(w,h);holder.layout(0,0,390,400);
            View dock=holder.getChildAt(1);Appearance.DockListListener listener=new Appearance.DockListListener(new Appearance.DockMotion(dock));
            listener.onScroll(list,list.getFirstVisiblePosition(),list.getChildCount(),40);
            list.setSelectionFromTop(5,0);list.forceLayout();list.measure(w,h);list.layout(0,0,390,400);listener.onScroll(list,list.getFirstVisiblePosition(),list.getChildCount(),40);
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS,dock.getImportantForAccessibility());
            list.setSelectionFromTop(0,0);list.forceLayout();list.measure(w,h);list.layout(0,0,390,400);listener.onScroll(list,list.getFirstVisiblePosition(),list.getChildCount(),40);
            assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO,dock.getImportantForAccessibility());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void batteryTabOpensAntivirusActivity(){
        RuntimeEnvironment.getApplication().getSharedPreferences("updates",0).edit().putLong("last_check",System.currentTimeMillis()).commit();
        ActivityController<MainActivity> c=Robolectric.buildActivity(MainActivity.class).setup();try{
            View tab=described(c.get().getWindow().getDecorView(),"Antivírus");assertNotNull(tab);tab.performClick();
            android.content.Intent i=Shadows.shadowOf(c.get()).getNextStartedActivity();assertNotNull(i);assertEquals(SecurityActivity.class.getName(),i.getComponent().getClassName());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void antivirusTabReturnsToBatteryAndShowsCurrentSelection(){
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();try{
            View root=c.get().getWindow().getDecorView();View selected=described(root,"Antivírus, aba atual"),battery=described(root,"Bateria");assertNotNull(selected);assertTrue(selected.isSelected());assertNotNull(battery);battery.performClick();assertTrue(c.get().isFinishing());
        }finally{c.pause().stop().destroy();}
    }
    @Test public void leavingDuringScanRequiresConfirmation() throws Exception {
        ActivityController<SecurityActivity> c=Robolectric.buildActivity(SecurityActivity.class).setup();try{
            java.lang.reflect.Method set=SecurityActivity.class.getDeclaredMethod("setScanning",boolean.class);set.setAccessible(true);set.invoke(c.get(),true);
            View battery=described(c.get().getWindow().getDecorView(),"Bateria");assertNotNull(battery);battery.performClick();
            android.app.AlertDialog dialog=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();assertNotNull(dialog);assertTrue(dialog.isShowing());assertFalse(c.get().isFinishing());dialog.dismiss();
            set.invoke(c.get(),false);
        }finally{c.pause().stop().destroy();}
    }
}
