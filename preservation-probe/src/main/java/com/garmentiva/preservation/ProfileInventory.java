package com.garmentiva.preservation;

import android.app.Instrumentation;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;

/** Inventory only: no file creation, extraction, deletion, settings or network. */
public final class ProfileInventory extends Instrumentation {
    private Bundle arguments;
    private static final String TARGET = "com.garmentiva.app";
    private static final Set<String> PERMANENT = new HashSet<>(Arrays.asList("databases", "files", "shared_prefs", "no_backup", "app_dxmaker_cache"));
    private static final Set<String> TRANSIENT = new HashSet<>(Arrays.asList("cache", "code_cache", "lib"));
    private long bytes;
    @Override public void onCreate(Bundle args) { super.onCreate(args); arguments=args; start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            int profile=Integer.parseInt(arguments.getString("expectedProfile", "-1"));
            if(profile<=0 || profile>999 || Process.myUid()/100000!=profile) throw new IllegalStateException();
            Context context=getTargetContext();
            if(!TARGET.equals(context.getPackageName())) throw new IllegalStateException();
            PackageInfo info=context.getPackageManager().getPackageInfo(TARGET,PackageManager.GET_SIGNATURES|PackageManager.GET_PERMISSIONS);
            if(info.versionCode!=2 || !"0.2.0".equals(info.versionName) || (info.applicationInfo.flags&ApplicationInfo.FLAG_DEBUGGABLE)==0) throw new IllegalStateException();
            if(info.signatures==null || info.signatures.length!=1 || !hex(digest(info.signatures[0].toByteArray())).equals(arguments.getString("expectedCertificate"))) throw new IllegalStateException();
            if(info.requestedPermissions!=null && Arrays.asList(info.requestedPermissions).contains("android.permission.INTERNET")) throw new IllegalStateException();
            if(!hex(fileDigest(new File(info.applicationInfo.sourceDir))).equals(arguments.getString("expectedApk"))) throw new IllegalStateException();
            File ce=context.getDataDir();
            File de=context.createDeviceProtectedStorageContext().getDataDir();
            if(!ce.getCanonicalPath().equals("/data/user/"+profile+"/"+TARGET) || !de.getCanonicalPath().equals("/data/user_de/"+profile+"/"+TARGET)) throw new IllegalStateException();
            TreeMap<String,String> first=new TreeMap<>(); inventory(ce,"CE",first); inventory(de,"DE",first);
            bytes=0;TreeMap<String,String> second=new TreeMap<>(); inventory(ce,"CE",second); inventory(de,"DE",second);
            if(!first.equals(second)) throw new IllegalStateException();
            MessageDigest aggregate=MessageDigest.getInstance("SHA-256");
            for(java.util.Map.Entry<String,String> entry:first.entrySet()) {
                aggregate.update(entry.getKey().getBytes(StandardCharsets.UTF_8));aggregate.update((byte)0);
                aggregate.update(entry.getValue().getBytes(StandardCharsets.US_ASCII));aggregate.update((byte)0);
            }
            result.putString("preservation_inventory_passed","true");
            result.putString("actual_profile_confirmed","true");
            result.putString("credential_and_device_storage_readable","true");
            result.putString("permanent_file_count",Integer.toString(first.size()));
            result.putString("permanent_file_manifest_sha256",hex(aggregate.digest()));
            result.putString("permanent_files_stable_during_inventory","true");
            result.putString("app_private_files_written_or_deleted_by_probe","false");
            finish(-1,result);
        } catch(Exception failure) {
            result.putString("preservation_inventory_passed","false");
            result.putString("failure_type",failure.getClass().getSimpleName());
            finish(1,result);
        }
    }
    private void inventory(File root,String prefix,TreeMap<String,String> result) throws Exception {
        if(Files.isSymbolicLink(root.toPath()) || !root.isDirectory()) throw new IllegalStateException();
        File[] children=root.listFiles();if(children==null) throw new IllegalStateException();
        for(File child:children) {
            String name=child.getName();
            if(TRANSIENT.contains(name)) continue;
            if(!PERMANENT.contains(name) || !child.isDirectory() || Files.isSymbolicLink(child.toPath())) throw new IllegalStateException();
            walk(child,prefix+"/"+name,result,0);
        }
    }
    private void walk(File directory,String prefix,TreeMap<String,String> result,int depth) throws Exception {
        if(depth>32) throw new IllegalStateException();
        File[] files=directory.listFiles();if(files==null) throw new IllegalStateException();
        for(File file:files) {
            if(Files.isSymbolicLink(file.toPath()) || file.getName().contains("\\") || file.getName().contains(":")) throw new IllegalStateException();
            if(file.isDirectory()) walk(file,prefix+"/"+file.getName(),result,depth+1);
            else {
                long length=file.length(),modified=file.lastModified();
                if(!file.isFile() || length>32*1024*1024 || result.size()>=10000 || (bytes+=length)>128*1024*1024) throw new IllegalStateException();
                String value=hex(fileDigest(file));
                if(length!=file.length() || modified!=file.lastModified()) throw new IllegalStateException();
                if(result.put(prefix+"/"+file.getName(),value)!=null) throw new IllegalStateException();
            }
        }
    }
    private static byte[] fileDigest(File file) throws Exception {
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(FileInputStream stream=new FileInputStream(file)) { byte[] buffer=new byte[65536];int count;while((count=stream.read(buffer))!=-1)digest.update(buffer,0,count); }
        return digest.digest();
    }
    private static byte[] digest(byte[] value) throws Exception { return MessageDigest.getInstance("SHA-256").digest(value); }
    private static String hex(byte[] value) { StringBuilder out=new StringBuilder();for(byte b:value)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString(); }
}
