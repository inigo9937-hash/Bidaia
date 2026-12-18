package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.PendingWebAction
import com.example.ui.WebActionType

private val NO_CACHE_HEADERS =
  mapOf(
    "Cache-Control" to "no-cache, no-store, must-revalidate",
    "Pragma" to "no-cache",
    "Expires" to "0",
  )

/** Only http(s) URLs belong to the in-app web view; everything else goes to the system. */
private fun isInternalScheme(uri: Uri): Boolean =
  when (uri.scheme?.lowercase()) {
    "http",
    "https" -> true
    else -> false
  }

private fun openExternally(context: Context, uri: Uri) {
  try {
    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
  } catch (_: ActivityNotFoundException) {
    // No installed app can handle this scheme
  } catch (_: SecurityException) {
    // Some OEM builds throw when the intent has no matching activity
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MatematikakWebView(
  pendingAction: PendingWebAction?,
  onActionHandled: (Long) -> Unit,
  onPageStarted: (url: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
  onProgressChanged: (Int) -> Unit,
  onPageFinished: (url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
  onPageError: (String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val currentOnPageStarted by rememberUpdatedState(onPageStarted)
  val currentOnProgressChanged by rememberUpdatedState(onProgressChanged)
  val currentOnPageFinished by rememberUpdatedState(onPageFinished)
  val currentOnPageError by rememberUpdatedState(onPageError)
  val currentOnActionHandled by rememberUpdatedState(onActionHandled)

  var lastHandledActionId by remember { mutableLongStateOf(-1L) }
  val webViewHolder = remember { arrayOfNulls<WebView>(1) }
  val pendingNoCacheRestore = remember { booleanArrayOf(false) }

  DisposableEffect(Unit) {
    onDispose {
      webViewHolder[0]?.stopLoading()
      webViewHolder[0]?.destroy()
      webViewHolder[0] = null
    }
  }

  AndroidView(
    modifier = modifier,
    factory = { ctx ->
      WebView(ctx).apply {
        layoutParams =
          ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
          )

        settings.apply {
          javaScriptEnabled = true
          domStorageEnabled = true
          databaseEnabled = true
          useWideViewPort = true
          loadWithOverviewMode = true
          builtInZoomControls = true
          displayZoomControls = false
          setSupportZoom(true)
          javaScriptCanOpenWindowsAutomatically = true
          // The site is a remote web app: it must never be able to read local files or content
          // providers through file:// URLs.
          allowContentAccess = false
          allowFileAccess = false
          mediaPlaybackRequiresUserGesture = false
          setSupportMultipleWindows(true)
          mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
          cacheMode = WebSettings.LOAD_DEFAULT
          // Ensure modern web apps don't get degraded behavior from the "; wv" token
          userAgentString = userAgentString.replace("; wv", "")
        }

        val webView = this
        CookieManager.getInstance().apply {
          setAcceptCookie(true)
          setAcceptThirdPartyCookies(webView, true)
        }

        setDownloadListener { downloadUrl, _, _, _, _ ->
          openExternally(context, Uri.parse(downloadUrl))
        }

        webChromeClient =
          object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
              currentOnProgressChanged(newProgress)
            }

            /**
             * `target="_blank"` links and `window.open()` are dropped by default because the app
             * only hosts a single WebView. Route them back into the main WebView instead so links
             * inside the site keep working (and keep the app's back stack intact).
             */
            override fun onCreateWindow(
              view: WebView?,
              isDialog: Boolean,
              isUserGesture: Boolean,
              resultMsg: Message?,
            ): Boolean {
              val parent = view ?: return false
              val message = resultMsg ?: return false
              val transport = message.obj as? WebView.WebViewTransport ?: return false

              val popup = WebView(parent.context)
              popup.webViewClient =
                object : WebViewClient() {
                  override fun shouldOverrideUrlLoading(
                    popupView: WebView?,
                    request: WebResourceRequest?,
                  ): Boolean {
                    val uri = request?.url
                    if (uri != null) {
                      if (isInternalScheme(uri)) parent.loadUrl(uri.toString())
                      else openExternally(parent.context, uri)
                    }
                    popupView?.destroy()
                    return true
                  }
                }
              transport.webView = popup
              message.sendToTarget()
              return true
            }
          }

        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              view: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              val uri = request?.url ?: return false
              if (isInternalScheme(uri)) return false

              openExternally(context, uri)
              return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
              currentOnPageStarted(
                url,
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false,
              )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
              if (pendingNoCacheRestore[0]) {
                view?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                pendingNoCacheRestore[0] = false
              }
              currentOnPageFinished(
                url,
                view?.title,
                view?.canGoBack() ?: false,
                view?.canGoForward() ?: false,
              )
            }

            override fun onReceivedError(
              view: WebView?,
              request: WebResourceRequest?,
              error: WebResourceError?,
            ) {
              if (request?.isForMainFrame == true) {
                if (pendingNoCacheRestore[0]) {
                  view?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                  pendingNoCacheRestore[0] = false
                }
                currentOnPageError(error?.description?.toString())
              }
            }

            override fun onReceivedHttpError(
              view: WebView?,
              request: WebResourceRequest?,
              errorResponse: WebResourceResponse?,
            ) {
              if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 0) >= 500) {
                if (pendingNoCacheRestore[0]) {
                  view?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                  pendingNoCacheRestore[0] = false
                }
                currentOnPageError("HTTP ${errorResponse?.statusCode}")
              }
            }
          }

        webViewHolder[0] = this
      }
    },
    update = { webView ->
      val action = pendingAction ?: return@AndroidView
      if (action.id == lastHandledActionId) return@AndroidView
      lastHandledActionId = action.id

      when (action.type) {
        WebActionType.FORCE_REFRESH -> {
          webView.clearCache(true)
          webView.settings.cacheMode = WebSettings.LOAD_NO_CACHE
          pendingNoCacheRestore[0] = true
          if (!webView.url.isNullOrBlank()) {
            webView.evaluateJavascript(
              """
              (function() {
                try {
                  if ('caches' in window) {
                    caches.keys().then(function(names) {
                      names.forEach(function(name) { caches.delete(name); });
                    });
                  }
                } catch (e) {}
              })();
              """.trimIndent(),
              null,
            )
          }
          webView.loadUrl(action.url, NO_CACHE_HEADERS)
        }

        WebActionType.LOAD_NORMAL -> {
          webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
          webView.loadUrl(action.url)
        }

        WebActionType.GO_BACK -> {
          if (webView.canGoBack()) {
            webView.goBack()
          }
        }

        WebActionType.GO_FORWARD -> {
          if (webView.canGoForward()) {
            webView.goForward()
          }
        }
      }

      webView.post { currentOnActionHandled(action.id) }
    },
  )
}
