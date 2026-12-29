package com.salatiel.batteryguard;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Locale;
/** Best-effort, read-only sensor lookup. Android vendors may hide or rename these files. */
final class TemperatureReader {
    static final class Result { Double cpu; Double gpu; }
    private TemperatureReader(){}
    static Double parseCelsius(String raw){
        if(raw==null)return null;
        try{double v=Double.parseDouble(raw.trim());if(!Double.isFinite(v))return null;if(Math.abs(v)>=1000)v/=1000d;return v>=0&&v<=150?v:null;}catch(NumberFormatException e){return null;}
    }
    static int kind(String name){if(name==null)return 0;String n=name.toLowerCase(Locale.ROOT);boolean cpu=n.contains("cpu"),gpu=n.contains("gpu");return cpu==gpu?0:cpu?1:2;}
    private static String read(File f)throws IOException{try(BufferedReader r=new BufferedReader(new FileReader(f))){String s=r.readLine();return s!=null&&s.length()<128?s:null;}}
    static Result readAvailable(){Result result=new Result();File[] zones=new File("/sys/class/thermal").listFiles(f->f.getName().matches("thermal_zone[0-9]+"));if(zones==null)return result;for(File zone:zones){try{int k=kind(read(new File(zone,"type")));if(k==0)continue;Double value=parseCelsius(read(new File(zone,"temp")));if(value==null)continue;if(k==1&&(result.cpu==null||value>result.cpu))result.cpu=value;if(k==2&&(result.gpu==null||value>result.gpu))result.gpu=value;}catch(IOException|SecurityException ignored){}}return result;}
}
