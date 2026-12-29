package com.salatiel.batteryguard;

import static org.junit.Assert.*;
import android.content.Context;
import java.io.InputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class OrbAnimationTest {
    @Test public void animationRunsWhenSecurityIsVisibleEvenWithoutScan(){
        assertTrue(SecurityActivity.shouldAnimateOrb(true,true,true,true,true));
        assertTrue(SecurityActivity.shouldAnimateOrb(false,true,true,true,true));
        assertTrue(SecurityActivity.shouldAnimateOrb(true,false,true,true,true));
        assertTrue(SecurityActivity.shouldAnimateOrb(false,false,true,true,true));
        assertFalse(SecurityActivity.shouldAnimateOrb(true,true,false,true,true));
        assertFalse(SecurityActivity.shouldAnimateOrb(true,true,true,false,true));
        assertFalse(SecurityActivity.shouldAnimateOrb(true,true,true,true,false));
    }
    @Test public void scanStatePausesInBackgroundAndClearsAfterCompletion()throws Exception{
        org.robolectric.android.controller.ActivityController<SecurityActivity> c=org.robolectric.Robolectric.buildActivity(SecurityActivity.class).setup();
        try{
            SecurityActivity a=c.get();java.lang.reflect.Field visual=SecurityActivity.class.getDeclaredField("visualScan"),resumed=SecurityActivity.class.getDeclaredField("activityResumed");visual.setAccessible(true);resumed.setAccessible(true);
            java.lang.reflect.Method scan=SecurityActivity.class.getDeclaredMethod("setScanning",boolean.class);scan.setAccessible(true);
            assertTrue(resumed.getBoolean(a));visual.setBoolean(a,true);scan.invoke(a,true);assertTrue(visual.getBoolean(a));
            c.pause();assertFalse(resumed.getBoolean(a));c.resume();assertTrue(resumed.getBoolean(a));
            scan.invoke(a,false);assertFalse(visual.getBoolean(a));
        }finally{c.pause().stop().destroy();}
    }
    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) public void enteringSecurityStartsAnimatedImageWithoutScan()throws Exception{
        org.robolectric.android.controller.ActivityController<SecurityActivity> c=org.robolectric.Robolectric.buildActivity(SecurityActivity.class).setup();try{SecurityActivity a=c.get();android.view.View root=a.getWindow().getDecorView();root.measure(android.view.View.MeasureSpec.makeMeasureSpec(390,android.view.View.MeasureSpec.EXACTLY),android.view.View.MeasureSpec.makeMeasureSpec(844,android.view.View.MeasureSpec.EXACTLY));root.layout(0,0,390,844);java.lang.reflect.Method update=SecurityActivity.class.getDeclaredMethod("updateOrbAnimation");update.setAccessible(true);update.invoke(a);java.lang.reflect.Field image=SecurityActivity.class.getDeclaredField("heroImage");image.setAccessible(true);android.graphics.drawable.Drawable d=((android.widget.ImageView)image.get(a)).getDrawable();assertTrue("Animated image should load after entering without scan",d instanceof android.graphics.drawable.AnimatedImageDrawable);}finally{c.pause().stop().destroy();}}
    @Test public void animatedWebpResourceIsPresent()throws Exception{
        Context c=RuntimeEnvironment.getApplication();try(InputStream in=c.getResources().openRawResource(R.raw.security_orb_scan)){
            byte[] header=new byte[12];assertEquals(12,in.read(header));assertEquals("RIFF",new String(header,0,4,java.nio.charset.StandardCharsets.US_ASCII));assertEquals("WEBP",new String(header,8,4,java.nio.charset.StandardCharsets.US_ASCII));
        }
    }
}
