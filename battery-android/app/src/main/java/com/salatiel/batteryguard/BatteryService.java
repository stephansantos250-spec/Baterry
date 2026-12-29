package com.salatiel.batteryguard;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.HashSet;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Runs only inside Shizuku's explicitly authorized shell/root user service. */
public final class BatteryService extends IBatteryService.Stub {
    private static final Pattern PACKAGE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");
    private static final Set<String> MODES = new HashSet<>(Arrays.asList("allow", "ignore", "deny", "default", "foreground"));

    public BatteryService() {}

    private void validate(String pkg, int user) {
        if (pkg == null || !(pkg.equals("android")||PACKAGE.matcher(pkg).matches()) || user < 0 || user > 999)
            throw new IllegalArgumentException("Pacote ou usuário inválido");

    }

    private void ensureWritable(String pkg,int user) throws Exception {
        int[] identity=AppPolicy.inventory(command("/system/bin/cmd","package","list","packages","--user",""+user,"-U"),pkg);
        String reason=AppPolicy.hardReason(pkg,identity[0],identity[1]);
        if(reason!=null)throw new IllegalStateException("Aplicativo protegido: "+reason);
    }

    private String command(String... args) throws Exception { return commandWithTimeout(8,args); }
    private String commandWithTimeout(int seconds,String... args) throws Exception {
        // Never accepts a free-form shell command; each argument is separate.
        Process process = new ProcessBuilder(args).redirectErrorStream(true).start();
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        Thread reader = new Thread(() -> {
            try (var stream = process.getInputStream()) { byte[] buffer=new byte[4096]; int count; while((count=stream.read(buffer))!=-1) output.write(buffer,0,count); }
            catch (Exception ignored) {}
        });
        reader.setDaemon(true);
        reader.start();
        if (!process.waitFor(seconds, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            reader.join(1000);
            throw new IllegalStateException("O Android não respondeu a tempo");
        }
        reader.join(1000);
        String text = new String(output.toByteArray(), StandardCharsets.UTF_8);
        if (process.exitValue() != 0 || text.contains("SecurityException") || text.startsWith("Error:"))
            throw new IllegalStateException(text.trim());
        return text;
    }

    private BatteryState read(String pkg,int user) throws Exception {
        validate(pkg,user);
        String raw=ModeParser.parse(command("/system/bin/cmd","appops","get","--user",""+user,pkg,"RUN_ANY_IN_BACKGROUND"));
        if(raw.startsWith("ERROR:"))throw new IllegalStateException(raw.substring(6));
        boolean[] exemptions=BatteryState.whitelist(command("/system/bin/cmd","deviceidle","whitelist"),pkg);
        return new BatteryState(raw,exemptions[0],exemptions[1]);
    }
    private BatteryTransaction.Ops ops(String pkg,int user) {
        return new BatteryTransaction.Ops() {
            public BatteryState read() throws Exception {return BatteryService.this.read(pkg,user);}
            public void setOp(String mode) throws Exception {
                if(!MODES.contains(mode))throw new IllegalArgumentException("Modo inválido");
                command("/system/bin/cmd","appops","set","--user",""+user,pkg,"RUN_ANY_IN_BACKGROUND",mode);
            }
            public void setWhitelist(boolean enabled) throws Exception {
                command("/system/bin/cmd","deviceidle","whitelist",(enabled?"+":"-")+pkg);
            }
        };
    }
    @Override public String getState(String pkg,int user) {
        try{return read(pkg,user).encode();}catch(Exception e){return "ERROR:"+e.getMessage();}
    }
    @Override public String setProfile(String pkg,int user,int profile) {
        try {
            validate(pkg,user);
            if(user!=0)throw new IllegalStateException("Os três modos estão disponíveis somente no usuário principal. A lista Doze é global.");
            ensureWritable(pkg,user);
            BatteryState before=read(pkg,user);
            BatteryState target=before.target(profile);
            return BatteryTransaction.apply(ops(pkg,user),before,target);
        }catch(Exception e){return "ERROR:"+e.getMessage();}
    }
    @Override public String restoreState(String pkg,int user,String saved) {
        try {
            validate(pkg,user);
            ensureWritable(pkg,user);
            BatteryState before=read(pkg,user);
            // v0.1.0 stored only the AppOp and never modified Doze.
            BatteryState target=BatteryState.migrateBaseline(saved,before);
            if(user!=0&&before.user!=target.user)throw new IllegalStateException("A lista Doze é global. Restauração disponível somente no usuário principal.");
            return BatteryTransaction.apply(ops(pkg,user),before,target);
        }catch(Exception e){return "ERROR:"+e.getMessage();}
    }

    @Override public void destroy() { System.exit(0); }
}
