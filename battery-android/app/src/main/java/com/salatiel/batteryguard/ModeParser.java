package com.salatiel.batteryguard;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
final class ModeParser {
    private static final Pattern MODE=Pattern.compile("RUN_ANY_IN_BACKGROUND:\\s*(allow|ignore|deny|default|foreground)\\b");
    static String parse(String out) {
        if(out==null)return "ERROR:Resposta vazia";
        Matcher matcher=MODE.matcher(out);
        if(matcher.find())return matcher.group(1);
        if(out.contains("No operations"))return "default";
        return "ERROR:Resposta de AppOps não reconhecida: "+out.trim();
    }
}
