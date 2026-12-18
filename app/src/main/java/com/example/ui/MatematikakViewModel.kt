package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.NetworkSyncMonitor
import com.example.data.ServerProbeResult
import com.example.data.SyncPreferences
import com.example.data.SyncPreferencesRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class WebActionType {
  LOAD_NORMAL,
  FORCE_REFRESH,
  GO_BACK,
  GO_FORWARD,
}

data class PendingWebAction(
  val id: Long,
  val type: WebActionType,
  val url: String = SyncPreferencesRepository.BASE_MATEMATIKAK_URL,
)

enum class SyncVisualState {
  IDLE,
  SYNCING,
  WAKING_SERVER,
  SYNCED,
  OFFLINE,
  ERROR,
}

data class MatematikakUiState(
  val currentUrl: String = SyncPreferencesRepository.BASE_MATEMATIKAK_URL,
  val pageTitle: String = "Matematikak",
  val isLoading: Boolean = true,
  val isForceRefreshing: Boolean = false,
  val isWakingServer: Boolean = false,
  val hasCompletedInitialLoad: Boolean = false,
  val loadProgress: Int = 0,
  val canGoBack: Boolean = false,
  val canGoForward: Boolean = false,
  val isOnline: Boolean = true,
  val lastSyncedMillis: Long = 0L,
  val lastHttpStatus: Int? = null,
  val autoRefreshOnLaunch: Boolean = true,
  val hasLoadError: Boolean = false,
  val errorDescription: String? = null,
  val syncVisualState: SyncVisualState = SyncVisualState.SYNCING,
  val pendingWebAction: PendingWebAction? = null,
  val showSyncSheet: Boolean = false,
  val syncCount: Int = 0,
) {
  val formattedLastSynced: String?
    get() {
      if (lastSyncedMillis <= 0L) return null
      val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
      return formatter.format(Date(lastSyncedMillis))
    }
}

class MatematikakViewModel(application: Application) : AndroidViewModel(application) {

  private val preferencesRepository = SyncPreferencesRepository(application)
  private val networkSyncMonitor = NetworkSyncMonitor(application)

  private val _uiState = MutableStateFlow(MatematikakUiState())
  val uiState: StateFlow<MatematikakUiState> = _uiState.asStateFlow()

  private var nextActionId = 1L
  private var refreshJob: Job? = null
  private var wakeTimerJob: Job? = null
  private var awaitingFreshFinish = false

  init {
    observeConnectivity()
    observePreferencesAndLaunch()
  }

  private fun observeConnectivity() {
    viewModelScope.launch {
      networkSyncMonitor.isOnline.collect { online ->
        _uiState.update { state ->
          val nextVisual =
            when {
              !online -> SyncVisualState.OFFLINE
              state.isWakingServer -> SyncVisualState.WAKING_SERVER
              state.isForceRefreshing || state.isLoading -> SyncVisualState.SYNCING
              state.hasLoadError -> SyncVisualState.ERROR
              state.lastSyncedMillis > 0L -> SyncVisualState.SYNCED
              else -> SyncVisualState.IDLE
            }
          state.copy(isOnline = online, syncVisualState = nextVisual)
        }
      }
    }
  }

  private fun observePreferencesAndLaunch() {
    viewModelScope.launch {
      // DataStore's first read is a cheap disk read, so the WebView still gets its first
      // navigation almost immediately while we honour the user's launch preference.
      val initialPrefs =
        try {
          preferencesRepository.preferencesFlow.first()
        } catch (_: Exception) {
          // Corrupted or unreadable preferences must never leave the app on a blank screen.
          SyncPreferences()
        }

      _uiState.update {
        it.copy(
          lastSyncedMillis = initialPrefs.lastSyncedMillis,
          autoRefreshOnLaunch = initialPrefs.autoRefreshOnLaunch,
        )
      }

      if (initialPrefs.autoRefreshOnLaunch) {
        forceRefresh(targetUrl = SyncPreferencesRepository.BASE_MATEMATIKAK_URL)
      } else {
        loadNormally(targetUrl = SyncPreferencesRepository.BASE_MATEMATIKAK_URL)
      }

      preferencesRepository.preferencesFlow.collect { prefs ->
        _uiState.update {
          it.copy(
            lastSyncedMillis = prefs.lastSyncedMillis,
            autoRefreshOnLaunch = prefs.autoRefreshOnLaunch,
          )
        }
      }
    }
  }

