package com.salatiel.batteryguard;
/** Independent of Android so rollback and verification can be tested locally. */
final class BatteryTransaction {
    interface Ops {
        BatteryState read() throws Exception;
        void setOp(String mode) throws Exception;
        void setWhitelist(boolean enabled) throws Exception;
    }
    static String apply(Ops ops,BatteryState before,BatteryState target) {
        if(before.system!=target.system)return "ERROR:A isenção do sistema mudou. Atualize a leitura antes de restaurar.";
        try {
            if(!before.op.equals(target.op))ops.setOp(target.op);
            if(before.user!=target.user)ops.setWhitelist(target.user);
            if(!ops.read().encode().equals(target.encode()))throw new IllegalStateException("O Android não confirmou o modo solicitado");
            return "OK";
        } catch(Exception failure) {
            boolean rolledBack=false;
            try {
                // Attempt both independent rollback operations even if one fails.
                try{ops.setOp(before.op);}finally{ops.setWhitelist(before.user);}
                rolledBack=ops.read().encode().equals(before.encode());
            }catch(Exception ignored){}
            return "ERROR:"+failure.getMessage()+ (rolledBack?". Estado anterior recuperado.":". Restauração automática não confirmada: use Restaurar e confira as configurações Android.");
        }
    }
}
