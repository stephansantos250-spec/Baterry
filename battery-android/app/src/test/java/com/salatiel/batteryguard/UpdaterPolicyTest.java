package com.salatiel.batteryguard;

import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import android.content.pm.Signature;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class UpdaterPolicyTest {
    static final String HASH="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    static final String URL="https://github.com/stephansantos250-spec/Baterry/releases/download/v0.5.0/Battery-Mode-Checker.apk";
    private JSONObject release()throws Exception {return new JSONObject().put("draft",false).put("prerelease",false).put("assets",new JSONArray().put(new JSONObject().put("name","Battery-Mode-Checker.apk").put("size",10).put("browser_download_url",URL)).put(new JSONObject().put("name","update.json").put("size",300).put("browser_download_url",URL.replace("Battery-Mode-Checker.apk","update.json"))));}
    private JSONObject manifest()throws Exception{return new JSONObject().put("packageName",UpdateInfo.PACKAGE).put("versionCode",5).put("versionName","0.5.0").put("minSdk",28).put("apkAsset","Battery-Mode-Checker.apk").put("apkSize",10).put("sha256",HASH);}
    @Test public void acceptsValidRelease()throws Exception {UpdateInfo i=UpdateInfo.parse(release(),manifest());assertEquals(5,i.versionCode);assertEquals(URL,i.url);}
    @Test public void cacheRoundTrip()throws Exception {UpdateInfo i=UpdateInfo.parse(release(),manifest());assertEquals(i.cache(),UpdateInfo.cached(i.cache()).cache());}
    @Test public void numericVersionOrdering()throws Exception {UpdateInfo i=new UpdateInfo(10,"0.10.0",28,"Battery-Mode-Checker.apk",URL,HASH,10);assertTrue(i.newerThan(9));assertFalse(i.newerThan(10));assertFalse(i.newerThan(11));}
    @Test(expected=IllegalArgumentException.class) public void rejectsOtherRepository()throws Exception {new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL.replace("Baterry/","other/"),HASH,10);}
    @Test(expected=IllegalArgumentException.class) public void rejectsHttp()throws Exception {new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL.replace("https:","http:"),HASH,10);}
    @Test public void rejectsCredentialsInUrl(){assertFalse(UpdateInfo.assetUrl(URL.replace("github.com","github.com@evil.example")));}
    @Test public void rejectsEncodedTraversal(){assertFalse(UpdateInfo.assetUrl(URL.replace("v0.5.0/","%2E%2E/")));}
    @Test public void rejectsEncodedSlash(){assertFalse(UpdateInfo.assetUrl(URL.replace("v0.5.0/","v0.5.0%2F")));}
    @Test(expected=IllegalArgumentException.class) public void rejectsShortHash()throws Exception {new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL,"abc",10);}
    @Test(expected=IllegalArgumentException.class) public void rejectsOversize()throws Exception {new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL,HASH,UpdateInfo.MAX_APK+1);}
    @Test(expected=IllegalArgumentException.class) public void rejectsZeroVersion()throws Exception {new UpdateInfo(0,"0.5.0",28,"Battery-Mode-Checker.apk",URL,HASH,10);}
    @Test(expected=IllegalArgumentException.class) public void rejectsWrongPackage()throws Exception {UpdateInfo.parse(release(),manifest().put("packageName","com.other.app"));}
    @Test(expected=IllegalArgumentException.class) public void rejectsSizeMismatch()throws Exception {UpdateInfo.parse(release(),manifest().put("apkSize",9));}
    @Test(expected=IllegalArgumentException.class) public void rejectsFractionVersion()throws Exception {UpdateInfo.parse(release(),manifest().put("versionCode",5.9));}
    @Test(expected=IllegalArgumentException.class) public void rejectsStringVersion()throws Exception {UpdateInfo.parse(release(),manifest().put("versionCode","5"));}
    @Test(expected=IllegalArgumentException.class) public void rejectsDraft()throws Exception {UpdateInfo.parse(release().put("draft",true),manifest());}
    @Test(expected=IllegalArgumentException.class) public void rejectsPrerelease()throws Exception {UpdateInfo.parse(release().put("prerelease",true),manifest());}
    @Test(expected=IllegalArgumentException.class) public void rejectsMissingAsset()throws Exception {UpdateInfo.findAsset(release(),"missing.apk");}
    @Test public void hashAndLengthVerified()throws Exception {File f=File.createTempFile("update-test-",".apk");try{try(FileOutputStream o=new FileOutputStream(f)){o.write("abc".getBytes(StandardCharsets.UTF_8));}String known="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";assertEquals(known,GitHubUpdater.hash(f));GitHubUpdater.verifyBytes(f,new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL,known,3));}finally{f.delete();}}
    @Test(expected=IOException.class) public void refusesAlteredBytes()throws Exception {File f=File.createTempFile("update-test-",".apk");try{try(FileOutputStream o=new FileOutputStream(f)){o.write(new byte[]{1,2,3});}GitHubUpdater.verifyBytes(f,new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL,HASH,3));}finally{f.delete();}}
    @Test(expected=IOException.class) public void refusesTruncatedDownload()throws Exception {File f=File.createTempFile("update-test-",".apk");try{GitHubUpdater.verifyBytes(f,new UpdateInfo(5,"0.5.0",28,"Battery-Mode-Checker.apk",URL,HASH,10));}finally{f.delete();}}
    @Test public void signerComparison(){Signature a=new Signature("aabb"),b=new Signature("ccdd");assertEquals(UpdateInstaller.signers(new Signature[]{a}),UpdateInstaller.signers(new Signature[]{a}));assertFalse(UpdateInstaller.signers(new Signature[]{a}).equals(UpdateInstaller.signers(new Signature[]{b})));assertTrue(UpdateInstaller.signers(null).isEmpty());}
}
