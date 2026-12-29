package com.salatiel.batteryguard;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.Test;

public class ScanEngineTest {
    @Test public void eicarIsTestNotRealMalware() throws Exception {
        String sample="X5O!P%@AP[4\\PZX54(P^)7CC)7}$"+"EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*";
        ScanEngine.Result r=ScanEngine.scan(new ByteArrayInputStream(sample.getBytes(StandardCharsets.US_ASCII)),ScanEngine.builtIn(),()->false);
        assertEquals(ScanEngine.EICAR,r.sha256);assertTrue(r.match.contains("teste inofensivo"));assertEquals(68,r.bytes);
    }
    @Test public void unknownDoesNotGetVerdict() throws Exception {
        ScanEngine.Result r=ScanEngine.scan(new ByteArrayInputStream(new byte[]{0,0,0,0}),ScanEngine.builtIn(),()->false);
        assertNull(r.match);assertEquals(0,r.entropy,0.000001);
    }
    @Test public void importedHashesMatchAndAreNormalized() throws Exception {
        String hash="CA978112CA1BBDCAFAC231B39A23DC4DA786EFF8147C4E72B9807785AFEE48BB";
        Map<String,String> sigs=ScanEngine.parseSignatures("# teste\n"+hash+" Teste de importação\n");
        ScanEngine.Result r=ScanEngine.scan(new ByteArrayInputStream("a".getBytes(StandardCharsets.UTF_8)),sigs,()->false);
        assertEquals("Lista importada: Teste de importação",r.match);
    }
    @Test public void malformedListIsRejected() throws Exception {try{ScanEngine.parseSignatures("nao-e-sha256");fail();}catch(IOException expected){assertTrue(expected.getMessage().contains("linha 1"));}}
    @Test public void cancellationIsNotAResult() throws Exception {try{ScanEngine.scan(new ByteArrayInputStream(new byte[]{1}),ScanEngine.builtIn(),()->true);fail();}catch(InterruptedIOException expected){}}
    @Test public void limitingImportsPreventsExcessiveSize() throws Exception {try{ScanEngine.readLimited(new ByteArrayInputStream(new byte[11]),10);fail();}catch(IOException expected){}}
    @Test public void knownAndroidSamplesArePresent(){assertTrue(ScanEngine.builtIn().get("1249c4d3a4b499dc8a9a2b3591614966145daac808d440e5202335d9a4226ff8").contains("Cerberus"));assertEquals(4,ScanEngine.builtIn().size());}
}
