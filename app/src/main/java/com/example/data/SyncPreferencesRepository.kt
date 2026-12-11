package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.syncDataStore by preferencesDataStore(name = "matematikak_sync_prefs")

data class SyncPreferences(
  val lastSyncedMillis: Long = 0L,
  val autoRefreshOnLaunch: Boolean = true,
  val lastVisitedUrl: String = SyncPreferencesRepository.BASE_MATEMATIKAK_URL,
)

class SyncPreferencesRepository(private val context: Context) {

  private object Keys {
    val LAST_SYNCED_MILLIS = longPreferencesKey("last_synced_millis")
    val AUTO_REFRESH_ON_LAUNCH = booleanPreferencesKey("auto_refresh_on_launch")
    val LAST_VISITED_URL = stringPreferencesKey("last_visited_url")
  }

  val preferencesFlow: Flow<SyncPreferences> =
    context.syncDataStore.data.map { prefs ->
      SyncPreferences(
        lastSyncedMillis = prefs[Keys.LAST_SYNCED_MILLIS] ?: 0L,
        autoRefreshOnLaunch = prefs[Keys.AUTO_REFRESH_ON_LAUNCH] ?: true,
        lastVisitedUrl = prefs[Keys.LAST_VISITED_URL] ?: BASE_MATEMATIKAK_URL,
      )
    }

  suspend fun recordSyncTimestamp(timestampMillis: Long, activeUrl: String) {
    context.syncDataStore.edit { prefs ->
      prefs[Keys.LAST_SYNCED_MILLIS] = timestampMillis
      if (activeUrl.startsWith(BASE_MATEMATIKAK_URL)) {
        prefs[Keys.LAST_VISITED_URL] = activeUrl
      }
    }
  }

  suspend fun setAutoRefreshOnLaunch(enabled: Boolean) {
    context.syncDataStore.edit { prefs -> prefs[Keys.AUTO_REFRESH_ON_LAUNCH] = enabled }
  }

  companion object {
    const val BASE_MATEMATIKAK_URL = "https://matematikak.onrender.com/"
  }
}
