package dev.lightboard.ime

import android.app.Activity
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File

/**
 * A page with a text box. It runs in its own process, as a browser does: a page and a keyboard
 * sharing one main thread wait for each other. The text is reported through [REPORT].
 */
class WebHostActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = File(filesDir, REPORT)
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.addJavascriptInterface(object {
            @JavascriptInterface fun report(text: String) = report.writeText(text)
        }, "host")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String?) {
                view.requestFocus()
                view.evaluateJavascript("t.focus(); t.setSelectionRange(12, 12)") {
                    getSystemService(InputMethodManager::class.java).showSoftInput(view, 0)
                }
            }
        }
        setContentView(web)
        web.loadData("<textarea id='t' rows='5' oninput='host.report(this.value)'>uno dos tres</textarea>", "text/html", null)
    }

    companion object {
        const val REPORT = "web-host.txt"
    }
}
