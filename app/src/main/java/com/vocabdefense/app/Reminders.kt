package com.vocabdefense.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

/**
 * Nhắc từ vựng lên điện thoại — chạy cả khi app đã đóng / sau khi khởi động lại máy.
 * Hub (index.html) gửi kế hoạch qua VocabNative.schedule(json); ở đây:
 *  - Từ vựng (id ≥ 1000): lấy 1 vòng các từ theo đúng thứ tự (mỗi lần 1 từ) + khoảng cách `step` (mặc định 60 phút),
 *    lưu lại rồi hẹn chuỗi báo thức: mỗi lần báo hiện 1 từ, hẹn lần kế tiếp (vòng lại từ đầu khi hết List) → không bao giờ hết lịch.
 *  - Nhắc điểm danh (id < 1000): hẹn đúng giờ trong kế hoạch.
 * Dùng setAndAllowWhileIdle (không cần quyền báo thức chính xác): Android có thể lùi vài phút khi máy ngủ sâu.
 */
object Reminders {
    const val CHANNEL = "vocab_words"
    private const val PREF = "vocab_reminders"
    const val ACTION_WORD = "com.vocabdefense.app.WORD"
    const val ACTION_ONE = "com.vocabdefense.app.ONE"
    private const val WORD_REQ = 7000
    private const val NOTIF_WORD = 1
    private const val DEFAULT_STEP = 60 * 60 * 1000L

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, ctx.getString(R.string.channel_words), NotificationManager.IMPORTANCE_DEFAULT)
        ch.description = ctx.getString(R.string.channel_words_desc)
        nm.createNotificationChannel(ch)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    /** Nhận kế hoạch từ trang web. */
    fun applyPlan(ctx: Context, json: String) {
        val arr = try { JSONArray(json) } catch (e: Exception) { JSONArray() }
        val words = ArrayList<JSONObject>()
        val ones = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optInt("id") >= 1000) words.add(o) else ones.put(o)
        }
        words.sortBy { it.optLong("at") }
        // 1 vòng từ theo thứ tự: dừng khi gặp lại từ đầu tiên
        val cycle = JSONArray()
        for (w in words) {
            if (cycle.length() > 0 && w.optString("title") == cycle.getJSONObject(0).optString("title")) break
            cycle.put(JSONObject().put("t", w.optString("title")).put("b", w.optString("body")))
        }
        val step = if (words.size >= 2) (words[1].optLong("at") - words[0].optLong("at")).coerceAtLeast(15 * 60 * 1000L) else DEFAULT_STEP
        val first = if (words.isNotEmpty()) words[0].optLong("at") else 0L

        // huỷ lịch cũ
        cancelOnes(ctx)
        cancel(ctx, wordIntent(ctx))

        prefs(ctx).edit()
            .putString("cycle", cycle.toString())
            .putLong("step", step)
            .putInt("idx", 0)
            .putLong("next", first)
            .putString("ones", ones.toString())
            .apply()

        if (cycle.length() > 0) setAlarm(ctx, first, wordIntent(ctx))
        scheduleOnes(ctx)
    }

    /** Sau khi khởi động lại máy / cập nhật app: hẹn lại từ dữ liệu đã lưu. */
    fun restore(ctx: Context) {
        val p = prefs(ctx)
        val cycle = JSONArray(p.getString("cycle", "[]"))
        if (cycle.length() > 0) {
            val step = p.getLong("step", DEFAULT_STEP)
            var next = p.getLong("next", 0L)
            val now = System.currentTimeMillis()
            if (next < now) next = now + step
            p.edit().putLong("next", next).apply()
            setAlarm(ctx, next, wordIntent(ctx))
        }
        scheduleOnes(ctx)
    }

    /** Báo thức từ vựng: hiện 1 từ, hẹn lần sau. */
    fun onWordAlarm(ctx: Context) {
        val p = prefs(ctx)
        val cycle = JSONArray(p.getString("cycle", "[]"))
        if (cycle.length() == 0) return
        val idx = p.getInt("idx", 0)
        val w = cycle.getJSONObject(idx % cycle.length())
        show(ctx, NOTIF_WORD, w.optString("t"), w.optString("b"))
        val step = p.getLong("step", DEFAULT_STEP)
        val next = System.currentTimeMillis() + step
        p.edit().putInt("idx", (idx + 1) % cycle.length()).putLong("next", next).apply()
        setAlarm(ctx, next, wordIntent(ctx))
    }

    fun onOneAlarm(ctx: Context, id: Int, title: String, body: String) {
        show(ctx, 100 + id, title, body)
    }

    @SuppressLint("MissingPermission") // đã kiểm tra quyền ngay bên dưới
    private fun show(ctx: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        createChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_word)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (e: SecurityException) {}
    }

    private fun wordIntent(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, WORD_REQ,
            Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_WORD),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun oneIntent(ctx: Context, o: JSONObject): PendingIntent {
        val id = o.optInt("id")
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_ONE)
            .putExtra("id", id).putExtra("title", o.optString("title")).putExtra("body", o.optString("body"))
        return PendingIntent.getBroadcast(ctx, 8000 + id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun scheduleOnes(ctx: Context) {
        val ones = JSONArray(prefs(ctx).getString("ones", "[]"))
        val now = System.currentTimeMillis()
        for (i in 0 until ones.length()) {
            val o = ones.getJSONObject(i)
            val at = o.optLong("at")
            if (at > now) setAlarm(ctx, at, oneIntent(ctx, o))
        }
    }

    private fun cancelOnes(ctx: Context) {
        val ones = JSONArray(prefs(ctx).getString("ones", "[]"))
        for (i in 0 until ones.length()) cancel(ctx, oneIntent(ctx, ones.getJSONObject(i)))
    }

    private fun setAlarm(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.set(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancel(ctx: Context, pi: PendingIntent) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pi)
    }
}
