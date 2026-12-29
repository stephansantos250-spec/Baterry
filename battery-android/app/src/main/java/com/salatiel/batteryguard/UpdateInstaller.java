package com.salatiel.batteryguard;

import android.content.Context;
import android.content.pm.*;
import java.io.File;
import java.io.IOException;
import java.util.*;

final class UpdateInstaller {
    static Set<String> signers(Signature[] signatures) {
        Set<String> result=new HashSet<>();if(signatures!=null)for(Signature signature:signatures)result.add(signature.toCharsString());return result;
    }
    static void validate(Context context,File apk,UpdateInfo info)throws Exception {
        GitHubUpdater.verifyBytes(apk,info);
        PackageManager pm=context.getPackageManager();
        PackageInfo candidate=pm.getPackageArchiveInfo(apk.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(candidate==null||!context.getPackageName().equals(candidate.packageName))throw new IOException("O APK não corresponde a este aplicativo");
        PackageInfo installed=pm.getPackageInfo(context.getPackageName(),PackageManager.GET_SIGNING_CERTIFICATES);
        if(!info.versionName.equals(candidate.versionName)||candidate.getLongVersionCode()!=info.versionCode||candidate.getLongVersionCode()<=installed.getLongVersionCode())throw new IOException("Versão do APK diferente da publicação ou não é mais nova");
        if(candidate.applicationInfo==null||candidate.applicationInfo.minSdkVersion>android.os.Build.VERSION.SDK_INT||info.minSdk!=candidate.applicationInfo.minSdkVersion)throw new IOException("Requisito Android do APK incompatível ou diferente da publicação");
        if(candidate.signingInfo==null||installed.signingInfo==null)throw new IOException("Certificado de assinatura indisponível");
        Set<String> current=signers(installed.signingInfo.getApkContentsSigners()),next=signers(candidate.signingInfo.getApkContentsSigners());
        if(current.isEmpty()||!current.equals(next))throw new IOException("APK assinado com outra chave. A atualização foi recusada.");
        // The Android package installer performs the final cryptographic signature validation.
    }
}
