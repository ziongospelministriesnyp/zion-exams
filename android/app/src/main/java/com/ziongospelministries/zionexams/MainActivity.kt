package com.ziongospelministries.zionexams

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.content.pm.PackageManager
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
import android.webkit.JavascriptInterface
import android.net.http.SslError
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.installations.FirebaseInstallations

/**
 * Public JavaScript bridge for the trusted ZION EXAMS WebView.
 * Only exposes the current installation's own Firebase test IDs on user request.
 */
class ZionFirebaseDiagnosticsBridge(private val activity: MainActivity) {
    @JavascriptInterface
    fun showDeviceIds() {
        activity.showFirebaseDeviceIdsFromWeb()
    }
}

class MainActivity : Activity() {
    private lateinit var webView: WebView

    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var backHandling = false
    private var lastHomeBackPressedAt = 0L
    private var backInvokedCallback: OnBackInvokedCallback? = null
    private var notificationReceiverRegistered = false
    private val notificationReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val title = intent?.getStringExtra("title") ?: "ZION EXAMS"
            val body = intent?.getStringExtra("body") ?: "You have a new announcement."
            Toast.makeText(this@MainActivity, "$title: $body", Toast.LENGTH_LONG).show()
        }
    }


    companion object {
        @Volatile var isVisible = false
        const val ACTION_SHOW_IN_APP_NOTIFICATION = "com.ziongospelministries.zionexams.SHOW_IN_APP_NOTIFICATION"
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

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(ACTION_SHOW_IN_APP_NOTIFICATION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(notificationReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(notificationReceiver, filter)
        }
        notificationReceiverRegistered = true
        isVisible = true
    }

    override fun onStop() {
        isVisible = false
        if (notificationReceiverRegistered) {
            try { unregisterReceiver(notificationReceiver) } catch (_: Exception) {}
            notificationReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // Re-assert the secure flag whenever the app returns to the foreground.
        enforceScreenCaptureProtection()
    }


    fun showFirebaseDeviceIdsFromWeb() {
        runOnUiThread { showFirebaseDeviceIds() }
    }

    private fun copyFirebaseIdentifier(label: String, value: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, "$label copied.", Toast.LENGTH_SHORT).show()
    }

    private fun showFirebaseDeviceIds() {
        val dialog = AlertDialog.Builder(this)
            .setTitle("Firebase test device IDs")
            .setMessage("Fetching this app installation's Firebase identifiers…")
            .setNegativeButton("Close", null)
            .setNeutralButton("Copy Firebase ID", null)
            .setPositiveButton("Copy FCM token", null)
            .create()

        dialog.show()
        val copyFidButton = dialog.getButton(AlertDialog.BUTTON_NEUTRAL)
        val copyTokenButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        copyFidButton.isEnabled = false
        copyTokenButton.isEnabled = false

        var installationId: String? = null
        var fcmToken: String? = null
        var installationFinished = false
        var tokenFinished = false

        fun updateIdentifiers() {
            if (!installationFinished || !tokenFinished || !dialog.isShowing) return

            val fid = installationId
            val token = fcmToken
            dialog.setMessage(
                "Firebase Installation ID (In-App Messaging test):\n" +
                    (fid ?: "Unavailable") +
                    "\n\nFCM registration token (push notification test):\n" +
                    (token ?: "Unavailable") +
                    "\n\nUse the matching identifier in Firebase Console's Test on device panel."
            )

            copyFidButton.isEnabled = !fid.isNullOrBlank()
            copyTokenButton.isEnabled = !token.isNullOrBlank()
            copyFidButton.setOnClickListener {
                fid?.let { copyFirebaseIdentifier("Firebase Installation ID", it) }
            }
            copyTokenButton.setOnClickListener {
                token?.let { copyFirebaseIdentifier("FCM registration token", it) }
            }
        }

        FirebaseInstallations.getInstance().id.addOnCompleteListener { task ->
            installationId = if (task.isSuccessful) task.result else null
            installationFinished = true
            updateIdentifiers()
        }

        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            fcmToken = if (task.isSuccessful) task.result else null
            tokenFinished = true
            updateIdentifiers()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = android.app.NotificationChannel(
                ZionFirebaseMessagingService.CHANNEL_ID,
                "ZION EXAMS announcements",
                android.app.NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Exam updates and announcements from ZION EXAMS"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 250, 500)
            }
            getSystemService(android.app.NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7001)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createNotificationChannel()
        requestNotificationPermissionIfNeeded()
        FirebaseMessaging.getInstance().subscribeToTopic("zion-exams-all")
        enforceScreenCaptureProtection()
        window.statusBarColor = Color.rgb(15, 107, 99)
        window.navigationBarColor = Color.rgb(20, 33, 61)

        val appVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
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
                userAgentString = "$userAgentString ZIONEXAMS-ANDROID/$appVersion"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    safeBrowsingEnabled = true
                }
            }
        }

        webView.addJavascriptInterface(ZionFirebaseDiagnosticsBridge(this), "ZionFirebaseDiagnostics")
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

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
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
