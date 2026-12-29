package com.salatiel.batteryguard;
import org.junit.Test;
import static org.junit.Assert.*;
public class BatteryStateTest {
    @Test public void roundTrip(){assertEquals("default|1|0",BatteryState.decode("default|1|0").encode());}
    @Test public void unrestricted(){assertEquals(0,new BatteryState("allow",true,false).profile());}
    @Test public void systemUnrestricted(){assertEquals(0,new BatteryState("default",false,true).profile());}
    @Test public void optimized(){assertEquals(1,new BatteryState("default",false,false).profile());}
    @Test public void restricted(){assertEquals(2,new BatteryState("ignore",false,false).profile());}
    @Test public void denyRestricted(){assertEquals(2,new BatteryState("deny",false,false).profile());}
    @Test public void mixedNotMisclassified(){assertEquals(3,new BatteryState("ignore",true,false).profile());}
    @Test public void foregroundCustom(){assertEquals(3,new BatteryState("foreground",false,false).profile());}
    @Test public void unrestrictedTarget(){assertEquals("allow|1|0",new BatteryState("ignore",false,false).target(0).encode());}
    @Test public void optimizedTarget(){assertEquals("allow|0|0",new BatteryState("allow",true,false).target(1).encode());}
    @Test public void restrictedTarget(){assertEquals("ignore|0|0",new BatteryState("allow",true,false).target(2).encode());}
    @Test(expected=IllegalStateException.class) public void systemCannotBeRestricted(){new BatteryState("allow",false,true).target(2);}
    @Test(expected=IllegalStateException.class) public void systemCannotBeOptimized(){new BatteryState("allow",false,true).target(1);}
    @Test(expected=IllegalArgumentException.class) public void invalidProfile(){new BatteryState("allow",false,false).target(99);}
    @Test(expected=IllegalArgumentException.class) public void invalidSnapshot(){BatteryState.decode("allow|true|0");}
    @Test(expected=IllegalArgumentException.class) public void unknownOp(){BatteryState.decode("other|0|0");}
    @Test public void whitelistUser(){boolean[] s=BatteryState.whitelist("system,android,1000\nuser,com.example.app,10234\n","com.example.app");assertTrue(s[0]);assertFalse(s[1]);}
    @Test public void whitelistSystem(){boolean[] s=BatteryState.whitelist("system,com.example.app,10234\nuser,com.example.app,10234\n","com.example.app");assertTrue(s[0]);assertTrue(s[1]);}
    @Test public void partialWhitelistNotFull(){boolean[] s=BatteryState.whitelist("system-excidle,com.example.app,10234\n","com.example.app");assertFalse(s[0]);assertFalse(s[1]);}
    @Test public void packageExactMatch(){boolean[] s=BatteryState.whitelist("user,com.example.application,10234\n","com.example.app");assertFalse(s[0]);}
    @Test(expected=IllegalArgumentException.class) public void badWhitelist(){BatteryState.whitelist("Permission denied","com.example.app");}
    @Test public void legacyMigration(){assertEquals("default|0|0",BatteryState.migrateBaseline("default",new BatteryState("allow",false,false)).encode());}
    @Test public void fullBaselinePreserved(){assertEquals("ignore|0|0",BatteryState.migrateBaseline("ignore|0|0",new BatteryState("allow",true,false)).encode());}
}