  /**
   * Loads [targetUrl] using the WebView's normal cache policy. Used when the user has switched off
   * "Actualizar al abrir la app", so start-up stays fast instead of always bypassing the cache.
   */
  fun loadNormally(targetUrl: String = _uiState.value.currentUrl) {
    val cleanUrl = targetUrl.ifBlank { SyncPreferencesRepository.BASE_MATEMATIKAK_URL }
    cancelPendingWork()
    awaitingFreshFinish = false

    if (!networkSyncMonitor.checkCurrentConnectivity()) {
      markOffline()
      return
    }

    _uiState.update {
      it.copy(
        isOnline = true,
        isForceRefreshing = false,
        isLoading = true,
        isWakingServer = false,
        hasLoadError = false,
        errorDescription = null,
        loadProgress = 10,
        syncVisualState = SyncVisualState.SYNCING,
      )
    }

    dispatchWebAction(type = WebActionType.LOAD_NORMAL, url = cleanUrl)
    scheduleWakingServerHint()
  }

  /**
   * Guarantees content freshness:
   * 1. Immediately instructs WebView to clear HTTP cache, clear ServiceWorker CacheStorage,
   *    and reload using LOAD_NO_CACHE + no-cache headers (no blocking wait before loadUrl).
   * 2. Runs a parallel Render wake-up / live status probe to surface clear feedback if the
   *    server is cold-starting or unreachable.
   */
  fun forceRefresh(targetUrl: String = _uiState.value.currentUrl) {
    val cleanUrl = targetUrl.ifBlank { SyncPreferencesRepository.BASE_MATEMATIKAK_URL }
    cancelPendingWork()

    if (!networkSyncMonitor.checkCurrentConnectivity()) {
      markOffline()
      return
    }

    awaitingFreshFinish = true
    _uiState.update {
      it.copy(
        isOnline = true,
        isForceRefreshing = true,
        isLoading = true,
        isWakingServer = false,
        hasLoadError = false,
        errorDescription = null,
        loadProgress = 10,
        syncVisualState = SyncVisualState.SYNCING,
      )
    }

    // Dispatch WebView load IMMEDIATELY so WebView starts rendering without blocking
    dispatchWebAction(type = WebActionType.FORCE_REFRESH, url = cleanUrl)

    scheduleWakingServerHint()

    refreshJob =
      viewModelScope.launch {
        when (val probeResult = networkSyncMonitor.probeServerFreshness(cleanUrl)) {
          is ServerProbeResult.Reachable -> {
            _uiState.update {
              it.copy(
                isOnline = true,
                lastHttpStatus = probeResult.statusCode,
              )
            }
          }

          ServerProbeResult.Offline -> markOffline()

          is ServerProbeResult.Unreachable -> {
            // Keep WebView's own load result authoritative unless WebView also failed
            _uiState.update { state ->
              if (state.hasLoadError) {
                state.copy(errorDescription = probeResult.reason)
              } else {
                state
              }
            }
          }
        }
      }
  }

  private fun cancelPendingWork() {
    refreshJob?.cancel()
    refreshJob = null
    wakeTimerJob?.cancel()
    wakeTimerJob = null
  }

  /**
   * Render free instances can take a while to cold start. If the page has not finished after a
   * short grace period, surface a "waking server" hint instead of an empty screen.
   */
  private fun scheduleWakingServerHint() {
    wakeTimerJob =
      viewModelScope.launch {
        delay(WAKING_SERVER_HINT_DELAY_MILLIS)
        _uiState.update { state ->
          if (state.isLoading || state.isForceRefreshing) {
            state.copy(
              isWakingServer = true,
              syncVisualState = SyncVisualState.WAKING_SERVER,
            )
          } else {
            state
          }
        }
      }
  }

  private fun markOffline() {
    awaitingFreshFinish = false
    wakeTimerJob?.cancel()
    wakeTimerJob = null
    _uiState.update {
      it.copy(
        isOnline = false,
        isForceRefreshing = false,
        isLoading = false,
        isWakingServer = false,
        hasLoadError = true,
        // The offline fallback screen already explains the situation; no extra detail needed.
        errorDescription = null,
        syncVisualState = SyncVisualState.OFFLINE,
      )
    }
  }

