package com.shiradar.app

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var store: ShiStore
    private lateinit var feedWebView: WebView
    private lateinit var browserWebView: WebView
    private lateinit var browserToolbar: LinearLayout
    private lateinit var urlInput: EditText
    private lateinit var progressBar: ProgressBar
    private lateinit var btnUa: Button
    private lateinit var tabFeed: Button
    private lateinit var tabBrowser: Button

    private var onBrowserTab = false
    private var desktopUa = false
    private var mobileUaString = ""
    private val desktopUaString =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

    private val injectorJs: String by lazy {
        assets.open("shi_injector.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        store = ShiStore(this)
        feedWebView = findViewById(R.id.feedWebView)
        browserWebView = findViewById(R.id.browserWebView)
        browserToolbar = findViewById(R.id.browserToolbar)
        urlInput = findViewById(R.id.urlInput)
        progressBar = findViewById(R.id.progressBar)
        btnUa = findViewById(R.id.btnUa)
        tabFeed = findViewById(R.id.tabFeed)
        tabBrowser = findViewById(R.id.tabBrowser)

        val bridge = ShiBridge(
            store = store,
            onOpenUrl = { target ->
                runOnUiThread {
                    switchTab(toBrowser = true)
                    browserWebView.loadUrl(target)
                }
            },
            onFeedChanged = {
                runOnUiThread {
                    feedWebView.evaluateJavascript("window.refreshShiFeed && window.refreshShiFeed();", null)
                }
            },
        )

        setupFeedWebView(bridge)
        setupBrowserWebView(bridge)
        wireToolbar()
        wireBackNavigation()

        feedWebView.loadUrl("file:///android_asset/feed.html")
        browserWebView.loadUrl("https://www.douyin.com/")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupFeedWebView(bridge: ShiBridge) {
        feedWebView.setBackgroundColor(Color.parseColor("#0B0E14"))
        feedWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            allowFileAccess = true
        }
        feedWebView.addJavascriptInterface(bridge, "ShiNative")
        feedWebView.webViewClient = WebViewClient()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupBrowserWebView(bridge: ShiBridge) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(browserWebView, true)

        browserWebView.setBackgroundColor(Color.parseColor("#0B0E14"))
        browserWebView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            mobileUaString = userAgentString
        }
        browserWebView.addJavascriptInterface(bridge, "ShiNative")

        browserWebView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (onBrowserTab && newProgress in 1..99) {
                    progressBar.visibility = View.VISIBLE
                    progressBar.progress = newProgress
                } else {
                    progressBar.visibility = View.GONE
                }
            }
        }

        browserWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val scheme = request?.url?.scheme ?: return false
                // Stay inside the built-in browser for http/https; block app-jump schemes from hijacking
                return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrBlank() && !urlInput.hasFocus()) {
                    urlInput.setText(url)
                }
                view?.evaluateJavascript(injectorJs, null)
            }
        }
    }

    private fun wireToolbar() {
        tabFeed.setOnClickListener { switchTab(toBrowser = false) }
        tabBrowser.setOnClickListener { switchTab(toBrowser = true) }
        findViewById<Button>(R.id.tabSettings).setOnClickListener { showSettingsDialog() }

        findViewById<Button>(R.id.btnBack).setOnClickListener {
            if (browserWebView.canGoBack()) browserWebView.goBack()
        }
        findViewById<Button>(R.id.btnReload).setOnClickListener { browserWebView.reload() }

        btnUa.setOnClickListener {
            desktopUa = !desktopUa
            browserWebView.settings.userAgentString = if (desktopUa) desktopUaString else mobileUaString
            btnUa.text = if (desktopUa) "电脑" else "手机"
            browserWebView.reload()
        }

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                val raw = urlInput.text.toString().trim()
                if (raw.isNotEmpty()) {
                    val dest = when {
                        raw.startsWith("http://") || raw.startsWith("https://") -> raw
                        raw.contains(".") && !raw.contains(" ") -> "https://$raw"
                        else -> "https://www.baidu.com/s?wd=${java.net.URLEncoder.encode(raw, "UTF-8")}"
                    }
                    browserWebView.loadUrl(dest)
                }
                urlInput.clearFocus()
                true
            } else false
        }

        findViewById<Button>(R.id.chipDouyin).setOnClickListener { browserWebView.loadUrl("https://www.douyin.com/") }
        findViewById<Button>(R.id.chipBili).setOnClickListener { browserWebView.loadUrl("https://m.bilibili.com/") }
        findViewById<Button>(R.id.chipTieba).setOnClickListener { browserWebView.loadUrl("https://tieba.baidu.com/f?kw=弱智吧") }
        findViewById<Button>(R.id.chipXhh).setOnClickListener { browserWebView.loadUrl("https://www.xiaoheihe.cn/community") }
    }

    private fun switchTab(toBrowser: Boolean) {
        onBrowserTab = toBrowser
        browserToolbar.visibility = if (toBrowser) View.VISIBLE else View.GONE
        browserWebView.visibility = if (toBrowser) View.VISIBLE else View.GONE
        feedWebView.visibility = if (toBrowser) View.GONE else View.VISIBLE
        if (!toBrowser) {
            progressBar.visibility = View.GONE
            feedWebView.evaluateJavascript("window.refreshShiFeed && window.refreshShiFeed();", null)
        }
        tabFeed.setTextColor(Color.parseColor(if (toBrowser) "#94A3B8" else "#F59E0B"))
        tabBrowser.setTextColor(Color.parseColor(if (toBrowser) "#F59E0B" else "#94A3B8"))
    }

    private fun showSettingsDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
        }
        val minRateInput = EditText(this).apply {
            hint = "自动入库最低 @ 率（0~100）"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(store.minMentionPct.toString())
        }
        val serverInput = EditText(this).apply {
            hint = "可选：共享后端地址（如 http://192.168.1.5:8788）"
            setText(store.serverUrl)
        }
        val passInput = EditText(this).apply {
            hint = "可选：共享后端进站口令"
            setText(store.passcode)
        }
        layout.addView(minRateInput)
        layout.addView(serverInput)
        layout.addView(passInput)

        AlertDialog.Builder(this)
            .setTitle("石山雷达设置")
            .setView(layout)
            .setPositiveButton("保存") { _, _ ->
                store.minMentionPct = minRateInput.text.toString().toIntOrNull() ?: 30
                store.serverUrl = serverInput.text.toString()
                store.passcode = passInput.text.toString()
                Toast.makeText(this, "已保存设置", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("清空本地石山池") { _, _ ->
                store.clearAll()
                feedWebView.evaluateJavascript("window.refreshShiFeed && window.refreshShiFeed();", null)
                Toast.makeText(this, "已清空本地缓存", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun wireBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (onBrowserTab && browserWebView.canGoBack()) {
                    browserWebView.goBack()
                } else if (onBrowserTab) {
                    switchTab(toBrowser = false)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }
}
