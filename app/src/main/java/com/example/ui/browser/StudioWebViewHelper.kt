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
    private val webViewVersionRegex = Regex("Version/\\d+\\.\\d+ ")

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
                .replace(webViewVersionRegex, "")
        }
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
    }

    fun applyDarkMode(webView: WebView, darkMode: Boolean) {
        // Keep WebView backing color aligned with theme; let AI Studio manage its own page palette
        // so forced color-scheme overrides never hide text or break Angular overlays.
        webView.setBackgroundColor(if (darkMode) Color.parseColor("#131314") else Color.WHITE)
    }

    fun injectOptimizationScript(webView: WebView, settings: AppSettings) {
        // Do not mutate images/videos when no optimization toggles are active,
        // and always tear down any active preview observer when App Preview is re-enabled.
        if (!settings.blockHeavyMedia && !settings.blockNonEssentialFonts && !settings.blockAppPreview) {
            webView.evaluateJavascript(
                """
                (function(){try{
                  window.__studioliteBlockPreviews=false;
                  if(window.__studiolitePreviewObserver){window.__studiolitePreviewObserver.disconnect();window.__studiolitePreviewObserver=null;}
                  document.querySelectorAll('[data-studiolite-banner="1"]').forEach(function(b){var p=b.parentElement;b.remove();if(p&&p.dataset.studiolitePrevPos==='static'){p.style.position='';delete p.dataset.studiolitePrevPos;}});
                  document.querySelectorAll('iframe[data-studiolite-hidden="1"]').forEach(function(f){delete f.dataset.studioliteHidden;f.style.visibility='';f.style.opacity='';f.style.pointerEvents='';});
                }catch(e){}})();
                """.trimIndent(),
                null,
            )
            return
        }
        val disableVideos = if (settings.blockHeavyMedia) {
            "document.querySelectorAll('video').forEach(function(v){v.pause();v.preload='none';v.removeAttribute('autoplay');});"
        } else {
            "document.querySelectorAll('video').forEach(function(v){v.preload='metadata';v.autoplay=false;});"
        }
        val bannerBg = if (settings.darkMode) "rgba(28,29,32,0.94)" else "rgba(242,242,247,0.95)"
        val bannerFg = if (settings.darkMode) "#F5F5F7" else "#000000"
        val bannerMuted = if (settings.darkMode) "#B5B7BE" else "#636366"
        val togglePreviews = if (settings.blockAppPreview) {
            """
            window.__studioliteBlockPreviews = true;
            var safeRe = /accounts\.google\.|consent\.google\.|myaccount\.google\.|recaptcha|\/_\/bscframe|support\.google\./i;
            var previewHostRe = /\.run\.app|usercontent\.goog|\.webcontainer\.io|\.cloudshell\.dev/i;
            var buildRouteRe = /\/apps|\/build/i;
            function isBuildRoute() {
              return buildRouteRe.test(location.pathname || '');
            }
            function isPreviewFrame(f) {
              var src = (f.getAttribute('src') || '').trim();
              var lowerSrc = src.toLowerCase();
              if (safeRe.test(lowerSrc)) return false;
              if (previewHostRe.test(lowerSrc)) return true;
              var hasSrcdoc = f.hasAttribute('srcdoc') && (f.getAttribute('srcdoc') || '').trim().length > 0;
              var isInline = hasSrcdoc || lowerSrc.indexOf('blob:') === 0 || lowerSrc.indexOf('data:text/html') === 0;
              if (isInline) return true;
              return isBuildRoute() && (f.hasAttribute('sandbox') || (lowerSrc.length > 0 && lowerSrc.indexOf('https://aistudio.google.') !== 0));
            }
            function hidePreviewFrame(f) {
              if (!isPreviewFrame(f)) return;
              if (f.dataset.studioliteHidden === '1') return;
              f.dataset.studioliteHidden = '1';
              f.style.visibility = 'hidden';
              f.style.opacity = '0';
              f.style.pointerEvents = 'none';
              var p = f.parentElement;
              if (p && !p.querySelector('[data-studiolite-banner="1"]')) {
                var pos = window.getComputedStyle(p).position;
                if (pos === 'static') {
                  p.dataset.studiolitePrevPos = 'static';
                  p.style.position = 'relative';
                }
                var b = document.createElement('div');
                b.dataset.studioliteBanner = '1';
                b.style.cssText = 'position:absolute;inset:0;display:flex;align-items:center;justify-content:center;background:$bannerBg;color:$bannerFg;font-family:-apple-system,BlinkMacSystemFont,sans-serif;text-align:center;z-index:2;padding:24px;';
                b.innerHTML = '<div style="max-width:260px;"><div style="font-size:16px;font-weight:600;margin-bottom:6px;">App Preview Paused</div><div style="font-size:13px;color:$bannerMuted;line-height:1.4;">Disabled in StudioLite to save data and battery.</div></div>';
                p.appendChild(b);
              }
            }
            function scanPreviews() {
              document.querySelectorAll('iframe').forEach(hidePreviewFrame);
            }
            function syncPreviewObserver() {
              if (!window.__studioliteBlockPreviews || !isBuildRoute()) {
                if (window.__studiolitePreviewObserver) {
                  window.__studiolitePreviewObserver.disconnect();
                  window.__studiolitePreviewObserver = null;
                }
                return;
              }
              scanPreviews();
              if (!window.__studiolitePreviewObserver && window.MutationObserver) {
                var timer = null;
                window.__studiolitePreviewObserver = new MutationObserver(function(mutations) {
                  var hasFrame = false;
                  for (var i = 0; i < mutations.length; i++) {
                    var m = mutations[i];
                    if (m.type === 'attributes') {
                      if (m.target && m.target.tagName === 'IFRAME') { hasFrame = true; break; }
                    } else if (m.addedNodes && m.addedNodes.length) {
                      for (var j = 0; j < m.addedNodes.length; j++) {
                        var n = m.addedNodes[j];
                        if (n.nodeType === 1 && (n.tagName === 'IFRAME' || (n.querySelector && n.querySelector('iframe')))) {
                          hasFrame = true;
                          break;
                        }
                      }
                      if (hasFrame) break;
                    }
                  }
                  if (!hasFrame || timer) return;
                  timer = setTimeout(function() {
                    timer = null;
                    if (isBuildRoute()) scanPreviews();
                  }, 400);
                });
                window.__studiolitePreviewObserver.observe(document.documentElement || document.body, {
                  childList: true,
                  subtree: true,
                  attributes: true,
                  attributeFilter: ['src', 'srcdoc']
                });
              }
            }
            window.__studioliteSyncPreviewObserver = syncPreviewObserver;
            if (!window.__studioliteRouteHooked) {
              window.__studioliteRouteHooked = true;
              var origPush = history.pushState;
              var origReplace = history.replaceState;
              function onRouteChange() {
                setTimeout(function() {
                  if (window.__studioliteSyncPreviewObserver) window.__studioliteSyncPreviewObserver();
                }, 0);
              }
              history.pushState = function() { var r = origPush.apply(this, arguments); onRouteChange(); return r; };
              history.replaceState = function() { var r = origReplace.apply(this, arguments); onRouteChange(); return r; };
              window.addEventListener('popstate', onRouteChange);
            }
            // One-shot scan on current page; continuous observer runs only on /apps and /build routes.
            scanPreviews();
            syncPreviewObserver();
            """.trimIndent()
        } else {
            """
            window.__studioliteBlockPreviews = false;
            if (window.__studiolitePreviewObserver) {
              window.__studiolitePreviewObserver.disconnect();
              window.__studiolitePreviewObserver = null;
            }
            document.querySelectorAll('[data-studiolite-banner="1"]').forEach(function(b){
              var p = b.parentElement;
              b.remove();
              if (p && p.dataset.studiolitePrevPos === 'static') {
                p.style.position = '';
                delete p.dataset.studiolitePrevPos;
              }
            });
            document.querySelectorAll('iframe[data-studiolite-hidden="1"]').forEach(function(f){
              delete f.dataset.studioliteHidden;
              f.style.visibility = '';
              f.style.opacity = '';
              f.style.pointerEvents = '';
            });
            """.trimIndent()
        }
        val js = """
            (function() {
              try {
                document.querySelectorAll('img:not([loading])').forEach(function(img) {
                  img.setAttribute('loading', 'lazy');
                  img.setAttribute('decoding', 'async');
                });
                $disableVideos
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
                var fc = document.querySelectorAll('iframe').length;
                var m = navigator.userAgent.match(/Chrome\/[\d.]+/);
                var ver = m ? m[0] : 'WebView';
                return ver + ' • text:' + textLen + ' chars • height:' + h + 'px • frames:' + fc;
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
