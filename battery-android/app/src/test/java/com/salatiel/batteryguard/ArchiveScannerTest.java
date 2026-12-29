package com.salatiel.batteryguard;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.junit.Test;

public class ArchiveScannerTest {
    private File archive(Map<String,byte[]> entries) throws Exception {
        File f=File.createTempFile("android-scan-",".zip");f.deleteOnExit();
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
            for(Map.Entry<String,byte[]> e:entries.entrySet()){z.putNextEntry(new ZipEntry(e.getKey()));z.write(e.getValue());z.closeEntry();}
        }return f;
    }
    private ScanEngine.Analysis inspect(File f) throws Exception {return ScanEngine.inspect(f,ScanEngine.builtIn(),()->false);}
    @Test public void detectsEicarInArchiveWithoutExtracting() throws Exception {
        Map<String,byte[]> data=new LinkedHashMap<>();data.put("../../outside.txt",ScanEngine.EICAR_BYTES);
        ScanEngine.Analysis a=inspect(archive(data));assertTrue(a.archive);assertFalse(a.partial);assertEquals(1,a.inspected);
        assertTrue(a.indicators.toString().contains("EICAR de teste"));
    }
    @Test public void findsCerberusIndicatorsInDexButCallsThemInconclusive() throws Exception {
        String data="prefix Y2Y3NGY4MzNmNg== middle Mzg2Njg5ODcyZmExNzRkMzgxMjZkZjIyZTBhMw== then ODRiMDRhNmJmZTQ4MDg1OTE2MDM4YTRiNGI= suffix";
        ScanEngine.Analysis a=inspect(archive(Collections.singletonMap("classes2.dex",data.getBytes(StandardCharsets.US_ASCII))));
        assertEquals(1,a.indicators.size());assertTrue(a.indicators.get(0).contains("revisão"));assertTrue(a.indicators.get(0).contains("não é diagnóstico conclusivo"));
    }
    @Test public void partialRuleOrNonDexDoesNotMatch() throws Exception {
        String data="Y2Y3NGY4MzNmNg== Mzg2Njg5ODcyZmExNzRkMzgxMjZkZjIyZTBhMw== ODRiMDRhNmJmZTQ4MDg1OTE2MDM4YTRiNGI=";
        assertTrue(inspect(archive(Collections.singletonMap("text.txt",data.getBytes(StandardCharsets.US_ASCII)))).indicators.isEmpty());
        assertTrue(inspect(archive(Collections.singletonMap("classes.dex","Y2Y3NGY4MzNmNg==".getBytes(StandardCharsets.US_ASCII)))).indicators.isEmpty());
    }
    @Test public void entryCountLimitMarksPartial() throws Exception {
        File f=File.createTempFile("limit-scan-",".zip");f.deleteOnExit();try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){for(int i=0;i<ScanEngine.MAX_ENTRIES+1;i++){out.putNextEntry(new ZipEntry("x"+i));out.closeEntry();}}
        ScanEngine.Analysis a=inspect(f);assertTrue(a.partial);assertEquals(ScanEngine.MAX_ENTRIES,a.inspected);
    }
    @Test public void oversizedEntryIsReportedAsPartial() throws Exception {
        File f=File.createTempFile("limit-scan-",".zip");f.deleteOnExit();try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(f))){out.putNextEntry(new ZipEntry("big"));byte[] b=new byte[65536];for(int i=0;i<513;i++)out.write(b);out.closeEntry();}
        ScanEngine.Analysis a=inspect(f);assertTrue(a.partial);assertEquals(0,a.inspected);
    }
    @Test public void invalidZipDoesNotClaimComplete() throws Exception {
        File f=File.createTempFile("invalid-scan-",".apk");f.deleteOnExit();try(FileOutputStream out=new FileOutputStream(f)){out.write(new byte[]{'P','K',3,4,1,2,3});}
        ScanEngine.Analysis a=inspect(f);assertTrue(a.archive);assertTrue(a.partial);
    }
    @Test public void markerMatchesAcrossBufferBoundary() throws Exception {
        byte[] data=new byte[65535+ScanEngine.EICAR_BYTES.length];System.arraycopy(ScanEngine.EICAR_BYTES,0,data,65535,ScanEngine.EICAR_BYTES.length);
        ScanEngine.Result r=ScanEngine.scan(new ByteArrayInputStream(data),ScanEngine.builtIn(),()->false);assertTrue(r.eicarMarker);assertNull(r.match);
    }
}
