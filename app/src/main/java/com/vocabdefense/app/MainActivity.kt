package com.vocabdefense.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.webkit.WebViewAssetLoader

/**
 * Vocabulary Defense — vỏ Android: 1 WebView chạy file assets/index.html (hub + 6 mini game).
 * - Trang được phục vụ ở https://appassets.androidplatform.net/assets/ (WebViewAssetLoader) → localStorage và iframe chung 1 origin.
 * - Cầu nối JS `VocabNative` (VocabBridge): hẹn thông báo nhắc từ, xin quyền thông báo, giọng đọc Text-to-Speech.
 * - Toàn màn hình (ẩn thanh trạng thái / điều hướng, vuốt mép để hiện lại); chừa chỗ tai thỏ và bàn phím.
 */
class MainActivity : AppCompatActivity() {

    lateinit var web: WebView
        private set
    var tts: TtsHelper? = null
        private set

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) web.evaluateJavascript("try{notiSync()}catch(e){}", null)
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Reminders.createChannel(this)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = lp
        }

        web = WebView(this)
        web.setBackgroundColor(Color.parseColor("#06040D"))
        setContentView(web)
        hideSystemBars()

        // Chừa chỗ tai thỏ / camera đục lỗ và bàn phím (thanh hệ thống đã ẩn)
        ViewCompat.setOnApplyWindowInsetsListener(web) { v, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(cut.left, cut.top, cut.right, maxOf(cut.bottom, ime.bottom))
            insets
        }

        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false   // nhạc nền / tiếng hiệu ứng chạy ngay
            allowFileAccess = false
            allowContentAccess = false
            textZoom = 100                             // không bị phóng chữ theo cài đặt cỡ chữ hệ thống
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (url.host == "appassets.androidplatform.net") return false
                // Liên kết ngoài (vd. trang ủng hộ) mở bằng trình duyệt
                return try { startActivity(Intent(Intent.ACTION_VIEW, url)); true } catch (e: Exception) { true }
            }
        }

        tts = TtsHelper(this) { js -> runOnUiThread { web.evaluateJavascript(js, null) } }
        web.addJavascriptInterface(VocabBridge(this), "VocabNative")

        if (savedInstanceState == null) web.loadUrl(START_URL) else web.restoreState(savedInstanceState)

        // Nút Back: đóng menu / game đang mở; không còn gì để đóng thì đưa app ra nền (không tắt hẳn)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript("(function(){try{return window.__appBack?window.__appBack():'no'}catch(e){return 'no'}})()") { r ->
                    if (r == null || r.contains("no")) moveTaskToBack(true)
                }
            }
        })
    }

    fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        web.onResume()
        web.resumeTimers()
    }

    override fun onPause() {
        // Ra nền: hẹn lại thông báo theo List đang chọn + lưu game, rồi dừng vẽ cho đỡ pin
        web.evaluateJavascript("try{notiSync()}catch(e){}", null)
        tts?.stop()
        web.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onDestroy() {
        tts?.shutdown()
        web.destroy()
        super.onDestroy()
    }

    companion object {
        const val START_URL = "https://appassets.androidplatform.net/assets/index.html"
    }
}
