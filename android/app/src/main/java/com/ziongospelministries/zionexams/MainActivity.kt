package com.ziongospelministries.zionexams

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import android.webkit.PermissionRequest
import android.webkit.SafeBrowsingResponse
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.net.http.SslError
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var backHandling = false
    private var lastHomeBackPressedAt = 0L
    private var backInvokedCallback: OnBackInvokedCallback? = null

    companion object {
        private const val APP_URL = "https://ziongospelministriesnyp.github.io/zion-exams/"
        private const val APP_HOST = "ziongospelministriesnyp.github.io"
        private const val FILE_CHOOSER_REQUEST = 4107

        // Compatibility for the currently published website version, which does not
        // yet expose its own in-app Back handler. This wraps only the main app renderer.
        private val ANDROID_BACK_SHIM = """
            (function () {
              if (typeof window.zionHandleAndroidBack === "function") return;
              var app = document.getElementById("app");
              if (!app || app.__zionAndroidBackShim) return;
              app.__zionAndroidBackShim = true;

              var stack = [];
              var restoring = false;
              function viewKey() {
                var bar = document.getElementById("bar");
                if (bar && !bar.hidden) return "exam";
                if (app.querySelector(".home-header")) return "home";
                var heading = app.querySelector("h1");
                var title = heading ? heading.textContent.trim() : "";
                if (!title && !app.querySelector(".meta")) return "home";
                if (app.querySelector(".meta")) return "entry:" + title;
                if (title === "My profile") return "profile";
                if (title === "Admin") return "admin";
                if (title === "Exam submitted" || title === "Your result") return "result";
                return title ? "page:" + title : "page";
              }

              var current = viewKey();
              var nativeReplace = app.replaceChildren.bind(app);
              app.replaceChildren = function () {
                var previousNodes = Array.prototype.slice.call(app.childNodes);
                var previousKey = current;
                var result = nativeReplace.apply(app, arguments);
                var nextKey = viewKey();
                if (restoring) {
                  current = nextKey;
                  return result;
                }
                if (nextKey === "home" || nextKey === "exam" || nextKey === "result") {
                  stack.length = 0;
                } else if (previousNodes.length && nextKey !== previousKey) {
                  stack.push({ key: previousKey, nodes: previousNodes });
                }
                current = nextKey;
                return result;
              };

              window.zionHandleAndroidBack = function () {
                var bar = document.getElementById("bar");
                if (bar && !bar.hidden) {
                  var dialog = document.querySelector('.modal[aria-label="Submit and return to exams"]');
                  if (dialog) dialog.remove();
                  else if (typeof window.confirmBackFromExam === "function") window.confirmBackFromExam();
                  return "handled";
                }

                if (location.hash) history.replaceState(null, "", location.pathname + location.search);
                if (stack.length) {
                  var previous = stack.pop();
                  restoring = true;
                  app.replaceChildren.apply(app, previous.nodes);
                  restoring = false;
                  current = previous.key;
                  return "handled";
                }
                if (current !== "home") {
                  if (typeof window.showList === "function") window.showList();
                  return "handled";
                }
                return "home";
              };
            })();
        """.trimIndent()
    }

    /**
     * Apply screenshot and screen-recording protection to the entire native Activity.
     * All WebView pages are hosted in this Activity, so this covers every in-app screen.
     */
    private fun enforceScreenCaptureProtection() {
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)

        // Android 13+ can also omit this Activity's preview from the Recents screen.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-assert the secure flag whenever the app returns to the foreground.
        enforceScreenCaptureProtection()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enforceScreenCaptureProtection()
        window.statusBarColor = Color.rgb(15, 107, 99)
        window.navigationBarColor = Color.rgb(20, 33, 61)

        WebView.setWebContentsDebuggingEnabled(false)
        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(242, 245, 250))
            isLongClickable = false
            setOnLongClickListener { true }
            isHapticFeedbackEnabled = true

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                cacheMode = WebSettings.LOAD_DEFAULT
                // Informational only. The server must never treat this as authentication.
                userAgentString = "$userAgentString ZIONEXAMS-ANDROID/1.0"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
            }
        }

        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)

        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                super.onPageFinished(view, url)
                view.evaluateJavascript(ANDROID_BACK_SHIM, null)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest
            ): Boolean {
                val uri = request.url
                if (!request.isForMainFrame) return false
                if (uri.scheme == "https" && uri.host == APP_HOST) return false

                // Keep external pages outside the exam WebView.
                if (uri.scheme == "https" || uri.scheme == "mailto" || uri.scheme == "tel") {
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                        true
                    } catch (_: Exception) {
                        true
                    }
                }
                return true
            }

            @Suppress("DEPRECATION")
            override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                val uri = Uri.parse(url)
                if (uri.scheme == "https" && uri.host == APP_HOST) return false
                if (uri.scheme == "https" || uri.scheme == "mailto" || uri.scheme == "tel") {
                    return try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                        true
                    } catch (_: Exception) {
                        true
                    }
                }
                return true
            }

            override fun onReceivedSslError(
                view: WebView,
                handler: SslErrorHandler,
                error: SslError
            ) {
                handler.cancel()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                super.onReceivedError(view, request, error)
                // Leave the built-in page state intact; the PWA shows its offline warning.
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams
            ): Boolean {
                this@MainActivity.fileChooserCallback?.onReceiveValue(null)
                this@MainActivity.fileChooserCallback = filePathCallback
                return try {
                    startActivityForResult(fileChooserParams.createIntent(), FILE_CHOOSER_REQUEST)
                    true
                } catch (_: Exception) {
                    this@MainActivity.fileChooserCallback = null
                    false
                }
            }

            override fun onPermissionRequest(request: PermissionRequest) {
                request.deny()
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message
            ): Boolean = false
        }

        // Keep the WebView clear of Android's system bars and display cutouts.
        // Use only actual system-safe insets; extra decorative margins reduce
        // the usable exam area, especially when the device is in landscape.
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(20, 33, 61))
        }
        val topSystemSpace = View(this).apply {
            setBackgroundColor(Color.rgb(15, 107, 99))
        }
        val bottomSystemSpace = View(this).apply {
            setBackgroundColor(Color.rgb(20, 33, 61))
        }
        val appColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                topSystemSpace,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0
                )
            )
            addView(
                webView,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
            addView(
                bottomSystemSpace,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0
                )
            )
        }
        root.addView(
            appColumn,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            root.setOnApplyWindowInsetsListener { _, insets ->
                val safeInsets = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                topSystemSpace.layoutParams = topSystemSpace.layoutParams.apply {
                    height = safeInsets.top
                }
                bottomSystemSpace.layoutParams = bottomSystemSpace.layoutParams.apply {
                    height = safeInsets.bottom
                }
                // Keep content clear of camera/display cutouts in landscape too.
                appColumn.setPadding(safeInsets.left, 0, safeInsets.right, 0)
                appColumn.requestLayout()
                insets
            }
        } else {
            root.fitsSystemWindows = true
        }
        setContentView(root)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) root.requestApplyInsets()

        // Android 13+ delivers system Back through OnBackInvokedDispatcher.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback { handleBackPress() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                callback
            )
            backInvokedCallback = callback
        }

        if (savedInstanceState != null && webView.restoreState(savedInstanceState) != null) {
            // Restored the current page.
        } else {
            webView.loadUrl(APP_URL)
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != FILE_CHOOSER_REQUEST) return
        val callback = fileChooserCallback ?: return
        fileChooserCallback = null
        callback.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(resultCode, data)
        )
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Android 13+ uses the registered OnBackInvokedCallback above.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            handleBackPress()
        }
    }

    private fun handleBackPress() {
        if (!::webView.isInitialized || backHandling) return
        backHandling = true

        // Restore the previous app screen first; an active exam keeps its safeguard.
        webView.evaluateJavascript(
            "(function(){return typeof window.zionHandleAndroidBack === 'function' ? window.zionHandleAndroidBack() : 'unhandled';})()"
        ) { result ->
            backHandling = false
            if (result == "\"home\"") {
                handleHomeBackPress()
            } else {
                // Any in-app navigation resets the double-Back exit timer.
                lastHomeBackPressedAt = 0L
                if (result != "\"handled\"") {
                    if (webView.canGoBack()) {
                        webView.goBack()
                    } else {
                        handleHomeBackPress()
                    }
                }
            }
        }
    }

    private fun handleHomeBackPress() {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastHomeBackPressedAt <= 2000L) {
            lastHomeBackPressedAt = 0L
            finish()
        } else {
            lastHomeBackPressedAt = now
            Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show()
        }
    }
    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            backInvokedCallback?.let {
                onBackInvokedDispatcher.unregisterOnBackInvokedCallback(it)
            }
            backInvokedCallback = null
        }
        if (::webView.isInitialized) {
            fileChooserCallback?.onReceiveValue(null)
            fileChooserCallback = null
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.removeAllViews()
            webView.destroy()
        }
        super.onDestroy()
    }
}
