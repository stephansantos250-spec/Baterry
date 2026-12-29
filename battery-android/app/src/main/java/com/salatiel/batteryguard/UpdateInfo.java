package com.salatiel.batteryguard;

import org.json.*;
import java.net.URL;

final class UpdateInfo {
    static final String REPOSITORY="stephansantos250-spec/Baterry";
    static final String API="https://api.github.com/repos/"+REPOSITORY+"/releases/latest";
    static final String RELEASES="https://github.com/"+REPOSITORY+"/releases";
    static final String PACKAGE="com.salatiel.batteryguard";
    static final long MAX_APK=64L*1024*1024;
    final long versionCode,size;
    final int minSdk;
    final String versionName,asset,url,sha256;

    UpdateInfo(long code,String name,int sdk,String asset,String url,String hash,long size) {
        if(code<=0||code>Integer.MAX_VALUE||name==null||!name.matches("[0-9][0-9A-Za-z._+\\-]{0,63}")||sdk<1||sdk>1000)
            throw new IllegalArgumentException("Versão publicada inválida");
        if(asset==null||!asset.matches("[A-Za-z0-9][A-Za-z0-9._\\-]*\\.apk")||asset.contains(".."))
            throw new IllegalArgumentException("Nome de APK inválido");
        if(hash==null||!hash.matches("[a-fA-F0-9]{64}")||size<=0||size>MAX_APK)
            throw new IllegalArgumentException("Hash ou tamanho do APK inválido");
        if(!assetUrl(url)||!path(url).endsWith("/"+asset))throw new IllegalArgumentException("O APK não pertence às Releases deste repositório");
        this.versionCode=code;this.versionName=name;this.minSdk=sdk;this.asset=asset;this.url=url;this.sha256=hash.toLowerCase(java.util.Locale.ROOT);this.size=size;
    }
    boolean newerThan(long current){return versionCode>current;}
    private static String path(String url){try{return new URL(url).getPath();}catch(Exception e){return "";}}
    static boolean assetUrl(String value) {
        try{URL u=new URL(value);return "https".equals(u.getProtocol())&&"github.com".equals(u.getHost())&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)&&u.getQuery()==null&&u.getRef()==null&&u.getPath().startsWith("/"+REPOSITORY+"/releases/download/")&&!u.getPath().contains("/../")&&!u.getPath().toLowerCase(java.util.Locale.ROOT).contains("%2e")&&!u.getPath().toLowerCase(java.util.Locale.ROOT).contains("%2f")&&!u.getPath().toLowerCase(java.util.Locale.ROOT).contains("%5c")&&!u.getPath().contains("/./");}
        catch(Exception e){return false;}
    }
    static JSONObject findAsset(JSONObject release,String name)throws Exception {
        if(release.optBoolean("draft")||release.optBoolean("prerelease"))throw new IllegalArgumentException("Somente Releases estáveis são aceitas");
        JSONArray assets=release.getJSONArray("assets");
        for(int i=0;i<assets.length();i++){JSONObject a=assets.getJSONObject(i);if(name.equals(a.optString("name"))){if(!assetUrl(a.getString("browser_download_url")))throw new IllegalArgumentException("URL de publicação inválida");return a;}}
        throw new IllegalArgumentException("A Release ainda não contém "+name);
    }
    private static long integer(JSONObject o,String key)throws Exception {
        Object value=o.get(key);if(!(value instanceof Number)||!value.toString().matches("[0-9]+"))throw new IllegalArgumentException("Campo inteiro inválido: "+key);return Long.parseLong(value.toString());
    }
    static UpdateInfo parse(JSONObject release,JSONObject manifest)throws Exception {
        if(!PACKAGE.equals(manifest.getString("packageName")))throw new IllegalArgumentException("Pacote publicado diferente do aplicativo");
        String asset=manifest.getString("apkAsset");JSONObject apk=findAsset(release,asset);
        long size=integer(manifest,"apkSize");if(size!=apk.getLong("size"))throw new IllegalArgumentException("Tamanho publicado não corresponde ao APK da Release");
        return new UpdateInfo(integer(manifest,"versionCode"),manifest.getString("versionName"),Math.toIntExact(integer(manifest,"minSdk")),asset,apk.getString("browser_download_url"),manifest.getString("sha256"),size);
    }
    String cache()throws Exception {return new JSONObject().put("versionCode",versionCode).put("versionName",versionName).put("minSdk",minSdk).put("asset",asset).put("url",url).put("sha256",sha256).put("size",size).toString();}
    static UpdateInfo cached(String value)throws Exception {JSONObject o=new JSONObject(value);return new UpdateInfo(o.getLong("versionCode"),o.getString("versionName"),o.getInt("minSdk"),o.getString("asset"),o.getString("url"),o.getString("sha256"),o.getLong("size"));}
}
