// Configures Android WebView for Google AI Studio with reliable mobile rendering and optional low-data scripts.
package com.example.ui.browser

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.example.data.model.AppSettings

object StudioWebViewHelper {
    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView, darkMode: Boolean) {
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        webView.setBackgroundColor(if (darkMode) Color.parseColor("#131314") else Color.WHITE)

        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = false
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            setSupportMultipleWindows(false)
            allowFileAccess = false
            // Required to read user-selected content:// URIs from WebChromeClient.onShowFileChooser.
            allowContentAccess = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            mediaPlaybackRequiresUserGesture = true
            javaScriptCanOpenWindowsAutomatically = false
            // Standard mobile Chrome UA suffix helps Google Sign-In & AI Studio render smoothly.
            userAgentString = userAgentString
                .replace("; wv", "")
                .replace(Regex("Version/\\d+\\.\\d+ "), "")
        }
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
    }

    fun applyDarkMode(webView: WebView, darkMode: Boolean) {
        // Keep WebView backing color aligned with theme; let AI Studio manage its own page palette
        // so forced color-scheme overrides never hide text or break Angular overlays.
        webView.setBackgroundColor(if (darkMode) Color.parseColor("#131314") else Color.WHITE)
        val js = """
            (function() {
              try {
                var el = document.getElementById('studiolite-dark-style');
                if (el) el.remove();
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun injectOptimizationScript(webView: WebView, settings: AppSettings) {
        // Do not mutate the DOM when no optimization toggles are active.
        if (!settings.blockHeavyMedia && !settings.blockNonEssentialFonts && !settings.blockAppPreview) {
            webView.evaluateJavascript(
                "(function(){try{var s=document.getElementById('studiolite-lite-css');if(s)s.remove();}catch(e){}})();",
                null,
            )
            return
        }
        val disableVideos = if (settings.blockHeavyMedia) {
            "document.querySelectorAll('video').forEach(function(v){v.pause();v.preload='none';v.removeAttribute('autoplay');});"
        } else {
            "document.querySelectorAll('video').forEach(function(v){v.preload='metadata';v.autoplay=false;});"
        }
        val reduceMotion = if (settings.blockHeavyMedia || settings.blockNonEssentialFonts) {
            "var s = document.getElementById('studiolite-lite-css') || document.createElement('style');" +
                "s.id = 'studiolite-lite-css';" +
                "s.textContent = '*, *::before, *::after { animation-duration: 0.01ms !important; transition-duration: 0.01ms !important; }';" +
                "(document.head || document.documentElement).appendChild(s);"
        } else {
            "var s = document.getElementById('studiolite-lite-css'); if (s) s.remove();"
        }
        val togglePreviews = if (settings.blockAppPreview) {
            "document.querySelectorAll('iframe').forEach(function(f){var s=(f.getAttribute('src')||'').toLowerCase();" +
                "if(s.indexOf('.run.app')!==-1||s.indexOf('usercontent.goog')!==-1){" +
                "f.dataset.studioliteHidden='1';f.style.visibility='hidden';f.style.opacity='0';}});"
        } else {
            "document.querySelectorAll('iframe[data-studiolite-hidden=\"1\"]').forEach(function(f){" +
                "delete f.dataset.studioliteHidden;f.style.visibility='';f.style.opacity='';});"
        }
        val js = """
            (function() {
              try {
                document.querySelectorAll('img:not([loading])').forEach(function(img) {
                  img.setAttribute('loading', 'lazy');
                  img.setAttribute('decoding', 'async');
                });
                $disableVideos
                $reduceMotion
                $togglePreviews
              } catch (e) {}
            })();
        """.trimIndent()
        webView.evaluateJavascript(js, null)
    }

    fun inspectPageHealth(webView: WebView, onResult: (String) -> Unit) {
        val js = """
            (function() {
              try {
                var textLen = (document.body && document.body.innerText) ? document.body.innerText.trim().length : 0;
                var h = document.body ? document.body.scrollHeight : 0;
                var m = navigator.userAgent.match(/Chrome\/[\d.]+/);
                var ver = m ? m[0] : 'WebView';
                return ver + ' • text:' + textLen + ' chars • height:' + h + 'px';
              } catch (e) {
                return 'inspect failed';
              }
            })();
        """.trimIndent()
        webView.evaluateJavascript(js) { raw ->
            onResult(raw?.trim('"').orEmpty())
        }
    }
}
