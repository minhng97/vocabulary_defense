package com.vocabdefense.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Máy khởi động lại / app vừa cập nhật → báo thức cũ bị xoá, hẹn lại từ dữ liệu đã lưu. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Reminders.restore(context)
        }
    }
}
