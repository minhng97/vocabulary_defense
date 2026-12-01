package com.vocabdefense.app

import android.webkit.JavascriptInterface
import java.util.concurrent.atomic.AtomicInteger

/**
 * Cầu nối `window.VocabNative` cho trang web (hub đã có sẵn chỗ gọi, xem notiSync / notiAsk trong index.html):
 *  - schedule(json): nhận kế hoạch [{id, at(ms), title, body}] — id ≥ 1000 là từ vựng (lần lượt, mỗi `step`),
 *    id < 1000 là nhắc điểm danh. Mảng rỗng = huỷ hết.
 *  - requestPermission(): xin quyền thông báo (Android 13+).
 *  - speak / stop / voices / nextId: giọng đọc Text-to-Speech cho shim speechSynthesis (WebView không có sẵn).
 * Các hàm này chạy trên luồng nền của WebView.
 */
class VocabBridge(private val act: MainActivity) {
    private val ids = AtomicInteger(0)

    @JavascriptInterface
    fun schedule(json: String?) {
        Reminders.applyPlan(act.applicationContext, json ?: "[]")
    }

    @JavascriptInterface
    fun requestPermission() {
        act.runOnUiThread { act.askNotificationPermission() }
    }

    @JavascriptInterface
    fun nextId(): Int = ids.incrementAndGet()

    @JavascriptInterface
    fun voices(): String = act.tts?.voicesJson() ?: "[]"

    @JavascriptInterface
    fun speak(id: Int, text: String?, lang: String?, rate: Double, pitch: Double, volume: Double) {
        act.tts?.speak(id, text ?: "", lang ?: "en-US", rate.toFloat(), pitch.toFloat(), volume.toFloat())
    }

    @JavascriptInterface
    fun stop() {
        act.tts?.stop()
    }
}
