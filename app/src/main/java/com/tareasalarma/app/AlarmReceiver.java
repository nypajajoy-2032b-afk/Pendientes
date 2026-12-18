package com.tareasalarma.app;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
  @Override public void onReceive(Context c, Intent i) {
    if ("com.tareasalarma.RING".equals(i.getAction()) && Scheduler.pendingToday(c) > 0) {
      c.startForegroundService(new Intent(c, AlarmService.class).setAction("START"));
    } else {
      Scheduler.schedule(c);
    }
  }
}
