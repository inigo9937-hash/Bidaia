package com.example.ui

import com.example.data.SyncPreferencesRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-JVM tests for the UI state model. No Android runtime required. */
class MatematikakUiStateTest {

  @Test
  fun `default state targets the Matematikak home page`() {
    val state = MatematikakUiState()

    assertEquals(SyncPreferencesRepository.BASE_MATEMATIKAK_URL, state.currentUrl)
    assertTrue(state.isLoading)
    assertTrue(state.isOnline)
    assertTrue(state.autoRefreshOnLaunch)
    assertFalse(state.hasCompletedInitialLoad)
    assertFalse(state.hasLoadError)
    assertNull(state.formattedLastSynced)
  }

  @Test
  fun `formattedLastSynced is null until a sync has been recorded`() {
    assertNull(MatematikakUiState(lastSyncedMillis = 0L).formattedLastSynced)
    assertNull(MatematikakUiState(lastSyncedMillis = -1L).formattedLastSynced)
  }

  @Test
  fun `formattedLastSynced renders the local time of the last sync`() {
    val timestamp = 1_700_000_000_000L
    val expected = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

    assertEquals(expected, MatematikakUiState(lastSyncedMillis = timestamp).formattedLastSynced)
  }

  @Test
  fun `pending web action defaults to the home url`() {
    val action = PendingWebAction(id = 1L, type = WebActionType.FORCE_REFRESH)

    assertEquals(SyncPreferencesRepository.BASE_MATEMATIKAK_URL, action.url)
  }
}
