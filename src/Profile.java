package com.qatra.app;

import android.content.Context;
import android.os.Build;

// من المستخدم وما هاتفه: على أساسه تظهر الميزات أو تختفي
final class Profile {
    static boolean chosen(Context c) {
        return Store.sp(c).contains("who");
    }

    // 0 طالب ، 1 أعمل ، 2 متقاعد أو غير ذلك
    static int who(Context c) {
        return Store.sp(c).getInt("who", 0);
    }

    static boolean student(Context c) {
        return who(c) == 0;
    }

    static boolean samsung() {
        return "samsung".equalsIgnoreCase(Build.MANUFACTURER);
    }
}
