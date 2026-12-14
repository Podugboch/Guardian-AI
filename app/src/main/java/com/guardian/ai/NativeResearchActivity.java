package com.guardian.ai;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.StatFs;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.regex.Pattern;

public final class NativeResearchActivity extends Activity {
    private static final long SIZE=495106912L;
    private static final String HASH="24f12dfc6ae1d5bd9cc67bd2a3b5cde895fe8e2181406563e901a344fbeb7d6f";
    private static final int PICK=40;
    private static final long RESERVE=256L*1024*1024;
    private static final String SYSTEM="Classify phone health questions into the smallest relevant set of topics: battery (charge or power), storage (file space), memory (RAM or slowness), thermal (heat), security (suspected malware), summary (overall health alone). Use previous topics only for vague follow-ups. Output only JSON with a topics array. Never execute actions.";
    private static final Pattern BATTERY=Pattern.compile("\\s*\\{\\s*\"topics\"\\s*:\\s*\\[\\s*\"battery\"\\s*\\]\\s*\\}\\s*");
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private TextView status;
    private Button select, test, remove;
    private File model;
    private boolean busy;
    private static native byte[] runNative(String path,byte[] prompt);

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        model=new File(getNoBackupFilesDir(),"guardianlm-q6.gguf");
        LinearLayout page=new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(20*getResources().getDisplayMetrics().density); page.setPadding(p,p,p,p);
        ScrollView scroll=new ScrollView(this); scroll.addView(page); setContentView(scroll);
        TextView title=new TextView(this); title.setTextSize(24); title.setText("Offline AI research lab"); page.addView(title);
        TextView info=new TextView(this);
        info.setText("Experimental diagnostic classifier. Choose the verified 495.1 MB GGUF from your device. Guardian makes a private copy, verifies its exact checksum, and runs a fixed battery-topic test without sending data anywhere. This does not yet power the chat. The original download and private copy need about 1 GB total.");
        page.addView(info);
        status=new TextView(this); page.addView(status);
        select=button(page,"Import verified model",()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("application/octet-stream"); i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*"); startActivityForResult(i,PICK);
        });
        test=button(page,"Run native battery test",()->job(()->smoke()));
        remove=button(page,"Remove local model copy",()->job(()->{
            if(model.exists()&&!model.delete()) throw new IOException("delete");
            return "Private copy removed. Your original download is unchanged.";
        }));
        update(model.exists()?"Local model copy present. Integrity checked before inference.":"No model imported.");
        if(!BuildConfig.GUARDIAN_NATIVE || !Arrays.asList(Build.SUPPORTED_ABIS).contains("arm64-v8a")){
            status.setText("Native research build requires Android ARM64."); select.setEnabled(false); test.setEnabled(false); remove.setEnabled(false);
        }
    }
    private Button button(LinearLayout page,String name,Runnable action){
        Button b=new Button(this); b.setText(name); b.setOnClickListener(v->action.run()); page.addView(b); return b;
    }
    private void update(String message){
        status.setText(message); select.setEnabled(!busy); test.setEnabled(!busy&&model.exists()); remove.setEnabled(!busy&&model.exists());
    }
    private interface Task { String run() throws Exception; }
    private void job(Task task){
        if(busy) return;
        busy=true; update("Working locally…");
        worker.execute(()->{
            String outcome;
            try { outcome=task.run(); }
            catch(InterruptedException e){Thread.currentThread().interrupt();outcome="Cancelled.";}
            catch(Exception|LinkageError e){outcome="Research operation failed. Check free storage, model integrity and native build compatibility.";}
            final String result=outcome;
            runOnUiThread(()->{if(!isDestroyed()&&!isFinishing()){busy=false;update(result);}});
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            Uri uri=data.getData(); job(()->importFile(uri));
        }
    }
    private static String hex(byte[] bytes){
        StringBuilder s=new StringBuilder();
        for(byte b:bytes) s.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        return s.toString();
    }
    private static void checkInterrupted() throws InterruptedException {
        if(Thread.currentThread().isInterrupted()) throw new InterruptedException();
    }
    private static boolean verified(File f) throws Exception{
        if(f.length()!=SIZE) return false;
        MessageDigest d=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(f)){
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))!=-1){checkInterrupted();d.update(buf,0,n);}
        }
        return HASH.equals(hex(d.digest()));
    }
    private String importFile(Uri uri) throws Exception{
        if(model.exists()&&verified(model)) return "The verified model is already imported.";
        if(new StatFs(getNoBackupFilesDir().getPath()).getAvailableBytes()<SIZE+RESERVE)
            return "Not enough free storage. Keep at least 750 MB free in addition to the downloaded file.";
        File temp=File.createTempFile("guardianlm-",".tmp",getNoBackupFilesDir());
        try{
            try(InputStream in=getContentResolver().openInputStream(uri); FileOutputStream out=new FileOutputStream(temp)){
                if(in==null) throw new IOException("input");
                byte[] buf=new byte[65536]; long total=0; int n;
                while((n=in.read(buf))!=-1){
                    checkInterrupted(); total+=n; if(total>SIZE) throw new IOException("size");
                    out.write(buf,0,n);
                }
                out.getFD().sync();
            }
            if(!verified(temp)) return "Rejected: model size or SHA256 does not match the verified private release.";
            checkInterrupted();
            android.system.Os.rename(temp.getPath(),model.getPath());
            return "Verified Q6_K model imported. SHA256 matched.";
        }finally{temp.delete();}
    }
    private String smoke() throws Exception{
        if(!verified(model)) return "Integrity check failed. Import the verified model again.";
        ActivityManager am=getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo(); am.getMemoryInfo(mem);
        if(mem.lowMemory||mem.availMem<1536L*1024*1024) return "Not enough available RAM for this research test.";
        android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);
        if(Build.VERSION.SDK_INT>=29&&pm.getCurrentThermalStatus()>=android.os.PowerManager.THERMAL_STATUS_SEVERE)
            return "Device is under severe thermal stress. Let it cool before testing.";
        checkInterrupted();
        System.loadLibrary("guardian_native");
        String prompt="<|im_start|>system\n"+SYSTEM+"<|im_end|>\n<|im_start|>user\n{\"question\": \"How much battery is left?\", \"previous_topics\": []}<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n";
        long t=android.os.SystemClock.elapsedRealtime();
        byte[] answer=runNative(model.getAbsolutePath(),prompt.getBytes(StandardCharsets.UTF_8));
        long elapsed=android.os.SystemClock.elapsedRealtime()-t;
        if(answer==null) return "Native inference did not finish successfully (load, context, timeout or decode). Existing diagnostics are unaffected.";
        boolean ok=BATTERY.matcher(new String(answer,StandardCharsets.UTF_8)).matches();
        return (ok?"PASS: native model returned the expected battery topic.":"FAIL: native model did not return the expected battery topic.")+"\nElapsed including model load: "+elapsed+" ms. This single test is not a device benchmark.";
    }
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
