package com.salatiel.batteryguard;
import static org.junit.Assert.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class BatteryGaugeTest {
  @Test public void showsActualReadingAndUnavailableWithoutInventing() {
    BatteryGauge g=new BatteryGauge(RuntimeEnvironment.getApplication());
    g.setLevel(78); assertEquals("78%",g.valueView().getText().toString());
    g.setLevel(-1); assertEquals("—%",g.valueView().getText().toString());
  }
}
