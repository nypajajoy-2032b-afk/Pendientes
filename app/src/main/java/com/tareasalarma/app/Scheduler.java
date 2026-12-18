package com.tareasalarma.app;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Calendar;
import java.util.Locale;

public class Scheduler {
  static void save(Context c, String json) { c.getSharedPreferences("app", 0).edit().putString("state", json).apply(); }
  static JSONObject state(Context c) {
    try { return new JSONObject(c.getSharedPreferences("app", 0).getString("state", "{}")); } catch (Exception e) { return new JSONObject(); }
  }
  static String ymd(Calendar k) {
    return String.format(Locale.US, "%04d-%02d-%02d", k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH));
  }
  static JSONArray pending(JSONObject st, String day) {
    JSONArray out = new JSONArray();
    JSONObject t = st.optJSONObject("tasks");
    if (t == null) return out;
    JSONArray a = t.optJSONArray(day);
    if (a == null) return out;
    for (int i = 0; i < a.length(); i++) {
      JSONObject o = a.optJSONObject(i);
      if (o != null && !o.optBoolean("done")) out.put(o);
    }
    return out;
  }
  static int pendingToday(Context c) { return pending(state(c), ymd(Calendar.getInstance())).length(); }

  static long next(Context c) {
    try {
      JSONObject st = state(c);
      JSONObject al = st.optJSONObject("alarm");
      if (al == null || !al.optBoolean("on")) return -1;
      String[] p = al.optString("time", "08:00").split(":");
      int h = Integer.parseInt(p[0]), m = Integer.parseInt(p[1]);
      int every = Integer.parseInt(al.optString("every", "0"));
      long now = System.currentTimeMillis() + 1000;
      Calendar day = Calendar.getInstance();
      for (int d = 0; d < 30; d++) {
        if (pending(st, ymd(day)).length() > 0) {
          Calendar s = (Calendar) day.clone();
          s.set(Calendar.HOUR_OF_DAY, h); s.set(Calendar.MINUTE, m); s.set(Calendar.SECOND, 0); s.set(Calendar.MILLISECOND, 0);
          long start = s.getTimeInMillis();
          Calendar e = (Calendar) day.clone();
          e.set(Calendar.HOUR_OF_DAY, 23); e.set(Calendar.MINUTE, 59); e.set(Calendar.SECOND, 59);
          if (every <= 0) {
            if (start > now) return start;
          } else {
            long step = every * 60000L, t = start;
            if (t <= now) t = start + ((now - start) / step + 1) * step;
            if (t <= e.getTimeInMillis()) return t;
          }
        }
        day.add(Calendar.DAY_OF_MONTH, 1);
      }
    } catch (Exception ex) { }
    return -1;
  }

  static void schedule(Context c) {
    AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    Intent ri = new Intent(c, AlarmReceiver.class).setAction("com.tareasalarma.RING");
    PendingIntent op = PendingIntent.getBroadcast(c, 1, ri, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    am.cancel(op);
    long t = next(c);
    if (t < 0) return;
    PendingIntent show = PendingIntent.getActivity(c, 2, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), op);
  }
}
