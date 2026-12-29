package com.salatiel.batteryguard;
import static org.junit.Assert.*;
import org.junit.Test;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicLong;
public class CacheWalkerTest {
 @Test public void countsCacheExcludingUpdatesAndLinks()throws Exception{File root=Files.createTempDirectory("cachewalk").toFile();Files.write(new File(root,"temp").toPath(),new byte[]{1,2,3});File updates=new File(root,"updates");assertTrue(updates.mkdir());Files.write(new File(updates,"update.apk").toPath(),new byte[20]);File external=Files.createTempDirectory("external").toFile();Files.write(new File(external,"keep").toPath(),new byte[42]);Files.createSymbolicLink(new File(root,"external-link").toPath(),external.toPath());AtomicLong progress=new AtomicLong();CacheWalker.Result r=CacheWalker.count(root,()->false,progress::set);assertEquals(3,r.bytes);assertEquals(3,progress.get());assertEquals(0,r.unreadable);assertFalse(r.cancelled);}
 @Test public void honorsCancellationBeforeScanning()throws Exception{File root=Files.createTempDirectory("cachewalk").toFile();Files.write(new File(root,"a").toPath(),new byte[10]);CacheWalker.Result r=CacheWalker.count(root,()->true,n->fail("should not report"));assertTrue(r.cancelled);assertEquals(0,r.bytes);}
}
