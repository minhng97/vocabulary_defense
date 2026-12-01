package com.vocabdefense.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nhận báo thức: từ vựng mỗi giờ (ACTION_WORD) hoặc nhắc điểm danh (ACTION_ONE). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION_WORD -> Reminders.onWordAlarm(context)
            Reminders.ACTION_ONE -> Reminders.onOneAlarm(
                context,
                intent.getIntExtra("id", 0),
                intent.getStringExtra("title") ?: "",
                intent.getStringExtra("body") ?: ""
            )
        }
    }
}
