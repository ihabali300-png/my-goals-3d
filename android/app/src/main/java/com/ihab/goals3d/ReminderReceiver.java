package com.ihab.goals3d;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Reminder.notifyNow(c);
        Reminder.schedule(c);
    }
}
