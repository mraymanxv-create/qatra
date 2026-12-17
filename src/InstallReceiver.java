package com.qatra.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

// يستقبل نتيجة التثبيت من النظام: يفتح نافذة التأكيد إن لزم، أو يعيد الأيقونة عند الفشل
public class InstallReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            try {
                Intent confirm = (Intent) i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(confirm);
                }
            } catch (Throwable t) {
                Updater.fail(c, "تعذّر فتح نافذة التثبيت");
            }
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            // التطبيق يُستبدل الآن بالنسخة الجديدة
        } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
            Updater.fail(c, null);
        } else {
            String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Updater.fail(c, "فشل التثبيت" + (m == null ? "" : ": " + m));
        }
    }
}
