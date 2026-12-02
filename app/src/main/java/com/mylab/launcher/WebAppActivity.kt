package com.mylab.launcher

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import org.json.JSONObject

/**
 * Shows one self-hosted app in a WebView. Mobile layout by default; the
 * "Desktop site" menu toggle switches the user agent and forces a wide viewport.
 */
class WebAppActivity : SecureActivity() {
    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_DESKTOP = "desktop"
        private const val STATE_DESKTOP = "desktop"

        private const val DESKTOP_VIEWPORT_JS = """
            (function(){
              var m=document.querySelector('meta[name="viewport"]');
              if(!m){m=document.createElement('meta');m.setAttribute('name','viewport');
                (document.head||document.documentElement).appendChild(m);}
              m.setAttribute('content','width=1280');
            })();
        """

        /**
         * Fills the login form. Returns 'none' (no form), 'present' (already filled),
         * 'filled', or 'submitted'. Uses the native value setter + input events so
         * React/Vue/Angular login pages notice the change.
         */
        private const val FILL_JS = """
            function(u,p,force,submit){
              function vis(e){return !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);}
              function setv(e,v){
                var d=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(e),'value');
                if(d&&d.set){d.set.call(e,v);}else{e.value=v;}
                e.dispatchEvent(new Event('input',{bubbles:true}));
                e.dispatchEvent(new Event('change',{bubbles:true}));
              }
              var all=Array.prototype.slice.call(document.querySelectorAll('input'));
              var pw=all.filter(function(e){return e.type==='password'&&vis(e)&&!e.disabled;})[0]||null;
              var types=['text','email','tel',''];
              var cands=all.filter(function(e){
                return types.indexOf((e.getAttribute('type')||'').toLowerCase())>=0&&vis(e)&&!e.disabled&&!e.readOnly;
              });
              var user=null;
              if(pw){
                var before=cands.filter(function(e){
                  return (!pw.form||e.form===pw.form)&&(e.compareDocumentPosition(pw)&Node.DOCUMENT_POSITION_FOLLOWING);
                });
                user=before.length?before[before.length-1]:null;
              } else if(cands.length===1){
                var c=cands[0];
                var hint=(c.name||'')+' '+(c.id||'')+' '+(c.getAttribute('autocomplete')||'');
                if(/user|login|email|ident|uid/i.test(hint)){user=c;}
              }
              if(!pw&&!user){return 'none';}
              var did=false;
              if(user&&u&&(force||!user.value)){setv(user,u);did=true;}
              if(pw&&p&&(force||!pw.value)){setv(pw,p);did=true;}
              if(submit&&did&&pw&&(pw.value||!p)&&(!user||user.value)){
                var f=pw.form;
                var btn=(f||document).querySelector('button[type=submit],input[type=submit]')||
                  (f?f.querySelector('button:not([type=button])'):null);
                setTimeout(function(){
                  if(btn){btn.click();}
                  else if(f){if(f.requestSubmit){f.requestSubmit();}else{f.submit();}}
                },200);
                return 'submitted';
              }
              return did?'filled':'present';
            }
        """
    }

    private lateinit var entry: AppEntry
    private lateinit var web: WebView
    private lateinit var progress: LinearProgressIndicator
    private lateinit var fullscreen: FrameLayout

    private var desktop = false
    private var mobileUA = ""
    private var password = ""
    private var homeHost: String? = null
    private var authAttempts = 0
    private var autoSubmitted = false
    private var webDestroyed = false
    private val sslAllowed = mutableSetOf<String>()
    private val pendingSsl = mutableMapOf<String, MutableList<SslErrorHandler>>()
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null
    private val handler = Handler(Looper.getMainLooper())

    private val fileLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            fileCallback?.onReceiveValue(
                WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            )
            fileCallback = null
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val found = intent.getStringExtra(EXTRA_ID)?.let { AppStore.get(it) }
        if (found == null) {
            finish()
            return
        }
        entry = found
        password = Crypto.decrypt(found.passwordEnc)
        homeHost = Uri.parse(found.url).host?.lowercase()
        desktop = savedInstanceState?.getBoolean(STATE_DESKTOP)
            ?: intent.getBooleanExtra(EXTRA_DESKTOP, false)

        setContentView(R.layout.activity_web)
        setSupportActionBar(findViewById<MaterialToolbar>(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = found.name

        web = findViewById(R.id.web)
        progress = findViewById(R.id.progress)
        fullscreen = findViewById(R.id.fullscreen)
        setupWebView()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> hideCustomView()
                    web.canGoBack() -> web.goBack()
                    else -> finish()
                }
            }
        })

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(found.url)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = true
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        mobileUA = s.userAgentString

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        applyUserAgent()
        web.webViewClient = Client()
        web.webChromeClient = Chrome()
        web.addJavascriptInterface(Bridge(), "MyLabBridge")
        web.setDownloadListener { url, ua, contentDisposition, mime, _ ->
            download(url, ua, contentDisposition, mime)
        }
    }

    private fun desktopUA(): String {
        val version = Regex("Chrome/([\\d.]+)").find(mobileUA)?.groupValues?.get(1) ?: "131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/$version Safari/537.36"
    }

    private fun applyUserAgent() {
        web.settings.userAgentString = if (desktop) desktopUA() else mobileUA
    }

    private fun isHome(url: String?): Boolean {
        val host = url?.let { Uri.parse(it).host?.lowercase() } ?: return false
        return host == homeHost
    }

    private val hasLogin get() = entry.username.isNotEmpty() || password.isNotEmpty()

    // ---- Login autofill ----

    /**
     * Starts a watcher inside the page that checks every 0.5 s (for up to 20 s) for a
     * login form and fills it as soon as it appears. Single-page apps often draw the
     * form well after the page has "finished" loading, so a one-off attempt misses it.
     */
    private fun startAutofillWatcher() {
        if (!hasLogin || !isHome(web.url)) return
        val submit = entry.autoSignIn && !autoSubmitted
        val js = "(function(fill,u,p,submit){" +
            "if(window.__mylabTimer){clearInterval(window.__mylabTimer);}" +
            "var n=0;" +
            "var t=setInterval(function(){" +
            "n++;var r;try{r=fill(u,p,false,submit);}catch(e){r='none';}" +
            "if(r!=='none'){clearInterval(t);window.__mylabTimer=null;" +
            "if(window.MyLabBridge){MyLabBridge.onResult(r);}}" +
            "else if(n>=40){clearInterval(t);window.__mylabTimer=null;}" +
            "},500);" +
            "window.__mylabTimer=t;" +
            "})(" + FILL_JS + "," + JSONObject.quote(entry.username) + "," +
            JSONObject.quote(password) + "," + submit + ")"
        web.evaluateJavascript(js, null)
    }

    /** Called from the page's autofill watcher. Only records the result, nothing else. */
    private inner class Bridge {
        @JavascriptInterface
        fun onResult(result: String) {
            runOnUiThread { if (result == "submitted") autoSubmitted = true }
        }
    }

    private fun fillLogin(manual: Boolean) {
        val js = "($FILL_JS)(${JSONObject.quote(entry.username)},${JSONObject.quote(password)},$manual,false)"
        web.evaluateJavascript(js) { raw ->
            if (manual && raw?.trim('"') == "none") toast(R.string.no_login_form)
        }
    }

    // ---- WebView callbacks ----

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            when (uri.scheme?.lowercase()) {
                "http", "https", "about", "data", "blob", "javascript" -> return false
                "intent" -> {
                    try {
                        val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                        intent.addCategory(Intent.CATEGORY_BROWSABLE)
                        intent.component = null
                        intent.selector = null
                        startActivity(intent)
                    } catch (_: Exception) {
                        toast(R.string.no_app_for_link)
                    }
                }
                else -> {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, uri))
                    } catch (_: Exception) {
                        toast(R.string.no_app_for_link)
                    }
                }
            }
            return true
        }

        override fun onPageCommitVisible(view: WebView, url: String) {
            if (desktop) view.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (desktop) view.evaluateJavascript(DESKTOP_VIEWPORT_JS, null)
            CookieManager.getInstance().flush()
            startAutofillWatcher()
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            // The page's renderer crashed or was killed for memory. Without this the
            // whole app would close; instead, throw the WebView away and start fresh.
            if (view === web) {
                webDestroyed = true
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
                toast(R.string.page_crashed)
                recreate()
            }
            return true
        }

        override fun onReceivedHttpAuthRequest(
            view: WebView, authHandler: HttpAuthHandler, host: String, realm: String?
        ) {
            if (host.lowercase() == homeHost && hasLogin && authAttempts < 2) {
                authAttempts++
                authHandler.proceed(entry.username, password)
            } else {
                if (authAttempts >= 2) toast(R.string.login_rejected)
                authHandler.cancel()
            }
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(view: WebView, sslHandler: SslErrorHandler, error: SslError) {
            val host = Uri.parse(error.url).host?.lowercase() ?: ""
            if (host in sslAllowed || (entry.trustCerts && host == homeHost)) {
                sslHandler.proceed()
                return
            }
            // Several resources can fail at once; ask once per host.
            pendingSsl[host]?.let {
                it += sslHandler
                return
            }
            pendingSsl[host] = mutableListOf(sslHandler)
            val resolve = { ok: Boolean ->
                pendingSsl.remove(host)?.forEach { if (ok) it.proceed() else it.cancel() }
            }
            val dialog = MaterialAlertDialogBuilder(this@WebAppActivity)
                .setTitle(R.string.ssl_title)
                .setMessage(getString(R.string.ssl_message, host))
                .setPositiveButton(R.string.ssl_continue) { _, _ ->
                    sslAllowed += host
                    resolve(true)
                }
                .setNegativeButton(android.R.string.cancel) { _, _ -> resolve(false) }
                .setOnCancelListener { resolve(false) }
            if (host == homeHost) {
                dialog.setNeutralButton(R.string.ssl_always) { _, _ ->
                    sslAllowed += host
                    entry = entry.copy(trustCerts = true)
                    AppStore.upsert(entry)
                    resolve(true)
                }
            }
            dialog.show()
        }
    }

    private inner class Chrome : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress.isVisible = newProgress < 100
            progress.setProgressCompat(newProgress, true)
        }

        override fun onShowFileChooser(
            webView: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams
        ): Boolean {
            fileCallback?.onReceiveValue(null)
            fileCallback = callback
            return try {
                fileLauncher.launch(params.createIntent())
                true
            } catch (_: ActivityNotFoundException) {
                fileCallback = null
                false
            }
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (customView != null) {
                callback.onCustomViewHidden()
                return
            }
            customView = view
            customCallback = callback
            fullscreen.addView(
                view,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            fullscreen.isVisible = true
            WindowCompat.getInsetsController(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }

        override fun onHideCustomView() {
            hideCustomView()
        }
    }

    private fun hideCustomView() {
        val v = customView ?: return
        fullscreen.removeView(v)
        fullscreen.isVisible = false
        customView = null
        customCallback?.onCustomViewHidden()
        customCallback = null
        WindowCompat.getInsetsController(window, window.decorView)
            .show(WindowInsetsCompat.Type.systemBars())
    }

    // ---- Downloads / external ----

    private fun download(url: String, ua: String?, contentDisposition: String?, mime: String?) {
        if (!url.startsWith("http")) {
            toast(R.string.download_unsupported)
            return
        }
        try {
            val name = URLUtil.guessFileName(url, contentDisposition, mime)
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            if (mime != null) request.setMimeType(mime)
            CookieManager.getInstance().getCookie(url)?.let { request.addRequestHeader("Cookie", it) }
            if (ua != null) request.addRequestHeader("User-Agent", ua)
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            toast(getString(R.string.downloading, name))
        } catch (_: Exception) {
            openExternal(url)
        }
    }

    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) {
            toast(R.string.no_browser)
        }
    }

    private fun copy(label: String, value: String, sensitive: Boolean) {
        val clip = ClipData.newPlainText(label, value)
        if (sensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            clip.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
        toast(R.string.copied)
    }

    // ---- Menu ----

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.web, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_desktop)?.isChecked = desktop
        menu.findItem(R.id.action_fill)?.isVisible = hasLogin
        menu.findItem(R.id.action_copy_user)?.isVisible = entry.username.isNotEmpty()
        menu.findItem(R.id.action_copy_password)?.isVisible = password.isNotEmpty()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> finish()
            R.id.action_refresh -> web.reload()
            R.id.action_desktop -> {
                desktop = !desktop
                item.isChecked = desktop
                applyUserAgent()
                val current = web.url
                if (current != null) web.loadUrl(current) else web.reload()
            }
            R.id.action_home -> web.loadUrl(entry.url)
            R.id.action_fill -> fillLogin(manual = true)
            R.id.action_copy_user -> copy("Username", entry.username, sensitive = false)
            R.id.action_copy_password -> {
                // With the app lock on, copying a password needs a recent unlock.
                if (AppLock.isFresh()) {
                    copy("Password", password, sensitive = true)
                } else {
                    AppLock.authenticate(this, { copy("Password", password, sensitive = true) })
                }
            }
            R.id.action_browser -> openExternal(web.url ?: entry.url)
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    // ---- Lifecycle ----

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::web.isInitialized && !webDestroyed) web.saveState(outState)
        outState.putBoolean(STATE_DESKTOP, desktop)
    }

    override fun onResume() {
        super.onResume()
        if (::web.isInitialized && !webDestroyed) web.onResume()
    }

    override fun onPause() {
        if (::web.isInitialized && !webDestroyed) web.onPause()
        CookieManager.getInstance().flush()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        pendingSsl.values.flatten().forEach { it.cancel() }
        pendingSsl.clear()
        if (::web.isInitialized && !webDestroyed) {
            (web.parent as? ViewGroup)?.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }
}
