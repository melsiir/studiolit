// Configures Android WebView for Google AI Studio with low-data scripts and low-light dark CSS.
package com.example.ui.browser

import android.annotation.SuppressLint
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import com.example.data.model.AppSettings

object StudioWebViewHelper {
    @SuppressLint("SetJavaScriptEnabled")
    fun configure(webView: WebView) {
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
            loadWithOverviewMode = true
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
        webView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
    }

    @Suppress("DEPRECATION")
    fun applyDarkMode(webView: WebView, darkMode: Boolean) {
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.Q..Build.VERSION_CODES.S_V2) {
            webView.settings.forceDark = if (darkMode) WebSettings.FORCE_DARK_ON else WebSettings.FORCE_DARK_OFF
        }
        val js = if (darkMode) {
            """
            (function() {
              try {
                var id = 'studiolite-dark-style';
                if (!document.getElementById(id)) {
                  var el = document.createElement('style');
                  el.id = id;
                  el.textContent = 'html { color-scheme: dark !important; }';
                  (document.head || document.documentElement).appendChild(el);
                }
              } catch (e) {}
            })();
            """.trimIndent()
        } else {
            """
            (function() {
              try {
                var el = document.getElementById('studiolite-dark-style');
                if (el) el.remove();
              } catch (e) {}
            })();
            """.trimIndent()
        }
        webView.evaluateJavascript(js, null)
    }

    fun injectOptimizationScript(webView: WebView, settings: AppSettings) {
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
}
