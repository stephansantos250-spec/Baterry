package com.salatiel.batteryguard;

import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class GitHubUpdater {
    interface Progress {void changed(long done,long total);}
    static final class NoRelease extends IOException {NoRelease(){super("Ainda não há uma Release pública disponível no repositório.");}}
    private static boolean allowed(URL u) {
        if(!"https".equals(u.getProtocol())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443))return false;
        String host=u.getHost();
        return (host.equals("api.github.com")&&u.toString().equals(UpdateInfo.API))||UpdateInfo.assetUrl(u.toString())||host.equals("release-assets.githubusercontent.com")||host.equals("objects.githubusercontent.com");
    }
    private HttpsURLConnection open(String value)throws Exception {
        URL current=new URL(value);
        for(int redirect=0;redirect<6;redirect++) {
            if(!allowed(current))throw new IOException("Redirecionamento fora dos servidores permitidos do GitHub");
            HttpsURLConnection c=(HttpsURLConnection)current.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent","BatteryModeChecker/"+BuildConfig.VERSION_NAME);c.setRequestProperty("Accept",current.getHost().equals("api.github.com")?"application/vnd.github+json":"application/octet-stream");
            int code=c.getResponseCode();
            if(code==301||code==302||code==303||code==307||code==308){String location=c.getHeaderField("Location");c.disconnect();if(location==null)throw new IOException("Redirecionamento incompleto");current=new URL(current,location);continue;}
            if(code==404){c.disconnect();throw new NoRelease();}
            if(code==403||code==429){c.disconnect();throw new IOException("O GitHub limitou as consultas. Aguarde e tente novamente.");}
            if(code!=200){c.disconnect();throw new IOException("Não foi possível consultar o GitHub (HTTP "+code+")");}
            return c;
        }
        throw new IOException("Redirecionamentos demais ao consultar o GitHub");
    }
    private JSONObject json(String url,int limit)throws Exception {
        HttpsURLConnection c=open(url);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buffer=new byte[4096];int n;
            while((n=in.read(buffer))!=-1){if(out.size()+n>limit)throw new IOException("Resposta de atualização muito grande");out.write(buffer,0,n);}
            return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
        }finally{c.disconnect();}
    }
    UpdateInfo latest()throws Exception {
        JSONObject release=json(UpdateInfo.API,1024*1024);
        JSONObject manifestAsset=UpdateInfo.findAsset(release,"update.json");
        return UpdateInfo.parse(release,json(manifestAsset.getString("browser_download_url"),65536));
    }
    static String hash(File file)throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[16384];int n;
        try(InputStream in=new FileInputStream(file)){while((n=in.read(buffer))!=-1)digest.update(buffer,0,n);}
        StringBuilder out=new StringBuilder();for(byte b:digest.digest())out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();
    }
    static void verifyBytes(File file,UpdateInfo info)throws Exception {
        if(file.length()!=info.size)throw new IOException("Download incompleto ou tamanho incorreto");
        if(!hash(file).equals(info.sha256))throw new IOException("O hash do APK não corresponde à publicação. O arquivo foi recusado.");
    }
    File download(File directory,UpdateInfo info,Progress progress)throws Exception {
        if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("Não foi possível criar a pasta de atualização");
        File[] old=directory.listFiles();if(old!=null)for(File previous:old)if(previous.lastModified()<System.currentTimeMillis()-24L*60*60*1000)previous.delete();
        // Each Activity/download owns a distinct file; rotation cannot delete another download.
        File file=File.createTempFile("candidate-",".apk",directory);
        HttpsURLConnection c=null;boolean success=false;
        try {
            c=open(info.url);
            try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(file)) {
            byte[] buffer=new byte[16384];int n;long done=0,last=0;
            while((n=in.read(buffer))!=-1){if(Thread.currentThread().isInterrupted())throw new IOException("Download interrompido");done+=n;if(done>info.size||done>UpdateInfo.MAX_APK)throw new IOException("APK maior que o tamanho informado");out.write(buffer,0,n);long now=System.currentTimeMillis();if(now-last>200){progress.changed(done,info.size);last=now;}}
            out.flush();verifyBytes(file,info);progress.changed(done,info.size);success=true;return file;
            }
        }finally{if(c!=null)c.disconnect();if(!success)file.delete();}
    }
}
