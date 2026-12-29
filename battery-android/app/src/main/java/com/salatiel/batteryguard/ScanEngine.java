package com.salatiel.batteryguard;

import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** On-demand local scanner: exact signatures and limited streaming archive indicators. */
final class ScanEngine {
    static final long MAX_FILE = 256L * 1024 * 1024;
    static final int MAX_SIGNATURE_BYTES = 1024 * 1024;
    static final String EICAR="275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f";
    interface Cancel { boolean cancelled(); }
    static final class Result {
        final String sha256; final long bytes; final double entropy; final String match; final boolean eicarMarker;
        Result(String h,long b,double e,String m,boolean marker){sha256=h;bytes=b;entropy=e;match=m;eicarMarker=marker;}
    }
    static Map<String,String> builtIn(){
        Map<String,String> m=new LinkedHashMap<>();
        m.put(EICAR,"EICAR: arquivo de teste inofensivo");
        // Exact sample hashes documented by Palo Alto Networks Unit 42 (2023).
        m.put("1249c4d3a4b499dc8a9a2b3591614966145daac808d440e5202335d9a4226ff8","Android/Cerberus (amostra publicada)");
        m.put("73dee5433d560c072ea42b2288f826b16250da6f07543b3e3387ace31a13bd7c","Android/Cerberus (amostra publicada)");
        m.put("833d9669dd64a2aa009a3741c8f16612cfafc3104b1f2113ac69255b6fcabf8e","Android/Cerberus (amostra publicada)");
        return m;
    }
    static Map<String,String> parseSignatures(String text) throws IOException {
        Map<String,String> out=new LinkedHashMap<>();int lineNo=0;
        for(String line:text.split("\\r?\\n",-1)){
            lineNo++;line=line.trim();if(line.isEmpty()||line.startsWith("#"))continue;
            String[] fields=line.split("\\s+",2);String hash=fields[0].toLowerCase(Locale.ROOT);
            if(!hash.matches("[0-9a-f]{64}"))throw new IOException("Hash SHA-256 inválido na linha "+lineNo);
            String name=fields.length==2?fields[1].trim():"Assinatura importada";
            if(name.length()>80)throw new IOException("Descrição longa demais na linha "+lineNo);
            if(name.isEmpty())name="Assinatura importada";
            out.put(hash,"Lista importada: "+name);
            if(out.size()>10000)throw new IOException("Limite de 10.000 assinaturas excedido");
        }
        if(out.isEmpty())throw new IOException("A lista não contém assinaturas");
        return out;
    }
    static byte[] readLimited(InputStream input,int max) throws IOException {
        ByteArrayOutputStream output=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;
        while((n=input.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");if(output.size()+n>max)throw new IOException("Lista excede 1 MiB");output.write(buf,0,n);}return output.toByteArray();
    }
    static Result scan(InputStream in,Map<String,String> signatures,Cancel cancel) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");Matcher eicar=new Matcher(EICAR_BYTES);long[] frequency=new long[256];byte[] b=new byte[65536];long size=0;int n;
        while((n=in.read(b))!=-1){
            if(cancel.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Varredura cancelada");
            size+=n;if(size>MAX_FILE)throw new IOException("Arquivo maior que 256 MiB");
            digest.update(b,0,n);for(int i=0;i<n;i++){frequency[b[i]&255]++;eicar.accept(b[i]);}
        }
        if(cancel.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Varredura cancelada");
        StringBuilder hex=new StringBuilder(64);for(byte x:digest.digest())hex.append(String.format(Locale.ROOT,"%02x",x&255));
        double entropy=0;if(size>0)for(long count:frequency)if(count>0){double p=(double)count/size;entropy-=p*(Math.log(p)/Math.log(2));}
        String hash=hex.toString();return new Result(hash,size,entropy,signatures.get(hash),eicar.found);
    }
    // Constructed in parts: this is the standard harmless EICAR test string, not malware.
    static final byte[] EICAR_BYTES=Base64.getDecoder().decode("WDVPIVAlQEFQWzRcUFpYNTQoUF4pN0NDKTd9JEVJQ0FSLVNUQU5EQVJELUFOVElWSVJVUy1URVNULUZJTEUhJEgrSCo=");
    // Three independent strings found together in a specific published Cerberus sample.
    private static final String[] RULE={"WTJZM05HWTRNek5tTmc9PQ==","TXpnMk5qZzVPRGN5Wm1FeE56UmtNemd4TWpaa1pqSXlaVEJoTXc9PQ==","T0RSaU1EUmhObUptWlRRNE1EZzFPVEUyTURNNFlUUmlOR0k9"};
    static final int MAX_ENTRIES=2000;
    static final long MAX_ENTRY_BYTES=32L*1024*1024, MAX_EXPANDED_BYTES=64L*1024*1024;
    static final class Analysis {
        final Result file; final List<String> indicators=new ArrayList<>(); boolean archive,partial; int inspected;
        Analysis(Result file){this.file=file;}
    }
    /** KMP retains matches spanning read buffers, with bounded memory. */
    static final class Matcher {
        final byte[] pattern; final int[] prefix; int state; boolean found;
        Matcher(byte[] p){pattern=p;prefix=new int[p.length];for(int i=1,j=0;i<p.length;i++){while(j>0&&p[i]!=p[j])j=prefix[j-1];if(p[i]==p[j])j++;prefix[i]=j;}}
        void accept(byte b){if(found)return;while(state>0&&b!=pattern[state])state=prefix[state-1];if(b==pattern[state])state++;if(state==pattern.length)found=true;}
    }
    static Analysis inspect(File path,Map<String,String> signatures,Cancel cancel) throws Exception {
        Result result;try(InputStream in=new FileInputStream(path)){result=scan(in,signatures,cancel);}
        Analysis analysis=new Analysis(result);
        if(result.eicarMarker && !EICAR.equals(result.sha256))analysis.indicators.add("Marcador EICAR de teste encontrado no arquivo (não é malware real)");
        byte[] header=new byte[4];int n;try(InputStream in=new FileInputStream(path)){n=in.read(header);}
        if(n<4||header[0]!='P'||header[1]!='K')return analysis;
        analysis.archive=true;long expanded=0;int entries=0;
        try(ZipFile zip=new ZipFile(path)){
            Enumeration<? extends ZipEntry> all=zip.entries();
            while(all.hasMoreElements()){
                if(cancel.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Varredura cancelada");
                ZipEntry entry=all.nextElement();if(entry.isDirectory())continue;
                if(++entries>MAX_ENTRIES){analysis.partial=true;break;}
                if(entry.getSize()>MAX_ENTRY_BYTES){analysis.partial=true;continue;}
                Matcher eicar=new Matcher(EICAR_BYTES);Matcher[] rules=new Matcher[RULE.length];for(int i=0;i<RULE.length;i++)rules[i]=new Matcher(Base64.getDecoder().decode(RULE[i]));
                boolean dex=entry.getName().matches("(^|.*/)classes[0-9]*\\.dex");long entryBytes=0;boolean truncated=false;
                try(InputStream in=zip.getInputStream(entry)){byte[] buf=new byte[32768];int read;
                    while((read=in.read(buf))!=-1){
                        if(cancel.cancelled()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Varredura cancelada");
                        entryBytes+=read;expanded+=read;
                        if(entryBytes>MAX_ENTRY_BYTES||expanded>MAX_EXPANDED_BYTES){analysis.partial=true;truncated=true;break;}
                        for(int i=0;i<read;i++){eicar.accept(buf[i]);if(dex)for(Matcher rule:rules)rule.accept(buf[i]);}
                    }
                }catch(InterruptedIOException e){throw e;}catch(IOException e){analysis.partial=true;continue;}
                if(truncated){if(expanded>MAX_EXPANDED_BYTES)break;continue;}
                analysis.inspected++;
                String entryName=entry.getName();if(entryName.length()>100)entryName=entryName.substring(0,100)+"…";
                if(eicar.found&&analysis.indicators.size()<20)analysis.indicators.add("EICAR de teste em "+entryName+" (não é malware real)");
                boolean matches=dex;for(Matcher rule:rules)matches&=rule.found;
                if(matches&&analysis.indicators.size()<20)analysis.indicators.add("Indicadores Cerberus em "+entryName+" — requer revisão; não é diagnóstico conclusivo");
            }
        }catch(InterruptedIOException e){throw e;}catch(IOException e){analysis.partial=true;}
        return analysis;
    }

}
