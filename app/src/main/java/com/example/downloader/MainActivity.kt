package com.example.downloader

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var rootContainer: FrameLayout
    private lateinit var mainWebView: WebView
    private lateinit var innerBrowserContainer: LinearLayout
    private lateinit var innerWebView: WebView
    private lateinit var innerUrlText: TextView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CookieManager.getInstance().setAcceptCookie(true)

        rootContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#070d0a"))
        }

        mainWebView = WebView(this).apply {
            configureWebSettings(this, allowLocalHttp = true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            addJavascriptInterface(Bridge(), "AndroidBridge")
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val target = request?.url?.toString() ?: return false
                    if (target.startsWith("file:///android_asset/") ||
                        target.startsWith("http://127.0.0.1") ||
                        target.startsWith("http://localhost")
                    ) {
                        return false
                    }
                    openInnerBrowser(target)
                    return true
                }
            }
            webChromeClient = WebChromeClient()
            loadUrl("file:///android_asset/index.html")
        }

        innerBrowserContainer = createInnerBrowserOverlay()

        rootContainer.addView(
            mainWebView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.addView(
            innerBrowserContainer,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(rootContainer)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    innerBrowserContainer.visibility == View.VISIBLE -> {
                        if (innerWebView.canGoBack()) innerWebView.goBack()
                        else closeInnerBrowser()
                    }
                    mainWebView.canGoBack() -> mainWebView.goBack()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebSettings(webView: WebView, allowLocalHttp: Boolean) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_DEFAULT
            if (allowLocalHttp) {
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            userAgentString =
                "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createInnerBrowserOverlay(): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#070d0a"))
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 14, 16, 14)
            setBackgroundColor(Color.parseColor("#0b1610"))
        }

        val btnBack = Button(this).apply {
            text = "رجوع"
            setTextColor(Color.parseColor("#ecd086"))
            setBackgroundColor(Color.parseColor("#14291f"))
            setOnClickListener {
                if (innerWebView.canGoBack()) innerWebView.goBack()
                else closeInnerBrowser()
            }
        }

        innerUrlText = TextView(this).apply {
            text = "about:blank"
            setTextColor(Color.parseColor("#9eb0a5"))
            textSize = 12f
            maxLines = 1
            setPadding(16, 0, 16, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnClose = Button(this).apply {
            text = "إغلاق"
            setTextColor(Color.parseColor("#ecd086"))
            setBackgroundColor(Color.parseColor("#14291f"))
            setOnClickListener { closeInnerBrowser() }
        }

        bar.addView(btnBack)
        bar.addView(innerUrlText)
        bar.addView(btnClose)

        innerWebView = WebView(this).apply {
            configureWebSettings(this, allowLocalHttp = false)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    innerUrlText.text = url ?: ""
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString() ?: return true
                    return !(url.startsWith("https://") || url.startsWith("http://"))
                }
            }
            webChromeClient = WebChromeClient()
        }

        container.addView(bar)
        container.addView(
            innerWebView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        return container
    }

    private fun openInnerBrowser(url: String) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return
        innerUrlText.text = url
        innerBrowserContainer.visibility = View.VISIBLE
        innerWebView.loadUrl(url)
    }

    private fun closeInnerBrowser() {
        innerBrowserContainer.visibility = View.GONE
        innerWebView.loadUrl("about:blank")
    }

    private inner class Bridge {
        @JavascriptInterface
        fun openInternalWebView(url: String) {
            Handler(Looper.getMainLooper()).post {
                openInnerBrowser(url)
            }
        }

        @JavascriptInterface
        fun getStorageInfo(): String {
            return try {
                val stat = StatFs(Environment.getExternalStorageDirectory().path)
                val total = stat.blockCountLong * stat.blockSizeLong
                val free = stat.availableBlocksLong * stat.blockSizeLong
                JSONObject().put("total", total).put("free", free).toString()
            } catch (e: Exception) {
                "{}"
            }
        }
    }

    override fun onDestroy() {
        innerWebView.destroy()
        mainWebView.destroy()
        super.onDestroy()
    }
}
