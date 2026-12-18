package com.tareasalarma.app;
import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;
import java.util.ArrayList;

public class MainActivity extends Activity {
  static MainActivity cur;
  WebView web;
  boolean ready = false, wantRing = false;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    web.addJavascriptInterface(new Bridge(), "Android");
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageFinished(WebView v, String u) { ready = true; if (wantRing) { wantRing = false; ring(); } }
    });
    web.loadUrl("file:///android_asset/index.html");
    if (getIntent().getBooleanExtra("ring", false)) wantRing = true;
    Scheduler.schedule(this);
    perms();
  }

  void perms() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
      requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    if (Build.VERSION.SDK_INT >= 34) {
      NotificationManager nm = getSystemService(NotificationManager.class);
      SharedPreferences p = getSharedPreferences("app", 0);
      if (!nm.canUseFullScreenIntent() && !p.getBoolean("fsi", false)) {
        p.edit().putBoolean("fsi", true).apply();
        try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()))); } catch (Exception e) { }
      }
    }
  }

  void ring() { web.evaluateJavascript("window.nativeRing&&window.nativeRing()", null); }

  @Override protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    if (i.getBooleanExtra("ring", false)) { if (ready) ring(); else wantRing = true; }
  }

  @Override protected void onResume() { super.onResume(); cur = this; AlarmService.cancelPending(this); if (AlarmService.running && ready) ring(); }
  @Override protected void onPause() { super.onPause(); if (cur == this) cur = null; }

  @Override protected void onActivityResult(int rq, int rs, Intent d) {
    super.onActivityResult(rq, rs, d);
    if (rq == 7 && rs == RESULT_OK && d != null) {
      ArrayList<String> r = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
      if (r != null && !r.isEmpty()) web.evaluateJavascript("window.nativeVoice&&window.nativeVoice(" + JSONObject.quote(r.get(0)) + ")", null);
    }
  }

  class Bridge {
    @JavascriptInterface public void sync(String json) {
      Scheduler.save(MainActivity.this, json);
      Scheduler.schedule(MainActivity.this);
      if (Scheduler.pendingToday(MainActivity.this) == 0) AlarmService.cancelPending(MainActivity.this);
      if (AlarmService.running && Scheduler.pendingToday(MainActivity.this) == 0)
        startService(new Intent(MainActivity.this, AlarmService.class).setAction("STOP"));
    }
    @JavascriptInterface public void mute() {
      startService(new Intent(MainActivity.this, AlarmService.class).setAction("STOP"));
    }
    @JavascriptInterface public void test(String sound, String vol) {
      startService(new Intent(MainActivity.this, AlarmService.class).setAction("TEST").putExtra("sound", sound).putExtra("vol", vol));
    }
    @JavascriptInterface public void startVoice() {
      runOnUiThread(new Runnable() { public void run() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO");
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Di tu pendiente");
        try { startActivityForResult(i, 7); } catch (Exception e) { }
      } });
    }
  }
}
