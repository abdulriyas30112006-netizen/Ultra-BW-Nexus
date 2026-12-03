package com.ultrabw.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.webkit.DownloadListener
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var offlineContainer: LinearLayout
    private lateinit var offlineTitle: TextView
    private lateinit var connectivityManager: ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    // Replace with your live HTTPS website URL and domain host
    private val targetUrl = "https://ultra-bw-nexus.netlify.app"
    private val allowedHost = "ultra-bw-nexus.netlify.app"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        connectivityManager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#06070C"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        offlineContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(56, 56, 56, 56)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        offlineTitle = TextView(this).apply {
            text = "Online Only App — Internet Required"
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 16)
        }

        val offlineSub = TextView(this).apply {
            text = "Please connect to mobile data or Wi-Fi to access ULTRA BW."
            setTextColor(Color.parseColor("#9AA1B8"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 28)
        }

        val retryBtn = Button(this).apply {
            text = "Retry Connection"
            setBackgroundColor(Color.parseColor("#FF6A24"))
            setTextColor(Color.WHITE)
            setOnClickListener { checkAndLoadSite() }
        }

        offlineContainer.addView(offlineTitle)
        offlineContainer.addView(offlineSub)
        offlineContainer.addView(retryBtn)

        webView = WebView(this).apply {
            setBackgroundColor(Color.parseColor("#06070C"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        }

        rootLayout.addView(offlineContainer)
        rootLayout.addView(webView)
        setContentView(rootLayout)

        setupSecureWebView()
        setupBackNavigation()
        checkAndLoadSite()
    }

    private fun setupSecureWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            // Online-only & strict security configuration
            allowFileAccess = false
            allowContentAccess = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return true
                if (uri.scheme != "https") {
                    return true
                }
                val host = uri.host ?: return true
                return if (host == allowedHost || host.endsWith(".$allowedHost")) {
                    false
                } else {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true && !hasValidatedInternet()) {
                    showOfflineScreen("Connection lost. Internet is required.")
                }
            }
        }

        webView.setDownloadListener(DownloadListener { url, _, _, _, _ ->
            if (url.startsWith("https://")) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } else {
                Toast.makeText(this, "Blocked insecure download link", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun checkAndLoadSite() {
        if (!hasValidatedInternet()) {
            showOfflineScreen("No Internet Connection")
            return
        }
        offlineContainer.visibility = View.GONE
        webView.visibility = View.VISIBLE
        if (webView.url == null) {
            webView.loadUrl(targetUrl)
        } else {
            webView.reload()
        }
    }

    private fun showOfflineScreen(message: String) {
        offlineTitle.text = message
        webView.visibility = View.GONE
        offlineContainer.visibility = View.VISIBLE
    }

    private fun hasValidatedInternet(): Boolean {
        val activeNet = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(activeNet) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    override fun onStart() {
        super.onStart()
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                runOnUiThread {
                    if (offlineContainer.visibility == View.VISIBLE && hasValidatedInternet()) {
                        checkAndLoadSite()
                    }
                }
            }

            override fun onLost(network: Network) {
                runOnUiThread {
                    if (!hasValidatedInternet()) {
                        showOfflineScreen("Offline — Internet Required")
                    }
                }
            }
        }
        networkCallback = cb
        connectivityManager.registerNetworkCallback(request, cb)
    }

    override fun onStop() {
        networkCallback?.let {
            runCatching { connectivityManager.unregisterNetworkCallback(it) }
        }
        networkCallback = null
        super.onStop()
    }
}
