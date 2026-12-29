package com.salatiel.batteryguard;
import static org.junit.Assert.*;
import android.content.Intent;
import android.os.BatteryManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,qualifiers="w390dp-h844dp-mdpi")
public class BatteryHomeActivityTest {
    private boolean has(View v,String text){if(v instanceof TextView && text.equals(((TextView)v).getText().toString()))return true;if(v instanceof ViewGroup){ViewGroup p=(ViewGroup)v;for(int i=0;i<p.getChildCount();i++)if(has(p.getChildAt(i),text))return true;}return false;}
    @Test public void dashboardShowsRealBatteryDataAndNoSecurityTab() throws Exception {
        ActivityController<BatteryHomeActivity> c=Robolectric.buildActivity(BatteryHomeActivity.class).setup();try{
            Intent battery=new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL,78).putExtra(BatteryManager.EXTRA_SCALE,100).putExtra(BatteryManager.EXTRA_TEMPERATURE,314).putExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_CHARGING);
            java.lang.reflect.Method m=BatteryHomeActivity.class.getDeclaredMethod("renderBattery",Intent.class);m.setAccessible(true);m.invoke(c.get(),battery);
            View root=c.get().getWindow().getDecorView();assertTrue(has(root,"78%"));assertTrue(has(root,"Informações do telefone"));assertFalse(has(root,"Antivírus"));assertTrue(has(root,"Indisponível"));
        }finally{c.pause().stop().destroy();}
    }
    @Test public void invalidBatteryScaleDoesNotInventValue() throws Exception {
        ActivityController<BatteryHomeActivity> c=Robolectric.buildActivity(BatteryHomeActivity.class).setup();try{
            Intent battery=new Intent(Intent.ACTION_BATTERY_CHANGED).putExtra(BatteryManager.EXTRA_LEVEL,50).putExtra(BatteryManager.EXTRA_SCALE,0);
            java.lang.reflect.Method m=BatteryHomeActivity.class.getDeclaredMethod("renderBattery",Intent.class);m.setAccessible(true);m.invoke(c.get(),battery);
            assertTrue(has(c.get().getWindow().getDecorView(),"—%"));
        }finally{c.pause().stop().destroy();}
    }
}
