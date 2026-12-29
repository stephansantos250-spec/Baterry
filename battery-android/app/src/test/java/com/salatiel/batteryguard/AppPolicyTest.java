package com.salatiel.batteryguard;
import org.junit.Test;
import static org.junit.Assert.*;
public class AppPolicyTest {
    @Test public void systemFlag(){assertTrue(AppPolicy.system(1));}
    @Test public void updatedSystemFlag(){assertTrue(AppPolicy.system(128));}
    @Test public void installedFlag(){assertFalse(AppPolicy.system(4));}
    @Test public void installedScope(){assertTrue(AppPolicy.matches(0,false));assertFalse(AppPolicy.matches(0,true));}
    @Test public void systemScope(){assertTrue(AppPolicy.matches(1,true));assertFalse(AppPolicy.matches(1,false));}
    @Test public void allScope(){assertTrue(AppPolicy.matches(2,true));assertTrue(AppPolicy.matches(2,false));}
    @Test public void normalAppWritable(){assertNull(AppPolicy.reason("com.example.notes",12000,1,true,false));}
    @Test public void ordinaryPreinstalledNotBlanketBlocked(){assertNull(AppPolicy.reason("com.vendor.notes",13000,1,true,false));}
    @Test public void coreNameBlocked(){assertNotNull(AppPolicy.hardReason("com.android.systemui",12000,1));}
    @Test public void ownAppBlocked(){assertNotNull(AppPolicy.hardReason("com.salatiel.batteryguard",12000,1));}
    @Test public void shizukuBlocked(){assertNotNull(AppPolicy.hardReason("moe.shizuku.privileged.api",12000,1));}
    @Test public void reservedUidBlocked(){assertNotNull(AppPolicy.hardReason("com.vendor.essential",1000,1));}
    @Test public void userOffsetUidChecked(){assertNotNull(AppPolicy.hardReason("com.vendor.essential",101000,1));}
    @Test public void negativeUidBlocked(){assertNotNull(AppPolicy.hardReason("com.example.unknown",-1,1));}
    @Test public void sharedUidBlocked(){assertNotNull(AppPolicy.hardReason("com.example.shared",12000,2));}
    @Test public void contentProviderBlocked(){assertNotNull(AppPolicy.hardReason("com.android.providers.media",12000,1));}
    @Test public void permissionControllerBlocked(){assertNotNull(AppPolicy.hardReason("com.vendor.permissioncontroller",12000,1));}
    @Test public void defaultRoleBlocked(){assertNotNull(AppPolicy.reason("com.example.launcher",12000,1,true,true));}
    @Test public void disabledBlocked(){assertNotNull(AppPolicy.reason("com.example.disabled",12000,1,false,false));}
    @Test public void uniqueInventory(){assertArrayEquals(new int[]{12000,1},AppPolicy.inventory("package:android uid:1000\npackage:com.example.app uid:12000\n","com.example.app"));}
    @Test public void sharedInventory(){assertArrayEquals(new int[]{12000,2},AppPolicy.inventory("package:com.a uid:12000\npackage:com.b uid:12000\n","com.a"));}
    @Test public void exactPackageMatch(){assertArrayEquals(new int[]{12000,1},AppPolicy.inventory("package:com.app uid:12000\npackage:com.application uid:13000\n","com.app"));}
    @Test public void windowsLineEndings(){assertArrayEquals(new int[]{12000,1},AppPolicy.inventory("package:com.app uid:12000\r\n","com.app"));}
    @Test(expected=IllegalArgumentException.class) public void unknownInventoryFormatRefused(){AppPolicy.inventory("Unknown command\n","com.app");}
    @Test(expected=IllegalArgumentException.class) public void missingPackageRefused(){AppPolicy.inventory("package:com.app uid:12000\n","com.missing");}
}
