package com.salatiel.batteryguard;

final class BatteryState {
    static final int UNRESTRICTED=0, OPTIMIZED=1, RESTRICTED=2, CUSTOM=3;
    static final String[] LABELS={"Sem restrições", "Otimizado", "Restrito", "Personalizado"};
    final String op; final boolean user, system;
    BatteryState(String op,boolean user,boolean system) {
        if(!op.matches("allow|ignore|deny|default|foreground"))throw new IllegalArgumentException("AppOp inválido");
        this.op=op;this.user=user;this.system=system;
    }
    static BatteryState decode(String value) {
        String[] s=value.split("\\|",-1);
        if(s.length!=3||!s[1].matches("[01]")||!s[2].matches("[01]"))throw new IllegalArgumentException("Estado inválido");
        return new BatteryState(s[0],s[1].equals("1"),s[2].equals("1"));
    }
    static BatteryState migrateBaseline(String saved,BatteryState current) {
        return saved.contains("|")?decode(saved):new BatteryState(saved,current.user,current.system);
    }
    String encode(){return op+"|"+(user?"1":"0")+"|"+(system?"1":"0");}
    boolean blocked(){return op.equals("ignore")||op.equals("deny");}
    int profile(){
        if(blocked())return user||system?CUSTOM:RESTRICTED;
        if(op.equals("foreground"))return CUSTOM;
        return user||system?UNRESTRICTED:OPTIMIZED;
    }
    BatteryState target(int profile) {
        if(profile<0||profile>2)throw new IllegalArgumentException("Modo inválido");
        if(system&&profile!=UNRESTRICTED)throw new IllegalStateException("Há isenção Doze fixa do sistema. Este app não pode removê-la. Abra as configurações Android.");
        return new BatteryState(profile==RESTRICTED?"ignore":"allow",profile==UNRESTRICTED,system);
    }
    static boolean[] whitelist(String output,String pkg) {
        if(output==null||output.trim().isEmpty())throw new IllegalArgumentException("Lista Doze vazia ou indisponível");
        boolean user=false,system=false;
        for(String line:output.split("\\r?\\n")) {
            if(line.trim().isEmpty())continue;
            String[] columns=line.trim().split(",");
            if(columns.length!=3||!columns[0].matches("system-excidle|system|user")||!columns[2].matches("[0-9]+"))throw new IllegalArgumentException("Formato da lista Doze não reconhecido");
            if(columns[1].equals(pkg)) {
                if(columns[0].equals("user"))user=true;
                if(columns[0].equals("system"))system=true;
            }
        }
        return new boolean[]{user,system};
    }
}
