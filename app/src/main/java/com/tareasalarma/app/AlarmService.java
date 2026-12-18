package com.tareasalarma.app;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;

public class AlarmService extends Service {
  static volatile boolean running = false;
  boolean testMode = false;
  static void cancelPending(android.content.Context c) { c.getSystemService(NotificationManager.class).cancel(2); }
  AudioTrack track;
  Vibrator vib;
  Handler h = new Handler(Looper.getMainLooper());
  Runnable stopper = new Runnable() { public void run() { stopAll(); } };

  @Override public IBinder onBind(Intent i) { return null; }

  static float pf(String s) { try { return Float.parseFloat(s); } catch (Exception e) { return 1f; } }

  @Override public int onStartCommand(Intent i, int flags, int id) {
    String a = i == null ? "" : i.getAction();
    if ("STOP".equals(a)) { stopAll(); return START_NOT_STICKY; }
    if ("TEST".equals(a)) {
      running = true; testMode = true;
      play(i.getStringExtra("sound"), pf(i.getStringExtra("vol")), false);
      h.removeCallbacks(stopper); h.postDelayed(stopper, 4000);
      return START_NOT_STICKY;
    }
    testMode = false; cancelPending(this);
    String sound = "clock"; float vol = 1f;
    JSONObject al = Scheduler.state(this).optJSONObject("alarm");
    if (al != null) { sound = al.optString("sound", "clock"); vol = pf(al.optString("vol", "1")); }
    Notification n = buildNotification();
    if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    else startForeground(1, n);
    running = true;
    play(sound, vol, true);
    h.removeCallbacks(stopper); h.postDelayed(stopper, 180000);
    Scheduler.schedule(this);
    final MainActivity act = MainActivity.cur;
    if (act != null) act.runOnUiThread(new Runnable() { public void run() { act.ring(); } });
    return START_NOT_STICKY;
  }

  Notification buildNotification() {
    NotificationManager nm = getSystemService(NotificationManager.class);
    NotificationChannel ch = new NotificationChannel("alarma", "Alarma de tareas", NotificationManager.IMPORTANCE_HIGH);
    ch.setSound(null, null); ch.enableVibration(false); ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
    nm.createNotificationChannel(ch);
    Intent open = new Intent(this, MainActivity.class).putExtra("ring", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    PendingIntent pi = PendingIntent.getActivity(this, 3, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    PendingIntent stop = PendingIntent.getService(this, 4, new Intent(this, AlarmService.class).setAction("STOP"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    JSONArray p = Scheduler.pending(Scheduler.state(this), Scheduler.ymd(Calendar.getInstance()));
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < p.length() && i < 6; i++) sb.append("• ").append(p.optJSONObject(i).optString("text")).append("\n");
    return new Notification.Builder(this, "alarma")
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("Tienes " + p.length() + " tarea(s) pendiente(s)")
      .setContentText(p.length() > 0 ? p.optJSONObject(0).optString("text") : "")
      .setStyle(new Notification.BigTextStyle().bigText(sb.toString()))
      .setCategory(Notification.CATEGORY_ALARM)
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setOngoing(true)
      .setFullScreenIntent(pi, true)
      .setContentIntent(pi)
      .addAction(android.R.drawable.ic_lock_silent_mode, "Silenciar", stop)
      .build();
  }

  void play(String kind, float vol, boolean vibrate) {
    release();
    short[] pcm = Synth.make(kind);
    AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    AudioFormat af = new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Synth.RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
    track = new AudioTrack(aa, af, pcm.length * 2, AudioTrack.MODE_STATIC, AudioManager.AUDIO_SESSION_ID_GENERATE);
    track.write(pcm, 0, pcm.length);
    track.setLoopPoints(0, pcm.length, -1);
    track.setVolume(Math.max(0.1f, Math.min(1f, vol)));
    track.play();
    if (vibrate) {
      vib = getSystemService(Vibrator.class);
      if (vib != null) vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 400, 150, 400, 150, 400, 900}, 0), aa);
    }
  }

  void release() {
    if (track != null) { try { track.stop(); } catch (Exception e) { } track.release(); track = null; }
    if (vib != null) { vib.cancel(); vib = null; }
  }

  void postPending() {
    NotificationManager nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("pendientes", "Tareas pendientes", NotificationManager.IMPORTANCE_LOW));
    JSONArray p = Scheduler.pending(Scheduler.state(this), Scheduler.ymd(Calendar.getInstance()));
    if (p.length() == 0) return;
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < p.length() && i < 8; i++) sb.append("• ").append(p.optJSONObject(i).optString("text")).append("\n");
    PendingIntent pi = PendingIntent.getActivity(this, 5, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    nm.notify(2, new Notification.Builder(this, "pendientes")
      .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
      .setContentTitle("Pendientes de hoy: " + p.length())
      .setContentText(p.optJSONObject(0).optString("text"))
      .setStyle(new Notification.BigTextStyle().bigText(sb.toString()))
      .setVisibility(Notification.VISIBILITY_PUBLIC)
      .setAutoCancel(true)
      .setContentIntent(pi)
      .build());
  }

  void stopAll() {
    boolean was = running;
    h.removeCallbacks(stopper);
    release();
    running = false;
    stopForeground(true);
    if (was && !testMode) postPending();
    testMode = false;
    stopSelf();
  }

  @Override public void onDestroy() { release(); running = false; super.onDestroy(); }
}
