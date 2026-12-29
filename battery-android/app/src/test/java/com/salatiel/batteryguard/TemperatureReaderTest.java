package com.salatiel.batteryguard;
import org.junit.Test;
import static org.junit.Assert.*;
public class TemperatureReaderTest {
 @Test public void decodesMillidegreesAndDegrees(){assertEquals(42.5,TemperatureReader.parseCelsius("42500"),0.001);assertEquals(42.5,TemperatureReader.parseCelsius("42.5"),0.001);}
 @Test public void rejectsInvalidValues(){assertNull(TemperatureReader.parseCelsius("not a number"));assertNull(TemperatureReader.parseCelsius("99999999"));assertNull(TemperatureReader.parseCelsius("NaN"));assertNull(TemperatureReader.parseCelsius(null));}
 @Test public void onlyUsesIdentifiedCpuOrGpuSensors(){assertEquals(1,TemperatureReader.kind("cpu-thermal"));assertEquals(2,TemperatureReader.kind("GPU"));assertEquals(0,TemperatureReader.kind("soc"));assertEquals(0,TemperatureReader.kind("cpu-gpu"));}
}
