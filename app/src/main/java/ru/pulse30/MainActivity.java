package ru.pulse30;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import org.json.*;
public class MainActivity extends Activity {
    WebView web;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);ReminderReceiver.channel(this);ReminderReceiver.schedule(this,false);
        web=new WebView(this);web.setBackgroundColor(0xfff5f7f9);setContentView(web);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.getSettings().setAllowFileAccessFromFileURLs(false);
        web.getSettings().setAllowUniversalAccessFromFileURLs(false);
        web.addJavascriptInterface(new Bridge(),"Pulse");
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}
        });
        web.loadUrl("file:///android_asset/index.html");
    }
    @Override protected void onResume(){super.onResume();if(web!=null)web.evaluateJavascript("window.refreshNative && window.refreshNative()",null);}
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus&&web!=null)web.evaluateJavascript("window.refreshNative && window.refreshNative()",null);}
    class Bridge {
        @JavascriptInterface public String read(){return Store.read(MainActivity.this).toString();}
        @JavascriptInterface public void save(String value){
            try{JSONObject s=new JSONObject(value);
                JSONObject previous=Store.read(MainActivity.this);
                if(!previous.optString("start").equals(s.optString("start"))){
                    getSharedPreferences("pulse",0).edit().remove("last_notice").apply();
                    getSystemService(NotificationManager.class).cancel(ReminderReceiver.NOTICE);
                }
                Store.write(MainActivity.this,s);ReminderReceiver.schedule(MainActivity.this,false);
                if(!ReminderReceiver.missing(s,java.time.LocalDate.now())||!Store.settings(s).optBoolean("enabled",true))getSystemService(NotificationManager.class).cancel(ReminderReceiver.NOTICE);
            }catch(Exception ignored){}
        }
        @JavascriptInterface public boolean notificationAllowed(){return getSystemService(NotificationManager.class).areNotificationsEnabled();}
        @JavascriptInterface public boolean exactAllowed(){return Build.VERSION.SDK_INT<31||getSystemService(AlarmManager.class).canScheduleExactAlarms();}
        @JavascriptInterface public void enableNotifications(){runOnUiThread(()->{
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},25);}
            else{Intent i=new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName());startActivity(i);}
        });}
        @JavascriptInterface public void exactSettings(){runOnUiThread(()->{
            if(Build.VERSION.SDK_INT>=31&&!getSystemService(AlarmManager.class).canScheduleExactAlarms()){
                try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}
            }
        });}
        @JavascriptInterface public void test(){runOnUiThread(()->ReminderReceiver.notifyNow(MainActivity.this,true));}
        @JavascriptInterface public void batterySettings(){runOnUiThread(()->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(Exception ignored){}});}
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] a){super.onRequestPermissionsResult(r,p,a);ReminderReceiver.schedule(this,false);if(web!=null)web.evaluateJavascript("window.refreshNative && window.refreshNative()",null);}
}
