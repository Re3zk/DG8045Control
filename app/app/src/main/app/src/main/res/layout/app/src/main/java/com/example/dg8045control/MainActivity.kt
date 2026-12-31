package com.example.dg8045control

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Bundle
import android.view.View
import android.webkit.SslErrorHandler
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val routerHost = "192.168.1.1"
    private val routerUrl = "https://192.168.1.1/"

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar

    private var savedUser = "admin"
    private var savedPass = ""
    private var autoLoginAttempted = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)

        loadCredentials()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
        }

        webView.webViewClient = object : WebViewClient() {

            // تخطي تحذير الشهادة المحلية (HTTPS) للراوتر فقط
            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                if (error?.url?.contains(routerHost) == true) {
                    handler?.proceed()
                } else {
                    handler?.cancel()
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progressBar.visibility = View.GONE
                // انتظار بسيط لضمان تحميل حقول الدخول
                webView.postDelayed({ injectAutoLogin() }, 500)
            }
        }

        // الأزرار العلوية
        findViewById<Button>(R.id.btnRefresh).setOnClickListener {
            autoLoginAttempted = false
            webView.reload()
        }
        findViewById<Button>(R.id.btnSettings).setOnClickListener {
            showSettingsDialog()
        }

        // أزرار التنقل السريع السفلية
        findViewById<Button>(R.id.btnWifi).setOnClickListener {
            navigateToSection("#home_network", listOf("Home Network", "WLAN Settings", "Wi-Fi"))
        }
        findViewById<Button>(R.id.btnDevices).setOnClickListener {
            navigateToSection("#lan_devices", listOf("LAN Devices", "WLAN Access", "Connected Devices"))
        }
        findViewById<Button>(R.id.btnBlock).setOnClickListener {
            navigateToSection("#mac_filter", listOf("WLAN Filtering", "MAC Filter", "Access Control"))
        }
        findViewById<Button>(R.id.btnSchedule).setOnClickListener {
            navigateToSection("#parent_control", listOf("Parental Control", "Time Control"))
        }
        findViewById<Button>(R.id.btnSpeed).setOnClickListener {
            navigateToSection("#bandwidth", listOf("Bandwidth Control", "QoS", "Internet"))
        }

        webView.loadUrl(routerUrl)

        if (savedPass.isEmpty()) {
            showSettingsDialog()
        }
    }

    private fun loadCredentials() {
        val prefs = getSharedPreferences("router_prefs", MODE_PRIVATE)
        savedUser = prefs.getString("user", "admin") ?: "admin"
        savedPass = prefs.getString("pass", "") ?: ""
    }

    private fun saveCredentials(user: String, pass: String) {
        val prefs = getSharedPreferences("router_prefs", MODE_PRIVATE)
        prefs.edit()
            .putString("user", user.trim())
            .putString("pass", pass)
            .apply()
        savedUser = user.trim()
        savedPass = pass
        autoLoginAttempted = false
        webView.loadUrl(routerUrl)
    }

    private fun injectAutoLogin() {
        if (savedPass.isEmpty() || autoLoginAttempted) return

        val safeUser = savedUser.replace("'", "\\'")
        val safePass = savedPass.replace("'", "\\'")

        val js = """
            (function() {
                var userInput = document.getElementById('index_username')
                    || document.getElementById('txt_Username')
                    || document.querySelector('input[type="text"]');
                var passInput = document.getElementById('password')
                    || document.getElementById('txt_Password')
                    || document.querySelector('input[type="password"]');
                var loginBtn = document.getElementById('loginbtn')
                    || document.getElementById('button_login')
                    || document.querySelector('button[type="submit"], input[type="button"], input[type="submit"]');

                if (userInput && passInput && userInput.offsetParent !== null) {
                    userInput.value = '$safeUser';
                    userInput.dispatchEvent(new Event('input', { bubbles: true }));
                    userInput.dispatchEvent(new Event('change', { bubbles: true }));

                    passInput.value = '$safePass';
                    passInput.dispatchEvent(new Event('input', { bubbles: true }));
                    passInput.dispatchEvent(new Event('change', { bubbles: true }));

                    setTimeout(function() {
                        if (loginBtn) loginBtn.click();
                    }, 300);
                    return 'ok';
                }
                return 'skip';
            })();
        """.trimIndent()

        webView.evaluateJavascript(js) { result ->
            if (result?.contains("ok") == true) {
                autoLoginAttempted = true
            }
        }
    }

    private fun navigateToSection(hashRoute: String, keywords: List<String>) {
        val kwArray = keywords.joinToString(",") { "'$it'" }
        val js = """
            (function() {
                var kws = [$kwArray];
                var links = document.querySelectorAll('a, li, span, div');
                for (var i = 0; i < links.length; i++) {
                    var txt = (links[i].innerText || '').trim().toLowerCase();
                    for (var j = 0; j < kws.length; j++) {
                        if (txt === kws[j].toLowerCase() && links[i].offsetParent !== null) {
                            links[i].click();
                            return 'clicked';
                        }
                    }
                }
                window.location.hash = '$hashRoute';
                return 'hash';
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    private fun showSettingsDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }

        val userEdit = EditText(this).apply {
            hint = "اسم المستخدم (UserName)"
            setText(savedUser)
        }
        val passEdit = EditText(this).apply {
            hint = "كلمة السر (Password)"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(savedPass)
        }

        layout.addView(userEdit)
        layout.addView(passEdit)

        AlertDialog.Builder(this)
            .setTitle("بيانات دخول الراوتر")
            .setView(layout)
            .setPositiveButton("حفظ ودخول") { _, _ ->
                saveCredentials(userEdit.text.toString(), passEdit.text.toString())
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }
}
