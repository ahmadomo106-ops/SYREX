package com.khayt.game;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** بعد تثبيت تحديث أو إعادة تشغيل الموبايل: نرجّع جدولة الفحص بدون ما يفتح اللاعب اللعبة. */
public class UpdatedReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(a) || Intent.ACTION_BOOT_COMPLETED.equals(a)) {
            UpdateJob.schedule(c);
        }
    }
}
