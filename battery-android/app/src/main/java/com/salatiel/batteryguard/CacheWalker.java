package com.salatiel.batteryguard;
import java.io.File;
import java.nio.file.Files;
import java.util.function.BooleanSupplier;
import java.util.function.LongConsumer;

/** Counts only the app's cache; never follows links or enters updates. */
final class CacheWalker {
    static final class Result {long bytes;int unreadable;boolean cancelled;}
    static Result count(File root,BooleanSupplier cancel,LongConsumer progress){Result result=new Result();visit(root,true,cancel,progress,result);return result;}
    private static void visit(File node,boolean root,BooleanSupplier cancel,LongConsumer progress,Result out){
        if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted()){out.cancelled=true;return;}
        try{if(Files.isSymbolicLink(node.toPath()))return;
            if(node.isDirectory()){File[] children=node.listFiles();if(children==null){out.unreadable++;return;}for(File child:children){if(root&&"updates".equals(child.getName()))continue;visit(child,false,cancel,progress,out);if(out.cancelled)return;}}
            else if(node.isFile()){out.bytes+=node.length();progress.accept(out.bytes);}
            else if(node.exists())out.unreadable++;
        }catch(SecurityException e){out.unreadable++;}
    }
}
