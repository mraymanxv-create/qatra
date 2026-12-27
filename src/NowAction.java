package com.qatra.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// أزرار بطاقة Now Bar ، وموعد إيقاظ التذكير المؤجل
public class NowAction extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if ("done".equals(a)) NowBar.done(c, i.getStringExtra("key"));
        else if ("snooze".equals(a)) NowBar.snooze(c, i.getStringExtra("key"), i.getStringExtra("title"));
        else NowBar.update(c);
    }
}
