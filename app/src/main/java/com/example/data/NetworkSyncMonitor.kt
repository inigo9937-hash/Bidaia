package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface ServerProbeResult {
  data class Reachable(val statusCode: Int, val serverMillis: Long) : ServerProbeResult

  data object Offline : ServerProbeResult

  data class Unreachable(val reason: String) : ServerProbeResult
}

class NetworkSyncMonitor(context: Context) {

  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
  val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(25, TimeUnit.SECONDS)
      .readTimeout(35, TimeUnit.SECONDS)
      .writeTimeout(20, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .build()

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _isOnline.value = true
      }

      override fun onLost(network: Network) {
        _isOnline.value = checkCurrentConnectivity()
      }

      override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
        _isOnline.value =
          capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
      }
    }

  init {
    val request =
      NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
    try {
      connectivityManager.registerNetworkCallback(request, networkCallback)
    } catch (_: Exception) {
      _isOnline.value = checkCurrentConnectivity()
    }
  }

  fun checkCurrentConnectivity(): Boolean {
    val activeNetwork = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  /**
   * Executes a strict FORCE_NETWORK request to wake up Render (if sleeping) and verify live
   * server freshness without hitting any HTTP cache.
   */
  suspend fun probeServerFreshness(url: String): ServerProbeResult =
    withContext(Dispatchers.IO) {
      if (!checkCurrentConnectivity()) {
        _isOnline.value = false
        return@withContext ServerProbeResult.Offline
      }
      _isOnline.value = true

      val request =
        Request.Builder()
          .url(url)
          .get()
          .cacheControl(CacheControl.FORCE_NETWORK)
          .header("Cache-Control", "no-cache, no-store, must-revalidate")
          .header("Pragma", "no-cache")
          .build()

      try {
        httpClient.newCall(request).execute().use { response ->
          val code = response.code
          if (code in 200..399) {
            ServerProbeResult.Reachable(
              statusCode = code,
              serverMillis = System.currentTimeMillis(),
            )
          } else {
            ServerProbeResult.Unreachable("HTTP $code")
          }
        }
      } catch (e: IOException) {
        ServerProbeResult.Unreachable(e.localizedMessage ?: "Error de red")
      }
    }

  fun unregister() {
    try {
      connectivityManager.unregisterNetworkCallback(networkCallback)
    } catch (_: Exception) {
      // Ignore if already unregistered
    }
  }
}
