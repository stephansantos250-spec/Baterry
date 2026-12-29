package com.salatiel.batteryguard;

import java.util.*;
import java.util.regex.*;

/** Conservative, partial safety policy; not an exhaustive list of every essential OEM app. */
final class AppPolicy {
    static final int INSTALLED=0,SYSTEM=1,ALL=2;
    static final String[] TYPES={"Instalados","Sistema","Todos"};
    static final Set<String> CRITICAL=new HashSet<>(Arrays.asList(
        "android","com.salatiel.batteryguard","com.salatiel.batteryguard.lote.teste","com.salatiel.batteryguard.lote.teste.apagar","moe.shizuku.privileged.api",
        "com.android.systemui","com.android.settings","com.android.phone","com.android.server.telecom",
        "com.android.permissioncontroller","com.google.android.permissioncontroller",
        "com.android.packageinstaller","com.google.android.packageinstaller",
        "com.google.android.gms","com.google.android.gsf","com.google.android.gsf.login","com.android.vending"
    ));
    static boolean system(int flags){return (flags&(android.content.pm.ApplicationInfo.FLAG_SYSTEM|android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP))!=0;}
    static boolean matches(int type,boolean system){return type==ALL||type==SYSTEM&&system||type==INSTALLED&&!system;}
    static String hardReason(String pkg,int uid,int peers){
        if(CRITICAL.contains(pkg)||pkg.startsWith("com.android.providers.")||pkg.startsWith("com.google.android.providers.")||pkg.contains("permissioncontroller")||pkg.endsWith(".packageinstaller"))return "Componente essencial ou necessário ao funcionamento do app";
        if(uid<0||uid%100000<10000)return "UID reservado do Android";
        if(peers>1)return "UID compartilhado com outros pacotes";
        return null;
    }
    static String reason(String pkg,int uid,int peers,boolean enabled,boolean isDefault){
        String hard=hardReason(pkg,uid,peers);if(hard!=null)return hard;
        if(isDefault)return "App padrão, administrador ou serviço de acessibilidade ativo";
        if(!enabled)return "Aplicativo desativado";
        return null;
    }
    /** Parse the exact PackageManager shell inventory; fail closed on an unknown format. */
    static int[] inventory(String output,String target){
        Pattern line=Pattern.compile("package:([^\\s]+)\\s+uid:([0-9]+)");
        Map<String,Integer> packages=new HashMap<>();
        for(String row:output.split("\\r?\\n")){
            if(row.trim().isEmpty())continue;Matcher m=line.matcher(row.trim());
            if(!m.matches())throw new IllegalArgumentException("Inventário do Android não reconhecido; alteração bloqueada");
            packages.put(m.group(1),Integer.parseInt(m.group(2)));
        }
        Integer uid=packages.get(target);if(uid==null)throw new IllegalArgumentException("Pacote não encontrado no usuário selecionado");
        int peers=0;for(int value:packages.values())if(value==uid.intValue())peers++;
        return new int[]{uid,peers};
    }
}