  fun navigateHome() {
    forceRefresh(targetUrl = SyncPreferencesRepository.BASE_MATEMATIKAK_URL)
  }

  fun goBack() {
    if (_uiState.value.canGoBack) {
      dispatchWebAction(type = WebActionType.GO_BACK, url = _uiState.value.currentUrl)
    }
  }

  fun goForward() {
    if (_uiState.value.canGoForward) {
      dispatchWebAction(type = WebActionType.GO_FORWARD, url = _uiState.value.currentUrl)
    }
  }

  fun setShowSyncSheet(visible: Boolean) {
    _uiState.update { it.copy(showSyncSheet = visible) }
  }

  fun setAutoRefreshOnLaunch(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setAutoRefreshOnLaunch(enabled) }
  }

  fun markWebActionHandled(actionId: Long) {
    _uiState.update { state ->
      if (state.pendingWebAction?.id == actionId) {
        state.copy(pendingWebAction = null)
      } else {
        state
      }
    }
  }

  fun onPageStarted(url: String?, canGoBack: Boolean, canGoForward: Boolean) {
    _uiState.update { state ->
      state.copy(
        currentUrl = url ?: state.currentUrl,
        isLoading = true,
        hasLoadError = false,
        errorDescription = null,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        syncVisualState =
          if (state.isWakingServer) SyncVisualState.WAKING_SERVER else SyncVisualState.SYNCING,
      )
    }
  }

  fun onProgressChanged(progress: Int) {
    _uiState.update { state ->
      val reachedContent = progress >= 85
      state.copy(
        loadProgress = progress.coerceIn(0, 100),
        hasCompletedInitialLoad = state.hasCompletedInitialLoad || reachedContent,
      )
    }
  }

  fun onPageFinished(url: String?, title: String?, canGoBack: Boolean, canGoForward: Boolean) {
    wakeTimerJob?.cancel()
    val resolvedUrl = url ?: _uiState.value.currentUrl
    val resolvedTitle = title?.takeIf { it.isNotBlank() && it != "about:blank" } ?: "Matematikak"
    val now = System.currentTimeMillis()
    val wasForced = awaitingFreshFinish
    awaitingFreshFinish = false
    // WebView reports onPageFinished even for error pages, so never record a broken load as a
    // successful, fresh sync.
    val loadFailed = _uiState.value.hasLoadError
    val stampNow = !loadFailed && (wasForced || _uiState.value.lastSyncedMillis == 0L)

    _uiState.update { state ->
      state.copy(
        currentUrl = resolvedUrl,
        pageTitle = resolvedTitle,
        isLoading = false,
        isForceRefreshing = false,
        isWakingServer = false,
        hasCompletedInitialLoad = true,
        loadProgress = 100,
        canGoBack = canGoBack,
        canGoForward = canGoForward,
        lastSyncedMillis = if (stampNow) now else state.lastSyncedMillis,
        syncVisualState =
          when {
            !state.isOnline -> SyncVisualState.OFFLINE
            loadFailed -> SyncVisualState.ERROR
            else -> SyncVisualState.SYNCED
          },
        syncCount = if (wasForced && !loadFailed) state.syncCount + 1 else state.syncCount,
      )
    }

    if (wasForced && !loadFailed) {
      viewModelScope.launch { preferencesRepository.recordSyncTimestamp(now, resolvedUrl) }
    }
  }

  fun onPageError(description: String?) {
    wakeTimerJob?.cancel()
    awaitingFreshFinish = false
    _uiState.update { state ->
      state.copy(
        isLoading = false,
        isForceRefreshing = false,
        isWakingServer = false,
        hasLoadError = true,
        errorDescription = description,
        syncVisualState =
          if (!state.isOnline) SyncVisualState.OFFLINE else SyncVisualState.ERROR,
      )
    }
  }

  private fun dispatchWebAction(type: WebActionType, url: String) {
    val action = PendingWebAction(id = nextActionId++, type = type, url = url)
    _uiState.update { it.copy(pendingWebAction = action) }
  }

  override fun onCleared() {
    networkSyncMonitor.unregister()
    super.onCleared()
  }

  companion object {
    /** Grace period before telling the user that a cold Render instance is starting up. */
    private const val WAKING_SERVER_HINT_DELAY_MILLIS = 2500L
  }
}
